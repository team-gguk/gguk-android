package team.mino.feature.onboarding.tutorial.model

import androidx.annotation.StringRes
import team.mino.core.designsystem.component.tooltip.TooltipAlign
import team.mino.core.designsystem.component.tooltip.TooltipPosition

/**
 * 예시 이미지에서 눌러야 할 곳을 짚는 툴팁.
 *
 * 가리키는 지점은 **화살표의 꼭짓점**이 닿는 자리이며 말풍선의 모서리가 아니다. 이미지가 화면 크기에
 * 따라 늘고 줄어도 같은 버튼을 가리키도록 이미지의 폭과 높이에 대한 0~1의 비율로 든다
 * (`docs/specs/onboarding-flow/research.md` R-037).
 *
 * @property position 가리키는 지점을 기준으로 말풍선이 놓이는 방향.
 * @property align 화살표가 붙는 변에서의 화살표 위치.
 * @property targetXFraction 이미지 왼쪽 끝에서 잰 가로 비율.
 * @property targetYFraction 이미지 위쪽 끝에서 잰 세로 비율.
 */
internal data class TutorialTooltip(
    @get:StringRes val textRes: Int,
    val position: TooltipPosition,
    val align: TooltipAlign,
    val targetXFraction: Float,
    val targetYFraction: Float,
)
