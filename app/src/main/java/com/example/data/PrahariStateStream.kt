package com.example.data

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class MessageNodeState {
    STANDBY,
    NODE_1_INGESTION,    // Intercepted & Checking DB
    NODE_2_ROUTING,      // Regex / Groq AI Processing
    NODE_3_DELIVERY,     // Firing PendingIntent / SmsManager / Camera Intent
    COMPLETED            // Done, fading out
}

object PrahariStateStream {
    private val _messageState = MutableStateFlow(MessageNodeState.STANDBY)
    val messageState: StateFlow<MessageNodeState> = _messageState

    fun updateState(newState: MessageNodeState) {
        _messageState.value = newState
    }
}

@Composable
fun LiveMessageTrackerHUD() {
    val currentState by PrahariStateStream.messageState.collectAsState()

    if (currentState == MessageNodeState.STANDBY) return // Hide when inactive (Zero-drain UI)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0x99000000)) // Translucent black background
            .padding(12.dp)
    ) {
        Text("SYSTEM TELEMETRY: LIVE", color = Color.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TrackerNode("1. INGEST", isActive = currentState.ordinal >= MessageNodeState.NODE_1_INGESTION.ordinal)
            ConnectorLine(isActive = currentState.ordinal >= MessageNodeState.NODE_2_ROUTING.ordinal)
            
            TrackerNode("2. ROUTE", isActive = currentState.ordinal >= MessageNodeState.NODE_2_ROUTING.ordinal)
            ConnectorLine(isActive = currentState.ordinal >= MessageNodeState.NODE_3_DELIVERY.ordinal)
            
            TrackerNode("3. EXECUTE", isActive = currentState.ordinal >= MessageNodeState.NODE_3_DELIVERY.ordinal)
        }
    }
}

@Composable
fun TrackerNode(label: String, isActive: Boolean) {
    val nodeColor = if (isActive) Color.Green else Color.DarkGray
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(nodeColor)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = label, color = nodeColor, fontSize = 8.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun RowScope.ConnectorLine(isActive: Boolean) {
    val lineColor = if (isActive) Color.Green else Color.DarkGray
    Box(
        modifier = Modifier
            .weight(1f)
            .height(2.dp)
            .background(lineColor)
    )
}
