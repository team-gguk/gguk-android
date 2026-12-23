package team.mino.feature.mypage.account.vm

import team.mino.core.common.android.architecture.SideEffect

internal sealed interface AccountSideEffect : SideEffect {
    data object NavigateBack : AccountSideEffect

    data object SignOut : AccountSideEffect

    data object NavigateToWithdraw : AccountSideEffect
}
