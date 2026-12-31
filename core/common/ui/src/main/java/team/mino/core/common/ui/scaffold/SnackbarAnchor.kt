package team.mino.core.common.ui.scaffold

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.findNearestAncestor
import androidx.compose.ui.platform.InspectorInfo
import kotlin.math.roundToInt

/**
 * 하단에 고정된 영역에 붙인다. 붙어 있는 동안 [MinoScaffold]가 스낵바를 이 영역의 위에 놓는다.
 *
 * 간격은 셸이 정하고, 영역이 사라지면 스낵바는 원래 자리로 돌아간다. 한 화면에 하나만 붙인다.
 * 셸 밖에서는 아무 일도 하지 않는다.
 */
fun Modifier.snackbarAnchor(): Modifier = this then SnackbarAnchorElement

/** 셸이 기준으로 삼을 영역들. [snackbarAnchorHost]가 붙은 셸 하나에 하나씩 둔다. */
internal class SnackbarAnchorState {
    // 화면이 바뀌는 동안에는 나가는 화면과 들어오는 화면의 영역이 함께 붙어 있다.
    private val anchors = mutableStateListOf<SnackbarAnchorNode>()

    var coordinates: LayoutCoordinates? = null

    /** 셸의 하단에서 영역의 상단까지의 거리(px). 붙은 영역이 없으면 `null`. */
    val distanceFromBottom: Int?
        get() = anchors.lastOrNull { it.distanceFromBottom != null }?.distanceFromBottom

    fun add(anchor: SnackbarAnchorNode) {
        anchors += anchor
    }

    fun remove(anchor: SnackbarAnchorNode) {
        anchors -= anchor
    }
}

/** [snackbarAnchor]가 붙은 영역을 [state]에 모은다. */
internal fun Modifier.snackbarAnchorHost(state: SnackbarAnchorState): Modifier =
    this then SnackbarAnchorHostElement(state)

private data class SnackbarAnchorHostElement(
    private val state: SnackbarAnchorState,
) : ModifierNodeElement<SnackbarAnchorHostNode>() {
    override fun create(): SnackbarAnchorHostNode = SnackbarAnchorHostNode(state)

    override fun update(node: SnackbarAnchorHostNode) {
        node.state = state
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "snackbarAnchorHost"
    }
}

private class SnackbarAnchorHostNode(
    var state: SnackbarAnchorState,
) : Modifier.Node(),
    TraversableNode,
    LayoutAwareModifierNode {
    override val traverseKey: Any = SnackbarAnchorHostKey

    override fun onPlaced(coordinates: LayoutCoordinates) {
        state.coordinates = coordinates
    }
}

private data object SnackbarAnchorHostKey

private data object SnackbarAnchorElement : ModifierNodeElement<SnackbarAnchorNode>() {
    override fun create(): SnackbarAnchorNode = SnackbarAnchorNode()

    override fun update(node: SnackbarAnchorNode) = Unit

    override fun InspectorInfo.inspectableProperties() {
        name = "snackbarAnchor"
    }
}

internal class SnackbarAnchorNode :
    Modifier.Node(),
    GlobalPositionAwareModifierNode {
    private var host: SnackbarAnchorState? = null

    var distanceFromBottom: Int? by mutableStateOf(null)
        private set

    override fun onAttach() {
        host = (findNearestAncestor(SnackbarAnchorHostKey) as? SnackbarAnchorHostNode)?.state
        host?.add(this)
    }

    override fun onDetach() {
        host?.remove(this)
        host = null
        distanceFromBottom = null
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val shell = host?.coordinates?.takeIf { it.isAttached } ?: return
        val top = shell.localPositionOf(coordinates, Offset.Zero).y.roundToInt()
        distanceFromBottom = (shell.size.height - top).coerceAtLeast(0)
    }
}
