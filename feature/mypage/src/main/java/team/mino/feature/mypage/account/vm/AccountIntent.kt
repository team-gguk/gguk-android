package team.mino.feature.mypage.account.vm

import team.mino.core.common.android.architecture.Intent
import team.mino.core.common.ui.component.login.SocialProvider

internal sealed interface AccountIntent : Intent {
    data object OnBackClick : AccountIntent

    data object OnAddMethodClick : AccountIntent

    data class OnAddProviderClick(val provider: SocialProvider) : AccountIntent

    data object OnAddSheetDismissed : AccountIntent

    data class OnUnlinkClick(val provider: SocialProvider) : AccountIntent

    data object OnSignOutClick : AccountIntent

    data object OnWithdrawClick : AccountIntent

    data object OnDialogConfirmed : AccountIntent

    data object OnDialogDismissed : AccountIntent
}
