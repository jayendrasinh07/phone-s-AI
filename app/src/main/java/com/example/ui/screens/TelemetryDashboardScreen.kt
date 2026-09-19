package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.blur
import androidx.compose.runtime.DisposableEffect
import com.example.data.MicroNode
import com.example.data.PrahariTelemetryEngine
import com.example.data.TelecomNode
import com.example.data.TelecomTelemetryState
import com.example.data.DaemonNode
import com.example.data.DaemonTelemetryState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import android.app.Activity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.ui.components.absoluteDraggableNode
import com.example.ui.components.draggableNode

@Composable
fun EnterImmersiveMode() {
    val view = LocalView.current
    val context = LocalContext.current

    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window

        if (window != null) {
            val insetsController = WindowCompat.getInsetsController(window, view)

            // 1. Hide both the Status Bar and the Navigation Bar
            insetsController.hide(WindowInsetsCompat.Type.systemBars())

            // 2. Allow them to temporarily appear when swiping from the edges (Sticky Immersive)
            insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        onDispose {
            // Restore the system bars when leaving this specific dashboard screen
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
}

@Composable
fun HorizontalTelemetryDashboard() {
    EnterImmersiveMode()

    val state by PrahariTelemetryEngine.liveState.collectAsState()
    val tState by PrahariTelemetryEngine.telecomState.collectAsState()
    val dState by PrahariTelemetryEngine.daemonState.collectAsState()

    DisposableEffect(Unit) {
        onDispose {
            PrahariTelemetryEngine.reset()
        }
    }

    // Step 1: Global Coordinate State relative to Parent Workspace
    val nodeBounds = remember { mutableStateMapOf<String, Rect>() }
    var parentCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val sharedPath = remember { Path() }

    fun nodeModifier(id: String): Modifier = Modifier
        .absoluteDraggableNode()
        .onGloballyPositioned { nodeCoords ->
            parentCoords?.let { parent ->
                nodeBounds[id] = parent.localBoundingBoxOf(nodeCoords)
            }
        }

    // State for Zoom (Scale) and Pan (Translation)
    var scale by remember { mutableFloatStateOf(0.7f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF030712), Color(0xFF000000))))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Fixed Header
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "CYBER-GRID: OMNI-ROUTING TOPOLOGY",
                    color = Color(0xFF00FFCC),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    "Pinch to Zoom • Drag Canvas to Pan • Drag Nodes Freely",
                    color = Color.Gray,
                    fontSize = 10.sp
                )
            }

            // Interactive Zoomable Workspace
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clipToBounds()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(0.3f, 3f)
                            offsetX += pan.x * scale
                            offsetY += pan.y * scale
                        }
                    }
            ) {
                // Step 2: Wrap Workspace & Inject Master Canvas
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offsetX,
                            translationY = offsetY
                        )
                        .wrapContentSize(unbounded = true)
                        .padding(32.dp)
                        .onGloballyPositioned { parentCoords = it }
                ) {
                    // 1. THE MASTER DYNAMIC WIRE CANVAS
                    Canvas(modifier = Modifier.matchParentSize()) {
                        fun drawDynamicWire(
                            startId: String, 
                            endId: String, 
                            isActive: Boolean, 
                            activeColor: Color = Color(0xFF00FFCC)
                        ) {
                            val start = nodeBounds[startId]
                            val end = nodeBounds[endId]
                            if (start != null && end != null) {
                                sharedPath.reset()
                                sharedPath.moveTo(start.right, start.center.y)
                                val cpX = start.right + (end.left - start.right) / 2f
                                sharedPath.cubicTo(cpX, start.center.y, cpX, end.center.y, end.left, end.center.y)

                                val wireColor = if (isActive) activeColor else Color(0xFF334155).copy(alpha = 0.8f)
                                
                                drawPath(
                                    path = sharedPath,
                                    color = wireColor,
                                    style = Stroke(
                                        width = if (isActive) 12f else 6f,
                                        pathEffect = PathEffect.cornerPathEffect(16f)
                                    )
                                )
                            }
                        }

                        // Top Floor Wires (Messaging & AI Routing)
                        drawDynamicWire("NODE_1", "NODE_2", state.authData.isNotBlank())
                        drawDynamicWire("NODE_2", "NODE_3", state.routerData.isNotBlank())

                        val isSysActive = state.sysConfigData.isNotBlank()
                        val isHalActive = state.hardwareData.isNotBlank()
                        val isRagActive = state.ragData.isNotBlank()
                        val isCloudActive = state.cloudData.isNotBlank()

                        drawDynamicWire("NODE_3", "NODE_4A", isSysActive)
                        drawDynamicWire("NODE_3", "NODE_4B", isHalActive)
                        drawDynamicWire("NODE_3", "NODE_4C", isRagActive || isCloudActive)

                        drawDynamicWire("NODE_4C", "NODE_4D", isCloudActive)

                        val isCompilerActive = state.compilerData.isNotBlank()
                        drawDynamicWire("NODE_4A", "NODE_5", isCompilerActive && isSysActive)
                        drawDynamicWire("NODE_4B", "NODE_5", isCompilerActive && isHalActive)
                        drawDynamicWire("NODE_4D", "NODE_5", isCompilerActive && isCloudActive)

                        val isExecActive = state.execData.isNotBlank()
                        drawDynamicWire("NODE_5", "NODE_6", isExecActive)
                        drawDynamicWire("NODE_6", "NODE_7", isExecActive)
                        drawDynamicWire("NODE_7", "NODE_MASTER", isExecActive)

                        // Middle Floor Wires (Telecom)
                        val amber = Color(0xFFFF9900)
                        drawDynamicWire("NODE_T1", "NODE_T2", tState.dbData.isNotBlank(), activeColor = amber)
                        drawDynamicWire("NODE_T2", "NODE_T3", tState.analysisData.isNotBlank(), activeColor = amber)
                        drawDynamicWire("NODE_T3", "NODE_T4", tState.actionData.isNotBlank(), activeColor = amber)
                        drawDynamicWire("NODE_T4", "NODE_T5", tState.actionData.isNotBlank(), activeColor = amber)
                        drawDynamicWire("NODE_T5", "NODE_MASTER", tState.actionData.isNotBlank(), activeColor = amber)

                        // Bottom Floor Wires (Daemon & Nova)
                        val fuchsia = Color(0xFFD946EF)
                        drawDynamicWire("NODE_D1", "NODE_D2", dState.motionData.isNotBlank(), activeColor = fuchsia)
                        drawDynamicWire("NODE_D2", "NODE_MASTER", dState.motionData.isNotBlank() || dState.healthData.isNotBlank(), activeColor = fuchsia)

                        drawDynamicWire("NODE_D3", "NODE_D4", dState.memoryWriteData.isNotBlank(), activeColor = fuchsia)
                        drawDynamicWire("NODE_D4", "NODE_MASTER", dState.memoryWriteData.isNotBlank() || dState.memoryReadData.isNotBlank(), activeColor = fuchsia)
                    }

                    // 2. THE NODE GRAPH LAYOUT (Pure nodes, static wires deleted)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(80.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(80.dp),
                            modifier = Modifier.width(IntrinsicSize.Max).height(856.dp)
                        ) {
                            // TOP FLOOR: MESSAGING & AI ROUTING
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(80.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconDeepNode(
                                    title = "1. INBOUND PORT",
                                    icon = Icons.Rounded.Email,
                                    isActive = state.inboundData.isNotBlank() || state.activeNode == MicroNode.INBOUND_PORT,
                                    isCurrentlyProcessing = state.activeNode == MicroNode.INBOUND_PORT,
                                    consoleData = state.inboundData,
                                    fullLog = state.inboundData,
                                    onClick = { PrahariTelemetryEngine.openXRay("INBOUND PORT", state.inboundData) },
                                    modifier = nodeModifier("NODE_1")
                                )

                                IconDeepNode(
                                    title = "2. SECURITY FIREWALL",
                                    icon = Icons.Rounded.Security,
                                    isActive = state.authData.isNotBlank() || state.activeNode == MicroNode.SECURITY_FIREWALL,
                                    isCurrentlyProcessing = state.activeNode == MicroNode.SECURITY_FIREWALL,
                                    consoleData = state.authData,
                                    fullLog = state.authData,
                                    onClick = { PrahariTelemetryEngine.openXRay("SECURITY FIREWALL", state.authData) },
                                    modifier = nodeModifier("NODE_2")
                                )

                                IconDeepNode(
                                    title = "3. NEURAL ROUTER",
                                    icon = Icons.Rounded.AccountTree,
                                    isActive = state.routerData.isNotBlank() || state.activeNode == MicroNode.NEURAL_ROUTER,
                                    isCurrentlyProcessing = state.activeNode == MicroNode.NEURAL_ROUTER,
                                    consoleData = state.routerData,
                                    fullLog = state.routerData,
                                    onClick = { PrahariTelemetryEngine.openXRay("NEURAL ROUTER", state.routerData) },
                                    modifier = nodeModifier("NODE_3")
                                )

                                Column(
                                    verticalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.height(350.dp)
                                ) {
                                    val sysIcon = when {
                                        state.sysConfigData.contains("BLUETOOTH", ignoreCase = true) -> Icons.Rounded.Bluetooth
                                        state.sysConfigData.contains("WIFI", ignoreCase = true) -> Icons.Rounded.Wifi
                                        state.sysConfigData.contains("FLASH", ignoreCase = true) -> Icons.Rounded.FlashlightOn
                                        else -> Icons.Rounded.Settings
                                    }

                                    IconDeepNode(
                                        title = "4A. SYSTEM CONTROLLER",
                                        icon = sysIcon,
                                        isActive = state.sysConfigData.isNotBlank() || state.activeNode == MicroNode.SYSTEM_CONTROLLER,
                                        isCurrentlyProcessing = state.activeNode == MicroNode.SYSTEM_CONTROLLER,
                                        consoleData = state.sysConfigData,
                                        fullLog = "Raw Action Dispatched:\n${state.sysConfigData}\nTarget: Hardware Abstraction Layer",
                                        onClick = { PrahariTelemetryEngine.openXRay("SYSTEM CONTROLLER DETAILS", "Raw Action Dispatched:\n${state.sysConfigData}") },
                                        modifier = nodeModifier("NODE_4A")
                                    )

                                    IconDeepNode(
                                        title = "4B. HARDWARE HAL",
                                        icon = Icons.Rounded.LocationOn,
                                        isActive = state.hardwareData.isNotBlank() || state.activeNode == MicroNode.HARDWARE_HAL,
                                        isCurrentlyProcessing = state.activeNode == MicroNode.HARDWARE_HAL,
                                        consoleData = state.hardwareData,
                                        fullLog = state.hardwareData,
                                        onClick = { PrahariTelemetryEngine.openXRay("HARDWARE HAL", state.hardwareData) },
                                        modifier = nodeModifier("NODE_4B")
                                    )

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(40.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val hasRag = state.ragData.isNotBlank()
                                        val hasCloud = state.cloudData.isNotBlank()

                                        IconDeepNode(
                                            title = "4C. RAG ASSEMBLER",
                                            icon = Icons.Rounded.Storage,
                                            isActive = hasRag || hasCloud || state.activeNode == MicroNode.RAG_ASSEMBLER,
                                            isCurrentlyProcessing = state.activeNode == MicroNode.RAG_ASSEMBLER,
                                            consoleData = when {
                                                hasRag -> state.ragData
                                                hasCloud -> "STATUS: BYPASSED\nRouting direct to Cloud"
                                                else -> ""
                                            },
                                            fullLog = if (hasRag) state.ragData else "RAG Memory Search Skipped. Intent routed directly to Cloud Inference.",
                                            onClick = { PrahariTelemetryEngine.openXRay("RAG ASSEMBLER", if (hasRag) state.ragData else "RAG Memory Search Skipped. Intent routed directly to Cloud Inference.") },
                                            modifier = nodeModifier("NODE_4C")
                                        )

                                        IconDeepNode(
                                            title = "4D. CLOUD INFERENCE",
                                            icon = Icons.Rounded.Cloud,
                                            isActive = hasCloud || state.activeNode == MicroNode.CLOUD_INFERENCE,
                                            isCurrentlyProcessing = state.activeNode == MicroNode.CLOUD_INFERENCE,
                                            consoleData = state.cloudData,
                                            fullLog = state.cloudData,
                                            onClick = { PrahariTelemetryEngine.openXRay("GROQ LLM INFERENCE", state.cloudData) },
                                            modifier = nodeModifier("NODE_4D")
                                        )
                                    }
                                }

                                IconDeepNode(
                                    title = "5. PAYLOAD COMPILER",
                                    icon = Icons.Rounded.Build,
                                    isActive = state.compilerData.isNotBlank() || state.activeNode == MicroNode.PAYLOAD_COMPILER,
                                    isCurrentlyProcessing = state.activeNode == MicroNode.PAYLOAD_COMPILER,
                                    consoleData = state.compilerData,
                                    fullLog = state.compilerData,
                                    onClick = { PrahariTelemetryEngine.openXRay("PAYLOAD COMPILER", state.compilerData) },
                                    modifier = nodeModifier("NODE_5")
                                )

                                IconDeepNode(
                                    title = "6. GHOST HAND (A11Y)",
                                    icon = Icons.Rounded.TouchApp,
                                    isActive = state.execData.isNotBlank() || state.activeNode == MicroNode.GHOST_HAND_EXEC,
                                    isCurrentlyProcessing = state.activeNode == MicroNode.GHOST_HAND_EXEC,
                                    consoleData = state.execData,
                                    fullLog = state.execData,
                                    onClick = { PrahariTelemetryEngine.openXRay("GHOST HAND (A11Y)", state.execData) },
                                    modifier = nodeModifier("NODE_6")
                                )

                                IconDeepNode(
                                    title = "7. GC CLEANUP",
                                    icon = Icons.Rounded.Delete,
                                    isActive = state.execData.isNotBlank() || state.activeNode == MicroNode.GC_CLEANUP,
                                    isCurrentlyProcessing = state.activeNode == MicroNode.GC_CLEANUP,
                                    consoleData = "Memory Cleared",
                                    modifier = nodeModifier("NODE_7")
                                )
                            }

                            // MIDDLE FLOOR: TELECOM & CALL SCREENING
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(80.dp),
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TelecomIconNode(
                                    title = "1. INBOUND RADIO",
                                    icon = Icons.Rounded.Phone,
                                    isActive = tState.callData.isNotBlank() || tState.activeNode == TelecomNode.INBOUND_RING,
                                    isCurrentlyProcessing = tState.activeNode == TelecomNode.INBOUND_RING,
                                    consoleData = tState.callData,
                                    fullLog = tState.callData,
                                    onClick = { PrahariTelemetryEngine.openXRay("INBOUND RADIO", tState.callData) },
                                    modifier = nodeModifier("NODE_T1")
                                )

                                TelecomIconNode(
                                    title = "2. FIREWALL DB",
                                    icon = Icons.Rounded.Storage,
                                    isActive = tState.dbData.isNotBlank() || tState.activeNode == TelecomNode.DB_EVALUATION,
                                    isCurrentlyProcessing = tState.activeNode == TelecomNode.DB_EVALUATION,
                                    consoleData = tState.dbData,
                                    fullLog = tState.dbData,
                                    onClick = { PrahariTelemetryEngine.openXRay("FIREWALL DB", tState.dbData) },
                                    modifier = nodeModifier("NODE_T2")
                                )

                                TelecomIconNode(
                                    title = "3. THREAT ANALYSIS",
                                    icon = Icons.Rounded.Security,
                                    isActive = tState.analysisData.isNotBlank() || tState.activeNode == TelecomNode.THREAT_ANALYSIS,
                                    isCurrentlyProcessing = tState.activeNode == TelecomNode.THREAT_ANALYSIS,
                                    consoleData = tState.analysisData,
                                    fullLog = tState.analysisData,
                                    onClick = { PrahariTelemetryEngine.openXRay("THREAT ANALYSIS", tState.analysisData) },
                                    modifier = nodeModifier("NODE_T3")
                                )

                                TelecomIconNode(
                                    title = "4. TELECOM ACTION",
                                    icon = Icons.Rounded.CallEnd,
                                    isActive = tState.actionData.isNotBlank() || tState.activeNode == TelecomNode.CALL_ACTION_EXEC,
                                    isCurrentlyProcessing = tState.activeNode == TelecomNode.CALL_ACTION_EXEC,
                                    consoleData = tState.actionData,
                                    fullLog = tState.actionData,
                                    onClick = { PrahariTelemetryEngine.openXRay("TELECOM ACTION", tState.actionData) },
                                    modifier = nodeModifier("NODE_T4")
                                )

                                TelecomIconNode(
                                    title = "5. GC & LOG",
                                    icon = Icons.Rounded.Delete,
                                    isActive = tState.actionData.isNotBlank() || tState.activeNode == TelecomNode.LOG_CLEANUP,
                                    isCurrentlyProcessing = tState.activeNode == TelecomNode.LOG_CLEANUP,
                                    consoleData = "Call Log Saved",
                                    modifier = nodeModifier("NODE_T5")
                                )
                            }

                            // BOTTOM FLOOR: CORE DAEMON & NOVA MEMORY
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(80.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    DaemonIconNode(
                                        title = "1. GUARDIAN HEARTBEAT",
                                        icon = Icons.Rounded.Favorite,
                                        isActive = dState.healthData.isNotBlank() || dState.activeNode == DaemonNode.SYSTEM_HEARTBEAT,
                                        isCurrentlyProcessing = dState.activeNode == DaemonNode.SYSTEM_HEARTBEAT,
                                        consoleData = dState.healthData,
                                        fullLog = dState.healthData,
                                        onClick = { PrahariTelemetryEngine.openXRay("GUARDIAN HEARTBEAT", dState.healthData) },
                                        modifier = nodeModifier("NODE_D1")
                                    )

                                    DaemonIconNode(
                                        title = "2. KINETIC HAL (MOTION)",
                                        icon = Icons.Rounded.DirectionsRun,
                                        isActive = dState.motionData.isNotBlank() || dState.activeNode == DaemonNode.ENVIRONMENT_HAL,
                                        isCurrentlyProcessing = dState.activeNode == DaemonNode.ENVIRONMENT_HAL,
                                        consoleData = dState.motionData,
                                        fullLog = dState.motionData,
                                        onClick = { PrahariTelemetryEngine.openXRay("KINETIC HAL", dState.motionData) },
                                        modifier = nodeModifier("NODE_D2")
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(80.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    DaemonIconNode(
                                        title = "1. NOVA VECTOR READ",
                                        icon = Icons.Rounded.AutoGraph,
                                        isActive = dState.memoryReadData.isNotBlank() || dState.activeNode == DaemonNode.NOVA_VECTOR_READ,
                                        isCurrentlyProcessing = dState.activeNode == DaemonNode.NOVA_VECTOR_READ,
                                        consoleData = dState.memoryReadData,
                                        fullLog = dState.memoryReadData,
                                        onClick = { PrahariTelemetryEngine.openXRay("NOVA MEMORY VECTORS", dState.memoryReadData) },
                                        modifier = nodeModifier("NODE_D3")
                                    )

                                    DaemonIconNode(
                                        title = "2. NOVA VECTOR WRITE",
                                        icon = Icons.Rounded.Memory,
                                        isActive = dState.memoryWriteData.isNotBlank() || dState.activeNode == DaemonNode.NOVA_VECTOR_WRITE,
                                        isCurrentlyProcessing = dState.activeNode == DaemonNode.NOVA_VECTOR_WRITE,
                                        consoleData = dState.memoryWriteData,
                                        fullLog = dState.memoryWriteData,
                                        onClick = { PrahariTelemetryEngine.openXRay("NOVA VECTOR WRITE", dState.memoryWriteData) },
                                        modifier = nodeModifier("NODE_D4")
                                    )
                                }
                            }
                        }

                        // MASTER DAEMON CORE NODE
                        MasterDaemonCoreNode(
                            isActive = state.activeNode == MicroNode.STANDBY,
                            modifier = nodeModifier("NODE_MASTER")
                        )
                    }
                }
            }
        }

        HolographicDataHUD(
            isVisible = PrahariTelemetryEngine.showXRayDialog.value,
            title = PrahariTelemetryEngine.xRayTitle.value,
            content = PrahariTelemetryEngine.xRayContent.value,
            onClose = { PrahariTelemetryEngine.closeXRay() }
        )
    }
}

