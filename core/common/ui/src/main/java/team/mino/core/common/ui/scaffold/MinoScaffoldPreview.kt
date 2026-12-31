package team.mino.core.common.ui.scaffold

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.core.designsystem.util.preview.UiModePreviews

/** 하단 고정 영역이 있는 화면의 두 줄 스낵바. 영역 위에 떴다가 3초 뒤 사라진다. */
@UiModePreviews
@Composable
private fun MinoScaffoldAnchoredSnackbarPreview() {
    SnackbarPreviewContent(
        visuals = MinoSnackbarVisuals(
            message = "방을 만들지 못했어요",
            description = "인터넷 연결을 확인해 주세요",
            icon = MinoSnackbarIcon.Error,
        ),
        hasAnchor = true,
    )
}

/** 하단 고정 영역이 없는 화면. 스낵바가 스크린 하단을 기준으로 뜬다. */
@UiModePreviews
@Composable
private fun MinoScaffoldSnackbarPreview() {
    SnackbarPreviewContent(
        visuals = MinoSnackbarVisuals(message = "공동방이 생성되었어요"),
        hasAnchor = false,
    )
}

@Composable
private fun SnackbarPreviewContent(
    visuals: SnackbarVisuals,
    hasAnchor: Boolean,
    modifier: Modifier = Modifier,
) {
    MinoAndroidAppTheme {
        MinoScaffold(modifier = modifier) { innerPadding ->
            val hostState = LocalSnackbarHostState.current
            LaunchedEffect(Unit) { hostState.showSnackbar(visuals) }
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (hasAnchor) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(88.dp)
                            .snackbarAnchor()
                            .background(MinoAndroidTheme.colors.primaryNormal),
                    )
                }
            }
        }
    }
}
