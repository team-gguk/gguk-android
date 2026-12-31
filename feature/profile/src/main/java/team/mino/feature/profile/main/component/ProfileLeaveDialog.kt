package team.mino.feature.profile.main.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.core.designsystem.util.modifier.clickable.rippleSingleClickable
import team.mino.core.designsystem.util.modifier.clickable.singleClickable
import team.mino.core.designsystem.util.modifier.surface.surface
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
                    .padding(ContainerPadding),
                verticalArrangement = Arrangement.spacedBy(ContentSpacing),
            ) {
                DialogTexts()
                Row(horizontalArrangement = Arrangement.spacedBy(ActionSpacing)) {
                    DialogButton(
                        text = stringResource(R.string.profile_leave_dialog_cancel),
                        textStyle = MinoAndroidTheme.typography.body1NormalMedium,
                        containerColor = MinoAndroidTheme.colors.backgroundNormalAlternative,
                        // Figma의 Static/Black은 모드와 무관해 다크에서 배경에 묻힌다. 배경과 함께 반전되는 색을 쓴다.
                        contentColor = MinoAndroidTheme.colors.labelStrong,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                    DialogButton(
                        text = stringResource(R.string.profile_leave_dialog_confirm),
                        textStyle = MinoAndroidTheme.typography.body1NormalBold,
                        containerColor = MinoAndroidTheme.colors.primaryNormal,
                        // 위와 같은 이유로 Static/White 대신 쓴다.
                        contentColor = MinoAndroidTheme.colors.inversePrimary,
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DialogTexts(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TitleMessageSpacing),
    ) {
        Text(
            text = stringResource(R.string.profile_leave_dialog_title),
            style = MinoAndroidTheme.typography.body1ReadingBold,
            color = MinoAndroidTheme.colors.labelNormal,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.profile_leave_dialog_message),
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
) {
    Box(
        modifier = modifier
            .heightIn(min = ActionMinHeight)
            .surface(shape = ActionShape, containerColor = containerColor)
            .rippleSingleClickable(role = Role.Button, onClick = onClick)
            .padding(ActionPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = textStyle,
            color = contentColor,
            maxLines = 1,
        )
    }
}

private val ContainerWidth = 300.dp

// Figma Radius 변수 대응 — 토큰 미존재
private val ContainerShape = RoundedCornerShape(12.dp)
private val ContainerBorderWidth = 1.dp

// Figma lg·base lg 변수 대응 — 토큰 미존재
private val ContainerPadding = PaddingValues(start = 24.dp, top = 24.dp, end = 24.dp, bottom = 20.dp)

// Figma xl 변수 대응 — 토큰 미존재
private val ContentSpacing = 28.dp

// Figma xs 변수 대응 — 토큰 미존재
private val TitleMessageSpacing = 4.dp

// Figma md 변수 대응 — 토큰 미존재
private val ActionSpacing = 12.dp
private val ActionMinHeight = 44.dp
private val ActionShape = RoundedCornerShape(8.dp)

// Figma base·sm 변수 대응 — 토큰 미존재
private val ActionPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)

@UiModePreviews
@Composable
private fun ProfileLeaveDialogPreview() {
    MinoAndroidAppTheme {
        ProfileLeaveDialog(onConfirm = {}, onDismiss = {})
    }
}
