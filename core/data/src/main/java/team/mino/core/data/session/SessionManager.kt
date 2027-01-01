package team.mino.core.data.session

import com.google.firebase.auth.FirebaseAuthInvalidUserException
import io.ktor.client.call.NoTransformationFoundException
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.ContentConvertException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import team.mino.core.data.auth.LegacyAuthProvider
import team.mino.core.data.datasource.HomePreferencesLocalDataSource
import team.mino.core.data.datasource.PendingInvitationLocalDataSource
import team.mino.core.data.datasource.ProfileLocalDataSource
import team.mino.core.data.network.dto.request.LoginRequest
import team.mino.core.data.network.dto.response.AuthTokenResponse
import team.mino.core.data.network.dto.response.ErrorResponse
import team.mino.core.data.network.service.AuthApiService
import team.mino.core.domain.model.SessionEndReason
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.model.SocialLoginProvider
import team.mino.core.errorhandling.MinoDomainException
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 세션을 발급하고 갱신하고 바꾸고 끝내는 유일한 곳.
 *
 * 전이는 `docs/specs/anonymous-auth-session/data-model.md` §3, 실패의 해석은 같은 디렉터리의
 * `contracts/auth-api.md`가 소유한다. 잠금이 인스턴스에 있으므로 반드시 `@Singleton`이어야 한다.
 */
