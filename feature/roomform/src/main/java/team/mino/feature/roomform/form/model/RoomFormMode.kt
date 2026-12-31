package team.mino.feature.roomform.form.model

import androidx.compose.runtime.Immutable

/**
 * 폼을 연 맥락. 제목, 버튼, 상단, 확인창이 이 값으로 갈린다.
 *
 * [Edit]이면서 [isOnboarding]이면 온보딩에서 방금 만든 방을 친구 초대에서 되돌아와 다시 고치는 것이다.
 */
@Immutable
internal sealed interface RoomFormMode {
    val isOnboarding: Boolean

    data class Create(
        override val isOnboarding: Boolean,
    ) : RoomFormMode

    data class Edit(
        val roomId: String,
        override val isOnboarding: Boolean,
    ) : RoomFormMode
}