@Composable
fun HolographicDataHUD(
    isVisible: Boolean,
    title: String,
    content: String,
    onClose: () -> Unit
) {
    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(tween(300)) + scaleIn(spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow), initialScale = 0.8f),
        exit = fadeOut(tween(200)) + scaleOut(targetScale = 0.9f)
    ) {
        // 1. Full Screen Dark Dimmer (No Blur)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xD9000000)) // 85% Black for deep contrast
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onClose() },
            contentAlignment = Alignment.Center
        ) {
            // 2. The Sharp Glass Panel
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.65f) 
                    .fillMaxHeight(0.85f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFA0B1120)) // Solid Deep Slate Blue for max text readability
                    .border(1.5.dp, Color(0xFF00FFCC), RoundedCornerShape(16.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {} // Consume clicks inside the panel
                    .padding(24.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(), 
                    horizontalArrangement = Arrangement.SpaceBetween, 
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, color = Color(0xFF00FFCC), fontSize = 16.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                    androidx.compose.material3.IconButton(onClick = onClose) {
                        Icon(androidx.compose.material.icons.Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                }
                
                Spacer(modifier = Modifier.height(12.dp))
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0x4000FFCC)))
                Spacer(modifier = Modifier.height(16.dp))

                // Scrollable Sharp Text Content
                val scrollState = rememberScrollState()
                Column(modifier = Modifier.fillMaxSize().verticalScroll(scrollState)) {
                    Text(
                        text = content, 
                        color = Color(0xFFE2E8F0), // Off-white for less eye strain
                        fontSize = 11.sp, 
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 18.sp
                    )
                }
            }
        }
    }
}

