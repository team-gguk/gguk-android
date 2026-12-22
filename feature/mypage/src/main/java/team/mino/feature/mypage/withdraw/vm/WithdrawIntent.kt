package team.mino.feature.mypage.withdraw.vm

import team.mino.core.common.android.architecture.Intent

internal sealed interface WithdrawIntent : Intent {
    data object OnBackClick : WithdrawIntent

    data object OnAgreementClick : WithdrawIntent

    data object OnWithdrawClick : WithdrawIntent
}
