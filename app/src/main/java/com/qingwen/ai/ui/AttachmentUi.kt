package com.qingwen.ai.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image as ContentImage
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.qingwen.ai.QingwenViewModel
import com.qingwen.ai.data.Attachment
import com.qingwen.ai.data.AttachmentClassifier
import com.qingwen.ai.data.AttachmentKind
import com.qingwen.ai.data.AttachmentLimits
import com.qingwen.ai.util.formatFileSize

fun attachmentIcon(kind: AttachmentKind): ImageVector = when (kind) {
    AttachmentKind.IMAGE -> Icons.Rounded.Image
    AttachmentKind.PDF -> Icons.Rounded.PictureAsPdf
    AttachmentKind.DOCX, AttachmentKind.TEXT -> Icons.Rounded.Description
}

fun attachmentDetail(attachment: Attachment): String {
    val parts = mutableListOf<String>()
    parts += formatFileSize(attachment.sizeBytes)
    parts += AttachmentClassifier.kindLabel(attachment.kind)
    attachment.pageCount?.let { parts += "$it 页" }
    if (attachment.kind == AttachmentKind.IMAGE) {
        val width = attachment.imageWidth
        val height = attachment.imageHeight
        if (width != null && height != null) parts += "$width × $height"
    } else {
        val length = attachment.extractedText?.length ?: 0
        if (length > 0) parts += "$length 字"
        if (attachment.truncated) parts += "已截断"
    }
    return parts.joinToString(" · ")
}

@Composable
fun AttachmentChip(
    attachment: Attachment,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onRemove: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.85f)),
        modifier = modifier.widthIn(max = 270.dp),
    ) {
        Row(
            modifier = Modifier.padding(
                start = 9.dp,
                end = if (onRemove != null) 2.dp else 10.dp,
                top = 7.dp,
                bottom = 7.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.primaryContainer,
                modifier = Modifier.size(32.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = attachmentIcon(attachment.kind),
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f, fill = false)) {
                Text(
                    text = attachment.name,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = attachmentDetail(attachment),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onRemove != null) {
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "移除 ${attachment.name}",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun AttachmentPreviewDialog(
    attachment: Attachment,
    viewModel: QingwenViewModel,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.surface,
                tonalElevation = 3.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .heightIn(max = 720.dp),
            ) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.primaryContainer,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = attachmentIcon(attachment.kind),
                                    contentDescription = null,
                                    tint = colors.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = attachment.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = attachmentDetail(attachment),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "关闭预览",
                                tint = colors.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.7f))
                    Spacer(Modifier.height(12.dp))
                    if (attachment.kind == AttachmentKind.IMAGE) {
                        ImageAttachmentPreview(attachment = attachment, viewModel = viewModel)
                    } else {
                        TextAttachmentPreview(attachment = attachment)
                    }
                }
            }
        }
    }
}

@Composable
private fun ImageAttachmentPreview(attachment: Attachment, viewModel: QingwenViewModel) {
    val colors = MaterialTheme.colorScheme
    var loaded by remember(attachment.id) { mutableStateOf(false) }
    var bitmap by remember(attachment.id) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(attachment.id) {
        bitmap = viewModel.loadAttachmentBitmap(attachment)?.asImageBitmap()
        loaded = true
    }
    val image = bitmap
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 180.dp, max = 520.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceContainerLow),
        contentAlignment = Alignment.Center,
    ) {
        when {
            !loaded -> CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                strokeWidth = 2.dp,
                color = colors.primary,
            )

            image == null -> Text(
                text = "无法加载图片预览",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )

            else -> ContentImage(
                bitmap = image,
                contentDescription = "附件图片预览：${attachment.name}",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp),
            )
        }
    }
}

@Composable
private fun TextAttachmentPreview(attachment: Attachment) {
    val colors = MaterialTheme.colorScheme
    val text = attachment.extractedText
    Column(Modifier.fillMaxWidth()) {
        if (text.isNullOrBlank()) {
            Text(
                text = "这个附件没有可显示的文字内容。",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 470.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceContainerLow)
                    .border(1.dp, colors.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
            ) {
                SelectionContainer {
                    Text(
                        text = text,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        lineHeight = 21.sp,
                        color = colors.onSurface,
                    )
                }
            }
            if (attachment.truncated) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "内容较长，仅显示和提取了前 ${AttachmentLimits.MAX_TEXT_CHARS} 个字符。",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondary,
                )
            }
        }
    }
}
