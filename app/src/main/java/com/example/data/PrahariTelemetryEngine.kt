package com.example.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.State
import androidx.compose.ui.graphics.Color

enum class MicroNode {
    STANDBY,
    INBOUND_PORT,          // 1. WhatsApp/SMS
    SECURITY_FIREWALL,     // 2. Room DB
    NEURAL_ROUTER,         // 3. Regex Intent Parser
    SYSTEM_CONTROLLER,     // 4A. Local Volume/Mute/Settings
    HARDWARE_HAL,          // 4B. GPS/Camera
    RAG_ASSEMBLER,         // 4C. Chat History Builder
    CLOUD_INFERENCE,       // 4D. Groq/Gemini API
    PAYLOAD_COMPILER,      // 5. Intent/JID Generation
    GHOST_HAND_EXEC,       // 6. Accessibility UI Click
    GC_CLEANUP             // 7. Memory Reset
}

enum class SysNode {
    IDLE, 
    SOURCE_INTERCEPT,
    SECURITY_GATE,
    NEURAL_ROUTING,
    SENSOR_EXECUTION,
    CLOUD_API_CALL,
    DELIVERY_ENGINE,
    GHOST_HAND_ACTION,
    SUCCESS
}

enum class TelecomNode {
    STANDBY,
    INBOUND_RING,         // Call detected via CallScreeningService
    DB_EVALUATION,        // Checking TrustedContactEntity
    THREAT_ANALYSIS,      // Algorithmic spam/whitelist check
    CALL_ACTION_EXEC,     // Responding to telecom framework (Allow/Reject)
    LOG_CLEANUP           // Storing call log & resetting
}

enum class DaemonNode {
    STANDBY,
    SYSTEM_HEARTBEAT,      // Guardian Foreground Service alive & RAM stats
    ENVIRONMENT_HAL,       // Activity Recognition (Driving/Still)
    NOVA_VECTOR_READ,      // Fetching semantic memory
    NOVA_VECTOR_WRITE      // Storing new semantic memory
}

data class DeepTelemetryState(
    val activeNode: MicroNode = MicroNode.STANDBY,
    val inboundData: String = "",
    val authData: String = "",
    val routerData: String = "",
    val sysConfigData: String = "",   // e.g., "Action: VOLUME_MAX | Stream: RING"
    val hardwareData: String = "",    // e.g., "Sensor: FUSED_LOCATION | Acc: 10m"
    val ragData: String = "",
    val cloudData: String = "",       // e.g., "Engine: GROQ-LLaMA | Latency: 320ms"
    val compilerData: String = "",
    val execData: String = ""
)

data class TelecomTelemetryState(
    val activeNode: TelecomNode = TelecomNode.STANDBY,
    val callData: String = "",        // e.g., "Number: +91 9876543210 | Carrier: Jio"
    val dbData: String = "",          // e.g., "Whitelist: FALSE | BlockedList: TRUE"
    val analysisData: String = "",    // e.g., "Spam Probability: 98%"
    val actionData: String = ""       // e.g., "Action: REJECT_CALL | Silenced: TRUE"
)

data class DaemonTelemetryState(
    val activeNode: DaemonNode = DaemonNode.STANDBY,
    val healthData: String = "",      // e.g., "Thread: ACTIVE | RAM: 45MB"
    val motionData: String = "",      // e.g., "State: IN_VEHICLE | Conf: 95%"
    val memoryReadData: String = "",  // e.g., "Fetched: 3 Context Vectors"
    val memoryWriteData: String = ""  // e.g., "Stored Tag: Boss_Preference"
)

object PrahariTelemetryEngine {
    private val _liveState = MutableStateFlow(DeepTelemetryState())
    val liveState: StateFlow<DeepTelemetryState> = _liveState

    private val _telecomState = MutableStateFlow(TelecomTelemetryState())
    val telecomState: StateFlow<TelecomTelemetryState> = _telecomState
    
    private val _daemonState = MutableStateFlow(DaemonTelemetryState())
    val daemonState: StateFlow<DaemonTelemetryState> = _daemonState

    fun updateDaemonState(
        node: DaemonNode, health: String? = null, motion: String? = null, 
        memRead: String? = null, memWrite: String? = null
    ) {
        val curr = _daemonState.value
        _daemonState.value = curr.copy(
            activeNode = node,
            healthData = health ?: curr.healthData, motionData = motion ?: curr.motionData,
            memoryReadData = memRead ?: curr.memoryReadData, memoryWriteData = memWrite ?: curr.memoryWriteData
        )
    }

