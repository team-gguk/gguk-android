package team.mino.feature.login.main.vm

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import team.mino.core.common.android.architecture.MviContainer
import team.mino.core.common.android.architecture.mviContainer
import team.mino.core.common.android.extension.launchSafely
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.domain.model.LoginAccountKind
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.model.SocialLoginProvider
import team.mino.core.domain.repository.SessionRepository
import team.mino.core.domain.usecase.ConfirmLoginProfileUseCase
import team.mino.core.domain.usecase.LoginUseCase
import team.mino.core.domain.usecase.StartGuestSessionUseCase
import team.mino.core.errorhandling.MinoDomainException
import team.mino.core.errorhandling.onDomainFailure
import team.mino.core.errorhandling.runCatchingDomain
import team.mino.feature.login.auth.SocialLoginOutcome
import team.mino.feature.login.main.model.LoginEntry
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/**
 * 로그인 화면과 로그인 시트의 ViewModel.
 *
 * 인증 화면은 Activity가 있어야 열리므로 [LoginSideEffect.RequestIdToken]으로 요청만 하고 결과를 되받는다.
 * 비회원 세션은 둘러보기를 눌렀을 때만 발급하고, 실패해도 자동으로 다시 시도하지 않는다.
 */
@HiltViewModel
internal class LoginViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val startGuestSession: StartGuestSessionUseCase,
    private val login: LoginUseCase,
    private val confirmLoginProfile: ConfirmLoginProfileUseCase,
    private val sessionRepository: SessionRepository,
) : ViewModel(),
    MviContainer<LoginUiState, LoginSideEffect> by mviContainer(
        LoginUiState(entry = LoginEntry.from(savedStateHandle.get<String>(KEY_ENTRY))),
    ) {
    private val hasInvite = savedStateHandle.get<Boolean>(KEY_HAS_INVITE) ?: false

    /** 진행 중인 세션 발급. 응답을 기다리는 동안 온 탭은 무시한다. */
    private var browseJob: Job? = null

    /** 로그인이 길어지면 진행 표시를 켜는 타이머. */
    private var progressJob: Job? = null

    // 프로필 확인만 다시 시도할 때 결과에 실을 값. 열렸을 때 이미 회원이었으면 초깃값 그대로다.
    private var signedInProvider: SocialProvider? = null
    private var accountKind = LoginAccountKind.UNKNOWN

    init {
        // 화면이 아니라 ViewModel이 꺼내야 회전으로 화면이 다시 만들어져도 한 번만 안내한다.
        launchSafely {
            sessionRepository.consumeEndReason()?.let { postSideEffect(LoginSideEffect.ShowSessionEnded(it)) }
        }
        launchSafely {
            if (currentSessionType() == SessionType.MEMBER) confirmProfile()
        }
    }

    fun processIntent(intent: LoginIntent) {
        when (intent) {
            is LoginIntent.SocialLoginClicked -> authenticate(intent.provider)
            is LoginIntent.SocialLoginFinished -> handleOutcome(intent.outcome)
            LoginIntent.BrowseClicked -> browseOrConfirm()
            LoginIntent.BrowseErrorDismissed -> updateState { copy(browseError = null) }
            LoginIntent.InviteBrowseConfirmed -> browse()
            LoginIntent.InviteConfirmDismissed -> updateState { copy(isInviteConfirmVisible = false) }
            LoginIntent.MigrationRetryClicked -> state.value.migrationFailedProvider?.let(::authenticate)
            LoginIntent.MigrationErrorDismissed -> updateState { copy(migrationFailedProvider = null) }
            LoginIntent.ProfileCheckRetryClicked -> retryProfileCheck()
        }
    }

    private fun canStart(): Boolean = !state.value.isInProgress && browseJob?.isActive != true

    private fun authenticate(provider: SocialProvider) {
        if (!canStart()) return

        updateState { copy(step = LoginStep.Authenticating(provider), migrationFailedProvider = null) }
        launchSafely { postSideEffect(LoginSideEffect.RequestIdToken(provider)) }
    }

    private fun handleOutcome(outcome: SocialLoginOutcome) {
        val provider = (state.value.step as? LoginStep.Authenticating)?.provider ?: return
        when (outcome) {
            is SocialLoginOutcome.Success -> signIn(provider, outcome.idToken)
            SocialLoginOutcome.Cancelled -> updateState { copy(step = LoginStep.Idle) }
            is SocialLoginOutcome.Failed -> failLogin(isNetwork = outcome.isNetwork)
        }
    }

    private fun signIn(
        provider: SocialProvider,
        idToken: String,
    ) {
        updateState { copy(step = LoginStep.SigningIn(provider)) }
        launchSafely {
            val sessionType = currentSessionType()
            // 회원에게 login을 부르는 것은 세션 계약 위반이다.
            if (sessionType == SessionType.MEMBER) {
                confirmProfile()
                return@launchSafely
            }

            val isGuest = sessionType == SessionType.GUEST
            showProgressAfterDelay {
                if (isGuest) copy(isMigrating = true) else copy(loadingProvider = provider)
            }
            runCatchingDomain { login(SocialCredential(provider.toDomain(), idToken)) }
                .onSuccess { result ->
                    signedInProvider = provider
                    accountKind = result.accountKind
                    confirmProfile()
                }.onDomainFailure { error ->
                    if (isGuest && error is MinoDomainException.Http && error.code >= SERVER_ERROR_CODE) {
                        hideProgress()
                        updateState { copy(step = LoginStep.Idle, migrationFailedProvider = provider) }
                    } else {
                        failLogin(isNetwork = error is MinoDomainException.Network)
                    }
                }
        }
    }

    private fun failLogin(isNetwork: Boolean) {
        hideProgress()
        updateState { copy(step = LoginStep.Idle) }
        launchSafely { postSideEffect(LoginSideEffect.ShowLoginFailed(isNetwork)) }
    }

    /** 성공하면 진행 표시를 켠 채 끝낸다. 거두면 화면이 닫히기 전에 로그인 시트가 다시 비친다. */
    private suspend fun confirmProfile() {
        updateState { copy(step = LoginStep.ConfirmingProfile) }
        runCatchingDomain { confirmLoginProfile() }
            .onSuccess { hasProfile ->
                postSideEffect(LoginSideEffect.FinishWithLogin(signedInProvider, hasProfile, accountKind))
            }.onDomainFailure { error ->
                hideProgress()
                updateState { copy(profileCheckError = error) }
            }
    }

    private fun retryProfileCheck() {
        if (!state.value.isProfileCheckFailed) return

        updateState { copy(profileCheckError = null) }
        showProgressAfterDelay { copy(loadingProvider = signedInProvider) }
        launchSafely { confirmProfile() }
    }

    private fun browseOrConfirm() {
        if (!canStart()) return

        // 발급 실패 대화상자의 [다시 시도]는 이미 확인을 거쳤으므로 다시 묻지 않는다.
        if (hasInvite && state.value.browseError == null) {
            updateState { copy(isInviteConfirmVisible = true) }
        } else {
            browse()
        }
    }

    private fun browse() {
        if (!canStart()) return

        updateState { copy(isInviteConfirmVisible = false, browseError = null) }
        browseJob = launchSafely {
            runCatchingDomain { startGuestSession() }
                .onSuccess { postSideEffect(LoginSideEffect.Finish) }
                .onDomainFailure { updateState { copy(browseError = it) } }
        }
    }

    private fun showProgressAfterDelay(show: LoginUiState.() -> LoginUiState) {
        progressJob?.cancel()
        progressJob = launchSafely {
            delay(PROGRESS_DELAY)
            updateState(show)
        }
    }

    private fun hideProgress() {
        progressJob?.cancel()
        updateState { copy(loadingProvider = null, isMigrating = false) }
    }

    private suspend fun currentSessionType(): SessionType? =
        (sessionRepository.currentState() as? SessionState.Active)?.type

    private companion object {
        // LoginMain의 프로퍼티 이름. JVM 테스트에서는 toRoute로 읽을 수 없어 직접 읽는다.
        const val KEY_ENTRY = "entry"
        const val KEY_HAS_INVITE = "hasInvite"

        const val SERVER_ERROR_CODE = 500
        val PROGRESS_DELAY = 1.seconds
    }
}

private fun SocialProvider.toDomain(): SocialLoginProvider =
    when (this) {
        SocialProvider.Kakao -> SocialLoginProvider.KAKAO
        SocialProvider.Google -> SocialLoginProvider.GOOGLE
    }
