package team.mino.feature.login

import kotlinx.serialization.Serializable
import team.mino.core.navigation.activity.launcher.LOGIN_ENTRY_START
import team.mino.core.navigation.screen.Route

/**
 * 이 feature의 유일한 화면.
 *
 * ViewModel은 두 인자를 프로퍼티 이름으로 읽는다. 이름을 바꾸면 `LoginViewModel`의 키도 바꾼다.
 *
 * @param entry `LOGIN_ENTRY_*` 중 하나.
 * @param hasInvite 초대로 들어왔는지.
 */
@Serializable
internal data class LoginMain(
    val entry: String = LOGIN_ENTRY_START,
    val hasInvite: Boolean = false,
) : Route
