package team.mino.feature.onboarding.login.vm

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import team.mino.core.common.android.architecture.MviContainer
import team.mino.core.common.android.architecture.mviContainer
import team.mino.core.common.android.extension.launchSafely
import javax.inject.Inject

/**
 * 온보딩 첫 로그인 화면의 ViewModel. 로그인은 mock이며 어느 쪽을 눌러도 스텝을 끝낸다.
 *
 * 한 번 끝낸 뒤에도 Intent를 막지 않는다 — 프로필 Activity를 취소하고 돌아오면 이 화면이 다시 보이고,
 * 거기서 다시 눌러 프로필로 갈 수 있어야 한다.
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
