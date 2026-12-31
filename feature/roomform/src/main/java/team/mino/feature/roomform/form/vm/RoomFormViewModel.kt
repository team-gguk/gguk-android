package team.mino.feature.roomform.form.vm

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.navigation.toRoute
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
            RoomFormUiState(mode = savedStateHandle.toRoute<RoomForm>().toMode()),
        )

private fun RoomForm.toMode(): RoomFormMode =
    if (roomId == null) {
        RoomFormMode.Create(isOnboarding = isOnboarding)
    } else {
        RoomFormMode.Edit(roomId = roomId, isOnboarding = isOnboarding)
    }
