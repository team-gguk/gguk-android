package team.mino.feature.login.main.vm

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import team.mino.core.common.android.architecture.MviContainer
import team.mino.core.common.android.architecture.mviContainer
import team.mino.core.common.android.extension.launchSafely
import javax.inject.Inject

/**
 * 첫 로그인 화면의 ViewModel. 로그인은 mock이며 어느 쪽을 눌러도 화면을 끝낸다.
 */
@HiltViewModel
internal class LoginViewModel
    @Inject
    constructor() :
    ViewModel(),
        MviContainer<LoginUiState, LoginSideEffect> by mviContainer(LoginUiState()) {
        fun processIntent(intent: LoginIntent) {
            when (intent) {
                is LoginIntent.SocialLoginClicked -> signIn()
                LoginIntent.BrowseClicked -> finish()
            }
        }

        // ponytail: 실제 로그인 연동 때 provider별 로그인 UseCase 호출과 실패 처리로 교체한다.
        private fun signIn() {
            updateState { copy(isMember = true) }
            finish()
        }

        private fun finish() {
            launchSafely { postSideEffect(LoginSideEffect.Finish) }
        }
    }
