# 架构与关键决策

## 1. 约束与目标

- 目标平台：Android 8.0+（minSdk 26），原生 Kotlin + Jetpack Compose。
- 单用户、本机优先：不设自建后端，不经由任何中间服务器转发请求；API Key、会话只保存在设备上。
- 先保证个人使用的核心链路：配置厂商 → 选模型 → 提问 → 流式回答（含思考/联网/引用）→ 保存与继续对话。
- 工程、SDK、Gradle 缓存、临时目录均放 E 盘。

## 2. 分层

```text
Compose UI（ChatScreen / SettingsScreen / ProviderEditScreen）
        │  只读 AppUiState + 调用 ViewModel 方法
        ▼
QingwenViewModel（StateFlow<AppUiState>，所有业务编排）
        │  ├──────────────► AppRepository（filesDir 下的 JSON，原子写）
        │  │                     ├─ SecretStore（Keystore AES-GCM 密文）
        │  │                     └─ AttachmentStore（私有附件目录 + 解析/预览）
        │  ├──────────────► ChatApiClient
        │  │                     ├─ EndpointResolver
        │  │                     ├─ ChatRequestFactory
        │  │                     └─ ChatStreamParser
        │  └──────────────► UpdateChecker（1.2.0）
        │                            ├─ UpdateParser（静态清单 / GitHub Release）
        │                            └─ 多源回退：GitHub Pages → GitHub Raw → GitHub Releases API
        ▼
Material 3 主题 / MarkdownView / 自定义组件
```

- **ChatRequestFactory / ChatStreamParser / MarkdownParser / Format / TextDecoding / DocxTextExtractor / AttachmentClassifier / UpdateParser** 不依赖 Android API，可直接 JVM 单元测试。
- 只有一个 `QingwenViewModel`，避免为小项目引入多个 ViewModel + 复杂 DI 框架；`Factory` 内组装 `AppRepository` 与 `ChatApiClient`。
- 页面导航是轻量字符串路由（`chat` / `settings` / `edit`），配合 `BackHandler`；没有引入 Navigation Compose。
- 未使用 Room/DataStore：对话量大时每次全量重写 JSON 会变慢，但当前“个人对话存档”体量足够；模型层与存储层解耦，后续可替换。

## 3. 数据模型

`ProviderConfig(id, name, baseUrl, protocol, models, createdAt)` 可序列化；`protocol` 只有两种：

- `DEEPSEEK`：DeepSeek 官方 Chat Completions 协议（含 `thinking`、服务端搜索工具）。
- `OPENAI_COMPATIBLE`：标准 OpenAI 风格流式对话。

`ChatMessage` 保存 UI 渲染与后续请求所需的一切：

- `content`、`reasoning`：正文与累计思考文本（DeepSeek 多步思考按 delta 顺序拼接）。
- `toolCalls`：标准化后的搜索/打开网页/找词/阅读链接轨迹与来源；`serverToolCallsJson`：最终 `server_tool_calls` 原始 JSON，用于原样回传（含 `signature`）。
- `citations`、`usage`、`finishReason`、`error`、`stopped`、`thinkingMs`、`durationMs`。
- `attachments: List<Attachment>`（1.1.0）：用户消息的附件元数据（id、显示名、MIME、大小、kind、storedName、提取文本/截断标志/页数/图片尺寸）。`AttachmentStore` 将 SAF 选中的文件复制到 `filesDir/qingwen/attachments/<uuid>.<ext>`；`storedName` 由应用生成并做正则/规范化路径校验，避免路径穿越。

`AppSettings` 保存当前 active provider/model、默认 `thinkingEnabled` / `searchEnabled`、`reasoningEffort` 与 1.2.0 的 `updateManifestUrl`（可选的 Cloudflare/自定义 HTTPS 更新清单，默认空）。切换模型、退出重启后状态保持。

本地文件（`context.filesDir/qingwen/`）：

- `providers.json`：不含 API Key。
- `settings.json`
- `conversations.json`：完整对话列表。

写入通过临时文件 + `fd.sync()` + 原子重命名；并用 `Mutex` 序列化写操作，避免流式结束与用户操作同时落盘。

