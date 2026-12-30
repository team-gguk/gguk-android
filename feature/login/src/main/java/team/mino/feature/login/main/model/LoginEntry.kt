package team.mino.feature.login.main.model

import team.mino.core.common.ui.component.login.LoginSheetPurpose
import team.mino.core.navigation.activity.launcher.LOGIN_ENTRY_ADD_METHOD
import team.mino.core.navigation.activity.launcher.LOGIN_ENTRY_CREATE_ROOM
import team.mino.core.navigation.activity.launcher.LOGIN_ENTRY_LEGACY_ROOM
import team.mino.core.navigation.activity.launcher.LOGIN_ENTRY_MY_PAGE
import team.mino.core.navigation.activity.launcher.LOGIN_ENTRY_ONBOARDING
import team.mino.core.navigation.activity.launcher.LOGIN_ENTRY_START

/**
 * 로그인을 연 맥락.
 *
 * @property sheetPurpose 시트로 여는 맥락의 문구. `null`이면 전체 화면으로 연다.
 */
internal enum class LoginEntry(
    private val key: String,
    val sheetPurpose: LoginSheetPurpose? = null,
) {
    Start(LOGIN_ENTRY_START),
    LegacyRoom(LOGIN_ENTRY_LEGACY_ROOM),
    CreateRoom(LOGIN_ENTRY_CREATE_ROOM, LoginSheetPurpose.CreateRoom),
    MyPage(LOGIN_ENTRY_MY_PAGE, LoginSheetPurpose.SignInOrSignUp),
    Onboarding(LOGIN_ENTRY_ONBOARDING, LoginSheetPurpose.SignInOrSignUp),

    /** 회원이 지금 계정에 로그인 수단을 더한다. 로그인하지 않으며 세션도 바뀌지 않는다. */
    AddMethod(LOGIN_ENTRY_ADD_METHOD, LoginSheetPurpose.AddMethod),
    ;

    companion object {
        /** 모르는 값은 [Start]로 다룬다. */
        fun from(key: String?): LoginEntry = entries.find { it.key == key } ?: Start
    }
}
