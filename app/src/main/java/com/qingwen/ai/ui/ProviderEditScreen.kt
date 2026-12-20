package com.qingwen.ai.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingwen.ai.data.ApiProtocol
import com.qingwen.ai.data.ProviderConfig
import com.qingwen.ai.data.ProviderInput
import com.qingwen.ai.data.ProviderPresets
import com.qingwen.ai.data.ProviderValidation
import kotlinx.coroutines.launch

@Composable
fun ProviderEditScreen(
    existing: ProviderConfig?,
    hasExistingKey: Boolean,
    onBack: () -> Unit,
    onSave: suspend (ProviderInput) -> String?,
    onDelete: suspend (String) -> String?,
) {
    val colors = MaterialTheme.colorScheme
    val editing = existing != null
    val key = existing?.id
    var name by rememberSaveable(key) { mutableStateOf(existing?.name ?: "") }
    var baseUrl by rememberSaveable(key) { mutableStateOf(existing?.baseUrl ?: "") }
    var protocol by rememberSaveable(key) {
        mutableStateOf((existing?.protocol ?: ApiProtocol.OPENAI_COMPATIBLE).name)
    }
    var modelsText by rememberSaveable(key) { mutableStateOf(existing?.models?.joinToString("\n") ?: "") }
    var apiKey by rememberSaveable(key) { mutableStateOf("") }
    var apiKeyVisible by rememberSaveable(key) { mutableStateOf(false) }
    var presetId by rememberSaveable(key) {
        mutableStateOf(existing?.let { ProviderPresets.matchingId(it) } ?: ProviderPresets.CUSTOM_ID)
    }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun selectPreset(id: String) {
        val preset = ProviderPresets.byId(id)
        presetId = preset.id
        name = preset.name
        baseUrl = preset.baseUrl
        protocol = preset.protocol.name
        modelsText = preset.models.joinToString("\n")
        error = null
    }

    fun switchProtocol(target: ApiProtocol) {
        protocol = target.name
        error = null
        if (target == ApiProtocol.DEEPSEEK) {
            if (baseUrl.isBlank()) baseUrl = "https://api.deepseek.com"
            if (modelsText.isBlank()) modelsText = "deepseek-flash\ndeepseek-v4-pro"
        }
    }

    fun submitSave() {
        if (saving) return
        saving = true
        error = null
        val input = ProviderInput(
            id = existing?.id,
            name = name,
            baseUrl = baseUrl,
            protocol = runCatching { ApiProtocol.valueOf(protocol) }.getOrDefault(ApiProtocol.OPENAI_COMPATIBLE),
            models = ProviderValidation.parseModels(modelsText),
            apiKey = apiKey,
        )
        scope.launch {
            val result = onSave(input)
            saving = false
            if (result != null) error = result
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            QingwenTopBar(
                title = if (editing) "编辑厂商" else "添加厂商",
                onBack = onBack,
                modifier = Modifier.statusBarsPadding(),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 34.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (!editing) {
                item {
                    Column {
                        SectionTitle("选择预设")
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            for (preset in ProviderPresets.all) {
                                TogglePill(
                                    text = preset.name,
                                    selected = presetId == preset.id,
                                    onClick = { selectPreset(preset.id) },
                                    enabled = !saving,
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = ProviderPresets.byId(presetId).description,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                FormField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = "显示名称",
                    placeholder = "例如：DeepSeek 官方",
                    supporting = "仅用于在本机区分不同的厂商",
                )
            }

            item {
                FormField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it; error = null },
                    label = "API 地址",
                    placeholder = "https://api.deepseek.com",
                    supporting = "只允许 HTTPS。可填写根地址或完整的 /chat/completions 地址。",
                    keyboardType = KeyboardType.Uri,
                )
            }

            item {
                Column {
                    Text(
                        text = "接口类型",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurface,
                        modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ProtocolPill(
                            title = "DeepSeek 官方",
                            selected = protocol == ApiProtocol.DEEPSEEK.name,
                            enabled = !saving,
                            onClick = { switchProtocol(ApiProtocol.DEEPSEEK) },
                            modifier = Modifier.weight(1f),
                        )
                        ProtocolPill(
                            title = "OpenAI 兼容",
                            selected = protocol == ApiProtocol.OPENAI_COMPATIBLE.name,
                            enabled = !saving,
                            onClick = { switchProtocol(ApiProtocol.OPENAI_COMPATIBLE) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (protocol == ApiProtocol.DEEPSEEK.name) {
                            "启用 DeepSeek 官方扩展：深度思考（thinking）、联网搜索与链接阅读（deepseek_web_search / deepseek_read_url）。"
                        } else {
                            "适用于 /chat/completions 兼容接口。支持流式输出，并自动展示厂商返回的推理内容。"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(lineHeight = 18.sp),
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                }
            }

            item {
                FormField(
                    value = apiKey,
                    onValueChange = { apiKey = it; error = null },
                    label = "API Key",
                    placeholder = if (editing && hasExistingKey) "留空则保持已保存的密钥" else "sk-…",
                    supporting = if (editing && hasExistingKey) {
                        "已加密保存。留空则保持不变；输入新密钥即可替换。"
                    } else {
                        "仅保存在本机，使用 Android Keystore 加密。"
                    },
                    keyboardType = KeyboardType.Password,
                    visualTransformation = if (apiKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { apiKeyVisible = !apiKeyVisible }) {
                            Icon(
                                imageVector = if (apiKeyVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (apiKeyVisible) "隐藏 API Key" else "显示 API Key",
                                tint = colors.onSurfaceVariant,
                            )
                        }
                    },
                )
            }

            item {
                FormField(
                    value = modelsText,
                    onValueChange = { modelsText = it; error = null },
                    label = "模型 ID（每行一个）",
                    placeholder = if (protocol == ApiProtocol.DEEPSEEK.name) "deepseek-flash\ndeepseek-v4-pro" else "填写厂商控制台中的模型 ID",
                    supporting = if (protocol == ApiProtocol.DEEPSEEK.name) {
                        "推荐 deepseek-flash、deepseek-v4-pro。第一个模型将作为默认模型；联网搜索仅支持 deepseek-flash。"
                    } else {
                        "第一个模型将作为默认模型；名称需与厂商文档一致。也可以使用逗号分隔。"
                    },
                    singleLine = false,
                    minLines = 3,
                    maxLines = 8,
                )
            }

            error?.let { message ->
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.errorContainer,
                        contentColor = colors.onErrorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = { submitSave() },
                    enabled = !saving,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                ) {
                    if (saving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = colors.onPrimary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("正在保存…")
                    } else {
                        Text(if (editing) "保存修改" else "保存厂商", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (existing != null) {
                item {
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        enabled = !saving,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error),
                        border = BorderStroke(1.dp, colors.error.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("删除该厂商")
                    }
                }
            }

            item {
                Text(
                    text = "安全提示：API Key 不会显示在日志或系统备份中，也不会发送到除上方 API 地址以外的任何服务器。",
                    style = MaterialTheme.typography.labelSmall.copy(lineHeight = 18.sp),
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                )
            }
        }
    }

    if (showDeleteConfirm && existing != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除 ${existing.name}？") },
            text = { Text("该厂商的配置与已保存的 API Key 会从本机移除，历史对话不受影响。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        if (!saving) {
                            saving = true
                            scope.launch {
                                val result = onDelete(existing.id)
                                saving = false
                                if (result != null) error = result
                            }
                        }
                    },
                ) {
                    Text("删除", color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    supporting: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 8,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = {
            Text(
                text = placeholder,
                color = colors.onSurfaceVariant.copy(alpha = 0.58f),
            )
        },
        supportingText = {
            Text(
                text = supporting,
                style = MaterialTheme.typography.labelSmall.copy(lineHeight = 18.sp),
                color = colors.onSurfaceVariant,
            )
        },
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = visualTransformation,
        trailingIcon = trailingIcon,
        shape = RoundedCornerShape(16.dp),
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.surface,
            unfocusedContainerColor = colors.surface,
            focusedBorderColor = colors.primary,
            unfocusedBorderColor = colors.outlineVariant,
            cursorColor = colors.primary,
        ),
    )
}

@Composable
private fun ProtocolPill(
    title: String,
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
        color = if (selected) colors.primaryContainer else colors.surface,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
        border = BorderStroke(
            1.dp,
            if (selected) colors.primary.copy(alpha = 0.45f) else colors.outlineVariant,
        ),
        modifier = modifier.height(44.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                textAlign = TextAlign.Center,
            )
        }
    }
}