## 4. 生成流程

1. `sendMessage(text)` 校验当前厂商、模型与 API Key 状态，创建/更新用户消息，插入一条空的 assistant 占位消息，设置 `streamingMessageId`。
2. 从“占位前”的消息构建 `ChatTurn` 历史，读加密 API Key，启动 `ChatApiClient.stream(...)`。
3. 请求体由 `ChatRequestFactory`：
   - `stream: true`；
   - DeepSeek 协议始终发送 `thinking`，开启时附带 `reasoning_effort`；
   - 开启联网且 `model == deepseek-flash` 时发送 `tools: [deepseek_web_search, deepseek_read_url]`；
   - DeepSeek 历史 assistant 支持 `reasoning_content` 与原样 `server_tool_calls`；通用协议只发 `role/content`。
4. `ChatStreamParser.feed(data)` 将每个 SSE 事件转为 `ChatStreamEvent`（`ReasoningDelta` / `ContentDelta` / `ToolProgress` / `ToolsSnapshot` / `Citations` / `UsageUpdate` / `Finish` / `Done` / `Failed`）。
5. ViewModel 在主线程更新对应消息（StateFlow）。`ToolProgress` 按 `call.id` 合并，最终 `ToolsSnapshot` 以官方最终数据覆盖；`citation`、`usage`、`finishReason` 同理写入。
6. 完成、报错或被用户停止时统一进入 `finalizeAssistant`：计算 `thinkingMs`/`durationMs`、按 finish reason 与空内容补全中文错误、清除 streaming 标志、在 `NonCancellable` 中落盘。
7. “重试”只允许最后一条 assistant 消息使用：移除它，复用已有历史，以当前厂商/模型重新生成。

### 4.2 附件流程（1.1.0）

1. 输入栏回形针通过 `ActivityResultContracts.OpenMultipleDocuments()` 调起系统文件选择器；应用不申请存储权限。
2. `QingwenViewModel.importAttachments` 串行调用 `AttachmentStore.import(uri)`，将文件复制到私有目录并设上限（单文件 20 MB、最多 5 个、合计 30 MB、提取文本合计 120,000 字符）。成功后加入 `AppUiState.pendingAttachments`；失败的文件立即删除，错误通过 notice 展示。
3. 类型判定：`AttachmentClassifier` 按扩展名/MIME 分成 IMAGE（JPEG/PNG/GIF/WebP）、TEXT（txt/md/csv/json/代码等）、PDF、DOCX；其他类型拒绝并给出提示。图片用 `BitmapFactory` 仅解码边界校验并记录尺寸；文本按 BOM/严格 UTF-8/GB18030 解码并限制 30,000 字符；PDF 用 PDFBox-Android 的 `PDFTextStripper`（最多前 200 页，加密/无文字给出中文错误）；DOCX 用纯 JVM 的 `DocxTextExtractor`（安全 DOM 配置、限制 XML 8 MB）。
4. 待发送附件在输入栏上方显示卡片，点击 `AttachmentPreviewDialog` 预览：图片经 `loadPreviewBitmap` 下采样至最长边约 1600 后显示；文本/PDF/DOCX 显示 `extractedText` 等宽可滚动文字并标注截断。可移除待发送附件并删除私有副本。
5. 发送时 `sendMessage` 把 `pendingAttachments` 绑定到用户消息并交给 `startAssistantReply`。`buildHistory` 在 IO 线程把附件转换成 `ChatAttachmentPayload`：文本类保留提取文本；图片读取私有文件编码为 `data:<mime>;base64,...`。
6. `ChatRequestFactory.buildUserContent` 把用户文本 + 文本附件拼接为一个 `{"type":"text"}` 块；每张图片追加 `{"type":"image_url","image_url":{"url":...}}`。无附件时仍是原始字符串 `content`，保持 1.0.0 行为与测试兼容。DeepSeek 官方仅 `deepseek-flash` 支持图片，发送前在 ViewModel 拦截其他模型。
7. 会话删除/清空/新建/切换时清理对应私有文件；启动时在界面开放前 `cleanupOrphans(referenced)`（传入所有会话引用的 storedName 集合）清理异常中断留下的孤立附件。

