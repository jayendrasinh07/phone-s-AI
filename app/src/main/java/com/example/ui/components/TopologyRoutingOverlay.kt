package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt

/**
 * Absolute Drag Modifier (God-Mode Interceptor).
 * Intercepts touches in the PointerEventPass.Initial phase to bypass gesture arena deadlocks
 * caused by parent pan/zoom or child clickables.
 */
fun Modifier.absoluteDraggableNode(): Modifier = composed {
    var offsetX by remember { mutableStateOf(0f) }
    var offsetY by remember { mutableStateOf(0f) }

    this.then(
        Modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        // 1. Intercept the very first touch in the INITIAL phase
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val pointerId = down.id
                        var hasMoved = false

                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == pointerId }
                            
                            if (change == null || !change.pressed) break // Finger lifted

                            // 2. Wait for the finger to move past the minimal Touch Slop so clicks still function
                            if (!hasMoved && (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                hasMoved = true
                            }

                            // 3. Once dragging starts, brutally consume the event in the INITIAL phase!
                            if (hasMoved) {
                                val delta = change.position - change.previousPosition
                                offsetX += delta.x
                                offsetY += delta.y
                                change.consume() // Prevents parent Pan/Zoom or child Click from stealing the drag
                            }
                        }
                    }
                }
            }
    )
}

/**
 * Alias for draggableNode pointing to absoluteDraggableNode for seamless compatibility.
 */
fun Modifier.draggableNode(): Modifier = this.absoluteDraggableNode()

/**
 * STEP 1: Global Dynamic Topology State Holder
 * Holds a thread-safe snapshot map of live screen bounds for every node in the graph.
 */
class TopologyState {
    val nodeBounds: SnapshotStateMap<String, Rect> = mutableStateMapOf()

    fun updateNodeBounds(nodeId: String, bounds: Rect) {
        nodeBounds[nodeId] = bounds
    }

    fun getStartAnchor(nodeId: String): Offset {
        val rect = nodeBounds[nodeId] ?: return Offset.Unspecified
        return Offset(rect.right, rect.center.y)
    }

    fun getEndAnchor(nodeId: String): Offset {
        val rect = nodeBounds[nodeId] ?: return Offset.Unspecified
        return Offset(rect.left, rect.center.y)
    }
}

@Composable
fun rememberTopologyState(): TopologyState {
    return remember { TopologyState() }
}

/**
 * STEP 2: The Master Dynamic Canvas
 * Reads live node bounds from TopologyState and dynamically renders elastic bezier wires.
 */
@Composable
fun MasterDynamicRoutingCanvas(
    state: TopologyState,
    activeConnections: Map<Pair<String, String>, Color> = emptyMap(),
    modifier: Modifier = Modifier.fillMaxSize()
) {
    Canvas(modifier = modifier) {
        activeConnections.forEach { (connection, color) ->
            val startNodeId = connection.first
            val endNodeId = connection.second
            val start = state.getStartAnchor(startNodeId)
            val end = state.getEndAnchor(endNodeId)

            if (start != Offset.Unspecified && end != Offset.Unspecified) {
                val dx = end.x - start.x
                val curvature = (dx * 0.5f).coerceAtLeast(30f)

                val path = Path().apply {
                    moveTo(start.x, start.y)
                    cubicTo(
                        start.x + curvature, start.y,
                        end.x - curvature, end.y,
                        end.x, end.y
                    )
                }

                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(
                        width = 12f,
                        pathEffect = PathEffect.cornerPathEffect(16f)
                    )
                )
            }
        }
    }
}

data class NodePorts(
    val inPort: Offset = Offset.Unspecified,
    val outPort: Offset = Offset.Unspecified
)

class TopologyCoordinates {
    var inboundNode by mutableStateOf(NodePorts())
    var neuralRouterNode by mutableStateOf(NodePorts())
    
    // 3-Way Fork Nodes
    var sysConfigNode by mutableStateOf(NodePorts())
    var hardwareHalNode by mutableStateOf(NodePorts())
    var ragAssemblerNode by mutableStateOf(NodePorts())
    var cloudInferenceNode by mutableStateOf(NodePorts())
    
    // Convergence & Master Nodes
    var compilerNode by mutableStateOf(NodePorts())
    var masterNode by mutableStateOf(NodePorts())
    
    // Bottom Floor Nodes
    var kineticTrackNode by mutableStateOf(NodePorts())
    var vectorTrackNode by mutableStateOf(NodePorts())
}

@Composable
fun rememberTopologyCoordinates(): TopologyCoordinates {
    return remember { TopologyCoordinates() }
}

/**
 * STEP 2: The Location Tracker Modifier
 * Attaches to any IconDeepNode or component to measure its bounds relative to the parent Box canvas
 * and extract the Left-Center (Input Port) and Right-Center (Output Port) coordinates.
 */
