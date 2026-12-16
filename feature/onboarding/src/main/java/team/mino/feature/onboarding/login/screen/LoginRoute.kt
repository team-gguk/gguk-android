package team.mino.feature.onboarding.login.screen

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import team.mino.core.common.ui.architecture.CollectSideEffect
import team.mino.feature.onboarding.login.vm.LoginSideEffect
import team.mino.feature.onboarding.login.vm.LoginViewModel

/**
 * [LoginScreen]의 연결부. 스텝을 넘기는 조작은 화면이 해석하지 않고 [onFinish]로 올려 플로우
 * ViewModel이 전이를 정하게 한다(`OnboardingNavHost` 주석의 원칙).
 */
@Composable
internal fun LoginRoute(
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    CollectSideEffect(viewModel.sideEffect) { effect ->
        when (effect) {
            LoginSideEffect.Finish -> onFinish()
        }
    }

    LoginScreen(onIntent = viewModel::processIntent, modifier = modifier)
}
