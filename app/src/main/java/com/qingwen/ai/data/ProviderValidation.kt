package com.qingwen.ai.data

object ProviderValidation {
    fun parseModels(text: String): List<String> {
        return text.split('\n', ',', '，')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    fun validateName(name: String): String? {
        return when {
            name.isBlank() -> "请填写厂商名称"
            name.length > 60 -> "厂商名称不能超过 60 个字符"
            name.any { it.code < 0x20 || it.code == 0x7f } -> "厂商名称包含无效字符"
            else -> null
        }
    }

    fun validateModels(models: List<String>): String? {
        if (models.isEmpty()) return "请至少填写一个模型 ID"
        for (model in models) {
            if (model.length > 128) return "模型 ID 过长"
            if (model.any { it.isWhitespace() || it.code < 0x20 || it.code == 0x7f }) {
                return "模型 ID 不能包含空格或控制字符：$model"
            }
        }
        return null
    }

    fun validateApiKey(apiKey: String, hasExistingKey: Boolean): String? {
        val key = apiKey.trim()
        if (key.isEmpty()) return if (hasExistingKey) null else "请填写 API Key"
        if (key.length > 4096) return "API Key 过长"
        if (key.any { it.code < 0x20 || it.code == 0x7f }) return "API Key 格式无效"
        return null
    }
}
