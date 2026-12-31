package team.mino.core.common.ui.component.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.core.designsystem.util.modifier.clickable.rippleSingleClickable
import team.mino.core.designsystem.util.modifier.surface.surface

/**
 * 제목과 버튼 하나 또는 둘이 있는 확인창.
 *
 * @param onDismiss 뒤로가기와 딤 탭.
 * @param message 제목 아래의 설명. `null`이면 제목만 둔다.
 * @param cancelLabel `null`이면 버튼을 [confirmLabel] 하나만 둔다.
 * @param onCancel 취소 버튼. 넘기지 않으면 [onDismiss]와 같다.
 * @param confirmLoading `true`면 확인 버튼의 글자 자리에 진행 표시를 그리고, 두 버튼과 [onDismiss]를 모두 막는다.
 * @param dismissOnClickOutside `false`면 딤을 눌러도 닫히지 않는다. 뒤로가기는 그대로 [onDismiss]다.
 */
@Composable
fun MinoConfirmDialog(
    title: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    cancelLabel: String? = null,
    onCancel: () -> Unit = onDismiss,
    confirmLoading: Boolean = false,
    dismissOnClickOutside: Boolean = true,
) {
    DialogFrame(
        onDismiss = { if (!confirmLoading) onDismiss() },
        modifier = modifier,
        dismissOnClickOutside = dismissOnClickOutside,
    ) {
        DialogTexts(title = title, message = message)
        Row(horizontalArrangement = Arrangement.spacedBy(ActionSpacing)) {
            if (cancelLabel != null) {
                DialogButton(
                    text = cancelLabel,
                    textStyle = MinoAndroidTheme.typography.body1NormalMedium,
                    containerColor = MinoAndroidTheme.colors.backgroundNormalAlternative,
                    // Figma의 Static/Black은 모드와 무관해 다크에서 배경에 묻힌다. 배경과 함께 반전되는 색을 쓴다.
                    contentColor = MinoAndroidTheme.colors.labelStrong,
                    onClick = onCancel,
                    modifier = Modifier.weight(1f),
                    enabled = !confirmLoading,
                )
            }
            DialogButton(
                text = confirmLabel,
                textStyle = MinoAndroidTheme.typography.body1NormalBold,
                containerColor = MinoAndroidTheme.colors.primaryNormal,
                // 위와 같은 이유로 Static/White 대신 쓴다.
                contentColor = MinoAndroidTheme.colors.inversePrimary,
                onClick = onConfirm,
                modifier = Modifier.weight(1f),
                enabled = !confirmLoading,
                loading = confirmLoading,
            )
        }
    }
}

@Composable
private fun DialogTexts(
    title: String,
    message: String?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TitleMessageSpacing),
    ) {
        Text(
            text = title,
            style = MinoAndroidTheme.typography.body1ReadingBold,
            color = MinoAndroidTheme.colors.labelNormal,
            textAlign = TextAlign.Center,
        )
        if (message != null) {
            Text(
                text = message,
                style = MinoAndroidTheme.typography.label2Regular,
                color = MinoAndroidTheme.colors.labelNeutral,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun DialogButton(
    text: String,
    textStyle: TextStyle,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    Box(
        modifier = modifier
            .heightIn(min = ActionMinHeight)
            .surface(shape = ActionShape, containerColor = containerColor)
            .then(if (loading) Modifier.progressSemantics() else Modifier)
            .rippleSingleClickable(enabled = enabled, role = Role.Button, onClick = onClick)
            // 확인창은 별도 창이라 앱이 고정한 글자 배율이 닿지 않는다. 가로 여백을 두면 큰 글자에서 긴 이름이 먼저 잘린다.
            .padding(vertical = ActionVerticalPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            // 글자를 빼지 않고 그리기만 건너뛰어 보조 수단이 버튼의 이름을 계속 읽게 한다.
            modifier = Modifier.drawWithContent { if (!loading) drawContent() },
            style = textStyle,
            color = contentColor,
            maxLines = 1,
        )
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier
                    .requiredSize(SpinnerSize)
                    // 진행 중임은 버튼이 글자와 함께 알린다. 여기서 또 알리면 초점이 둘로 갈린다.
                    .clearAndSetSemantics {},
                color = contentColor,
                strokeWidth = SpinnerStrokeWidth,
                trackColor = Color.Transparent,
                strokeCap = StrokeCap.Round,
            )
        }
    }
}

private val TitleMessageSpacing = 4.dp
private val ActionSpacing = 12.dp
private val ActionMinHeight = 44.dp

// Figma sm 변수 대응 — 토큰 미존재
private val ActionVerticalPadding = 8.dp

// Figma Radius 변수 대응 — 토큰 미존재
private val ActionShape = RoundedCornerShape(8.dp)

// 같은 글자 크기를 쓰는 MinoButton Large의 진행 표시와 같은 값이다.
private val SpinnerSize = 18.dp
private val SpinnerStrokeWidth = SpinnerSize * (3f / 28f)
