package com.qingwen.ai.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingwen.ai.util.MarkdownBlock
import com.qingwen.ai.util.MarkdownParser

fun copyToClipboard(context: Context, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    manager.setPrimaryClip(ClipData.newPlainText("轻问 AI", text))
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun MarkdownView(
    text: String,
    modifier: Modifier = Modifier,
) {
    val blocks = remember(text) { MarkdownParser.parse(text) }
    val colors = MaterialTheme.colorScheme
    val bodyStyle = MaterialTheme.typography.bodyLarge

    SelectionContainer(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            for (block in blocks) {
                when (block) {
                    is MarkdownBlock.Heading -> {
                        val style = when (block.level) {
                            1 -> MaterialTheme.typography.headlineMedium
                            2 -> MaterialTheme.typography.titleLarge
                            else -> MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, lineHeight = 25.sp)
                        }
                        InlineText(block.text, style)
                    }

                    is MarkdownBlock.Paragraph -> InlineText(block.text, bodyStyle)

                    is MarkdownBlock.BulletItem -> Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = "•",
                            style = bodyStyle,
                            color = colors.primary,
                            modifier = Modifier.widthIn(min = 16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        InlineText(block.text, bodyStyle, Modifier.weight(1f))
                    }

                    is MarkdownBlock.NumberedItem -> Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = "${block.number}.",
                            style = bodyStyle,
                            color = colors.primary,
                            modifier = Modifier.widthIn(min = 24.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        InlineText(block.text, bodyStyle, Modifier.weight(1f))
                    }

                    is MarkdownBlock.Quote -> Row(
                        modifier = Modifier.height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(
                            Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .background(colors.primary.copy(alpha = 0.55f), RoundedCornerShape(2.dp)),
                        )
                        Spacer(Modifier.width(12.dp))
                        InlineText(
                            text = block.text,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                            color = colors.onSurfaceVariant,
                        )
                    }

                    is MarkdownBlock.CodeBlock -> CodeBlock(block)

                    MarkdownBlock.Divider -> HorizontalDivider(
                        color = colors.outlineVariant.copy(alpha = 0.8f),
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun InlineText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    val colors = MaterialTheme.colorScheme
    val annotated = remember(text, colors.primary, colors.surfaceVariant, colors.onSurface) {
        inlineMarkdown(
            text = text,
            linkColor = colors.primary,
            codeBackground = colors.surfaceVariant.copy(alpha = 0.85f),
            codeColor = colors.onSurface,
        )
    }
    Text(
        text = annotated,
        modifier = modifier,
        style = style,
        color = color,
    )
}

@Composable
private fun CodeBlock(block: MarkdownBlock.CodeBlock) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceVariant.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (block.language.isBlank()) "CODE" else block.language.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    letterSpacing = 1.sp,
                )
                if (!block.closed) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "生成中…",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                    )
                }
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = { copyToClipboard(context, block.code) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(text = "复制", style = MaterialTheme.typography.labelSmall)
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp, top = 1.dp),
            ) {
                Text(
                    text = block.code,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    lineHeight = 21.sp,
                    color = colors.onSurface,
                )
            }
        }
    }
}

@OptIn(ExperimentalTextApi::class)
private fun inlineMarkdown(
    text: String,
    linkColor: Color,
    codeBackground: Color,
    codeColor: Color,
): AnnotatedString = buildAnnotatedString {
    appendInline(this, text, linkColor, codeBackground, codeColor)
}

@OptIn(ExperimentalTextApi::class)
private fun appendInline(
    builder: AnnotatedString.Builder,
    text: String,
    linkColor: Color,
    codeBackground: Color,
    codeColor: Color,
) {
    var i = 0
    while (i < text.length) {
        when {
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    builder.withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = codeBackground,
                            color = codeColor,
                            fontSize = 14.sp,
                        ),
                    ) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    builder.append(text[i])
                    i++
                }
            }

            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    builder.withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        appendInline(builder, text.substring(i + 2, end), linkColor, codeBackground, codeColor)
                    }
                    i = end + 2
                } else {
                    builder.append("**")
                    i += 2
                }
            }

            text.startsWith("~~", i) -> {
                val end = text.indexOf("~~", i + 2)
                if (end > i + 2) {
                    builder.withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                        appendInline(builder, text.substring(i + 2, end), linkColor, codeBackground, codeColor)
                    }
                    i = end + 2
                } else {
                    builder.append("~~")
                    i += 2
                }
            }

            (text[i] == '*' || text[i] == '_') -> {
                val marker = text[i]
                val end = text.indexOf(marker, i + 1)
                if (end > i + 1 && !text.startsWith("**", i)) {
                    builder.withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        appendInline(builder, text.substring(i + 1, end), linkColor, codeBackground, codeColor)
                    }
                    i = end + 1
                } else {
                    builder.append(marker)
                    i++
                }
            }

            text[i] == '[' -> {
                val labelEnd = text.indexOf("](", i + 1)
                val urlEnd = if (labelEnd > i) text.indexOf(')', labelEnd + 2) else -1
                if (labelEnd > i + 1 && urlEnd > labelEnd + 2) {
                    val label = text.substring(i + 1, labelEnd)
                    val url = text.substring(labelEnd + 2, urlEnd).trim()
                    if (url.startsWith("https://") || url.startsWith("http://")) {
                        val styles = TextLinkStyles(
                            style = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                        )
                        builder.withLink(LinkAnnotation.Url(url, styles)) {
                            appendInline(builder, label, linkColor, codeBackground, codeColor)
                        }
                        i = urlEnd + 1
                    } else {
                        builder.append(text[i])
                        i++
                    }
                } else {
                    builder.append(text[i])
                    i++
                }
            }

            else -> {
                builder.append(text[i])
                i++
            }
        }
    }
}
