package team.mino.core.data.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import team.mino.core.data.datasource.HomePreferencesLocalDataSource
import team.mino.core.data.datasource.HomePreferencesLocalDataSourceImpl
import team.mino.core.data.datasource.PendingInvitationLocalDataSource
import team.mino.core.data.datasource.PendingInvitationLocalDataSourceImpl
import team.mino.core.data.datasource.ProfileEntry
import team.mino.core.data.datasource.ProfileLocalDataSource
import team.mino.core.data.datasource.ProfileLocalDataSourceImpl
import team.mino.core.data.network.service.AuthApiService
import team.mino.core.data.repository.SessionRepositoryImpl
import team.mino.core.data.session.FakeAuthServer.Companion.GUEST
import team.mino.core.data.session.FakeAuthServer.Companion.LOGIN
import team.mino.core.data.session.FakeAuthServer.Companion.LOGOUT
import team.mino.core.data.session.FakeAuthServer.Companion.REFRESH
import team.mino.core.data.session.FakeAuthServer.Companion.WITHDRAW
import team.mino.core.data.session.FakeLegacyAuthProvider.Companion.CACHED_TOKEN
import team.mino.core.data.session.FakeLegacyAuthProvider.Companion.FRESH_TOKEN
import team.mino.core.data.session.FakeLegacyAuthProvider.Companion.SIGN_OUT
import team.mino.core.data.session.FakeSessionStore.Companion.END
import team.mino.core.data.session.FakeSessionStore.Companion.SAVE
import team.mino.core.domain.model.SessionEndReason
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.model.SocialLoginProvider
import team.mino.core.domain.repository.SessionRepository
import team.mino.core.errorhandling.MinoDomainException
import java.io.File

