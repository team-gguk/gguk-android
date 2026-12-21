package team.mino.feature.login.main.screen

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import team.mino.core.common.ui.architecture.CollectSideEffect
import team.mino.feature.login.main.vm.LoginSideEffect
import team.mino.feature.login.main.vm.LoginViewModel

/**
 * [LoginScreen]의 연결부. 화면을 마치는 신호만 [onFinish]로 올린다 — 다음 행선지는 로그인 화면을 연
 * 호출자가 정한다.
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
