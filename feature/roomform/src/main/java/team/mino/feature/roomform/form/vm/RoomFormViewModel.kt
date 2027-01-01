package team.mino.feature.roomform.form.vm

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import team.mino.core.common.android.architecture.MviContainer
import team.mino.core.common.android.architecture.mviContainer
import team.mino.feature.roomform.RoomForm
import team.mino.feature.roomform.form.model.RoomFormMode
import javax.inject.Inject

@HiltViewModel
internal class RoomFormViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
    ) :
    ViewModel(),
        MviContainer<RoomFormUiState, RoomFormSideEffect> by mviContainer(
            RoomFormUiState(mode = savedStateHandle.toMode()),
        )

// `toRoute()`는 Bundle을 거쳐 JVM 테스트에서 값을 넣을 수 없어 라우트의 프로퍼티 이름으로 읽는다.
private fun SavedStateHandle.toMode(): RoomFormMode {
    val roomId = get<String>(RoomForm::roomId.name)
    val isOnboarding = get<Boolean>(RoomForm::isOnboarding.name) ?: false
    return if (roomId == null) {
        RoomFormMode.Create(isOnboarding = isOnboarding)
    } else {
        RoomFormMode.Edit(roomId = roomId, isOnboarding = isOnboarding)
    }
}
