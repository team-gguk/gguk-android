package team.mino.feature.login.main.screen

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import team.mino.core.common.ui.component.login.LoginSheetContent
import team.mino.core.common.ui.component.login.LoginSheetPurpose
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.core.designsystem.util.preview.UiModePreviews
import team.mino.feature.login.R

/*
 * 로그인 방법 추가 시트의 렌더 프리뷰. 시트 창은 프리뷰에 그려지지 않아 본체만 그린다. 손잡이는 창이 그리므로 빠진다.
 */

@Composable
private fun LoginAddMethodSheetPreviewFrame(
    modifier: Modifier = Modifier,
    providers: List<SocialProvider> = listOf(SocialProvider.Google),
    loadingProvider: SocialProvider? = null,
    @StringRes snackbarMessage: Int? = null,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    if (snackbarMessage != null) {
        val message = stringResource(snackbarMessage)
        LaunchedEffect(message) { snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Indefinite) }
    }
    MinoAndroidAppTheme {
        Box(
            modifier
                .background(
                    MinoAndroidTheme.colors.backgroundElevatedNormal,
                    RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                ).padding(top = 40.dp),
        ) {
            LoginSheetContent(
                purpose = LoginSheetPurpose.AddMethod,
                onSocialLoginClick = {},
                onDismissRequest = {},
                snackbarHostState = snackbarHostState,
                isInProgress = loadingProvider != null,
                loadingProvider = loadingProvider,
                providers = providers,
            )
        }
    }
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun LoginAddMethodSheetGooglePreview() {
    LoginAddMethodSheetPreviewFrame()
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun LoginAddMethodSheetKakaoPreview() {
    LoginAddMethodSheetPreviewFrame(providers = listOf(SocialProvider.Kakao))
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun LoginAddMethodSheetLoadingPreview() {
    LoginAddMethodSheetPreviewFrame(loadingProvider = SocialProvider.Google)
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun LoginAddMethodSheetFailedPreview() {
    LoginAddMethodSheetPreviewFrame(snackbarMessage = R.string.login_add_method_failed_temporary)
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun LoginAddMethodSheetUsedByOtherAccountPreview() {
    LoginAddMethodSheetPreviewFrame(snackbarMessage = R.string.login_add_method_used_by_other_account)
}
