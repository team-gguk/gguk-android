package team.mino.feature.roomform.form.vm

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import team.mino.core.common.android.architecture.MviContainer
import team.mino.core.common.android.architecture.mviContainer
import team.mino.core.common.android.extension.launchSafely
import team.mino.core.domain.repository.RoomRepository
import team.mino.core.domain.usecase.ValidateRoomDescriptionUseCase
import team.mino.core.domain.usecase.ValidateRoomNameUseCase
import team.mino.core.errorhandling.DomainErrorEmitter
import team.mino.core.errorhandling.domainErrorEmitter
import team.mino.core.errorhandling.onDomainFailure
import team.mino.core.errorhandling.runCatchingDomain
import team.mino.feature.roomform.RoomForm
import team.mino.feature.roomform.form.model.RoomFormDialog
import team.mino.feature.roomform.form.model.RoomFormMode
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

@HiltViewModel
internal class RoomFormViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val validateRoomName: ValidateRoomNameUseCase,
        private val validateRoomDescription: ValidateRoomDescriptionUseCase,
        private val roomRepository: RoomRepository,
    ) :
    ViewModel(),
        MviContainer<RoomFormUiState, RoomFormSideEffect> by mviContainer(
            RoomFormUiState(mode = savedStateHandle.toMode()),
        ),
        DomainErrorEmitter by domainErrorEmitter() {
        init {
            loadRoom()
        }

        fun processIntent(intent: RoomFormIntent) {
            if (state.value.isSubmitting) return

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

                RoomFormIntent.SubmitClicked -> submit()
                RoomFormIntent.SaveConfirmed -> createRoom()
                RoomFormIntent.DialogDismissed -> closeDialog()
                RoomFormIntent.ExitConfirmed -> finish(RoomFormOutcome.Cancelled)
                RoomFormIntent.BackClicked -> goBack()
                RoomFormIntent.SkipClicked -> finish(RoomFormOutcome.Skipped)
                RoomFormIntent.RetryLoadClicked -> if (state.value.loadError != null) loadRoom()
            }
        }

        private fun loadRoom() {
            val mode = state.value.mode as? RoomFormMode.Edit ?: return

            updateState { copy(isLoading = true, loadError = null) }
            launchSafely {
                runCatchingDomain { roomRepository.getRoom(mode.roomId) }
                    .onSuccess { room ->
                        val loaded =
                            RoomFormValues(name = room.name, description = room.description, color = room.color)
                        updateState {
                            copy(
                                values = loaded,
                                initial = loaded,
                                nameValidation = validateRoomName(loaded.name),
                                descriptionValidation = validateRoomDescription(loaded.description),
                                isLoading = false,
                            )
                        }
                    }.onDomainFailure { error -> updateState { copy(isLoading = false, loadError = error) } }
            }
        }

        private fun submit() {
            val current = state.value
            if (!current.isSubmitEnabled) return

            when (val mode = current.mode) {
                is RoomFormMode.Create -> updateState { copy(dialog = RoomFormDialog.Save) }

                is RoomFormMode.Edit ->
                    if (current.isChanged) {
                        updateRoom(mode.roomId)
                    } else {
                        finish(RoomFormOutcome.Updated(mode.roomId))
                    }
            }
        }

        /** 확인창, 온보딩, 바뀐 내용의 순서로 본다. 순서를 바꾸면 온보딩의 저장 확인창에서 앱이 내려간다. */
        private fun goBack() {
            val current = state.value
            when {
                current.dialog != null -> closeDialog()
                current.mode.isOnboarding -> launchSafely { postSideEffect(RoomFormSideEffect.MoveToBackground) }
                current.needsExitConfirm -> updateState { copy(dialog = mode.exitDialog) }
                else -> finish(RoomFormOutcome.Cancelled)
            }
        }

        private fun closeDialog() = updateState { copy(dialog = null) }

        private fun finish(outcome: RoomFormOutcome) {
            launchSafely { postSideEffect(RoomFormSideEffect.Finish(outcome)) }
        }

        private fun createRoom() {
            if (state.value.dialog != RoomFormDialog.Save) return

            val draft = state.value.values.toDraft()
            request { RoomFormOutcome.Created(roomRepository.createRoom(draft).id) }
        }

        private fun updateRoom(roomId: String) {
            val draft = state.value.values.toDraft()
            request { RoomFormOutcome.Updated(roomRepository.updateRoom(roomId, draft).id) }
        }

        /** 성공하면 처리 중인 채로 끝낸다. 폼이 닫히는 사이에 한 번 더 보내지 않게 한다. */
        private fun request(block: suspend () -> RoomFormOutcome) {
            updateState { copy(isSubmitting = true) }
            launchSafely {
                val progress =
                    launch {
                        delay(PROGRESS_DELAY)
                        updateState { copy(isProgressVisible = true) }
                    }
                try {
                    runCatchingDomain { block() }
                        .onSuccess { outcome -> postSideEffect(RoomFormSideEffect.Finish(outcome)) }
                        .onDomainFailure { error ->
                            unblock()
                            emitDomainError(error)
                        }
                } catch (error: Throwable) {
                    // 막은 채로 두면 사용자가 폼을 벗어날 수 없다. 풀기만 하고 안내와 기록은 공통 통로에 맡긴다.
                    unblock()
                    throw error
                } finally {
                    progress.cancel()
                }
            }
        }

        private fun unblock() = updateState { copy(isSubmitting = false, isProgressVisible = false, dialog = null) }

        private companion object {
            val PROGRESS_DELAY = 1.seconds
        }
    }

private val RoomFormMode.exitDialog: RoomFormDialog
    get() =
        when (this) {
            is RoomFormMode.Create -> RoomFormDialog.ExitCreate
            is RoomFormMode.Edit -> RoomFormDialog.ExitEdit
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
