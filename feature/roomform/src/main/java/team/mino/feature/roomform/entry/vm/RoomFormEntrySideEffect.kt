package team.mino.feature.roomform.entry.vm

import team.mino.core.common.android.architecture.SideEffect
import team.mino.feature.roomform.form.vm.RoomFormOutcome

internal sealed interface RoomFormEntrySideEffect : SideEffect {
    data object OpenLogin : RoomFormEntrySideEffect

    /** 폼을 열지 않고 끝낸다. */
    data class Finish(
        val outcome: RoomFormOutcome,
    ) : RoomFormEntrySideEffect
}