@Composable
fun IconDeepNode(
    title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, 
    isActive: Boolean, isCurrentlyProcessing: Boolean = false, 
    consoleData: String, fullLog: String = "", onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    activeColor: Color = Color(0xFF00FFCC)
) {
    val targetBorderColor = if (isActive) activeColor else Color(0xFF1E293B)
    val targetBgColor = if (isActive) activeColor else Color(0xFFFFFFFF)
    val targetContentColor = if (isActive) activeColor else Color.Gray

    val animatedBorderColor by animateColorAsState(targetValue = targetBorderColor, animationSpec = tween(500))
    val animatedBgColor by animateColorAsState(targetValue = targetBgColor, animationSpec = tween(500))
    val animatedContentColor by animateColorAsState(targetValue = targetContentColor, animationSpec = tween(300))

    val transition = rememberInfiniteTransition()
    val pulsePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        )
    )

    val mathematicalAlpha = if (isCurrentlyProcessing) (0.5f + 0.5f * kotlin.math.sin(pulsePhase)) else 1f

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val scalePressed by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
    )

    val animatedScale by animateFloatAsState(
        targetValue = if (isCurrentlyProcessing) 1.05f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        )
    )

    val glassBg = Brush.linearGradient(
        colors = listOf(
            animatedBgColor.copy(alpha = 0.15f),
            Color.Transparent
        )
    )

    Column(
        modifier = modifier
            .width(240.dp)
            .height(110.dp)
            .graphicsLayer { 
                scaleX = scalePressed * animatedScale
                scaleY = scalePressed * animatedScale
                alpha = mathematicalAlpha
                shadowElevation = if (isActive) 24.dp.toPx() else 0f
                ambientShadowColor = animatedBorderColor
                spotShadowColor = animatedBorderColor
            }
            .clip(RoundedCornerShape(16.dp))
            .background(glassBg)
            .border(
                width = if (isActive) 1.5.dp else 0.5.dp, 
                brush = Brush.linearGradient(listOf(animatedBorderColor.copy(alpha = 0.8f), Color.Transparent)), 
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = fullLog.isNotEmpty()
            ) { 
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick?.invoke() 
            }
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(imageVector = icon, contentDescription = null, tint = animatedContentColor, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(title, color = if (isActive) Color.White else Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Box(modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp)) {
            Text(
                consoleData.ifEmpty { "awaiting_telemetry..." }, 
                color = animatedContentColor, 
                fontSize = 9.sp, 
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
fun TelecomIconNode(
    title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, 
    isActive: Boolean, isCurrentlyProcessing: Boolean = false, 
    consoleData: String, fullLog: String = "", onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val targetBorderColor = if (isActive) Color(0xFFFF9900) else Color(0xFF332200)
    val targetBgColor = if (isActive) Color(0xFFFF9900) else Color(0xFFFFFFFF)
    val targetContentColor = if (isActive) Color(0xFFFFB347) else Color(0xFF664400)

    val animatedBorderColor by animateColorAsState(targetValue = targetBorderColor, animationSpec = tween(500))
    val animatedBgColor by animateColorAsState(targetValue = targetBgColor, animationSpec = tween(500))
    val animatedContentColor by animateColorAsState(targetValue = targetContentColor, animationSpec = tween(300))

    val transition = rememberInfiniteTransition()
    val pulsePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        )
    )

    val mathematicalAlpha = if (isCurrentlyProcessing) (0.5f + 0.5f * kotlin.math.sin(pulsePhase)) else 1f

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val scalePressed by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
    )

    val animatedScale by animateFloatAsState(
        targetValue = if (isCurrentlyProcessing) 1.05f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        )
    )

    val glassBg = Brush.linearGradient(
        colors = listOf(
            animatedBgColor.copy(alpha = 0.15f),
            Color.Transparent
        )
    )

    Column(
        modifier = modifier
            .width(240.dp)
            .height(110.dp)
            .graphicsLayer { 
                scaleX = scalePressed * animatedScale
                scaleY = scalePressed * animatedScale
                alpha = mathematicalAlpha
                shadowElevation = if (isActive) 24.dp.toPx() else 0f
                ambientShadowColor = animatedBorderColor
                spotShadowColor = animatedBorderColor
            }
            .clip(RoundedCornerShape(16.dp))
            .background(glassBg)
            .border(
                width = if (isActive) 1.5.dp else 0.5.dp, 
                brush = Brush.linearGradient(listOf(animatedBorderColor.copy(alpha = 0.8f), Color.Transparent)), 
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = fullLog.isNotEmpty()
            ) { 
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick?.invoke() 
            }
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Icon(imageVector = icon, contentDescription = null, tint = animatedContentColor, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(title, color = if (isActive) Color.White else Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Box(modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp)) {
            Text(consoleData.ifEmpty { "awaiting_telemetry..." }, color = animatedContentColor, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
fun TelecomNodeLink(isActive: Boolean, label: String, modifier: Modifier = Modifier.width(100.dp)) {
    val wireColor = if (isActive) Color(0xFFFF9900) else Color(0xFF334155).copy(alpha = 0.8f)
    Box(contentAlignment = Alignment.Center, modifier = modifier.height(24.dp)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val y = size.height / 2f
            drawLine(
                color = wireColor, 
                start = Offset(-10f, y), 
                end = Offset(size.width + 10f, y), 
                strokeWidth = if (isActive) 16f else 8f
            )
        }
        Text(
            text = label, 
            color = if (isActive) wireColor else Color.DarkGray, 
            fontSize = 7.sp, 
            fontFamily = FontFamily.Monospace, 
            fontWeight = FontWeight.Bold,
            modifier = Modifier.offset(y = (-16).dp)
        )
    }
}

@Composable
fun BezierNodeLink(isActive: Boolean, label: String, modifier: Modifier = Modifier.width(120.dp)) {
    val wireColor = if (isActive) Color(0xFF00FFCC) else Color(0xFF334155).copy(alpha = 0.8f)
    
    // Using Box to ensure the Canvas is geometrically centered and untouched by the Text
    Box(
        contentAlignment = Alignment.Center, 
        modifier = modifier.height(24.dp) // Fixed height to guarantee absolute center
    ) {
        // 1. The Wire - Bleeds -10f to +10f to overlap nodes smoothly
        Canvas(modifier = Modifier.fillMaxSize()) {
            val y = size.height / 2f
            drawLine(
                color = wireColor, 
                start = Offset(-10f, y), 
                end = Offset(size.width + 10f, y), 
                strokeWidth = if (isActive) 16f else 8f
            )
        }
        
        // 2. The Floating Label - Offset upwards so it doesn't push the wire down
        Text(
            text = label, 
            color = if (isActive) wireColor else Color.DarkGray, 
            fontSize = 8.sp, 
            fontFamily = FontFamily.Monospace, 
            fontWeight = FontWeight.Bold,
            modifier = Modifier.offset(y = (-16).dp) // Float above the wire
        )
    }
}

@Composable
fun LabeledNodeLink(isActive: Boolean, label: String, modifier: Modifier = Modifier.width(100.dp)) {
    BezierNodeLink(isActive = isActive, label = label, modifier = modifier)
}

@Composable
fun DaemonIconNode(
    title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, 
    isActive: Boolean, isCurrentlyProcessing: Boolean = false, 
    consoleData: String, fullLog: String = "", onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val targetBorderColor = if (isActive) Color(0xFFD946EF) else Color(0xFF3B0764) // Neon Fuchsia / Deep Purple
    val targetBgColor = if (isActive) Color(0xFFD946EF) else Color(0xFFFFFFFF)
    val targetContentColor = if (isActive) Color(0xFFF0ABFC) else Color(0xFF9333EA)

    val animatedBorderColor by animateColorAsState(targetValue = targetBorderColor, animationSpec = tween(500))
    val animatedBgColor by animateColorAsState(targetValue = targetBgColor, animationSpec = tween(500))
    val animatedContentColor by animateColorAsState(targetValue = targetContentColor, animationSpec = tween(300))

    val transition = rememberInfiniteTransition()
    val pulsePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        )
    )

    val mathematicalAlpha = if (isCurrentlyProcessing) (0.5f + 0.5f * kotlin.math.sin(pulsePhase)) else 1f

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val scalePressed by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
    )

    val animatedScale by animateFloatAsState(
        targetValue = if (isCurrentlyProcessing) 1.05f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        )
    )

    val glassBg = Brush.linearGradient(
        colors = listOf(
            animatedBgColor.copy(alpha = 0.15f),
            Color.Transparent
        )
    )

    Column(
        modifier = modifier
            .width(240.dp)
            .height(110.dp)
            .graphicsLayer { 
                scaleX = scalePressed * animatedScale
                scaleY = scalePressed * animatedScale
                alpha = mathematicalAlpha
                shadowElevation = if (isActive) 24.dp.toPx() else 0f
                ambientShadowColor = animatedBorderColor
                spotShadowColor = animatedBorderColor
            }
            .clip(RoundedCornerShape(16.dp))
            .background(glassBg)
            .border(
                width = if (isActive) 1.5.dp else 0.5.dp, 
                brush = Brush.linearGradient(listOf(animatedBorderColor.copy(alpha = 0.8f), Color.Transparent)), 
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = fullLog.isNotEmpty()
            ) { 
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick?.invoke() 
            }
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Icon(imageVector = icon, contentDescription = null, tint = animatedContentColor, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(title, color = if (isActive) Color.White else Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Box(modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp)) {
            Text(consoleData.ifEmpty { "awaiting_telemetry..." }, color = animatedContentColor, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
fun DaemonNodeLink(isActive: Boolean, label: String, modifier: Modifier = Modifier.width(100.dp)) {
    val wireColor = if (isActive) Color(0xFFD946EF) else Color(0xFF334155).copy(alpha = 0.8f)
    Box(contentAlignment = Alignment.Center, modifier = modifier.height(24.dp)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val y = size.height / 2f
            drawLine(
                color = wireColor, 
                start = Offset(-10f, y), 
                end = Offset(size.width + 10f, y), 
                strokeWidth = if (isActive) 16f else 8f
            )
        }
        Text(
            text = label, 
            color = if (isActive) wireColor else Color.DarkGray, 
            fontSize = 7.sp, 
            fontFamily = FontFamily.Monospace, 
            fontWeight = FontWeight.Bold,
            modifier = Modifier.offset(y = (-16).dp)
        )
    }
}

@Composable
fun AutoExtensionWire(isActive: Boolean, modifier: Modifier, activeColor: Color) {
    // Increased base visibility for inactive state (alpha 0.8f)
    val wireColor = if (isActive) activeColor else Color(0xFF334155).copy(alpha = 0.8f)
    
    Box(contentAlignment = Alignment.Center, modifier = modifier.height(24.dp)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val y = size.height / 2f
            // THE FIX: Bleed the line -15f to left and +15f to right to overlap and close all gaps
            drawLine(
                color = wireColor, 
                start = Offset(-15f, y), 
                end = Offset(size.width + 15f, y), 
                strokeWidth = if (isActive) 16f else 8f // Heavy gauge thickness
            )
        }
    }
}

@Composable
fun MasterConvergenceFunnel(
    isTopActive: Boolean, 
    isMidActive: Boolean, 
    isBot1Active: Boolean, // Track 1 of Bottom Floor
    isBot2Active: Boolean, // Track 2 of Bottom Floor
    modifier: Modifier = Modifier.width(180.dp).height(856.dp) // Locked exact math height
) {
    val density = LocalDensity.current
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Flawless Absolute Y-Centers for all 4 incoming tracks
        // Based on: Top(350) + Gap(80) + Mid(110) + Gap(80) + Bot1(110) + Gap(16) + Bot2(110) = 856dp
        val topY = with(density) { 175.dp.toPx() } // Center of 350dp top row
        val centerY = with(density) { 485.dp.toPx() } // Center of mid row
        val bot1Y = with(density) { 675.dp.toPx() } // Center of Bot1 row
        val bot2Y = with(density) { 801.dp.toPx() } // Center of Bot2 row
        
        val endY = h / 2f
        val endX = w + 15f // Bleed right into the Master Node

        fun drawFunnelWire(startY: Float, isActive: Boolean, activeColor: Color) {
            val wireColor = if (isActive) activeColor else Color(0xFF334155).copy(alpha = 0.8f)
            val path = Path().apply {
                moveTo(-15f, startY) // Bleed left to catch the AutoExtensionWire
                cubicTo(w * 0.4f, startY, w * 0.4f, endY, endX, endY)
            }
            drawPath(
                path = path, 
                color = wireColor, 
                style = Stroke(width = if (isActive) 16f else 8f, pathEffect = PathEffect.cornerPathEffect(16f))
            )
        }

        // Draw all 4 connecting curves
        drawFunnelWire(topY, isTopActive, Color(0xFF00FFCC)) // Cyan
        drawFunnelWire(centerY, isMidActive, Color(0xFFF59E0B)) // Amber
        drawFunnelWire(bot1Y, isBot1Active, Color(0xFFD946EF)) // Purple Top
        drawFunnelWire(bot2Y, isBot2Active, Color(0xFFD946EF)) // Purple Bottom
    }
}

@Composable
fun MasterDaemonCoreNode(
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val targetBorderColor = if (isActive) Color(0xFF00FFCC) else Color(0xFF1E293B)
    val targetBgColor = if (isActive) Color(0xFF00FFCC) else Color(0xFF0F172A)
    val targetContentColor = if (isActive) Color(0xFF00FFCC) else Color(0xFF64748B)

    val animatedBorderColor by animateColorAsState(targetValue = targetBorderColor, animationSpec = tween(500))
    val animatedBgColor by animateColorAsState(targetValue = targetBgColor, animationSpec = tween(500))
    val animatedContentColor by animateColorAsState(targetValue = targetContentColor, animationSpec = tween(300))

    val transition = rememberInfiniteTransition()
    val pulsePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        )
    )

    val mathematicalAlpha = if (isActive) (0.85f + 0.15f * kotlin.math.sin(pulsePhase)) else 1f

    val animatedScale by animateFloatAsState(
        targetValue = if (isActive) 1.03f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        )
    )

    val glassBg = Brush.linearGradient(
        colors = listOf(
            animatedBgColor.copy(alpha = 0.2f),
            Color(0xFF090D16).copy(alpha = 0.95f)
        )
    )

    Column(
        modifier = modifier
            .width(280.dp)
            .graphicsLayer { 
                scaleX = animatedScale
                scaleY = animatedScale
                alpha = mathematicalAlpha
                shadowElevation = if (isActive) 24.dp.toPx() else 0f
                ambientShadowColor = animatedBorderColor
                spotShadowColor = animatedBorderColor
            }
            .clip(RoundedCornerShape(16.dp))
            .background(glassBg)
            .border(
                width = if (isActive) 2.dp else 1.dp, 
                brush = Brush.linearGradient(
                    colors = listOf(
                        animatedBorderColor,
                        animatedBorderColor.copy(alpha = 0.3f)
                    )
                ), 
                shape = RoundedCornerShape(16.dp)
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top Section: Icon & Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(animatedBorderColor.copy(alpha = 0.15f))
                    .border(1.dp, animatedBorderColor.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            ) {
                Icon(
                    imageVector = Icons.Rounded.Memory, 
                    contentDescription = "Master Standby Core", 
                    tint = animatedContentColor, 
                    modifier = Modifier.size(26.dp)
                )
            }

            Column {
                Text(
                    text = "PRAHARI DAEMON", 
                    color = Color.White, 
                    fontSize = 13.sp, 
                    fontWeight = FontWeight.Black, 
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.5.sp
                )
                Text(
                    text = "MASTER STANDBY CORE", 
                    color = animatedContentColor, 
                    fontSize = 9.sp, 
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        // Divider
        HorizontalDivider(
            color = Color(0xFF00FFCC).copy(alpha = 0.3f),
            thickness = 1.dp
        )

        // Bottom Section: Technical Telemetry Grid
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF020617).copy(alpha = 0.8f))
                .padding(10.dp)
        ) {
            TelemetryRow(label = "SYS_CPU  ", value = "0%", valueColor = Color(0xFF00FFCC))
            TelemetryRow(label = "SYS_RAM  ", value = "IDLE", valueColor = Color(0xFF00FFCC))
            TelemetryRow(label = "WAKELOCK ", value = "RELEASED", valueColor = Color(0xFF38BDF8))
        }
    }
}

