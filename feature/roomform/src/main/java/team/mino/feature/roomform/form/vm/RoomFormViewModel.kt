package team.mino.feature.roomform.form.vm

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import team.mino.core.common.android.architecture.MviContainer
import team.mino.core.common.android.architecture.mviContainer
import team.mino.core.domain.usecase.ValidateRoomDescriptionUseCase
import team.mino.core.domain.usecase.ValidateRoomNameUseCase
import team.mino.feature.roomform.RoomForm
import team.mino.feature.roomform.form.model.RoomFormMode
import javax.inject.Inject

@HiltViewModel
internal class RoomFormViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val validateRoomName: ValidateRoomNameUseCase,
        private val validateRoomDescription: ValidateRoomDescriptionUseCase,
    ) :
    ViewModel(),
        MviContainer<RoomFormUiState, RoomFormSideEffect> by mviContainer(
            RoomFormUiState(mode = savedStateHandle.toMode()),
        ) {
        fun processIntent(intent: RoomFormIntent) {
            when (intent) {
                is RoomFormIntent.NameChanged ->
                    updateState {
                        copy(
                            values = values.copy(name = intent.value),
                            nameValidation = validateRoomName(intent.value),
                        )
                    }

                is RoomFormIntent.DescriptionChanged ->
                    updateState {
                        copy(
                            values = values.copy(description = intent.value),
                            descriptionValidation = validateRoomDescription(intent.value),
                        )
                    }

                is RoomFormIntent.ColorSelected -> updateState { copy(values = values.copy(color = intent.color)) }

                // 저장과 나가기는 다음 작업이 잇는다(breakdown T115, T119~T123).
                RoomFormIntent.SubmitClicked,
                RoomFormIntent.SaveConfirmed,
                RoomFormIntent.DialogDismissed,
                RoomFormIntent.ExitConfirmed,
                RoomFormIntent.BackClicked,
                RoomFormIntent.SkipClicked,
                RoomFormIntent.RetryLoadClicked,
                -> Unit
            }
        }
    }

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
