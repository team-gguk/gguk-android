package team.mino.core.domain.usecase

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import team.mino.core.domain.model.Profile
import team.mino.core.domain.model.SessionEndReason
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.model.SocialLoginProvider
import team.mino.core.domain.repository.ProfileRepository
import team.mino.core.domain.repository.SessionRepository
import java.io.IOException

/**
 * 로그인 전후의 서버 user id로 계정을 구분하는 규칙을 고정한다(`docs/specs/login/research.md` R-006).
 *
 * 구분 값은 설계가 정한 이름(`NEW`·`EXISTING`·`UNKNOWN`)으로 비교한다. 설계가 그 타입의 이름은 정하지 않았다.
 */
class LoginUseCaseTest {
    private val sessionRepository = FakeLoginSessionRepository()
    private val profileRepository = FakeLoginProfileRepository(sessionRepository)
    private val login =
        LoginUseCase(
            sessionRepository = sessionRepository,
            profileRepository = profileRepository,
        )

    @Test
    fun `FR-018 로그인 전후의 user id가 같으면 NEW다`() =
        runTest {
            profileRepository.userIdBeforeLogin = { "user-1" }
            profileRepository.userIdAfterLogin = { "user-1" }

            val result = login(credential)

            assertEquals("NEW", result.accountKind.name)
            assertEquals(listOf(credential), sessionRepository.loginRequests)
        }

    @Test
    fun `FR-019 로그인 전후의 user id가 다르면 EXISTING이다`() =
        runTest {
            profileRepository.userIdBeforeLogin = { "guest-1" }
            profileRepository.userIdAfterLogin = { "member-1" }

            assertEquals("EXISTING", login(credential).accountKind.name)
        }

    @Test
    fun `UX-005 로그인 전후 모두 user id가 없으면 같은 계정으로 보지 않고 UNKNOWN이다`() =
        runTest {
            profileRepository.userIdBeforeLogin = { null }
            profileRepository.userIdAfterLogin = { null }

            assertEquals("UNKNOWN", login(credential).accountKind.name)
        }

    @Test
    fun `UX-005 한쪽의 user id만 없으면 UNKNOWN이다`() =
        runTest {
            profileRepository.userIdBeforeLogin = { null }
            profileRepository.userIdAfterLogin = { "member-1" }
            assertEquals("UNKNOWN", login(credential).accountKind.name)

            sessionRepository.reset()
            profileRepository.userIdBeforeLogin = { "guest-1" }
            profileRepository.userIdAfterLogin = { null }
            assertEquals("UNKNOWN", login(credential).accountKind.name)
        }

    @Test
    fun `로그인 전 조회가 실패해도 로그인하고 UNKNOWN을 돌려준다`() =
        runTest {
            profileRepository.userIdBeforeLogin = { throw IOException("조회 실패") }
            profileRepository.userIdAfterLogin = { "member-1" }

            val result = login(credential)

            assertEquals("UNKNOWN", result.accountKind.name)
            assertEquals(listOf(credential), sessionRepository.loginRequests)
        }

    @Test
    fun `로그인 후 조회가 실패해도 로그인은 성공이고 UNKNOWN을 돌려준다`() =
        runTest {
            profileRepository.userIdBeforeLogin = { "guest-1" }
            profileRepository.userIdAfterLogin = { throw IOException("조회 실패") }

            val result = login(credential)

            assertEquals("UNKNOWN", result.accountKind.name)
            assertEquals(listOf(credential), sessionRepository.loginRequests)
        }

    @Test
    fun `로그인 자체의 실패는 그대로 전파한다`() =
        runTest {
            val failure = IOException("로그인 실패")
            sessionRepository.loginFailure = failure

            assertSame(failure, thrownBy { login(credential) })
        }

    @Test
    fun `로그인 전 조회의 취소는 삼키지 않고 로그인하지 않는다`() =
        runTest {
            profileRepository.userIdBeforeLogin = { throw CancellationException("취소") }

            assertTrue(thrownBy { login(credential) } is CancellationException)
            assertEquals(emptyList<SocialCredential>(), sessionRepository.loginRequests)
        }

    @Test
    fun `로그인 후 조회의 취소는 삼키지 않는다`() =
        runTest {
            profileRepository.userIdAfterLogin = { throw CancellationException("취소") }

            assertTrue(thrownBy { login(credential) } is CancellationException)
        }

    private suspend fun thrownBy(block: suspend () -> Unit): Throwable? =
        try {
            block()
            null
        } catch (e: Throwable) {
            e
        }

    private companion object {
        val credential = SocialCredential(provider = SocialLoginProvider.KAKAO, idToken = "id-token")
    }
}

private class FakeLoginSessionRepository : SessionRepository {
    val loginRequests = mutableListOf<SocialCredential>()
    var loginFailure: Throwable? = null
    private var state: SessionState = GUEST

    val isMember: Boolean get() = state == MEMBER

    fun reset() {
        state = GUEST
        loginRequests.clear()
    }

    override fun observeState(): Flow<SessionState> = flowOf(state)

    override suspend fun currentState(): SessionState = state

    override suspend fun login(credential: SocialCredential) {
        loginRequests += credential
        loginFailure?.let { throw it }
        state = MEMBER
    }

    override suspend fun startGuestSession() = error("not used in this test")

    override suspend fun resumeLegacySession() = error("not used in this test")

    override suspend fun logout() = error("not used in this test")

    override suspend fun withdraw() = error("not used in this test")

    override suspend fun consumeEndReason(): SessionEndReason? = error("not used in this test")

    private companion object {
        val GUEST = SessionState.Active(type = SessionType.GUEST, id = "session-guest")
        val MEMBER = SessionState.Active(type = SessionType.MEMBER, id = "session-member")
    }
}

/** 로그인 전인지 후인지에 따라 다른 user id를 답해, 조회 순서가 틀리면 구분 결과가 달라지게 한다. */
private class FakeLoginProfileRepository(
    private val sessionRepository: FakeLoginSessionRepository,
) : ProfileRepository {
    var userIdBeforeLogin: () -> String? = { "user-1" }
    var userIdAfterLogin: () -> String? = { "user-1" }

    override suspend fun currentUserId(): String? =
        if (sessionRepository.isMember) userIdAfterLogin() else userIdBeforeLogin()

    override fun observeProfile(): Flow<Profile?> = error("not used in this test")

    override suspend fun refreshProfile() = error("not used in this test")

    override suspend fun registerProfile(profile: Profile) = error("not used in this test")

    override suspend fun updateProfile(profile: Profile) = error("not used in this test")
}
