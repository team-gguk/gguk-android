package team.mino.feature.login.main.component

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import team.mino.core.errorhandling.MinoDomainException
import team.mino.feature.login.R
import team.mino.feature.login.main.vm.LoginIntent
import team.mino.feature.login.main.vm.LoginUiState

/** 로그인 화면이나 시트 위에 뜨는 대화상자와 기록 이전 표시. 상태에 따라 하나만 그린다. */
@Composable
internal fun LoginDialog(
    state: LoginUiState,
    onIntent: (LoginIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        state.isMigrating -> MigratingDialog(modifier = modifier)

        state.profileCheckError != null ->
            // 이미 회원이라 로그인 화면으로 돌아갈 수 없다. 다시 확인하는 길만 둔다.
            ConfirmDialog(
                title = stringResource(R.string.login_profile_check_error_title),
                message = stringResource(retryMessageResOf(state.profileCheckError)),
                confirmLabel = stringResource(R.string.login_retry),
                onConfirm = { onIntent(LoginIntent.ProfileCheckRetryClicked) },
                onDismiss = {},
                modifier = modifier,
            )

        state.isMigrationFailed ->
            ConfirmDialog(
                title = stringResource(R.string.login_migration_error_title),
                message = stringResource(R.string.login_migration_error_message),
                cancelLabel = stringResource(R.string.login_migration_error_later),
                onCancel = { onIntent(LoginIntent.MigrationErrorDismissed) },
                confirmLabel = stringResource(R.string.login_retry),
                onConfirm = { onIntent(LoginIntent.MigrationRetryClicked) },
                onDismiss = { onIntent(LoginIntent.MigrationErrorDismissed) },
                modifier = modifier,
            )

        state.browseError != null ->
            ConfirmDialog(
                title = stringResource(R.string.login_browse_error_title),
                message = stringResource(retryMessageResOf(state.browseError)),
                cancelLabel = stringResource(R.string.login_browse_error_close),
                onCancel = { onIntent(LoginIntent.BrowseErrorDismissed) },
                confirmLabel = stringResource(R.string.login_retry),
                onConfirm = { onIntent(LoginIntent.BrowseClicked) },
                onDismiss = { onIntent(LoginIntent.BrowseErrorDismissed) },
                modifier = modifier,
            )

        state.isInviteConfirmVisible ->
            ConfirmDialog(
                title = stringResource(R.string.login_invite_confirm_title),
                cancelLabel = stringResource(R.string.login_invite_confirm_browse),
                onCancel = { onIntent(LoginIntent.InviteBrowseConfirmed) },
                confirmLabel = stringResource(R.string.login_invite_confirm_login),
                onConfirm = { onIntent(LoginIntent.InviteConfirmDismissed) },
                onDismiss = { onIntent(LoginIntent.InviteConfirmDismissed) },
                modifier = modifier,
            )
    }
}

/** 실패는 연결 문제와 그 밖의 두 갈래로만 안내한다. */
@StringRes
private fun retryMessageResOf(error: MinoDomainException): Int =
    when (error) {
        is MinoDomainException.Network -> R.string.login_error_network
        is MinoDomainException.Http, is MinoDomainException.Auth -> R.string.login_error_temporary
    }

@Composable
private fun MigratingDialog(modifier: Modifier = Modifier) {
    DialogFrame(onDismiss = {}, modifier = modifier) {
        CircularProgressIndicator(
            modifier = Modifier.size(SpinnerSize),
            color = MinoAndroidTheme.colors.lineSolidNormal,
            strokeWidth = SpinnerStrokeWidth,
            trackColor = Color.Transparent,
            strokeCap = StrokeCap.Round,
        )
        DialogTexts(
            title = stringResource(R.string.login_migrating_title),
            message = stringResource(R.string.login_migrating_message),
        )
    }
}

/**
 * @param onDismiss 뒤로가기와 딤 탭.
 * @param cancelLabel `null`이면 버튼을 [confirmLabel] 하나만 둔다.
 */
@Composable
private fun ConfirmDialog(
    title: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    cancelLabel: String? = null,
    onCancel: () -> Unit = {},
) {
    DialogFrame(onDismiss = onDismiss, modifier = modifier) {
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
            )
        }
    }
}

/** 화면 전체를 덮는 딤과 가운데의 카드. */
@Composable
private fun DialogFrame(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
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
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(ContentSpacing),
                content = content,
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
) {
    Box(
        modifier = modifier
            .height(ActionHeight)
            .surface(shape = ActionShape, containerColor = containerColor)
            .rippleSingleClickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = textStyle, color = contentColor, maxLines = 1)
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
private val SpinnerSize = 28.dp
private val SpinnerStrokeWidth = 3.dp
