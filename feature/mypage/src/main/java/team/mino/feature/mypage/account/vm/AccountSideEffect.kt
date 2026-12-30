package team.mino.feature.mypage.account.vm

import team.mino.core.common.android.architecture.SideEffect
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.domain.model.LoginMethod

internal sealed interface AccountSideEffect : SideEffect {
    data object NavigateBack : AccountSideEffect

    data object NavigateToWithdraw : AccountSideEffect

    data class NavigateToAddMethod(val providers: List<SocialProvider>) : AccountSideEffect

    data class ShowMethodAdded(val provider: SocialProvider) : AccountSideEffect

    data class ShowMethodUnlinked(val method: LoginMethod) : AccountSideEffect
}
