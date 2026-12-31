package team.mino.feature.mypage.main.vm

import team.mino.core.common.android.architecture.Intent
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.domain.model.LoginAccountKind

sealed interface MyPageIntent : Intent {
    data object OnScreenResumed : MyPageIntent

    data object OnEditProfileClick : MyPageIntent

    /** 프로필을 저장하고 돌아왔다. 저장하지 않고 닫은 경우에는 보내지 않는다. */
    data object OnProfileSaved : MyPageIntent

    data class OnNotificationSwitchClick(val canShowSystemDialog: Boolean) : MyPageIntent

    data class OnLocationSwitchClick(val canShowSystemDialog: Boolean) : MyPageIntent

    data class OnNotificationPermissionResult(val granted: Boolean) : MyPageIntent

    data class OnLocationPermissionResult(val granted: Boolean) : MyPageIntent

    data object OnPermissionSettingsDialogConfirmed : MyPageIntent

    data object OnPermissionSettingsDialogDismissed : MyPageIntent

    data object OnTermsClick : MyPageIntent

    data object OnAppReviewClick : MyPageIntent

    data object OnLoginClick : MyPageIntent

    /** 로그인하고 돌아왔다. [provider]는 비어 있을 수 있다(`docs/specs/login/contracts/login-launcher.md` §2). */
    data class OnLoggedIn(
        val provider: SocialProvider?,
        val accountKind: LoginAccountKind,
    ) : MyPageIntent

    data object OnSocialAccountClick : MyPageIntent
}
