package team.mino.feature.mypage.main.vm

import team.mino.core.common.android.architecture.UiState
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.domain.model.PermissionType
import team.mino.core.domain.model.ProfileAvatar

data class MyPageUiState(
    val nickname: String = "",
    val avatar: ProfileAvatar? = null,
    val isNotificationSwitchOn: Boolean = false,
    val isLocationSwitchOn: Boolean = false,
    val permissionSettingsDialogTarget: PermissionType? = null,
    val isMember: Boolean = false,
    // 계정 정보 화면(mock)에 넘길 값. 이 화면에서 로그인했을 때만 실제 수단이고, 그 전에는 기본값이다(#321).
    val loginProvider: SocialProvider = SocialProvider.Kakao,
) : UiState
