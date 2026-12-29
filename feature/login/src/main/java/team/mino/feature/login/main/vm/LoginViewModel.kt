package team.mino.feature.login.main.vm

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import team.mino.core.common.android.architecture.MviContainer
import team.mino.core.common.android.architecture.mviContainer
import team.mino.core.common.android.extension.launchSafely
import team.mino.core.domain.repository.SessionRepository
import team.mino.core.domain.usecase.StartGuestSessionUseCase
import team.mino.core.errorhandling.onDomainFailure
import team.mino.core.errorhandling.runCatchingDomain
import javax.inject.Inject

/**
 * 첫 로그인 화면의 ViewModel. 세션은 둘러보기를 눌렀을 때만 발급한다.
 *
 * 세션은 이 화면이 확보한다 — 끝난 뒤 호출자가 세션 유무로 다음 행선지를 다시 판정하기 때문이다. 실패하면
 * 화면에 머물러 대화상자로 알리고, 자동으로 다시 시도하지 않는다.
 */
@HiltViewModel
internal class LoginViewModel @Inject constructor(
    private val startGuestSession: StartGuestSessionUseCase,
    private val sessionRepository: SessionRepository,
) : ViewModel(),
    MviContainer<LoginUiState, LoginSideEffect> by mviContainer(LoginUiState()) {
    /** 진행 중인 세션 발급. 응답을 기다리는 동안 온 탭은 무시한다. */
    private var sessionJob: Job? = null

    init {
        // 화면이 아니라 ViewModel이 꺼내야 회전으로 화면이 다시 만들어져도 한 번만 안내한다.
        launchSafely {
            sessionRepository.consumeEndReason()?.let { postSideEffect(LoginSideEffect.ShowSessionEnded(it)) }
        }
    }

    fun processIntent(intent: LoginIntent) {
        when (intent) {
            // ponytail: 세션 없이 화면을 끝내면 호출자가 로그인을 다시 연다. `login` feature가 실제 로그인을 잇는다.
            is LoginIntent.SocialLoginClicked -> Unit
            LoginIntent.BrowseClicked -> browse()
            LoginIntent.BrowseErrorDismissed -> updateState { copy(browseError = null) }
        }
    }

    private fun browse() {
        if (sessionJob?.isActive == true) return

        updateState { copy(browseError = null) }
        sessionJob = launchSafely {
            runCatchingDomain { startGuestSession() }
                .onSuccess { postSideEffect(LoginSideEffect.Finish) }
                .onDomainFailure { updateState { copy(browseError = it) } }
        }
    }
}