fun Modifier.trackNodePosition(
    onPortsMeasured: (inPort: Offset, outPort: Offset) -> Unit
): Modifier = this.onGloballyPositioned { layoutCoordinates: LayoutCoordinates ->
    val bounds: Rect = layoutCoordinates.boundsInParent()
    val inPort = Offset(bounds.left, bounds.center.y)
    val outPort = Offset(bounds.right, bounds.center.y)
    onPortsMeasured(inPort, outPort)
}

/**
 * STEP 3: The Single Master Canvas
 * Draws smooth, heavy-gauge continuous Bezier curves directly between node ports across the entire graph.
 */
@Composable
fun MasterRoutingCanvas(
    coordinates: TopologyCoordinates,
    isTopActive: Boolean = false,
    isMidActive: Boolean = false,
    isBot1Active: Boolean = false,
    isBot2Active: Boolean = false,
    modifier: Modifier = Modifier.fillMaxSize()
) {
    Canvas(modifier = modifier) {
        // Draw continuous Bezier wire path between two ports
        fun drawContinuousWire(
            start: Offset,
            end: Offset,
            isActive: Boolean,
            activeColor: Color,
            curvatureScale: Float = 0.5f
        ) {
            if (start == Offset.Unspecified || end == Offset.Unspecified) return

            val wireColor = if (isActive) activeColor else Color(0xFF334155).copy(alpha = 0.8f)
            val strokeWidth = if (isActive) 16f else 8f

            val dx = end.x - start.x
            val controlX1 = start.x + (dx * curvatureScale)
            val controlX2 = start.x + (dx * (1f - curvatureScale))

            val path = Path().apply {
                moveTo(start.x, start.y)
                cubicTo(controlX1, start.y, controlX2, end.y, end.x, end.y)
            }

            drawPath(
                path = path,
                color = wireColor,
                style = Stroke(
                    width = strokeWidth,
                    pathEffect = PathEffect.cornerPathEffect(16f)
                )
            )
        }

        // Active Theme Colors
        val cyan = Color(0xFF00FFCC)
        val amber = Color(0xFFF59E0B)
        val purple = Color(0xFFD946EF)

        // 1. Top Track Continuous Routing
        drawContinuousWire(
            start = coordinates.inboundNode.outPort,
            end = coordinates.neuralRouterNode.inPort,
            isActive = isTopActive,
            activeColor = cyan
        )

        // 2. 3-Way Fork Routing (Neural Router -> Paths A, B, C)
        drawContinuousWire(
            start = coordinates.neuralRouterNode.outPort,
            end = coordinates.sysConfigNode.inPort,
            isActive = isTopActive,
            activeColor = cyan
        )
        drawContinuousWire(
            start = coordinates.neuralRouterNode.outPort,
            end = coordinates.hardwareHalNode.inPort,
            isActive = isMidActive,
            activeColor = amber
        )
        drawContinuousWire(
            start = coordinates.neuralRouterNode.outPort,
            end = coordinates.ragAssemblerNode.inPort,
            isActive = isTopActive,
            activeColor = cyan
        )

        // 3. Path C Pass-Through Wire (RAG -> Cloud Inference)
        drawContinuousWire(
            start = coordinates.ragAssemblerNode.outPort,
            end = coordinates.cloudInferenceNode.inPort,
            isActive = isTopActive,
            activeColor = cyan
        )

        // 4. 3-Way Merge Routing (Paths A, B, C -> Compiler)
        drawContinuousWire(
            start = coordinates.sysConfigNode.outPort,
            end = coordinates.compilerNode.inPort,
            isActive = isTopActive,
            activeColor = cyan
        )
        drawContinuousWire(
            start = coordinates.hardwareHalNode.outPort,
            end = coordinates.compilerNode.inPort,
            isActive = isMidActive,
            activeColor = amber
        )
        drawContinuousWire(
            start = coordinates.cloudInferenceNode.outPort,
            end = coordinates.compilerNode.inPort,
            isActive = isTopActive,
            activeColor = cyan
        )

        // 5. Quad-Convergence Funnel to Master Node
        drawContinuousWire(
            start = coordinates.compilerNode.outPort,
            end = coordinates.masterNode.inPort,
            isActive = isTopActive,
            activeColor = cyan
        )
        drawContinuousWire(
            start = coordinates.kineticTrackNode.outPort,
            end = coordinates.masterNode.inPort,
            isActive = isBot1Active,
            activeColor = purple
        )
        drawContinuousWire(
            start = coordinates.vectorTrackNode.outPort,
            end = coordinates.masterNode.inPort,
            isActive = isBot2Active,
            activeColor = purple
        )
    }
}
