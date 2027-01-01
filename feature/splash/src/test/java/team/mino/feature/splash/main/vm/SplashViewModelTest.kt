package team.mino.feature.splash.main.vm

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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
import team.mino.core.domain.model.OnboardingProgress
import team.mino.core.domain.model.OnboardingStep
import team.mino.core.domain.model.SessionEndReason
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.repository.LastMainTabRepository
import team.mino.core.domain.repository.OnboardingProgressRepository
import team.mino.core.domain.repository.ProfileRegistrationRepository
import team.mino.core.domain.repository.PushRegistrationRepository
import team.mino.core.domain.repository.SessionRepository
import team.mino.core.domain.usecase.RegisterPushTokenUseCase
import team.mino.core.domain.usecase.ResolveLocalSplashEntryUseCase
import team.mino.core.domain.usecase.ResolveSplashEntryUseCase
import team.mino.core.errorhandling.MinoDomainException
import team.mino.core.errorhandling.UncaughtErrorHandler
import java.io.IOException
import kotlin.reflect.KClass
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * 상태와 사이드 이펙트의 뜻은 `docs/specs/splash-screen/data-model.md` §3이,
 * 시간과 전환의 규칙은 `docs/specs/splash-screen/contracts/splash-ui.md` §3·§4가 소유한다.
 * 도착지의 판정표는 `:core:domain`의 `ResolveSplashEntryUseCaseTest`가 확인한다.
 *
 * 판정이 끝나지 않는 시나리오에서는 `advanceUntilIdle`을 쓰지 않는다. 재시도에 상한이 없어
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
    fun `TS-001 메인으로 정해져도 3초를 채운 뒤 한 번만 전환한다`() =
        runTest(testDispatcher) {
            splash { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE)
                assertTrue(recording.effects.isEmpty())

                advanceTimeBy(TICK)
                assertEquals(listOf(SplashSideEffect.OpenMain(startTab = null)), recording.effects)

                advanceTimeBy(LONG_AFTER)
                assertEquals(1, recording.effects.size)
            }
        }

    @Test
    fun `TS-002 프로필이 없으면 3초를 채운 뒤 온보딩을 연다`() =
        runTest(testDispatcher) {
            splash(isRegistered = { false }) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE)
                assertTrue(recording.effects.isEmpty())

                advanceTimeBy(TICK)
                assertEquals(listOf(SplashSideEffect.OpenOnboarding(fromInviteLink = false)), recording.effects)
            }
        }

    @Test
    fun `TS-018 세션이 없으면 3초를 채운 뒤 로그인 화면을 연다`() =
        runTest(testDispatcher) {
            splash(sessions = FakeSessionRepository(SessionState.None)) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE)
                assertTrue(recording.effects.isEmpty())

                advanceTimeBy(TICK)
                assertEquals(listOf(SplashSideEffect.OpenLogin(hasInvite = false)), recording.effects)
                assertEquals(0, recording.pushRegistrationCount)
            }
        }

    @Test
    fun `TS-006 도착지가 3초 안에 정해지면 스피너와 실패 안내가 한 번도 없다`() =
        runTest(testDispatcher) {
            splash(
                isRegistered = {
                    delay(JUST_IN_TIME)
                    true
                },
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                assertEquals(listOf(SplashSideEffect.OpenMain(startTab = null)), recording.effects)
                assertTrue(recording.states.none { it.isSpinnerVisible })
                assertTrue(recording.domainErrors.isEmpty())
            }
        }

    @Test
    fun `FR-004 메인을 열 때 마지막에 보던 탭을 그대로 싣는다`() =
        runTest(testDispatcher) {
            splash(lastTab = LAST_TAB) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                assertEquals(listOf(SplashSideEffect.OpenMain(startTab = LAST_TAB)), recording.effects)
            }
        }

    @Test
    fun `EC-001 마지막 탭을 읽지 못해도 멈추지 않고 메인을 홈에서 연다`() =
        runTest(testDispatcher) {
            val failure = IOException()
            splash(lastTab = LAST_TAB, lastTabFailure = failure) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                assertEquals(listOf<Throwable>(failure), recording.uncaughtErrors)
                assertEquals(listOf(SplashSideEffect.OpenMain(startTab = null)), recording.effects)
            }
        }

    @Test
    fun `TS-016 온보딩을 마친 기록이 있으면 답이 없어도 3초에 스피너 없이 마지막 탭을 연다`() =
        runTest(testDispatcher) {
            splash(
                isRegistered = { awaitCancellation() },
                progress = COMPLETED,
                lastTab = LAST_TAB,
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE)
                assertTrue(recording.effects.isEmpty())

                advanceTimeBy(TICK)
                assertEquals(listOf(SplashSideEffect.OpenMain(startTab = LAST_TAB)), recording.effects)
                assertTrue(recording.states.none { it.isSpinnerVisible })
                assertTrue(recording.domainErrors.isEmpty())
            }
        }

    @Test
    fun `TS-016 온보딩을 마친 기록이 있으면 인터넷이 끊겨도 3초에 안내 없이 마지막 탭을 연다`() =
        runTest(testDispatcher) {
            splash(
                isRegistered = { throw MinoDomainException.Network(IOException()) },
                progress = COMPLETED,
                lastTab = LAST_TAB,
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                assertEquals(listOf(SplashSideEffect.OpenMain(startTab = LAST_TAB)), recording.effects)
                assertTrue(recording.states.none { it.isSpinnerVisible })
                assertTrue(recording.domainErrors.isEmpty())
            }
        }

    @Test
    fun `FR-011 마친 기록으로 메인을 연 뒤에는 판정을 그만둬 늦은 답이 도착지와 기록을 바꾸지 않는다`() =
        runTest(testDispatcher) {
            splash(
                isRegistered = {
                    delay(MINIMUM_EXPOSURE + 1.seconds)
                    false
                },
                progress = COMPLETED,
            ) { recording ->
                advanceTimeBy(LONG_AFTER)

                assertEquals(listOf(SplashSideEffect.OpenMain(startTab = null)), recording.effects)
                assertEquals(COMPLETED, recording.progress)
            }
        }

    @Test
    fun `TS-003-2 온보딩을 마친 기록이 있어도 3초 안에 프로필이 없다고 확인되면 온보딩을 연다`() =
        runTest(testDispatcher) {
            splash(
                isRegistered = {
                    delay(JUST_IN_TIME)
                    false
                },
                progress = COMPLETED,
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                assertEquals(listOf(SplashSideEffect.OpenOnboarding(fromInviteLink = false)), recording.effects)
            }
        }

    @Test
    fun `FR-010 지금 세션으로 마친 기록이 없으면 3초에 스피너를 띄우고 답이 온 때 전환한다`() =
        runTest(testDispatcher) {
            listOf(OnboardingProgress(), COMPLETED.copy(sessionId = "previous-session")).forEach { progress ->
                splash(
                    isRegistered = {
                        delay(MINIMUM_EXPOSURE + 1.seconds)
                        true
                    },
                    progress = progress,
                ) { recording ->
                    advanceTimeBy(MINIMUM_EXPOSURE)
                    assertFalse(recording.isSpinnerVisible)

                    advanceTimeBy(TICK)
                    assertTrue(recording.isSpinnerVisible)
                    assertTrue(recording.effects.isEmpty())

                    advanceTimeBy(1.seconds)
                    assertFalse(recording.isSpinnerVisible)
                    assertEquals(listOf(SplashSideEffect.OpenMain(startTab = null)), recording.effects)
                }
            }
        }

    @Test
    fun `FR-010 3초에 온보딩 기록을 읽지 못해도 멈추지 않고 서버의 답이 온 때 전환한다`() =
        runTest(testDispatcher) {
            val failure = IOException()
            splash(
                isRegistered = {
                    delay(MINIMUM_EXPOSURE + 1.seconds)
                    true
                },
                progress = COMPLETED,
                firstProgressReadFailure = failure,
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)
                assertEquals(listOf<Throwable>(failure), recording.uncaughtErrors)
                assertTrue(recording.isSpinnerVisible)
                assertTrue(recording.effects.isEmpty())

                advanceTimeBy(1.seconds)
                assertFalse(recording.isSpinnerVisible)
                assertEquals(listOf(SplashSideEffect.OpenMain(startTab = null)), recording.effects)
            }
        }

    @Test
    fun `FR-004 로그인에서 돌아오면 3초를 다시 기다리지 않고 판정해 마지막 탭이 아니라 홈을 연다`() =
        runTest(testDispatcher) {
            SessionType.entries.forEach { type ->
                val sessions = FakeSessionRepository(SessionState.None)
                splash(sessions = sessions, lastTab = LAST_TAB) { recording ->
                    advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                    sessions.state = SessionState.Active(type = type, id = SESSION_ID)
                    recording.viewModel.processIntent(SplashIntent.LoginFinished)
                    advanceTimeBy(TICK)

                    assertEquals(
                        listOf(
                            SplashSideEffect.OpenLogin(hasInvite = false),
                            SplashSideEffect.OpenMain(startTab = null),
                        ),
                        recording.effects,
                    )
                }
            }
        }

    @Test
    fun `FR-003 로그인에서 돌아왔는데 프로필이 없으면 온보딩을 연다`() =
        runTest(testDispatcher) {
            val sessions = FakeSessionRepository(SessionState.None)
            splash(sessions = sessions, isRegistered = { false }) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                sessions.state = ACTIVE
                recording.viewModel.processIntent(SplashIntent.LoginFinished)
                advanceTimeBy(TICK)

                assertEquals(SplashSideEffect.OpenOnboarding(fromInviteLink = false), recording.effects.last())
            }
        }

    @Test
    fun `FR-012 로그인에서 세션 없이 돌아오면 로그인 화면을 다시 연다`() =
        runTest(testDispatcher) {
            splash(sessions = FakeSessionRepository(SessionState.None)) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                recording.viewModel.processIntent(SplashIntent.LoginFinished)
                advanceTimeBy(TICK)

                assertEquals(List(2) { SplashSideEffect.OpenLogin(hasInvite = false) }, recording.effects)
            }
        }

    /** 로그인 화면 아래에서 프로세스가 죽었다 살아나면 새 ViewModel에 두 Intent가 함께 온다. */
    @Test
    fun `R-030 판정하는 중에 로그인에서 돌아와도 한 번만 전환하고 홈을 연다`() =
        runTest(testDispatcher) {
            splash(lastTab = LAST_TAB) { recording ->
                recording.viewModel.processIntent(SplashIntent.LoginFinished)
                advanceTimeBy(LONG_AFTER)

                assertEquals(listOf(SplashSideEffect.OpenMain(startTab = null)), recording.effects)
            }
        }

    /** 규칙은 `docs/specs/anonymous-auth-session/research.md` R-023이 소유한다. */
    @Test
    fun `세션이 끝나 다시 열렸으면 로그인 화면으로 갈 때만 3초를 생략한다`() =
        runTest(testDispatcher) {
            val start = SplashIntent.Start(skipsMinimumExposure = true)

            splash(sessions = FakeSessionRepository(SessionState.None), start = start) { recording ->
                advanceTimeBy(TICK)
                assertEquals(listOf(SplashSideEffect.OpenLogin(hasInvite = false)), recording.effects)
            }
            splash(start = start) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE)
                assertTrue(recording.effects.isEmpty())

                advanceTimeBy(TICK)
                assertEquals(listOf(SplashSideEffect.OpenMain(startTab = null)), recording.effects)
            }
        }

    @Test
    fun `TS-020 판정하는 중에 세션이 끝나면 실패를 알리지 않고 로그인 화면을 연다`() =
        runTest(testDispatcher) {
            val sessions = FakeSessionRepository(ACTIVE)
            splash(
                sessions = sessions,
                isRegistered = {
                    sessions.state = SessionState.None
                    throw MinoDomainException.Auth(IOException())
                },
                progress = COMPLETED,
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                assertEquals(listOf(SplashSideEffect.OpenLogin(hasInvite = false)), recording.effects)
                assertTrue(recording.domainErrors.isEmpty())
            }
        }

    @Test
    fun `TS-021 예전 세션은 이어받은 뒤 로그인 화면 없이 메인을 연다`() =
        runTest(testDispatcher) {
            val sessions = FakeSessionRepository(SessionState.LegacyPending) { state = ACTIVE }
            splash(sessions = sessions) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                assertEquals(1, sessions.resumeCount)
                assertEquals(listOf(SplashSideEffect.OpenMain(startTab = null)), recording.effects)
            }
        }

    /** 매핑되지 않은 실패는 도메인 예외를 받는 자리로 오지 않는다. 재시도가 거기에만 묶이면 끊긴다(R-013). */
    @Test
    fun `FR-010 도메인 예외든 아니든 실패하면 3초마다 다시 판정하고 정해지면 전환한다`() =
        runTest(testDispatcher) {
            var attempts = 0
            splash(
                isRegistered = {
                    when (++attempts) {
                        1 -> throw MinoDomainException.Network(IOException())
                        2 -> error("매핑되지 않은 실패")
                        else -> true
                    }
                },
            ) { recording ->
                advanceTimeBy(RETRY_INTERVAL * 2)
                assertTrue(recording.effects.isEmpty())

                advanceTimeBy(TICK)
                assertEquals(3, attempts)
                assertEquals(listOf(SplashSideEffect.OpenMain(startTab = null)), recording.effects)
                assertFalse(recording.isSpinnerVisible)
            }
        }

    @Test
    fun `FR-008 FR-009 판정에 실패하면 받은 도메인 예외를 바꾸지 않고 알린다`() =
        runTest(testDispatcher) {
            listOf(
                MinoDomainException.Network(IOException()),
                MinoDomainException.Auth(IOException()),
                MinoDomainException.Http(code = 500, cause = IOException()),
            ).forEach { failure ->
                splash(isRegistered = { throw failure }) { recording ->
                    advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                    assertEquals(listOf<KClass<*>>(failure::class), recording.domainErrors.map { it::class })
                    assertTrue(recording.effects.isEmpty())
                }
            }
        }

    @Test
    fun `TS-007 EC-003 답이 늦을 뿐이면 스피너만 계속 보이고 실패를 알리지 않는다`() =
        runTest(testDispatcher) {
            splash(isRegistered = { awaitCancellation() }) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)
                assertTrue(recording.isSpinnerVisible)

                advanceTimeBy(LONG_AFTER)
                assertEquals(listOf(false, true), recording.states.map { it.isSpinnerVisible })
                assertTrue(recording.domainErrors.isEmpty())
                assertTrue(recording.effects.isEmpty())
            }
        }

    @Test
    fun `TS-012 EC-004 확인에 계속 실패하면 스피너를 끄지 않고 어디로도 넘어가지 않은 채 다시 시도한다`() =
        runTest(testDispatcher) {
            var attempts = 0
            splash(
                isRegistered = {
                    attempts++
                    throw MinoDomainException.Network(IOException())
                },
            ) { recording ->
                advanceTimeBy(RETRY_INTERVAL * 5 + TICK)

                assertEquals(6, attempts)
                assertEquals(listOf(false, true), recording.states.map { it.isSpinnerVisible })
                assertTrue(recording.effects.isEmpty())
            }
        }

    @Test
    fun `TS-014 인터넷이 돌아오면 아무것도 누르지 않아도 다음 시도에서 전환한다`() =
        runTest(testDispatcher) {
            var isOnline = false
            splash(
                isRegistered = {
                    if (!isOnline) throw MinoDomainException.Network(IOException())
                    true
                },
            ) { recording ->
                advanceTimeBy(LONG_AFTER)
                assertTrue(recording.effects.isEmpty())

                isOnline = true
                advanceTimeBy(RETRY_INTERVAL + TICK)
                assertEquals(listOf(SplashSideEffect.OpenMain(startTab = null)), recording.effects)
                assertFalse(recording.isSpinnerVisible)
            }
        }

    @Test
    fun `EC-008 3초 전에 실패했으면 3초에 다음 시도를 기다리지 않고 알린다`() =
        runTest(testDispatcher) {
            var attempts = 0
            splash(
                isRegistered = {
                    if (++attempts > 1) awaitCancellation()
                    delay(1.seconds)
                    throw MinoDomainException.Network(IOException())
                },
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE)
                assertTrue(recording.domainErrors.isEmpty())
                assertFalse(recording.isSpinnerVisible)

                advanceTimeBy(TICK)
                assertEquals(1, attempts)
                assertEquals(
                    listOf<KClass<*>>(MinoDomainException.Network::class),
                    recording.domainErrors.map { it::class },
                )
                assertTrue(recording.isSpinnerVisible)

                advanceTimeBy(LONG_AFTER)
                assertEquals(1, recording.domainErrors.size)
            }
        }

    @Test
    fun `FR-009 3초가 지난 뒤에 처음 실패하면 그때 바로 알린다`() =
        runTest(testDispatcher) {
            splash(
                isRegistered = {
                    delay(MINIMUM_EXPOSURE + 1.seconds)
                    throw MinoDomainException.Http(code = 500, cause = IOException())
                },
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + 1.seconds)
                assertTrue(recording.domainErrors.isEmpty())

                advanceTimeBy(TICK)
                assertEquals(1, recording.domainErrors.size)
                assertTrue(recording.isSpinnerVisible)
            }
        }

    /** 간격은 실패한 때가 아니라 안내가 뜬 때(3초)부터 잰다. */
    @Test
    fun `TS-015 실패가 이어져도 직전 안내에서 10초가 지나기 전에는 다시 알리지 않는다`() =
        runTest(testDispatcher) {
            splash(isRegistered = { throw MinoDomainException.Network(IOException()) }) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE)
                assertTrue(recording.domainErrors.isEmpty())

                advanceTimeBy(NOTICE_INTERVAL)
                assertEquals(1, recording.domainErrors.size)

                advanceTimeBy(NOTICE_INTERVAL)
                assertEquals(2, recording.domainErrors.size)
            }
        }

    @Test
    fun `EC-005 안내가 떠 있는 동안 도착지가 정해지면 기다리지 않고 바로 전환한다`() =
        runTest(testDispatcher) {
            var attempts = 0
            splash(
                isRegistered = {
                    if (++attempts == 1) throw MinoDomainException.Network(IOException())
                    delay(1.seconds)
                    true
                },
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)
                assertEquals(1, recording.domainErrors.size)
                assertTrue(recording.effects.isEmpty())

                advanceTimeBy(1.seconds)
                assertEquals(listOf(SplashSideEffect.OpenMain(startTab = null)), recording.effects)
                assertFalse(recording.isSpinnerVisible)
            }
        }

    @Test
    fun `TS-022 예전 세션을 이어받지 못하면 온보딩을 마쳤어도 머물며 알리고 이어받은 뒤 메인을 연다`() =
        runTest(testDispatcher) {
            val sessions =
                FakeSessionRepository(SessionState.LegacyPending) {
                    when (resumeCount) {
                        1 -> throw MinoDomainException.Network(IOException())
                        2 -> error("매핑되지 않은 실패")
                        else -> state = ACTIVE
                    }
                }
            splash(sessions = sessions, progress = COMPLETED.copy(sessionId = null)) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)
                assertEquals(1, recording.domainErrors.size)
                assertTrue(recording.isSpinnerVisible)

                advanceTimeBy(RETRY_INTERVAL - TICK)
                assertEquals(2, sessions.resumeCount)
                assertTrue(recording.effects.isEmpty())
                assertTrue(recording.isSpinnerVisible)

                advanceTimeBy(TICK)
                assertEquals(3, sessions.resumeCount)
                assertEquals(listOf(SplashSideEffect.OpenMain(startTab = null)), recording.effects)
            }
        }

    @Test
    fun `푸시 토큰은 판정을 다시 해도 한 번만 등록하고 전환이 등록을 기다리지 않는다`() =
        runTest(testDispatcher) {
            var attempts = 0
            splash(
                isRegistered = {
                    if (++attempts == 1) throw MinoDomainException.Network(IOException())
                    true
                },
                registerToken = { awaitCancellation() },
            ) { recording ->
                advanceTimeBy(RETRY_INTERVAL + TICK)

                assertEquals(2, attempts)
                assertEquals(listOf(SplashSideEffect.OpenMain(startTab = null)), recording.effects)
                assertEquals(1, recording.pushRegistrationCount)
            }
        }

    @Test
    fun `세션이 끝난 뒤 로그인에서 돌아오면 새 세션으로 푸시 토큰을 다시 등록한다`() =
        runTest(testDispatcher) {
            val sessions = FakeSessionRepository(ACTIVE)
            splash(
                sessions = sessions,
                isRegistered = {
                    if (sessions.state == ACTIVE) {
                        delay(1.seconds)
                        sessions.state = SessionState.None
                        throw MinoDomainException.Auth(IOException())
                    }
                    true
                },
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)
                assertEquals(1, recording.pushRegistrationCount)

                sessions.state = ACTIVE.copy(id = "new-session")
                recording.viewModel.processIntent(SplashIntent.LoginFinished)
                advanceTimeBy(TICK)

                assertEquals(2, recording.pushRegistrationCount)
            }
        }

    /**
     * ViewModel을 만들고 [start]를 보낸 뒤 [assertions]를 부른다. 한 번뿐인 신호와 중간 상태를 놓치지 않게
     * 수집을 먼저 건다.
     *
     * [UncaughtErrorHandler]는 프로세스 전역 채널이라 받지 않은 예외가 버퍼에 남아 다음 테스트로 샌다.
     * 여기서 모두 받고, 다음 호출의 예외를 가로채지 않게 끝날 때 수집을 접는다.
     */
    private fun TestScope.splash(
        sessions: FakeSessionRepository = FakeSessionRepository(ACTIVE),
        isRegistered: suspend () -> Boolean = { true },
        progress: OnboardingProgress = OnboardingProgress(),
        firstProgressReadFailure: IOException? = null,
        lastTab: String? = null,
        lastTabFailure: IOException? = null,
        registerToken: suspend () -> Unit = {},
        start: SplashIntent.Start = SplashIntent.Start(),
        assertions: (Recording) -> Unit,
    ) {
        val onboardingProgress = FakeOnboardingProgressRepository(progress, sessions, firstProgressReadFailure)
        val pushRegistrations = FakePushRegistrationRepository(registerToken)
        val viewModel =
            SplashViewModel(
                sessionRepository = sessions,
                resolveSplashEntry =
                    ResolveSplashEntryUseCase(
                        sessionRepository = sessions,
                        profileRegistrationRepository = FakeProfileRegistrationRepository(isRegistered),
                        onboardingProgressRepository = onboardingProgress,
                    ),
                resolveLocalSplashEntry =
                    ResolveLocalSplashEntryUseCase(
                        sessionRepository = sessions,
                        onboardingProgressRepository = onboardingProgress,
                    ),
                lastMainTabRepository = FakeLastMainTabRepository(lastTab, lastTabFailure),
                registerPushToken = RegisterPushTokenUseCase(pushRegistrations),
            )

        val states = mutableListOf<SplashUiState>()
        val effects = mutableListOf<SplashSideEffect>()
        val domainErrors = mutableListOf<MinoDomainException>()
        val uncaughtErrors = mutableListOf<Throwable>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.toList(states) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.sideEffect.toList(effects) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.domainErrors.toList(domainErrors) }
        val uncaughtErrorCollection =
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                UncaughtErrorHandler.errors.toList(uncaughtErrors)
            }

        viewModel.processIntent(start)
        try {
            assertions(
                Recording(
                    viewModel = viewModel,
                    states = states,
                    effects = effects,
                    domainErrors = domainErrors,
                    uncaughtErrors = uncaughtErrors,
                    onboardingProgress = onboardingProgress,
                    pushRegistrations = pushRegistrations,
                ),
            )
        } finally {
            viewModel.viewModelScope.cancel()
            uncaughtErrorCollection.cancel()
        }
    }

    private class Recording(
        val viewModel: SplashViewModel,
        val states: List<SplashUiState>,
        val effects: List<SplashSideEffect>,
        val domainErrors: List<MinoDomainException>,
        val uncaughtErrors: List<Throwable>,
        private val onboardingProgress: FakeOnboardingProgressRepository,
        private val pushRegistrations: FakePushRegistrationRepository,
    ) {
        val isSpinnerVisible: Boolean get() = states.last().isSpinnerVisible

        val progress: OnboardingProgress get() = onboardingProgress.current

        val pushRegistrationCount: Int get() = pushRegistrations.callCount
    }

    /** [onResume]은 이어받기의 결과를 [state]에 직접 쓴다. */
    private class FakeSessionRepository(
        initialState: SessionState,
        private val onResume: FakeSessionRepository.() -> Unit = { error("이어받을 예전 세션이 없다") },
    ) : SessionRepository {
        private val states = MutableStateFlow(initialState)

        var state: SessionState by states::value

        var resumeCount: Int = 0
            private set

        override fun observeState(): Flow<SessionState> = states

        override suspend fun currentState(): SessionState = state

        override suspend fun resumeLegacySession() {
            resumeCount++
            onResume()
        }

        override suspend fun startGuestSession(): Unit = error("스플래시는 비회원 세션을 만들지 않는다")

        override suspend fun login(credential: SocialCredential): Unit = error("스플래시가 부르지 않는 함수다")

        override suspend fun logout(): Unit = error("스플래시가 부르지 않는 함수다")

        override suspend fun withdraw(): Unit = error("스플래시가 부르지 않는 함수다")

        override suspend fun consumeEndReason(): SessionEndReason? = error("끝난 이유는 로그인 화면이 꺼낸다")
    }

    private class FakeProfileRegistrationRepository(
        private val answer: suspend () -> Boolean,
    ) : ProfileRegistrationRepository {
        override suspend fun isRegistered(): Boolean = answer()
    }

    /** [firstReadFailure]가 있으면 첫 읽기만 그 예외로 실패한다. */
    private class FakeOnboardingProgressRepository(
        initialProgress: OnboardingProgress,
        private val sessions: FakeSessionRepository,
        firstReadFailure: IOException?,
    ) : OnboardingProgressRepository {
        var current: OnboardingProgress = initialProgress
            private set

        private var pendingReadFailure: IOException? = firstReadFailure

        override suspend fun getProgress(): OnboardingProgress {
            pendingReadFailure?.let { failure ->
                pendingReadFailure = null
                throw failure
            }
            return current
        }

        override suspend fun markCompleted() {
            val session = sessions.state as? SessionState.Active ?: return
            current = current.copy(isCompleted = true, sessionId = session.id)
        }

        override suspend fun reset() {
            current = OnboardingProgress()
        }

        override suspend fun setCurrentStep(step: OnboardingStep): Unit = error("단계는 온보딩이 적는다")

        override suspend fun setCreatedRoomId(roomId: String): Unit = error("만든 방은 온보딩이 적는다")

        override suspend fun setInvitedRoomId(roomId: String): Unit = error("참여한 방은 온보딩이 적는다")
    }

    private class FakeLastMainTabRepository(
        private val lastTab: String?,
        private val readFailure: IOException?,
    ) : LastMainTabRepository {
        override suspend fun getLastTab(): String? {
            readFailure?.let { throw it }
            return lastTab
        }

        override suspend fun setLastTab(tab: String): Unit = error("마지막 탭은 메인이 적는다")
    }

    private class FakePushRegistrationRepository(
        private val register: suspend () -> Unit,
    ) : PushRegistrationRepository {
        var callCount: Int = 0
            private set

        override suspend fun registerCurrentToken() {
            callCount++
            register()
        }
    }

    private companion object {
        val MINIMUM_EXPOSURE = 3.seconds
        val RETRY_INTERVAL = 3.seconds
        val NOTICE_INTERVAL = 10.seconds
        val JUST_IN_TIME = 2900.milliseconds
        val LONG_AFTER = 20.seconds

        /** 경계에 걸린 작업이 실행되도록 막 넘기는 최소 전진. */
        val TICK = 1.milliseconds

        const val SESSION_ID = "session"

        /** 스플래시는 탭 이름의 뜻을 해석하지 않으므로 메인에 없는 값을 쓴다. */
        const val LAST_TAB = "any-tab"

        val ACTIVE = SessionState.Active(type = SessionType.GUEST, id = SESSION_ID)
        val COMPLETED =
            OnboardingProgress(
                lastStep = OnboardingStep.TUTORIAL,
                isCompleted = true,
                sessionId = SESSION_ID,
            )
    }
}
