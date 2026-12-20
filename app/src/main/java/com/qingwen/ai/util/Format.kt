package com.qingwen.ai.util

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatRelativeTime(timestamp: Long, now: Long = System.currentTimeMillis()): String {
    val diff = (now - timestamp).coerceAtLeast(0)
    return when {
        diff < 60_000 -> "刚刚"
        diff < 3_600_000 -> "${diff / 60_000} 分钟前"
        diff < 86_400_000 -> "${diff / 3_600_000} 小时前"
        diff < 2 * 86_400_000 -> "昨天"
        diff < 7 * 86_400_000 -> "${diff / 86_400_000} 天前"
        else -> SimpleDateFormat("MM月dd日", Locale.CHINA).format(Date(timestamp))
    }
}

fun formatThinkingDuration(ms: Long): String {
    val seconds = (ms.coerceAtLeast(0) / 1000.0)
    return when {
        seconds < 0.1 -> "不到 0.1 秒"
        seconds >= 60 -> "${(seconds / 60).toInt()} 分 ${(seconds % 60).toInt()} 秒"
        else -> String.format(Locale.US, "%.1f 秒", seconds)
    }
}

fun readableHost(url: String?): String {
    if (url.isNullOrBlank()) return ""
    return url.toHttpUrlOrNull()?.host?.removePrefix("www.") ?: url
}

fun isWebUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val lower = url.lowercase()
    return lower.startsWith("https://") || lower.startsWith("http://")
}

fun formatFileSize(bytes: Long): String {
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.2f MB", bytes / 1048576.0)
    }
}
