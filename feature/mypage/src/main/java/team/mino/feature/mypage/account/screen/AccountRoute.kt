package team.mino.feature.mypage.account.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import team.mino.core.common.ui.architecture.CollectSideEffect
import team.mino.feature.mypage.account.vm.AccountSideEffect
import team.mino.feature.mypage.account.vm.AccountViewModel

@Composable
internal fun AccountRoute(
    onBack: () -> Unit,
    onSignOut: () -> Unit,
    onNavigateToWithdraw: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AccountViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CollectSideEffect(viewModel.sideEffect) { effect ->
        when (effect) {
            AccountSideEffect.NavigateBack -> onBack()
            AccountSideEffect.SignOut -> onSignOut()
            AccountSideEffect.NavigateToWithdraw -> onNavigateToWithdraw()
        }
    }

    AccountScreen(state = state, onIntent = viewModel::processIntent, modifier = modifier)
}