/**
 * 세션의 발급·갱신·이어받기·교체·종료와 저장을 판정한다. 확인할 경우는
 * `docs/specs/anonymous-auth-session/quickstart.md` §1의 `SessionManager`·`SessionStore` 줄이 정한다.
 * 기억한 초대를 지우거나 남기는 경우는 `docs/specs/onboarding-flow/spec.md` FR-030이 정한다.
 *
 * 세션을 바꾸는 동작은 [SessionRepository]로, 갱신은 [SessionTokenProvider]로 부른다. 로컬 캐시는 임시 파일 위의
 * 실제 구현을 써서 지우는 함수의 이름이 아니라 남은 값을 본다.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionManagerTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val testScope = TestScope()

    private val events = mutableListOf<String>()
    private val store = FakeSessionStore(events)
    private val legacy = FakeLegacyAuthProvider(events)
    private val server = FakeAuthServer()

    /** 세션을 쓸 때마다, 그 직전에 캐시가 비어 있었는지. */
    private val cacheClearedBeforeWrite = mutableListOf<Boolean>()

    /** 세션을 쓸 때마다, 그 직전에 남아 있던 초대. */
    private val invitationsBeforeWrite = mutableListOf<String?>()

    private lateinit var profileCache: ProfileLocalDataSource
    private lateinit var homePreferences: HomePreferencesLocalDataSource
    private lateinit var pendingInvitation: PendingInvitationLocalDataSource
    private lateinit var tokenProvider: SessionTokenProvider
    private lateinit var repository: SessionRepository

    @Before
    fun setUp() {
        val cacheDataStore = openDataStore("cache_test.preferences_pb", testScope.backgroundScope)
        profileCache = ProfileLocalDataSourceImpl(cacheDataStore)
        homePreferences = HomePreferencesLocalDataSourceImpl(cacheDataStore)
        pendingInvitation = PendingInvitationLocalDataSourceImpl(cacheDataStore)
        store.onWrite = {
            cacheClearedBeforeWrite += isCacheCleared()
            invitationsBeforeWrite += pendingInvitation.getInviteCode()
        }
        val sessionManager =
            SessionManager(
                sessionStore = store,
                authApiService = AuthApiService(server.client),
                legacyAuthProvider = legacy,
                profileLocalDataSource = profileCache,
                homePreferencesLocalDataSource = homePreferences,
                pendingInvitationLocalDataSource = pendingInvitation,
            )
        tokenProvider = sessionManager
        repository = SessionRepositoryImpl(sessionManager)
    }

    // region 발급과 복원

    @Test
    fun `TS-001 세션이 없으면 신원 증명 없이 비회원 세션을 발급해 저장한다`() =
        testScope.runTest {
            server.reply(GUEST, Reply.Tokens("access-1", "refresh-1"))

            repository.startGuestSession()

            assertNull(server.requests.single().authorization)
            val stored = store.stored!!
            assertEquals("access-1", stored.accessToken)
            assertEquals("refresh-1", stored.refreshToken)
            assertEquals(SessionState.Active(SessionType.GUEST, stored.id), repository.currentState())
        }

    @Test
    fun `TS-003 동시에 여러 번 발급을 요청해도 서버에는 한 번만 요청한다`() =
        testScope.runTest {
            server.reply(GUEST, *Array(CONCURRENT_CALLS) { Reply.Tokens("access-$it", "refresh-$it") })
            val gate = server.holdResponses()

            val calls = List(CONCURRENT_CALLS) { launch { repository.startGuestSession() } }
            gate.arrived.await()
            runCurrent()
            gate.release.complete(Unit)
            calls.joinAll()

            assertEquals(1, server.requestsTo(GUEST).size)
        }

    @Test
    fun `TS-004 세션이 이미 있으면 발급하지 않고 기존 세션을 유지한다`() =
        testScope.runTest {
            store.given(GUEST_SESSION)

            repository.startGuestSession()

            assertTrue(server.requests.isEmpty())
            assertEquals(GUEST_SESSION, store.stored)
        }

    @Test
    fun `TS-006 발급 실패는 기존 도메인 예외로 전파하고 세션은 없는 그대로다`() =
        testScope.runTest {
            server.reply(GUEST, Reply.Offline, Reply.Failure(HttpStatusCode.InternalServerError, "INTERNAL"))

            assertFails<MinoDomainException.Network> { repository.startGuestSession() }
            val http = assertFails<MinoDomainException.Http> { repository.startGuestSession() }

            assertEquals(500, http.code)
            assertEquals(2, server.requests.size)
            assertEquals(SessionState.None, repository.currentState())
        }

    @Test
    fun `TS-023 발급에 실패한 뒤 다시 요청하면 새로 발급한다`() =
        testScope.runTest {
            server.reply(GUEST, Reply.Offline, Reply.Tokens("access-1", "refresh-1"))
            assertFails<MinoDomainException.Network> { repository.startGuestSession() }

            repository.startGuestSession()

            assertEquals("access-1", store.stored?.accessToken)
        }

    @Test
    fun `TS-009 저장된 세션은 네트워크 없이 복원된다`() =
        testScope.runTest {
            for (session in listOf(GUEST_SESSION, MEMBER_SESSION)) {
                store.given(session)

                val expected = SessionState.Active(session.type, session.id)
                assertEquals(expected, repository.currentState())
                assertEquals(expected, repository.observeState().first())
                assertEquals(session.id, tokenProvider.current()?.sessionId)
                assertEquals(session.accessToken, tokenProvider.current()?.accessToken)
            }
            assertTrue(server.requests.isEmpty())
        }

    @Test
    fun `FR-003 꾹 세션이 없으면 내줄 토큰도 없다`() =
        testScope.runTest {
            assertNull(tokenProvider.current())

            legacy.exists = true

            assertNull(tokenProvider.current())
        }

    // endregion

    // region 갱신

    @Test
    fun `FR-012 갱신하면 토큰만 바뀌고 세션의 종류와 id는 그대로다`() =
        testScope.runTest {
            for (session in listOf(GUEST_SESSION, MEMBER_SESSION)) {
                store.given(session)
                server.reply(REFRESH, Reply.Tokens("access-2", "refresh-2"))

                val refreshed = tokenProvider.refresh(session.token())

                assertEquals(session.id, refreshed.sessionId)
                assertEquals("access-2", refreshed.accessToken)
                assertEquals(session.copy(accessToken = "access-2", refreshToken = "refresh-2"), store.stored)
                assertEquals(refreshBody(session.refreshToken), server.requests.last().body)
            }
        }

    @Test
    fun `TS-024 여러 요청이 동시에 거절돼도 갱신은 한 번이고 모두 새 토큰을 받는다`() =
        testScope.runTest {
            store.given(GUEST_SESSION)
            server.reply(REFRESH, *Array(CONCURRENT_CALLS) { Reply.Tokens("access-new-$it", "refresh-new-$it") })
            val gate = server.holdResponses()

            val calls = List(CONCURRENT_CALLS) { async { tokenProvider.refresh(GUEST_SESSION.token()) } }
            gate.arrived.await()
            runCurrent()
            gate.release.complete(Unit)

            assertEquals(setOf("access-new-0"), calls.awaitAll().map { it.accessToken }.toSet())
            assertEquals(1, server.requestsTo(REFRESH).size)
        }

    @Test
    fun `FR-027 갱신이 연결 문제로 실패하면 같은 토큰으로 한 번 더 요청한다`() =
        testScope.runTest {
            store.given(GUEST_SESSION)
            server.reply(REFRESH, Reply.Offline, Reply.Tokens("access-2", "refresh-2"))

            val refreshed = tokenProvider.refresh(GUEST_SESSION.token())

            assertEquals("access-2", refreshed.accessToken)
            assertEquals(List(2) { refreshBody(GUEST_SESSION.refreshToken) }, server.requests.map { it.body })
        }

    @Test
    fun `TS-027 다시 요청해도 연결 문제면 Network를 던지고 세션을 유지한다`() =
        testScope.runTest {
            store.given(GUEST_SESSION)
            fillCache()
            server.reply(REFRESH, Reply.Offline, Reply.Offline)

            assertFails<MinoDomainException.Network> { tokenProvider.refresh(GUEST_SESSION.token()) }

            assertEquals(2, server.requestsTo(REFRESH).size)
            assertUntouched(GUEST_SESSION)
        }

    @Test
    fun `TS-027 최종 거부가 아닌 응답은 다시 요청하지 않고 세션을 유지한다`() =
        testScope.runTest {
            store.given(MEMBER_SESSION)
            fillCache()
            val failures =
                listOf(
                    Reply.Failure(HttpStatusCode.InternalServerError, "INTERNAL"),
                    Reply.Failure(HttpStatusCode.BadRequest, "INVALID_REQUEST"),
                    Reply.Failure(HttpStatusCode.Unauthorized, "UNAUTHORIZED"),
                    Reply.Unreadable(HttpStatusCode.Unauthorized),
                )
            server.reply(REFRESH, *failures.toTypedArray())

            repeat(failures.size) {
                assertFails<MinoDomainException.Http> { tokenProvider.refresh(MEMBER_SESSION.token()) }
            }

            assertEquals(failures.size, server.requestsTo(REFRESH).size)
            assertUntouched(MEMBER_SESSION)
        }

    @Test
    fun `TS-025 갱신이 최종 거부되면 캐시를 먼저 지우고 이유와 초대를 남기며 세션을 끝낸다`() =
        testScope.runTest {
            val cases =
                listOf(
                    GUEST_SESSION to SessionEndReason.GUEST_EXPIRED,
                    MEMBER_SESSION to SessionEndReason.MEMBER_EXPIRED,
                )
            for ((session, reason) in cases) {
                store.given(session)
                fillCache()
                server.reply(REFRESH, FINAL_REJECTION)

                assertFails<MinoDomainException.Auth> { tokenProvider.refresh(session.token()) }

                assertEnded(reason)
            }
        }

    @Test
    fun `EC-012 여러 요청이 동시에 최종 거부돼도 세션은 한 번만 끝난다`() =
        testScope.runTest {
            store.given(GUEST_SESSION)
            server.reply(REFRESH, *Array(CONCURRENT_CALLS) { FINAL_REJECTION })
            val gate = server.holdResponses()

            val calls =
                List(CONCURRENT_CALLS) {
                    async { runCatching { tokenProvider.refresh(GUEST_SESSION.token()) }.exceptionOrNull() }
                }
            gate.arrived.await()
            runCurrent()
            gate.release.complete(Unit)

            assertTrue(calls.awaitAll().all { it is MinoDomainException.Auth })
            assertEquals(1, server.requestsTo(REFRESH).size)
            assertEquals(1, events.count { it == END })
        }

    @Test
    fun `FR-026 세션이 없거나 바뀌었으면 갱신하지 않고 Auth를 던진다`() =
        testScope.runTest {
            assertFails<MinoDomainException.Auth> { tokenProvider.refresh(GUEST_SESSION.token()) }

            store.given(MEMBER_SESSION)
            assertFails<MinoDomainException.Auth> { tokenProvider.refresh(GUEST_SESSION.token()) }

            assertTrue(server.requests.isEmpty())
            assertEquals(MEMBER_SESSION, store.stored)
        }

    @Test
    fun `FR-027 갱신을 부른 쪽이 취소돼도 새 토큰을 저장한다`() =
        testScope.runTest {
            store.given(GUEST_SESSION)
            server.reply(REFRESH, Reply.Tokens("access-2", "refresh-2"))
            val gate = server.holdResponses()

            val call = launch { tokenProvider.refresh(GUEST_SESSION.token()) }
            gate.arrived.await()
            call.cancel()
            gate.release.complete(Unit)
            call.join()

            assertEquals("refresh-2", store.stored?.refreshToken)
        }

    // endregion

    // region 이어받기

    @Test
    fun `TS-030 예전 세션의 토큰으로 이어받고 저장한 뒤에 로그아웃한다`() =
        testScope.runTest {
            legacy.exists = true
            fillCache()
            assertEquals(SessionState.LegacyPending, repository.currentState())
            server.reply(GUEST, Reply.Tokens("access-1", "refresh-1"))

            repository.resumeLegacySession()

            assertEquals("Bearer $CACHED_TOKEN", server.requests.single().authorization)
            assertEquals(listOf(SAVE, SIGN_OUT), events)
            assertEquals(SessionState.Active(SessionType.GUEST, store.stored!!.id), repository.currentState())
            // 같은 사용자이므로 캐시를 지우지 않는다 (data-model.md §4)
            assertCacheKept()
        }

    @Test
    fun `FR-023 예전 세션이 있을 때 발급을 요청하면 새로 만들지 않고 이어받는다`() =
        testScope.runTest {
            legacy.exists = true
            server.reply(GUEST, Reply.Tokens("access-1", "refresh-1"))

            repository.startGuestSession()

            assertEquals("Bearer $CACHED_TOKEN", server.requests.single().authorization)
            assertEquals(SessionType.GUEST, store.stored?.type)
        }

    @Test
    fun `TS-031 이미 꾹 세션이 있으면 예전 세션이 남아 있어도 이어받지 않는다`() =
        testScope.runTest {
            legacy.exists = true
            store.given(GUEST_SESSION)

            repository.resumeLegacySession()

            assertTrue(server.requests.isEmpty())
            assertEquals(SessionState.Active(SessionType.GUEST, GUEST_SESSION.id), repository.currentState())
        }

    @Test
    fun `이어받을 예전 세션이 없으면 아무것도 하지 않는다`() =
        testScope.runTest {
            repository.resumeLegacySession()

            assertTrue(server.requests.isEmpty())
            assertEquals(SessionState.None, repository.currentState())
        }

    @Test
    fun `TS-032 이어받지 못하면 예전 세션을 남기고 새로 발급하지 않는다`() =
        testScope.runTest {
            legacy.exists = true
            server.reply(GUEST, Reply.Offline, Reply.Failure(HttpStatusCode.InternalServerError, "INTERNAL"))

            assertFails<MinoDomainException.Network> { repository.resumeLegacySession() }
            assertFails<MinoDomainException.Http> { repository.resumeLegacySession() }

            assertEquals(List(2) { "Bearer $CACHED_TOKEN" }, server.requests.map { it.authorization })
            assertTrue(events.isEmpty())
            assertEquals(SessionState.LegacyPending, repository.currentState())
        }

    @Test
    fun `TS-032 Firebase가 일시적으로 토큰을 주지 못하면 예전 세션을 남긴다`() =
        testScope.runTest {
            legacy.exists = true

            legacy.tokenError = MinoDomainException.Network(IllegalStateException("연결할 수 없다"))
            assertFails<MinoDomainException.Network> { repository.resumeLegacySession() }
            legacy.tokenError = MinoDomainException.Auth(IllegalStateException("호출 한도 초과"))
            assertFails<MinoDomainException.Auth> { repository.resumeLegacySession() }

            assertTrue(server.requests.isEmpty())
            assertEquals(SessionState.LegacyPending, repository.currentState())
        }

    @Test
    fun `FR-022 서버가 예전 토큰을 거절하면 새로 받은 토큰으로 한 번 더 요청한다`() =
        testScope.runTest {
            legacy.exists = true
            server.reply(GUEST, UNAUTHORIZED, Reply.Tokens("access-1", "refresh-1"))

            repository.resumeLegacySession()

            assertEquals(
                listOf("Bearer $CACHED_TOKEN", "Bearer $FRESH_TOKEN"),
                server.requests.map { it.authorization },
            )
            assertEquals("access-1", store.stored?.accessToken)
        }

    @Test
    fun `EC-016 새로 받은 토큰도 UNAUTHORIZED면 최종 거부로 보고 끝낸다`() =
        testScope.runTest {
            legacy.exists = true
            fillCache()
            server.reply(GUEST, UNAUTHORIZED, UNAUTHORIZED)

            repository.resumeLegacySession()

            assertEquals(2, server.requests.size)
            assertEnded(SessionEndReason.GUEST_EXPIRED)
        }

    @Test
    fun `EC-016 Firebase에 그 사용자가 없으면 최종 거부로 보고 끝낸다`() =
        testScope.runTest {
            legacy.exists = true
            fillCache()
            legacy.tokenError =
                MinoDomainException.Auth(FirebaseAuthInvalidUserException("ERROR_USER_NOT_FOUND", "no user"))

            repository.resumeLegacySession()

            assertTrue(server.requests.isEmpty())
            assertEnded(SessionEndReason.GUEST_EXPIRED)
        }

    @Test
    fun `FR-023 두 번째 거절이 UNAUTHORIZED로 확인되지 않으면 예전 세션을 남긴다`() =
        testScope.runTest {
            legacy.exists = true
            for (second in listOf(TOKEN_EXPIRED, Reply.Unreadable(HttpStatusCode.Unauthorized))) {
                server.reply(GUEST, UNAUTHORIZED, second)

                assertFails<MinoDomainException.Http> { repository.resumeLegacySession() }

                assertTrue(events.isEmpty())
                assertEquals(SessionState.LegacyPending, repository.currentState())
            }
        }

    // endregion

    // region 로그인

    @Test
    fun `FR-024 세션 없이 로그인하면 신원 증명 없이 요청하고 회원 세션을 둔다`() =
        testScope.runTest {
            server.reply(LOGIN, Reply.Tokens("access-m", "refresh-m"))

            repository.login(SocialCredential(SocialLoginProvider.GOOGLE, "social-token"))

            val request = server.requests.single()
            assertNull(request.authorization)
            assertEquals("""{"provider":"google","idToken":"social-token"}""", request.body)
            assertEquals(SessionState.Active(SessionType.MEMBER, store.stored!!.id), repository.currentState())
        }

    @Test
    fun `TS-034 비회원이 로그인하면 캐시를 먼저 지우고 초대는 남긴 채 새 id의 회원 세션으로 바꾼다`() =
        testScope.runTest {
            store.given(GUEST_SESSION)
            fillCache()
            server.reply(LOGIN, Reply.Tokens("access-m", "refresh-m"))

            repository.login(CREDENTIAL)

            val request = server.requests.single()
            assertEquals("Bearer ${GUEST_SESSION.accessToken}", request.authorization)
            assertEquals("""{"provider":"kakao","idToken":"social-token"}""", request.body)
            val stored = store.stored!!
            assertEquals(StoredSession(SessionType.MEMBER, stored.id, "access-m", "refresh-m"), stored)
            assertNotEquals(GUEST_SESSION.id, stored.id)
            assertEquals(listOf(true), cacheClearedBeforeWrite)
            // 로그인한 회원이 이 초대로 참여한다 (onboarding-flow spec.md TS-054)
            assertEquals(INVITE_CODE, pendingInvitation.getInviteCode())
        }

    @Test
    fun `TS-035 로그인에 실패하면 비회원 세션과 캐시를 유지한다`() =
        testScope.runTest {
            store.given(GUEST_SESSION)
            fillCache()
            val failures =
                listOf(
                    Reply.Failure(HttpStatusCode.Unauthorized, "INVALID_SOCIAL_TOKEN"),
                    Reply.Failure(HttpStatusCode.InternalServerError, "INTERNAL"),
                    Reply.Failure(HttpStatusCode.BadGateway, "PROVIDER_UNAVAILABLE"),
                )
            server.reply(LOGIN, Reply.Offline, *failures.toTypedArray())

            assertFails<MinoDomainException.Network> { repository.login(CREDENTIAL) }
            repeat(failures.size) {
                assertFails<MinoDomainException.Http> { repository.login(CREDENTIAL) }
            }

            assertEquals(failures.size + 1, server.requests.size)
            assertUntouched(GUEST_SESSION)
        }

    @Test
    fun `FR-012 비회원 토큰이 만료돼 로그인이 거절되면 갱신하고 한 번 더 요청한다`() =
        testScope.runTest {
            for (rejection in listOf(UNAUTHORIZED, TOKEN_EXPIRED)) {
                store.given(GUEST_SESSION)
                server.reply(LOGIN, rejection, Reply.Tokens("access-m", "refresh-m"))
                server.reply(REFRESH, Reply.Tokens("access-2", "refresh-2"))

                repository.login(CREDENTIAL)

                assertEquals("Bearer access-2", server.requests.last().authorization)
                assertEquals(SessionType.MEMBER, store.stored?.type)
            }
        }

    @Test
    fun `FR-020 로그인 중에 비회원 세션이 최종 거부되면 세션을 끝내고 Auth를 던진다`() =
        testScope.runTest {
            store.given(GUEST_SESSION)
            fillCache()
            server.reply(LOGIN, TOKEN_EXPIRED)
            server.reply(REFRESH, FINAL_REJECTION)

            assertFails<MinoDomainException.Auth> { repository.login(CREDENTIAL) }

            assertEnded(SessionEndReason.GUEST_EXPIRED)
        }

    @Test
    fun `FR-024 응답 전에는 비회원 세션이고 부른 쪽이 취소돼도 회원 세션을 저장한다`() =
        testScope.runTest {
            store.given(GUEST_SESSION)
            server.reply(LOGIN, Reply.Tokens("access-m", "refresh-m"))
            val gate = server.holdResponses()

            val call = launch { repository.login(CREDENTIAL) }
            gate.arrived.await()
            assertEquals(SessionState.Active(SessionType.GUEST, GUEST_SESSION.id), repository.currentState())
            call.cancel()
            gate.release.complete(Unit)
            call.join()

            assertEquals(SessionType.MEMBER, store.stored?.type)
            assertEquals("access-m", store.stored?.accessToken)
        }

    @Test
    fun `TS-038 로그인하는 동안 들어온 이전 세션의 갱신은 기다렸다가 Auth로 끝난다`() =
        testScope.runTest {
            store.given(GUEST_SESSION)
            server.reply(LOGIN, Reply.Tokens("access-m", "refresh-m"))
            val gate = server.holdResponses()

            val login = launch { repository.login(CREDENTIAL) }
            gate.arrived.await()
            val refresh = async { runCatching { tokenProvider.refresh(GUEST_SESSION.token()) }.exceptionOrNull() }
            runCurrent()
            gate.release.complete(Unit)
            login.join()

            assertTrue(refresh.await() is MinoDomainException.Auth)
            assertTrue(server.requestsTo(REFRESH).isEmpty())
            assertEquals("access-m", store.stored?.accessToken)
        }

    // endregion

    // region 로그아웃과 탈퇴

    @Test
    fun `TS-036 로그아웃이 전달되면 캐시와 초대를 먼저 지우고 세션을 끝낸다`() =
        testScope.runTest {
            store.given(MEMBER_SESSION)
            fillCache()
            server.reply(LOGOUT, Reply.Ok)

            repository.logout()

            assertEquals("Bearer ${MEMBER_SESSION.accessToken}", server.requests.single().authorization)
            assertEnded(SessionEndReason.LOGGED_OUT)
            // 계정이 아니라 기기의 값은 남긴다 (research.md R-022)
            assertTrue(homePreferences.isGuideDismissed())
        }

    @Test
    fun `FR-025 로그아웃이나 탈퇴가 전달되지 않으면 세션과 캐시와 초대를 유지한다`() =
        testScope.runTest {
            store.given(MEMBER_SESSION)
            fillCache()
            for ((path, end) in endings()) {
                server.reply(path, Reply.Offline, Reply.Failure(HttpStatusCode.BadGateway, "PROVIDER_UNAVAILABLE"))

                assertFails<MinoDomainException.Network> { end() }
                assertFails<MinoDomainException.Http> { end() }

                assertUntouched(MEMBER_SESSION)
            }
        }

    @Test
    fun `FR-012 토큰이 만료돼 로그아웃이나 탈퇴가 거절되면 갱신하고 한 번 더 요청한다`() =
        testScope.runTest {
            for ((path, end) in endings()) {
                for (rejection in listOf(UNAUTHORIZED, TOKEN_EXPIRED)) {
                    store.given(MEMBER_SESSION)
                    server.reply(path, rejection, Reply.Ok)
                    server.reply(REFRESH, Reply.Tokens("access-2", "refresh-2"))

                    end()

                    assertEquals("Bearer access-2", server.requests.last().authorization)
                    assertEquals(SessionState.None, repository.currentState())
                }
            }
        }

    @Test
    fun `TS-036 서버에서 이미 끝난 세션이면 로그아웃을 성공으로 마친다`() =
        testScope.runTest {
            store.given(MEMBER_SESSION)
            fillCache()
            server.reply(LOGOUT, TOKEN_EXPIRED)
            server.reply(REFRESH, FINAL_REJECTION)

            repository.logout()

            assertEnded(SessionEndReason.LOGGED_OUT)
        }

    @Test
    fun `TS-037 탈퇴가 처리되면 캐시와 초대를 먼저 지우고 세션을 끝낸다`() =
        testScope.runTest {
            store.given(MEMBER_SESSION)
            fillCache()
            server.reply(WITHDRAW, Reply.Ok)

            repository.withdraw()

            assertEquals("Bearer ${MEMBER_SESSION.accessToken}", server.requests.single().authorization)
            assertEnded(SessionEndReason.WITHDRAWN)
        }

    @Test
    fun `FR-020 탈퇴 중에 세션이 최종 거부되면 만료로 끝내고 Auth를 던진다`() =
        testScope.runTest {
            store.given(MEMBER_SESSION)
            fillCache()
            server.reply(WITHDRAW, TOKEN_EXPIRED)
            server.reply(REFRESH, FINAL_REJECTION)

            assertFails<MinoDomainException.Auth> { repository.withdraw() }

            assertEnded(SessionEndReason.MEMBER_EXPIRED)
        }

    @Test
    fun `EC-007 탈퇴의 응답을 잃은 뒤 다시 시도해 최종 거부되면 탈퇴를 마친 것으로 끝낸다`() =
        testScope.runTest {
            store.given(MEMBER_SESSION)
            fillCache()
            server.reply(WITHDRAW, Reply.Offline, TOKEN_EXPIRED)
            server.reply(REFRESH, FINAL_REJECTION)
            assertFails<MinoDomainException.Network> { repository.withdraw() }
            assertUntouched(MEMBER_SESSION)

            repository.withdraw()

            assertEnded(SessionEndReason.WITHDRAWN)
        }

    @Test
    fun `EC-007 토큰을 갱신한 뒤에 탈퇴의 응답을 잃어도 같은 세션으로 기억한다`() =
        testScope.runTest {
            store.given(MEMBER_SESSION)
            server.reply(WITHDRAW, TOKEN_EXPIRED, Reply.Offline, TOKEN_EXPIRED)
            server.reply(REFRESH, Reply.Tokens("access-2", "refresh-2"), FINAL_REJECTION)
            assertFails<MinoDomainException.Network> { repository.withdraw() }

            repository.withdraw()

            assertNull(store.stored)
            assertEquals(SessionEndReason.WITHDRAWN, store.endReason)
        }

    @Test
    fun `R-004 탈퇴가 응답을 받고 실패했으면 다음 최종 거부는 만료로 끝낸다`() =
        testScope.runTest {
            store.given(MEMBER_SESSION)
            server.reply(WITHDRAW, Reply.Failure(HttpStatusCode.BadGateway, "PROVIDER_UNAVAILABLE"), TOKEN_EXPIRED)
            server.reply(REFRESH, FINAL_REJECTION)
            assertFails<MinoDomainException.Http> { repository.withdraw() }

            assertFails<MinoDomainException.Auth> { repository.withdraw() }

            assertEquals(SessionEndReason.MEMBER_EXPIRED, store.endReason)
        }

    @Test
    fun `R-004 탈퇴 요청이 아니라 갱신의 응답을 잃었으면 다음 최종 거부는 만료로 끝낸다`() =
        testScope.runTest {
            store.given(MEMBER_SESSION)
            server.reply(WITHDRAW, TOKEN_EXPIRED, TOKEN_EXPIRED)
            server.reply(REFRESH, Reply.Offline, Reply.Offline, FINAL_REJECTION)
            assertFails<MinoDomainException.Network> { repository.withdraw() }

            assertFails<MinoDomainException.Auth> { repository.withdraw() }

            assertEquals(SessionEndReason.MEMBER_EXPIRED, store.endReason)
        }

    @Test
    fun `R-004 다른 세션이 탈퇴의 응답을 잃은 것은 지금 세션의 최종 거부에 영향을 주지 않는다`() =
        testScope.runTest {
            store.given(MEMBER_SESSION)
            server.reply(WITHDRAW, Reply.Offline, TOKEN_EXPIRED)
            server.reply(REFRESH, FINAL_REJECTION)
            assertFails<MinoDomainException.Network> { repository.withdraw() }

            store.given(MEMBER_SESSION.copy(id = "another-member-session"))
            assertFails<MinoDomainException.Auth> { repository.withdraw() }

            assertEquals(SessionEndReason.MEMBER_EXPIRED, store.endReason)
        }

    @Test
    fun `회원의 로그인과 회원이 아닌 사용자의 로그아웃과 탈퇴는 버그로 드러난다`() =
        testScope.runTest {
            for (session in listOf(null, GUEST_SESSION)) {
                store.given(session)
                assertFails<IllegalStateException> { repository.logout() }
                assertFails<IllegalStateException> { repository.withdraw() }
            }
            store.given(MEMBER_SESSION)
            assertFails<IllegalStateException> { repository.login(CREDENTIAL) }

            assertTrue(server.requests.isEmpty())
        }

    // endregion

    // region 저장

    @Test
    fun `TS-008 저장소를 다시 열어도 같은 세션이 남고 끝낸 세션은 되살아나지 않는다`() =
        testScope.runTest {
            reopenedStore { it.saveSession(MEMBER_SESSION) }
            reopenedStore {
                assertEquals(MEMBER_SESSION, it.observeSession().first())
                it.endSession(SessionEndReason.WITHDRAWN)
            }
            reopenedStore {
                assertNull(it.observeSession().first())
                assertEquals(SessionEndReason.WITHDRAWN, it.consumeEndReason())
            }
        }

    @Test
    fun `EC-019 네 값 중 하나라도 없으면 세션이 없는 것으로 읽는다`() =
        testScope.runTest {
            val dataStore = openDataStore("session_test.preferences_pb", backgroundScope)
            val sessionStore = SessionStoreImpl(dataStore)

            for (key in listOf("session_type", "session_id", "session_access_token", "session_refresh_token")) {
                sessionStore.saveSession(GUEST_SESSION)
                assertEquals(GUEST_SESSION, sessionStore.observeSession().first())

                dataStore.edit { it.remove(stringPreferencesKey(key)) }

                assertNull(key, sessionStore.observeSession().first())
            }
        }

    @Test
    fun `UX-006 끝난 이유는 한 번만 꺼낼 수 있고 새 세션을 저장하면 지워진다`() =
        testScope.runTest {
            val sessionStore = SessionStoreImpl(openDataStore("session_test.preferences_pb", backgroundScope))

            sessionStore.endSession(SessionEndReason.GUEST_EXPIRED)
            assertEquals(SessionEndReason.GUEST_EXPIRED, sessionStore.consumeEndReason())
            assertNull(sessionStore.consumeEndReason())

            sessionStore.endSession(SessionEndReason.LOGGED_OUT)
            sessionStore.saveSession(GUEST_SESSION)
            assertNull(sessionStore.consumeEndReason())
        }

    // endregion

    /** 세션을 끝내는 두 동작과 그 경로. */
    private fun endings(): Map<String, suspend () -> Unit> {
        val logout: suspend () -> Unit = { repository.logout() }
        val withdraw: suspend () -> Unit = { repository.withdraw() }
        return mapOf(LOGOUT to logout, WITHDRAW to withdraw)
    }

    private fun openDataStore(
        name: String,
        scope: CoroutineScope,
    ): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(temporaryFolder.root, name) },
        )

    /** 같은 파일을 새로 연 저장소로 [block]을 돌리고 닫는다. 앱의 재실행을 대신한다. */
    private suspend fun TestScope.reopenedStore(block: suspend (SessionStore) -> Unit) {
        val job = Job()
        val scope = CoroutineScope(backgroundScope.coroutineContext + job)
        block(SessionStoreImpl(openDataStore("session_test.preferences_pb", scope)))
        job.cancelAndJoin()
    }

    private suspend fun fillCache() {
        profileCache.saveProfile(ProfileEntry(nickname = "미노", avatarName = "avatar"))
        homePreferences.setLastRoomId("room-1")
        homePreferences.dismissGuide()
        pendingInvitation.setInviteCode(INVITE_CODE)
    }

    private suspend fun isCacheCleared(): Boolean =
        profileCache.observeProfile().first() == null && homePreferences.getLastRoomId() == null

    private suspend fun assertCacheKept() {
        assertEquals(ProfileEntry(nickname = "미노", avatarName = "avatar"), profileCache.observeProfile().first())
        assertEquals("room-1", homePreferences.getLastRoomId())
        assertEquals(INVITE_CODE, pendingInvitation.getInviteCode())
    }

    /** 세션, 캐시, 예전 세션 어느 것도 건드리지 않았다. */
    private suspend fun assertUntouched(session: StoredSession) {
        assertEquals(session, store.stored)
        assertTrue(events.isEmpty())
        assertCacheKept()
    }

    /**
     * 캐시 삭제와 Firebase 로그아웃을 먼저 마치고 세션을 끝냈다. 초대는 로그아웃과 탈퇴에서만 세션보다 먼저
     * 지우고, 만료에서는 남긴다 (onboarding-flow spec.md TS-068·TS-069·TS-070). [fillCache]를 부른 뒤에 쓴다.
     */
    private suspend fun assertEnded(reason: SessionEndReason) {
        assertEquals(SessionState.None, repository.currentState())
        assertEquals(reason, store.endReason)
        assertEquals(listOf(SIGN_OUT, END), events.takeLast(2))
        assertTrue(cacheClearedBeforeWrite.last())
        val expectedInvitation =
            when (reason) {
                SessionEndReason.LOGGED_OUT, SessionEndReason.WITHDRAWN -> null
                SessionEndReason.GUEST_EXPIRED, SessionEndReason.MEMBER_EXPIRED -> INVITE_CODE
            }
        assertEquals(expectedInvitation, invitationsBeforeWrite.last())
        assertEquals(expectedInvitation, pendingInvitation.getInviteCode())
    }

    private inline fun <reified T : Throwable> assertFails(block: () -> Unit): T {
        val error = runCatching(block).exceptionOrNull()
        assertTrue("${T::class.java.simpleName}을 기대했으나 $error", error is T)
        return error as T
    }

    private fun StoredSession.token() = SessionToken(sessionId = id, accessToken = accessToken)

    private fun refreshBody(refreshToken: String) = """{"refreshToken":"$refreshToken"}"""

    private companion object {
        const val CONCURRENT_CALLS = 5
        const val INVITE_CODE = "INVITE12"

        val GUEST_SESSION = StoredSession(SessionType.GUEST, "guest-id", "access-g", "refresh-g")
        val MEMBER_SESSION = StoredSession(SessionType.MEMBER, "member-id", "access-1", "refresh-1")
        val CREDENTIAL = SocialCredential(SocialLoginProvider.KAKAO, "social-token")

        val UNAUTHORIZED = Reply.Failure(HttpStatusCode.Unauthorized, "UNAUTHORIZED")
        val TOKEN_EXPIRED = Reply.Failure(HttpStatusCode.Unauthorized, "TOKEN_EXPIRED")
        val FINAL_REJECTION = Reply.Failure(HttpStatusCode.Unauthorized, "INVALID_REFRESH_TOKEN")
    }
}
