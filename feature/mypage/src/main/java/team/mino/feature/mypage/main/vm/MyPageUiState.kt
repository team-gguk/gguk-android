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
    // 회원 여부와 로그인 수단은 실제 로그인이 붙기 전까지의 mock이다(#321).
    val isMember: Boolean = false,
    val loginProvider: SocialProvider = SocialProvider.Kakao,
    val isLoginSheetVisible: Boolean = false,
) : UiState
