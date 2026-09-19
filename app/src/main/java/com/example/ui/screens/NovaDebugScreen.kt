package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ChatMessage
import com.example.data.NovaLocalBrain
import com.example.data.NovaRagCoordinator
import com.example.data.db.AppDatabase
import com.example.data.db.NovaMemoryEntity
import com.example.ui.NovaViewModel
import com.example.util.ChatStorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovaDebugScreen(
    onNavigateBack: () -> Unit,
    novaViewModel: NovaViewModel = viewModel()
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()
    val recentMemories by novaViewModel.recentMemories.collectAsState()
    val isNovaInjectionEnabled by novaViewModel.isNovaInjectionEnabled.collectAsState()

    val ragCoordinator = remember(context) {
        val db = AppDatabase.getDatabase(context)
        NovaRagCoordinator(
            memoryDao = db.novaMemoryDao(),
            context = context
        )
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Chat, 1 = Vault Memories
    var userInput by remember { mutableStateOf("") }
    val chatMessages = remember { mutableStateListOf<ChatMessage>() }
    var isGenerating by remember { mutableStateOf(false) }
    var showCoreMemoryDialog by remember { mutableStateOf(false) }
    var showOfflineCommands by remember { mutableStateOf(false) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val success = com.example.data.NovaVectorEngine.importModelFromFile(context, uri)
            if (success) {
                Toast.makeText(context, "Vector Model Imported Successfully! 🚀", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Failed to import model", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Load persisted chat history on launch
    LaunchedEffect(Unit) {
        if (chatMessages.isEmpty()) {
            chatMessages.addAll(ChatStorageManager.loadChats(context))
        }
    }

    // Save chats whenever chatMessages is updated
    LaunchedEffect(chatMessages.size, chatMessages.lastOrNull()?.text) {
        if (chatMessages.isNotEmpty()) {
            ChatStorageManager.saveChats(context, chatMessages)
        }
    }

    val chatListState = rememberLazyListState()
    val dateFormat = remember { SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault()) }

    // Visual Palette
    val baseBackground = Color(0xFF0B0F17)
    val cyanAccent = Color(0xFF00E5FF)
    val purpleAccent = Color(0xFF7C4DFF)
    val textPrimary = Color.White
    val textSecondary = Color(0xFF8A93A3)
    val glassCardBg = Color(0x12FFFFFF)
    val glassCardBorder = Color(0x20FFFFFF)

    // Smooth Auto-scroll on chat message changes or generation updates
    LaunchedEffect(chatMessages.size, chatMessages.lastOrNull()) {
        if (chatMessages.isNotEmpty()) {
            chatListState.animateScrollToItem(chatMessages.size - 1)
        }
    }

    fun handleSendQuery(queryText: String) {
        val trimmed = queryText.trim()
        if (trimmed.isEmpty() || isGenerating) return

        chatMessages.add(ChatMessage(text = trimmed, isUser = true))
        userInput = ""
        chatMessages.add(ChatMessage(text = "Thinking...", isUser = false, source = null))
        val novaMessageIndex = chatMessages.size - 1

        coroutineScope.launch(Dispatchers.IO) {
            isGenerating = true
            try {
                ragCoordinator.askNova(trimmed).collect { resultMessage ->
                    withContext(Dispatchers.Main) {
                        chatMessages[novaMessageIndex] = resultMessage
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    chatMessages[novaMessageIndex] = ChatMessage(
                        text = "⚠️ Error generating response: ${e.message}",
                        isUser = false,
                        source = "⚡ Vault"
                    )
                }
            } finally {
                withContext(Dispatchers.Main) {
                    isGenerating = false
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(baseBackground)
    ) {
        // Ambient background glow
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(purpleAccent.copy(alpha = 0.15f), Color.Transparent),
                    center = Offset(size.width * 0.2f, size.height * 0.2f),
                    radius = size.width * 0.8f
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(cyanAccent.copy(alpha = 0.12f), Color.Transparent),
                    center = Offset(size.width * 0.8f, size.height * 0.7f),
                    radius = size.width * 0.7f
                )
            )
        }

        Scaffold(
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    // Top Row Navigation
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = textPrimary
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp)
                        ) {
                            Text(
                                text = "NOVA Subconscious Vault",
                                color = textPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Hybrid RAG AI Engine (Groq + Local Vault)",
                                color = textSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (selectedTab == 0) {
                                IconButton(onClick = {
                                    if (chatMessages.isNotEmpty()) {
                                        val fullTranscript = chatMessages.joinToString("\n\n") { message ->
                                            val sender = if (message.isUser) "You" else "NOVA"
                                            "$sender: ${message.text}"
                                        }
                                        clipboardManager.setText(AnnotatedString(fullTranscript))
                                        Toast.makeText(context, "Entire chat copied!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "Chat is empty", Toast.LENGTH_SHORT).show()
                                    }
                                }) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copy Entire Chat",
                                        tint = cyanAccent
                                    )
                                }
                                IconButton(onClick = {
                                    chatMessages.clear()
                                    novaViewModel.clearChatHistory(context)
                                    Toast.makeText(context, "Chat history cleared 🗑️", Toast.LENGTH_SHORT).show()
                                }) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Clear Chat",
                                        tint = Color.Red.copy(alpha = 0.8f)
                                    )
                                }
                            }
                            Button(
                                onClick = { showCoreMemoryDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = cyanAccent.copy(alpha = 0.25f)),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Inject Core",
                                    tint = cyanAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = "Inject Core",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Privacy Switch & Navigation Tabs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(glassCardBg)
                            .border(1.dp, glassCardBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Section Tabs
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf("💬 RAG AI", "🧠 Vault (${recentMemories.size})").forEachIndexed { idx, label ->
                                val isSel = selectedTab == idx
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSel) cyanAccent.copy(alpha = 0.2f) else Color.Transparent)
                                        .clickable { selectedTab = idx }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = label,
                                        color = if (isSel) cyanAccent else textSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }

                        // Switch
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Cloud",
                                color = if (isNovaInjectionEnabled) Color(0xFF00E676) else textSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Switch(
                                checked = isNovaInjectionEnabled,
                                onCheckedChange = { enabled ->
                                    novaViewModel.toggleNovaInjection(enabled)
                                    val msg = if (enabled) "AI Cloud Injection Enabled 🟢" else "AI Cloud Injection Disabled (Privacy Gate Active) 🔴"
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.scale(0.8f),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = Color(0xFF00E676),
                                    uncheckedThumbColor = textSecondary,
                                    uncheckedTrackColor = Color(0x30FFFFFF)
                                )
                            )
                        }
                    }
                }
            },
            bottomBar = {
                if (selectedTab == 0) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding(),
                        color = Color(0xFF0F1523),
                        tonalElevation = 8.dp
                    ) {
                        // Sticky Chat Input Bar - Always Enabled
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = userInput,
                                onValueChange = { userInput = it },
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(24.dp)),
                                placeholder = {
                                    Text(
                                        text = "Ask NOVA about your vault...",
                                        color = textSecondary,
                                        fontSize = 13.sp
                                    )
                                },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color(0x1A00E5FF),
                                    unfocusedContainerColor = Color(0x12FFFFFF),
                                    focusedBorderColor = cyanAccent,
                                    unfocusedBorderColor = glassCardBorder,
                                    focusedTextColor = textPrimary,
                                    unfocusedTextColor = textPrimary
                                ),
                                shape = RoundedCornerShape(24.dp)
                            )

                            val isSendEnabled = userInput.isNotBlank() && !isGenerating
                            IconButton(
                                onClick = { handleSendQuery(userInput) },
                                enabled = isSendEnabled,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSendEnabled) cyanAccent else Color(0x20FFFFFF)
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send",
                                    tint = if (isSendEnabled) Color.Black else textSecondary
                                )
                            }
                        }
                    }
                }
            },
            containerColor = Color.Transparent
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                // Privacy Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isNovaInjectionEnabled) Color(0x2000E676) else Color(0x20FF5252))
                        .border(
                            1.dp,
                            if (isNovaInjectionEnabled) Color(0x6000E676) else Color(0x60FF5252),
                            RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (isNovaInjectionEnabled) "🔒 PRIVACY GATE: Context Injection Active" else "🛡️ PRIVACY GATE: RAG Local Only (100% Offline)",
                        color = if (isNovaInjectionEnabled) Color(0xFF00E676) else Color(0xFFFF5252),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                if (selectedTab == 0) {
                    // RAG CHAT DISPLAY AREA
                    if (chatMessages.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(purpleAccent.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = "NOVA RAG",
                                        tint = cyanAccent,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "Subconscious RAG Assistant",
                                    color = textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Ask questions about your intercepted messages, schedules, financial alerts, or personal notes stored locally in NOVA's vault.",
                                    color = textSecondary,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(20.dp))

                                // Quick Prompts
                                Text(
                                    text = "Try asking:",
                                    color = cyanAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                listOf(
                                    "What financial transactions were logged?",
                                    "Do I have any events scheduled?",
                                    "Summarize recent important notifications"
                                ).forEach { prompt ->
                                    Box(
                                        modifier = Modifier
                                            .padding(vertical = 4.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(Color(0x1800E5FF))
                                            .border(1.dp, Color(0x3000E5FF), RoundedCornerShape(16.dp))
                                            .clickable { handleSendQuery(prompt) }
                                            .padding(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = "💡 $prompt",
                                            color = textPrimary,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = chatListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(chatMessages) { _, message ->
                                val isUser = message.isUser
                                val contentText = message.text

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .widthIn(max = 300.dp)
                                            .clip(
                                                RoundedCornerShape(
                                                    topStart = 16.dp,
                                                    topEnd = 16.dp,
                                                    bottomStart = if (isUser) 16.dp else 4.dp,
                                                    bottomEnd = if (isUser) 4.dp else 16.dp
                                                )
                                            )
                                            .background(
                                                if (isUser) Brush.horizontalGradient(
                                                    listOf(Color(0xFF00B0FF), Color(0xFF7C4DFF))
                                                ) else Brush.horizontalGradient(
                                                    listOf(Color(0x2200E5FF), Color(0x227C4DFF))
                                                )
                                            )
                                            .border(
                                                1.dp,
                                                if (isUser) Color.Transparent else Color(0x4000E5FF),
                                                RoundedCornerShape(16.dp)
                                            )
                                            .padding(12.dp)
                                    ) {
                                        Column {
                                            Text(
                                                text = if (isUser) "YOU" else "NOVA (Hybrid RAG)",
                                                color = if (isUser) Color.White.copy(alpha = 0.8f) else cyanAccent,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = FontFamily.Monospace
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            SelectionContainer {
                                                Text(
                                                    text = if (contentText.isEmpty() && !isUser) "Thinking..." else contentText,
                                                    color = textPrimary,
                                                    fontSize = 13.sp,
                                                    lineHeight = 18.sp
                                                )
                                            }

                                            if (!isUser && message.source != null) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = message.source,
                                                    fontSize = 12.sp,
                                                    modifier = Modifier.align(Alignment.End).alpha(0.8f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // SUBCONSCIOUS VAULT MEMORIES TAB
                    if (recentMemories.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(purpleAccent.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Memory,
                                        contentDescription = "No memories",
                                        tint = cyanAccent,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "NOVA Memory Vault is Empty",
                                    color = textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Intercepted messages from WhatsApp or SMS will be silently ingested and categorized here in real time.",
                                    color = textSecondary,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                                item {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Ingested Memories (${recentMemories.size})",
                                            color = textSecondary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.sp,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        TextButton(onClick = {
                                            novaViewModel.runStorageCleanup()
                                            Toast.makeText(context, "Old unimportant memories pruned 🧹", Toast.LENGTH_SHORT).show()
                                        }) {
                                            Icon(
                                                imageVector = Icons.Default.CleaningServices,
                                                contentDescription = "Cleanup",
                                                tint = cyanAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Cleanup",
                                                color = cyanAccent,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                        TextButton(onClick = { showOfflineCommands = !showOfflineCommands }) {
                                            Text(
                                                text = if (showOfflineCommands) "Hide Offline Core" else "Show Offline Core (${NovaLocalBrain.offlineCommands.size})",
                                                color = cyanAccent,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                        TextButton(onClick = { showCoreMemoryDialog = true }) {
                                            Icon(
                                                imageVector = Icons.Default.Add,
                                                contentDescription = "Add Core Memory",
                                                tint = cyanAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "+ Inject",
                                                color = cyanAccent,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                        TextButton(onClick = { filePickerLauncher.launch("*/*") }) {
                                            Icon(
                                                imageVector = Icons.Default.Memory,
                                                contentDescription = "Import Model",
                                                tint = cyanAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "📂 Import Model",
                                                color = cyanAccent,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }

                                    }
                                }

                                if (showOfflineCommands) {
                                    item {
                                        LazyColumn(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(250.dp)
                                                .background(Color(0xFF1E1E2E), shape = RoundedCornerShape(12.dp))
                                                .padding(8.dp)
                                        ) {
                                            items(NovaLocalBrain.offlineCommands.toList()) { (keys, value) ->
                                                Column(modifier = Modifier.padding(8.dp)) {
                                                    Text("Triggers: ${keys.joinToString(", ")}", color = Color(0xFF00E5FF), fontSize = 12.sp)
                                                    Text("Action: $value", color = Color.Gray, fontSize = 12.sp)
                                                    HorizontalDivider(color = Color.DarkGray, thickness = 0.5.dp)
                                                }
                                            }
                                        }
                                    }
                                }

                            items(recentMemories, key = { it.id }) { memory ->
                                NovaMemoryCard(
                                    memory = memory,
                                    dateFormat = dateFormat,
                                    glassCardBg = glassCardBg,
                                    glassCardBorder = glassCardBorder,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    onDeleteMemory = { memoryId ->
                                        novaViewModel.deleteMemory(memoryId)
                                        Toast.makeText(context, "Memory purged from vault 🗑️", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showCoreMemoryDialog) {
            var coreMemoryText by remember { mutableStateOf("") }
            var isInjecting by remember { mutableStateOf(false) }

            AlertDialog(
                onDismissRequest = { if (!isInjecting) showCoreMemoryDialog = false },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Psychology,
                            contentDescription = null,
                            tint = cyanAccent,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Inject Core Memory",
                            color = textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Type permanent facts about your life history, education, startup, or relationships to embed them forever into NOVA's subconscious vault.",
                            color = textSecondary,
                            fontSize = 12.sp
                        )
                        OutlinedTextField(
                            value = coreMemoryText,
                            onValueChange = { coreMemoryText = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp),
                            placeholder = {
                                Text(
                                    text = "e.g. My name is Alex. I studied CS at MIT and founded a robotics startup called Nova Robotics...",
                                    color = textSecondary.copy(alpha = 0.6f),
                                    fontSize = 12.sp
                                )
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color(0x1A00E5FF),
                                unfocusedContainerColor = Color(0x12FFFFFF),
                                focusedBorderColor = cyanAccent,
                                unfocusedBorderColor = glassCardBorder,
                                focusedTextColor = textPrimary,
                                unfocusedTextColor = textPrimary
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val textToInject = coreMemoryText.trim()
                            if (textToInject.isNotBlank() && !isInjecting) {
                                isInjecting = true
                                coroutineScope.launch(Dispatchers.IO) {
                                    com.example.data.NovaIngestionEngine.injectCoreMemory(context, textToInject)
                                    withContext(Dispatchers.Main) {
                                        isInjecting = false
                                        coreMemoryText = ""
                                        showCoreMemoryDialog = false
                                        Toast.makeText(context, "Core Identity Embedded! 🧠", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        },
                        enabled = coreMemoryText.isNotBlank() && !isInjecting,
                        colors = ButtonDefaults.buttonColors(containerColor = cyanAccent),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        if (isInjecting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Color.Black,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("Inject to Vault", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showCoreMemoryDialog = false },
                        enabled = !isInjecting
                    ) {
                        Text("Cancel", color = textSecondary)
                    }
                },
                containerColor = Color(0xFF141A29),
                shape = RoundedCornerShape(16.dp)
            )
        }


    }
}

@Composable
private fun NovaMemoryCard(
    memory: NovaMemoryEntity,
    dateFormat: SimpleDateFormat,
    glassCardBg: Color,
    glassCardBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    onDeleteMemory: (Long) -> Unit
) {
    val (badgeBg, badgeText) = when (memory.memoryCategory.uppercase()) {
        "CORE_IDENTITY" -> Color(0x25FFD700) to Color(0xFFFFD700)
        "FINANCE" -> Color(0x2500E676) to Color(0xFF00E676)
        "SCHEDULE" -> Color(0x2529B6F6) to Color(0xFF29B6F6)
        "HABIT" -> Color(0x25FF9100) to Color(0xFFFF9100)
        "GENERAL_CHAT" -> Color(0x25AB47BC) to Color(0xFFE040FB)
        else -> Color(0x258A93A3) to Color(0xFFB0BEC5)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(glassCardBg)
            .border(1.dp, glassCardBorder, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header Row: Category Badge + Source App + Importance Stars
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Category Chip
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(badgeBg)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = memory.memoryCategory,
                            color = badgeText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Source App Label
                    val sourceLabel = when {
                        memory.sourceApp.contains("whatsapp") -> "WhatsApp"
                        memory.sourceApp.contains("messaging") || memory.sourceApp.contains("mms") -> "SMS"
                        else -> memory.sourceApp.substringAfterLast('.')
                    }
                    Text(
                        text = sourceLabel,
                        color = textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Importance Score Stars
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        repeat(5) { index ->
                            val isFilled = index < memory.importanceScore
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = if (isFilled) Color(0xFFFFD700) else Color(0x30FFFFFF),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    // Delete Memory Button
                    IconButton(
                        onClick = { onDeleteMemory(memory.id) },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete Memory",
                            tint = Color(0xFFFF5252),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Memory Content Text
            Text(
                text = memory.rawContent,
                color = textPrimary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            // Timestamp & Vector Footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (memory.embeddingVector != null) {
                    Text(
                        text = "🧠 Vector (${memory.embeddingVector.size}-D)",
                        color = Color(0xFF00E5FF),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium
                    )
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                val formattedDate = dateFormat.format(Date(memory.timestamp))
                Text(
                    text = formattedDate,
                    color = textSecondary,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}
