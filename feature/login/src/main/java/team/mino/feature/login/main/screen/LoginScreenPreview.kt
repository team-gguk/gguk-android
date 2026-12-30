package team.mino.feature.login.main.screen

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.common.ui.scaffold.LocalSnackbarHostState
import team.mino.core.common.ui.scaffold.MinoScaffold
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.core.designsystem.util.preview.UiModePreviews
import team.mino.core.errorhandling.MinoDomainException
import team.mino.feature.login.R
import team.mino.feature.login.main.model.LoginEntry
import team.mino.feature.login.main.vm.LoginStep
import team.mino.feature.login.main.vm.LoginUiState
import java.io.IOException

/*
 * LoginScreen의 렌더 프리뷰. 상태마다 한 장씩 둔다. 스낵바는 셸이 그리므로 실제와 같이 MinoScaffold에 얹는다.
 */

@Composable
private fun LoginScreenPreviewFrame(
    state: LoginUiState,
    modifier: Modifier = Modifier,
    @StringRes snackbarMessage: Int? = null,
) {
    MinoAndroidAppTheme {
        MinoScaffold(
            modifier = modifier,
            containerColor = MinoAndroidTheme.colors.backgroundElevatedAlternative,
        ) { innerPadding ->
            if (snackbarMessage != null) {
                val snackbarHostState = LocalSnackbarHostState.current
                val message = stringResource(snackbarMessage)
                LaunchedEffect(message) {
                    snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Indefinite)
                }
            }
            LoginScreen(state = state, onIntent = {}, onCloseClick = {}, modifier = Modifier.padding(innerPadding))
        }
    }
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun LoginScreenPreview() {
    LoginScreenPreviewFrame(state = LoginUiState())
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun LoginScreenLoadingPreview() {
    LoginScreenPreviewFrame(
        state = LoginUiState(
            step = LoginStep.SigningIn(SocialProvider.Kakao),
            loadingProvider = SocialProvider.Kakao,
        ),
    )
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun LoginScreenBrowseLoadingPreview() {
    LoginScreenPreviewFrame(state = LoginUiState(isBrowseLoading = true))
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun LoginScreenLoginFailedPreview() {
    LoginScreenPreviewFrame(state = LoginUiState(), snackbarMessage = R.string.login_failed_temporary)
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun LoginScreenSessionEndedPreview() {
    LoginScreenPreviewFrame(state = LoginUiState(), snackbarMessage = R.string.login_session_member_expired)
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun LoginScreenLegacyRoomPreview() {
    LoginScreenPreviewFrame(state = LoginUiState(entry = LoginEntry.LegacyRoom))
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun LoginScreenBrowseNetworkErrorPreview() {
    LoginScreenPreviewFrame(state = LoginUiState(browseError = MinoDomainException.Network(IOException())))
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun LoginScreenBrowseTemporaryErrorPreview() {
    LoginScreenPreviewFrame(
        state = LoginUiState(browseError = MinoDomainException.Http(code = 500, cause = IOException())),
    )
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun LoginScreenInviteConfirmPreview() {
    LoginScreenPreviewFrame(state = LoginUiState(isInviteConfirmVisible = true))
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun LoginScreenMigratingPreview() {
    LoginScreenPreviewFrame(
        state = LoginUiState(step = LoginStep.SigningIn(SocialProvider.Kakao), isMigrating = true),
    )
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun LoginScreenMigrationFailedPreview() {
    LoginScreenPreviewFrame(state = LoginUiState(migrationFailedProvider = SocialProvider.Kakao))
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun LoginScreenProfileCheckFailedPreview() {
    LoginScreenPreviewFrame(
        state = LoginUiState(
            step = LoginStep.ConfirmingProfile,
            profileCheckError = MinoDomainException.Network(IOException()),
        ),
    )
}
