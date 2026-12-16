package team.mino.feature.onboarding.login.vm

import team.mino.core.common.android.architecture.UiState

/**
 * 온보딩 첫 로그인 화면의 상태.
 *
 * @property isMember 회원 여부. 실제 로그인이 붙기 전까지는 소셜 버튼을 누르면 참이 되는 mock이다(#320).
 *  다른 화면의 ViewModel도 같은 이름·의미로 둬 실제 연동 때 한 번에 교체한다.
 */
internal data class LoginUiState(
    val isMember: Boolean = false,
) : UiState
