package team.mino.core.notification

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import team.mino.core.domain.model.Profile
import team.mino.core.domain.model.ProfileAvatar
import team.mino.core.domain.model.SessionEndReason
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.repository.ProfileRepository
import team.mino.core.domain.repository.PushRegistrationRepository
import team.mino.core.domain.repository.SessionRepository
import team.mino.core.domain.usecase.RegisterPushTokenUseCase
import java.io.IOException

/**
 * 세션과 프로필의 변화가 토큰 등록으로 이어지는 때를 판정한다
 * (`docs/specs/push-notification/research.md` R-017).
 *
 * 감시자는 `SessionGuard`처럼 메인 디스패처에서 돈다고 보고, 메인을 테스트 디스패처로 바꿔 가상 시간으로 돌린다.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PushSessionObserverTest {
    private val sessionRepository = FakeSessionRepository()
    private val profileRepository = FakeProfileRepository()
    private val pushRegistrationRepository = FakePushRegistrationRepository()

    private val observer =
        PushSessionObserver(
            sessionRepository = sessionRepository,
            profileRepository = profileRepository,
            registerPushToken = RegisterPushTokenUseCase(pushRegistrationRepository),
        )

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `R-017 시작할 때 이미 세션과 프로필이 있으면 등록하지 않는다`() =
        runTest {
            sessionRepository.state.value = GUEST_SESSION
            profileRepository.profile.value = PROFILE

            observer.start()
            advanceUntilIdle()

            assertEquals(0, pushRegistrationRepository.registerCount)
        }

    @Test
    fun `TS-001 세션이 있는 채 프로필이 생기면 한 번 등록한다`() =
        runTest {
            sessionRepository.state.value = GUEST_SESSION
            observer.start()
            advanceUntilIdle()

            profileRepository.profile.value = PROFILE
            advanceUntilIdle()

            assertEquals(1, pushRegistrationRepository.registerCount)
        }

    @Test
    fun `TS-020 세션이 생겨도 프로필이 없으면 등록하지 않는다`() =
        runTest {
            observer.start()
            advanceUntilIdle()

            sessionRepository.state.value = GUEST_SESSION
            advanceUntilIdle()

            assertEquals(0, pushRegistrationRepository.registerCount)
        }

    @Test
    fun `FR-016 프로필이 있는 채 닉네임만 바뀌면 다시 등록하지 않는다`() =
        runTest {
            sessionRepository.state.value = GUEST_SESSION
            observer.start()
            advanceUntilIdle()
            profileRepository.profile.value = PROFILE
            advanceUntilIdle()

            profileRepository.profile.value = PROFILE.copy(nickname = "새이름")
            advanceUntilIdle()

            assertEquals(1, pushRegistrationRepository.registerCount)
        }

    @Test
    fun `FR-018 로그인으로 세션 id가 바뀌고 프로필이 다시 생기면 등록한다`() =
        runTest {
            sessionRepository.state.value = GUEST_SESSION
            profileRepository.profile.value = PROFILE
            observer.start()
            advanceUntilIdle()

            // 세션을 바꾸기 전에 프로필 캐시를 비우고, 로그인을 마친 뒤 다시 받는다.
            profileRepository.profile.value = null
            advanceUntilIdle()
            sessionRepository.state.value = MEMBER_SESSION
            advanceUntilIdle()
            assertEquals(0, pushRegistrationRepository.registerCount)

            profileRepository.profile.value = PROFILE
            advanceUntilIdle()

            assertEquals(1, pushRegistrationRepository.registerCount)
        }

    @Test
    fun `FR-004 등록이 끝나지 않아도 다음 변화를 받아 등록한다`() =
        runTest {
            pushRegistrationRepository.neverCompletes = true
            sessionRepository.state.value = GUEST_SESSION
            observer.start()
            advanceUntilIdle()
            profileRepository.profile.value = PROFILE
            advanceUntilIdle()
            assertEquals(1, pushRegistrationRepository.registerCount)

            profileRepository.profile.value = null
            advanceUntilIdle()
            sessionRepository.state.value = MEMBER_SESSION
            advanceUntilIdle()
            profileRepository.profile.value = PROFILE
            advanceUntilIdle()

            assertEquals(2, pushRegistrationRepository.registerCount)
        }

    @Test
    fun `R-017 세션 저장소를 읽지 못하면 다시 구독해 이후의 변화를 받는다`() =
        runTest {
            sessionRepository.readFailures = 1
            sessionRepository.state.value = GUEST_SESSION
            observer.start()
            advanceUntilIdle()

            profileRepository.profile.value = PROFILE
            advanceUntilIdle()

            assertEquals(1, pushRegistrationRepository.registerCount)
        }

    private companion object {
        val GUEST_SESSION = SessionState.Active(type = SessionType.GUEST, id = "session-1")
        val MEMBER_SESSION = SessionState.Active(type = SessionType.MEMBER, id = "session-2")
        val PROFILE = Profile(nickname = "미노", avatar = ProfileAvatar.Person1)
    }
}

/** 처음 [readFailures]번의 구독은 저장소를 읽지 못한 것처럼 `IOException`으로 끝난다. */
private class FakeSessionRepository : SessionRepository {
    val state = MutableStateFlow<SessionState>(SessionState.None)
    var readFailures = 0
    private var subscriptionCount = 0

    override fun observeState(): Flow<SessionState> =
        flow {
            subscriptionCount++
            if (subscriptionCount <= readFailures) throw IOException("세션 저장소를 읽지 못했다")
            emitAll(state)
        }

    override suspend fun currentState(): SessionState = state.value

    override suspend fun startGuestSession(): Unit = error("감시자는 세션을 바꾸지 않는다")

    override suspend fun resumeLegacySession(): Unit = error("감시자는 세션을 바꾸지 않는다")

    override suspend fun login(credential: SocialCredential): Unit = error("감시자는 세션을 바꾸지 않는다")

    override suspend fun logout(): Unit = error("감시자는 세션을 바꾸지 않는다")

    override suspend fun withdraw(): Unit = error("감시자는 세션을 바꾸지 않는다")

    override suspend fun consumeEndReason(): SessionEndReason? = error("종료 이유는 로그인 화면이 소비한다")
}

private class FakeProfileRepository : ProfileRepository {
    val profile = MutableStateFlow<Profile?>(null)

    override fun observeProfile(): Flow<Profile?> = profile

    override suspend fun refreshProfile(): Unit = error("감시자는 프로필을 구독만 한다")

    override suspend fun saveProfile(profile: Profile): Unit = error("감시자는 프로필을 구독만 한다")

    override suspend fun currentUserId(): String? = error("감시자는 프로필을 구독만 한다")
}

private class FakePushRegistrationRepository : PushRegistrationRepository {
    var registerCount = 0
    var neverCompletes = false

    override suspend fun registerCurrentToken() {
        registerCount++
        if (neverCompletes) awaitCancellation()
    }
}
