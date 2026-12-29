package team.mino.core.common.ui.component.login

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import team.mino.core.common.ui.R
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.core.designsystem.util.preview.UiModePreviews

/** 로그인을 계속하면 약관에 동의한 것으로 본다는 안내. 두 문서의 링크는 브라우저로 연다. */
@Composable
fun LoginTermsNotice(modifier: Modifier = Modifier) {
    val html = stringResource(R.string.login_terms_notice, stringResource(R.string.login_terms_url))
    val linkColor = MinoAndroidTheme.colors.labelNeutral
    val notice = remember(html, linkColor) {
        AnnotatedString.fromHtml(
            htmlString = html,
            linkStyles = TextLinkStyles(
                style = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
            ),
        )
    }
    Text(
        text = notice,
        modifier = modifier,
        style = MinoAndroidTheme.typography.caption1Regular.copy(lineBreak = LineBreak.Heading),
        color = MinoAndroidTheme.colors.labelAlternative,
        textAlign = TextAlign.Center,
    )
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun LoginTermsNoticePreview() {
    MinoAndroidAppTheme {
        LoginTermsNotice()
    }
}
