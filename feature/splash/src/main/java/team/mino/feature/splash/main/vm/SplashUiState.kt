package team.mino.feature.splash.main.vm

import team.mino.core.common.android.architecture.UiState

/**
 * 브랜드 화면은 항상 노출되므로 상태로 두지 않고, 토스트·전환은 상태가 아니라 [SplashSideEffect]다.
 */
internal data class SplashUiState(
    val isSpinnerVisible: Boolean = false,
    /** 회원 여부. 실제 로그인이 붙기 전까지는 소셜 버튼을 누르면 참이 되는 mock이다(#320). */
    val isMember: Boolean = false,
    /** 초대 링크로 들어온 비회원에게 공동방 참여 로그인 시트가 떠 있는지. */
    val isLoginSheetVisible: Boolean = false,
) : UiState