@Composable
private fun TelemetryRow(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "[ $label ]",
            color = Color(0xFF64748B),
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = ": $value",
            color = valueColor,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun TriForkWire(
    isTopActive: Boolean, 
    isMidActive: Boolean, 
    isBotActive: Boolean, 
    modifier: Modifier = Modifier.width(60.dp).height(350.dp)
) {
    val density = LocalDensity.current
    Canvas(modifier = modifier) {
        val w = size.width
        
        // Locked Geometric Centers
        val topY = with(density) { 55.dp.toPx() }
        val centerY = with(density) { 175.dp.toPx() }
        val bottomY = with(density) { 295.dp.toPx() }

        fun drawWire(endY: Float, isActive: Boolean) {
            val wireColor = if (isActive) Color(0xFF00FFCC) else Color(0xFF334155).copy(alpha = 0.8f)
            val path = Path().apply {
                moveTo(-10f, centerY) // Bleed left
                cubicTo(w * 0.5f, centerY, w * 0.5f, endY, w + 10f, endY) // Bleed right
            }
            drawPath(path = path, color = wireColor, style = Stroke(width = if (isActive) 16f else 8f, pathEffect = PathEffect.cornerPathEffect(16f)))
        }

        drawWire(topY, isTopActive)
        drawWire(centerY, isMidActive)
        drawWire(bottomY, isBotActive)
    }
}

@Composable
fun TriMergeWire(
    isTopActive: Boolean, 
    isMidActive: Boolean, 
    isBotActive: Boolean, 
    modifier: Modifier = Modifier.width(60.dp).height(350.dp)
) {
    val density = LocalDensity.current
    Canvas(modifier = modifier) {
        val w = size.width
        
        // Locked Geometric Centers
        val topY = with(density) { 55.dp.toPx() }
        val centerY = with(density) { 175.dp.toPx() }
        val bottomY = with(density) { 295.dp.toPx() }

        fun drawWire(startY: Float, isActive: Boolean) {
            val wireColor = if (isActive) Color(0xFF00FFCC) else Color(0xFF334155).copy(alpha = 0.8f)
            val path = Path().apply {
                moveTo(-10f, startY) // Bleed left
                cubicTo(w * 0.5f, startY, w * 0.5f, centerY, w + 10f, centerY) // Bleed right
            }
            drawPath(path = path, color = wireColor, style = Stroke(width = if (isActive) 16f else 8f, pathEffect = PathEffect.cornerPathEffect(16f)))
        }

        drawWire(topY, isTopActive)
        drawWire(centerY, isMidActive)
        drawWire(bottomY, isBotActive)
    }
}
