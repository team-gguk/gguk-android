package team.mino.feature.onboarding.tutorial.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import team.mino.core.designsystem.component.tooltip.MinoTooltip
import team.mino.core.designsystem.component.tooltip.TooltipAlign
import team.mino.core.designsystem.component.tooltip.TooltipPosition
import team.mino.feature.onboarding.tutorial.model.TutorialStep
import team.mino.feature.onboarding.tutorial.model.TutorialTooltip
import kotlin.math.roundToInt

/**
 * 스텝마다 갈리는 예시 이미지 카드와, 그 위에서 눌러야 할 곳을 짚는 툴팁.
 *
 * **누를 수 없다.** 이미지를 눌러 열 것이 이 화면에 없어 클릭 처리를 붙이지 않는다
 * (`docs/specs/onboarding-flow/contracts/onboarding-flow-ui.md` §4.2). 이미지에는 설명도 달지
 * 않는다 — 바로 위 안내 문구가 같은 내용을 글로 말하고 있어, 읽어 주면 같은 말이 두 번 나온다.
 *
 * 다섯 장 모두 배경에서 띄우지 않는다. 테두리는 이미지에 구워져 있어 이쪽에서 따로 그리지 않는다.
 *
 * 카드의 가로세로 비는 이미지 자체의 비와 같다. 폭이 좁아 그 비를 지킬 수 없는 화면에서는
 * 호출부가 준 높이 안에 맞춰 줄어든다.
 *
 * 툴팁은 카드와 함께 줄지 않는다. 그래서 카드가 작아지면 모서리 밖으로 나갈 수 있고, 둥근 모서리로
 * 자르는 것은 이미지에만 건다.
 *
 * @param tooltipOverhang 툴팁이 카드의 좌우 밖으로 나가도 되는 폭. 이만큼으로도 모자라면 문구가
 *   줄바꿈된다.
 */
@Composable
internal fun TutorialExampleImage(
    step: TutorialStep,
    modifier: Modifier = Modifier,
    tooltipOverhang: Dp = 0.dp,
) {
    Layout(
        content = {
            Image(
                painter = painterResource(step.exampleImageRes),
                contentDescription = null,
                modifier = Modifier.clip(RoundedCornerShape(CardRadius)),
            )
            step.tooltip?.let { tooltip ->
                MinoTooltip(
                    text = stringResource(tooltip.textRes),
                    position = tooltip.position,
                    align = tooltip.align,
                )
            }
        },
        modifier = modifier.aspectRatio(CARD_ASPECT_RATIO),
    ) { measurables, constraints ->
        val image = measurables.first().measure(constraints)
        val card = IntSize(image.width, image.height)
        val arrowInset = ArrowTipInset.roundToPx()

        val placedTooltip = step.tooltip?.let { tooltip ->
            val maxWidth = tooltip.maxWidthIn(card, arrowInset, tooltipOverhang.roundToPx())
            val placeable = measurables.last().measure(Constraints(maxWidth = maxWidth))
            placeable to tooltip.offsetIn(card, IntSize(placeable.width, placeable.height), arrowInset)
        }

        layout(card.width, card.height) {
            image.place(IntOffset.Zero)
            placedTooltip?.let { (placeable, offset) -> placeable.place(offset) }
        }
    }
}

/** 화살표가 가리키는 지점의 카드 안 좌표. */
private fun TutorialTooltip.targetIn(card: IntSize): IntOffset =
    IntOffset(
        x = (card.width * targetXFraction).roundToInt(),
        y = (card.height * targetYFraction).roundToInt(),
    )

/** 화살표를 옮기지 않고도 카드 좌우로 [overhang]보다 더 나가지 않는 최대 폭. */
private fun TutorialTooltip.maxWidthIn(
    card: IntSize,
    arrowInset: Int,
    overhang: Int,
): Int {
    val targetX = targetIn(card).x
    val leftRoom = targetX + overhang
    val rightRoom = card.width - targetX + overhang

    return when (position) {
        TooltipPosition.Left -> leftRoom
        TooltipPosition.Right -> rightRoom
        TooltipPosition.Top, TooltipPosition.Bottom -> when (align) {
            TooltipAlign.Start -> rightRoom + arrowInset
            TooltipAlign.Center -> minOf(leftRoom, rightRoom) * 2
            TooltipAlign.End -> leftRoom + arrowInset
        }
    }
}

/** 화살표의 꼭짓점이 가리키는 지점에 닿게 하는 툴팁의 왼쪽 위 좌표. */
private fun TutorialTooltip.offsetIn(
    card: IntSize,
    tooltip: IntSize,
    arrowInset: Int,
): IntOffset {
    val target = targetIn(card)

    fun tipAlong(edge: Int): Int =
        when (align) {
            TooltipAlign.Start -> arrowInset
            TooltipAlign.Center -> edge / 2
            TooltipAlign.End -> edge - arrowInset
        }

    return when (position) {
        TooltipPosition.Top -> target - IntOffset(tipAlong(tooltip.width), tooltip.height)
        TooltipPosition.Bottom -> target - IntOffset(tipAlong(tooltip.width), 0)
        TooltipPosition.Left -> target - IntOffset(tooltip.width, tipAlong(tooltip.height))
        TooltipPosition.Right -> target - IntOffset(0, tipAlong(tooltip.height))
    }
}

// Figma md 변수 대응 — 토큰 미존재
private val CardRadius = 16.dp

/**
 * `MinoTooltip`의 가장자리에서 화살표 꼭짓점까지의 거리. 디자인 시스템이 이 값을 공개하지 않아
 * 여기서 든다. 그쪽 화살표의 여백이나 길이가 바뀌면 함께 바꾼다.
 */
private val ArrowTipInset = 18.dp

private const val CARD_ASPECT_RATIO = 305f / 420f