### 4.3 更新日志与在线检查更新（1.2.0）

- `data/Changelog.kt`：纯 Kotlin 的版本记录（versionName、versionCode、date、title、changes），当前为 1.2.0 / 1.1.0 / 1.0.0。`ChangelogScreen` 以时间线卡片展示并标记 `BuildConfig.VERSION_CODE` 对应版本；`UpdateConsistencyTest` 验证其与 `BuildConfig`、`docs/update.json` 一致。
- `AppUiState` 新增 `updateChecking`、`updateResult: UpdateCheckResult?`、`updateError: String?`。`checkForUpdates()` 调用 `UpdateChecker.check(customManifestUrl, BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME)`，在 `viewModelScope` 中执行并映射异常为中文错误；检查期间按钮禁用并显示进度。
- `UpdateChecker` 的源顺序：
  1. 用户在「更新源设置」填写的自定义 HTTPS `update.json`（例如 Cloudflare Worker）
  2. `https://hyj-hello.github.io/qingwen-ai/update.json`（GitHub Pages）
  3. `https://raw.githubusercontent.com/HYJ-hello/qingwen-ai/main/docs/update.json`（GitHub Raw）
  4. `https://api.github.com/repos/HYJ-hello/qingwen-ai/releases/latest`（GitHub Releases API）
- 静态清单字段：`versionName`、`versionCode`、`publishedAt`、`changelog[]`、`downloadUrl`、`releaseNotesUrl`、`minimumSupportedVersionCode`（应用解析后三项中的 URL 必须是 HTTPS 且无内嵌凭据）。GitHub Release 解析 `tag_name`、`html_url`、`published_at`、`assets[]`（优先非 debug APK 的 `browser_download_url`）、`body` 中的 `<!-- qingwen:versionCode=N -->` 标记；没有标记时用语义化版本名比较（忽略 `-debug` 后缀）。
- 版本判断：有 `versionCode` 时 `remote.versionCode > BuildConfig.VERSION_CODE`；否则比较版本名。结果包含 `source`，UI 展示来源与更新摘要；仅打开外部 HTTPS 下载/发布链接，不自动安装、不下载 APK。
- 更新源设置校验：`saveUpdateManifestUrl` 只接受空字符串或合法 HTTPS URL（OkHttp `HttpUrl`，禁止 userinfo，长度 ≤ 2048），保存到 `settings.json` 并清除旧的检查结果/错误。Cloudflare Worker 示例位于 `docs/cloudflare-worker/`，用 Wrangler 部署后把 `.../update.json` 填入应用即可。
- 源码/网站发布：`docs/` 同时作为 GitHub Pages 站点根目录（`.nojekyll`），包含 `index.html`、`assets/style.css`、`assets/site.js`、`assets/logo.svg` 与 `update.json`。网站不调用应用逻辑、不包含任何 API Key。

### 4.1 结束与异常

- HTTP 非 2xx 由 `EventSourceListener.onFailure` 的 `response` 映射为中文错误（400 的详细服务端信息会截断到 300 字）；401/402/429/5xx 等只展示安全固定文案。
- 生成中途失败时官方可能在 HTTP 200 流中返回 `error` 对象：解析后作为 `Failed` 事件，保留已生成的部分内容并展示错误卡。
- 超时（连接 20s、读 5 分钟、写 30s）、未知主机、TLS 异常、网络中断都有固定中文提示。
- `followRedirects(false)`：避免 Authorization 被重定向到其他主机；`retryOnConnectionFailure(false)`：避免未经用户同意重复发送计费 POST。
- Flow 使用 `Channel.UNLIMITED` 缓冲，防止慢 UI 帧导致 token 丢失；用户停止通过取消协程触发 `awaitClose { eventSource.cancel() }`。

## 5. DeepSeek 流式扩展的解析

