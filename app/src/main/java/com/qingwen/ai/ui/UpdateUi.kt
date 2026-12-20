package com.qingwen.ai.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingwen.ai.AppUiState
import com.qingwen.ai.BuildConfig
import com.qingwen.ai.network.UpdateCheckResult
import com.qingwen.ai.network.UpdateParser

@Composable
fun UpdateAndAboutCard(
    state: AppUiState,
    onCheckUpdate: () -> Unit,
    onOpenChangelog: () -> Unit,
    onSaveUpdateUrl: (String) -> String?,
) {
    val colors = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current
    var showSourceDialog by rememberSaveable { mutableStateOf(false) }
    val customUrl = state.settings.updateManifestUrl
    val result = state.updateResult

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.85f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("轻问 AI", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · Android 8.0+",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = colors.surfaceContainerLow,
                    border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.7f)),
                ) {
                    Text(
                        text = "MIT · 开源",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onCheckUpdate,
                    enabled = !state.updateChecking,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier.height(40.dp),
                ) {
                    if (state.updateChecking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = colors.onPrimary,
                        )
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(if (state.updateChecking) "正在检查…" else "检查更新", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onOpenChangelog,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier.height(40.dp),
                ) {
                    Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("更新日志", style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (customUrl.isBlank()) "更新源：GitHub Pages → GitHub Releases"
                    else "更新源：自定义 HTTPS 清单（优先）",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                TextButton(
                    onClick = { showSourceDialog = true },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier.height(30.dp),
                ) {
                    Text("更新源设置", style = MaterialTheme.typography.labelSmall)
                }
            }

            state.updateError?.let { error ->
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.errorContainer,
                    contentColor = colors.onErrorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }

            if (result != null) {
                Spacer(Modifier.height(10.dp))
                if (result.hasUpdate) {
                    UpdateAvailableCard(result = result, uriHandler = uriHandler)
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surfaceContainerLow,
                        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text("当前已是最新版本", style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                                Text(
                                    text = "来源：${result.source}${if (result.info.versionName.isNotBlank()) " · 最新 v${result.info.versionName}" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "更新包不会自动安装；下载后由 Android 校验签名。自定义源适用于 Cloudflare Worker / Pages 等 HTTPS 托管。",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
        }
    }

    if (showSourceDialog) {
        UpdateSourceDialog(
            currentUrl = customUrl,
            onDismiss = { showSourceDialog = false },
            onSave = { url ->
                val error = onSaveUpdateUrl(url)
                if (error == null) showSourceDialog = false
                error
            },
        )
    }
}

@Composable
private fun UpdateAvailableCard(result: UpdateCheckResult, uriHandler: UriHandler) {
    val colors = MaterialTheme.colorScheme
    val info = result.info
    val target = info.downloadUrl ?: info.releaseNotesUrl
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "发现新版本 v${info.versionName}",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                if (info.publishedAt.isNotBlank()) {
                    Text(
                        text = info.publishedAt,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onPrimaryContainer.copy(alpha = 0.8f),
                    )
                }
            }
            val minVersion = info.minimumSupportedVersionCode
            if (minVersion != null && minVersion > BuildConfig.VERSION_CODE) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "当前版本较旧，建议尽快更新。",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.error,
                )
            }
            if (info.changelog.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                for (line in info.changelog.take(5)) {
                    Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.Top) {
                        Text("•", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(12.dp))
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        if (UpdateParser.isSecureUpdateUrl(target)) {
                            runCatching { uriHandler.openUri(target!!) }
                        }
                    },
                    enabled = UpdateParser.isSecureUpdateUrl(target),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(38.dp),
                ) {
                    Text("前往下载", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.width(4.dp))
                    Text("↗", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "来源：${result.source}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onPrimaryContainer.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun UpdateSourceDialog(
    currentUrl: String,
    onDismiss: () -> Unit,
    onSave: (String) -> String?,
) {
    val colors = MaterialTheme.colorScheme
    var value by rememberSaveable(currentUrl) { mutableStateOf(currentUrl) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义更新源") },
        text = {
            Column {
                Text(
                    text = "可选：填写托管 update.json 的 HTTPS 地址，例如 Cloudflare Worker / Pages 或自建静态站点。留空并保存，将恢复内置的 GitHub 更新源。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it; error = null },
                    label = { Text("更新清单 URL") },
                    placeholder = { Text("https://your-worker.workers.dev/update.json") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = {
                        if (error != null) {
                            Text(error!!, color = colors.error)
                        } else {
                            Text("需要 HTTPS；留空表示使用默认更新源", style = MaterialTheme.typography.labelSmall)
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val result = onSave(value)
                    if (result != null) error = result
                },
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}
