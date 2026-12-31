package team.mino.core.common.ui.component.dialog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.core.designsystem.util.modifier.clickable.singleClickable
import team.mino.core.designsystem.util.modifier.surface.surface

/**
 * 화면 전체를 덮는 딤과 가운데의 카드. 자기 창에 그려 뒤의 화면이 반응하지 않는다.
 *
 * 제목과 버튼이 있는 확인창은 [MinoConfirmDialog]를 쓴다.
 *
 * @param onDismiss 뒤로가기와 딤 탭.
 * @param dismissOnClickOutside `false`면 딤을 눌러도 [onDismiss]를 부르지 않는다. 뒤로가기는 그대로 부른다.
 */
@Composable
fun DialogFrame(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dismissOnClickOutside: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        // 창이 기본으로 까는 스크림은 디자인의 딤 색을 낼 수 없어 끄고 직접 그린다.
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        LaunchedEffect(dialogWindow) { dialogWindow?.setDimAmount(0f) }

        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MinoAndroidTheme.colors.materialDimmer)
                    .singleClickable(enabled = dismissOnClickOutside, onClick = onDismiss),
            )
            Column(
                modifier = Modifier
                    .width(ContainerWidth)
                    .surface(
                        shape = ContainerShape,
                        containerColor = MinoAndroidTheme.colors.backgroundNormalNormal,
                        borderColor = MinoAndroidTheme.colors.lineNormalAlternative,
                        borderWidth = ContainerBorderWidth,
                    )
                    // 카드가 히트 테스트에 잡혀야 그 위의 탭이 뒤의 딤으로 내려가지 않는다.
                    .pointerInput(Unit) {}
                    .padding(
                        start = ContainerHorizontalPadding,
                        end = ContainerHorizontalPadding,
                        top = ContainerTopPadding,
                        bottom = ContainerBottomPadding,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(ContentSpacing),
                content = content,
            )
        }
    }
}

private val ContainerWidth = 300.dp

// Figma Radius 변수 대응 — 토큰 미존재
private val ContainerShape = RoundedCornerShape(12.dp)
private val ContainerBorderWidth = 1.dp
private val ContainerHorizontalPadding = 24.dp
private val ContainerTopPadding = 24.dp
private val ContainerBottomPadding = 20.dp
private val ContentSpacing = 28.dp
