package team.mino.feature.mypage.withdraw.vm

import team.mino.core.common.android.architecture.UiState

internal data class WithdrawUiState(
    val isAgreed: Boolean = false,
    val isWithdrawing: Boolean = false,
    val isProgressVisible: Boolean = false,
) : UiState
