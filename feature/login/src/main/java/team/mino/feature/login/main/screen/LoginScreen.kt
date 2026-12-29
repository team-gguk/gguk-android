package team.mino.feature.login.main.screen

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import team.mino.core.common.ui.component.login.SocialLoginButton
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.designsystem.component.dialog.MinoDialog
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.core.designsystem.util.modifier.clickable.rippleSingleClickable
import team.mino.core.errorhandling.MinoDomainException
import team.mino.feature.login.R
import team.mino.feature.login.main.vm.LoginIntent
import team.mino.feature.login.main.vm.LoginUiState

/**
 * 첫 로그인 화면(Figma `014-0 첫 로그인 · 로그인 없이 둘러보기`).
 *
 * **높이는 세 여백이 나눠 갖는다.** 워드마크·마스코트·하단 선택지는 자기 크기를 먼저 가져가고, 남은 높이를
 * 디자인 높이의 비(130:78:74)로 나눈다. 디자인 높이에서는 Figma 배치 그대로 나오고, 낮은 기기에서는 셋이
 * 함께 줄어 겹치지 않는다. Figma의 상태바·홈바는 OS가 그리므로 옮기지 않는다.
 */
@Composable
internal fun LoginScreen(
    state: LoginUiState,
    onIntent: (LoginIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MinoAndroidTheme.colors.backgroundElevatedAlternative),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(TOP_GAP_WEIGHT))
        Image(
            painter = painterResource(R.drawable.login_wordmark),
            contentDescription = stringResource(R.string.login_wordmark_description),
            modifier = Modifier.size(width = WordmarkWidth, height = WordmarkHeight),
        )
        Text(
            text = stringResource(R.string.login_tagline),
            // Figma 실측값 — 같은 값의 텍스트 스타일·색 토큰이 없다.
            style = MinoAndroidTheme.typography.headline1Medium.copy(
                fontSize = 19.93.sp,
                lineHeight = 32.4.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = TaglineColor,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = WordmarkTaglineSpacing),
        )
        Spacer(Modifier.weight(MASCOT_TOP_GAP_WEIGHT))
        Image(
            painter = painterResource(R.drawable.login_mascot),
            contentDescription = null,
            modifier = Modifier.size(width = MascotWidth, height = MascotHeight),
        )
        Spacer(Modifier.weight(MASCOT_BOTTOM_GAP_WEIGHT))
        LoginChoices(onIntent = onIntent)
    }

    state.browseError?.let { error ->
        BrowseErrorDialog(error = error, onIntent = onIntent)
    }
}

@Composable
private fun BrowseErrorDialog(
    error: MinoDomainException,
    onIntent: (LoginIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    MinoDialog(
        title = stringResource(R.string.login_browse_error_title),
        message = stringResource(messageResOf(error)),
        confirmLabel = stringResource(R.string.login_browse_error_retry),
        onConfirmClick = { onIntent(LoginIntent.BrowseClicked) },
        cancelLabel = stringResource(R.string.login_browse_error_close),
        onCancelClick = { onIntent(LoginIntent.BrowseErrorDismissed) },
        onDismissRequest = { onIntent(LoginIntent.BrowseErrorDismissed) },
        modifier = modifier,
    )
}

/** 세션 발급 실패는 연결 문제와 그 밖의 두 갈래로만 안내한다. */
@StringRes
private fun messageResOf(error: MinoDomainException): Int =
    when (error) {
        is MinoDomainException.Network -> R.string.login_browse_error_network
        is MinoDomainException.Http, is MinoDomainException.Auth -> R.string.login_browse_error_temporary
    }

@Composable
private fun LoginChoices(
    onIntent: (LoginIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = ChoicesHorizontalPadding,
                end = ChoicesHorizontalPadding,
                top = ChoicesTopPadding,
                bottom = ChoicesBottomPadding,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ChoicesSpacing),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(ButtonSpacing)) {
            SocialProvider.entries.forEach { provider ->
                SocialLoginButton(
                    provider = provider,
                    onClick = { onIntent(LoginIntent.SocialLoginClicked(provider)) },
                )
            }
        }
        Text(
            text = stringResource(R.string.login_browse),
            style = MinoAndroidTheme.typography.body2NormalBold,
            color = MinoAndroidTheme.colors.labelNeutral,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .rippleSingleClickable { onIntent(LoginIntent.BrowseClicked) }
                .padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }
}

private const val TOP_GAP_WEIGHT = 130f
private const val MASCOT_TOP_GAP_WEIGHT = 78f
private const val MASCOT_BOTTOM_GAP_WEIGHT = 74f

private val WordmarkWidth = 116.75.dp
private val WordmarkHeight = 50.dp
private val WordmarkTaglineSpacing = 17.5.dp
private val MascotWidth = 255.dp
private val MascotHeight = 195.dp
private val ChoicesHorizontalPadding = 20.dp
private val ChoicesTopPadding = 28.dp
private val ChoicesBottomPadding = 24.dp
private val ChoicesSpacing = 16.dp
private val ButtonSpacing = 8.dp

// Figma raw #5A5C63 (Atomic/Cool Neutral/40) — 시맨틱 토큰이 없다.
private val TaglineColor = Color(0xFF5A5C63)
