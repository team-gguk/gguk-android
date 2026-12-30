package team.mino.core.common.ui.component.login

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import team.mino.core.common.ui.R
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.core.designsystem.util.modifier.clickable.rippleSingleClickable
import team.mino.core.designsystem.util.preview.UiModePreviews

/**
 * 소셜 로그인 버튼(Figma `GGUK v2 / Social / …`). 배경·글자색은 각 사의 브랜드 가이드라
 * 테마 토큰이 아니라 고정값이다 — 다크 모드에서도 바뀌지 않는다.
 *
 * 로그인 자체는 하지 않는다. 눌림만 [onClick]으로 올린다.
 *
 * @param enabled 눌림을 받을지. 꺼도 모양은 바뀌지 않는다.
 * @param isLoading 아이콘과 글자 자리에 진행 표시를 그린다. 눌림은 [enabled]로 따로 막는다.
 */
@Composable
fun SocialLoginButton(
    provider: SocialProvider,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
) {
    val spec = provider.spec()
    val shape = RoundedCornerShape(ButtonCornerRadius)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(ButtonHeight)
            .clip(shape)
            .background(spec.background)
            .then(if (spec.border != null) Modifier.border(spec.border, shape) else Modifier)
            .rippleSingleClickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.alpha(if (isLoading) 0f else 1f),
            horizontalArrangement = Arrangement.spacedBy(IconLabelSpacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(spec.icon),
                contentDescription = null,
                modifier = Modifier.size(IconSize),
            )
            Text(
                text = stringResource(spec.label),
                style = MinoAndroidTheme.typography.body1NormalBold,
                color = spec.content,
            )
        }
        if (isLoading) {
            LoginButtonSpinner()
        }
    }
}

/** 누른 버튼 안에 그리는 진행 표시. 소셜 로그인 버튼과 둘러보기 버튼이 같은 모양을 쓴다. */
@Composable
fun LoginButtonSpinner(modifier: Modifier = Modifier) {
    CircularProgressIndicator(
        modifier = modifier.size(SpinnerSize),
        color = MinoAndroidTheme.colors.labelNormal,
        strokeWidth = SpinnerStrokeWidth,
        trackColor = Color.Transparent,
        strokeCap = StrokeCap.Round,
    )
}

private class SocialButtonSpec(
    @DrawableRes val icon: Int,
    @StringRes val label: Int,
    val background: Color,
    val content: Color,
    val border: BorderStroke? = null,
)

// 브랜드 색 — 디자인 시스템 토큰이 없고, 카카오·구글 가이드가 정한 값이다.
private fun SocialProvider.spec(): SocialButtonSpec =
    when (this) {
        SocialProvider.Kakao ->
            SocialButtonSpec(
                icon = R.drawable.ic_logo_kakao,
                label = R.string.social_login_kakao,
                background = Color(0xFFFEE500),
                content = Color(0xD9000000),
            )

        SocialProvider.Google ->
            SocialButtonSpec(
                icon = R.drawable.ic_logo_google,
                label = R.string.social_login_google,
                background = Color.White,
                content = Color(0xFF1F1F1F),
                border = BorderStroke(1.dp, Color(0xFF747775)),
            )
    }

private val ButtonHeight = 52.dp
private val ButtonCornerRadius = 12.dp
private val IconSize = 24.dp
private val IconLabelSpacing = 8.dp
private val SpinnerSize = 18.dp
private val SpinnerStrokeWidth = 1.93.dp

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun SocialLoginButtonPreview() {
    MinoAndroidAppTheme {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SocialProvider.entries.forEach { SocialLoginButton(provider = it, onClick = {}) }
        }
    }
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun SocialLoginButtonLoadingPreview() {
    MinoAndroidAppTheme {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SocialProvider.entries.forEach {
                SocialLoginButton(provider = it, onClick = {}, enabled = false, isLoading = true)
            }
        }
    }
}
