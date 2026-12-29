package team.mino.feature.mypage.main.vm

import team.mino.core.common.android.architecture.SideEffect
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.domain.model.LoginAccountKind

sealed interface MyPageSideEffect : SideEffect {
    data object NavigateToProfileSetup : MyPageSideEffect

    data object RequestNotificationPermission : MyPageSideEffect

    data object RequestLocationPermission : MyPageSideEffect

    data object OpenAppSettings : MyPageSideEffect

    data class OpenUrl(val url: String) : MyPageSideEffect

    data object OpenPlayStoreListing : MyPageSideEffect

    data class NavigateToAccount(val provider: SocialProvider) : MyPageSideEffect

    data object NavigateToLogin : MyPageSideEffect

    data class ShowSignedIn(
        val provider: SocialProvider,
        val accountKind: LoginAccountKind,
    ) : MyPageSideEffect

    data object ShowSignedOut : MyPageSideEffect
}
