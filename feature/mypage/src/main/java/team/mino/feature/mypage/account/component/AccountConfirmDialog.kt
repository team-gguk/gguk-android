package team.mino.feature.mypage.account.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.core.designsystem.util.modifier.clickable.rippleSingleClickable
import team.mino.core.designsystem.util.modifier.clickable.singleClickable
import team.mino.core.designsystem.util.modifier.surface.surface
import team.mino.feature.mypage.R

/**
 * 계정 정보 화면의 확인 대화상자.
 *
 * @param onDismiss 취소 버튼, 뒤로가기, 딤 탭.
 * @param enabled 버튼의 눌림을 받을지. 꺼도 모양은 바뀌지 않는다.
 * @param isLoading 확인 버튼의 글자 자리에 진행 표시를 그린다.
 */
@Composable
internal fun AccountConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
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
                    .singleClickable(onClick = onDismiss),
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
                verticalArrangement = Arrangement.spacedBy(ContentSpacing),
            ) {
                DialogTexts(title = title, message = message)
                Row(horizontalArrangement = Arrangement.spacedBy(ActionSpacing)) {
                    DialogButton(
                        text = stringResource(R.string.mypage_account_cancel),
                        textStyle = MinoAndroidTheme.typography.body1NormalMedium,
                        containerColor = MinoAndroidTheme.colors.backgroundNormalAlternative,
                        // Figma의 Static/Black은 모드와 무관해 다크에서 배경에 묻힌다. 배경과 함께 반전되는 색을 쓴다.
                        contentColor = MinoAndroidTheme.colors.labelStrong,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        enabled = enabled,
                    )
                    DialogButton(
                        text = confirmLabel,
                        textStyle = MinoAndroidTheme.typography.body1NormalBold,
                        containerColor = MinoAndroidTheme.colors.primaryNormal,
                        // 위와 같은 이유로 Static/White 대신 쓴다.
                        contentColor = MinoAndroidTheme.colors.inversePrimary,
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f),
                        enabled = enabled,
                        isLoading = isLoading,
                    )
                }
            }
        }
    }
}

@Composable
private fun DialogTexts(
    title: String,
    message: String,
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
        Text(
            text = message,
            style = MinoAndroidTheme.typography.label2Regular,
            color = MinoAndroidTheme.colors.labelNeutral,
            textAlign = TextAlign.Center,
        )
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
    isLoading: Boolean = false,
) {
    Box(
        modifier = modifier
            .height(ActionHeight)
            .surface(shape = ActionShape, containerColor = containerColor)
            .rippleSingleClickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = textStyle,
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.alpha(if (isLoading) 0f else 1f),
        )
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(SpinnerSize),
                color = contentColor,
                strokeWidth = SpinnerStrokeWidth,
                trackColor = Color.Transparent,
                strokeCap = StrokeCap.Round,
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
private val TitleMessageSpacing = 4.dp
private val ActionSpacing = 12.dp
private val ActionHeight = 44.dp
private val ActionShape = RoundedCornerShape(8.dp)
private val SpinnerSize = 18.dp
private val SpinnerStrokeWidth = 1.93.dp
