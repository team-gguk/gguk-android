package team.mino.feature.login.main.screen

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import kotlinx.coroutines.launch
import team.mino.core.common.ui.architecture.CollectSideEffect
import team.mino.core.common.ui.error.CollectDomainError
import team.mino.core.common.ui.scaffold.LocalSnackbarHostState
import team.mino.core.errorhandling.DomainErrorEmitter
import team.mino.core.errorhandling.MinoDomainException
import team.mino.feature.login.R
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
    val snackbarHostState = LocalSnackbarHostState.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()

    CollectSideEffect(viewModel.sideEffect) { effect ->
        when (effect) {
            LoginSideEffect.Finish -> onFinish()
        }
    }

    val errorEmitter: DomainErrorEmitter = viewModel
    CollectDomainError(errorEmitter) { error ->
        scope.launch { snackbarHostState.showSnackbar(resources.getString(messageResOf(error))) }
    }

    LoginScreen(onIntent = viewModel::processIntent, modifier = modifier)
}

/** 세션 발급 실패(`Auth`)도 서버 조회 실패(`Http`)도 사용자가 할 수 있는 일은 같아 한 갈래다(스플래시와 같은 기준). */
@StringRes
private fun messageResOf(error: MinoDomainException): Int =
    when (error) {
        is MinoDomainException.Network -> R.string.login_error_network
        is MinoDomainException.Http, is MinoDomainException.Auth -> R.string.login_error_temporary
    }
