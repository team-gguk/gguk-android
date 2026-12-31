package team.mino.feature.roomform.form.screen

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import team.mino.core.designsystem.component.topnavigation.MinoTopNavigation
import team.mino.feature.roomform.R
import team.mino.feature.roomform.form.model.RoomFormMode
import team.mino.feature.roomform.form.vm.RoomFormUiState

@Composable
internal fun RoomFormScreen(
    state: RoomFormUiState,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        MinoTopNavigation(title = stringResource(state.mode.titleRes))
    }
}

@get:StringRes
private val RoomFormMode.titleRes: Int
    get() =
        when (this) {
            is RoomFormMode.Create -> R.string.roomform_title_create
            is RoomFormMode.Edit -> R.string.roomform_title_edit
        }