    fun updateTelecomState(
        node: TelecomNode, call: String? = null, db: String? = null, 
        analysis: String? = null, action: String? = null
    ) {
        val curr = _telecomState.value
        _telecomState.value = curr.copy(
            activeNode = node,
            callData = call ?: curr.callData, dbData = db ?: curr.dbData,
            analysisData = analysis ?: curr.analysisData, actionData = action ?: curr.actionData
        )
    }

    fun updateOmniState(
        node: MicroNode, inbound: String? = null, auth: String? = null, router: String? = null,
        sysConfig: String? = null, hardware: String? = null, rag: String? = null,
        cloud: String? = null, compiler: String? = null, exec: String? = null
    ) {
        val curr = _liveState.value
        _liveState.value = curr.copy(
            activeNode = node,
            inboundData = inbound ?: curr.inboundData, authData = auth ?: curr.authData,
            routerData = router ?: curr.routerData, sysConfigData = sysConfig ?: curr.sysConfigData,
            hardwareData = hardware ?: curr.hardwareData, ragData = rag ?: curr.ragData,
            cloudData = cloud ?: curr.cloudData, compilerData = compiler ?: curr.compilerData,
            execData = exec ?: curr.execData
        )
    }

    fun updateDeepState(
        node: MicroNode, 
        intercept: String? = null, dbFlags: String? = null, parser: String? = null, 
        rag: String? = null, aiTokens: String? = null, latency: String? = null, 
        hardware: String? = null, compiler: String? = null, ghostHand: String? = null,
        routingPath: String? = null
    ) {
        updateOmniState(
            node = node,
            inbound = intercept,
            auth = dbFlags,
            router = if (parser != null || routingPath != null) "${parser ?: ""} | Path: ${routingPath ?: ""}" else null,
            hardware = hardware,
            rag = rag,
            cloud = if (aiTokens != null || latency != null) "Tokens: ${aiTokens ?: ""} | Latency: ${latency ?: ""}" else null,
            compiler = compiler,
            exec = ghostHand
        )
    }

    fun updateState(
        node: SysNode,
        sourceApp: String? = null,
        sender: String? = null,
        payload: String? = null,
        path: String? = null
    ) {
        val mappedNode = when(node) {
            SysNode.IDLE -> MicroNode.STANDBY
            SysNode.SOURCE_INTERCEPT -> MicroNode.INBOUND_PORT
            SysNode.SECURITY_GATE -> MicroNode.SECURITY_FIREWALL
            SysNode.NEURAL_ROUTING -> MicroNode.NEURAL_ROUTER
            SysNode.SENSOR_EXECUTION -> MicroNode.HARDWARE_HAL
            SysNode.CLOUD_API_CALL -> MicroNode.CLOUD_INFERENCE
            SysNode.DELIVERY_ENGINE -> MicroNode.PAYLOAD_COMPILER
            SysNode.GHOST_HAND_ACTION -> MicroNode.GHOST_HAND_EXEC
            SysNode.SUCCESS -> MicroNode.GC_CLEANUP
        }

        val interceptStr = if (sourceApp != null || sender != null) "pkg: ${sourceApp ?: ""} | sender: ${sender ?: ""}" else null
        val parserStr = if (payload != null || path != null) "payload: ${payload ?: ""} | path: ${path ?: ""}" else null

        updateOmniState(
            node = mappedNode,
            inbound = interceptStr,
            router = parserStr,
            hardware = if (mappedNode == MicroNode.HARDWARE_HAL) (path ?: "HAL Active") else null,
            cloud = if (mappedNode == MicroNode.CLOUD_INFERENCE) (path ?: "Groq API Connected") else null,
            compiler = if (mappedNode == MicroNode.PAYLOAD_COMPILER) "Intent Compiled" else null,
            exec = if (mappedNode == MicroNode.GHOST_HAND_EXEC) "GhostHand Executing" else null
        )
    }

    private val _showXRayDialog = mutableStateOf(false)
    val showXRayDialog: State<Boolean> = _showXRayDialog

    private val _xRayTitle = mutableStateOf("")
    val xRayTitle: State<String> = _xRayTitle

    private val _xRayContent = mutableStateOf("")
    val xRayContent: State<String> = _xRayContent

    fun openXRay(title: String, content: String) {
        _xRayTitle.value = title
        _xRayContent.value = content
        _showXRayDialog.value = true
    }

    fun closeXRay() {
        _showXRayDialog.value = false
    }

    fun reset() {
        _liveState.value = DeepTelemetryState() // Resets Top Floor (Messaging)
        _telecomState.value = TelecomTelemetryState() // Resets Middle Floor (Telecom)
        _daemonState.value = DaemonTelemetryState() // Resets Bottom Floor (Core)
        _showXRayDialog.value = false // Closes any open terminal
    }
}
