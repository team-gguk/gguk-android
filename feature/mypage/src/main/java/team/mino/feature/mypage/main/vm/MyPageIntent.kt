package team.mino.feature.mypage.main.vm

import team.mino.core.common.android.architecture.Intent
import team.mino.core.common.ui.component.login.SocialProvider

sealed interface MyPageIntent : Intent {
    data object OnScreenResumed : MyPageIntent

    data object OnEditProfileClick : MyPageIntent

    data class OnNotificationSwitchClick(val canShowSystemDialog: Boolean) : MyPageIntent

    data class OnLocationSwitchClick(val canShowSystemDialog: Boolean) : MyPageIntent

    data class OnNotificationPermissionResult(val granted: Boolean) : MyPageIntent

    data class OnLocationPermissionResult(val granted: Boolean) : MyPageIntent

    data object OnPermissionSettingsDialogConfirmed : MyPageIntent

    data object OnPermissionSettingsDialogDismissed : MyPageIntent

    data object OnTermsClick : MyPageIntent

    data object OnAppReviewClick : MyPageIntent

    data object OnLoginClick : MyPageIntent

    data class OnSocialLoginClick(val provider: SocialProvider) : MyPageIntent

    data object OnLoginSheetDismissed : MyPageIntent

    data object OnSocialAccountClick : MyPageIntent

    data object OnSignedOut : MyPageIntent

    data object OnWithdrawn : MyPageIntent
}
