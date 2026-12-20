package com.qingwen.ai.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingwen.ai.AppUiState
import com.qingwen.ai.BuildConfig
import com.qingwen.ai.QingwenViewModel
import com.qingwen.ai.data.ApiProtocol
import com.qingwen.ai.data.Attachment
import com.qingwen.ai.data.ChatMessage
import com.qingwen.ai.data.Citation
import com.qingwen.ai.data.Conversation
import com.qingwen.ai.data.ProviderPresets
import com.qingwen.ai.data.ToolCallTrace
import com.qingwen.ai.data.ToolSource
import com.qingwen.ai.data.UsageInfo
import com.qingwen.ai.ui.components.MarkdownView
import com.qingwen.ai.ui.components.copyToClipboard
import com.qingwen.ai.util.formatRelativeTime
import com.qingwen.ai.util.formatThinkingDuration
import com.qingwen.ai.util.isWebUrl
import com.qingwen.ai.util.readableHost
import kotlinx.coroutines.launch

private data class PromptSuggestion(
    val index: String,
    val title: String,
    val subtitle: String,
    val prompt: String,
)

private val suggestions = listOf(
    PromptSuggestion(
        index = "01",
        title = "让复杂的选择变得清晰",
        subtitle = "把两个方案的取舍摊开来聊",
        prompt = "我最近在纠结两个方案，帮我列一个对比框架来分析它们的取舍。",
    ),
    PromptSuggestion(
        index = "02",
        title = "查一查最近的重要更新",
        subtitle = "联网搜索，回答会附上来源",
        prompt = "请联网查一下 DeepSeek 最近发布了哪些更新，并附上来源链接。",
    ),
    PromptSuggestion(
        index = "03",
        title = "写一个简洁的代码示例",
        subtitle = "让代码自己解释自己",
        prompt = "请用一个简短的 Kotlin 协程示例，说明 suspend 和 Flow 的区别。",
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    state: AppUiState,
    viewModel: QingwenViewModel,
    onOpenSettings: () -> Unit,
) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var input by rememberSaveable { mutableStateOf("") }
    var showModelSheet by rememberSaveable { mutableStateOf(false) }
    var previewAttachment by remember { mutableStateOf<Attachment?>(null) }

    val conversation = state.activeConversation
    val messages = conversation?.messages.orEmpty()
    val lastMessage = messages.lastOrNull()
    val streamKey = if (lastMessage == null) 0 else {
        lastMessage.content.length +
            lastMessage.reasoning.length +
            lastMessage.toolCalls.size * 100 +
            (lastMessage.toolCalls.sumOf { it.sources.size } * 100) +
            (lastMessage.error?.length ?: 0)
    }

    LaunchedEffect(state.activeConversationId) {
        if (messages.isNotEmpty()) listState.scrollToItem(messages.lastIndex)
    }
    LaunchedEffect(messages.size, lastMessage?.id) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }
    LaunchedEffect(streamKey, state.isStreaming) {
        if (state.isStreaming && messages.isNotEmpty()) {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            if (lastVisible >= messages.lastIndex - 1) {
                listState.scrollToItem(messages.lastIndex)
            }
        }
    }

    val attachmentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch { viewModel.importAttachments(uris) }
        }
    }

    val submit: () -> Unit = {
        if (!state.isStreaming && !state.importingAttachments &&
            (input.isNotBlank() || state.pendingAttachments.isNotEmpty())
        ) {
            if (viewModel.sendMessage(input)) input = ""
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ChatDrawer(
                state = state,
                onNewChat = {
                    viewModel.startNewChat()
                    scope.launch { drawerState.close() }
                },
                onSelectConversation = { id ->
                    viewModel.selectConversation(id)
                    scope.launch { drawerState.close() }
                },
                onDeleteConversation = { id -> viewModel.deleteConversation(id) },
                onOpenSettings = {
                    scope.launch { drawerState.close() }
                    onOpenSettings()
                },
            )
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                    ),
                ),
        ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    ChatTopBar(
                        state = state,
                        modifier = Modifier.statusBarsPadding(),
                        onMenu = { scope.launch { drawerState.open() } },
                        onNewChat = {
                            viewModel.startNewChat()
                            input = ""
                        },
                        onModelClick = {
                            if (state.providers.isEmpty()) onOpenSettings() else showModelSheet = true
                        },
                    )
                },
                bottomBar = {
                    ChatComposer(
                        state = state,
                        input = input,
                        onInputChange = { input = it },
                        onSend = submit,
                        onStop = { viewModel.stopStreaming() },
                        onToggleThinking = { viewModel.setThinkingEnabled(it) },
                        onToggleSearch = { viewModel.setSearchEnabled(it) },
                        onAddAttachments = {
                            attachmentPicker.launch(arrayOf("*/*"))
                        },
                        onPreviewAttachment = { previewAttachment = it },
                        onRemoveAttachment = { viewModel.removePendingAttachment(it.id) },
                        importing = state.importingAttachments,
                        onModelClick = {
                            if (state.providers.isEmpty()) onOpenSettings() else showModelSheet = true
                        },
                        modifier = Modifier
                            .navigationBarsPadding()
                            .imePadding(),
                    )
                },
            ) { innerPadding ->
                if (messages.isEmpty()) {
                    EmptyChat(
                        state = state,
                        onOpenSettings = onOpenSettings,
                        onSuggestion = { input = it },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    )
                } else {
                    MessageList(
                        messages = messages,
                        streamingMessageId = state.streamingMessageId,
                        listState = listState,
                        onRetry = { viewModel.retryLast() },
                        onPreviewAttachment = { previewAttachment = it },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    )
                }
            }
        }
    }

    if (showModelSheet) {
        ModelSheet(
            state = state,
            onSelect = { providerId, model ->
                viewModel.selectModel(providerId, model)
                showModelSheet = false
            },
            onManage = {
                showModelSheet = false
                onOpenSettings()
            },
            onDismiss = { showModelSheet = false },
        )
    }

    previewAttachment?.let { attachment ->
        AttachmentPreviewDialog(
            attachment = attachment,
            viewModel = viewModel,
            onDismiss = { previewAttachment = null },
        )
    }
}

