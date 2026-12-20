package com.qingwen.ai.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingwen.ai.AppUiState
import com.qingwen.ai.BuildConfig
import com.qingwen.ai.data.ApiProtocol
import com.qingwen.ai.data.ProviderConfig

@Composable
fun SettingsScreen(
    state: AppUiState,
    onBack: () -> Unit,
    onAddProvider: () -> Unit,
    onEditProvider: (String) -> Unit,
    onSelectModel: (String, String) -> Unit,
    onSetThinkingEnabled: (Boolean) -> Unit,
    onSetSearchEnabled: (Boolean) -> Unit,
    onSetReasoningEffort: (String) -> Unit,
    onClearAll: () -> Unit,
    onOpenChangelog: () -> Unit,
    onCheckUpdate: () -> Unit,
    onSaveUpdateUrl: (String) -> String?,
) {
    var showClearConfirm by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            QingwenTopBar(
                title = "模型与设置",
                onBack = onBack,
                modifier = Modifier.statusBarsPadding(),
                actions = {
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(end = 12.dp),
                    )
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 34.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Column {
                    Text(
                        text = "把模型，变成自己的工具。",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.onBackground,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "填入你信任的厂商 API。对话、密钥与会话记录只留在你的设备上。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
            }

            item {
                SectionTitle(
                    text = "我的厂商",
                    modifier = Modifier.padding(top = 6.dp),
                    trailing = {
                        TextButton(
                            onClick = onAddProvider,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("添加厂商")
                        }
                    },
                )
            }

            if (state.providers.isEmpty()) {
                item {
                    EmptyProviderCard(onAddProvider)
                }
            } else {
                items(state.providers, key = { it.id }) { provider ->
                    ProviderCard(
                        provider = provider,
                        state = state,
                        onEdit = { onEditProvider(provider.id) },
                        onSelectModel = { model -> onSelectModel(provider.id, model) },
                    )
                }
            }

            item {
                SectionTitle(
                    text = "生成偏好",
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            item {
                GenerationPreferencesCard(
                    state = state,
                    onSetThinkingEnabled = onSetThinkingEnabled,
                    onSetSearchEnabled = onSetSearchEnabled,
                    onSetReasoningEffort = onSetReasoningEffort,
                )
            }

            item {
                SectionTitle(
                    text = "更新与关于",
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            item {
                UpdateAndAboutCard(
                    state = state,
                    onCheckUpdate = onCheckUpdate,
                    onOpenChangelog = onOpenChangelog,
                    onSaveUpdateUrl = onSaveUpdateUrl,
                )
            }

            item {
                SectionTitle(
                    text = "数据与隐私",
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            item {
                PrivacyCard(
                    enabled = !state.isStreaming,
                    onClearAll = { showClearConfirm = true },
                )
            }
            item {
                Text(
                    text = "轻问 AI · v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n" +
                        "Powered by HYJ & DeepSeek\n使用 Jetpack Compose 构建",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                )
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("清空全部会话？") },
            text = { Text("所有本机对话记录将被删除，且无法恢复。厂商配置与 API Key 不受影响。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearAll()
                    },
                ) {
                    Text("清空", color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun ProviderCard(
    provider: ProviderConfig,
    state: AppUiState,
    onEdit: () -> Unit,
    onSelectModel: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val isActive = provider.id == state.activeProvider?.id
    val hasKey = provider.id in state.keysConfigured
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colors.surface,
        border = BorderStroke(
            1.dp,
            if (isActive) colors.primary.copy(alpha = 0.5f) else colors.outlineVariant.copy(alpha = 0.85f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = provider.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isActive) {
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = CircleShape,
                                color = colors.primaryContainer,
                                contentColor = colors.onPrimaryContainer,
                            ) {
                                Text(
                                    text = "当前使用",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = provider.baseUrl,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "编辑 ${provider.name}",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InfoTag(
                    text = if (provider.protocol == ApiProtocol.DEEPSEEK) "DeepSeek 官方协议" else "OpenAI 兼容",
                    color = if (provider.protocol == ApiProtocol.DEEPSEEK) colors.primary else colors.onSurfaceVariant,
                )
                InfoTag(
                    text = if (hasKey) "API Key 已加密保存" else "尚未配置 API Key",
                    color = if (hasKey) colors.primary else colors.error,
                )
            }
            if (provider.models.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (isActive) "当前模型" else "点击模型即可切换到该厂商",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (model in provider.models) {
                        val selected = isActive && model == state.currentModel
                        TogglePill(
                            text = model,
                            selected = selected,
                            icon = if (selected) Icons.Rounded.Check else null,
                            onClick = { onSelectModel(model) },
                            enabled = !state.isStreaming,
                        )
                    }
                }
            } else {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "还没有模型 ID，点击右上角编辑添加。",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondary,
                )
            }
        }
    }
}

@Composable
private fun InfoTag(text: String, color: Color) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun EmptyProviderCard(onAdd: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.85f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Rounded.Key,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text("还没有厂商", style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "添加一个厂商并填入 API Key，就可以开始对话。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = onAdd) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("添加厂商")
            }
        }
    }
}

@Composable
private fun GenerationPreferencesCard(
    state: AppUiState,
    onSetThinkingEnabled: (Boolean) -> Unit,
    onSetSearchEnabled: (Boolean) -> Unit,
    onSetReasoningEffort: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.85f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            SettingSwitchRow(
                title = "默认开启深度思考",
                subtitle = "让模型先思考再回答，可在输入栏随时切换",
                checked = state.settings.thinkingEnabled,
                enabled = !state.isStreaming,
                onCheckedChange = onSetThinkingEnabled,
            )
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.65f))
            Spacer(Modifier.height(12.dp))
            Text("思考强度", style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
            Spacer(Modifier.height(3.dp))
            Text(
                text = "强度越高，推理越深入，等待时间也可能更长。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EffortPill(
                    text = "快速",
                    selected = state.settings.reasoningEffort == "low",
                    enabled = !state.isStreaming,
                    onClick = { onSetReasoningEffort("low") },
                    modifier = Modifier.weight(1f),
                )
                EffortPill(
                    text = "均衡",
                    selected = state.settings.reasoningEffort == "high",
                    enabled = !state.isStreaming,
                    onClick = { onSetReasoningEffort("high") },
                    modifier = Modifier.weight(1f),
                )
                EffortPill(
                    text = "深度",
                    selected = state.settings.reasoningEffort == "max",
                    enabled = !state.isStreaming,
                    onClick = { onSetReasoningEffort("max") },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.65f))
            Spacer(Modifier.height(10.dp))
            SettingSwitchRow(
                title = "默认开启联网搜索",
                subtitle = "仅对 DeepSeek 官方协议的 deepseek-flash 生效；与深度思考同时开启时为深度思考搜索",
                checked = state.settings.searchEnabled,
                enabled = !state.isStreaming,
                onCheckedChange = onSetSearchEnabled,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "以上思考参数仅用于 DeepSeek 官方协议；OpenAI 兼容厂商仍可正常显示其返回的推理内容。",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

@Composable
private fun EffortPill(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (selected) colors.primaryContainer else colors.surfaceContainerLow,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
        border = BorderStroke(
            1.dp,
            if (selected) colors.primary.copy(alpha = 0.4f) else colors.outlineVariant.copy(alpha = 0.8f),
        ),
        modifier = modifier.height(40.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PrivacyCard(enabled: Boolean, onClearAll: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.85f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            PrivacyLine("API Key 使用 Android Keystore 加密，仅保存在本机。")
            PrivacyLine("只连接你配置的 HTTPS 接口，不接入统计、广告或第三方 SDK。")
            PrivacyLine("对话记录保存在应用私有目录，不参与系统备份。")
            PrivacyLine("API Key 不会出现在日志中，也不会向其他服务器发送。")
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onClearAll,
                enabled = enabled,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error),
                border = BorderStroke(1.dp, colors.error.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("清空全部会话")
            }
        }
    }
}

@Composable
private fun PrivacyLine(text: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier
                .padding(top = 8.dp)
                .size(4.dp)
                .background(colors.primary, CircleShape),
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
            color = colors.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}
