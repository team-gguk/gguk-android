package team.mino.feature.roomform

import kotlinx.serialization.Serializable
import team.mino.core.navigation.screen.Route

/**
 * 공동방 폼.
 *
 * @param roomId 편집할 방. `null`이면 새로 만든다.
 * @param isOnboarding 온보딩에서 열었는지.
 */
@Serializable
internal data class RoomForm(
    val roomId: String?,
    val isOnboarding: Boolean,
) : Route
