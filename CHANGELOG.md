# Changelog

本文件与应用内「更新日志」以及 [docs/update.json](docs/update.json) 保持同步。版本格式遵循语义化版本号思路；Android `versionCode` 为递增整数。

## [1.2.0] - 2026-12-20

### Added

- 软件内「更新日志」页面：`设置 → 更新与关于 → 更新日志`，展示 1.2.0、1.1.0、1.0.0 全部版本记录并标记当前版本。
- 在线检查更新：依次读取 GitHub Pages 的 `update.json`、GitHub Raw 与 GitHub Releases API；可在「更新源设置」填写自定义 HTTPS 更新清单地址（兼容 Cloudflare Worker / Pages）。
- 「更新与关于」卡片：当前版本号、检查更新、更新日志入口、发现新版本时的摘要/发布日期/下载入口、失败提示。
- 开源发布：GitHub 仓库、项目介绍网站（参考 [HYJ Space](https://hyj-hello.github.io/) 风格）、MIT License、Cloudflare Worker 更新清单镜像示例。
- 36 个 JVM 单元测试全部通过（新增 UpdateParser 与版本一致性测试）。

### Security

- 更新清单与下载地址必须是 HTTPS 且不含内嵌凭据；更新包不会由应用自动安装，下载后由 Android 系统校验签名。
- 重装/升级使用同一签名密钥，1.0.0 → 1.2.0 可直接覆盖安装，本地会话与配置保留。

## [1.1.0] - 2026-12-20

### Added

- 「Powered by HYJ & DeepSeek」署名：聊天空状态、输入栏底部、历史抽屉与设置页。
- 附件功能：图片（JPEG/PNG/GIF/WebP）、文本/代码、JSON/CSV/XML、PDF、DOCX；每消息最多 5 个，单文件 ≤ 20 MB，合计 ≤ 30 MB。
- 软件内附件预览：卡片、图片自适应预览、文本/PDF/DOCX 等宽可滚动提取文字；支持待发送与已发送附件。
- 图片按标准 OpenAI 兼容 `image_url` base64 数据发送；文本类附件本地提取后拼接为上下文资料块。
- 设置页顶栏/页脚与历史抽屉显示动态版本号（`BuildConfig`）。

### Security

- 附件通过系统文件选择器（SAF）读取，不申请存储权限；私有副本使用应用生成的 UUID 文件名并校验规范化路径。
- DOCX 解析禁用 DOCTYPE/外部实体；PDF 与文本提取设置页数/体积/字符上限。

## [1.0.0] - 2026-12-19

### Added

- 原生 Android 客户端（Kotlin 2.0.21 + Jetpack Compose + Material 3，minSdk 26 / targetSdk 35）。
- 多厂商 OpenAI 兼容协议配置：DeepSeek 官方、OpenAI、OpenRouter、硅基流动、Kimi、阿里云百炼、智谱、Gemini 预设与自定义接口。
- DeepSeek 官方扩展：`thinking`、`reasoning_effort`（low/high/max）、`deepseek_web_search`、`deepseek_read_url`、`server_tool_event` / `server_tool_calls` / `annotations`、多轮工具上下文回传。
- SSE 流式输出、停止、重试、Markdown 渲染、代码块/回答复制、token 用量。
- Android Keystore AES-256-GCM 保存 API Key；HTTPS-only；无日志拦截器；无统计/广告 SDK；禁止系统备份。

[1.2.0]: https://github.com/HYJ-hello/qingwen-ai/releases/tag/v1.2.0
[1.1.0]: https://github.com/HYJ-hello/qingwen-ai/releases/tag/v1.1.0
[1.0.0]: https://github.com/HYJ-hello/qingwen-ai/releases/tag/v1.0.0
