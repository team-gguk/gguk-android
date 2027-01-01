package team.mino.feature.splash.main.vm

import androidx.lifecycle.SavedStateHandle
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
import org.junit.Assert.assertNull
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
import team.mino.core.domain.repository.LastMainTabRepository
import team.mino.core.domain.repository.OnboardingProgressRepository
import team.mino.core.domain.repository.PendingInvitationRepository
import team.mino.core.domain.repository.ProfileRegistrationRepository
import team.mino.core.domain.repository.PushRegistrationRepository
import team.mino.core.domain.repository.RoomInvitationRepository
import team.mino.core.domain.repository.SessionRepository
import team.mino.core.domain.usecase.AcceptInvitationUseCase
import team.mino.core.domain.usecase.JoinRoomByInviteCodeUseCase
import team.mino.core.domain.usecase.RegisterPushTokenUseCase
import team.mino.core.domain.usecase.ResolveLocalSplashEntryUseCase
import team.mino.core.domain.usecase.ResolveSplashEntryUseCase
import team.mino.core.errorhandling.MinoDomainException
import team.mino.core.errorhandling.UncaughtErrorHandler
import java.io.IOException
import kotlin.reflect.KClass
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * 상태와 사이드 이펙트의 뜻은 `docs/specs/splash-screen/data-model.md` §3이,
 * 시간과 전환의 규칙은 `docs/specs/splash-screen/contracts/splash-ui.md` §3·§4가 소유한다.
 * 초대의 기록과 삭제의 순서는 `docs/specs/splash-screen/contracts/invitation-acceptance.md` §2가 소유한다.
 * 도착지의 판정표와 참여 결과의 분류는 `:core:domain`의 `ResolveSplashEntryUseCaseTest`와
 * `AcceptInvitationUseCaseTest`가 확인한다.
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
            val start = SplashIntent.Start(inviteCode = null, skipsMinimumExposure = true)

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

    @Test
    fun `FR-018 링크의 초대를 저장한 뒤에 판정을 시작한다`() =
        runTest(testDispatcher) {
            val invitations = FakePendingInvitationRepository(rememberDelay = 1.seconds)
            val codesWhenJudged = mutableListOf<String?>()
            splash(
                sessions = FakeSessionRepository(MEMBER),
                isRegistered = {
                    codesWhenJudged += invitations.code
                    true
                },
                invitations = invitations,
                start = LINK_START,
            ) { recording ->
                advanceTimeBy(LONG_AFTER)

                assertEquals(listOf<String?>(INVITE_CODE), codesWhenJudged)
                assertEquals(listOf(SplashSideEffect.OpenInvitedRoom(ROOM_ID)), recording.effects)
            }
        }

    @Test
    fun `TS-023 TS-024 로그인하지 않은 사용자가 링크로 들어오면 참여하지 않고 초대를 남긴 채 로그인 화면을 연다`() =
        runTest(testDispatcher) {
            listOf(SessionState.None, ACTIVE).forEach { session ->
                val invitations = FakePendingInvitationRepository()
                splash(
                    sessions = FakeSessionRepository(session),
                    progress = COMPLETED,
                    invitations = invitations,
                    start = LINK_START,
                ) { recording ->
                    advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                    assertEquals(listOf(SplashSideEffect.OpenLogin(hasInvite = true)), recording.effects)
                    assertTrue(recording.joinedCodes.isEmpty())
                    assertEquals(INVITE_CODE, invitations.code)
                }
            }
        }

    @Test
    fun `TS-026 회원이 링크로 들어오면 참여하고 3초를 채운 뒤 그 방을 한 번만 연다`() =
        runTest(testDispatcher) {
            splash(sessions = FakeSessionRepository(MEMBER), start = LINK_START) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE)
                assertTrue(recording.effects.isEmpty())

                advanceTimeBy(TICK)
                assertEquals(listOf(SplashSideEffect.OpenInvitedRoom(ROOM_ID)), recording.effects)

                advanceTimeBy(LONG_AFTER)
                assertEquals(1, recording.effects.size)
                assertEquals(listOf(INVITE_CODE), recording.joinedCodes)
                assertTrue(recording.states.none { it.isSpinnerVisible || it.joinFailure != null })
            }
        }

    @Test
    fun `TS-027 링크로 들어와 회원으로 로그인하면 3초를 다시 기다리지 않고 참여해 그 방을 연다`() =
        runTest(testDispatcher) {
            val sessions = FakeSessionRepository(SessionState.None)
            splash(sessions = sessions, start = LINK_START) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                sessions.state = MEMBER
                recording.viewModel.processIntent(SplashIntent.LoginFinished)
                advanceTimeBy(TICK)

                assertEquals(
                    listOf(
                        SplashSideEffect.OpenLogin(hasInvite = true),
                        SplashSideEffect.OpenInvitedRoom(ROOM_ID),
                    ),
                    recording.effects,
                )
                assertEquals(listOf(INVITE_CODE), recording.joinedCodes)
            }
        }

    /** 로그인 화면을 거친 뒤에도 링크로 들어온 것으로 다루면 로그인 화면이 되풀이된다. */
    @Test
    fun `FR-016 링크로 들어와 둘러보기를 고르면 참여하지 않고 초대를 지운 채 홈을 연다`() =
        runTest(testDispatcher) {
            val sessions = FakeSessionRepository(SessionState.None)
            val invitations = FakePendingInvitationRepository()
            splash(
                sessions = sessions,
                lastTab = LAST_TAB,
                invitations = invitations,
                start = LINK_START,
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                sessions.state = ACTIVE
                recording.viewModel.processIntent(SplashIntent.LoginFinished)
                advanceTimeBy(TICK)

                assertEquals(
                    listOf(
                        SplashSideEffect.OpenLogin(hasInvite = true),
                        SplashSideEffect.OpenMain(startTab = null),
                    ),
                    recording.effects,
                )
                assertTrue(recording.joinedCodes.isEmpty())
                assertNull(invitations.code)
            }
        }

    @Test
    fun `TS-030 TS-035 기억한 초대가 있는 회원은 앱 아이콘으로 켜도 참여하고 그 방을 연다`() =
        runTest(testDispatcher) {
            splash(
                sessions = FakeSessionRepository(MEMBER),
                progress = COMPLETED,
                invitations = FakePendingInvitationRepository(INVITE_CODE),
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                assertEquals(listOf(SplashSideEffect.OpenInvitedRoom(ROOM_ID)), recording.effects)
                assertEquals(listOf(INVITE_CODE), recording.joinedCodes)
            }
        }

    @Test
    fun `TS-032 기억한 초대가 있어도 마지막에 누른 링크의 방에만 참여한다`() =
        runTest(testDispatcher) {
            splash(
                sessions = FakeSessionRepository(MEMBER),
                invitations = FakePendingInvitationRepository(OTHER_INVITE_CODE),
                start = LINK_START,
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                assertEquals(listOf(INVITE_CODE), recording.joinedCodes)
            }
        }

    /** 순서가 바뀌면 그 사이에 앱이 꺼졌을 때 초대를 잃는다. */
    @Test
    fun `FR-018 참여하면 온보딩을 마친 것으로 기록한 뒤에 초대를 지운다`() =
        runTest(testDispatcher) {
            val invitations = FakePendingInvitationRepository()
            splash(
                sessions = FakeSessionRepository(MEMBER),
                invitations = invitations,
                start = LINK_START,
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                assertEquals(listOf(true), recording.completionsWhenForgotten)
                assertNull(invitations.code)
            }
        }

    @Test
    fun `FR-021 참여하는 사이 다른 초대를 기억했으면 그 초대는 지우지 않는다`() =
        runTest(testDispatcher) {
            val invitations = FakePendingInvitationRepository()
            splash(
                sessions = FakeSessionRepository(MEMBER),
                invitations = invitations,
                join = { invitations.code = OTHER_INVITE_CODE },
                start = LINK_START,
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                assertEquals(listOf(SplashSideEffect.OpenInvitedRoom(ROOM_ID)), recording.effects)
                assertEquals(OTHER_INVITE_CODE, invitations.code)
            }
        }

    @Test
    fun `TS-028 참여할 수 없으면 온보딩을 마친 것으로 기록하고 초대를 남긴 채 코드를 메인에 넘긴다`() =
        runTest(testDispatcher) {
            val invitations = FakePendingInvitationRepository()
            splash(
                sessions = FakeSessionRepository(MEMBER),
                invitations = invitations,
                join = { throw MinoDomainException.Http(code = 404, cause = IOException()) },
                start = LINK_START,
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE)
                assertTrue(recording.effects.isEmpty())

                advanceTimeBy(TICK)
                assertEquals(
                    listOf(SplashSideEffect.OpenHomeWithUnavailableInvite(INVITE_CODE)),
                    recording.effects,
                )
                assertTrue(recording.progress.isCompleted)
                assertEquals(INVITE_CODE, invitations.code)
                assertTrue(recording.states.all { it.joinFailure == null })
            }
        }

    @Test
    fun `TS-029 EC-015 3초 전에 연결이 끊겨 참여하지 못하면 3초에 확인창을 띄우고 초대를 남긴다`() =
        runTest(testDispatcher) {
            listOf(LINK_START, SplashIntent.Start(inviteCode = null)).forEach { start ->
                val invitations = FakePendingInvitationRepository(INVITE_CODE)
                splash(
                    sessions = FakeSessionRepository(MEMBER),
                    invitations = invitations,
                    join = { throw MinoDomainException.Network(IOException()) },
                    start = start,
                ) { recording ->
                    advanceTimeBy(MINIMUM_EXPOSURE)
                    assertNull(recording.joinFailure)

                    advanceTimeBy(TICK)
                    assertEquals(JoinFailure.NETWORK, recording.joinFailure)
                    assertFalse(recording.isSpinnerVisible)

                    advanceTimeBy(LONG_AFTER)
                    assertEquals(JoinFailure.NETWORK, recording.joinFailure)
                    assertFalse(recording.isSpinnerVisible)
                    assertEquals("자동으로 다시 시도하지 않는다", 1, recording.joinedCodes.size)
                    assertEquals(INVITE_CODE, invitations.code)
                    assertFalse(recording.progress.isCompleted)
                    assertTrue(recording.effects.isEmpty())
                    assertTrue(recording.domainErrors.isEmpty())
                }
            }
        }

    @Test
    fun `TS-036 연결 문제가 아닌 일시적 실패는 TEMPORARY 확인창을 띄우고 초대를 남긴다`() =
        runTest(testDispatcher) {
            listOf(
                MinoDomainException.Http(code = 500, cause = IOException()),
                MinoDomainException.Http(code = 401, cause = IOException()),
                MinoDomainException.Auth(IOException()),
            ).forEach { failure ->
                val invitations = FakePendingInvitationRepository()
                splash(
                    sessions = FakeSessionRepository(MEMBER),
                    invitations = invitations,
                    join = { throw failure },
                    start = LINK_START,
                ) { recording ->
                    advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                    assertEquals(JoinFailure.TEMPORARY, recording.joinFailure)
                    assertEquals(INVITE_CODE, invitations.code)
                    assertTrue(recording.effects.isEmpty())
                    assertTrue(recording.uncaughtErrors.isEmpty())
                }
            }
        }

    @Test
    fun `EC-016 참여가 3초를 넘기면 끝날 때까지 스피너만 보인다`() =
        runTest(testDispatcher) {
            splash(
                sessions = FakeSessionRepository(MEMBER),
                join = { delay(MINIMUM_EXPOSURE + 2.seconds) },
                start = LINK_START,
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE)
                assertFalse(recording.isSpinnerVisible)

                advanceTimeBy(TICK)
                assertTrue(recording.isSpinnerVisible)
                assertTrue(recording.effects.isEmpty())

                advanceTimeBy(2.seconds)
                assertEquals(listOf(SplashSideEffect.OpenInvitedRoom(ROOM_ID)), recording.effects)
                assertFalse(recording.isSpinnerVisible)
                assertTrue(recording.states.all { it.joinFailure == null })
                assertTrue(recording.domainErrors.isEmpty())
            }
        }

    @Test
    fun `FR-006 스피너가 보이는 동안 참여에 실패하면 스피너를 숨기고 확인창을 띄운다`() =
        runTest(testDispatcher) {
            splash(
                sessions = FakeSessionRepository(MEMBER),
                join = {
                    delay(MINIMUM_EXPOSURE + 1.seconds)
                    throw MinoDomainException.Network(IOException())
                },
                start = LINK_START,
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)
                assertTrue(recording.isSpinnerVisible)
                assertNull(recording.joinFailure)

                advanceTimeBy(1.seconds)
                assertEquals(JoinFailure.NETWORK, recording.joinFailure)
                assertFalse(recording.isSpinnerVisible)
            }
        }

    @Test
    fun `TS-033 다시 시도를 누르면 확인창을 닫고 스피너를 보이며 다시 참여해 그 방을 연다`() =
        runTest(testDispatcher) {
            var attempts = 0
            val invitations = FakePendingInvitationRepository()
            splash(
                sessions = FakeSessionRepository(MEMBER),
                invitations = invitations,
                join = {
                    if (++attempts == 1) throw MinoDomainException.Network(IOException())
                    delay(1.seconds)
                },
                start = LINK_START,
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                recording.viewModel.processIntent(SplashIntent.JoinRetryClicked)
                advanceTimeBy(TICK)
                assertNull(recording.joinFailure)
                assertTrue(recording.isSpinnerVisible)
                assertTrue(recording.effects.isEmpty())

                advanceTimeBy(1.seconds)
                assertEquals(listOf(SplashSideEffect.OpenInvitedRoom(ROOM_ID)), recording.effects)
                assertFalse(recording.isSpinnerVisible)
                assertEquals(List(2) { INVITE_CODE }, recording.joinedCodes)
                assertEquals(listOf(true), recording.completionsWhenForgotten)
                assertNull(invitations.code)
            }
        }

    @Test
    fun `FR-020 다시 시도해도 참여하지 못하면 이번 실패의 확인창을 다시 띄운다`() =
        runTest(testDispatcher) {
            var attempts = 0
            splash(
                sessions = FakeSessionRepository(MEMBER),
                join = {
                    if (++attempts == 1) throw MinoDomainException.Network(IOException())
                    throw MinoDomainException.Http(code = 500, cause = IOException())
                },
                start = LINK_START,
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)
                assertEquals(JoinFailure.NETWORK, recording.joinFailure)

                recording.viewModel.processIntent(SplashIntent.JoinRetryClicked)
                advanceTimeBy(TICK)
                assertEquals(2, attempts)
                assertEquals(JoinFailure.TEMPORARY, recording.joinFailure)
                assertFalse(recording.isSpinnerVisible)
                assertTrue(recording.effects.isEmpty())
            }
        }

    /** 뒤로가기도 같은 Intent로 온다(EC-014). */
    @Test
    fun `TS-034 EC-014 나중에 하기를 누르면 온보딩을 마친 것으로 기록하고 초대를 남긴 채 홈을 연다`() =
        runTest(testDispatcher) {
            val invitations = FakePendingInvitationRepository()
            splash(
                sessions = FakeSessionRepository(MEMBER),
                lastTab = LAST_TAB,
                invitations = invitations,
                join = { throw MinoDomainException.Network(IOException()) },
                start = LINK_START,
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                recording.viewModel.processIntent(SplashIntent.JoinLaterClicked)
                advanceTimeBy(TICK)

                assertEquals(listOf(SplashSideEffect.OpenMain(startTab = null)), recording.effects)
                assertTrue(recording.progress.isCompleted)
                assertEquals(INVITE_CODE, invitations.code)
                assertEquals(1, recording.joinedCodes.size)
            }
        }

    @Test
    fun `FR-014 참여하는 중에 세션이 끝나면 확인창 없이 초대를 남긴 채 로그인 화면을 연다`() =
        runTest(testDispatcher) {
            val sessions = FakeSessionRepository(MEMBER)
            val invitations = FakePendingInvitationRepository()
            splash(
                sessions = sessions,
                invitations = invitations,
                join = {
                    sessions.state = SessionState.None
                    throw MinoDomainException.Auth(IOException())
                },
                start = LINK_START,
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE)
                assertTrue(recording.effects.isEmpty())

                advanceTimeBy(TICK)
                assertEquals(listOf(SplashSideEffect.OpenLogin(hasInvite = true)), recording.effects)
                assertTrue(recording.states.all { it.joinFailure == null })
                assertEquals(INVITE_CODE, invitations.code)
            }
        }

    /** 예외의 사본이 올 수 있어 같은 객체인지가 아니라 종류와 메시지를 본다. */
    @Test
    fun `FR-020 매핑되지 않은 실패로 참여하지 못하면 확인창을 띄운 뒤 예외를 다시 던진다`() =
        runTest(testDispatcher) {
            val invitations = FakePendingInvitationRepository()
            splash(
                sessions = FakeSessionRepository(MEMBER),
                invitations = invitations,
                join = { error(UNMAPPED_MESSAGE) },
                start = LINK_START,
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE)
                assertNull(recording.joinFailure)
                assertTrue(recording.uncaughtErrors.isEmpty())

                advanceTimeBy(TICK)
                assertEquals(JoinFailure.TEMPORARY, recording.joinFailure)
                assertFalse(recording.isSpinnerVisible)
                assertEquals(
                    listOf<Pair<KClass<*>, String?>>(IllegalStateException::class to UNMAPPED_MESSAGE),
                    recording.uncaughtErrors.map { it::class to it.message },
                )
                assertEquals(listOf<JoinFailure?>(JoinFailure.TEMPORARY), recording.joinFailuresWhenUncaught)
                assertEquals(INVITE_CODE, invitations.code)
                assertTrue(recording.effects.isEmpty())
            }
        }

    @Test
    fun `FR-020 매핑되지 않은 실패의 확인창에서도 두 버튼이 동작한다`() =
        runTest(testDispatcher) {
            mapOf(
                SplashIntent.JoinRetryClicked to SplashSideEffect.OpenInvitedRoom(ROOM_ID),
                SplashIntent.JoinLaterClicked to SplashSideEffect.OpenMain(startTab = null),
            ).forEach { (intent, expected) ->
                var attempts = 0
                splash(
                    sessions = FakeSessionRepository(MEMBER),
                    join = { if (++attempts == 1) error(UNMAPPED_MESSAGE) },
                    start = LINK_START,
                ) { recording ->
                    advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                    recording.viewModel.processIntent(intent)
                    advanceTimeBy(TICK)

                    assertEquals(listOf(expected), recording.effects)
                }
            }
        }

    @Test
    fun `TS-037 EC-010 EC-011 온보딩을 멈춘 회원은 참여하지 않고 링크로 들어왔는지를 실어 온보딩을 연다`() =
        runTest(testDispatcher) {
            mapOf(
                LINK_START to true,
                SplashIntent.Start(inviteCode = null) to false,
            ).forEach { (start, fromInviteLink) ->
                val invitations = FakePendingInvitationRepository(INVITE_CODE)
                splash(
                    sessions = FakeSessionRepository(MEMBER),
                    progress = COMPLETED.copy(isCompleted = false),
                    invitations = invitations,
                    start = start,
                ) { recording ->
                    advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                    assertEquals(listOf(SplashSideEffect.OpenOnboarding(fromInviteLink)), recording.effects)
                    assertTrue(recording.joinedCodes.isEmpty())
                    assertFalse(recording.progress.isCompleted)
                    assertEquals(INVITE_CODE, invitations.code)
                }
            }
        }

    /** 서버의 답 없이 정한 메인에서는 판정이 초대를 지우지 못한다(splash-entry-decision.md §4). */
    @Test
    fun `EC-013 비회원을 마친 기록으로 메인에 보낼 때 기억한 초대를 지운다`() =
        runTest(testDispatcher) {
            val invitations = FakePendingInvitationRepository(INVITE_CODE)
            splash(
                isRegistered = { awaitCancellation() },
                progress = COMPLETED,
                invitations = invitations,
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE)
                assertEquals(INVITE_CODE, invitations.code)

                advanceTimeBy(TICK)
                assertEquals(listOf(SplashSideEffect.OpenMain(startTab = null)), recording.effects)
                assertNull(invitations.code)
            }
        }

    @Test
    fun `FR-021 기억한 초대가 있는 회원은 답이 없으면 마친 기록이 있어도 메인을 열지 않고 기다린다`() =
        runTest(testDispatcher) {
            val invitations = FakePendingInvitationRepository(INVITE_CODE)
            splash(
                sessions = FakeSessionRepository(MEMBER),
                isRegistered = { awaitCancellation() },
                progress = COMPLETED,
                invitations = invitations,
            ) { recording ->
                advanceTimeBy(LONG_AFTER)

                assertTrue(recording.isSpinnerVisible)
                assertTrue(recording.effects.isEmpty())
                assertEquals(INVITE_CODE, invitations.code)
            }
        }

    /** 화면이 다시 만들어지면 새 ViewModel이 저장된 상태를 이어받고 같은 링크가 다시 온다. */
    @Test
    fun `R-029 화면이 다시 만들어져도 링크를 한 번만 쓴다`() =
        runTest(testDispatcher) {
            val savedState = SavedStateHandle()
            val invitations = FakePendingInvitationRepository()
            splash(
                sessions = FakeSessionRepository(MEMBER),
                invitations = invitations,
                start = LINK_START,
                savedState = savedState,
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)
                assertEquals(listOf(INVITE_CODE), recording.joinedCodes)
            }

            splash(
                sessions = FakeSessionRepository(MEMBER),
                invitations = invitations,
                start = LINK_START,
                savedState = savedState,
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                assertEquals(listOf(SplashSideEffect.OpenMain(startTab = null)), recording.effects)
                assertTrue(recording.joinedCodes.isEmpty())
                assertNull(invitations.code)
            }
        }

    @Test
    fun `R-029 로그인 화면이 떠 있던 상태로 되살아나면 결과를 받은 뒤에 판정한다`() =
        runTest(testDispatcher) {
            val savedState = SavedStateHandle()
            val sessions = FakeSessionRepository(SessionState.None)
            val invitations = FakePendingInvitationRepository()
            splash(
                sessions = sessions,
                invitations = invitations,
                start = LINK_START,
                savedState = savedState,
            ) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)
                assertEquals(listOf(SplashSideEffect.OpenLogin(hasInvite = true)), recording.effects)
            }

            sessions.state = MEMBER
            splash(
                sessions = sessions,
                invitations = invitations,
                start = LINK_START,
                savedState = savedState,
            ) { recording ->
                advanceTimeBy(LONG_AFTER)
                assertTrue(recording.effects.isEmpty())
                assertTrue(recording.joinedCodes.isEmpty())

                recording.viewModel.processIntent(SplashIntent.LoginFinished)
                advanceTimeBy(TICK)
                assertEquals(listOf(SplashSideEffect.OpenInvitedRoom(ROOM_ID)), recording.effects)
            }
        }

    @Test
    fun `R-029 로그인 결과를 받은 뒤에 되살아나면 결과를 기다리지 않고 판정한다`() =
        runTest(testDispatcher) {
            val savedState = SavedStateHandle()
            val sessions = FakeSessionRepository(SessionState.None)
            splash(sessions = sessions, savedState = savedState) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)
                sessions.state = ACTIVE
                recording.viewModel.processIntent(SplashIntent.LoginFinished)
            }

            splash(sessions = sessions, savedState = savedState) { recording ->
                advanceTimeBy(MINIMUM_EXPOSURE + TICK)

                assertEquals(listOf(SplashSideEffect.OpenMain(startTab = null)), recording.effects)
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
        invitations: FakePendingInvitationRepository = FakePendingInvitationRepository(),
        join: suspend () -> Unit = {},
        start: SplashIntent.Start = SplashIntent.Start(inviteCode = null),
        savedState: SavedStateHandle = SavedStateHandle(),
        assertions: (Recording) -> Unit,
    ) {
        val onboardingProgress = FakeOnboardingProgressRepository(progress, sessions, firstProgressReadFailure)
        val pushRegistrations = FakePushRegistrationRepository(registerToken)
        val roomInvitations = FakeRoomInvitationRepository(join)
        val completionsWhenForgotten = mutableListOf<Boolean>()
        invitations.onForget = { completionsWhenForgotten += onboardingProgress.current.isCompleted }
        val viewModel =
            SplashViewModel(
                savedStateHandle = savedState,
                sessionRepository = sessions,
                resolveSplashEntry =
                    ResolveSplashEntryUseCase(
                        sessionRepository = sessions,
                        profileRegistrationRepository = FakeProfileRegistrationRepository(isRegistered),
                        onboardingProgressRepository = onboardingProgress,
                        pendingInvitationRepository = invitations,
                    ),
                resolveLocalSplashEntry =
                    ResolveLocalSplashEntryUseCase(
                        sessionRepository = sessions,
                        onboardingProgressRepository = onboardingProgress,
                        pendingInvitationRepository = invitations,
                    ),
                lastMainTabRepository = FakeLastMainTabRepository(lastTab, lastTabFailure),
                registerPushToken = RegisterPushTokenUseCase(pushRegistrations),
                onboardingProgressRepository = onboardingProgress,
                pendingInvitationRepository = invitations,
                acceptInvitation = AcceptInvitationUseCase(JoinRoomByInviteCodeUseCase(roomInvitations)),
            )

        val states = mutableListOf<SplashUiState>()
        val effects = mutableListOf<SplashSideEffect>()
        val domainErrors = mutableListOf<MinoDomainException>()
        val uncaughtErrors = mutableListOf<Throwable>()
        val joinFailuresWhenUncaught = mutableListOf<JoinFailure?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.toList(states) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.sideEffect.toList(effects) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.domainErrors.toList(domainErrors) }
        val uncaughtErrorCollection =
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                UncaughtErrorHandler.errors.collect { error ->
                    uncaughtErrors += error
                    joinFailuresWhenUncaught += viewModel.state.value.joinFailure
                }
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
                    joinFailuresWhenUncaught = joinFailuresWhenUncaught,
                    completionsWhenForgotten = completionsWhenForgotten,
                    joinedCodes = roomInvitations.joinedCodes,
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
        /** 예외가 안전망에 닿은 때의 확인창. */
        val joinFailuresWhenUncaught: List<JoinFailure?>,
        /** 초대를 지운 때마다 온보딩을 마친 것으로 기록돼 있었는지. */
        val completionsWhenForgotten: List<Boolean>,
        /** 참여를 요청한 초대 코드. 실패한 요청도 들어간다. */
        val joinedCodes: List<String>,
        private val onboardingProgress: FakeOnboardingProgressRepository,
        private val pushRegistrations: FakePushRegistrationRepository,
    ) {
        val isSpinnerVisible: Boolean get() = states.last().isSpinnerVisible

        val joinFailure: JoinFailure? get() = states.last().joinFailure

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

    private class FakePendingInvitationRepository(
        initialCode: String? = null,
        private val rememberDelay: Duration = Duration.ZERO,
    ) : PendingInvitationRepository {
        var code: String? = initialCode

        var onForget: () -> Unit = {}

        override suspend fun getInviteCode(): String? = code

        override suspend fun remember(inviteCode: String) {
            delay(rememberDelay)
            code = inviteCode
        }

        override suspend fun forget(inviteCode: String) {
            onForget()
            if (code == inviteCode) code = null
        }

        override suspend fun clear() {
            code = null
        }
    }

    private class FakeRoomInvitationRepository(
        private val join: suspend () -> Unit,
    ) : RoomInvitationRepository {
        val joinedCodes = mutableListOf<String>()

        override suspend fun issueInviteCode(roomId: String): String = error("스플래시는 초대를 만들지 않는다")

        override suspend fun previewInvitation(inviteCode: String) = InvitationPreview(roomId = ROOM_ID)

        override suspend fun joinRoom(
            roomId: String,
            inviteCode: String,
        ) {
            joinedCodes += inviteCode
            join()
        }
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
        const val INVITE_CODE = "AB12CD"
        const val OTHER_INVITE_CODE = "ZZ99YY"
        const val ROOM_ID = "room-9"
        const val UNMAPPED_MESSAGE = "매핑되지 않은 실패"

        val LINK_START = SplashIntent.Start(inviteCode = INVITE_CODE)

        /** 스플래시는 탭 이름의 뜻을 해석하지 않으므로 메인에 없는 값을 쓴다. */
        const val LAST_TAB = "any-tab"

        val ACTIVE = SessionState.Active(type = SessionType.GUEST, id = SESSION_ID)
        val MEMBER = SessionState.Active(type = SessionType.MEMBER, id = SESSION_ID)
        val COMPLETED =
            OnboardingProgress(
                lastStep = OnboardingStep.TUTORIAL,
                isCompleted = true,
                sessionId = SESSION_ID,
            )
    }
}
