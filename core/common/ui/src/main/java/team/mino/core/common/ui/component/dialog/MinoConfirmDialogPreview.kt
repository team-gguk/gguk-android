package team.mino.core.common.ui.component.dialog

import androidx.compose.runtime.Composable
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.util.preview.UiModePreviews

@UiModePreviews
@Composable
private fun MinoConfirmDialogPreview() {
    MinoAndroidAppTheme {
        MinoConfirmDialog(
            title = "방 정보를 저장하시겠어요?",
            message = "방 이름과 색은 나중에 바꿀 수 있어요",
            cancelLabel = "취소",
            confirmLabel = "저장하기",
            onConfirm = {},
            onDismiss = {},
        )
    }
}

@UiModePreviews
@Composable
private fun MinoConfirmDialogLoadingPreview() {
    MinoAndroidAppTheme {
        MinoConfirmDialog(
            title = "방 정보를 저장하시겠어요?",
            message = "방 이름과 색은 나중에 바꿀 수 있어요",
            cancelLabel = "취소",
            confirmLabel = "저장하기",
            onConfirm = {},
            onDismiss = {},
            confirmLoading = true,
        )
    }
}

@UiModePreviews
@Composable
private fun MinoConfirmDialogSingleButtonPreview() {
    MinoAndroidAppTheme {
        MinoConfirmDialog(
            title = "참여할 수 없는 초대예요",
            confirmLabel = "확인",
            onConfirm = {},
            onDismiss = {},
            dismissOnClickOutside = false,
        )
    }
}
