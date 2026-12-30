package team.mino.feature.splash.main.vm

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import team.mino.core.domain.model.InvitationPreview
import team.mino.core.domain.model.OnboardingProgress
import team.mino.core.domain.model.OnboardingStep
import team.mino.core.domain.model.SessionEndReason
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.model.SplashEntry
import team.mino.core.domain.repository.OnboardingProgressRepository
import team.mino.core.domain.repository.ProfileRegistrationRepository
import team.mino.core.domain.repository.PushRegistrationRepository
import team.mino.core.domain.repository.RoomInvitationRepository
import team.mino.core.domain.repository.SessionRepository
import team.mino.core.domain.usecase.JoinRoomByInviteCodeUseCase
import team.mino.core.domain.usecase.RegisterPushTokenUseCase
import team.mino.core.domain.usecase.ResolveSplashEntryUseCase
import team.mino.core.domain.usecase.ResumeLegacySessionUseCase
import team.mino.core.errorhandling.MinoDomainException
import java.io.IOException
import kotlin.reflect.KClass
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * 스플래시의 지연 안내·실패 안내·재시도를 판정한다.
 *
 * 임계(3초·13초)와 안내 간격(10초)은 `data-model.md` §2.1 상태 전이표와
 * `contracts/splash-ui.md` §6·§7이 소유한다. 여기서는 그 값을 가상 시간으로 되짚기만 한다.
 *
 * 안내는 통로가 둘이다 — 도메인 예외는 `DomainErrorEmitter`로 리프 그대로, 시간 임계로 대기를
 * 접은 것은 [SplashSideEffect.EntryTimedOut]으로 나간다(에러 처리 규약 §5). 리프 → 문구 매핑은
 * Route가 가지므로 여기서는 어느 리프가 어느 통로로 몇 번 나가는지만 본다.
 *
 * 확보가 실패하는 시나리오에서는 `advanceUntilIdle`을 쓰지 않는다 — 재시도 루프에 상한이 없어(C-4)
 * 가상 시간이 영원히 전진한다. 같은 이유로 검증이 끝나면 [splash]가 ViewModel의 스코프를 접는다.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SplashViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `3초 안에 진입 지점이 확보되면 스피너가 한 번도 뜨지 않는다`() =
        runTest(testDispatcher) {
            splash(isRegistered = { true }) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE)

                // 확보는 즉시 끝났지만 최소 노출이 남아 있어 아직 전환하지 않는다(FR-005).
                assertTrue(recording.effects.isEmpty())

                advanceTimeBy(TICK)

                assertTrue(recording.states.none { it.isSpinnerVisible })
                assertEquals(listOf(SplashSideEffect.NavigateTo(SplashEntry.Main)), recording.effects)
            }
        }

    @Test
    fun `3초가 지나도 확보되지 않으면 스피너를 노출한다`() =
        runTest(testDispatcher) {
            splash(isRegistered = { awaitCancellation() }) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE)
                assertFalse(recording.isSpinnerVisible)

                advanceTimeBy(TICK)

                assertTrue(recording.isSpinnerVisible)
                assertTrue(recording.effects.isEmpty())
            }
        }

    @Test
    fun `스피너 노출 후 10초가 더 지나도 확보되지 않으면 스피너를 내리고 대기를 접는다`() =
        runTest(testDispatcher) {
            splash(isRegistered = { awaitCancellation() }) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + SPINNER_TIMEOUT)
                assertTrue(recording.isSpinnerVisible)

                advanceTimeBy(TICK)

                assertFalse(recording.isSpinnerVisible)
                // 도메인 예외가 난 것이 아니므로 안내는 SideEffect로만 나간다.
                assertEquals(1, recording.timeoutNotices)
                assertTrue(recording.domainErrors.isEmpty())
                assertTrue(recording.effects.none { it is SplashSideEffect.NavigateTo })
            }
        }

    @Test
    fun `연결 실패는 네트워크 리프 그대로 도메인 에러 통로로 나간다`() =
        runTest(testDispatcher) {
            splash(isRegistered = { throw MinoDomainException.Network(IOException()) }) { recording ->
                advanceTimeBy(TICK)

                assertEquals(listOf(MinoDomainException.Network::class), recording.domainErrorLeaves)
                assertEquals(0, recording.timeoutNotices)
            }
        }

    @Test
    fun `그 밖의 도메인 예외도 리프 그대로 도메인 에러 통로로 나간다`() =
        runTest(testDispatcher) {
            splash(isRegistered = { throw MinoDomainException.Auth(IOException()) }) { auth ->
                splash(isRegistered = { throw MinoDomainException.Http(code = 500, cause = IOException()) }) { http ->
                    advanceTimeBy(TICK)

                    assertEquals(listOf(MinoDomainException.Auth::class), auth.domainErrorLeaves)
                    assertEquals(listOf(MinoDomainException.Http::class), http.domainErrorLeaves)
                }
            }
        }

    @Test
    fun `실패가 이어져도 안내는 10초 간격으로만 나간다`() =
        runTest(testDispatcher) {
            splash(isRegistered = { throw MinoDomainException.Network(IOException()) }) { recording ->
                // t=0에 한 번 나간 뒤 t=3·6·9초의 재시도 실패는 억제된다.
                advanceTimeBy(9500.milliseconds)
                assertEquals(1, recording.domainErrors.size)

                // 간격이 비는 것은 t=10초이므로 그 뒤 첫 재시도(t=12초)에서 다시 나간다.
                advanceTimeBy(3.seconds)

                assertEquals(2, recording.domainErrors.size)
            }
        }

    @Test
    fun `실패한 뒤에도 재시도가 이어지고 확보되면 전환한다`() =
        runTest(testDispatcher) {
            var attempts = 0
            val isRegistered: suspend () -> Boolean = {
                attempts++
                if (attempts < 3) throw MinoDomainException.Network(IOException())
                false
            }

            splash(isRegistered = isRegistered) { recording ->
                // t=0·3초 실패 → t=6초 성공. 최소 노출은 이미 지났으므로 그 자리에서 전환한다.
                advanceTimeBy(RETRY_INTERVAL * 2 + TICK)

                assertEquals(3, recording.judgementCount)
                assertEquals(SplashEntry.Onboarding, recording.navigatedEntry)
                assertFalse(recording.isSpinnerVisible)
            }
        }

    /**
     * 세션 계약 S-3 회귀.
     *
     * 도메인 예외로 매핑되지 않는 실패는 `runCatchingDomain`이 잡지 않고 CEH로 샌다. 재시도 루프가
     * 실패 콜백에만 걸려 있으면 여기서 조용히 끝나 화면이 안내도 재시도도 없이 멈춘다.
     */
    @Test
    fun `도메인 예외로 매핑되지 않는 실패에도 재시도 루프가 끊기지 않는다`() =
        runTest(testDispatcher) {
            splash(isRegistered = { error("매핑되지 않은 실패") }) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + SPINNER_TIMEOUT + TICK)

                // t=0·3·6·9·12초의 다섯 번. 루프가 첫 실패에서 끊겼다면 한 번에 그친다.
                assertEquals(5, recording.judgementCount)
                // 매핑되지 않은 실패는 도메인 에러 통로를 타지 않으므로 13초 임계가 사용자에게 닿는 유일한 안내다.
                assertTrue(recording.domainErrors.isEmpty())
                assertEquals(1, recording.timeoutNotices)
                assertFalse(recording.isSpinnerVisible)
            }
        }

    @Test
    fun `세션이 없으면 확보하지 않고 최소 노출 뒤 로그인 화면으로 보낸다`() =
        runTest(testDispatcher) {
            splash(sessions = FakeSessionRepository(SessionState.None)) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE)
                assertTrue(recording.effects.isEmpty())

                advanceTimeBy(TICK)

                assertEquals(listOf<SplashSideEffect>(SplashSideEffect.NavigateToLogin), recording.effects)
                assertEquals(0, recording.judgementCount)
            }
        }

    /** 로그인 화면이 세션을 확보하고 돌아오면 브랜드 화면을 다시 3초 붙잡지 않고 판정을 이어간다. */
    @Test
    fun `로그인에서 돌아오면 최소 노출 없이 판정을 이어간다`() =
        runTest(testDispatcher) {
            val sessions = FakeSessionRepository(SessionState.None)
            splash(sessions = sessions, isRegistered = { false }) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                sessions.state = ACTIVE
                recording.viewModel.processIntent(SplashIntent.LoginFinished())
                advanceTimeBy(TICK)

                assertEquals(SplashEntry.Onboarding, recording.navigatedEntry)
                assertEquals(1, recording.judgementCount)
            }
        }

    /**
     * 로그인 화면 아래에서 프로세스가 죽었다 살아나면 새 ViewModel에 Start와 LoginFinished가 함께 온다.
     * 세션이 이미 있어 Start도 진입을 돌리므로, 둘 다 돌면 전환이 두 번 나간다.
     */
    @Test
    fun `진입이 돌고 있을 때 로그인 완료가 와도 전환은 한 번만 나간다`() =
        runTest(testDispatcher) {
            splash { recording ->
                recording.viewModel.processIntent(SplashIntent.LoginFinished())
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                assertEquals(1, recording.effects.count { it is SplashSideEffect.NavigateTo })
            }
        }

    /** 위와 같은 복원에서, 방금 둘러보기를 고른 비회원에게 Start가 로그인 화면을 또 열면 안 된다. */
    @Test
    fun `진입이 돌고 있을 때 초대로 온 비회원의 로그인 완료가 오면 로그인을 다시 열지 않는다`() =
        runTest(testDispatcher) {
            splash(inviteCode = INVITE_CODE) { recording ->
                advanceTimeBy(TICK)
                recording.viewModel.processIntent(SplashIntent.LoginFinished(INVITE_CODE))
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                assertEquals(listOf<SplashSideEffect>(SplashSideEffect.NavigateTo(SplashEntry.Main)), recording.effects)
                assertEquals(0, recording.joinCallCount)
            }
        }

    /** 온보딩을 마쳤는지와 무관하다. 판정하기 전에 로그인부터 묻는다. */
    @Test
    fun `초대로 온 비회원은 진입 지점과 무관하게 최소 노출 뒤 로그인 화면으로 보낸다`() =
        runTest(testDispatcher) {
            listOf(true, false).forEach { isRegistered ->
                splash(isRegistered = { isRegistered }, inviteCode = INVITE_CODE) { recording ->
                    advanceTimeBy(MINIMUM_EXPOSURE)
                    assertTrue(recording.effects.isEmpty())

                    advanceTimeBy(TICK)

                    assertEquals(listOf<SplashSideEffect>(SplashSideEffect.NavigateToLogin), recording.effects)
                    assertEquals(0, recording.judgementCount)
                    assertEquals(0, recording.joinCallCount)
                }
            }
        }

    @Test
    fun `예전 세션을 이어받은 비회원도 초대로 왔으면 로그인 화면으로 보낸다`() =
        runTest(testDispatcher) {
            val sessions = FakeSessionRepository(SessionState.LegacyPending) { state = ACTIVE }
            splash(sessions = sessions, inviteCode = INVITE_CODE) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                assertEquals(1, sessions.resumeCount)
                assertEquals(listOf<SplashSideEffect>(SplashSideEffect.NavigateToLogin), recording.effects)
            }
        }

    @Test
    fun `초대로 온 회원은 로그인 없이 참여하고 그 방으로 간다`() =
        runTest(testDispatcher) {
            splash(sessions = FakeSessionRepository(MEMBER), inviteCode = INVITE_CODE) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                assertEquals(
                    listOf<SplashSideEffect>(SplashSideEffect.NavigateTo(SplashEntry.InvitedRoom(INVITED_ROOM_ID))),
                    recording.effects,
                )
                assertEquals(1, recording.joinCallCount)
            }
        }

    @Test
    fun `초대로 온 비회원이 로그인하고 돌아오면 참여하고 그 방으로 간다`() =
        runTest(testDispatcher) {
            val sessions = FakeSessionRepository(ACTIVE)
            splash(sessions = sessions, inviteCode = INVITE_CODE) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                sessions.state = MEMBER
                recording.viewModel.processIntent(SplashIntent.LoginFinished(INVITE_CODE))
                advanceTimeBy(TICK)

                assertEquals(1, recording.joinCallCount)
                assertEquals(SplashEntry.InvitedRoom(INVITED_ROOM_ID), recording.navigatedEntry)
            }
        }

    @Test
    fun `로그인에서 비회원인 채 돌아오면 다시 묻지 않고 참여 없이 진행한다`() =
        runTest(testDispatcher) {
            listOf(true to SplashEntry.Main, false to SplashEntry.Onboarding).forEach { (isRegistered, expected) ->
                splash(isRegistered = { isRegistered }, inviteCode = INVITE_CODE) { recording ->
                    advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                    recording.viewModel.processIntent(SplashIntent.LoginFinished(INVITE_CODE))
                    advanceTimeBy(TICK)

                    assertEquals(1, recording.effects.count { it == SplashSideEffect.NavigateToLogin })
                    assertEquals(expected, recording.navigatedEntry)
                    assertEquals(0, recording.joinCallCount)
                }
            }
        }

    @Test
    fun `진입 판정 도중 세션이 끝나면 오류 안내도 재시도도 없이 로그인으로 보낸다`() =
        runTest(testDispatcher) {
            val sessions = FakeSessionRepository(ACTIVE)
            val endSession: suspend () -> Boolean = {
                sessions.state = SessionState.None
                throw MinoDomainException.Auth(IOException())
            }
            splash(sessions = sessions, isRegistered = endSession) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + RETRY_INTERVAL + TICK)

                assertEquals(listOf<SplashSideEffect>(SplashSideEffect.NavigateToLogin), recording.effects)
                assertTrue(recording.domainErrors.isEmpty())
                assertEquals(1, recording.judgementCount)
            }
        }

    @Test
    fun `세션이 끝난 뒤 로그인에서 돌아오면 새 세션으로 푸시 토큰을 다시 등록한다`() =
        runTest(testDispatcher) {
            val sessions = FakeSessionRepository(ACTIVE)
            var isExpired = true
            val isRegistered: suspend () -> Boolean = {
                if (isExpired) {
                    sessions.state = SessionState.None
                    throw MinoDomainException.Auth(IOException())
                }
                true
            }
            splash(sessions = sessions, isRegistered = isRegistered) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                isExpired = false
                sessions.state = ACTIVE.copy(id = "new-session")
                recording.viewModel.processIntent(SplashIntent.LoginFinished())
                advanceTimeBy(TICK)

                assertEquals(SplashEntry.Main, recording.navigatedEntry)
                assertEquals(2, recording.pushRegistrationCount)
            }
        }

    @Test
    fun `예전 세션이 남아 있으면 이어받은 뒤 로그인 없이 진입한다`() =
        runTest(testDispatcher) {
            val sessions = FakeSessionRepository(SessionState.LegacyPending) { state = ACTIVE }
            splash(sessions = sessions) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                assertEquals(1, sessions.resumeCount)
                assertEquals(listOf<SplashSideEffect>(SplashSideEffect.NavigateTo(SplashEntry.Main)), recording.effects)
            }
        }

    @Test
    fun `이어받기에 실패하면 알리고 성공할 때까지 다시 시도한다`() =
        runTest(testDispatcher) {
            // 도메인 예외로 매핑되지 않는 실패가 섞여도 루프가 이어져야 한다(S-3).
            val sessions = FakeSessionRepository(SessionState.LegacyPending) {
                when (resumeCount) {
                    1 -> throw MinoDomainException.Network(IOException())

                    2 -> error("매핑되지 않은 실패")

                    else -> {
                        state = ACTIVE
                    }
                }
            }
            splash(sessions = sessions) { recording ->
                advanceTimeBy(RETRY_INTERVAL + TICK)
                assertEquals(listOf(MinoDomainException.Network::class), recording.domainErrorLeaves)
                assertTrue(recording.effects.isEmpty())
                assertEquals(0, recording.judgementCount)

                advanceTimeBy(RETRY_INTERVAL)

                assertEquals(3, sessions.resumeCount)
                assertEquals(SplashEntry.Main, recording.navigatedEntry)
            }
        }

    /** 최종 거부는 정상 반환으로도, 상태가 이미 비워진 뒤의 `Auth`로도 올 수 있다. */
    @Test
    fun `이어받기가 최종 거부되면 재시도하지 않고 로그인으로 보낸다`() =
        runTest(testDispatcher) {
            listOf(false, true).forEach { throwsAuth ->
                val sessions = FakeSessionRepository(SessionState.LegacyPending) {
                    state = SessionState.None
                    if (throwsAuth) throw MinoDomainException.Auth(IOException())
                }
                splash(sessions = sessions) { recording ->
                    advanceTimeBy(MINIMUM_EXPOSURE + RETRY_INTERVAL + TICK)

                    assertEquals(listOf<SplashSideEffect>(SplashSideEffect.NavigateToLogin), recording.effects)
                    assertTrue(recording.domainErrors.isEmpty())
                    assertEquals(1, sessions.resumeCount)
                    assertEquals(0, recording.judgementCount)
                }
            }
        }

    /**
     * ViewModel을 세우고 [SplashIntent.Start]까지 보낸 뒤 [assertions]를 부른다.
     *
     * 수집을 인텐트보다 먼저 걸어 둔다 — 채널로 나가는 일회성 신호와 중간 상태는 놓치면 되돌릴 수 없다.
     * 검증이 끝나면 ViewModel의 스코프를 접는다. 상한 없는 재시도 루프를 남겨 두면 `runTest`가
     * 본문 뒤에 스케줄러를 비우는 단계에서 끝나지 않는다.
     */
    private fun TestScope.splash(
        sessions: FakeSessionRepository = FakeSessionRepository(ACTIVE),
        isRegistered: suspend () -> Boolean = { true },
        isOnboardingCompleted: suspend () -> Boolean = { true },
        inviteCode: String? = null,
        assertions: (Recording) -> Unit,
    ) {
        val profiles = FakeProfileRegistrationRepository(isRegistered)
        val pushRegistrations = FakePushRegistrationRepository()
        val invitations = FakeRoomInvitationRepository()
        val viewModel =
            SplashViewModel(
                sessionRepository = sessions,
                resumeLegacySession = ResumeLegacySessionUseCase(sessions),
                resolveSplashEntry =
                    ResolveSplashEntryUseCase(
                        profileRegistrationRepository = profiles,
                        onboardingProgressRepository = FakeOnboardingProgressRepository(isOnboardingCompleted),
                    ),
                joinRoomByInviteCode = JoinRoomByInviteCodeUseCase(invitations),
                registerPushToken = RegisterPushTokenUseCase(pushRegistrations),
            )

        val states = mutableListOf<SplashUiState>()
        val effects = mutableListOf<SplashSideEffect>()
        val domainErrors = mutableListOf<MinoDomainException>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.toList(states) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.sideEffect.toList(effects) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.domainErrors.toList(domainErrors) }

        viewModel.processIntent(SplashIntent.Start(inviteCode))
        try {
            assertions(Recording(viewModel, states, effects, domainErrors, profiles, pushRegistrations, invitations))
        } finally {
            viewModel.viewModelScope.cancel()
        }
    }

    private class Recording(
        val viewModel: SplashViewModel,
        val states: List<SplashUiState>,
        val effects: List<SplashSideEffect>,
        val domainErrors: List<MinoDomainException>,
        private val profiles: FakeProfileRegistrationRepository,
        private val pushRegistrations: FakePushRegistrationRepository,
        private val invitations: FakeRoomInvitationRepository,
    ) {
        val joinCallCount: Int get() = invitations.joinCount

        val isSpinnerVisible: Boolean get() = states.last().isSpinnerVisible

        /** 리프는 값 비교가 되지 않으므로 타입으로 본다. 문구 매핑은 Route가 갖는다. */
        val domainErrorLeaves: List<KClass<out MinoDomainException>>
            get() = domainErrors.map { it::class }

        val timeoutNotices: Int get() = effects.count { it == SplashSideEffect.EntryTimedOut }

        val navigatedEntry: SplashEntry?
            get() = effects.filterIsInstance<SplashSideEffect.NavigateTo>().singleOrNull()?.entry

        /** 진입 판정을 시도한 횟수. */
        val judgementCount: Int get() = profiles.callCount

        val pushRegistrationCount: Int get() = pushRegistrations.callCount
    }

    /** [onResume]은 이어받기의 결과를 [state]에 직접 쓴다. */
    private class FakeSessionRepository(
        var state: SessionState,
        private val onResume: suspend FakeSessionRepository.() -> Unit = { error("이어받을 예전 세션이 없다") },
    ) : SessionRepository {
        var resumeCount: Int = 0
            private set

        override suspend fun currentState(): SessionState = state

        override suspend fun resumeLegacySession() {
            resumeCount++
            onResume()
        }

        override fun observeState(): Flow<SessionState> = error("unused")

        override suspend fun startGuestSession(): Unit = error("스플래시는 비회원 세션을 발급하지 않는다")

        override suspend fun login(credential: SocialCredential): Unit = error("unused")

        override suspend fun logout(): Unit = error("unused")

        override suspend fun withdraw(): Unit = error("unused")

        override suspend fun consumeEndReason(): SessionEndReason? = error("종료 이유는 로그인 화면이 꺼낸다")
    }

    private class FakeProfileRegistrationRepository(
        private val isRegistered: suspend () -> Boolean,
    ) : ProfileRegistrationRepository {
        var callCount: Int = 0
            private set

        override suspend fun isRegistered(): Boolean {
            callCount++
            return isRegistered.invoke()
        }
    }

    /**
     * 진입 판정의 두 번째 근거. 이 화면의 관심사는 확보·지연·실패이지 판정 표가 아니므로
     * 기본값은 완료(`true`)로 둔다 — 등록 여부만으로 [SplashEntry]가 갈리던 때의 기대를 그대로 유지한다.
     * 판정 표 자체는 `:core:domain`의 `ResolveSplashEntryUseCaseTest`가 전수로 고정한다.
     */
    private class FakeOnboardingProgressRepository(
        private val isCompleted: suspend () -> Boolean,
    ) : OnboardingProgressRepository {
        override suspend fun getProgress(): OnboardingProgress = OnboardingProgress(isCompleted = isCompleted.invoke())

        override suspend fun setCurrentStep(step: OnboardingStep) = error("스플래시는 진행 상태를 쓰지 않는다")

        override suspend fun setCreatedRoomId(roomId: String) = error("스플래시는 진행 상태를 쓰지 않는다")

        override suspend fun setInvitedRoomId(roomId: String) = error("스플래시는 진행 상태를 쓰지 않는다")

        override suspend fun markCompleted() = error("스플래시는 진행 상태를 쓰지 않는다")

        /** 프로필이 없을 때 지우는 것은 판정의 일부다. */
        override suspend fun reset() = Unit
    }

    /** 초대 코드가 있는 케이스만 참여를 부른다. 미리보기는 항상 [INVITED_ROOM_ID]로 돌려준다. */
    private class FakeRoomInvitationRepository : RoomInvitationRepository {
        var joinCount: Int = 0
            private set

        override suspend fun issueInviteCode(roomId: String): String = error("이 테스트는 초대 코드 발급을 부르지 않는다")

        override suspend fun previewInvitation(inviteCode: String): InvitationPreview =
            InvitationPreview(INVITED_ROOM_ID)

        override suspend fun joinRoom(
            roomId: String,
            inviteCode: String,
        ) {
            joinCount++
        }
    }

    /**
     * 토큰 등록은 세션 확보 뒤 띄워 두고 기다리지 않는 작업이라 이 화면의 판정(지연·실패·재시도)에
     * 개입하지 않는다. 등록 자체의 동작은 `:core:data`가 검증한다.
     */
    private class FakePushRegistrationRepository : PushRegistrationRepository {
        var callCount: Int = 0
            private set

        override suspend fun registerCurrentToken() {
            callCount++
        }

        override suspend fun discardToken() = Unit
    }

    private companion object {
        val MINIMUM_EXPOSURE = 3.seconds
        val SPINNER_TIMEOUT = 10.seconds
        val RETRY_INTERVAL = 3.seconds
        const val INVITED_ROOM_ID = "invited-room"
        const val INVITE_CODE = "code"

        /** 임계에 걸린 작업이 실행되도록 경계를 막 넘기는 최소 전진. */
        val TICK = 1.milliseconds

        val ACTIVE = SessionState.Active(type = SessionType.GUEST, id = "session")
        val MEMBER = SessionState.Active(type = SessionType.MEMBER, id = "session")
    }
}