- **思考**：优先读 `delta.reasoning_content`，不存在时读 `delta.reasoning`（OpenRouter 等）。空字符串忽略。
- **服务端工具过程**：`choice.server_tool_event.type == call_started | call_completed`，`call` 内解析 `id/type/kind/action/status/sources/page/error`。`action.type` 可为 `search`、`open_page`、`find_in_page`、`read_link`。
- **最终快照**：最后一个 chunk 的 `delta.server_tool_calls` 是「步骤 → calls」两层数组；将其拍平为 `List<ToolCallTrace>` 用于 UI，同时保存整个数组的 `toString()` 原样回传。`delta.annotations` 解析 `url_citation` 为 `Citation`。
- **用量**：`prompt_tokens`、`completion_tokens`、`total_tokens`、`prompt_cache_hit_tokens`、`completion_tokens_details.reasoning_tokens`、`usage.server_tool_use.tool_search`。缺失字段为 0。
- **结束**：`finish_reason` 记入 `ChatStreamParser.finishReason`；收到 `[DONE]` 发出 `Done(finishReason)`；若服务端直接关闭流，`onClosed` 也会发出 `Done`。

## 6. UI 设计

- 主题：暖纸色背景（浅色 `#F6F2E9`，深色 `#0D1614`）+ 松石绿主色；中文标题使用系统 Serif 形成编辑感，正文使用系统 Sans；圆角与间距统一。
- 空状态使用留白、编号提示词与右上同心圆纹样；不做通用 AI 渐变紫模板。
- 消息长列表使用 `LazyColumn` + 稳定 key；新消息/切换会话滚到底部，流式时仅在用户接近底部时跟随，避免打断向上回看。
- 思考面板默认折叠，标题行展示状态（正在深度思考 / 已深度思考用时 / 思考过程）；联网面板默认折叠，显示“正在联网检索 · n 步 · m 个来源”。来源卡片与引用可点击，仅对 `http/https` 调起系统浏览器。
- 无障碍：交互控件带中文 `contentDescription`；主要按钮 ≥ 40dp 触控高度，颜色对比遵循浅/深两套 M3 color scheme。
- 输入框为多行 `BasicTextField`，位于圆角 Surface 内；流式时发送按钮变为停止；输入栏上方是功能胶囊和模型切换。
- 1.1.0：输入框左侧回形针、导入中进度指示、待发送附件横向卡片（点击预览/×移除）；用户消息下方显示已发送附件卡片并可再次预览；空状态/输入栏底部/抽屉/设置页统一显示「Powered by HYJ & DeepSeek」；设置顶栏与抽屉显示 `BuildConfig.VERSION_NAME`，设置页脚显示 `v1.1.0 (2)`。
- 1.2.0：设置页新增「更新与关于」卡片（当前版本、检查更新、更新日志、更新源设置、结果/错误区）；新增 `ChangelogScreen` 更新日志时间线；更新源对话框支持自定义 HTTPS/Cloudflare 清单；项目网站以 GitHub Primer 风格复刻 HYJ Space 的 900px 居中列、等宽品牌标题、彩色 Label 与页脚，支持亮 / 暗 / 跟随系统三态主题与 SHA-256 复制。

## 7. 为什么不用现成聊天 SDK / 日志拦截器

- 现成 SDK 通常隐藏了 DeepSeek 的 `server_tool_calls` / `server_tool_event` 等扩展字段，无法“原样回传”历史。自建薄层可直接保留这些字段。
- OkHttp 的 `HttpLoggingInterceptor` 会输出 `Authorization` 头；本项目完全不使用，也不做请求体日志。错误映射只展示固定文案或服务端 error message。

## 8. 后续演进

- 会话搜索、导出、重新生成任意一条、停止前手动编辑提示。
- 把对话存储替换为 Room/加密数据库；按需清理旧会话。
- 为多模态/文件补上内容块模型；为 Responses API 添加单独协议实现。
- 后续可接入 DeepSeek Files API / `rich_layout_recognition` 以保留复杂版式；当前采用本地提取以兼容所有 OpenAI 兼容厂商、避免额外服务端解析费用。
- 通过可选签名配置支持自用 release APK；加入可选的生物识别解锁 Keystore 密钥。
