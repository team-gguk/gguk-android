package team.mino.feature.splash.main.vm

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import team.mino.core.common.android.architecture.MviContainer
import team.mino.core.common.android.architecture.mviContainer
import team.mino.core.common.android.extension.launchSafely
import team.mino.core.domain.model.InvitationAcceptance
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SplashEntry
import team.mino.core.domain.repository.LastMainTabRepository
import team.mino.core.domain.repository.OnboardingProgressRepository
import team.mino.core.domain.repository.PendingInvitationRepository
import team.mino.core.domain.repository.SessionRepository
import team.mino.core.domain.usecase.AcceptInvitationUseCase
import team.mino.core.domain.usecase.RegisterPushTokenUseCase
import team.mino.core.domain.usecase.ResolveLocalSplashEntryUseCase
import team.mino.core.domain.usecase.ResolveSplashEntryUseCase
import team.mino.core.errorhandling.DomainErrorEmitter
import team.mino.core.errorhandling.MinoDomainException
import team.mino.core.errorhandling.domainErrorEmitter
import team.mino.core.errorhandling.onDomainFailure
import team.mino.core.errorhandling.runCatchingDomain
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/**
 * 최소 노출과 도착지 판정을 함께 돌리고, 둘 다 끝나면 전환을 알린다. 판정이 초대를 가리키면 참여까지 마친 뒤에 알린다.
 *
 * 도착지의 규칙은 `:core:domain`의 [ResolveSplashEntryUseCase]와 [ResolveLocalSplashEntryUseCase]가,
 * 시간의 규칙은 `docs/specs/splash-screen/contracts/splash-ui.md` §3이,
 * 참여한 뒤의 기록과 초대 삭제는 `docs/specs/splash-screen/contracts/invitation-acceptance.md` §2가 소유한다.
 */
