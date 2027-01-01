package team.mino.feature.splash.main.screen

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import team.mino.core.common.ui.component.dialog.MinoConfirmDialog
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.feature.splash.R
import team.mino.feature.splash.main.vm.JoinFailure

/**
 * 스플래시의 브랜드 레이어와 그 위의 스피너, 확인창. 워드마크·소개 문구와 마스코트를 그린다.
 *
 * 브랜드 레이어 자체는 상태를 받지 않는다 — 판정의 성패·지연과 무관하게 **항상** 같은 모습으로
 * 노출된다(FR-001·UX-004). 스피너의 자리는 [isSpinnerVisible]과 무관하게 늘 비워 두어, 켜지고
 * 꺼져도 브랜드 레이어의 배치가 움직이지 않는다.
 *
 * **남는 높이는 세 여백이 나눠 갖는다.** 워드마크·문구·스피너 자리·마스코트가 자기 크기를 먼저
 * 가져가고, 남은 높이를 세 여백이 디자인 높이의 비로 나눈다. 낮은 기기에서는 세 여백이 함께 줄어
 * 문구·스피너·마스코트가 겹치지 않는다. 한 여백만 고정하면 남는 쪽이 음수가 되어 겹치는 지점이 생긴다.
 *
 * **마스코트는 디자인에서 화면 좌우·아래로 넘치는 크기다.** 넘치는 부분까지 에셋에 담지 않고
 * 프레임에 잘린 모습 그대로 내보내, 화면 폭을 채우는 것으로 같은 그림을 얻는다. 잘라 둔 덕에
 * 폭이 다른 기기에서도 좌우 여백 없이 내비바 바로 위까지 닿는다.
 *
 * **위아래 인셋을 다르게 다룬다.** 디자인에서 상태바는 화면 위에 겹쳐 그려져 있고 위 여백은
 * 상태바 아래가 아니라 화면 최상단부터 잰다. 그래서 상단 인셋은 소비하지 않는다 — 그 여백은
 * 어떤 기기에서도 상태바보다 훨씬 두꺼워 문구가 가릴 일이 없다. 반면 마스코트는 내비게이션 바
 * 위에서 잘려 있어 하단 인셋은 소비한다. 내비바 자리는 마스코트 몸통과 같은 색으로 채워 몸통이
 * 화면 맨 아래까지 이어져 보인다.
 */
@Composable
internal fun SplashScreen(
    isSpinnerVisible: Boolean,
    joinFailure: JoinFailure?,
    onJoinRetryClick: () -> Unit,
    onJoinLaterClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bottomInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .mascotBodyBehind(bottomInsets)
            .windowInsetsPadding(bottomInsets),
    ) {
        Spacer(modifier = Modifier.weight(BRAND_TOP_GAP_WEIGHT))

        Image(
            painter = painterResource(R.drawable.splash_wordmark),
            contentDescription = stringResource(R.string.splash_wordmark_description),
            modifier = Modifier.size(width = WordmarkWidth, height = WordmarkHeight),
        )

        Text(
            text = stringResource(R.string.splash_tagline),
            style = MinoAndroidTheme.typography.body1ReadingBold.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = TaglineFontSize,
                lineHeight = TaglineLineHeight,
                letterSpacing = TaglineLetterSpacing,
            ),
            color = TaglineColor,
            modifier = Modifier.padding(top = WordmarkTaglineSpacing),
        )

        Spacer(modifier = Modifier.weight(TAGLINE_SPINNER_GAP_WEIGHT))

        Box(modifier = Modifier.size(SpinnerSize)) {
            if (isSpinnerVisible) {
                CircularProgressIndicator(
                    modifier = Modifier.fillMaxSize(),
                    color = MinoAndroidTheme.colors.lineSolidNormal,
                    strokeWidth = SpinnerStrokeWidth,
                    trackColor = Color.Transparent,
                    strokeCap = StrokeCap.Round,
                )
            }
        }

        Spacer(modifier = Modifier.weight(SPINNER_MASCOT_GAP_WEIGHT))

        Image(
            painter = painterResource(R.drawable.splash_mascot),
            contentDescription = null,
            contentScale = ContentScale.FillWidth,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    if (joinFailure != null) {
        JoinFailureDialog(
            failure = joinFailure,
            onRetryClick = onJoinRetryClick,
            onLaterClick = onJoinLaterClick,
        )
    }
}

/** 초대받은 방에 참여하지 못했다는 확인창. 뒤로가기는 [onLaterClick]과 같다. */
@Composable
private fun JoinFailureDialog(
    failure: JoinFailure,
    onRetryClick: () -> Unit,
    onLaterClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val messageRes = when (failure) {
        JoinFailure.NETWORK -> R.string.splash_join_failure_network
        JoinFailure.TEMPORARY -> R.string.splash_join_failure_temporary
    }
    MinoConfirmDialog(
        title = stringResource(R.string.splash_join_failure_title),
        message = stringResource(messageRes),
        cancelLabel = stringResource(R.string.splash_join_failure_later),
        confirmLabel = stringResource(R.string.splash_join_failure_retry),
        onConfirm = onRetryClick,
        onDismiss = onLaterClick,
        modifier = modifier,
        dismissOnClickOutside = false,
    )
}

/**
 * [insets]의 하단 자리를 마스코트 몸통 색으로 화면 폭만큼 채운다. 인셋이 없으면 그리지 않는다.
 *
 * 마스코트의 높이는 폭에서 나온 소수라 아래끝이 픽셀 경계에 딱 맞지 않을 수 있다. 그 틈으로
 * 배경이 비치지 않게 1px 위에서부터 칠한다. 마스코트가 그 위에 그려져 겹친 줄은 드러나지 않는다.
 */
private fun Modifier.mascotBodyBehind(insets: WindowInsets): Modifier =
    drawBehind {
        val insetHeight = insets.getBottom(this)
        if (insetHeight > 0) {
            val fillHeight = insetHeight + 1f
            drawRect(
                color = MascotBodyColor,
                topLeft = Offset(x = 0f, y = size.height - fillHeight),
                size = Size(width = size.width, height = fillHeight),
            )
        }
    }

private const val BRAND_TOP_GAP_WEIGHT = 157.171f
private const val TAGLINE_SPINNER_GAP_WEIGHT = 94.38f
private const val SPINNER_MASCOT_GAP_WEIGHT = 31.98f

private val WordmarkWidth = 212.339.dp
private val WordmarkHeight = 90.936.dp
private val WordmarkTaglineSpacing = 17.512.dp

private val TaglineFontSize = 19.928.sp
private val TaglineLineHeight = 1.625.em
private val TaglineLetterSpacing = 0.0057.em

// Figma Cool Neutral/40 변수 대응 — 토큰 미존재
private val TaglineColor = Color(0xFF5A5C63)

private val MascotBodyColor = Color(0xFF2A2A2A)

private val SpinnerSize = 28.dp
private val SpinnerStrokeWidth = 3.dp
