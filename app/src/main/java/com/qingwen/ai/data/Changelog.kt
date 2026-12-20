package com.qingwen.ai.data

data class ChangelogRelease(
    val versionName: String,
    val versionCode: Int,
    val date: String,
    val title: String,
    val changes: List<String>,
)

/**
 * Built-in release notes. Keep this list in sync with CHANGELOG.md and
 * docs/update.json when cutting a release.
 */
object Changelog {
    val releases: List<ChangelogRelease> = listOf(
        ChangelogRelease(
            versionName = "1.2.0",
            versionCode = 3,
            date = "2026-12-20",
            title = "在线更新、更新日志与开源发布",
            changes = listOf(
                "新增软件内「更新日志」页面，按版本查看每一个改进。",
                "新增在线检查更新：依次读取 GitHub Pages 更新清单、GitHub Raw 与 GitHub Releases API，并支持自定义 HTTPS 更新源（兼容 Cloudflare Worker / Pages）。",
                "发现新版本时展示版本号、发布日期、更新摘要与下载入口；更新包不会自动安装，下载后由 Android 校验签名。",
                "设置页新增「更新与关于」卡片，集中显示当前版本、检查更新与更新日志入口。",
                "可将 update.json 托管在 Cloudflare 等任意 HTTPS 静态服务，并在设置中填入自定义更新源。",
                "开源至 GitHub：新增项目介绍网站、MIT License、贡献指南与 GitHub 发布配置。",
            ),
        ),
        ChangelogRelease(
            versionName = "1.1.0",
            versionCode = 2,
            date = "2026-12-20",
            title = "署名、附件与软件内版本号",
            changes = listOf(
                "加入「Powered by HYJ & DeepSeek」署名。",
                "新增图片、文本/代码、PDF、DOCX 附件与软件内预览；每条消息最多 5 个附件。",
                "图片以多模态 image_url 发送，文本类附件在本地提取文字后拼入问题上下文。",
                "设置页顶栏与页脚、历史抽屉显示软件版本号。",
            ),
        ),
        ChangelogRelease(
            versionName = "1.0.0",
            versionCode = 1,
            date = "2026-12-19",
            title = "首个可安装版本",
            changes = listOf(
                "原生 Android（Kotlin + Jetpack Compose）AI 对话客户端。",
                "支持多厂商配置、SSE 流式输出、停止与重试。",
                "DeepSeek 官方协议：深度思考、思考强度、联网搜索、深度思考搜索与参考来源。",
                "API Key 使用 Android Keystore 加密；仅允许 HTTPS；会话保存在本机。",
            ),
        ),
    )
}