@Composable
private fun ChatTopBar(
    state: AppUiState,
    onMenu: () -> Unit,
    onNewChat: () -> Unit,
    onModelClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val activeProvider = state.activeProvider
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(58.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onMenu) {
            Icon(
                imageVector = Icons.Rounded.Menu,
                contentDescription = "打开对话列表",
                tint = colors.onBackground,
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onModelClick)
                .padding(horizontal = 4.dp, vertical = 4.dp),
        ) {
            Text(
                text = "轻问",
                style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 2.sp),
                color = colors.onBackground,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(6.dp)
                        .background(
                            if (state.hasActiveKey) colors.primary else colors.secondary,
                            CircleShape,
                        ),
                )
                Spacer(Modifier.width(5.dp))
                val label = if (activeProvider == null) {
                    "未配置厂商 · 点击设置"
                } else {
                    "${activeProvider.name} · ${state.currentModel ?: "未选择模型"}"
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        IconButton(onClick = onNewChat) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "新对话",
                tint = colors.onBackground,
            )
        }
    }
}

@Composable
private fun ChatDrawer(
    state: AppUiState,
    onNewChat: () -> Unit,
    onSelectConversation: (String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var pendingDelete by remember { mutableStateOf<Conversation?>(null) }
    val sorted = remember(state.conversations) { state.conversations.sortedByDescending { it.updatedAt } }

    ModalDrawerSheet(
        modifier = Modifier.width(326.dp),
        drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
        drawerContainerColor = colors.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp),
        ) {
            Spacer(Modifier.height(22.dp))
            Text(
                text = "轻问",
                style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 3.sp),
                color = colors.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "让每一次对话都有迹可循",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(18.dp))
            FilledTonalButton(
                onClick = onNewChat,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("开启新对话", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(22.dp))
            SectionTitle("最近对话")
            Spacer(Modifier.height(8.dp))
            if (sorted.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "还没有对话\n从一句「你好」开始吧",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(sorted, key = { it.id }) { conversation ->
                        ConversationRow(
                            conversation = conversation,
                            selected = conversation.id == state.activeConversationId,
                            onClick = { onSelectConversation(conversation.id) },
                            onDelete = { pendingDelete = conversation },
                        )
                    }
                }
            }
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.7f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenSettings)
                    .padding(horizontal = 6.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(21.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("模型与设置", style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                    Text(
                        text = state.activeProvider?.let {
                            "${it.name} · ${state.currentModel ?: "未选择模型"}"
                        } ?: "尚未配置厂商",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
            ) {
                Text(
                    text = "Powered by HYJ & DeepSeek",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.primary.copy(alpha = 0.85f),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "轻问 AI · v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant.copy(alpha = 0.8f),
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除这段对话？") },
            text = { Text("「${target.title}」将从本机移除，且无法恢复。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteConversation(target.id)
                        pendingDelete = null
                    },
                ) {
                    Text("删除", color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun ConversationRow(
    conversation: Conversation,
    selected: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) colors.primaryContainer.copy(alpha = 0.72f) else Color.Transparent,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = conversation.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatRelativeTime(conversation.updatedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) colors.onPrimaryContainer.copy(alpha = 0.7f) else colors.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "删除对话",
                    tint = colors.onSurfaceVariant.copy(alpha = 0.8f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptyChat(
    state: AppUiState,
    onOpenSettings: () -> Unit,
    onSuggestion: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val activeProvider = state.activeProvider
    Box(modifier = modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width * 1.03f, size.height * 0.02f)
            for (i in 1..5) {
                drawCircle(
                    color = colors.primary.copy(alpha = 0.055f),
                    radius = 54.dp.toPx() * i,
                    center = center,
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 26.dp, vertical = 14.dp),
        ) {
            Spacer(Modifier.height(26.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .width(24.dp)
                        .height(1.5.dp)
                        .background(colors.primary),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "轻问 · AI CONVERSATION",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.7.sp),
                    color = colors.primary,
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = "把问题，\n交给思考。",
                style = MaterialTheme.typography.displayLarge,
                color = colors.onBackground,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "支持 DeepSeek 深度思考与联网搜索。\n每一次回答，都有迹可循。",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                lineHeight = 23.sp,
            )
            Spacer(Modifier.height(24.dp))
            when {
                activeProvider == null -> SetupCard(
                    text = "还没有配置模型厂商",
                    action = "添加厂商",
                    onClick = onOpenSettings,
                )

                !state.hasActiveKey -> SetupCard(
                    text = "还差一步：填写 ${activeProvider.name} 的 API Key",
                    action = "去设置",
                    onClick = onOpenSettings,
                )

                state.currentModel == null -> SetupCard(
                    text = "当前厂商还没有模型 ID",
                    action = "去设置",
                    onClick = onOpenSettings,
                )
            }
            Spacer(Modifier.height(26.dp))
            Text(
                text = "从这里开始",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.0.sp),
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            suggestions.forEachIndexed { index, suggestion ->
                SuggestionRow(suggestion = suggestion, onClick = { onSuggestion(suggestion.prompt) })
                if (index != suggestions.lastIndex) {
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.7f))
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = "Powered by HYJ & DeepSeek",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.5.sp),
                color = colors.primary.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun SetupCard(text: String, action: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = action,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.primary,
            )
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun SuggestionRow(suggestion: PromptSuggestion, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = suggestion.index,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            color = colors.primary,
            modifier = Modifier.width(32.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(suggestion.title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
            Spacer(Modifier.height(2.dp))
            Text(suggestion.subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
private fun MessageList(
    messages: List<ChatMessage>,
    streamingMessageId: String?,
    listState: LazyListState,
    onRetry: () -> Unit,
    onPreviewAttachment: (Attachment) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        val lastMessageId = messages.lastOrNull()?.id
        items(messages, key = { it.id }) { message ->
            if (message.isUser) {
                UserBubble(message = message, onPreviewAttachment = onPreviewAttachment)
            } else {
                AssistantMessage(
                    message = message,
                    isStreaming = message.id == streamingMessageId,
                    canRetry = message.id == lastMessageId,
                    onRetry = onRetry,
                )
            }
        }
    }
}

@Composable
private fun UserBubble(message: ChatMessage, onPreviewAttachment: (Attachment) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End,
    ) {
        if (message.attachments.isNotEmpty()) {
            Column(
                modifier = Modifier.widthIn(max = 320.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (attachment in message.attachments) {
                    AttachmentChip(
                        attachment = attachment,
                        onClick = { onPreviewAttachment(attachment) },
                    )
                }
            }
            if (message.content.isNotBlank()) Spacer(Modifier.height(7.dp))
        }
        if (message.content.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 22.dp, bottomEnd = 6.dp),
                color = colors.primary,
                contentColor = colors.onPrimary,
                modifier = Modifier.widthIn(max = 320.dp),
            ) {
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 25.sp),
                    color = colors.onPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                )
            }
        }
    }
}

@Composable
private fun AssistantMessage(
    message: ChatMessage,
    isStreaming: Boolean,
    canRetry: Boolean,
    onRetry: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val usage = message.usage
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .background(colors.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "问",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = colors.onPrimaryContainer,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = message.providerName ?: "AI",
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
            if (!message.model.isNullOrBlank()) {
                Text(
                    text = " · ${message.model}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        if (message.reasoning.isNotEmpty()) {
            ThinkingPanel(message = message, isStreaming = isStreaming)
            Spacer(Modifier.height(10.dp))
        }
        if (message.toolCalls.isNotEmpty()) {
            ToolPanel(message = message, isStreaming = isStreaming)
            Spacer(Modifier.height(10.dp))
        }
        if (message.content.isNotEmpty()) {
            MarkdownView(
                text = message.content,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 2.dp),
            )
        }
        if (isStreaming && message.content.isEmpty() && message.reasoning.isEmpty() && message.toolCalls.isEmpty()) {
            Spacer(Modifier.height(2.dp))
            TypingIndicator()
        }
        if (message.error != null) {
            ErrorCard(error = message.error, showRetry = canRetry && !isStreaming, onRetry = onRetry)
        }
        if (message.stopped && message.error == null) {
            Text(
                text = "已停止生成",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, start = 2.dp),
            )
        }
        if (message.finishReason == "length" && message.error == null) {
            Text(
                text = "已达到输出上限，内容可能不完整",
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondary,
                modifier = Modifier.padding(top = 8.dp, start = 2.dp),
            )
        }
        if (message.citations.isNotEmpty()) {
            CitationsPanel(message.citations)
        }
        if (!isStreaming && (message.content.isNotBlank() || usage != null)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (usage != null && (usage.totalTokens > 0 || usage.searchCount > 0)) {
                    Text(
                        text = usageLabel(usage),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant.copy(alpha = 0.8f),
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (message.content.isNotBlank()) {
                    TextButton(
                        onClick = { copyToClipboard(context, message.content) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("复制", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

private fun usageLabel(usage: UsageInfo): String {
    val parts = mutableListOf<String>()
    if (usage.inputTokens > 0 || usage.outputTokens > 0) {
        parts += "${usage.inputTokens} 输入 · ${usage.outputTokens} 输出 tokens"
    }
    if (usage.reasoningTokens > 0) parts += "思考 ${usage.reasoningTokens} tokens"
    if (usage.searchCount > 0) parts += "搜索 ${usage.searchCount} 次"
    return parts.joinToString(" · ")
}

@Composable
private fun TypingIndicator() {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(
            modifier = Modifier.size(14.dp),
            strokeWidth = 1.8.dp,
            color = colors.primary,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "正在思考…",
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun ThinkingPanel(message: ChatMessage, isStreaming: Boolean) {
    val colors = MaterialTheme.colorScheme
    var expanded by rememberSaveable(message.id) { mutableStateOf(false) }
    val label = when {
        isStreaming && message.content.isEmpty() -> "正在深度思考…"
        isStreaming -> "已深度思考 · 正在回答…"
        message.thinkingMs > 0L -> "已深度思考 · 用时 ${formatThinkingDuration(message.thinkingMs)}"
        else -> "思考过程"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceContainerLow)
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(14.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Lightbulb,
                contentDescription = null,
                tint = colors.secondary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "收起思考过程" else "展开思考过程",
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        if (expanded) {
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
            Text(
                text = message.reasoning,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 21.sp),
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(12.dp),
            )
        }
    }
}

@Composable
private fun ToolPanel(message: ChatMessage, isStreaming: Boolean) {
    val colors = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current
    var expanded by rememberSaveable(message.id) { mutableStateOf(false) }
    val traces = message.toolCalls
    val running = traces.any { it.status == "running" }
    val sourceCount = traces.flatMap { it.sources }.map { it.url }.distinct().size
    val summary = buildString {
        append(if (running && isStreaming) "正在联网检索" else "联网检索")
        append(" · ${traces.size} 步")
        if (sourceCount > 0) append(" · $sourceCount 个来源")
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceContainerLow)
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(14.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (running) {
                CircularProgressIndicator(
                    modifier = Modifier.size(15.dp),
                    strokeWidth = 1.8.dp,
                    color = colors.primary,
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Language,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = summary,
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "收起检索过程" else "展开检索过程",
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        if (expanded) {
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
            Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 10.dp)) {
                for (trace in traces) {
                    ToolTraceRow(trace = trace, onOpenUrl = { url -> openUrl(uriHandler, url) })
                }
            }
        }
    }
}

@Composable
private fun ToolTraceRow(trace: ToolCallTrace, onOpenUrl: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val title = when (trace.actionType) {
        "search" -> trace.queries.joinToString(" · ").ifBlank { "联网搜索" }
        "open_page" -> "打开 ${readableHost(trace.url).ifBlank { "网页" }}"
        "find_in_page" -> "页内查找「${trace.pattern ?: ""}」"
        "read_link" -> "阅读 ${readableHost(trace.url).ifBlank { "链接" }}"
        else -> trace.kind.ifBlank { "工具调用" }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        when (trace.status) {
            "running" -> CircularProgressIndicator(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(12.dp),
                strokeWidth = 1.5.dp,
                color = colors.primary,
            )

            "failed" -> Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = colors.error,
                modifier = Modifier.size(14.dp),
            )

            else -> Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(14.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (trace.actionType != "search" && !trace.url.isNullOrBlank() && isWebUrl(trace.url)) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = readableHost(trace.url) + " ↗",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { onOpenUrl(trace.url) },
                )
            }
            if (trace.error != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "未完成：${trace.error}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.error,
                )
            }
            for (source in trace.sources.take(4)) {
                SourceCard(source = source, onClick = { onOpenUrl(source.url) })
            }
            if (trace.page != null && trace.page.title.isNotBlank() && trace.sources.isEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = trace.page.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SourceCard(source: ToolSource, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = source.title.ifBlank { source.url },
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = readableHost(source.url).ifBlank { source.url },
                style = MaterialTheme.typography.labelSmall,
                color = colors.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CitationsPanel(citations: List<Citation>) {
    val colors = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current
    val unique = remember(citations) { citations.distinctBy { it.url } }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
    ) {
        Text(
            text = "参考来源",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        unique.forEachIndexed { index, citation ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { openUrl(uriHandler, citation.url) }
                    .padding(vertical = 5.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = colors.primaryContainer,
                    modifier = Modifier.size(20.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "${index + 1}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = colors.onPrimaryContainer,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = citation.title.ifBlank { readableHost(citation.url) },
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = readableHost(citation.url).ifBlank { citation.url },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

@Composable
private fun ErrorCard(error: String, showRetry: Boolean, onRetry: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.errorContainer,
        contentColor = colors.onErrorContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = colors.onErrorContainer,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = error,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            if (showRetry) {
                TextButton(
                    onClick = onRetry,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.onErrorContainer),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("重试", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun ChatComposer(
    state: AppUiState,
    input: String,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onToggleThinking: (Boolean) -> Unit,
    onToggleSearch: (Boolean) -> Unit,
    onAddAttachments: () -> Unit,
    onPreviewAttachment: (Attachment) -> Unit,
    onRemoveAttachment: (Attachment) -> Unit,
    importing: Boolean,
    onModelClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val provider = state.activeProvider
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.background.copy(alpha = 0.96f))
            .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
                .padding(bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when {
                provider?.protocol == ApiProtocol.DEEPSEEK -> {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TogglePill(
                            text = "深度思考",
                            selected = state.settings.thinkingEnabled,
                            icon = Icons.Rounded.Lightbulb,
                            onClick = { onToggleThinking(!state.settings.thinkingEnabled) },
                            enabled = !state.isStreaming,
                        )
                        TogglePill(
                            text = "联网搜索",
                            selected = state.searchEffective,
                            icon = Icons.Rounded.Language,
                            onClick = { onToggleSearch(!state.settings.searchEnabled) },
                            enabled = !state.isStreaming && state.searchAvailable,
                        )
                        if (!state.searchAvailable) {
                            Text(
                                text = "联网仅支持 ${ProviderPresets.DEEPSEEK_FLASH}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }

                provider != null -> {
                    Surface(
                        shape = CircleShape,
                        color = colors.surfaceContainerLow,
                        modifier = Modifier.weight(1f, fill = false),
                    ) {
                        Text(
                            text = "OpenAI 兼容 · ${state.currentModel ?: "未选择模型"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                }

                else -> Spacer(Modifier.weight(1f))
            }
            TextButton(
                onClick = onModelClick,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.height(34.dp),
            ) {
                Text(
                    text = if (provider == null) "配置厂商" else "切换模型",
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        if (state.pendingAttachments.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 2.dp, end = 2.dp, top = 2.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (attachment in state.pendingAttachments) {
                    AttachmentChip(
                        attachment = attachment,
                        onClick = { onPreviewAttachment(attachment) },
                        onRemove = { onRemoveAttachment(attachment) },
                    )
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = colors.surface,
            tonalElevation = 1.dp,
            border = BorderStroke(1.dp, colors.outlineVariant),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 7.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                IconButton(
                    onClick = onAddAttachments,
                    enabled = !state.isStreaming && !importing,
                    modifier = Modifier.size(40.dp),
                ) {
                    if (importing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = colors.primary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AttachFile,
                            contentDescription = "添加附件",
                            tint = if (state.isStreaming) {
                                colors.onSurfaceVariant.copy(alpha = 0.35f)
                            } else {
                                colors.primary
                            },
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                BasicTextField(
                    value = input,
                    onValueChange = onInputChange,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 9.dp),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                    cursorBrush = SolidColor(colors.primary),
                    maxLines = 6,
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (input.isEmpty()) {
                                Text(
                                    text = if (state.pendingAttachments.isEmpty()) "问点什么…" else "补充你的问题（可选）…",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.onSurfaceVariant.copy(alpha = 0.65f),
                                )
                            }
                            inner()
                        }
                    },
                )
                Spacer(Modifier.width(6.dp))
                if (state.isStreaming) {
                    FilledIconButton(
                        onClick = onStop,
                        shape = CircleShape,
                        modifier = Modifier.size(42.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = "停止生成",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                } else {
                    FilledIconButton(
                        onClick = onSend,
                        enabled = !importing && (input.isNotBlank() || state.pendingAttachments.isNotEmpty()),
                        shape = CircleShape,
                        modifier = Modifier.size(42.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                            disabledContainerColor = colors.surfaceVariant,
                            disabledContentColor = colors.onSurfaceVariant.copy(alpha = 0.45f),
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "发送",
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        }
        Text(
            text = "内容由 AI 生成，请核实重要信息",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant.copy(alpha = 0.72f),
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = 6.dp),
        )
        Text(
            text = "Powered by HYJ & DeepSeek",
            style = MaterialTheme.typography.labelSmall,
            color = colors.primary.copy(alpha = 0.85f),
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = 1.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModelSheet(
    state: AppUiState,
    onSelect: (String, String) -> Unit,
    onManage: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        ) {
            Text(
                text = "选择模型",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "选择厂商与模型，只影响接下来的对话。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(18.dp))
            if (state.providers.isEmpty()) {
                Text(
                    text = "还没有配置厂商。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
            }
            for (provider in state.providers) {
                val providerActive = provider.id == state.activeProvider?.id
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = provider.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        if (provider.id !in state.keysConfigured) {
                            Text(
                                text = "未配置 API Key",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.error,
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        if (provider.protocol == ApiProtocol.DEEPSEEK) {
                            Text(
                                text = "DeepSeek 官方",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.primary,
                            )
                        }
                    }
                    Spacer(Modifier.height(7.dp))
                    if (provider.models.isEmpty()) {
                        Text(
                            text = "未添加模型，请到设置中填写模型 ID",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                        )
                    } else {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            for (model in provider.models) {
                                val selected = providerActive && model == state.currentModel
                                TogglePill(
                                    text = model,
                                    selected = selected,
                                    icon = if (selected) Icons.Rounded.Check else null,
                                    onClick = { onSelect(provider.id, model) },
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.7f))
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "模型 ID 可随时在设置中修改",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onManage) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("管理厂商")
                }
            }
        }
    }
}

private fun openUrl(uriHandler: UriHandler, url: String?) {
    if (!isWebUrl(url)) return
    runCatching { uriHandler.openUri(url!!) }
}
