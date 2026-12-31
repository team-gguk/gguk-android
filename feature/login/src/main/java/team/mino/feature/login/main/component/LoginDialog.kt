package team.mino.feature.login.main.component

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import team.mino.core.common.ui.component.dialog.DialogFrame
import team.mino.core.common.ui.component.dialog.MinoConfirmDialog
import team.mino.core.designsystem.theme.MinoAndroidTheme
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
            MinoConfirmDialog(
                title = stringResource(R.string.login_profile_check_error_title),
                message = stringResource(retryMessageResOf(state.profileCheckError)),
                confirmLabel = stringResource(R.string.login_retry),
                onConfirm = { onIntent(LoginIntent.ProfileCheckRetryClicked) },
                onDismiss = {},
                modifier = modifier,
            )

        state.isMigrationFailed ->
            MinoConfirmDialog(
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
            MinoConfirmDialog(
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
            MinoConfirmDialog(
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

private val TitleMessageSpacing = 4.dp
private val SpinnerSize = 28.dp
private val SpinnerStrokeWidth = 3.dp
