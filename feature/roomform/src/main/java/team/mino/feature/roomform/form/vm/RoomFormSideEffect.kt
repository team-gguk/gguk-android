package team.mino.feature.roomform.form.vm

import team.mino.core.common.android.architecture.SideEffect

internal sealed interface RoomFormSideEffect : SideEffect {
    data class Finish(
        val outcome: RoomFormOutcome,
    ) : RoomFormSideEffect

    /** 폼을 닫지 않고 앱을 백그라운드로 보낸다. */
    data object MoveToBackground : RoomFormSideEffect
}

/** 폼이 끝난 이유. 이 폼을 연 화면이 받을 결과로는 `RoomFormActivity`가 옮긴다. */
internal sealed interface RoomFormOutcome {
    data class Created(
        val roomId: String,
    ) : RoomFormOutcome

    data class Updated(
        val roomId: String,
    ) : RoomFormOutcome

    /** 온보딩에서 방을 만들지 않고 건너뛰었다. */
    data object Skipped : RoomFormOutcome

    data object Cancelled : RoomFormOutcome
}
