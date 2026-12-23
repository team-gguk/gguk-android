package team.mino.feature.mypage.account.vm

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import team.mino.core.common.android.architecture.MviContainer
import team.mino.core.common.android.architecture.mviContainer
import team.mino.core.common.android.extension.launchSafely
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.feature.mypage.MyPageAccount
import javax.inject.Inject

@HiltViewModel
internal class AccountViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
    ) : ViewModel(),
        MviContainer<AccountUiState, AccountSideEffect>
        by mviContainer(savedStateHandle.toRoute<MyPageAccount>().toUiState()) {
        fun processIntent(intent: AccountIntent) {
            when (intent) {
                AccountIntent.OnBackClick -> post(AccountSideEffect.NavigateBack)
                AccountIntent.OnAddMethodClick -> updateState { copy(isAddSheetVisible = true) }
                AccountIntent.OnAddSheetDismissed -> updateState { copy(isAddSheetVisible = false) }
                // ponytail: 연결·해제·로그아웃 모두 mock — 실제 연동 때 UseCase 호출로 교체한다.
                is AccountIntent.OnAddProviderClick ->
                    updateState {
                        copy(
                            connectedProviders = (connectedProviders + intent.provider).distinct(),
                            isAddSheetVisible = false,
                        )
                    }
                is AccountIntent.OnUnlinkClick ->
                    updateState { if (canUnlink) copy(dialog = AccountDialog.Unlink(intent.provider)) else this }
                AccountIntent.OnSignOutClick -> updateState { copy(dialog = AccountDialog.SignOut) }
                AccountIntent.OnWithdrawClick -> updateState { copy(dialog = AccountDialog.Withdraw) }
                AccountIntent.OnDialogConfirmed -> confirmDialog()
                AccountIntent.OnDialogDismissed -> updateState { copy(dialog = null) }
            }
        }

        private fun confirmDialog() {
            val dialog = state.value.dialog ?: return
            updateState { copy(dialog = null) }
            when (dialog) {
                is AccountDialog.Unlink ->
                    updateState { copy(connectedProviders = connectedProviders - dialog.provider) }
                AccountDialog.SignOut -> post(AccountSideEffect.SignOut)
                AccountDialog.Withdraw -> post(AccountSideEffect.NavigateToWithdraw)
            }
        }

        private fun post(effect: AccountSideEffect) {
            launchSafely { postSideEffect(effect) }
        }
    }

private fun MyPageAccount.toUiState() =
    AccountUiState(connectedProviders = listOf(SocialProvider.valueOf(providerName)))
