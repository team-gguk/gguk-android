package team.mino.core.designsystem.util.modifier.shadow.node

import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import team.mino.core.designsystem.foundation.shadow.MinoShadow

internal data class OuterDropShadowElement(
    private val shape: Shape,
    private val shadow: MinoShadow,
) : ModifierNodeElement<OuterDropShadowNode>() {
    override fun create(): OuterDropShadowNode = OuterDropShadowNode(shape = shape, shadow = shadow)

    override fun update(node: OuterDropShadowNode) {
        node.update(shape = shape, shadow = shadow)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "dropShadow"
        properties["shape"] = shape
        properties["shadow"] = shadow
    }
}
