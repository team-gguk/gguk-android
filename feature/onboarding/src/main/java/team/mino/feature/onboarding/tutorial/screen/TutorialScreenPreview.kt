package team.mino.feature.onboarding.tutorial.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.core.designsystem.util.preview.UiModePreviews
import team.mino.feature.onboarding.tutorial.model.TutorialStep

/*
 * TutorialScreen의 페이지별 렌더 프리뷰.
 *
 * 화면이 캐러셀 상태를 들지 않으므로 여기서 만들어 넘긴다. 다섯 장은 페이지 인덱스만 다르며,
 * 마지막 장에서만 상단 [건너뛰기]가 사라지고 하단 액션 영역이 놓인다. 툴팁은 앞의 네 장에 있다.
 */

/** 첫 장. 상단에 건너뛸 수단이 있고 하단은 비어 있다. */
@UiModePreviews
@Composable
private fun TutorialScreenFirstStepPreview() {
    TutorialScreenPreviewContainer(initialPage = 0)
}

/** 둘째 장. 툴팁의 화살표가 말풍선 왼쪽에 붙는다. */
@UiModePreviews
@Composable
private fun TutorialScreenSecondStepPreview() {
    TutorialScreenPreviewContainer(initialPage = 1)
}

/** 셋째 장. 툴팁의 화살표가 말풍선 오른쪽에 붙는다. */
@UiModePreviews
@Composable
private fun TutorialScreenThirdStepPreview() {
    TutorialScreenPreviewContainer(initialPage = 2)
}

/** 넷째 장. */
@UiModePreviews
@Composable
private fun TutorialScreenFourthStepPreview() {
    TutorialScreenPreviewContainer(initialPage = 3)
}

/** 마지막 장. 상단 액션이 사라지고 하단에 시작 버튼이 놓인다. */
@UiModePreviews
@Composable
private fun TutorialScreenLastStepPreview() {
    TutorialScreenPreviewContainer(initialPage = TutorialStep.entries.lastIndex)
}

/** 작은 화면의 첫 장. 카드가 줄어도 툴팁은 줄지 않아, 잘리거나 화면 밖으로 나가지 않는지 본다. */
@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun TutorialScreenCompactPreview() {
    TutorialScreenPreviewContainer(initialPage = 0)
}

@Composable
private fun TutorialScreenPreviewContainer(
    initialPage: Int,
    modifier: Modifier = Modifier,
) {
    MinoAndroidAppTheme {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MinoAndroidTheme.colors.backgroundNormalNormal),
        ) {
            TutorialScreen(
                pagerState = rememberPagerState(initialPage = initialPage) { TutorialStep.entries.size },
                onDotClick = {},
                onFinish = {},
            )
        }
    }
}
