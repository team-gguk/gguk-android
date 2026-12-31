package team.mino.feature.profile.main.vm

import team.mino.core.common.android.architecture.UiState
import team.mino.core.domain.model.Profile
import team.mino.core.domain.model.ProfileAvatar
import team.mino.core.domain.model.toNormalizedNickname
import team.mino.feature.profile.main.model.ProfileEntryPoint

/**
 * 프로필 설정 화면의 상태.
 *
 * 저장이 어디로 나가는지는 담지 않는다 — 그 뒤가 로컬인지 원격인지가 이 타입에 흔적을 남기면
 * 저장 경로가 바뀔 때 화면까지 함께 흔들린다.
 *
 * 화면이 그리려고 계산하는 값(버튼 활성·오류 표시·뒤로가기)은 필드가 아니라 아래의
 * 파생 프로퍼티다. 같은 조건을 화면과 ViewModel이 각자 계산해 어긋나는 것을 막는다.
 *
 * @property avatar 고르지 않은 상태도 `null`이 아니라 [ProfileAvatar.Default]다. "고르지 않음"과
 *  "기본 아바타로 저장됨"은 같은 상태라 표현을 하나로 둔다.
 * @property isNicknameTouched 진입 직후에는 오류 문구가 뜨지 않아야 해서 둔다. 첫 입력에서 참이 되고
 *  `지우기`로 거짓으로 돌아간다.
 * @property savedProfile 바꾼 내용이 있는지 비교하는 기준. 마이페이지에서만 채우고, 저장된 값이 도착하기 전에는 `null`이다.
 * @property isSaving 저장에 성공한 뒤에도 참이다. 화면이 닫히는 동안 다시 저장되는 것을 막는다. 버튼의 활성에는
 *  관여하지 않는다. 금방 끝나는 저장에서 버튼이 비활성으로 바뀌었다 돌아오면 깜빡인다.
 * @property isSaveProgressVisible 저장이 길어질 때만 참이 된다.
 * @property isGuest 세션을 읽기 전에는 거짓이다. 회원에게 로그인 버튼이 잠깐 비치는 것을 막는다.
 * @property isLeaveDialogVisible 바꾼 내용을 버리고 나갈지 묻는 취소 확인창. 마이페이지에서만 열린다.
 */
internal data class ProfileUiState(
    val entryPoint: ProfileEntryPoint = ProfileEntryPoint.Onboarding,
    val nickname: String = "",
    val avatar: ProfileAvatar = ProfileAvatar.Default,
    val isNicknameValid: Boolean = false,
    val isNicknameTouched: Boolean = false,
    val savedProfile: Profile? = null,
    val isSaving: Boolean = false,
    val isSaveProgressVisible: Boolean = false,
    val isGuest: Boolean = false,
    val isLeaveDialogVisible: Boolean = false,
) : UiState {
    /** 입력이 비교 기준과 같은지. 기준이 없으면 아무것도 입력하지 않은 폼과 비교한다. */
    val isUnedited: Boolean
        get() =
            Profile(nickname = nickname.toNormalizedNickname(), avatar = avatar) ==
                (savedProfile ?: Profile(nickname = "", avatar = ProfileAvatar.Default))

    /** 저장된 값을 받지 못했으면 무엇이 바뀌었는지 알 수 없어 거짓이다. */
    val hasChanges: Boolean
        get() = savedProfile != null && !isUnedited

    /** 아바타는 선택 입력이라 온보딩은 닉네임만 유효하면 된다. 마이페이지는 바꾼 내용도 있어야 한다. */
    val isSaveEnabled: Boolean
        get() = isNicknameValid && (entryPoint == ProfileEntryPoint.Onboarding || hasChanges)

    /** 하나라도 입력돼 있으면 활성이다. 닉네임이 오류여도 한 번에 되돌릴 수 있어야 해서 유효한지는 보지 않는다. */
    val isClearEnabled: Boolean
        get() = nickname.isNotEmpty() || avatar != ProfileAvatar.Default

    /** 한 번도 입력하지 않은 닉네임은 무효여도 오류로 보이지 않는다. */
    val isNicknameErrorVisible: Boolean
        get() = isNicknameTouched && !isNicknameValid

    /** 뒤로갈 수 있는 진입점에서만 상단 바에 뒤로가기가 놓인다. 온보딩에서는 버튼 자리를 비운다. */
    val isBackEnabled: Boolean
        get() = entryPoint == ProfileEntryPoint.MyPage

    /** 온보딩 중인 비회원에게만 로그인 버튼을 보인다. */
    val isLoginVisible: Boolean
        get() = entryPoint == ProfileEntryPoint.Onboarding && isGuest
}
