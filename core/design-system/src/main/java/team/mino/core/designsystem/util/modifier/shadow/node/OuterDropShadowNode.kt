package team.mino.core.designsystem.util.modifier.shadow.node

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.shadow.DropShadowPainter
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.unit.LayoutDirection
import team.mino.core.designsystem.foundation.shadow.MinoShadow

/** 도형 안쪽을 잘라 낸 채 [shadow]의 레이어를 차례로 그리는 노드. */
internal class OuterDropShadowNode(
    private var shape: Shape,
    private var shadow: MinoShadow,
) : Modifier.Node(),
    DrawModifierNode {
    private var painters: List<DropShadowPainter>? = null

    private val shapePath = Path()
    private var pathSize: Size = Size.Unspecified
    private var pathLayoutDirection: LayoutDirection? = null
    private var pathDensity: Float = 0f

    fun update(
        shape: Shape,
        shadow: MinoShadow,
    ) {
        if (this.shape == shape && this.shadow == shadow) return
        this.shape = shape
        this.shadow = shadow
        painters = null
        pathSize = Size.Unspecified
    }

    override fun ContentDrawScope.draw() {
        updateShapePath()
        clipPath(path = shapePath, clipOp = ClipOp.Difference) {
            obtainPainters().forEach { painter ->
                with(painter) { draw(size) }
            }
        }
        drawContent()
    }

    override fun onDetach() {
        painters = null
    }

    private fun obtainPainters(): List<DropShadowPainter> =
        painters ?: requireGraphicsContext().shadowContext.let { context ->
            shadow.layers
                .map { layer -> context.createDropShadowPainter(shape, layer) }
                .also { painters = it }
        }

    // 스크롤처럼 크기가 그대로인 다시 그리기에서는 경로를 새로 만들지 않는다.
    private fun ContentDrawScope.updateShapePath() {
        if (pathSize == size && pathLayoutDirection == layoutDirection && pathDensity == density) return
        shapePath.rewind()
        shapePath.addOutline(shape.createOutline(size, layoutDirection, this))
        pathSize = size
        pathLayoutDirection = layoutDirection
        pathDensity = density
    }
}
