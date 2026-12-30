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
import team.mino.core.domain.model.LinkLoginMethodResult
import team.mino.core.domain.model.LoginAccountKind
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.model.SocialLoginProvider
import team.mino.core.domain.repository.AccountRepository
import team.mino.core.domain.repository.SessionRepository
import team.mino.core.domain.usecase.ConfirmLoginProfileUseCase
import team.mino.core.domain.usecase.LoginUseCase
import team.mino.core.domain.usecase.StartGuestSessionUseCase
import team.mino.core.errorhandling.MinoDomainException
import team.mino.core.errorhandling.onDomainFailure
import team.mino.core.errorhandling.runCatchingDomain
import team.mino.feature.login.auth.SocialLoginOutcome
import team.mino.feature.login.main.model.LoginEntry
import team.mino.feature.login.main.model.socialProvidersOf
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
    private val accountRepository: AccountRepository,
) : ViewModel(),
    MviContainer<LoginUiState, LoginSideEffect> by mviContainer(
        initialStateOf(savedStateHandle),
    ) {
    private val isAddMethod = state.value.entry == LoginEntry.AddMethod
    private val hasInvite = savedStateHandle.get<Boolean>(KEY_HAS_INVITE) ?: false

    /** 진행 중인 세션 발급. 응답을 기다리는 동안 온 탭은 무시한다. */
    private var browseJob: Job? = null

    /** 로그인이나 세션 발급이 길어지면 진행 표시를 켜는 타이머. */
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
            // 수단 추가는 회원이 여는 것이라 회원이어도 마칠 일이 아니다.
            if (!isAddMethod && currentSessionType() == SessionType.MEMBER) confirmProfile()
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
            is SocialLoginOutcome.Success ->
                if (isAddMethod) link(provider, outcome.idToken) else signIn(provider, outcome.idToken)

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

    /** 연결했으면 진행 표시를 켠 채 끝낸다. 거두면 화면이 닫히기 전에 버튼이 다시 눌린다. */
    private fun link(
        provider: SocialProvider,
        idToken: String,
    ) {
        updateState { copy(step = LoginStep.SigningIn(provider)) }
        showProgressAfterDelay { copy(loadingProvider = provider) }
        launchSafely {
            runCatchingDomain { accountRepository.link(SocialCredential(provider.toDomain(), idToken)) }
                .onSuccess { result ->
                    when (result) {
                        LinkLoginMethodResult.LINKED ->
                            postSideEffect(LoginSideEffect.FinishWithLink(provider))

                        LinkLoginMethodResult.ALREADY_LINKED ->
                            postSideEffect(LoginSideEffect.FinishWithLink(provider = null))

                        LinkLoginMethodResult.USED_BY_OTHER_ACCOUNT -> {
                            hideProgress()
                            updateState { copy(step = LoginStep.Idle) }
                            postSideEffect(LoginSideEffect.ShowUsedByOtherAccount)
                        }
                    }
                }.onDomainFailure { failLogin(isNetwork = it is MinoDomainException.Network) }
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

    /** 발급했으면 진행 표시를 켠 채 끝낸다. */
    private fun browse() {
        if (!canStart()) return

        updateState { copy(isInviteConfirmVisible = false, browseError = null) }
        showProgressAfterDelay { copy(isBrowseLoading = true) }
        browseJob = launchSafely {
            runCatchingDomain { startGuestSession() }
                .onSuccess { postSideEffect(LoginSideEffect.Finish) }
                .onDomainFailure { error ->
                    hideProgress()
                    updateState { copy(browseError = error) }
                }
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
        updateState { copy(loadingProvider = null, isBrowseLoading = false, isMigrating = false) }
    }

    private suspend fun currentSessionType(): SessionType? =
        (sessionRepository.currentState() as? SessionState.Active)?.type

    private companion object {
        const val SERVER_ERROR_CODE = 500
        val PROGRESS_DELAY = 1.seconds
    }
}

// LoginMain의 프로퍼티 이름. JVM 테스트에서는 toRoute로 읽을 수 없어 직접 읽는다.
private const val KEY_ENTRY = "entry"
private const val KEY_HAS_INVITE = "hasInvite"
private const val KEY_PROVIDERS = "providers"

private fun initialStateOf(savedStateHandle: SavedStateHandle): LoginUiState {
    val entry = LoginEntry.from(savedStateHandle.get<String>(KEY_ENTRY))
    if (entry != LoginEntry.AddMethod) return LoginUiState(entry = entry)

    // Navigation은 List<String> 인자를 Array<String>으로 넣는다. List로 읽으면 ClassCastException이 난다.
    val keys = savedStateHandle.get<Array<String>>(KEY_PROVIDERS).orEmpty()
    return LoginUiState(entry = entry, providers = socialProvidersOf(keys.toList()))
}

private fun SocialProvider.toDomain(): SocialLoginProvider =
    when (this) {
        SocialProvider.Kakao -> SocialLoginProvider.KAKAO
        SocialProvider.Google -> SocialLoginProvider.GOOGLE
    }
