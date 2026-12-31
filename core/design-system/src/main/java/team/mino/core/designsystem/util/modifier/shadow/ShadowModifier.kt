package team.mino.core.designsystem.util.modifier.shadow

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import team.mino.core.designsystem.foundation.shadow.MinoShadow
import team.mino.core.designsystem.util.modifier.shadow.node.OuterDropShadowElement

/**
 * [MinoShadow]의 모든 레이어를 [shape] **바깥쪽에만** 겹쳐 그린다.
 *
 * Compose 기본 `dropShadow`는 [shape] 안쪽까지 그림자를 칠해, 배경이 반투명하면 그림자가 비쳐
 * 상자가 회색으로 보인다. Figma의 드롭 섀도는 도형 안쪽을 비워 두므로 여기서도 안쪽을 잘라 낸다.
 */
fun Modifier.dropShadow(
    shape: Shape,
    shadow: MinoShadow,
): Modifier = this then OuterDropShadowElement(shape = shape, shadow = shadow)
