package team.mino.feature.login.main.screen

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import team.mino.core.common.ui.architecture.CollectSideEffect
import team.mino.core.common.ui.scaffold.LocalSnackbarHostState
import team.mino.core.domain.model.SessionEndReason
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
    val state by viewModel.state.collectAsStateWithLifecycle()

    val snackbarHostState = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current

    CollectSideEffect(viewModel.sideEffect) { effect ->
        when (effect) {
            LoginSideEffect.Finish -> onFinish()

            is LoginSideEffect.ShowSessionEnded -> {
                val message = resources.getString(messageResOf(effect.reason))
                scope.launch { snackbarHostState.showSnackbar(message) }
            }
        }
    }

    LoginScreen(state = state, onIntent = viewModel::processIntent, modifier = modifier)
}

@StringRes
private fun messageResOf(reason: SessionEndReason): Int =
    when (reason) {
        SessionEndReason.GUEST_EXPIRED -> R.string.login_session_guest_expired
        SessionEndReason.MEMBER_EXPIRED -> R.string.login_session_member_expired
        SessionEndReason.LOGGED_OUT -> R.string.login_session_logged_out
        SessionEndReason.WITHDRAWN -> R.string.login_session_withdrawn
    }
