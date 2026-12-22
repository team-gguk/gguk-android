package team.mino.feature.mypage.withdraw.vm

import team.mino.core.common.android.architecture.SideEffect

internal sealed interface WithdrawSideEffect : SideEffect {
    data object NavigateBack : WithdrawSideEffect

    data object Withdraw : WithdrawSideEffect
}
