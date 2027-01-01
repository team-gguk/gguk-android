package team.mino.feature.onboarding.flow.vm

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import team.mino.core.domain.model.OnboardingProgress
import team.mino.core.domain.model.OnboardingStep
import team.mino.core.domain.model.Profile
import team.mino.core.domain.model.ProfileAvatar
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType
import team.mino.core.domain.usecase.AcceptInvitationUseCase
import team.mino.core.domain.usecase.ConfirmLoginProfileUseCase
import team.mino.core.domain.usecase.JoinRoomByInviteCodeUseCase
import team.mino.core.domain.usecase.ResolveOnboardingStepUseCase
import team.mino.core.errorhandling.MinoDomainException
import team.mino.core.errorhandling.UncaughtErrorHandler
import team.mino.feature.onboarding.fake.Call
import team.mino.feature.onboarding.fake.CallLog
import team.mino.feature.onboarding.fake.FakeOnboardingProgressRepository
import team.mino.feature.onboarding.fake.FakePendingInvitationRepository
import team.mino.feature.onboarding.fake.FakeProfileRepository
import team.mino.feature.onboarding.fake.FakeRoomInvitationRepository
import team.mino.feature.onboarding.fake.FakeRoomRepository
import team.mino.feature.onboarding.fake.FakeSessionRepository
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * 온보딩의 시작, 전이, 참여, 마치기를 판정한다. 표는
 * `docs/specs/onboarding-flow/contracts/onboarding-flow-ui.md` §2가 소유한다.
 *
 * 앱을 새로 켠 것은 새 [SavedStateHandle]로([open]), 시스템이 되살린 것은 쓰던 [SavedStateHandle]로([revive])
 * ViewModel을 새로 만들어 흉내 낸다. 저장소의 값은 두 경우 모두 남는다.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingFlowViewModelTest {
    private val callLog = CallLog()
    private val sessionRepository = FakeSessionRepository(MEMBER)
    private val progressRepository = FakeOnboardingProgressRepository(sessionRepository, callLog)
    private val pendingInvitationRepository = FakePendingInvitationRepository(callLog)
    private val roomInvitationRepository = FakeRoomInvitationRepository(callLog)
    private val roomRepository = FakeRoomRepository(callLog)
    private val profileRepository = FakeProfileRepository()

    @Before
    fun setUp() {
        // viewModelScope가 Main에서 돌아 인텐트 처리가 즉시 실행되도록 한다.
        Dispatchers.setMain(UnconfinedTestDispatcher())
        // 전역 통로라 앞 테스트가 남긴 예외가 섞이지 않게 비운다.
        takeUncaughtErrors()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // region US1 일반 가입

    @Test
    fun `TS-001 기록이 없으면 비우고 첫 단계를 적은 뒤 프로필 설정을 연다`() =
        runTest {
            val run = open()

            assertEquals(
                OnboardingFlowUiState(isLoading = false, step = OnboardingStep.PROFILE),
                run.state,
            )
            assertEquals(listOf(Call.Reset, Call.SetCurrentStep(OnboardingStep.PROFILE)), callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.LaunchProfile), run.effects)
        }

    @Test
    fun `시작할 단계를 정하는 동안에는 로딩이고 아무 화면도 열지 않는다`() =
        runTest {
            val readGate = CompletableDeferred<Unit>()
            progressRepository.readGate = readGate

            val run = open()

            assertTrue(run.state.isLoading)
            assertTrue(run.effects.isEmpty())

            readGate.complete(Unit)
            runCurrent()

            assertFalse(run.state.isLoading)
            assertEquals(listOf(OnboardingFlowSideEffect.LaunchProfile), run.effects)
        }

    @Test
    fun `첫 단계의 기록이 끝난 뒤에 프로필 설정을 연다`() =
        runTest {
            val writeGate = holdWrites()

            val run = open()
            assertTrue(run.effects.isEmpty())

            writeGate.complete(Unit)
            runCurrent()

            assertEquals(listOf(OnboardingFlowSideEffect.LaunchProfile), run.effects)
        }

    @Test
    fun `화면이 회전해 Start가 다시 와도 한 번만 처리한다`() =
        runTest {
            val readGate = CompletableDeferred<Unit>()
            progressRepository.readGate = readGate
            val run = open()

            run.send(OnboardingFlowIntent.Start(fromInviteLink = false))
            readGate.complete(Unit)
            runCurrent()
            run.send(OnboardingFlowIntent.Start(fromInviteLink = false))

            assertEquals(listOf(Call.Reset, Call.SetCurrentStep(OnboardingStep.PROFILE)), callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.LaunchProfile), run.effects)
        }

    @Test
    fun `TS-002 초대가 없는 회원이 프로필을 저장하면 첫 공동방 생성을 연다`() =
        runTest {
            val run = advancedTo(OnboardingStep.PROFILE)

            run.send(OnboardingFlowIntent.ProfileSaved)

            assertEquals(OnboardingStep.ROOM_FORM, run.state.step)
            assertEquals(listOf(Call.SetCurrentStep(OnboardingStep.ROOM_FORM)), callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.LaunchRoomForm(roomId = null)), run.effects)
        }

    @Test
    fun `EC-003 프로필 저장은 기록이 끝난 뒤에 넘어가고 그 사이 다시 와도 한 번만 넘어간다`() =
        runTest {
            val run = advancedTo(OnboardingStep.PROFILE)
            val writeGate = holdWrites()

            run.send(OnboardingFlowIntent.ProfileSaved, OnboardingFlowIntent.ProfileSaved)

            assertEquals(OnboardingStep.PROFILE, run.state.step)
            assertTrue(run.effects.isEmpty())

            writeGate.complete(Unit)
            runCurrent()

            assertEquals(listOf(Call.SetCurrentStep(OnboardingStep.ROOM_FORM)), callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.LaunchRoomForm(roomId = null)), run.effects)
        }

    @Test
    fun `프로필 설정이 저장 없이 닫히면 적지 않고 다시 연다`() =
        runTest {
            val run = advancedTo(OnboardingStep.PROFILE)

            run.send(OnboardingFlowIntent.ProfileCanceled)

            assertEquals(OnboardingStep.PROFILE, run.state.step)
            assertTrue(callLog.calls.isEmpty())
            assertEquals(listOf(OnboardingFlowSideEffect.LaunchProfile), run.effects)
        }

    @Test
    fun `TS-003 방을 만들면 방과 단계를 차례로 적고 그 방의 친구 초대를 연다`() =
        runTest {
            val run = advancedTo(OnboardingStep.ROOM_FORM)

            run.send(OnboardingFlowIntent.RoomCreated(ROOM_ID))

            assertEquals(OnboardingStep.INVITE, run.state.step)
            assertEquals(ROOM_ID, run.state.createdRoomId)
            assertEquals(
                listOf(Call.SetCreatedRoomId(ROOM_ID), Call.SetCurrentStep(OnboardingStep.INVITE)),
                callLog.calls,
            )
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToInvite(ROOM_ID)), run.effects)
        }

    @Test
    fun `방을 만든 결과는 기록이 끝난 뒤에 넘어가고 그 사이 다시 와도 첫 방만 남는다`() =
        runTest {
            val run = advancedTo(OnboardingStep.ROOM_FORM)
            val writeGate = holdWrites()

            run.send(OnboardingFlowIntent.RoomCreated(ROOM_ID), OnboardingFlowIntent.RoomCreated("room-2"))

            assertEquals(OnboardingStep.ROOM_FORM, run.state.step)
            assertTrue(run.effects.isEmpty())

            writeGate.complete(Unit)
            runCurrent()

            assertEquals(ROOM_ID, progressRepository.progress.createdRoomId)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToInvite(ROOM_ID)), run.effects)
        }

    @Test
    fun `TS-012 TS-013 방 만들기를 건너뛰면 방 없이 튜토리얼을 연다`() =
        runTest {
            val run = advancedTo(OnboardingStep.ROOM_FORM)

            run.send(OnboardingFlowIntent.RoomFormSkipped)

            assertEquals(OnboardingStep.TUTORIAL, run.state.step)
            assertNull(run.state.createdRoomId)
            assertEquals(listOf(Call.SetCurrentStep(OnboardingStep.TUTORIAL)), callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)
        }

    @Test
    fun `TS-063 건너뛰기를 연달아 눌러도 기록이 끝난 뒤 튜토리얼을 한 번만 연다`() =
        runTest {
            val run = advancedTo(OnboardingStep.ROOM_FORM)
            val writeGate = holdWrites()

            run.send(OnboardingFlowIntent.RoomFormSkipped, OnboardingFlowIntent.RoomFormSkipped)
            assertTrue(run.effects.isEmpty())

            writeGate.complete(Unit)
            runCurrent()
            run.send(OnboardingFlowIntent.RoomFormSkipped)

            assertEquals(listOf(Call.SetCurrentStep(OnboardingStep.TUTORIAL)), callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)
        }

    /** 다시 연 폼이 또 닫힌 것은 연타가 아니다. 그때도 열지 않으면 빈 화면에 멈춘다. */
    @Test
    fun `만든 방이 없을 때 공동방 폼이 닫히면 닫힐 때마다 빈 폼을 다시 연다`() =
        runTest {
            val run = advancedTo(OnboardingStep.ROOM_FORM)

            run.send(
                OnboardingFlowIntent.DelegateOpened(DelegateScreen.ROOM_CREATE),
                OnboardingFlowIntent.RoomFormCanceled,
                OnboardingFlowIntent.DelegateOpened(DelegateScreen.ROOM_CREATE),
                OnboardingFlowIntent.RoomFormCanceled,
            )

            assertEquals(OnboardingStep.ROOM_FORM, run.state.step)
            assertTrue(callLog.calls.isEmpty())
            assertEquals(List(2) { OnboardingFlowSideEffect.LaunchRoomForm(roomId = null) }, run.effects)
        }

    @Test
    fun `친구 초대를 닫으면 만든 방을 둔 채 튜토리얼을 연다`() =
        runTest {
            val run = advancedTo(OnboardingStep.INVITE)

            run.send(OnboardingFlowIntent.InviteClosed, OnboardingFlowIntent.InviteClosed)

            assertEquals(OnboardingStep.TUTORIAL, run.state.step)
            assertEquals(ROOM_ID, progressRepository.progress.createdRoomId)
            assertEquals(listOf(Call.SetCurrentStep(OnboardingStep.TUTORIAL)), callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)
        }

    @Test
    fun `TS-005 TS-014 튜토리얼을 마치면 완료를 적고 홈을 연다`() =
        runTest {
            val run = advancedTo(OnboardingStep.TUTORIAL)

            run.send(OnboardingFlowIntent.TutorialFinished)

            assertTrue(progressRepository.progress.isCompleted)
            assertEquals(listOf(Call.MarkCompleted), callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHome), run.effects)
        }

    @Test
    fun `EC-003 튜토리얼 마치기를 연달아 눌러도 완료를 적은 뒤 홈을 한 번만 연다`() =
        runTest {
            val run = advancedTo(OnboardingStep.TUTORIAL)
            val writeGate = holdWrites()

            run.send(OnboardingFlowIntent.TutorialFinished, OnboardingFlowIntent.TutorialFinished)
            assertTrue(run.effects.isEmpty())

            writeGate.complete(Unit)
            runCurrent()
            run.send(OnboardingFlowIntent.TutorialFinished)

            assertEquals(listOf(Call.MarkCompleted), callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHome), run.effects)
        }

    @Test
    fun `UX-005 지금 단계와 맞지 않는 인텐트는 버린다`() =
        runTest {
            val atProfile = advancedTo(OnboardingStep.PROFILE)
            atProfile.send(
                OnboardingFlowIntent.RoomCreated(ROOM_ID),
                OnboardingFlowIntent.RoomFormSkipped,
                OnboardingFlowIntent.RoomFormCanceled,
                OnboardingFlowIntent.InviteClosed,
                OnboardingFlowIntent.TutorialFinished,
            )
            atProfile.assertUntouched(OnboardingStep.PROFILE)

            val atTutorial = advancedTo(OnboardingStep.TUTORIAL)
            atTutorial.send(
                OnboardingFlowIntent.ProfileSaved,
                OnboardingFlowIntent.ProfileSignedIn,
                OnboardingFlowIntent.ProfileCanceled,
                OnboardingFlowIntent.RoomCreated(ROOM_ID),
                OnboardingFlowIntent.RoomFormSkipped,
                OnboardingFlowIntent.RoomFormCanceled,
                OnboardingFlowIntent.InviteClosed,
            )
            atTutorial.assertUntouched(OnboardingStep.TUTORIAL)
        }

    // endregion

    // region US3 친구 초대의 뒤로가기

    @Test
    fun `TS-040 친구 초대에서 뒤로가기를 연달아 눌러도 기록을 두고 만든 방의 폼을 한 번만 연다`() =
        runTest {
            val run = advancedTo(OnboardingStep.INVITE)

            run.send(OnboardingFlowIntent.InviteBackClicked, OnboardingFlowIntent.InviteBackClicked)

            assertEquals(OnboardingStep.ROOM_FORM, run.state.step)
            assertTrue("남긴 기록: ${callLog.calls}", callLog.calls.isEmpty())
            assertEquals(listOf(OnboardingFlowSideEffect.LaunchRoomForm(ROOM_ID)), run.effects)
        }

    @Test
    fun `TS-041 만든 방을 고치면 적거나 열지 않고 같은 방의 친구 초대로 돌아온다`() =
        runTest {
            val run = backToRoomForm()

            run.send(OnboardingFlowIntent.RoomUpdated)

            run.assertUntouched(OnboardingStep.INVITE)
            assertEquals(ROOM_ID, run.state.createdRoomId)
        }

    @Test
    fun `만든 방이 있을 때 공동방 폼이 닫히면 적거나 열지 않고 같은 방의 친구 초대로 돌아온다`() =
        runTest {
            val run = backToRoomForm()

            run.send(OnboardingFlowIntent.RoomFormCanceled)

            run.assertUntouched(OnboardingStep.INVITE)
            assertEquals(ROOM_ID, run.state.createdRoomId)
        }

    @Test
    fun `FR-026 친구 초대로 돌아온 뒤 다시 뒤로가기를 누르면 같은 방의 폼을 또 연다`() =
        runTest {
            val run = backToRoomForm()
            run.send(OnboardingFlowIntent.RoomUpdated)

            run.send(OnboardingFlowIntent.InviteBackClicked)

            assertEquals(OnboardingStep.ROOM_FORM, run.state.step)
            assertTrue("남긴 기록: ${callLog.calls}", callLog.calls.isEmpty())
            assertEquals(listOf(OnboardingFlowSideEffect.LaunchRoomForm(ROOM_ID)), run.effects)
        }

    @Test
    fun `친구 초대로 돌아온 뒤 닫으면 튜토리얼을 연다`() =
        runTest {
            val run = backToRoomForm()
            run.send(OnboardingFlowIntent.RoomUpdated)

            run.send(OnboardingFlowIntent.InviteClosed)

            assertEquals(OnboardingStep.TUTORIAL, run.state.step)
            assertEquals(listOf(Call.SetCurrentStep(OnboardingStep.TUTORIAL)), callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)
        }

    @Test
    fun `TS-065 돌아간 폼에서 건너뛰면 만든 방을 둔 채 튜토리얼을 연다`() =
        runTest {
            val run = backToRoomForm()

            run.send(OnboardingFlowIntent.RoomFormSkipped)

            assertEquals(OnboardingStep.TUTORIAL, run.state.step)
            assertEquals(ROOM_ID, run.state.createdRoomId)
            assertEquals(ROOM_ID, progressRepository.progress.createdRoomId)
            assertEquals(listOf(Call.SetCurrentStep(OnboardingStep.TUTORIAL)), callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)
        }

    @Test
    fun `EC-023 돌아간 폼에서 앱을 껐다 켜면 그 방의 친구 초대를 연다`() =
        runTest {
            val run = backToRoomForm()

            val reopened = reopen(run)

            assertEquals(OnboardingStep.INVITE, reopened.state.step)
            assertEquals(ROOM_ID, reopened.state.createdRoomId)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToInvite(ROOM_ID)), reopened.effects)
        }

    @Test
    fun `EC-019 돌아간 폼을 연 채 되살아나면 다시 열지 않고 고친 결과로 친구 초대에 돌아온다`() =
        runTest {
            val run = backToRoomForm()

            val revived = revive(run)
            revived.assertUntouched(OnboardingStep.ROOM_FORM)

            revived.send(OnboardingFlowIntent.RoomUpdated)

            revived.assertUntouched(OnboardingStep.INVITE)
            assertEquals(ROOM_ID, revived.state.createdRoomId)
        }

    @Test
    fun `돌아간 폼이 열리기 전에 되살아나면 그 방의 친구 초대를 연다`() =
        runTest {
            val run = backToRoomForm(isOpened = false)

            val revived = revive(run)

            assertEquals(OnboardingStep.INVITE, revived.state.step)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToInvite(ROOM_ID)), revived.effects)
        }

    // endregion

    // region US5 다시 켜기

    @Test
    fun `TS-037 TS-038 EC-036 첫 공동방 생성에서 껐으면 빈 폼을 연다`() =
        runTest {
            givenStopped(OnboardingStep.ROOM_FORM)

            val run = open()

            assertEquals(OnboardingStep.ROOM_FORM, run.state.step)
            assertFalse(run.state.isLoading)
            assertEquals(listOf(Call.SetCurrentStep(OnboardingStep.ROOM_FORM)), callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.LaunchRoomForm(roomId = null)), run.effects)
        }

    @Test
    fun `TS-043 친구 초대에서 껐으면 같은 방의 친구 초대를 연다`() =
        runTest {
            givenStopped(OnboardingStep.INVITE, createdRoomId = ROOM_ID)

            val run = open()

            assertEquals(OnboardingStep.INVITE, run.state.step)
            assertEquals(ROOM_ID, run.state.createdRoomId)
            assertEquals(listOf(Call.SetCurrentStep(OnboardingStep.INVITE)), callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToInvite(ROOM_ID)), run.effects)
        }

    @Test
    fun `TS-044 튜토리얼에서 껐으면 튜토리얼을 연다`() =
        runTest {
            givenStopped(OnboardingStep.TUTORIAL)

            val run = open()

            assertEquals(OnboardingStep.TUTORIAL, run.state.step)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)
        }

    @Test
    fun `이어 갈 단계도 기록이 끝난 뒤에 연다`() =
        runTest {
            givenStopped(OnboardingStep.ROOM_FORM, createdRoomId = ROOM_ID)
            val writeGate = holdWrites()

            val run = open()

            assertEquals(listOf(Call.SetCurrentStep(OnboardingStep.INVITE)), callLog.calls)
            assertTrue(run.effects.isEmpty())

            writeGate.complete(Unit)
            runCurrent()

            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToInvite(ROOM_ID)), run.effects)
        }

    @Test
    fun `EC-034 프로필을 저장하고 다음 단계가 열리기 전에 껐으면 회원은 첫 공동방 생성을 연다`() =
        runTest {
            givenStopped(OnboardingStep.PROFILE)

            val run = open()

            assertEquals(listOf(Call.SetCurrentStep(OnboardingStep.ROOM_FORM)), callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.LaunchRoomForm(roomId = null)), run.effects)
        }

    @Test
    fun `EC-034 프로필을 저장하고 다음 단계가 열리기 전에 껐으면 비회원은 튜토리얼을 연다`() =
        runTest {
            sessionRepository.state = GUEST
            givenStopped(OnboardingStep.PROFILE)

            val run = open()

            assertEquals(listOf(Call.SetCurrentStep(OnboardingStep.TUTORIAL)), callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)
        }

    /** 프로필이 없으면 스플래시가 기록을 비운 뒤 온보딩을 연다. */
    @Test
    fun `TS-039 프로필을 입력하다 껐으면 비회원도 프로필 설정을 연다`() =
        runTest {
            sessionRepository.state = GUEST

            val run = open()

            assertEquals(OnboardingStep.PROFILE, run.state.step)
            assertEquals(listOf(OnboardingFlowSideEffect.LaunchProfile), run.effects)
        }

    @Test
    fun `EC-021 로그인 도입 전에 멈춘 비회원은 지금 세션으로 적고 튜토리얼을 연다`() =
        runTest {
            sessionRepository.state = GUEST
            givenStopped(OnboardingStep.INVITE, createdRoomId = ROOM_ID, sessionId = null)

            val run = open()

            assertEquals(listOf(Call.SetCurrentStep(OnboardingStep.TUTORIAL)), callLog.calls)
            assertEquals(GUEST.id, progressRepository.progress.sessionId)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)
        }

    @Test
    fun `로그인 도입 전에 멈춘 기록은 회원에게도 비우지 않고 이어 간다`() =
        runTest {
            givenStopped(OnboardingStep.INVITE, createdRoomId = ROOM_ID, sessionId = null)

            val run = open()

            assertEquals(listOf(Call.SetCurrentStep(OnboardingStep.INVITE)), callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToInvite(ROOM_ID)), run.effects)
        }

    @Test
    fun `FR-028 다른 세션에서 멈춘 기록은 비우고 처음부터 시작한다`() =
        runTest {
            givenStopped(
                OnboardingStep.INVITE,
                createdRoomId = ROOM_ID,
                invitedRoomId = INVITED_ROOM_ID,
                sessionId = "other-session",
            )

            val run = open()

            assertEquals(listOf(Call.Reset, Call.SetCurrentStep(OnboardingStep.PROFILE)), callLog.calls)
            assertEquals(OnboardingProgress(sessionId = MEMBER.id), progressRepository.progress)
            assertNull(run.state.createdRoomId)
            assertNull(run.state.invitedRoomId)
            assertEquals(listOf(OnboardingFlowSideEffect.LaunchProfile), run.effects)
        }

    @Test
    fun `TS-045 다른 세션에서 마친 기록은 비우고 처음부터 시작한다`() =
        runTest {
            progressRepository.progress =
                OnboardingProgress(
                    lastStep = OnboardingStep.TUTORIAL,
                    isCompleted = true,
                    sessionId = "other-session",
                )

            val run = open()

            assertEquals(OnboardingProgress(sessionId = MEMBER.id), progressRepository.progress)
            assertEquals(listOf(OnboardingFlowSideEffect.LaunchProfile), run.effects)
        }

    @Test
    fun `EC-019 프로필 설정을 연 채 되살아나면 다시 열지 않고 결과를 기다린다`() =
        runTest {
            val run = advancedTo(OnboardingStep.PROFILE)
            run.send(OnboardingFlowIntent.DelegateOpened(DelegateScreen.PROFILE))

            val revived = revive(run)

            assertFalse(revived.state.isLoading)
            revived.assertUntouched(OnboardingStep.PROFILE)

            revived.send(OnboardingFlowIntent.ProfileSaved)

            assertEquals(listOf(OnboardingFlowSideEffect.LaunchRoomForm(roomId = null)), revived.effects)
        }

    @Test
    fun `EC-019 공동방 폼을 연 채 되살아나면 다시 열지 않고 결과를 기다린다`() =
        runTest {
            val run = advancedTo(OnboardingStep.ROOM_FORM)
            run.send(OnboardingFlowIntent.DelegateOpened(DelegateScreen.ROOM_CREATE))

            val revived = revive(run)
            revived.assertUntouched(OnboardingStep.ROOM_FORM)

            revived.send(OnboardingFlowIntent.RoomCreated(ROOM_ID))

            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToInvite(ROOM_ID)), revived.effects)
        }

    @Test
    fun `EC-019 시작 판정보다 먼저 온 결과는 판정이 끝난 뒤에 처리한다`() =
        runTest {
            val run = advancedTo(OnboardingStep.PROFILE)
            run.send(OnboardingFlowIntent.DelegateOpened(DelegateScreen.PROFILE))

            val revived = revive(run, start = false)
            revived.send(OnboardingFlowIntent.ProfileSaved)
            assertTrue(callLog.calls.isEmpty())
            assertTrue(revived.effects.isEmpty())

            revived.send(OnboardingFlowIntent.Start(fromInviteLink = false))

            assertEquals(listOf(Call.SetCurrentStep(OnboardingStep.ROOM_FORM)), callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.LaunchRoomForm(roomId = null)), revived.effects)
        }

    @Test
    fun `EC-019 기록을 읽는 사이에 온 결과도 판정이 끝난 뒤에 처리한다`() =
        runTest {
            val run = advancedTo(OnboardingStep.ROOM_FORM)
            run.send(OnboardingFlowIntent.DelegateOpened(DelegateScreen.ROOM_CREATE))
            val readGate = CompletableDeferred<Unit>()
            progressRepository.readGate = readGate

            val revived = revive(run)
            revived.send(OnboardingFlowIntent.RoomCreated(ROOM_ID))
            assertTrue(revived.effects.isEmpty())

            readGate.complete(Unit)
            runCurrent()

            assertEquals(ROOM_ID, progressRepository.progress.createdRoomId)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToInvite(ROOM_ID)), revived.effects)
        }

    /** 표시가 남으면 열려 있지 않은 화면의 결과를 영원히 기다린다. */
    @Test
    fun `EC-019 결과를 처리한 뒤 되살아나면 기다리지 않고 지금 단계를 연다`() =
        runTest {
            val run = advancedTo(OnboardingStep.PROFILE)
            run.send(
                OnboardingFlowIntent.DelegateOpened(DelegateScreen.PROFILE),
                OnboardingFlowIntent.ProfileSaved,
            )

            val revived = revive(run)

            assertEquals(listOf(OnboardingFlowSideEffect.LaunchRoomForm(roomId = null)), revived.effects)
        }

    @Test
    fun `EC-019 판정 전에 온 결과를 처리한 뒤 다시 되살아나도 기다리지 않는다`() =
        runTest {
            val run = advancedTo(OnboardingStep.PROFILE)
            run.send(OnboardingFlowIntent.DelegateOpened(DelegateScreen.PROFILE))
            val revived = revive(run, start = false)
            revived.send(
                OnboardingFlowIntent.ProfileSaved,
                OnboardingFlowIntent.Start(fromInviteLink = false),
            )

            val revivedAgain = revive(revived)

            assertEquals(listOf(OnboardingFlowSideEffect.LaunchRoomForm(roomId = null)), revivedAgain.effects)
        }

    @Test
    fun `EC-019 프로필 설정을 열기 직전에 꺼졌다 되살아나면 프로필 설정을 연다`() =
        runTest {
            val run = advancedTo(OnboardingStep.PROFILE)

            val revived = revive(run)

            assertEquals(OnboardingStep.PROFILE, revived.state.step)
            assertFalse(Call.Reset in callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.LaunchProfile), revived.effects)
        }

    @Test
    fun `완료를 적은 뒤 메인을 열기 전에 되살아나면 온보딩을 다시 열지 않고 홈을 연다`() =
        runTest {
            val run = advancedTo(OnboardingStep.TUTORIAL)
            run.send(OnboardingFlowIntent.TutorialFinished)

            val revived = revive(run)

            assertTrue(progressRepository.progress.isCompleted)
            assertFalse(Call.Reset in callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHome), revived.effects)
        }

    /** 로그인 화면이 완료를 적은 뒤, 프로필 설정이 결과를 넘기기 전에 꺼진 경우다. */
    @Test
    fun `기다리는 위임 화면이 있으면 마친 기록이 있어도 결과를 먼저 기다린다`() =
        runTest {
            sessionRepository.state = GUEST
            val run = advancedTo(OnboardingStep.PROFILE)
            run.send(OnboardingFlowIntent.DelegateOpened(DelegateScreen.PROFILE))
            login(PROFILE)

            val revived = revive(run)
            revived.assertUntouched(OnboardingStep.PROFILE)

            revived.send(OnboardingFlowIntent.ProfileSignedIn)

            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHome), revived.effects)
        }

    // endregion

    // region US6 둘러보기

    @Test
    fun `TS-047 비회원이 프로필을 저장하면 튜토리얼을 연다`() =
        runTest {
            sessionRepository.state = GUEST
            val run = advancedTo(OnboardingStep.PROFILE)

            run.send(OnboardingFlowIntent.ProfileSaved)

            assertEquals(OnboardingStep.TUTORIAL, run.state.step)
            assertEquals(listOf(Call.SetCurrentStep(OnboardingStep.TUTORIAL)), callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)
        }

    @Test
    fun `TS-048 비회원이 처음 쓰는 계정으로 로그인해 저장하면 첫 공동방 생성을 연다`() =
        runTest {
            sessionRepository.state = GUEST
            val run = advancedTo(OnboardingStep.PROFILE)

            login(profile = null)
            run.send(OnboardingFlowIntent.ProfileSaved)

            assertEquals(OnboardingStep.ROOM_FORM, run.state.step)
            assertEquals(listOf(OnboardingFlowSideEffect.LaunchRoomForm(roomId = null)), run.effects)
        }

    @Test
    fun `TS-049 비회원은 초대가 있어도 참여하지 않고 마칠 때 완료를 적은 다음 초대를 지운다`() =
        runTest {
            sessionRepository.state = GUEST
            pendingInvitationRepository.inviteCode = INVITE_CODE
            val run = advancedTo(OnboardingStep.PROFILE)

            run.send(OnboardingFlowIntent.ProfileSaved)

            assertEquals(listOf(Call.SetCurrentStep(OnboardingStep.TUTORIAL)), callLog.calls)
            assertEquals(INVITE_CODE, pendingInvitationRepository.inviteCode)

            run.settle()
            run.send(OnboardingFlowIntent.TutorialFinished)

            assertEquals(listOf(Call.MarkCompleted, Call.ClearInvitation), callLog.calls)
            assertNull(pendingInvitationRepository.inviteCode)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHome), run.effects)
        }

    @Test
    fun `EC-024 초대를 기억한 비회원이 튜토리얼에서 껐다 켜면 초대를 둔 채 튜토리얼을 연다`() =
        runTest {
            sessionRepository.state = GUEST
            pendingInvitationRepository.inviteCode = INVITE_CODE
            givenStopped(OnboardingStep.TUTORIAL)

            val run = open()

            assertEquals(listOf(Call.SetCurrentStep(OnboardingStep.TUTORIAL)), callLog.calls)
            assertEquals(INVITE_CODE, pendingInvitationRepository.inviteCode)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)
        }

    @Test
    fun `FR-030 비회원이 완료를 적고 초대를 지우기 전에 되살아나면 초대를 지우고 홈을 연다`() =
        runTest {
            sessionRepository.state = GUEST
            val run = advancedTo(OnboardingStep.TUTORIAL)
            run.send(OnboardingFlowIntent.TutorialFinished)
            pendingInvitationRepository.inviteCode = INVITE_CODE

            val revived = revive(run)

            assertNull(pendingInvitationRepository.inviteCode)
            assertEquals(emptyList<Call>(), callLog.calls.filterIsInstance<Call.PreviewInvitation>())
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHome), revived.effects)
        }

    @Test
    fun `TS-046 비회원이 프로필이 있는 계정으로 로그인하면 완료를 적고 홈을 한 번 연다`() =
        runTest {
            sessionRepository.state = GUEST
            val run = advancedTo(OnboardingStep.PROFILE)
            login(PROFILE)
            callLog.clear()
            val writeGate = holdWrites()

            run.send(OnboardingFlowIntent.ProfileSignedIn, OnboardingFlowIntent.ProfileSignedIn)
            assertTrue(run.effects.isEmpty())
            writeGate.complete(Unit)
            runCurrent()

            assertEquals(listOf(Call.MarkCompleted), callLog.calls)
            assertTrue(progressRepository.progress.isCompleted)
            assertEquals(NEW_MEMBER.id, progressRepository.progress.sessionId)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHome), run.effects)
        }

    // endregion

    // region US7 초대로 첫 가입

    @Test
    fun `TS-050 프로필을 저장하면 단계를 먼저 적고 참여해 방을 적은 다음 초대를 지운다`() =
        runTest {
            pendingInvitationRepository.inviteCode = INVITE_CODE
            val run = advancedTo(OnboardingStep.PROFILE)

            run.send(OnboardingFlowIntent.ProfileSaved)

            assertEquals(JOINED_BEFORE_TUTORIAL, callLog.calls)
            assertNull(pendingInvitationRepository.inviteCode)
            assertEquals(OnboardingStep.TUTORIAL, run.state.step)
            assertEquals(INVITED_ROOM_ID, run.state.invitedRoomId)
            assertEquals(InvitationStatus.Idle, run.state.invitation)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)
        }

    @Test
    fun `EC-026 단계의 기록이 끝나기 전에는 참여하지 않는다`() =
        runTest {
            pendingInvitationRepository.inviteCode = INVITE_CODE
            val run = advancedTo(OnboardingStep.PROFILE)
            val writeGate = holdWrites()

            run.send(OnboardingFlowIntent.ProfileSaved)
            assertEquals(listOf(Call.SetCurrentStep(OnboardingStep.TUTORIAL)), callLog.calls)

            writeGate.complete(Unit)
            runCurrent()

            assertEquals(JOINED_BEFORE_TUTORIAL, callLog.calls)
        }

    @Test
    fun `TS-051 참여한 뒤 튜토리얼을 마치면 방을 확인하고 완료를 적은 다음 그 방을 연다`() =
        runTest {
            pendingInvitationRepository.inviteCode = INVITE_CODE
            val run = advancedTo(OnboardingStep.PROFILE)
            run.send(OnboardingFlowIntent.ProfileSaved)
            run.settle()

            run.send(OnboardingFlowIntent.TutorialFinished)

            assertEquals(listOf(Call.GetRoom(INVITED_ROOM_ID), Call.MarkCompleted), callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHomeWithRoom(INVITED_ROOM_ID)), run.effects)
        }

    @Test
    fun `TS-052 프로필이 없는 회원은 초대를 기억한 채 프로필 설정부터 하고 저장하면 참여한다`() =
        runTest {
            pendingInvitationRepository.inviteCode = INVITE_CODE

            val run = open()

            assertEquals(listOf(Call.Reset, Call.SetCurrentStep(OnboardingStep.PROFILE)), callLog.calls)
            assertEquals(INVITE_CODE, pendingInvitationRepository.inviteCode)
            assertEquals(listOf(OnboardingFlowSideEffect.LaunchProfile), run.effects)

            run.settle()
            run.send(OnboardingFlowIntent.ProfileSaved)

            assertEquals(JOINED_BEFORE_TUTORIAL, callLog.calls)
        }

    @Test
    fun `TS-053 참여한 뒤 껐다 켜면 튜토리얼부터 이어지고 마치면 초대받은 방을 연다`() =
        runTest {
            givenStopped(OnboardingStep.TUTORIAL, invitedRoomId = INVITED_ROOM_ID)

            val run = open()

            assertEquals(INVITED_ROOM_ID, run.state.invitedRoomId)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)

            run.settle()
            run.send(OnboardingFlowIntent.TutorialFinished)

            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHomeWithRoom(INVITED_ROOM_ID)), run.effects)
        }

    @Test
    fun `TS-054 계속 둘러보기를 고른 뒤 로그인해 프로필을 저장하면 참여한다`() =
        runTest {
            sessionRepository.state = GUEST
            pendingInvitationRepository.inviteCode = INVITE_CODE
            val run = advancedTo(OnboardingStep.PROFILE)

            login(profile = null)
            callLog.clear()
            run.send(OnboardingFlowIntent.ProfileSaved)

            assertEquals(JOINED_BEFORE_TUTORIAL, callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)
        }

    @Test
    fun `TS-055 저장하기 전에 다른 초대 링크를 누르면 마지막 초대에만 참여한다`() =
        runTest {
            pendingInvitationRepository.inviteCode = INVITE_CODE
            val run = advancedTo(OnboardingStep.PROFILE)

            pendingInvitationRepository.inviteCode = OTHER_INVITE_CODE
            run.send(OnboardingFlowIntent.ProfileSaved)

            assertEquals(
                listOf(Call.JoinRoom(OTHER_INVITED_ROOM_ID, OTHER_INVITE_CODE)),
                callLog.calls.filterIsInstance<Call.JoinRoom>(),
            )
            assertEquals(OTHER_INVITED_ROOM_ID, run.state.invitedRoomId)
        }

    @Test
    fun `FR-029 참여하는 사이 다른 초대로 바뀌면 새 초대는 지우지 않는다`() =
        runTest {
            pendingInvitationRepository.inviteCode = INVITE_CODE
            val run = advancedTo(OnboardingStep.PROFILE)
            val gate = holdJoin()
            run.send(OnboardingFlowIntent.ProfileSaved)

            pendingInvitationRepository.inviteCode = OTHER_INVITE_CODE
            gate.complete(Unit)
            runCurrent()

            assertEquals(INVITED_ROOM_ID, run.state.invitedRoomId)
            assertEquals(OTHER_INVITE_CODE, pendingInvitationRepository.inviteCode)
        }

    @Test
    fun `TS-064 참여가 1초를 넘기면 진행 표시를 보이고 끝나면 거둔다`() =
        runTest {
            pendingInvitationRepository.inviteCode = INVITE_CODE
            val run = advancedTo(OnboardingStep.PROFILE)
            val gate = holdJoin()

            run.send(OnboardingFlowIntent.ProfileSaved)
            assertEquals(InvitationStatus.InProgress(isProgressVisible = false), run.state.invitation)

            advanceTimeBy(999.milliseconds)
            assertEquals(InvitationStatus.InProgress(isProgressVisible = false), run.state.invitation)

            advanceTimeBy(2.milliseconds)
            assertEquals(InvitationStatus.InProgress(isProgressVisible = true), run.state.invitation)

            gate.complete(Unit)
            runCurrent()
            assertEquals(InvitationStatus.Idle, run.state.invitation)
        }

    @Test
    fun `TS-064 1초 안에 참여하면 진행 표시가 뒤늦게 켜지지 않는다`() =
        runTest {
            pendingInvitationRepository.inviteCode = INVITE_CODE
            val run = advancedTo(OnboardingStep.PROFILE)
            val gate = holdJoin()
            run.send(OnboardingFlowIntent.ProfileSaved)

            advanceTimeBy(500.milliseconds)
            gate.complete(Unit)
            runCurrent()
            advanceTimeBy(5.seconds)

            assertEquals(InvitationStatus.Idle, run.state.invitation)
            assertFalse(run.states.any { it.invitation == InvitationStatus.InProgress(isProgressVisible = true) })
        }

    @Test
    fun `TS-064 참여하는 동안 온 다른 입력은 받지 않는다`() =
        runTest {
            pendingInvitationRepository.inviteCode = INVITE_CODE
            val run = advancedTo(OnboardingStep.PROFILE)
            val gate = holdJoin()
            run.send(OnboardingFlowIntent.ProfileSaved)

            run.send(OnboardingFlowIntent.ProfileSaved, OnboardingFlowIntent.TutorialFinished)
            gate.complete(Unit)
            runCurrent()

            assertEquals(JOINED_BEFORE_TUTORIAL, callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)
        }

    @Test
    fun `EC-026 참여를 마치기 전에 껐다 켜면 다시 참여한 뒤 튜토리얼을 연다`() =
        runTest {
            pendingInvitationRepository.inviteCode = INVITE_CODE
            val run = advancedTo(OnboardingStep.PROFILE)
            holdJoin()
            run.send(OnboardingFlowIntent.ProfileSaved)
            roomInvitationRepository.gate = null

            val reopened = reopen(run)

            assertEquals(JOINED_BEFORE_TUTORIAL, callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), reopened.effects)
        }

    @Test
    fun `TS-071 EC-033 첫 공동방 생성에서 멈춘 회원에게 초대가 있으면 폼 대신 참여하고 튜토리얼을 연다`() =
        runTest {
            pendingInvitationRepository.inviteCode = INVITE_CODE
            givenStopped(OnboardingStep.ROOM_FORM)

            val run = open()

            assertEquals(JOINED_BEFORE_TUTORIAL, callLog.calls)
            assertEquals(OnboardingStep.TUTORIAL, run.state.step)
            assertFalse(run.state.isLoading)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)

            run.settle()
            run.send(OnboardingFlowIntent.TutorialFinished)

            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHomeWithRoom(INVITED_ROOM_ID)), run.effects)
        }

    @Test
    fun `EC-033 친구 초대에서 멈춘 회원이 초대에 참여해도 만든 방은 남는다`() =
        runTest {
            pendingInvitationRepository.inviteCode = INVITE_CODE
            givenStopped(OnboardingStep.INVITE, createdRoomId = ROOM_ID)

            val run = open()

            assertEquals(ROOM_ID, progressRepository.progress.createdRoomId)
            assertEquals(INVITED_ROOM_ID, progressRepository.progress.invitedRoomId)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)
        }

    @Test
    fun `기다리는 위임 화면이 있으면 초대가 있어도 결과를 먼저 기다린다`() =
        runTest {
            pendingInvitationRepository.inviteCode = INVITE_CODE
            val run = advancedTo(OnboardingStep.PROFILE)
            run.send(OnboardingFlowIntent.DelegateOpened(DelegateScreen.PROFILE))

            val revived = revive(run)
            revived.assertUntouched(OnboardingStep.PROFILE)

            revived.send(OnboardingFlowIntent.ProfileSaved)

            assertEquals(JOINED_BEFORE_TUTORIAL, callLog.calls)
        }

    /** 이때의 `PROFILE` 기록은 프로필이 저장됐다는 뜻이 아니다. */
    @Test
    fun `프로필 설정을 열기 직전에 되살아나면 초대가 있어도 프로필 설정을 먼저 연다`() =
        runTest {
            pendingInvitationRepository.inviteCode = INVITE_CODE
            val run = advancedTo(OnboardingStep.PROFILE)

            val revived = revive(run)

            assertEquals(emptyList<Call>(), callLog.calls.filterIsInstance<Call.PreviewInvitation>())
            assertEquals(listOf(OnboardingFlowSideEffect.LaunchProfile), revived.effects)
        }

    @Test
    fun `EC-025 참여한 방이 없어졌으면 완료를 적고 참여할 수 없다는 안내와 함께 홈을 연다`() =
        runTest {
            listOf(403, 404).forEach { code ->
                roomRepository.failure = http(code)
                givenStopped(OnboardingStep.TUTORIAL, invitedRoomId = INVITED_ROOM_ID)
                val run = open()
                run.settle()

                run.send(OnboardingFlowIntent.TutorialFinished)

                assertEquals(listOf(Call.GetRoom(INVITED_ROOM_ID), Call.MarkCompleted), callLog.calls)
                assertEquals(
                    listOf(OnboardingFlowSideEffect.NavigateToHomeWithUnavailableInvite(inviteCode = "")),
                    run.effects,
                )
            }
        }

    @Test
    fun `FR-031 참여한 방을 확인하지 못했으면 그 방을 그대로 연다`() =
        runTest {
            listOf(http(500), MinoDomainException.Network(IOException())).forEach { failure ->
                roomRepository.failure = failure
                givenStopped(OnboardingStep.TUTORIAL, invitedRoomId = INVITED_ROOM_ID)
                val run = open()
                run.settle()

                run.send(OnboardingFlowIntent.TutorialFinished)

                assertTrue(progressRepository.progress.isCompleted)
                assertEquals(
                    listOf(OnboardingFlowSideEffect.NavigateToHomeWithRoom(INVITED_ROOM_ID)),
                    run.effects,
                )
            }
        }

    @Test
    fun `방을 확인하다 매핑되지 않은 예외가 나면 그 방을 연 뒤 전역 핸들러로 전파한다`() =
        runTest {
            val bug = IllegalStateException("매핑되지 않은 실패")
            roomRepository.failure = bug
            givenStopped(OnboardingStep.TUTORIAL, invitedRoomId = INVITED_ROOM_ID)
            val run = open()
            run.settle()

            run.send(OnboardingFlowIntent.TutorialFinished)

            assertTrue(progressRepository.progress.isCompleted)
            assertEquals(
                listOf(OnboardingFlowSideEffect.NavigateToHomeWithRoom(INVITED_ROOM_ID)),
                run.effects,
            )
            assertSame(bug, UncaughtErrorHandler.errors.first())
        }

    @Test
    fun `방을 확인하는 동안 입력을 막고 1초 뒤 진행 표시를 보이며 연달아 눌러도 한 번만 마친다`() =
        runTest {
            givenStopped(OnboardingStep.TUTORIAL, invitedRoomId = INVITED_ROOM_ID)
            val run = open()
            run.settle()
            val gate = CompletableDeferred<Unit>()
            roomRepository.gate = gate

            run.send(OnboardingFlowIntent.TutorialFinished, OnboardingFlowIntent.TutorialFinished)
            assertEquals(InvitationStatus.InProgress(isProgressVisible = false), run.state.invitation)

            advanceTimeBy(1001.milliseconds)
            assertEquals(InvitationStatus.InProgress(isProgressVisible = true), run.state.invitation)

            gate.complete(Unit)
            runCurrent()

            assertEquals(listOf(Call.GetRoom(INVITED_ROOM_ID), Call.MarkCompleted), callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHomeWithRoom(INVITED_ROOM_ID)), run.effects)
        }

    @Test
    fun `같은 세션에서 마치고 되살아나면 참여한 방을 연다`() =
        runTest {
            givenStopped(OnboardingStep.TUTORIAL, invitedRoomId = INVITED_ROOM_ID)
            val run = open()
            run.send(OnboardingFlowIntent.TutorialFinished)

            val revived = revive(run)

            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHomeWithRoom(INVITED_ROOM_ID)), revived.effects)
        }

    @Test
    fun `FR-028 프로필이 있는 계정으로 로그인해 완료를 적고 되살아나면 이전 계정의 초대받은 방으로 가지 않는다`() =
        runTest {
            givenStopped(OnboardingStep.TUTORIAL, createdRoomId = ROOM_ID, invitedRoomId = INVITED_ROOM_ID)
            val run = open()

            login(PROFILE)
            val revived = revive(run)

            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHome), revived.effects)
            assertEquals(emptyList<Call>(), callLog.calls.filterIsInstance<Call.GetRoom>())
        }

    // endregion

    // region US8 프로필이 있는 회원의 초대

    @Test
    fun `TS-058 프로필이 있는 계정으로 로그인하면 참여하고 완료를 적은 다음 초대를 지우고 그 방을 연다`() =
        runTest {
            sessionRepository.state = GUEST
            pendingInvitationRepository.inviteCode = INVITE_CODE
            val run = advancedTo(OnboardingStep.PROFILE)
            login(PROFILE)
            callLog.clear()

            run.send(OnboardingFlowIntent.ProfileSignedIn)

            assertEquals(JOIN + Call.MarkCompleted + Call.ForgetInvitation(INVITE_CODE), callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHomeWithRoom(INVITED_ROOM_ID)), run.effects)
        }

    @Test
    fun `EC-028 초대 링크로 열렸고 참여하면 완료를 적고 튜토리얼 없이 그 방을 연다`() =
        runTest {
            pendingInvitationRepository.inviteCode = INVITE_CODE
            givenStopped(OnboardingStep.ROOM_FORM)

            val run = open(fromInviteLink = true)

            assertEquals(
                listOf<Call>(Call.SetCurrentStep(OnboardingStep.TUTORIAL)) +
                    JOIN + Call.MarkCompleted + Call.ForgetInvitation(INVITE_CODE),
                callLog.calls,
            )
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHomeWithRoom(INVITED_ROOM_ID)), run.effects)
        }

    /** 되살아난 것은 앱을 다시 켠 경우이므로 초대 링크로 열렸다는 사실을 잊는다. */
    @Test
    fun `EC-033 초대 링크로 열려 참여하는 사이 꺼졌다 되살아나면 참여한 뒤 튜토리얼을 연다`() =
        runTest {
            pendingInvitationRepository.inviteCode = INVITE_CODE
            givenStopped(OnboardingStep.ROOM_FORM)
            holdJoin()
            val run = open(fromInviteLink = true)
            roomInvitationRepository.gate = null

            val revived = revive(run)

            assertFalse(progressRepository.progress.isCompleted)
            assertEquals(INVITED_ROOM_ID, progressRepository.progress.invitedRoomId)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), revived.effects)
        }

    @Test
    fun `완료를 적은 뒤 초대가 남은 채 되살아나면 참여하고 튜토리얼 없이 그 방을 연다`() =
        runTest {
            val revived = reviveCompletedWithInvitation()

            assertEquals(JOIN + Call.MarkCompleted + Call.ForgetInvitation(INVITE_CODE), callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHomeWithRoom(INVITED_ROOM_ID)), revived.effects)
        }

    // endregion

    // region US9 참여하지 못함

    @Test
    fun `TS-060 프로필을 저장했는데 참여할 수 없으면 초대를 지우고 확인창을 보인 뒤 튜토리얼을 거쳐 홈으로 간다`() =
        runTest {
            pendingInvitationRepository.inviteCode = INVITE_CODE
            roomInvitationRepository.failure = http(404)
            val run = advancedTo(OnboardingStep.PROFILE)

            run.send(OnboardingFlowIntent.ProfileSaved)

            assertEquals(
                listOf(
                    Call.SetCurrentStep(OnboardingStep.TUTORIAL),
                    Call.PreviewInvitation(INVITE_CODE),
                    Call.ForgetInvitation(INVITE_CODE),
                ),
                callLog.calls,
            )
            run.assertUnavailableThenHome()
        }

    @Test
    fun `TS-072 TS-074 멈춘 회원이 참여할 수 없으면 초대 링크로 열렸어도 튜토리얼을 거쳐 홈으로 간다`() =
        runTest {
            listOf(false, true).forEach { fromInviteLink ->
                val run = openStoppedAtRoomForm(fromInviteLink, failure = http(404))

                assertNull(pendingInvitationRepository.inviteCode)
                run.assertUnavailableThenHome()
            }
        }

    @Test
    fun `TS-061 참여할 수 없다고 안내한 뒤 껐다 켜면 다시 참여하지 않는다`() =
        runTest {
            val run = openStoppedAtRoomForm(failure = http(404))

            val reopened = reopen(run)

            assertEquals(emptyList<Call>(), callLog.calls.filterIsInstance<Call.PreviewInvitation>())
            assertEquals(InvitationStatus.Idle, reopened.state.invitation)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), reopened.effects)
        }

    /** 안내와 초대의 삭제는 메인이 맡는다. */
    @Test
    fun `FR-033 로그인한 뒤 참여할 수 없으면 초대를 남긴 채 완료를 적고 코드를 실어 홈을 연다`() =
        runTest {
            val run = signedInWithInvitation(failure = http(404))

            assertEquals(listOf(Call.PreviewInvitation(INVITE_CODE), Call.MarkCompleted), callLog.calls)
            assertEquals(INVITE_CODE, pendingInvitationRepository.inviteCode)
            assertEquals(
                listOf(OnboardingFlowSideEffect.NavigateToHomeWithUnavailableInvite(INVITE_CODE)),
                run.effects,
            )
        }

    @Test
    fun `UX-009 연결 실패와 그 밖의 실패를 갈라 알리고 초대를 남긴다`() =
        runTest {
            val expectations =
                listOf(
                    MinoDomainException.Network(IOException()) to true,
                    http(500) to false,
                    http(401) to false,
                    MinoDomainException.Auth(IOException()) to false,
                )

            expectations.forEach { (failure, isNetworkError) ->
                val run = openStoppedAtRoomForm(failure = failure)

                assertEquals(InvitationStatus.Failed(isNetworkError), run.state.invitation)
                assertEquals(INVITE_CODE, pendingInvitationRepository.inviteCode)
                assertTrue(run.effects.isEmpty())
            }
        }

    @Test
    fun `매핑되지 않은 예외는 진행 표시를 거두고 실패를 알린 뒤 전역 핸들러로 전파한다`() =
        runTest {
            val bug = IllegalStateException("매핑되지 않은 실패")

            val run = openStoppedAtRoomForm(failure = bug)

            assertEquals(InvitationStatus.Failed(isNetworkError = false), run.state.invitation)
            assertEquals(INVITE_CODE, pendingInvitationRepository.inviteCode)
            assertSame(bug, UncaughtErrorHandler.errors.first())
        }

    @Test
    fun `FR-034 세션이 끝난 실패에는 확인창을 띄우지 않고 초대를 남긴다`() =
        runTest {
            roomInvitationRepository.beforeResponse = { sessionRepository.state = SessionState.None }

            val run = openStoppedAtRoomForm(failure = http(401))

            assertNoDialog(run)
            assertEquals(INVITE_CODE, pendingInvitationRepository.inviteCode)
            assertTrue(run.effects.isEmpty())
        }

    @Test
    fun `참여하는 사이 화면이 사라진 것은 실패로 다루지 않는다`() =
        runTest {
            pendingInvitationRepository.inviteCode = INVITE_CODE
            val run = advancedTo(OnboardingStep.PROFILE)
            holdJoin()
            run.send(OnboardingFlowIntent.ProfileSaved)

            run.kill()
            runCurrent()

            assertNoDialog(run)
            assertEquals(INVITE_CODE, pendingInvitationRepository.inviteCode)
        }

    @Test
    fun `TS-062 다시 시도해 참여하면 튜토리얼을 연다`() =
        runTest {
            val run = openStoppedAtRoomForm(failure = NETWORK_FAILURE)
            roomInvitationRepository.failure = null
            callLog.clear()

            run.send(OnboardingFlowIntent.InvitationRetryClicked)

            assertEquals(InvitationStatus.Idle, run.state.invitation)
            assertEquals(INVITED_ROOM_ID, progressRepository.progress.invitedRoomId)
            assertNull(pendingInvitationRepository.inviteCode)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)
        }

    @Test
    fun `TS-062 EC-028 초대 링크로 열렸으면 다시 시도해 참여해도 튜토리얼 없이 그 방을 연다`() =
        runTest {
            val run = openStoppedAtRoomForm(fromInviteLink = true, failure = NETWORK_FAILURE)
            roomInvitationRepository.failure = null

            run.send(OnboardingFlowIntent.InvitationRetryClicked)

            assertTrue(progressRepository.progress.isCompleted)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHomeWithRoom(INVITED_ROOM_ID)), run.effects)
        }

    @Test
    fun `TS-062 프로필이 있는 계정으로 로그인했으면 다시 시도해 참여한 뒤 바로 그 방을 연다`() =
        runTest {
            val run = signedInWithInvitation(failure = NETWORK_FAILURE)
            roomInvitationRepository.failure = null
            callLog.clear()

            run.send(OnboardingFlowIntent.InvitationRetryClicked)

            assertEquals(JOIN + Call.MarkCompleted + Call.ForgetInvitation(INVITE_CODE), callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHomeWithRoom(INVITED_ROOM_ID)), run.effects)
        }

    @Test
    fun `EC-031 다시 시도했는데 또 실패하면 확인창을 다시 보인다`() =
        runTest {
            val run = openStoppedAtRoomForm(failure = NETWORK_FAILURE)
            roomInvitationRepository.failure = http(500)

            run.send(OnboardingFlowIntent.InvitationRetryClicked)

            assertEquals(InvitationStatus.Failed(isNetworkError = false), run.state.invitation)
            assertTrue(run.effects.isEmpty())
        }

    @Test
    fun `EC-003 다시 시도를 연달아 눌러도 한 번만 참여한다`() =
        runTest {
            val run = openStoppedAtRoomForm(failure = NETWORK_FAILURE)
            roomInvitationRepository.failure = null
            val gate = holdJoin()
            callLog.clear()

            run.send(OnboardingFlowIntent.InvitationRetryClicked, OnboardingFlowIntent.InvitationRetryClicked)
            assertEquals(InvitationStatus.InProgress(isProgressVisible = false), run.state.invitation)
            gate.complete(Unit)
            runCurrent()

            assertEquals(1, callLog.calls.count { it is Call.PreviewInvitation })
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)
        }

    @Test
    fun `TS-073 TS-075 EC-037 멈춘 회원이 나중에 하기를 누르면 초대를 남긴 채 튜토리얼을 거쳐 홈으로 간다`() =
        runTest {
            listOf(false, true).forEach { fromInviteLink ->
                val run = openStoppedAtRoomForm(fromInviteLink, failure = NETWORK_FAILURE)

                run.send(OnboardingFlowIntent.InvitationLaterClicked, OnboardingFlowIntent.InvitationLaterClicked)

                assertEquals(InvitationStatus.Idle, run.state.invitation)
                assertEquals(OnboardingStep.TUTORIAL, run.state.step)
                assertFalse(progressRepository.progress.isCompleted)
                assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)

                run.settle()
                run.send(OnboardingFlowIntent.TutorialFinished)

                assertEquals(listOf(Call.MarkCompleted), callLog.calls)
                assertEquals(INVITE_CODE, pendingInvitationRepository.inviteCode)
                assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHome), run.effects)
            }
        }

    @Test
    fun `TS-066 로그인한 사용자가 나중에 하기를 연달아 눌러도 초대를 남긴 채 완료를 적고 홈을 한 번 연다`() =
        runTest {
            val run = signedInWithInvitation(failure = NETWORK_FAILURE)
            assertEquals(InvitationStatus.Failed(isNetworkError = true), run.state.invitation)
            callLog.clear()
            val writeGate = holdWrites()

            run.send(OnboardingFlowIntent.InvitationLaterClicked, OnboardingFlowIntent.InvitationLaterClicked)
            assertTrue(run.effects.isEmpty())
            writeGate.complete(Unit)
            runCurrent()

            assertEquals(listOf(Call.MarkCompleted), callLog.calls)
            assertEquals(INVITE_CODE, pendingInvitationRepository.inviteCode)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHome), run.effects)
        }

    @Test
    fun `완료를 적은 뒤 되살아나 참여에 실패하면 알리고 나중에 하기는 홈을 연다`() =
        runTest {
            val revived = reviveCompletedWithInvitation(failure = NETWORK_FAILURE)
            assertEquals(InvitationStatus.Failed(isNetworkError = true), revived.state.invitation)

            revived.send(OnboardingFlowIntent.InvitationLaterClicked)

            assertEquals(INVITE_CODE, pendingInvitationRepository.inviteCode)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHome), revived.effects)
        }

    @Test
    fun `EC-030 EC-032 실패를 알리는 동안이나 미룬 뒤 껐다 켜면 다시 참여하고 튜토리얼을 연다`() =
        runTest {
            listOf(false, true).forEach { isPostponed ->
                val run = openStoppedAtRoomForm(failure = NETWORK_FAILURE)
                if (isPostponed) run.send(OnboardingFlowIntent.InvitationLaterClicked)
                roomInvitationRepository.failure = null

                val reopened = reopen(run)

                assertEquals(JOINED_BEFORE_TUTORIAL, callLog.calls)
                assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), reopened.effects)
            }
        }

    @Test
    fun `EC-035 이미 참여한 방이 있으면 다음 초대에 참여할 수 없거나 미뤄도 그 방을 연다`() =
        runTest {
            listOf(
                http(404) to OnboardingFlowIntent.InvitationUnavailableConfirmed,
                NETWORK_FAILURE to OnboardingFlowIntent.InvitationLaterClicked,
            ).forEach { (failure, answer) ->
                roomInvitationRepository.failure = failure
                pendingInvitationRepository.inviteCode = OTHER_INVITE_CODE
                givenStopped(OnboardingStep.TUTORIAL, invitedRoomId = INVITED_ROOM_ID)
                val run = open()

                run.send(answer)
                assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)

                run.settle()
                run.send(OnboardingFlowIntent.TutorialFinished)

                assertEquals(
                    listOf(OnboardingFlowSideEffect.NavigateToHomeWithRoom(INVITED_ROOM_ID)),
                    run.effects,
                )
            }
        }

    @Test
    fun `참여하기 직전에 초대가 사라졌으면 참여 없이 튜토리얼을 연다`() =
        runTest {
            pendingInvitationRepository.inviteCode = INVITE_CODE
            givenStopped(OnboardingStep.ROOM_FORM)
            val writeGate = holdWrites()
            val run = open()

            pendingInvitationRepository.inviteCode = null
            writeGate.complete(Unit)
            runCurrent()

            assertEquals(listOf(Call.SetCurrentStep(OnboardingStep.TUTORIAL)), callLog.calls)
            assertEquals(InvitationStatus.Idle, run.state.invitation)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)
        }

    @Test
    fun `로그인한 사용자가 다시 시도할 때 초대가 사라졌으면 참여 없이 완료를 적고 홈을 연다`() =
        runTest {
            val run = signedInWithInvitation(failure = NETWORK_FAILURE)
            pendingInvitationRepository.inviteCode = null
            callLog.clear()

            run.send(OnboardingFlowIntent.InvitationRetryClicked)

            assertEquals(listOf(Call.MarkCompleted), callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHome), run.effects)
        }

    @Test
    fun `떠 있지 않은 확인창의 인텐트는 버린다`() =
        runTest {
            val idle = advancedTo(OnboardingStep.PROFILE)
            idle.send(
                OnboardingFlowIntent.InvitationRetryClicked,
                OnboardingFlowIntent.InvitationLaterClicked,
                OnboardingFlowIntent.InvitationUnavailableConfirmed,
            )
            idle.assertUntouched(OnboardingStep.PROFILE)

            val failed = openStoppedAtRoomForm(failure = NETWORK_FAILURE)
            failed.send(OnboardingFlowIntent.InvitationUnavailableConfirmed)
            assertEquals(InvitationStatus.Failed(isNetworkError = true), failed.state.invitation)
            assertTrue(failed.effects.isEmpty())

            val unavailable = openStoppedAtRoomForm(failure = http(404))
            unavailable.send(OnboardingFlowIntent.InvitationRetryClicked, OnboardingFlowIntent.InvitationLaterClicked)
            assertEquals(InvitationStatus.Unavailable, unavailable.state.invitation)
            assertTrue(unavailable.effects.isEmpty())
        }

    @Test
    fun `참여한 방을 적지 못해도 초대를 남긴 채 튜토리얼을 열고 마치면 그 방을 연다`() =
        runTest {
            pendingInvitationRepository.inviteCode = INVITE_CODE
            progressRepository.writeFailures[Call.SetInvitedRoomId(INVITED_ROOM_ID)] = WRITE_FAILURE
            val run = advancedTo(OnboardingStep.PROFILE)

            run.send(OnboardingFlowIntent.ProfileSaved, OnboardingFlowIntent.ProfileSaved)

            assertEquals(JOINED_BEFORE_TUTORIAL - Call.ForgetInvitation(INVITE_CODE), callLog.calls)
            assertEquals(INVITE_CODE, pendingInvitationRepository.inviteCode)
            assertEquals(InvitationStatus.Idle, run.state.invitation)
            assertEquals(INVITED_ROOM_ID, run.state.invitedRoomId)
            run.assertMovedDespiteWriteFailure(OnboardingFlowSideEffect.NavigateToTutorial)

            run.settle()
            run.send(OnboardingFlowIntent.TutorialFinished)

            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHomeWithRoom(INVITED_ROOM_ID)), run.effects)
        }

    @Test
    fun `참여한 방을 적지 못한 채 껐다 켜면 다시 참여한다`() =
        runTest {
            pendingInvitationRepository.inviteCode = INVITE_CODE
            progressRepository.writeFailures[Call.SetInvitedRoomId(INVITED_ROOM_ID)] = WRITE_FAILURE
            val run = advancedTo(OnboardingStep.PROFILE)
            run.send(OnboardingFlowIntent.ProfileSaved)
            progressRepository.writeFailures.clear()

            val reopened = reopen(run)

            assertEquals(JOINED_BEFORE_TUTORIAL, callLog.calls)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), reopened.effects)
        }

    @Test
    fun `참여한 방을 적고 초대를 지우지 못해도 튜토리얼을 연다`() =
        runTest {
            pendingInvitationRepository.inviteCode = INVITE_CODE
            pendingInvitationRepository.forgetFailure = WRITE_FAILURE
            val run = advancedTo(OnboardingStep.PROFILE)

            run.send(OnboardingFlowIntent.ProfileSaved)

            assertEquals(JOINED_BEFORE_TUTORIAL, callLog.calls)
            assertEquals(INVITED_ROOM_ID, progressRepository.progress.invitedRoomId)
            assertEquals(InvitationStatus.Idle, run.state.invitation)
            run.assertMovedDespiteWriteFailure(OnboardingFlowSideEffect.NavigateToTutorial)
        }

    @Test
    fun `로그인한 뒤 참여하고 완료를 적지 못해도 초대를 남긴 채 그 방을 연다`() =
        runTest {
            val run = loggedInWithInvitation()
            failMarkCompleted()

            run.send(OnboardingFlowIntent.ProfileSignedIn)

            assertEquals(JOIN + Call.MarkCompleted, callLog.calls)
            assertEquals(INVITE_CODE, pendingInvitationRepository.inviteCode)
            run.assertMovedDespiteWriteFailure(OnboardingFlowSideEffect.NavigateToHomeWithRoom(INVITED_ROOM_ID))
        }

    @Test
    fun `로그인한 뒤 참여하고 초대를 지우지 못해도 그 방을 연다`() =
        runTest {
            val run = loggedInWithInvitation()
            pendingInvitationRepository.forgetFailure = WRITE_FAILURE

            run.send(OnboardingFlowIntent.ProfileSignedIn)

            assertEquals(JOIN + Call.MarkCompleted + Call.ForgetInvitation(INVITE_CODE), callLog.calls)
            run.assertMovedDespiteWriteFailure(OnboardingFlowSideEffect.NavigateToHomeWithRoom(INVITED_ROOM_ID))
        }

    @Test
    fun `FR-033 로그인한 뒤 참여할 수 없고 완료를 적지 못해도 초대를 남긴 채 코드를 실어 홈을 연다`() =
        runTest {
            val run = loggedInWithInvitation(failure = http(404))
            failMarkCompleted()

            run.send(OnboardingFlowIntent.ProfileSignedIn)

            assertEquals(INVITE_CODE, pendingInvitationRepository.inviteCode)
            run.assertMovedDespiteWriteFailure(
                OnboardingFlowSideEffect.NavigateToHomeWithUnavailableInvite(INVITE_CODE),
            )
        }

    @Test
    fun `FR-034 로그인한 사용자가 나중에 하기를 눌렀는데 완료를 적지 못해도 초대를 남긴 채 홈을 연다`() =
        runTest {
            val run = signedInWithInvitation(failure = NETWORK_FAILURE)
            failMarkCompleted()

            run.send(OnboardingFlowIntent.InvitationLaterClicked)

            assertEquals(INVITE_CODE, pendingInvitationRepository.inviteCode)
            run.assertMovedDespiteWriteFailure(OnboardingFlowSideEffect.NavigateToHome)
        }

    @Test
    fun `초대 없이 로그인한 뒤 완료를 적지 못해도 홈을 연다`() =
        runTest {
            val run = loggedInWithInvitation()
            pendingInvitationRepository.inviteCode = null
            failMarkCompleted()

            run.send(OnboardingFlowIntent.ProfileSignedIn)

            assertEquals(listOf(Call.MarkCompleted), callLog.calls)
            run.assertMovedDespiteWriteFailure(OnboardingFlowSideEffect.NavigateToHome)
        }

    @Test
    fun `FR-031 EC-025 튜토리얼을 마치며 방을 확인한 뒤 완료를 적지 못해도 정해진 곳을 연다`() =
        runTest {
            listOf(
                null to OnboardingFlowSideEffect.NavigateToHomeWithRoom(INVITED_ROOM_ID),
                http(404) to OnboardingFlowSideEffect.NavigateToHomeWithUnavailableInvite(inviteCode = ""),
            ).forEach { (roomFailure, destination) ->
                val run = openTutorialWithInvitedRoom(roomFailure)
                failMarkCompleted()

                run.send(OnboardingFlowIntent.TutorialFinished)

                assertEquals(listOf(Call.GetRoom(INVITED_ROOM_ID), Call.MarkCompleted), callLog.calls)
                run.assertMovedDespiteWriteFailure(destination)
            }
        }

    @Test
    fun `방 확인과 완료 기록이 모두 버그로 끝나도 그 방을 열고 두 예외를 함께 전파한다`() =
        runTest {
            val bug = IllegalStateException("매핑되지 않은 실패")
            val run = openTutorialWithInvitedRoom(roomFailure = bug)
            failMarkCompleted()

            run.send(OnboardingFlowIntent.TutorialFinished)

            assertEquals(InvitationStatus.Idle, run.state.invitation)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHomeWithRoom(INVITED_ROOM_ID)), run.effects)
            assertEquals(listOf(bug), takeUncaughtErrors())
            assertEquals(listOf(WRITE_FAILURE), bug.suppressed.toList())
        }

    @Test
    fun `EC-028 초대 링크로 열려 참여하고 완료를 적지 못해도 튜토리얼 없이 그 방을 연다`() =
        runTest {
            pendingInvitationRepository.inviteCode = INVITE_CODE
            givenStopped(OnboardingStep.ROOM_FORM)
            failMarkCompleted()

            val run = open(fromInviteLink = true)

            assertEquals(INVITE_CODE, pendingInvitationRepository.inviteCode)
            run.assertMovedDespiteWriteFailure(OnboardingFlowSideEffect.NavigateToHomeWithRoom(INVITED_ROOM_ID))
        }

    @Test
    fun `참여할 수 없는 초대를 지우지 못해도 확인창을 그대로 두고 확인을 누르면 튜토리얼을 연다`() =
        runTest {
            pendingInvitationRepository.forgetFailure = WRITE_FAILURE

            val run = openStoppedAtRoomForm(failure = http(404))

            assertEquals(InvitationStatus.Unavailable, run.state.invitation)
            assertTrue(run.effects.isEmpty())
            assertWriteFailureReported()

            run.send(
                OnboardingFlowIntent.InvitationUnavailableConfirmed,
                OnboardingFlowIntent.InvitationUnavailableConfirmed,
            )

            assertEquals(InvitationStatus.Idle, run.state.invitation)
            assertEquals(OnboardingStep.TUTORIAL, run.state.step)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)
        }

    @Test
    fun `UX-005 적지 못한 채 홈으로 나간 뒤에 온 조작은 다시 처리하지 않는다`() =
        runTest {
            val signedIn = loggedInWithInvitation()
            failMarkCompleted()
            signedIn.send(OnboardingFlowIntent.ProfileSignedIn)
            signedIn.assertIgnoresInputAfterLeaving()

            progressRepository.writeFailures.clear()
            val postponed = signedInWithInvitation(failure = NETWORK_FAILURE)
            failMarkCompleted()
            postponed.send(OnboardingFlowIntent.InvitationLaterClicked)
            postponed.assertIgnoresInputAfterLeaving()

            val finished = openTutorialWithInvitedRoom()
            finished.send(OnboardingFlowIntent.TutorialFinished)
            finished.assertIgnoresInputAfterLeaving()
        }

    @Test
    fun `다시 시도한 직후 세션을 읽지 못하면 확인창으로 돌아가고 다시 누르면 참여한다`() =
        runTest {
            val run = openStoppedAtRoomForm(failure = NETWORK_FAILURE)
            roomInvitationRepository.failure = null
            callLog.clear()
            sessionRepository.readFailure = READ_FAILURE

            run.send(OnboardingFlowIntent.InvitationRetryClicked)

            run.assertReturnedToDialog()
            assertEquals(listOf(READ_FAILURE), takeUncaughtErrors())

            sessionRepository.readFailure = null
            run.send(OnboardingFlowIntent.InvitationRetryClicked)

            assertEquals(INVITED_ROOM_ID, progressRepository.progress.invitedRoomId)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)
        }

    @Test
    fun `다시 시도한 직후 초대를 읽지 못하면 확인창으로 돌아가고 다시 누르면 원래 도착지로 간다`() =
        runTest {
            val run = signedInWithInvitation(failure = NETWORK_FAILURE)
            roomInvitationRepository.failure = null
            callLog.clear()
            pendingInvitationRepository.readFailure = READ_FAILURE

            run.send(OnboardingFlowIntent.InvitationRetryClicked)

            run.assertReturnedToDialog()
            assertEquals(listOf(READ_FAILURE), takeUncaughtErrors())

            pendingInvitationRepository.readFailure = null
            run.send(OnboardingFlowIntent.InvitationRetryClicked)

            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHomeWithRoom(INVITED_ROOM_ID)), run.effects)
        }

    @Test
    fun `다시 시도하다 읽지 못한 뒤 나중에 하기를 누르면 초대를 남긴 채 튜토리얼을 연다`() =
        runTest {
            val run = openStoppedAtRoomForm(failure = NETWORK_FAILURE)
            callLog.clear()
            pendingInvitationRepository.readFailure = READ_FAILURE
            run.send(OnboardingFlowIntent.InvitationRetryClicked)

            run.send(OnboardingFlowIntent.InvitationLaterClicked)

            assertEquals(InvitationStatus.Idle, run.state.invitation)
            assertEquals(INVITE_CODE, pendingInvitationRepository.inviteCode)
            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)
        }

    @Test
    fun `참여에 실패한 뒤 세션을 읽지 못해도 실패를 알리고 다시 시도하면 참여한다`() =
        runTest {
            val run = joinThenLoseSessionRead(failure = NETWORK_FAILURE)

            assertEquals(InvitationStatus.Failed(isNetworkError = true), run.state.invitation)
            assertEquals(INVITE_CODE, pendingInvitationRepository.inviteCode)
            assertTrue(run.effects.isEmpty())
            assertEquals(listOf(READ_FAILURE), takeUncaughtErrors())

            sessionRepository.readFailure = null
            roomInvitationRepository.failure = null
            roomInvitationRepository.gate = null
            run.send(OnboardingFlowIntent.InvitationRetryClicked)

            assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), run.effects)
        }

    @Test
    fun `참여와 세션 읽기가 모두 버그로 끝나도 실패를 알리고 두 예외를 함께 전파한다`() =
        runTest {
            val bug = IllegalStateException("매핑되지 않은 실패")

            val run = joinThenLoseSessionRead(failure = bug)

            assertEquals(InvitationStatus.Failed(isNetworkError = false), run.state.invitation)
            val errors = takeUncaughtErrors()
            assertSame(bug, errors.single())
            assertEquals(listOf(READ_FAILURE), errors.single().suppressed.toList())
        }

    // endregion

    private fun givenStopped(
        step: OnboardingStep,
        createdRoomId: String? = null,
        invitedRoomId: String? = null,
        sessionId: String? = (sessionRepository.state as SessionState.Active).id,
    ) {
        progressRepository.progress =
            OnboardingProgress(
                lastStep = step,
                createdRoomId = createdRoomId,
                invitedRoomId = invitedRoomId,
                sessionId = sessionId,
            )
    }

    /** 프로필 설정에서 [profile]을 가진 계정으로 로그인한다. 로그인 화면이 하는 기록까지 실제 UseCase로 남긴다. */
    private suspend fun login(profile: Profile?) {
        sessionRepository.state = NEW_MEMBER
        profileRepository.serverProfile = profile
        ConfirmLoginProfileUseCase(profileRepository, progressRepository)()
    }

    private fun holdWrites() = CompletableDeferred<Unit>().also { progressRepository.writeGate = it }

    private fun failMarkCompleted() {
        progressRepository.writeFailures[Call.MarkCompleted] = WRITE_FAILURE
    }

    private fun holdJoin() = CompletableDeferred<Unit>().also { roomInvitationRepository.gate = it }

    private fun TestScope.createRun(savedStateHandle: SavedStateHandle = SavedStateHandle()): OnboardingRun {
        callLog.clear()
        val viewModel =
            OnboardingFlowViewModel(
                savedStateHandle = savedStateHandle,
                onboardingProgressRepository = progressRepository,
                pendingInvitationRepository = pendingInvitationRepository,
                sessionRepository = sessionRepository,
                roomRepository = roomRepository,
                resolveOnboardingStep = ResolveOnboardingStepUseCase(),
                acceptInvitation = AcceptInvitationUseCase(JoinRoomByInviteCodeUseCase(roomInvitationRepository)),
            )
        val run = OnboardingRun(viewModel, savedStateHandle)
        val collector = UnconfinedTestDispatcher(testScheduler)
        backgroundScope.launch(collector) { viewModel.sideEffect.toList(run.effects) }
        backgroundScope.launch(collector) { viewModel.state.toList(run.states) }
        return run
    }

    /** 스플래시가 온보딩을 새로 연다. */
    private fun TestScope.open(fromInviteLink: Boolean = false): OnboardingRun =
        createRun().apply { send(OnboardingFlowIntent.Start(fromInviteLink)) }

    /** 앱을 껐다가 앱 아이콘으로 다시 켠다. */
    private fun TestScope.reopen(run: OnboardingRun): OnboardingRun {
        run.kill()
        return open()
    }

    /** 시스템이 종료한 앱을 되살린다. */
    private fun TestScope.revive(
        run: OnboardingRun,
        start: Boolean = true,
    ): OnboardingRun {
        run.kill()
        return createRun(run.savedStateHandle).apply {
            if (start) send(OnboardingFlowIntent.Start(fromInviteLink = false))
        }
    }

    /** 처음부터 시작해 [step]까지 간다. 거기까지 오며 남긴 기록과 사이드 이펙트는 지운다. */
    private fun TestScope.advancedTo(step: OnboardingStep): OnboardingRun {
        progressRepository.progress = OnboardingProgress()
        val run = open()
        when (step) {
            OnboardingStep.PROFILE -> Unit
            OnboardingStep.ROOM_FORM -> run.send(OnboardingFlowIntent.ProfileSaved)
            OnboardingStep.INVITE ->
                run.send(OnboardingFlowIntent.ProfileSaved, OnboardingFlowIntent.RoomCreated(ROOM_ID))

            OnboardingStep.TUTORIAL ->
                run.send(OnboardingFlowIntent.ProfileSaved, OnboardingFlowIntent.RoomFormSkipped)
        }
        check(run.state.step == step) { "$step 까지 가지 못했다. 실제: ${run.state.step}" }
        run.settle()
        return run
    }

    /** 친구 초대에서 뒤로 가 만든 방의 폼을 연다. [isOpened]가 거짓이면 열라고만 했고 아직 열리지 않았다. */
    private fun TestScope.backToRoomForm(isOpened: Boolean = true): OnboardingRun {
        val run = advancedTo(OnboardingStep.INVITE)
        run.send(OnboardingFlowIntent.InviteBackClicked)
        check(run.state.step == OnboardingStep.ROOM_FORM) { "공동방 폼으로 돌아가지 못했다. 실제: ${run.state.step}" }
        if (isOpened) run.send(OnboardingFlowIntent.DelegateOpened(DelegateScreen.ROOM_EDIT))
        run.settle()
        return run
    }

    /** 첫 공동방 생성에서 멈춘 회원이 초대를 기억한 채 다시 켰고, 참여가 [failure]로 끝난다. */
    private fun TestScope.openStoppedAtRoomForm(
        fromInviteLink: Boolean = false,
        failure: Throwable,
    ): OnboardingRun {
        pendingInvitationRepository.inviteCode = INVITE_CODE
        roomInvitationRepository.failure = failure
        givenStopped(OnboardingStep.ROOM_FORM)
        return open(fromInviteLink)
    }

    /** 초대로 참여한 회원이 튜토리얼에 있다. 방 확인은 [roomFailure]로 끝난다. */
    private fun TestScope.openTutorialWithInvitedRoom(roomFailure: Throwable? = null): OnboardingRun {
        pendingInvitationRepository.inviteCode = null
        roomRepository.failure = roomFailure
        givenStopped(OnboardingStep.TUTORIAL, invitedRoomId = INVITED_ROOM_ID)
        return open().apply { settle() }
    }

    /** 초대를 기억한 비회원이 프로필이 있는 계정으로 로그인했고, 참여가 [failure]로 끝난다. */
    private suspend fun TestScope.signedInWithInvitation(failure: Throwable): OnboardingRun =
        loggedInWithInvitation(failure).apply { send(OnboardingFlowIntent.ProfileSignedIn) }

    /** [signedInWithInvitation]에서 로그인만 마치고 그 결과는 아직 온보딩에 오지 않았다. */
    private suspend fun TestScope.loggedInWithInvitation(failure: Throwable? = null): OnboardingRun {
        sessionRepository.state = GUEST
        pendingInvitationRepository.inviteCode = INVITE_CODE
        roomInvitationRepository.failure = failure
        val run = advancedTo(OnboardingStep.PROFILE)
        login(PROFILE)
        callLog.clear()
        return run
    }

    /** 프로필이 있는 계정으로 로그인해 완료가 적혔고, 초대를 처리하기 전에 되살아난다. */
    private suspend fun TestScope.reviveCompletedWithInvitation(failure: Throwable? = null): OnboardingRun {
        sessionRepository.state = GUEST
        pendingInvitationRepository.inviteCode = INVITE_CODE
        roomInvitationRepository.failure = failure
        val run = advancedTo(OnboardingStep.PROFILE)
        login(PROFILE)
        return revive(run)
    }

    private fun OnboardingRun.assertUntouched(step: OnboardingStep) {
        assertEquals(step, state.step)
        assertTrue("남긴 기록: ${callLog.calls}", callLog.calls.isEmpty())
        assertTrue("나간 사이드 이펙트: $effects", effects.isEmpty())
    }

    /** 기기에 적지 못했어도 [destination]을 한 번 열고, 진행 표시를 거두고, 그 예외를 전역 핸들러로 보냈다. */
    private fun OnboardingRun.assertMovedDespiteWriteFailure(destination: OnboardingFlowSideEffect) {
        assertEquals(listOf(destination), effects)
        assertFalse("진행 상태가 남았다: ${state.invitation}", state.invitation is InvitationStatus.InProgress)
        assertWriteFailureReported()
    }

    /** [다시 시도]가 참여하지 못한 채 끝나, 초대를 남기고 다시 누를 수 있는 확인창으로 돌아왔다. */
    private fun OnboardingRun.assertReturnedToDialog() {
        assertEquals(InvitationStatus.Failed(isNetworkError = false), state.invitation)
        assertEquals(INVITE_CODE, pendingInvitationRepository.inviteCode)
        assertTrue("남긴 기록: ${callLog.calls}", callLog.calls.isEmpty())
        assertTrue("나간 사이드 이펙트: $effects", effects.isEmpty())
    }

    /** 참여하는 사이 세션을 읽을 수 없게 되고, 참여는 [failure]로 끝난다. */
    private fun TestScope.joinThenLoseSessionRead(failure: Throwable): OnboardingRun {
        pendingInvitationRepository.inviteCode = INVITE_CODE
        roomInvitationRepository.failure = failure
        val run = advancedTo(OnboardingStep.PROFILE)
        val gate = holdJoin()
        run.send(OnboardingFlowIntent.ProfileSaved)
        sessionRepository.readFailure = READ_FAILURE
        gate.complete(Unit)
        runCurrent()
        return run
    }

    private fun assertWriteFailureReported() {
        val errors = takeUncaughtErrors()
        assertEquals("전역 핸들러에 닿은 예외: $errors", 1, errors.size)
        assertSame(WRITE_FAILURE, errors.single())
    }

    /** 전역 핸들러에 쌓인 예외를 모두 꺼낸다. 없으면 기다리지 않고 빈 목록을 준다. */
    private fun takeUncaughtErrors(): List<Throwable> {
        val errors = mutableListOf<Throwable>()
        CoroutineScope(Dispatchers.Unconfined).launch { UncaughtErrorHandler.errors.toList(errors) }.cancel()
        return errors
    }

    /** 홈을 연 데서 시작해, 그 뒤에 온 조작이 기록도 화면 이동도 만들지 않는지 본다. */
    private fun OnboardingRun.assertIgnoresInputAfterLeaving() {
        assertEquals("나간 사이드 이펙트: $effects", 1, effects.size)
        settle()

        send(
            OnboardingFlowIntent.ProfileSignedIn,
            OnboardingFlowIntent.ProfileSaved,
            OnboardingFlowIntent.InvitationRetryClicked,
            OnboardingFlowIntent.InvitationLaterClicked,
            OnboardingFlowIntent.TutorialFinished,
        )

        assertTrue("남긴 기록: ${callLog.calls}", callLog.calls.isEmpty())
        assertTrue("나간 사이드 이펙트: $effects", effects.isEmpty())
    }

    private fun assertNoDialog(run: OnboardingRun) {
        val invitation = run.state.invitation
        assertFalse(
            "떠 있는 확인창: $invitation",
            invitation is InvitationStatus.Failed || invitation is InvitationStatus.Unavailable,
        )
    }

    /** 확인창이 떠 있는 데서 시작해 [확인]을 연달아 누르고 튜토리얼을 마친다. */
    private fun OnboardingRun.assertUnavailableThenHome() {
        assertEquals(InvitationStatus.Unavailable, state.invitation)
        assertTrue(effects.isEmpty())

        send(
            OnboardingFlowIntent.InvitationUnavailableConfirmed,
            OnboardingFlowIntent.InvitationUnavailableConfirmed,
        )

        assertEquals(InvitationStatus.Idle, state.invitation)
        assertEquals(OnboardingStep.TUTORIAL, state.step)
        assertEquals(listOf(OnboardingFlowSideEffect.NavigateToTutorial), effects)

        settle()
        send(OnboardingFlowIntent.TutorialFinished)

        assertTrue(progressRepository.progress.isCompleted)
        assertEquals(listOf(OnboardingFlowSideEffect.NavigateToHome), effects)
    }

    /** 지금까지 남긴 기록과 사이드 이펙트를 지워 다음 인텐트가 만든 것만 보이게 한다. */
    private fun OnboardingRun.settle() {
        effects.clear()
        callLog.clear()
    }

    private class OnboardingRun(
        private val viewModel: OnboardingFlowViewModel,
        val savedStateHandle: SavedStateHandle,
    ) {
        val effects = mutableListOf<OnboardingFlowSideEffect>()
        val states = mutableListOf<OnboardingFlowUiState>()
        val state: OnboardingFlowUiState get() = viewModel.state.value

        fun send(vararg intents: OnboardingFlowIntent) = intents.forEach(viewModel::processIntent)

        fun kill() = viewModel.viewModelScope.cancel()
    }

    private companion object {
        val MEMBER = SessionState.Active(type = SessionType.MEMBER, id = "member-session")
        val GUEST = SessionState.Active(type = SessionType.GUEST, id = "guest-session")

        /** 프로필 설정에서 로그인해 바뀐 세션. */
        val NEW_MEMBER = SessionState.Active(type = SessionType.MEMBER, id = "new-member-session")

        val PROFILE = Profile(nickname = "미노", avatar = ProfileAvatar.Default)

        /** 온보딩에서 만든 공동방. */
        const val ROOM_ID = "room-1"

        const val INVITE_CODE = "invite-a"
        const val OTHER_INVITE_CODE = "invite-b"
        val INVITED_ROOM_ID = FakeRoomInvitationRepository.roomIdOf(INVITE_CODE)
        val OTHER_INVITED_ROOM_ID = FakeRoomInvitationRepository.roomIdOf(OTHER_INVITE_CODE)

        val JOIN: List<Call> =
            listOf(Call.PreviewInvitation(INVITE_CODE), Call.JoinRoom(INVITED_ROOM_ID, INVITE_CODE))

        /** 튜토리얼을 거치는 참여가 남기는 기록 전부. */
        val JOINED_BEFORE_TUTORIAL: List<Call> =
            listOf<Call>(Call.SetCurrentStep(OnboardingStep.TUTORIAL)) +
                JOIN +
                Call.SetInvitedRoomId(INVITED_ROOM_ID) +
                Call.ForgetInvitation(INVITE_CODE)

        /** 기기에 적거나 지우지 못한 실패. */
        val WRITE_FAILURE = IOException("기기에 쓰지 못했다")

        /** 세션이나 초대를 읽지 못한 실패. */
        val READ_FAILURE = IOException("기기에서 읽지 못했다")

        val NETWORK_FAILURE = MinoDomainException.Network(IOException())

        fun http(code: Int) = MinoDomainException.Http(code = code, cause = IOException())
    }
}