@Singleton
internal class SessionManager @Inject constructor(
    private val sessionStore: SessionStore,
    private val authApiService: AuthApiService,
    private val legacyAuthProvider: LegacyAuthProvider,
    private val profileLocalDataSource: ProfileLocalDataSource,
    private val homePreferencesLocalDataSource: HomePreferencesLocalDataSource,
    private val pendingInvitationLocalDataSource: PendingInvitationLocalDataSource,
) : SessionTokenProvider {
    private val mutex = Mutex()

    /** 탈퇴 요청의 응답을 잃은 세션의 id. [exclusively] 안에서만 읽고 쓴다 (account-management research.md R-004). */
    private var unansweredWithdrawalSessionId: String? = null

    fun observeState(): Flow<SessionState> =
        sessionStore
            .observeSession()
            .map { session ->
                when {
                    session != null -> SessionState.Active(type = session.type, id = session.id)
                    legacyAuthProvider.hasSession() -> SessionState.LegacyPending
                    else -> SessionState.None
                }
            }.distinctUntilChanged()

    suspend fun currentState(): SessionState = observeState().first()

    override suspend fun current(): SessionToken? = storedSession()?.toToken()

    override suspend fun refresh(rejected: SessionToken): SessionToken =
        exclusively {
            val session = storedSession()
            if (session == null || session.id != rejected.sessionId) {
                throw authFailure("요청을 보낸 세션이 끝났거나 바뀌었다")
            }
            if (session.accessToken != rejected.accessToken) {
                // 잠금을 기다리는 사이 다른 요청이 이미 갱신했다.
                session.toToken()
            } else {
                (renew(session) ?: expire(session)).toToken()
            }
        }

    suspend fun startGuestSession(): Unit =
        exclusively {
            when {
                storedSession() != null -> Unit
                legacyAuthProvider.hasSession() -> resumeLegacyOrThrow()
                else -> replaceSession(SessionType.GUEST, authApiService.issueGuest())
            }
        }

    suspend fun resumeLegacySession(): Unit =
        exclusively {
            if (storedSession() == null && legacyAuthProvider.hasSession()) resumeLegacy()
        }

    suspend fun login(credential: SocialCredential): Unit =
        exclusively {
            val stored = storedSession()
            check(stored?.type != SessionType.MEMBER) { "이미 회원 세션이 있다" }

            // 이어받지 않고 로그인하면 예전 세션의 기록이 회원에게 옮겨지지 않는다.
            val guest = stored ?: if (legacyAuthProvider.hasSession()) resumeLegacyOrThrow() else null
            val request = LoginRequest(provider = credential.provider.toServerName(), idToken = credential.idToken)
            val tokens =
                if (guest == null) {
                    authApiService.login(request, guestAccessToken = null)
                } else {
                    withRenewal(guest, onFinalRejection = { expire(guest) }) { authApiService.login(request, it) }
                }
            replaceSession(SessionType.MEMBER, tokens)
        }

    suspend fun logout(): Unit =
        exclusively {
            // 갱신이 최종 거부되면 서버에서 이미 끝난 세션이므로 로그아웃된 것과 같다.
            withRenewal(memberSession(), onFinalRejection = {}) { authApiService.logout(it) }
            endSession(SessionEndReason.LOGGED_OUT)
        }

    suspend fun withdraw(): Unit =
        exclusively {
            val session = memberSession()
            withRenewal(
                session,
                // 응답을 잃은 탈퇴가 서버에서 처리됐다면 세션이 없어져 갱신도 거부된다.
                onFinalRejection = { if (unansweredWithdrawalSessionId != session.id) expire(session) },
            ) { accessToken ->
                try {
                    authApiService.withdraw(accessToken)
                } catch (failure: MinoDomainException.Network) {
                    unansweredWithdrawalSessionId = session.id
                    throw failure
                }
            }
            endSession(SessionEndReason.WITHDRAWN)
        }

    suspend fun consumeEndReason(): SessionEndReason? = sessionStore.consumeEndReason()

    /**
     * 세션을 바꾸는 일을 하나씩 돌린다. 잠금을 기다리는 동안은 취소되지만, 시작한 뒤에는 끝까지 마친다
     * — 서버가 바꾼 토큰을 저장하지 못하면 세션을 잃는다 (research.md R-024).
     *
     * [Mutex]는 재진입할 수 없으므로 [block] 안에서 이 클래스의 공개 함수 중 세션을 바꾸는 것을 부르지 않는다.
     */
    private suspend fun <T> exclusively(block: suspend () -> T): T =
        mutex.withLock { withContext(NonCancellable) { block() } }

    private suspend fun storedSession(): StoredSession? = sessionStore.observeSession().first()

    private suspend fun memberSession(): StoredSession =
        checkNotNull(storedSession()?.takeIf { it.type == SessionType.MEMBER }) { "회원 세션이 없다" }

    /** [request]가 만료로 거절되면 갱신하고 한 번 더 보낸다. 갱신이 최종 거부되면 [onFinalRejection]의 값을 돌려준다. */
    private suspend fun <T> withRenewal(
        session: StoredSession,
        onFinalRejection: suspend () -> T,
        request: suspend (accessToken: String) -> T,
    ): T {
        try {
            return request(session.accessToken)
        } catch (failure: MinoDomainException.Http) {
            if (failure.unauthorizedErrorCode() !in RENEWABLE_ERROR_CODES) throw failure
        }
        val renewed = renew(session) ?: return onFinalRejection()
        return request(renewed.accessToken)
    }

    /** 토큰을 갱신해 저장한다. 최종 거부되면 `null`이며, 세션을 끝내는 것은 호출자가 한다. */
    private suspend fun renew(session: StoredSession): StoredSession? {
        val tokens =
            try {
                try {
                    authApiService.refresh(session.refreshToken)
                } catch (_: MinoDomainException.Network) {
                    // 응답만 잃었다면 서버가 직전 토큰을 60초 동안만 받아 주므로 바로 다시 요청한다.
                    authApiService.refresh(session.refreshToken)
                }
            } catch (failure: MinoDomainException.Http) {
                if (failure.unauthorizedErrorCode() == INVALID_REFRESH_TOKEN) return null
                throw failure
            }
        return session
            .copy(accessToken = tokens.accessToken, refreshToken = tokens.refreshToken)
            .also { sessionStore.saveSession(it) }
    }

    /** 예전 세션을 이어받는다. 최종 거부되면 세션을 끝내고 `null`을 돌려준다. */
    private suspend fun resumeLegacy(): StoredSession? {
        val tokens =
            try {
                issueFromLegacy()
            } catch (failure: MinoDomainException) {
                if (!failure.isFinalLegacyRejection()) throw failure
                endSession(SessionEndReason.GUEST_EXPIRED)
                return null
            }
        // 같은 사용자이므로 캐시를 지우지 않는다. 저장하기 전에 앱이 죽어도 다시 이어받을 수 있게 로그아웃은 나중에 한다.
        val session = newSession(SessionType.GUEST, tokens)
        sessionStore.saveSession(session)
        legacyAuthProvider.signOut()
        return session
    }

    private suspend fun resumeLegacyOrThrow(): StoredSession = resumeLegacy() ?: throw authFailure("예전 세션이 최종 거부됐다")

    private suspend fun issueFromLegacy(): AuthTokenResponse =
        try {
            authApiService.issueGuest(legacyAuthProvider.getIdToken(forceRefresh = false))
        } catch (failure: MinoDomainException.Http) {
            if (failure.code != HttpStatusCode.Unauthorized.value) throw failure
            // 만료된 캐시 토큰 하나로 최종 거부를 판정하지 않는다 (research.md R-025).
            authApiService.issueGuest(legacyAuthProvider.getIdToken(forceRefresh = true))
        }

    private suspend fun MinoDomainException.isFinalLegacyRejection(): Boolean =
        when (this) {
            is MinoDomainException.Http -> unauthorizedErrorCode() == UNAUTHORIZED
            is MinoDomainException.Auth -> cause is FirebaseAuthInvalidUserException
            is MinoDomainException.Network -> false
        }

    private suspend fun replaceSession(
        type: SessionType,
        tokens: AuthTokenResponse,
    ) {
        clearLocalCache()
        sessionStore.saveSession(newSession(type, tokens))
    }

    private suspend fun expire(session: StoredSession): Nothing {
        endSession(
            when (session.type) {
                SessionType.GUEST -> SessionEndReason.GUEST_EXPIRED
                SessionType.MEMBER -> SessionEndReason.MEMBER_EXPIRED
            },
        )
        throw authFailure("세션 갱신이 최종 거부됐다")
    }

    private suspend fun endSession(reason: SessionEndReason) {
        // 이어받은 직후 앱이 죽어 남은 예전 세션이 되살아나지 않도록 먼저 로그아웃한다.
        legacyAuthProvider.signOut()
        clearLocalCache()
        clearPendingInvitation(reason)
        sessionStore.endSession(reason)
    }

    /**
     * 세션을 끝내기 **전에** 부른다. 도중에 앱이 죽어도 다음 사용자가 이전 사용자의 초대로 참여하지 않는다.
     * 만료는 사용자가 끝낸 것이 아니므로, 다시 로그인해 참여할 수 있게 초대를 남긴다.
     */
    private suspend fun clearPendingInvitation(reason: SessionEndReason) {
        when (reason) {
            SessionEndReason.LOGGED_OUT, SessionEndReason.WITHDRAWN -> pendingInvitationLocalDataSource.clear()
            SessionEndReason.GUEST_EXPIRED, SessionEndReason.MEMBER_EXPIRED -> Unit
        }
    }

    /** 세션을 기록하기 **전에** 부른다. 도중에 앱이 죽어도 이전 사용자의 값이 새 세션에 보이지 않는다. */
    private suspend fun clearLocalCache() {
        profileLocalDataSource.clearProfile()
        homePreferencesLocalDataSource.clearLastRoomId()
    }

    private fun newSession(
        type: SessionType,
        tokens: AuthTokenResponse,
    ) = StoredSession(
        type = type,
        id = UUID.randomUUID().toString(),
        accessToken = tokens.accessToken,
        refreshToken = tokens.refreshToken,
    )

    private fun StoredSession.toToken() = SessionToken(sessionId = id, accessToken = accessToken)

    private fun SocialLoginProvider.toServerName(): String =
        when (this) {
            SocialLoginProvider.GOOGLE -> "google"
            SocialLoginProvider.KAKAO -> "kakao"
        }

    private fun authFailure(message: String) = MinoDomainException.Auth(IllegalStateException(message))

    /**
     * 401 응답의 `errorCode`. 401이 아니거나 본문을 읽지 못하면 `null`이라 최종 거부로 판정되지 않는다.
     *
     * 게이트웨이가 끼어들면 본문이 JSON이 아닐 수 있다. 삼키는 것은 본문의 변환과 읽기 실패뿐이다.
     */
    private suspend fun MinoDomainException.Http.unauthorizedErrorCode(): String? {
        if (code != HttpStatusCode.Unauthorized.value) return null
        val response = (cause as? ResponseException)?.response ?: return null
        return try {
            response.body<ErrorResponse>().errorCode
        } catch (_: NoTransformationFoundException) {
            null
        } catch (_: ContentConvertException) {
            null
        } catch (_: IOException) {
            null
        }
    }

    private companion object {
        const val UNAUTHORIZED = "UNAUTHORIZED"
        const val INVALID_REFRESH_TOKEN = "INVALID_REFRESH_TOKEN"
        val RENEWABLE_ERROR_CODES = setOf(UNAUTHORIZED, "TOKEN_EXPIRED")
    }
}
