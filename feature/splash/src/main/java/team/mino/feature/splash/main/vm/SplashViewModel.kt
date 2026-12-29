package team.mino.feature.splash.main.vm

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import team.mino.core.common.android.architecture.MviContainer
import team.mino.core.common.android.architecture.mviContainer
import team.mino.core.common.android.extension.launchSafely
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SplashEntry
import team.mino.core.domain.repository.SessionRepository
import team.mino.core.domain.usecase.JoinRoomByInviteCodeUseCase
import team.mino.core.domain.usecase.RegisterPushTokenUseCase
import team.mino.core.domain.usecase.ResolveSplashEntryUseCase
import team.mino.core.domain.usecase.ResumeLegacySessionUseCase
import team.mino.core.errorhandling.DomainErrorEmitter
import team.mino.core.errorhandling.domainErrorEmitter
import team.mino.core.errorhandling.onDomainFailure
import team.mino.core.errorhandling.runCatchingDomain
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

@HiltViewModel
internal class SplashViewModel @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val resumeLegacySession: ResumeLegacySessionUseCase,
    private val resolveSplashEntry: ResolveSplashEntryUseCase,
    private val joinRoomByInviteCode: JoinRoomByInviteCodeUseCase,
    private val registerPushToken: RegisterPushTokenUseCase,
) : ViewModel(),
    MviContainer<SplashUiState, SplashSideEffect> by mviContainer(SplashUiState()),
    DomainErrorEmitter by domainErrorEmitter() {
    /**
     * 진입 작업은 화면당 한 번만 돈다. 구성 변경으로 컴포지션이 다시 만들어지면 [SplashIntent.Start]가
     * 다시 오는데, 그때 두 번째 작업을 띄우면 전환도 두 번 발행된다.
     */
    private var startJob: Job? = null

    /** 직전 안내로부터 [NOTICE_INTERVAL]이 지날 때까지 살아 있는 작업. 살아 있는 동안은 발행하지 않는다. */
    private var noticeCooldown: Job? = null

    /**
     * 토큰 등록은 앱 시작마다 한 번이다(spec §4 가정). 진입 판정이 실패해 재시도가 돌아도 두 번째 등록을
     * 띄우지 않도록 여기 붙잡아 둔다. 세션이 끝나면 비운다 — 로그인에서 돌아온 새 세션은 다시 등록해야 한다.
     */
    private var pushTokenRegistration: Job? = null

    /** 로그인 시트가 떠 있는 동안 [awaitLogin]이 기다리는 사용자의 결정. 로그인하면 `true`, 닫으면 `false`. */
    private var loginDecision: CompletableDeferred<Boolean>? = null

    fun processIntent(intent: SplashIntent) {
        when (intent) {
            is SplashIntent.Start -> start(intent.inviteCode, intent.skipsMinimumExposure)
            is SplashIntent.LoginFinished -> onLoginFinished(intent.inviteCode)
            is SplashIntent.SocialLoginClicked -> signIn()
            SplashIntent.LoginSheetDismissed -> loginDecision?.complete(false)
        }
    }

    /**
     * **세션이 없으면 확보하지 않고 로그인 화면으로 보낸다**(PRD SYS-012·SCR-001 Flow A). 세션은 로그인
     * 화면이 확보하고, 돌아오면 [onLoginFinished]가 판정을 이어간다. 세션이 있으면 온보딩을 마치지
     * 않았어도 로그인을 다시 보이지 않는다 — 둘러보기 뒤 앱을 껐다 켜면 온보딩부터 이어진다.
     */
    private fun start(
        inviteCode: String?,
        skipsMinimumExposure: Boolean,
    ) {
        if (startJob != null) return

        startJob = launchSafely {
            enter(
                inviteCode = inviteCode,
                minimumExposureDuration = MINIMUM_EXPOSURE,
                loginExposureDuration = if (skipsMinimumExposure) Duration.ZERO else MINIMUM_EXPOSURE,
            )
        }
    }

    /**
     * 로그인 화면에서 돌아왔다. 브랜드 화면은 이미 한 번 보였으므로 최소 노출 없이 판정을 이어간다.
     *
     * 진입 작업이 아직 돌고 있으면 아무것도 하지 않는다 — 로그인 화면 아래에서 프로세스가 죽었다 살아나면
     * 새 ViewModel에 [SplashIntent.Start]와 이 Intent가 함께 오는데, 세션이 이미 있어 [start]도 진입을
     * 돌리므로 둘 다 돌면 전환이 두 번 나간다.
     */
    private fun onLoginFinished(inviteCode: String?) {
        if (startJob?.isActive == true) return

        startJob = launchSafely { enter(inviteCode, Duration.ZERO, Duration.ZERO) }
    }

    /**
     * 최소 노출과 진입 지점 확보를 **독립 작업으로 띄우고 둘 다 끝났을 때** 전환한다
     * (research.md R-004). 순서대로 이으면 둘 중 느린 쪽이 아니라 합이 대기 시간이 된다.
     *
     * 지연 안내([indicateProgress])는 확보되는 순간 취소되므로, 정상 속도에서는 스피너도 안내도
     * 한 번 뜨지 않는다. 전환은 [awaitEntry]가 값을 돌려준 뒤에만 일어난다. 세션이 없으면 로그인 화면으로 보낸다.
     *
     * 로그인 화면으로 갈 때의 최소 노출은 [loginExposureDuration]이 따로 정한다. 세션이 끝나 다시 열린
     * 스플래시는 브랜드 화면을 또 보이지 않고 바로 로그인으로 잇는다(세션 research.md R-023).
     *
     * [inviteCode]가 있고 진입 지점이 [SplashEntry.Main]이면(PRD SYS-010 Flow A, 기존 유저) 참여까지
     * 자동으로 마치고 그 방으로 바로 들어간다([resolveDestination]). 이 자동 참여는 실패해도 삼킨다 —
     * 딥링크가 앱을 여는 것을 막지 않는 것이 우선이고, 별도 에러 UI 요구사항도 아직 없다.
     */
    private suspend fun enter(
        inviteCode: String?,
        minimumExposureDuration: Duration,
        loginExposureDuration: Duration,
    ) = coroutineScope {
        val minimumExposure = launch { delay(minimumExposureDuration) }
        val loginExposure = launch { delay(loginExposureDuration) }
        val progress = launch { indicateProgress() }
        val entry = async { awaitEntry() }

        val resolvedEntry = entry.await()
        // 지연 안내는 진입 지점 확보를 기다리는 동안의 것이다. 로그인 시트에서 사용자를 기다리는 시간에
        // 스피너가 뜨거나 "대기를 접었다"는 안내가 나가면 안 되므로 확보 직후 거둔다.
        progress.cancel()
        val effect =
            if (resolvedEntry == null) {
                SplashSideEffect.NavigateToLogin
            } else {
                SplashSideEffect.NavigateTo(resolveDestination(resolvedEntry, inviteCode))
            }
        if (resolvedEntry == null) {
            loginExposure.join()
            minimumExposure.cancel()
        } else {
            minimumExposure.join()
        }

        updateState { copy(isSpinnerVisible = false) }
        postSideEffect(effect)
    }

    /**
     * [entry]가 [SplashEntry.Main]이고 [inviteCode]가 있을 때만 자동 참여를 시도한다 — 온보딩으로 갈
     * 신규 유저의 참여는 온보딩의 프로필 저장 시점(`OnboardingFlowViewModel`)이 맡는다.
     *
     * 실패(만료·잘못된 코드 등)는 값으로도 예외로도 위로 전파하지 않고 원래 [entry]로 폴백한다 —
     * 이 화면에서 딥링크 실패를 따로 안내하지 않는다(브리프 배경 1번).
     */
    private suspend fun resolveDestination(
        entry: SplashEntry,
        inviteCode: String?,
    ): SplashEntry {
        if (entry != SplashEntry.Main || inviteCode == null) return entry
        // 비회원은 참여 전에 로그인 시트를 통과해야 한다. 닫으면 참여하지 않고 평소 진입으로 간다.
        if (!state.value.isMember && !awaitLogin()) return entry

        val roomId = runCatching { joinRoomByInviteCode(inviteCode) }.getOrNull() ?: return entry
        return SplashEntry.InvitedRoom(roomId)
    }

    /** 로그인 시트를 띄우고 사용자가 로그인하거나 닫을 때까지 기다린다. 로그인했으면 `true`. */
    private suspend fun awaitLogin(): Boolean {
        val decision = CompletableDeferred<Boolean>().also { loginDecision = it }
        // 확보가 늦어 스피너가 이미 올라왔다면 지연 안내 작업이 취소돼도 스피너는 남는다. 시트 뒤에 두지 않는다.
        updateState { copy(isSpinnerVisible = false, isLoginSheetVisible = true) }
        val loggedIn = decision.await()
        loginDecision = null
        updateState { copy(isLoginSheetVisible = false) }
        return loggedIn
    }

    // ponytail: 실제 로그인 연동 때 provider별 로그인 UseCase 호출과 실패 처리로 교체한다.
    private fun signIn() {
        val decision = loginDecision ?: return
        updateState { copy(isMember = true) }
        decision.complete(true)
    }

    /**
     * 최소 노출이 끝나는 시점에도 확보되지 않았으면 스피너를 올리고, 거기서 [SPINNER_TIMEOUT]을 더
     * 기다려도 끝나지 않으면 스피너를 내리고 대기를 접었음을 알린다.
     *
     * 이 안내는 도메인 예외 없이 시간만으로 나므로 SideEffect로 흘린다(에러 처리 규약 §5).
     *
     * `withTimeout`으로 임계를 걸지 않는다 — `TimeoutCancellationException`은 `CancellationException`이라
     * 도메인 예외 경로를 타지 않고 CEH로 새며, 확보 작업까지 취소해 재시도를 끊는다(research.md R-004·R-013).
     */
    private suspend fun indicateProgress() {
        delay(MINIMUM_EXPOSURE)
        updateState { copy(isSpinnerVisible = true) }

        delay(SPINNER_TIMEOUT)
        updateState { copy(isSpinnerVisible = false) }
        if (claimNoticeSlot()) postSideEffect(SplashSideEffect.EntryTimedOut)
    }

    /**
     * 진입 지점이 확보될 때까지 자동으로 재시도한다. 횟수 상한은 두지 않는다. 세션이 없거나 도중에
     * 끝났으면 재시도하지 않고 `null`을 돌려준다(세션 계약 S-2~S-4).
     *
     * 시도를 [launchSafely]로 띄우고 **그 완료만** 기다리는 이유는 루프를 도메인 예외 수신에
     * 종속시키지 않기 위해서다(세션 계약 S-3). 매핑되지 않은 실패는 CEH가 받고 시도 작업은
     * 그대로 완료되므로, 그런 실패에도 루프가 조용히 끝나지 않는다.
     *
     * 실패한 리프는 문구가 아니라 그대로 방출하고, 사용자 문구는 Route가 고른다(에러 처리 규약 §5).
     * 세션이 끝나서 난 실패는 방출하지 않는다 — 끝난 이유는 로그인 화면이 안내한다.
     */
    private suspend fun awaitEntry(): SplashEntry? {
        while (true) {
            var resolved: SplashEntry? = null
            var isSessionMissing = false
            launchSafely {
                runCatchingDomain { resolveEntry() }
                    .onSuccess {
                        resolved = it
                        isSessionMissing = it == null
                    }.onDomainFailure {
                        isSessionMissing = sessionRepository.currentState() == SessionState.None
                        if (!isSessionMissing && claimNoticeSlot()) emitDomainError(it)
                    }
            }.join()

            if (isSessionMissing) {
                pushTokenRegistration = null
                return null
            }
            resolved?.let { return it }
            delay(RETRY_INTERVAL)
        }
    }

    /** 예전 세션이 남아 있으면 이어받은 뒤 진입 지점을 판정한다. 세션이 없으면 판정하지 않고 `null`이다. */
    private suspend fun resolveEntry(): SplashEntry? {
        if (sessionRepository.currentState() == SessionState.LegacyPending) resumeLegacySession()
        // 이어받기가 최종 거부되면 예외 없이 세션이 없는 상태가 되므로 다시 읽는다.
        if (sessionRepository.currentState() == SessionState.None) return null

        registerPushTokenOnce()
        return resolveSplashEntry()
    }

    /**
     * 세션이 확보된 직후에만 불린다(EC-003). 진입 판정과 별개 작업으로 띄우고 기다리지 않는다 —
     * 등록이 스플래시 대기 시간에 더해지지 않게 하기 위해서다(research.md D5).
     *
     * 실패는 Repository가 삼키므로 여기서 `runCatchingDomain`을 다시 두지 않는다(UX-002). 매핑되지 않은
     * 실패만 CEH로 간다.
     */
    private fun registerPushTokenOnce() {
        if (pushTokenRegistration != null) return

        pushTokenRegistration = launchSafely { registerPushToken() }
    }

    /**
     * 안내를 지금 발행해도 되는지 묻고, 되면 다음 [NOTICE_INTERVAL]을 예약한다(UX-006).
     *
     * 통로가 둘(SideEffect·[DomainErrorEmitter])이어도 사용자가 보는 자리는 하나이므로 간격은
     * 통로를 가리지 않고 함께 센다. 억제는 각 통로로 나가기 **전에** 걸린다.
     */
    private fun claimNoticeSlot(): Boolean {
        if (noticeCooldown?.isActive == true) return false

        noticeCooldown = launchSafely { delay(NOTICE_INTERVAL) }
        return true
    }

    private companion object {
        val MINIMUM_EXPOSURE = 3.seconds
        val SPINNER_TIMEOUT = 10.seconds
        val NOTICE_INTERVAL = 10.seconds

        /** 상한 없는 루프라 고정 간격으로 둔다. 백오프는 서버 부하가 실제로 문제가 될 때 넣는다. */
        val RETRY_INTERVAL = 3.seconds
    }
}
