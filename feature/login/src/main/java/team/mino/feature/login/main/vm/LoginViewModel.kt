package team.mino.feature.login.main.vm

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import team.mino.core.common.android.architecture.MviContainer
import team.mino.core.common.android.architecture.mviContainer
import team.mino.core.common.android.extension.launchSafely
import team.mino.core.domain.usecase.EnsureAnonymousSessionUseCase
import team.mino.core.errorhandling.DomainErrorEmitter
import team.mino.core.errorhandling.domainErrorEmitter
import team.mino.core.errorhandling.onDomainFailure
import team.mino.core.errorhandling.runCatchingDomain
import javax.inject.Inject

/**
 * 첫 로그인 화면의 ViewModel. 로그인은 mock이며 어느 쪽을 눌러도 세션을 확보하고 화면을 끝낸다.
 *
 * 세션은 이 화면이 확보한다 — 끝난 뒤 호출자가 세션 유무로 다음 행선지를 다시 판정하기 때문이다. 실패하면
 * 화면에 머물러 안내만 내보내고, 사용자가 다시 눌러 재시도한다.
 */
@HiltViewModel
internal class LoginViewModel @Inject constructor(
    private val ensureAnonymousSession: EnsureAnonymousSessionUseCase,
) : ViewModel(),
    MviContainer<LoginUiState, LoginSideEffect> by mviContainer(LoginUiState()),
    DomainErrorEmitter by domainErrorEmitter() {
    /**
     * 진행 중인 세션 확보. 응답을 기다리는 동안 온 탭은 무시한다 — 버튼별 단일 클릭 모디파이어는 다른 버튼으로
     * 번갈아 누르거나 응답 대기 중 다시 누르는 것을 막지 못해, 막지 않으면 실패 안내가 탭 수만큼 쌓인다.
     */
    private var sessionJob: Job? = null

    fun processIntent(intent: LoginIntent) {
        when (intent) {
            is LoginIntent.SocialLoginClicked -> signIn()
            LoginIntent.BrowseClicked -> startSession()
        }
    }

    // ponytail: 실제 로그인 연동 때 provider별 로그인 UseCase 호출과 실패 처리로 교체한다.
    private fun signIn() {
        updateState { copy(isMember = true) }
        startSession()
    }

    // ponytail: 로그인·둘러보기 모두 익명 세션이다. 실제 연동 때 둘러보기는 게스트 세션(`POST /auth/guest`) 발급으로 바뀐다.
    private fun startSession() {
        if (sessionJob?.isActive == true) return

        sessionJob = launchSafely {
            runCatchingDomain { ensureAnonymousSession() }
                .onSuccess { postSideEffect(LoginSideEffect.Finish) }
                .onDomainFailure { emitDomainError(it) }
        }
    }
}
