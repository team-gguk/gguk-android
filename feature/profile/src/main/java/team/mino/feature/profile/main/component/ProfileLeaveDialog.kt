package team.mino.feature.profile.main.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import team.mino.core.common.ui.component.dialog.MinoConfirmDialog
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.util.preview.UiModePreviews
import team.mino.feature.profile.R

/**
 * 프로필을 고친 뒤 나가려 할 때 뜨는 취소 확인창.
 *
 * @param onConfirm 나가기 버튼.
 * @param onDismiss 취소 버튼, 시스템 뒤로가기, 딤 탭.
 */
@Composable
internal fun ProfileLeaveDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MinoConfirmDialog(
        title = stringResource(R.string.profile_leave_dialog_title),
        message = stringResource(R.string.profile_leave_dialog_message),
        cancelLabel = stringResource(R.string.profile_leave_dialog_cancel),
        confirmLabel = stringResource(R.string.profile_leave_dialog_confirm),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        modifier = modifier,
    )
}

@UiModePreviews
@Composable
private fun ProfileLeaveDialogPreview() {
    MinoAndroidAppTheme {
        ProfileLeaveDialog(onConfirm = {}, onDismiss = {})
    }
}
