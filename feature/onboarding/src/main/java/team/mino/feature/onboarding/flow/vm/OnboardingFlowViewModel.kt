package team.mino.feature.onboarding.flow.vm

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import team.mino.core.common.android.architecture.MviContainer
import team.mino.core.common.android.architecture.mviContainer
import team.mino.core.common.android.extension.launchSafely
import team.mino.core.domain.model.InvitationAcceptance
import team.mino.core.domain.model.OnboardingProgress
import team.mino.core.domain.model.OnboardingStep
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType
import team.mino.core.domain.repository.OnboardingProgressRepository
import team.mino.core.domain.repository.PendingInvitationRepository
import team.mino.core.domain.repository.RoomRepository
import team.mino.core.domain.repository.SessionRepository
import team.mino.core.domain.usecase.AcceptInvitationUseCase
import team.mino.core.domain.usecase.ResolveOnboardingStepUseCase
import team.mino.core.errorhandling.MinoDomainException
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/**
 * 온보딩의 시작, 전이, 참여, 마치기를 정한다. 표는
 * `docs/specs/onboarding-flow/contracts/onboarding-flow-ui.md` §2가 소유한다.
 *
 * 기록이 끝난 뒤에 단계와 화면을 옮긴다. 기록하는 사이에는 단계가 그대로라, 단계만 비교해서는 연달아 온 조작을
 * 거르지 못한다. 그래서 앞선 일이 끝났는지([transitionJob])를 함께 본다.
 */
