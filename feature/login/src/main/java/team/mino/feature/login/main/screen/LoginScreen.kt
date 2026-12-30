package team.mino.feature.login.main.screen

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import team.mino.core.common.ui.component.login.LoginButtonSpinner
import team.mino.core.common.ui.component.login.LoginTermsNotice
import team.mino.core.common.ui.component.login.SocialLoginButton
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.designsystem.component.topnavigation.MinoTopNavigation
import team.mino.core.designsystem.foundation.icons.MinoIcons
import team.mino.core.designsystem.foundation.icons.icons.Close
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.core.designsystem.util.modifier.clickable.rippleSingleClickable
import team.mino.feature.login.R
import team.mino.feature.login.main.component.LoginDialog
import team.mino.feature.login.main.model.LoginEntry
import team.mino.feature.login.main.vm.LoginIntent
import team.mino.feature.login.main.vm.LoginUiState

/**
 * 전체 화면으로 여는 로그인. 예전 공동방에서 열었으면 둘러보기 대신 오른쪽 위에 X를 둔다.
 *
 * **높이는 세 여백이 나눠 갖는다.** 워드마크·마스코트·하단 선택지는 자기 크기를 먼저 가져가고, 남은 높이를
 * Figma 여백의 비(76:78:74)로 나눈다. 위 여백은 셸이 이미 비켜 준 상태바를 뺀 값이다. Figma에 없는 약관 안내가
 * 하단 선택지를 밀어 올리므로 디자인 높이에서도 세 여백은 Figma보다 조금씩 작다. 낮은 기기에서는 셋이 함께 줄어
 * 겹치지 않는다. Figma의 상태바·홈바는 OS가 그리므로 옮기지 않는다.
 */
@Composable
internal fun LoginScreen(
    state: LoginUiState,
    onIntent: (LoginIntent) -> Unit,
    onCloseClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MinoAndroidTheme.colors.backgroundElevatedAlternative),
    ) {
        LoginContent(state = state, onIntent = onIntent)
        if (state.entry == LoginEntry.LegacyRoom) {
            MinoTopNavigation(
                title = "",
                actionIcon = MinoIcons.Close,
                actionIconContentDescription = stringResource(R.string.login_close),
                onActionClick = { if (!state.isInProgress) onCloseClick() },
            )
        }
        LoginDialog(state = state, onIntent = onIntent)
    }
}

@Composable
private fun LoginContent(
    state: LoginUiState,
    onIntent: (LoginIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize(),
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
                letterSpacing = 0.0057.em,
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
        LoginChoices(state = state, onIntent = onIntent)
    }
}

@Composable
private fun LoginChoices(
    state: LoginUiState,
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
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(ButtonSpacing)) {
            SocialProvider.entries.forEach { provider ->
                SocialLoginButton(
                    provider = provider,
                    onClick = { onIntent(LoginIntent.SocialLoginClicked(provider)) },
                    enabled = !state.isInProgress,
                    isLoading = provider == state.loadingProvider,
                )
            }
        }
        if (state.entry != LoginEntry.LegacyRoom) {
            Box(
                modifier = Modifier
                    .padding(top = BrowseTopSpacing)
                    .clip(RoundedCornerShape(6.dp))
                    .rippleSingleClickable(enabled = !state.isInProgress && !state.isBrowseLoading) {
                        onIntent(LoginIntent.BrowseClicked)
                    }.padding(horizontal = 7.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.login_browse),
                    style = MinoAndroidTheme.typography.body1NormalBold,
                    color = MinoAndroidTheme.colors.labelNeutral,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.alpha(if (state.isBrowseLoading) 0f else 1f),
                )
                if (state.isBrowseLoading) LoginButtonSpinner()
            }
        }
        LoginTermsNotice(Modifier.padding(top = TermsTopSpacing))
    }
}

private const val TOP_GAP_WEIGHT = 76f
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

// 디자인의 글자 자리(21)보다 눌림 영역(32)이 위아래로 넓은 만큼 간격 16에서 뺐다.
private val BrowseTopSpacing = 10.5.dp
private val TermsTopSpacing = 12.dp
private val ButtonSpacing = 8.dp

// Figma Atomic/Cool Neutral/40 변수 대응 — 토큰 미존재
private val TaglineColor = Color(0xFF5A5C63)
