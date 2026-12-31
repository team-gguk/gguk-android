package team.mino.feature.roomform.form.vm

import team.mino.core.common.android.architecture.Intent
import team.mino.core.domain.model.RoomColor

internal sealed interface RoomFormIntent : Intent {
    data class NameChanged(
        val value: String,
    ) : RoomFormIntent

    data class DescriptionChanged(
        val value: String,
    ) : RoomFormIntent

    data class ColorSelected(
        val color: RoomColor,
    ) : RoomFormIntent

    data object SubmitClicked : RoomFormIntent

    data object SaveConfirmed : RoomFormIntent

    /** 확인창의 [취소]와 바깥 누르기, 뒤로가기가 모두 이것이다. */
    data object DialogDismissed : RoomFormIntent

    data object ExitConfirmed : RoomFormIntent

    /** 화면의 뒤로가기와 시스템 뒤로가기. 무엇을 할지는 ViewModel이 정한다. */
    data object BackClicked : RoomFormIntent

    data object SkipClicked : RoomFormIntent

    data object RetryLoadClicked : RoomFormIntent
}
