package team.mino.feature.mypage.withdraw.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import team.mino.core.common.ui.architecture.CollectSideEffect
import team.mino.feature.mypage.withdraw.vm.WithdrawSideEffect
import team.mino.feature.mypage.withdraw.vm.WithdrawViewModel

@Composable
internal fun WithdrawRoute(
    onBack: () -> Unit,
    onWithdraw: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WithdrawViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    CollectSideEffect(viewModel.sideEffect) { effect ->
        when (effect) {
            WithdrawSideEffect.NavigateBack -> onBack()
            WithdrawSideEffect.Withdraw -> onWithdraw()
        }
    }

    WithdrawScreen(state = state, onIntent = viewModel::processIntent, modifier = modifier)
}