@HiltViewModel
internal class OnboardingFlowViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val onboardingProgressRepository: OnboardingProgressRepository,
    private val pendingInvitationRepository: PendingInvitationRepository,
    private val sessionRepository: SessionRepository,
    private val roomRepository: RoomRepository,
    private val resolveOnboardingStep: ResolveOnboardingStepUseCase,
    private val acceptInvitation: AcceptInvitationUseCase,
) : ViewModel(),
    MviContainer<OnboardingFlowUiState, OnboardingFlowSideEffect> by mviContainer(OnboardingFlowUiState()) {
    /** 시스템이 종료한 앱을 되살렸는지. [start]가 값을 바꾸므로 만들어질 때 읽어 둔다. */
    private val isRevived: Boolean = savedStateHandle[KEY_STARTED] ?: false

    /** 되살아났을 때 떠 있던 위임 화면. 결과가 [start]보다 먼저 와 표시를 지울 수 있어 만들어질 때 읽어 둔다. */
    private val revivedDelegate: DelegateScreen? = savedStateHandle[KEY_OPENED_DELEGATE]

    private var hasStarted = false

    /** 시작할 단계를 정하기 전에 온 위임 화면의 결과. */
    private var pendingResult: OnboardingFlowIntent? = null

    private var transitionJob: Job? = null

    /** 메인을 열라고 했는지. 마쳐도 단계는 그대로라 단계로는 뒤늦은 조작을 거르지 못한다. */
    private var hasLeft = false

    /** 처리하고 있는 초대의 도착지. [다시 시도]와 [나중에 하기]가 같은 곳으로 가게 들고 있는다. */
    private var invitationRoute = InvitationRoute.TUTORIAL

    fun processIntent(intent: OnboardingFlowIntent) {
        when (intent) {
            is OnboardingFlowIntent.Start -> start(intent.fromInviteLink)
            is OnboardingFlowIntent.DelegateOpened -> savedStateHandle[KEY_OPENED_DELEGATE] = intent.screen

            OnboardingFlowIntent.ProfileSaved,
            OnboardingFlowIntent.ProfileSignedIn,
            OnboardingFlowIntent.ProfileCanceled,
            is OnboardingFlowIntent.RoomCreated,
            OnboardingFlowIntent.RoomUpdated,
            OnboardingFlowIntent.RoomFormSkipped,
            OnboardingFlowIntent.RoomFormCanceled,
            -> onDelegateResult(intent)

            OnboardingFlowIntent.InviteClosed,
            OnboardingFlowIntent.InviteBackClicked,
            OnboardingFlowIntent.TutorialFinished,
            -> transit(intent)

            OnboardingFlowIntent.InvitationRetryClicked -> onInvitationRetryClicked()
            OnboardingFlowIntent.InvitationLaterClicked -> onInvitationLaterClicked()
            OnboardingFlowIntent.InvitationUnavailableConfirmed -> onInvitationUnavailableConfirmed()
        }
    }

    // region 시작

    private fun start(fromInviteLink: Boolean) {
        if (hasStarted) return
        hasStarted = true
        savedStateHandle[KEY_STARTED] = true

        launchInSession { session -> openFirstStep(session, fromInviteLink) }
    }

    private suspend fun openFirstStep(
        session: SessionState.Active,
        fromInviteLink: Boolean,
    ) {
        val progress = onboardingProgressRepository.getProgress()
        when {
            revivedDelegate != null -> {
                restoreRooms(progress)
                enterStep(revivedDelegate.step)
                pendingResult?.let { handleTransition(it, session) }
            }

            progress.isCompletedIn(session) -> {
                restoreRooms(progress)
                enterStep(progress.lastStep)
                if (pendingInviteCode(session) != null) {
                    joinInvitedRoom(session, InvitationRoute.HOME)
                } else {
                    finish(session)
                }
            }

            !progress.isStoppedIn(session) -> {
                onboardingProgressRepository.reset()
                openStep(OnboardingStep.PROFILE)
            }

            // 프로필 설정을 열기 직전에 꺼졌다. 되살아난 것이 아니라면 PROFILE 기록은 프로필을 저장했다는 뜻이다.
            isRevived && progress.lastStep == OnboardingStep.PROFILE -> {
                restoreRooms(progress)
                enterStep(OnboardingStep.PROFILE)
                postSideEffect(OnboardingFlowSideEffect.LaunchProfile)
            }

            else -> {
                val route = if (fromInviteLink) InvitationRoute.ROOM_IF_JOINED else InvitationRoute.TUTORIAL
                openNextStep(progress, session, route)
            }
        }
    }

    /** 프로필이 있는 사용자의 다음 단계를 연다. 참여할 초대가 있으면 참여가 단계보다 먼저다. */
    private suspend fun openNextStep(
        progress: OnboardingProgress,
        session: SessionState.Active,
        route: InvitationRoute,
    ) {
        restoreRooms(progress)
        if (pendingInviteCode(session) == null) {
            openStep(resolveOnboardingStep(progress, session))
            return
        }

        // 먼저 적어야 참여하다 꺼져도 다시 켰을 때 참여부터 이어진다(EC-026).
        onboardingProgressRepository.setCurrentStep(OnboardingStep.TUTORIAL)
        enterStep(OnboardingStep.TUTORIAL)
        joinInvitedRoom(session, route)
    }

    // endregion

    // region 전이

    private fun onDelegateResult(result: OnboardingFlowIntent) {
        // 화면은 이미 닫혔다. 기록한 뒤에 지우면 그 사이 꺼졌다 되살아났을 때 오지 않을 결과를 기다린다.
        savedStateHandle[KEY_OPENED_DELEGATE] = null

        if (state.value.isLoading) {
            pendingResult = result
        } else {
            transit(result)
        }
    }

    private fun transit(intent: OnboardingFlowIntent) {
        val isBusy = transitionJob?.isActive == true || state.value.invitation != InvitationStatus.Idle
        if (state.value.isLoading || hasLeft || isBusy) return

        launchInSession { session -> handleTransition(intent, session) }
    }

    private suspend fun handleTransition(
        intent: OnboardingFlowIntent,
        session: SessionState.Active,
    ) {
        when (state.value.step) {
            OnboardingStep.PROFILE ->
                when (intent) {
                    OnboardingFlowIntent.ProfileSaved ->
                        openNextStep(onboardingProgressRepository.getProgress(), session, InvitationRoute.TUTORIAL)

                    OnboardingFlowIntent.ProfileSignedIn -> joinInvitedRoom(session, InvitationRoute.HOME)
                    OnboardingFlowIntent.ProfileCanceled -> postSideEffect(OnboardingFlowSideEffect.LaunchProfile)
                    else -> Unit
                }

            OnboardingStep.ROOM_FORM ->
                when (intent) {
                    is OnboardingFlowIntent.RoomCreated -> {
                        onboardingProgressRepository.setCreatedRoomId(intent.roomId)
                        updateState { copy(createdRoomId = intent.roomId) }
                        openStep(OnboardingStep.INVITE)
                    }

                    OnboardingFlowIntent.RoomFormSkipped -> openStep(OnboardingStep.TUTORIAL)

                    // 친구 초대는 그래프에, 기록은 INVITE에 남아 있어 단계만 되돌린다(R-035).
                    OnboardingFlowIntent.RoomUpdated -> enterStep(OnboardingStep.INVITE)

                    OnboardingFlowIntent.RoomFormCanceled ->
                        if (state.value.createdRoomId == null) {
                            postSideEffect(OnboardingFlowSideEffect.LaunchRoomForm(roomId = null))
                        } else {
                            enterStep(OnboardingStep.INVITE)
                        }

                    else -> Unit
                }

            OnboardingStep.INVITE ->
                when (intent) {
                    OnboardingFlowIntent.InviteClosed -> openStep(OnboardingStep.TUTORIAL)

                    // 적지 않아야 폼에서 껐다 켜도 친구 초대가 열린다(EC-023).
                    OnboardingFlowIntent.InviteBackClicked -> {
                        enterStep(OnboardingStep.ROOM_FORM)
                        postSideEffect(OnboardingFlowSideEffect.LaunchRoomForm(state.value.createdRoomId))
                    }

                    else -> Unit
                }

            OnboardingStep.TUTORIAL ->
                when (intent) {
                    OnboardingFlowIntent.TutorialFinished -> finish(session)
                    else -> Unit
                }
        }
    }

    private suspend fun openStep(step: OnboardingStep) {
        onboardingProgressRepository.setCurrentStep(step)
        enterStep(step)
        postSideEffect(
            when (step) {
                OnboardingStep.PROFILE -> OnboardingFlowSideEffect.LaunchProfile
                OnboardingStep.ROOM_FORM -> OnboardingFlowSideEffect.LaunchRoomForm(roomId = null)
                OnboardingStep.INVITE ->
                    OnboardingFlowSideEffect.NavigateToInvite(
                        checkNotNull(state.value.createdRoomId) { "방 없이 친구 초대를 열었다" },
                    )

                OnboardingStep.TUTORIAL -> OnboardingFlowSideEffect.NavigateToTutorial
            },
        )
    }

    private fun enterStep(step: OnboardingStep) {
        updateState { copy(isLoading = false, step = step) }
    }

    private fun restoreRooms(progress: OnboardingProgress) {
        updateState { copy(createdRoomId = progress.createdRoomId, invitedRoomId = progress.invitedRoomId) }
    }

    // endregion

    // region 참여

    /** 기억한 초대에 참여하고 [route]가 정한 곳으로 간다. 초대가 없으면 참여 없이 간다. */
    private suspend fun joinInvitedRoom(
        session: SessionState.Active,
        route: InvitationRoute,
    ) {
        invitationRoute = route
        val inviteCode =
            resultOf { pendingInviteCode(session) }.getOrElse { failure ->
                // [다시 시도]로 왔을 때만 입력을 막고 있다. 처음 참여할 때는 아직 막지 않았다.
                if (state.value.invitation is InvitationStatus.InProgress) showInvitationFailure(failure)
                throw failure
            } ?: return leaveInvitation()

        val result = showingProgress { resultOf { acceptInvitation(inviteCode) } }
        val acceptance =
            result.getOrElse { failure ->
                onInvitationFailed(failure)
                return
            }
        when (acceptance) {
            is InvitationAcceptance.Joined -> onInvitationJoined(inviteCode, acceptance.roomId)
            InvitationAcceptance.Unavailable -> onInvitationUnavailable(inviteCode)
        }
    }

    private suspend fun onInvitationJoined(
        inviteCode: String,
        roomId: String,
    ) {
        if (invitationRoute == InvitationRoute.TUTORIAL) {
            recordThenMove(
                record = {
                    onboardingProgressRepository.setInvitedRoomId(roomId)
                    pendingInvitationRepository.forget(inviteCode)
                },
                move = {
                    updateState { copy(invitedRoomId = roomId, invitation = InvitationStatus.Idle) }
                    postSideEffect(OnboardingFlowSideEffect.NavigateToTutorial)
                },
            )
        } else {
            recordThenMove(
                record = {
                    onboardingProgressRepository.markCompleted()
                    pendingInvitationRepository.forget(inviteCode)
                },
                move = { leave(OnboardingFlowSideEffect.NavigateToHomeWithRoom(roomId)) },
            )
        }
    }

    private suspend fun onInvitationUnavailable(inviteCode: String) {
        if (invitationRoute == InvitationRoute.HOME) {
            recordThenMove(
                record = { onboardingProgressRepository.markCompleted() },
                move = { leave(OnboardingFlowSideEffect.NavigateToHomeWithUnavailableInvite(inviteCode)) },
            )
        } else {
            updateState { copy(invitation = InvitationStatus.Unavailable) }
            pendingInvitationRepository.forget(inviteCode)
        }
    }

    private suspend fun onInvitationFailed(failure: Throwable) {
        val session = resultOf { sessionRepository.currentState() }
        // 읽지 못했으면 세션이 끝났는지 알 수 없다. 남아 있는 것으로 보고 다시 시도할 수 있게 한다.
        if (session.getOrNull() is SessionState.Active || session.isFailure) {
            showInvitationFailure(failure)
        } else {
            // 로그인 화면으로 보내는 것은 anonymous-auth-session이 맡는다.
            updateState { copy(invitation = InvitationStatus.Idle) }
        }

        val readFailure = session.exceptionOrNull()
        if (failure !is MinoDomainException) {
            readFailure?.let(failure::addSuppressed)
            throw failure
        }
        if (readFailure != null) throw readFailure
    }

    private fun showInvitationFailure(failure: Throwable) {
        updateState {
            copy(invitation = InvitationStatus.Failed(isNetworkError = failure is MinoDomainException.Network))
        }
    }

    private fun onInvitationRetryClicked() {
        if (state.value.invitation !is InvitationStatus.Failed) return
        updateState { copy(invitation = InvitationStatus.InProgress(isProgressVisible = false)) }

        launchInSession(onReadFailed = ::showInvitationFailure) { session ->
            joinInvitedRoom(session, invitationRoute)
        }
    }

    private fun onInvitationLaterClicked() {
        if (state.value.invitation !is InvitationStatus.Failed) return
        updateState { copy(invitation = InvitationStatus.Idle) }

        launchInSession { leaveInvitation() }
    }

    private fun onInvitationUnavailableConfirmed() {
        if (state.value.invitation != InvitationStatus.Unavailable) return
        updateState { copy(invitation = InvitationStatus.Idle) }

        // 확인창은 초대를 지우기 전에 뜬다. 지우는 사이에 누른 [확인]도 버리지 않고 이어서 처리한다.
        val forgetting = transitionJob
        launchInSession {
            forgetting?.join()
            leaveInvitation()
        }
    }

    /** 참여하지 않고 다음으로 간다. */
    private suspend fun leaveInvitation() {
        if (invitationRoute == InvitationRoute.HOME) {
            recordThenMove(
                record = { onboardingProgressRepository.markCompleted() },
                move = { leave(OnboardingFlowSideEffect.NavigateToHome) },
            )
        } else {
            updateState { copy(invitation = InvitationStatus.Idle) }
            postSideEffect(OnboardingFlowSideEffect.NavigateToTutorial)
        }
    }

    /** 비회원은 참여할 수 없어 초대가 있어도 `null`이다. */
    private suspend fun pendingInviteCode(session: SessionState.Active): String? =
        if (session.type == SessionType.MEMBER) pendingInvitationRepository.getInviteCode() else null

    /**
     * [block]을 도는 동안 입력을 막고 1초 뒤부터 진행 표시를 보인다(UX-007). 끝나도 막은 채로 두므로
     * 결과를 받은 쪽이 [OnboardingFlowUiState.invitation]을 바꾼다.
     */
    private suspend fun <T> showingProgress(block: suspend () -> T): T =
        coroutineScope {
            updateState { copy(invitation = InvitationStatus.InProgress(isProgressVisible = false)) }
            val timer =
                launch {
                    delay(PROGRESS_DELAY)
                    updateState { copy(invitation = InvitationStatus.InProgress(isProgressVisible = true)) }
                }
            try {
                block()
            } finally {
                timer.cancel()
            }
        }

    // endregion

    // region 마치기

    private suspend fun finish(session: SessionState.Active) {
        if (session.type == SessionType.GUEST) {
            onboardingProgressRepository.markCompleted()
            pendingInvitationRepository.clear()
            leave(OnboardingFlowSideEffect.NavigateToHome)
            return
        }

        val invitedRoomId = state.value.invitedRoomId
        if (invitedRoomId != null) {
            finishWithInvitedRoom(invitedRoomId)
        } else {
            onboardingProgressRepository.markCompleted()
            leave(OnboardingFlowSideEffect.NavigateToHome)
        }
    }

    /** 참여한 방이 없어졌을 때만 홈으로 돌린다. 확인하지 못한 것은 자기 실패 처리가 있는 방 상세에 맡긴다. */
    private suspend fun finishWithInvitedRoom(roomId: String) {
        val failure = showingProgress { resultOf { roomRepository.getRoom(roomId) } }.exceptionOrNull()
        val isGone = failure is MinoDomainException.Http && failure.code in GONE_ROOM_CODES
        val destination =
            if (isGone) {
                OnboardingFlowSideEffect.NavigateToHomeWithUnavailableInvite(inviteCode = "")
            } else {
                OnboardingFlowSideEffect.NavigateToHomeWithRoom(roomId)
            }
        recordThenMove(
            record = { onboardingProgressRepository.markCompleted() },
            move = { leave(destination) },
            earlierBug = failure?.takeIf { it !is MinoDomainException },
        )
    }

    private suspend fun leave(destination: OnboardingFlowSideEffect) {
        hasLeft = true
        updateState { copy(invitation = InvitationStatus.Idle) }
        postSideEffect(destination)
    }

    // endregion

    /** 세션이 없으면 아무것도 열지 않는다. 로그인 화면으로 보내는 것은 `anonymous-auth-session`이 맡는다. */
    private fun launchInSession(
        onReadFailed: (Throwable) -> Unit = {},
        block: suspend (SessionState.Active) -> Unit,
    ) {
        transitionJob =
            launchSafely {
                val session =
                    resultOf { sessionRepository.currentState() }.getOrElse { failure ->
                        onReadFailed(failure)
                        throw failure
                    }
                if (session is SessionState.Active) {
                    block(session)
                } else {
                    updateState { copy(invitation = InvitationStatus.Idle) }
                }
            }
    }

    /** 초대를 처리한 뒤의 도착지. */
    private enum class InvitationRoute {
        /** 참여했든 못 했든 튜토리얼을 거친다. */
        TUTORIAL,

        /** 참여하면 바로 그 방으로, 못 하면 튜토리얼로 간다. 초대 링크로 열린 경우다. */
        ROOM_IF_JOINED,

        /** 튜토리얼을 거치지 않는다. 프로필이 있는 계정으로 로그인한 경우다. */
        HOME,
    }

    private companion object {
        const val KEY_STARTED = "started"
        const val KEY_OPENED_DELEGATE = "opened_delegate"

        val PROGRESS_DELAY = 1.seconds
        val GONE_ROOM_CODES = setOf(403, 404)
    }
}

