package team.mino.feature.profile.main.vm

import team.mino.core.common.android.architecture.Intent
import team.mino.core.domain.model.ProfileAvatar

/**
 * 프로필 설정 화면에서 사용자가 일으키는 일.
 *
 * 비활성 상태의 버튼은 인텐트를 만들지 않는다 — 활성 여부는 화면이
 * [ProfileUiState.isSaveEnabled]·[ProfileUiState.isClearEnabled]로 판정한다.
 */
internal sealed interface ProfileIntent : Intent {
    data class NicknameChanged(
        val value: String,
    ) : ProfileIntent

    /** 아바타는 항상 단일 선택이라 이전 선택을 교체한다. */
    data class AvatarSelected(
        val avatar: ProfileAvatar,
    ) : ProfileIntent

    data object ClearClicked : ProfileIntent

    data object SaveClicked : ProfileIntent

    data object LoginClicked : ProfileIntent

    /** 상단 바의 버튼과 시스템 뒤로가기가 함께 보낸다. */
    data object BackClicked : ProfileIntent

    /** 취소 확인창에서 나가기를 골랐다. */
    data object LeaveConfirmed : ProfileIntent

    /** 취소 확인창에서 취소를 골랐거나, 창이 떠 있을 때 시스템 뒤로가기를 눌렀다. */
    data object LeaveDismissed : ProfileIntent
}
