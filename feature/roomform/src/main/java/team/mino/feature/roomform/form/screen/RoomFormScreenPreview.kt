package team.mino.feature.roomform.form.screen

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import team.mino.core.common.ui.scaffold.MinoScaffold
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.util.preview.UiModePreviews
import team.mino.core.domain.model.RoomColor
import team.mino.core.domain.model.RoomDescriptionValidation
import team.mino.core.domain.model.RoomNameValidation
import team.mino.core.errorhandling.MinoDomainException
import team.mino.feature.roomform.form.model.RoomFormDialog
import team.mino.feature.roomform.form.model.RoomFormMode
import team.mino.feature.roomform.form.vm.RoomFormUiState
import team.mino.feature.roomform.form.vm.RoomFormValues

@UiModePreviews
@Composable
private fun RoomFormScreenInitialPreview() {
    RoomFormScreenPreviewContainer(RoomFormUiState(mode = CreateMode))
}

@UiModePreviews
@Composable
private fun RoomFormScreenFilledPreview() {
    RoomFormScreenPreviewContainer(FilledState)
}

@UiModePreviews
@Composable
private fun RoomFormScreenNameErrorPreview() {
    RoomFormScreenPreviewContainer(
        FilledState.copy(
            values = FilledState.values.copy(name = "민호야 잘하자^^"),
            nameValidation = RoomNameValidation.Invalid,
        ),
    )
}

@UiModePreviews
@Composable
private fun RoomFormScreenDescriptionErrorPreview() {
    RoomFormScreenPreviewContainer(
        FilledState.copy(
            values = FilledState.values.copy(description = "팀 회식 장소와 주말에 가 볼 만한 카페를 모아 두는 방"),
            descriptionValidation = RoomDescriptionValidation.TooLong,
        ),
    )
}

@UiModePreviews
@Composable
private fun RoomFormScreenSaveDialogPreview() {
    RoomFormScreenPreviewContainer(FilledState.copy(dialog = RoomFormDialog.Save))
}

@UiModePreviews
@Composable
private fun RoomFormScreenCreatingPreview() {
    RoomFormScreenPreviewContainer(
        FilledState.copy(dialog = RoomFormDialog.Save, isSubmitting = true, isProgressVisible = true),
    )
}

@UiModePreviews
@Composable
private fun RoomFormScreenEditPreview() {
    RoomFormScreenPreviewContainer(EditState)
}

@UiModePreviews
@Composable
private fun RoomFormScreenUpdatingPreview() {
    RoomFormScreenPreviewContainer(
        EditState.copy(
            values = EditState.values.copy(name = "민호야 더 잘하자"),
            isSubmitting = true,
            isProgressVisible = true,
        ),
    )
}

@UiModePreviews
@Composable
private fun RoomFormScreenLoadingPreview() {
    RoomFormScreenPreviewContainer(RoomFormUiState(mode = EditMode))
}

@UiModePreviews
@Composable
private fun RoomFormScreenLoadErrorPreview() {
    RoomFormScreenPreviewContainer(
        RoomFormUiState(mode = EditMode, isLoading = false, loadError = MinoDomainException.Http(500, Throwable())),
    )
}

@UiModePreviews
@Composable
private fun RoomFormScreenLoadNetworkErrorPreview() {
    RoomFormScreenPreviewContainer(
        RoomFormUiState(mode = EditMode, isLoading = false, loadError = MinoDomainException.Network(Throwable())),
    )
}

@Composable
private fun RoomFormScreenPreviewContainer(
    state: RoomFormUiState,
    modifier: Modifier = Modifier,
) {
    MinoAndroidAppTheme {
        MinoScaffold(modifier = modifier) { innerPadding ->
            RoomFormScreen(
                state = state,
                descriptionState = rememberTextFieldState(state.values.description),
                onIntent = {},
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}

private val CreateMode = RoomFormMode.Create(isOnboarding = false)

private val EditMode = RoomFormMode.Edit(roomId = "room-1", isOnboarding = false)

private val FilledState =
    RoomFormUiState(
        mode = CreateMode,
        values = RoomFormValues(name = "민호야 잘하자", description = "팀 회식 장소 모음", color = RoomColor.CYAN),
        nameValidation = RoomNameValidation.Valid,
    )

private val EditState = FilledState.copy(mode = EditMode, initial = FilledState.values)