private val DelegateScreen.step: OnboardingStep
    get() =
        when (this) {
            DelegateScreen.PROFILE -> OnboardingStep.PROFILE
            DelegateScreen.ROOM_CREATE, DelegateScreen.ROOM_EDIT -> OnboardingStep.ROOM_FORM
        }

/** "마친 기록"의 조건. `docs/specs/splash-screen/data-model.md` §2가 소유한다. */
private fun OnboardingProgress.isCompletedIn(session: SessionState.Active): Boolean =
    isCompleted && sessionId == session.id

/** "멈춘 온보딩"의 조건. 출처는 [isCompletedIn]과 같다. */
private fun OnboardingProgress.isStoppedIn(session: SessionState.Active): Boolean {
    val isLegacyRecord = sessionId == null && lastStep != OnboardingStep.PROFILE
    return !isCompleted && (sessionId == session.id || isLegacyRecord)
}

/**
 * 매핑되지 않은 예외까지 결과로 받는다. 바로 전파하면 진행 표시가 입력을 막은 채 남는다. 취소는 전파한다.
 * 쓰는 쪽은 막은 입력을 푼 뒤 다시 던진다.
 */
private suspend fun <T> resultOf(block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

/**
 * [record]가 실패해도 [move]로 화면을 옮긴다. 실패는 그 뒤에 다시 던져 [launchSafely]의 핸들러까지 보낸다.
 *
 * @param earlierBug 기록하기 전에 난 버그. 있으면 이것을 던지고 [record]의 실패를 붙인다.
 */
private suspend fun recordThenMove(
    record: suspend () -> Unit,
    move: suspend () -> Unit,
    earlierBug: Throwable? = null,
) {
    val failure = resultOf(record).exceptionOrNull()
    move()
    if (earlierBug != null) {
        failure?.let(earlierBug::addSuppressed)
        throw earlierBug
    }
    if (failure != null) throw failure
}
