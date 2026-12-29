package team.mino.feature.mypage.withdraw.screen

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import team.mino.core.common.ui.architecture.CollectSideEffect
import team.mino.core.common.ui.error.CollectDomainError
import team.mino.core.common.ui.scaffold.LocalSnackbarHostState
import team.mino.core.errorhandling.DomainErrorEmitter
import team.mino.feature.mypage.R
import team.mino.feature.mypage.withdraw.vm.WithdrawSideEffect
import team.mino.feature.mypage.withdraw.vm.WithdrawViewModel

@Composable
internal fun WithdrawRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WithdrawViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    val failedMessage = stringResource(R.string.mypage_withdraw_failed)

    // 탈퇴를 처리하는 동안에는 시스템 뒤로가기도 화면을 벗어나지 못한다.
    BackHandler(enabled = state.isWithdrawing) {}

    val errorEmitter: DomainErrorEmitter = viewModel
    CollectDomainError(emitter = errorEmitter) {
        scope.launch { snackbarHostState.showSnackbar(failedMessage) }
    }

    CollectSideEffect(viewModel.sideEffect) { effect ->
        when (effect) {
            WithdrawSideEffect.NavigateBack -> onBack()
        }
    }

    WithdrawScreen(state = state, onIntent = viewModel::processIntent, modifier = modifier)
}
