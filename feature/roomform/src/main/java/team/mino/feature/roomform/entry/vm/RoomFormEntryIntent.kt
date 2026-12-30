package team.mino.feature.roomform.entry.vm

import team.mino.core.common.android.architecture.Intent
import team.mino.feature.roomform.entry.model.LoginNotice

internal sealed interface RoomFormEntryIntent : Intent {
    /** 로그인 시트를 열었다. 이제부터는 결과를 기다린다. */
    data object LoginOpened : RoomFormEntryIntent

    /** @property notice 알릴 로그인이 없으면 `null`이다. */
    data class LoggedIn(
        val notice: LoginNotice?,
    ) : RoomFormEntryIntent

    data object LoginCanceled : RoomFormEntryIntent
}