@HiltViewModel
internal class SplashViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val sessionRepository: SessionRepository,
    private val resolveSplashEntry: ResolveSplashEntryUseCase,
    private val resolveLocalSplashEntry: ResolveLocalSplashEntryUseCase,
    private val lastMainTabRepository: LastMainTabRepository,
    private val registerPushToken: RegisterPushTokenUseCase,
    private val onboardingProgressRepository: OnboardingProgressRepository,
    private val pendingInvitationRepository: PendingInvitationRepository,
    private val acceptInvitation: AcceptInvitationUseCase,
) : ViewModel(),
    MviContainer<SplashUiState, SplashSideEffect> by mviContainer(SplashUiState()),
    DomainErrorEmitter by domainErrorEmitter() {
    /**
     * 진입 작업은 화면당 한 번만 돈다. 구성 변경으로 컴포지션이 다시 만들어지면 [SplashIntent.Start]가
     * 다시 오는데, 그때 두 번째 작업을 띄우면 전환도 두 번 발행된다.
     */
    private var entryJob: Job? = null

    /** 직전 안내로부터 [NOTICE_INTERVAL]이 지날 때까지 살아 있는 작업. 살아 있는 동안은 발행하지 않는다. */
    private var noticeCooldown: Job? = null

    /**
     * 토큰 등록은 세션마다 한 번이다. 판정을 다시 시도해도 두 번째 등록을 띄우지 않도록 여기 붙잡아 둔다.
     * 로그인 화면으로 보낼 때 비운다. 로그인에서 돌아온 세션은 다시 등록해야 한다.
     */
    private var pushTokenRegistration: Job? = null

    /** 확인창이 가리키는 초대. [다시 시도]가 쓴다. */
    private var failedInviteCode: String? = null

    fun processIntent(intent: SplashIntent) {
        when (intent) {
            is SplashIntent.Start -> start(intent.inviteCode, intent.skipsMinimumExposure)
            SplashIntent.LoginFinished -> onLoginFinished()
            SplashIntent.JoinRetryClicked -> retryJoin()
            SplashIntent.JoinLaterClicked -> postponeJoin()
        }
    }

    private fun start(
        inviteCode: String?,
        skipsMinimumExposure: Boolean,
    ) {
        if (entryJob != null) return
        // 로그인 화면 아래에서 되살아났다. 곧 올 LoginFinished가 판정을 시작한다.
        if (savedStateHandle.get<Boolean>(KEY_LOGIN_OPEN) == true) return

        val isLinkUsed = savedStateHandle.get<Boolean>(KEY_LINK_USED) == true
        entryJob =
            launchSafely {
                enter(
                    linkInviteCode = inviteCode.takeUnless { isLinkUsed },
                    isAfterLogin = false,
                    skipsExposureForLogin = skipsMinimumExposure,
                )
            }
    }

    /**
     * 진입 작업이 아직 돌고 있으면 접고 이 진입으로 바꾼다. 로그인 화면 아래에서 프로세스가 죽었다 살아나면
     * 새 ViewModel에 [SplashIntent.Start]와 이 Intent가 함께 오는데, 둘 다 돌면 전환이 두 번 나간다.
     */
    private fun onLoginFinished() {
        savedStateHandle[KEY_LOGIN_OPEN] = false
        entryJob?.cancel()
        entryJob =
            launchSafely { enter(linkInviteCode = null, isAfterLogin = true, skipsExposureForLogin = true) }
    }

    /** 확인창이 이미 닫혔으면 무시한다. 두 버튼이 잇따라 눌려도 한 번만 처리한다. */
    private fun retryJoin() {
        val inviteCode = failedInviteCode ?: return
        failedInviteCode = null

        updateState { copy(isSpinnerVisible = true, joinFailure = null) }
        entryJob = launchSafely { join(inviteCode)?.let { leave(it) } }
    }

    /** 초대를 남긴 채 홈을 연다. 남은 초대는 다음 실행에서 다시 처리한다. */
    private fun postponeJoin() {
        if (failedInviteCode == null) return
        failedInviteCode = null

        updateState { copy(joinFailure = null) }
        entryJob =
            launchSafely {
                runIsolated { onboardingProgressRepository.markCompleted() }
                leave(SplashSideEffect.OpenMain(startTab = null))
            }
    }

    /**
     * 최소 노출과 판정을 **동시에 시작하고 둘 다 끝났을 때** 전환한다. 순서대로 이으면 둘의 합이 대기 시간이 된다.
     *
     * @param linkInviteCode 이 진입을 연 초대 링크의 코드. 로그인 화면을 거친 뒤에는 링크로 들어온 것으로
     *  다루지 않아 `null`이다.
     * @param isAfterLogin 로그인 화면에서 돌아왔는지. 브랜드 화면은 이미 보였으므로 최소 노출이 없고, 메인은 홈에서 시작한다.
     * @param skipsExposureForLogin 도착지가 로그인 화면이면 최소 노출을 생략한다
     *  (`docs/specs/anonymous-auth-session/research.md` R-023).
     */
    private suspend fun enter(
        linkInviteCode: String?,
        isAfterLogin: Boolean,
        skipsExposureForLogin: Boolean,
    ) = coroutineScope {
        val minimumExposure = launch { if (!isAfterLogin) delay(MINIMUM_EXPOSURE) }
        val answerWait = launch { delay(ANSWER_WAIT) }
        registerPushTokenOnce()

        val effect =
            when (val entry = awaitEntry(linkInviteCode, answerWait)) {
                is SplashEntry.Login -> SplashSideEffect.OpenLogin(entry.hasInvite)
                is SplashEntry.Onboarding -> SplashSideEffect.OpenOnboarding(entry.fromInviteLink)
                SplashEntry.Main -> SplashSideEffect.OpenMain(startTab = if (isAfterLogin) null else lastTab())
                is SplashEntry.JoinInvitation -> join(entry.inviteCode, minimumExposure, answerWait)
            }
        answerWait.cancel()
        if (effect == null) return@coroutineScope

        if (effect is SplashSideEffect.OpenLogin && skipsExposureForLogin) minimumExposure.cancel()
        minimumExposure.join()
        leave(effect)
    }

    private suspend fun leave(effect: SplashSideEffect) {
        if (effect is SplashSideEffect.OpenLogin) {
            clearPushTokenRegistration()
            savedStateHandle[KEY_LOGIN_OPEN] = true
        }
        updateState { copy(isSpinnerVisible = false) }
        postSideEffect(effect)
    }

    /**
     * 초대에 참여하고 이어서 열 곳을 돌려준다. 확인창을 띄웠으면 `null`이다. 자동으로 다시 시도하지 않는다.
     *
     * 매핑되지 않은 실패에도 확인창을 먼저 띄운다. 그대로 던지기만 하면 화면이 멈춘 채 남는다
     * (`docs/specs/splash-screen/contracts/splash-ui.md` §3).
     *
     * @param minimumExposure 확인창을 띄우기 전에 끝나야 하는 최소 노출. 이미 끝났으면 `null`이다.
     * @param answerWait 스피너를 켜기 전에 기다리는 시간. 이미 끝났으면 `null`이다.
     */
    private suspend fun join(
        inviteCode: String,
        minimumExposure: Job? = null,
        answerWait: Job? = null,
    ): SplashSideEffect? {
        val acceptance =
            try {
                withSpinnerAfter(answerWait) { acceptInvitation(inviteCode) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is MinoDomainException && hasSessionEnded()) return SplashSideEffect.OpenLogin(hasInvite = true)

                minimumExposure?.join()
                askToRetryJoin(inviteCode, e)
                if (e !is MinoDomainException) throw e
                return null
            }

        return when (acceptance) {
            is InvitationAcceptance.Joined -> {
                // 기록이 먼저다. 그 사이에 앱이 꺼져도 초대가 남아 다시 처리된다.
                runIsolated {
                    onboardingProgressRepository.markCompleted()
                    pendingInvitationRepository.forget(inviteCode)
                }
                SplashSideEffect.OpenInvitedRoom(acceptance.roomId)
            }

            InvitationAcceptance.Unavailable -> {
                runIsolated { onboardingProgressRepository.markCompleted() }
                SplashSideEffect.OpenHomeWithUnavailableInvite(inviteCode)
            }
        }
    }

    /** [block]이 [wait]보다 오래 걸리면 스피너를 켠다. 켠 스피너는 끄지 않는다. */
    private suspend fun <T> withSpinnerAfter(
        wait: Job?,
        block: suspend () -> T,
    ): T =
        coroutineScope {
            val spinner =
                launch {
                    wait?.join()
                    updateState { copy(isSpinnerVisible = true) }
                }
            try {
                block()
            } finally {
                spinner.cancel()
            }
        }

    private fun askToRetryJoin(
        inviteCode: String,
        cause: Exception,
    ) {
        failedInviteCode = inviteCode
        val failure = if (cause is MinoDomainException.Network) JoinFailure.NETWORK else JoinFailure.TEMPORARY
        updateState { copy(isSpinnerVisible = false, joinFailure = failure) }
    }

    private suspend fun hasSessionEnded(): Boolean =
        readOrNull { sessionRepository.currentState() } == SessionState.None

    /**
     * 링크의 초대를 기억한 뒤 도착지가 정해질 때까지 기다린다. [answerWait]이 끝날 때까지 정해지지 않으면 기기의
     * 기록만으로 메인을 열 수 있는지 보고, 열 수 있으면 판정을 그만둔다. 열 수 없으면 스피너를 켜고 계속 기다린다.
     *
     * 시간 제한은 기다리는 쪽에만 건다. 판정 자체를 감싸면 임계에서 판정과 재시도까지 취소된다.
     *
     * 스피너를 켜기 전의 실패는 마지막 것만 기억했다가 켤 때 알린다. 그 전에 도착지가 정해지면 알리지 않는다(EC-008).
     * 기억은 이 호출 안에만 두어 다음 진입으로 넘어가지 않게 한다.
     */
    private suspend fun awaitEntry(
        linkInviteCode: String?,
        answerWait: Job,
    ): SplashEntry =
        coroutineScope {
            val isInviteLinkEntry = linkInviteCode != null
            var canAnnounce = false
            var heldFailure: MinoDomainException? = null
            val resolution =
                async {
                    linkInviteCode?.let { rememberLinkInvitation(it) }
                    resolveUntilSettled(isInviteLinkEntry) { failure ->
                        if (canAnnounce) announceFailure(failure) else heldFailure = failure
                    }
                }
            val answer =
                select {
                    resolution.onAwait { it }
                    answerWait.onJoin { null }
                }
            if (answer != null) return@coroutineScope answer

            val localEntry = readOrNull { resolveLocalSplashEntry(isInviteLinkEntry) }
            // 기록을 읽는 사이에 판정이 끝났으면 서버의 답을 따른다.
            if (localEntry != null && !resolution.isCompleted) {
                resolution.cancel()
                runIsolated { forgetGuestInvitation() }
                return@coroutineScope localEntry
            }

            if (!resolution.isCompleted) {
                updateState { copy(isSpinnerVisible = true) }
                canAnnounce = true
                heldFailure?.let { announceFailure(it) }
            }
            resolution.await()
        }

    /**
     * 도착지가 정해질 때까지 상한 없이 다시 판정한다.
     *
     * 시도를 [launchSafely]로 띄우고 **그 완료만** 기다린다. 매핑되지 않은 실패는 CEH가 받고 시도는 그대로
     * 끝나므로, 그런 실패에도 반복이 끊기지 않는다(`docs/specs/splash-screen/research.md` R-013).
     * 시도는 이 코루틴의 자식이 아니므로 취소될 때 직접 접는다. 남겨 두면 늦은 답이 온보딩 기록을 바꾼다.
     *
     * @param onFailure 시도가 도메인 예외로 실패할 때마다 불린다. 알릴 시점은 부르는 쪽이 정한다.
     */
    private suspend fun resolveUntilSettled(
        isInviteLinkEntry: Boolean,
        onFailure: (MinoDomainException) -> Unit,
    ): SplashEntry {
        while (true) {
            var resolved: SplashEntry? = null
            val attempt =
                launchSafely {
                    runCatchingDomain { resolveSplashEntry(isInviteLinkEntry) }
                        .onSuccess { resolved = it }
                        .onDomainFailure { onFailure(it) }
                }
            try {
                attempt.join()
            } finally {
                attempt.cancel()
            }

            resolved?.let { return it }
            delay(RETRY_INTERVAL)
        }
    }

    /** 저장한 뒤에 링크를 쓴 것으로 적는다. 그 사이에 앱이 꺼지면 다시 만들어진 화면이 링크를 다시 읽는다. */
    private suspend fun rememberLinkInvitation(inviteCode: String) =
        runIsolated {
            pendingInvitationRepository.remember(inviteCode)
            savedStateHandle[KEY_LINK_USED] = true
        }

    /**
     * 서버의 답 없이 메인을 여는 비회원의 초대를 지운다(`docs/specs/splash-screen/contracts/splash-entry-decision.md` §4).
     * 회원은 기억한 초대가 있으면 그렇게 메인을 열지 않으므로 여기서 지워질 초대가 없다.
     */
    private suspend fun forgetGuestInvitation() {
        pendingInvitationRepository.getInviteCode()?.let { pendingInvitationRepository.forget(it) }
    }

    /** 읽지 못하면 알 수 없는 것으로 보고 홈을 연다(EC-001). 탭 하나 때문에 전환이 멈추지 않게 한다. */
    private suspend fun lastTab(): String? = readOrNull { lastMainTabRepository.getLastTab() }

    /** 기기의 기록을 읽는다. 읽지 못하면 `null`이다. */
    private suspend fun <T : Any> readOrNull(read: suspend () -> T?): T? {
        var value: T? = null
        runIsolated { value = read() }
        return value
    }

    /**
     * 기기의 기록을 읽거나 쓰는 [block]이 끝나기를 기다린다. 실패가 기다리는 쪽의 진입 작업까지 끝내지 않는다.
     *
     * [resolveUntilSettled]처럼 [launchSafely]로 띄우고 완료만 기다린다. 실패는 CEH가 받는다.
     */
    private suspend fun runIsolated(block: suspend () -> Unit) {
        val work = launchSafely { block() }
        try {
            work.join()
        } finally {
            work.cancel()
        }
    }

    /**
     * 세션이 `Active`가 되는 대로 토큰을 등록한다. 예전 세션의 이어받기는 판정 안에서 끝나므로 상태를 지켜본다.
     * 판정과 별개 작업이라 등록이 스플래시의 대기 시간에 더해지지 않는다.
     *
     * 실패는 Repository가 삼키므로 여기서 `runCatchingDomain`을 다시 두지 않는다.
     */
    private fun registerPushTokenOnce() {
        if (pushTokenRegistration != null) return

        pushTokenRegistration = launchSafely {
            sessionRepository.observeState().first { it is SessionState.Active }
            registerPushToken()
        }
    }

    private fun clearPushTokenRegistration() {
        pushTokenRegistration?.cancel()
        pushTokenRegistration = null
    }

    /**
     * 실패를 알린다. 직전 안내로부터 [NOTICE_INTERVAL]이 지나지 않았으면 알리지 않는다(UX-006).
     *
     * 실패한 리프는 문구가 아니라 그대로 방출하고, 사용자 문구는 Route가 고른다(에러 처리 규약 §5).
     */
    private fun announceFailure(failure: MinoDomainException) {
        if (noticeCooldown?.isActive == true) return

        noticeCooldown = launchSafely { delay(NOTICE_INTERVAL) }
        emitDomainError(failure)
    }

    private companion object {
        /** 이 화면을 연 초대 링크를 이미 썼는지. 화면이 다시 만들어져도 새로 받은 링크로 다루지 않게 한다. */
        const val KEY_LINK_USED = "link_used"

        /** 로그인 화면을 열고 아직 결과를 받지 않았는지. */
        const val KEY_LOGIN_OPEN = "login_open"

        val MINIMUM_EXPOSURE = 3.seconds

        /** 스피너 없이 서버의 답을 기다리는 시간. 최소 노출이 없는 로그인 직후에도 같다. */
        val ANSWER_WAIT = 3.seconds
        val NOTICE_INTERVAL = 10.seconds

        /** 상한 없는 루프라 고정 간격으로 둔다. 백오프는 서버 부하가 실제로 문제가 될 때 넣는다. */
        val RETRY_INTERVAL = 3.seconds
    }
}
