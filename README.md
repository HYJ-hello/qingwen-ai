# 轻问 AI · Qingwen AI

[项目网站](https://hyj-hello.github.io/qingwen-ai/) · [GitHub 仓库](https://github.com/HYJ-hello/qingwen-ai) · [Releases](https://github.com/HYJ-hello/qingwen-ai/releases) · [更新日志](CHANGELOG.md) · [安全模型](docs/SECURITY.md) · [MIT License](LICENSE)

一个为个人使用设计的原生安卓 AI 对话客户端。填入自己的厂商 API Key，即可在简洁的「纸张 + 松石绿」界面里与模型对话。针对 DeepSeek 官方接口，支持 **深度思考**、**思考强度**、**联网搜索**、**深度思考搜索**、搜索过程展示与参考来源引用，并支持发送图片、文本/代码、PDF 与 DOCX 附件及软件内预览。

当前版本 **1.2.0**（versionCode `3`）。界面与文档署名 **Powered by HYJ & DeepSeek**；设置页顶栏/页脚与历史抽屉均显示应用版本号；新增软件内更新日志、在线检查更新与开源项目网站。

> 个人开源项目，与 DeepSeek 或任何模型厂商无关联。使用各厂商 API 时请遵守其服务条款与计费规则。代码以 MIT License 开源。

## 功能

- **多厂商配置**：内置 DeepSeek 官方、OpenAI、OpenRouter、硅基流动、月之暗面 Kimi、阿里云百炼、智谱 AI、Google Gemini 等预设，也可以添加任意 OpenAI 兼容 `/chat/completions` 接口；地址、模型 ID 均可编辑。
- **流式对话**：SSE 逐字输出，显示停止按钮；停止后保留已生成内容，并可继续提问。
- **DeepSeek 深度思考**：按官方 Chat Completions 扩展发送 `thinking` 与 `reasoning_effort`（快速 `low` / 均衡 `high` / 深度 `max`）；流式解析 `reasoning_content`，以可折叠的「思考过程」展示。
- **DeepSeek 联网搜索**：在 `deepseek-flash` 上声明 `deepseek_web_search` / `deepseek_read_url` 服务端工具。关闭深度思考时是联网搜索；同时开启深度思考时自动成为「深度思考搜索」；展示搜索词、打开网页、页内查找、来源卡片，并渲染最终 `annotations` 引用。
- **多轮工具上下文**：保存并原样回传 DeepSeek 返回的 `server_tool_calls`（含链接阅读签名），同时回传历史推理内容，使后续轮次可以延续上一轮的检索结果。
- **推理内容兼容**：第三方兼容接口若返回 `reasoning_content` 或 OpenRouter 风格 `reasoning`，同样会显示在思考面板。
- **Markdown 渲染**：标题、段落、粗体/斜体/删除线、行内代码、链接、列表、引用、代码块、分割线；代码块支持一键复制，整条回答支持复制。
- **本地会话**：对话保存在应用私有目录，历史抽屉可切换、删除；设置页可一键清空全部会话。对话标题自动取首条消息前 24 个字符。
- **附件（1.1.0 新增）**：输入栏回形针按钮通过系统文件选择器多选文件；支持图片（JPEG/PNG/GIF/WebP）、纯文本/代码/JSON/CSV/XML 等、PDF（本地提取文字）和 DOCX（本地提取段落文字）。每条消息最多 5 个附件，单文件 ≤ 20 MB、合计 ≤ 30 MB，提取文本 ≤ 30,000 字符/文件、合计 ≤ 120,000 字符。
- **软件内预览（1.1.0 新增）**：待发送附件以卡片显示，点击可打开预览对话框：图片按比例缩放显示；文本/PDF/DOCX 显示等宽、可滚动、可选择的提取文字，并提示截断。已发送消息里的附件卡片同样可点击预览；待发送附件可单个移除。
- **附件发送方式**：图片作为标准 OpenAI 兼容的 `image_url` base64 data URL 多模态内容发送（DeepSeek 官方文档说明 `deepseek-flash` 支持 JPEG/PNG/GIF/WebP）；文本/PDF/DOCX 以带「【附件 n：文件名】…【附件结束】」分隔的资料文本块拼入用户消息。无文字时可直接发送附件，默认提示「请阅读并分析我上传的附件。」。
- **署名与版本（1.1.0 新增）**：空状态、输入栏底部、历史抽屉和设置页显示「Powered by HYJ & DeepSeek」；版本号动态读取 `BuildConfig.VERSION_NAME` / `VERSION_CODE`。
- **使用体验**：首次启动有配置引导与示例提示词；跟随系统浅色/深色主题；底部输入栏可随时切换深度思考、联网搜索与当前模型；中文界面，边到边布局，适配输入法。
- **安全设计**：API Key 由 Android Keystore 加密；仅允许 HTTPS；不跟随重定向；不使用日志拦截器；不接入任何统计、广告或第三方 SDK。详见下文与 [SECURITY.md](docs/SECURITY.md)。
- **软件内更新日志（1.2.0 新增）**：设置 → 更新与关于 → 更新日志，按版本展示 `Changelog.releases`（1.2.0 / 1.1.0 / 1.0.0）的标题、日期与改动条目，并用「当前版本」标记 `BuildConfig.VERSION_CODE` 对应版本；底部保留署名。
- **在线检查更新（1.2.0 新增）**：设置 → 更新与关于 → 检查更新。`UpdateChecker` 依次尝试 GitHub Pages `update.json`、GitHub Raw `update.json`、GitHub Releases API `/releases/latest`；成功时解析版本号、versionCode、发布日期、更新摘要与下载/发布页 URL。`hasUpdate` 由 versionCode 优先判断，缺失时回退语义化版本比较。发现新版展示摘要与「前往下载」；已是最新时给出明确提示；全部源失败时显示中文错误，不崩溃。
- **自定义 HTTPS 更新源（Cloudflare）**：在「更新源设置」中可把任意 HTTPS 托管的 `update.json`（例如 Cloudflare Worker / Pages）作为优先源；仓库自带 [`docs/cloudflare-worker`](https://github.com/HYJ-hello/qingwen-ai/tree/main/docs/cloudflare-worker) 代理脚本与部署说明。自定义地址与清单内 URL 都会做 HTTPS + 无内嵌凭据校验；应用只打开下载页，不自动安装 APK。
- **开源发布（1.2.0）**：源码公开在 [HYJ-hello/qingwen-ai](https://github.com/HYJ-hello/qingwen-ai)，项目网站 [hyj-hello.github.io/qingwen-ai](https://hyj-hello.github.io/qingwen-ai/) 参考 [HYJ Space](https://hyj-hello.github.io/) 的 GitHub Primer 风格（900px 列宽、等宽品牌标题、彩色标签、亮/暗/跟随系统主题），提供更新日志、下载入口与安全/架构文档链接；`docs/update.json` 同时是在线更新清单。

## 界面一览

| 页面 | 内容 |
| --- | --- |
| 聊天（空状态） | 「把问题，交给思考。」主视觉、配置提示卡、三个示例提示词与「Powered by HYJ & DeepSeek」署名；左上角进入历史，顶部可切换模型。 |
| 聊天（对话中） | 用户气泡与附件卡片；AI 回答带头像与模型名；可折叠的深度思考面板、联网检索面板、参考来源、token 用量、复制按钮、失败重试；底部为署名与免责提示。 |
| 输入栏与附件 | 回形针添加附件（多选）、导入中的进度指示、附件卡片横向列表（点击预览/移除）、可选问题文本；无文字时也可发送附件。 |
| 附件预览对话框 | 文件图标、名称、大小/类型/页数/字数/图片尺寸；图片预览或等宽文本预览；关闭按钮。 |
| 模型选择底部面板 | 按厂商列出模型胶囊，点击即切换当前厂商与模型。 |
| 历史抽屉 | 最近对话列表、相对时间、删除确认；底部进入「模型与设置」。 |
| 模型与设置 | 厂商卡片（协议、密钥状态、模型胶囊）、生成偏好（默认思考/搜索 + 思考强度）、**更新与关于**（版本号、检查更新、更新日志与更新源设置）、隐私说明与清空会话。 |
| 更新日志（1.2.0） | 版本记录时间线：版本号/日期/标题/改动列表，当前版本标签，底部署名。 |
| 更新检查结果（1.2.0） | 当前版本 vX (Y)；检查中状态；已是最新；发现新版本卡片（摘要、发布日期、来源、下载按钮）；错误提示；自定义更新源对话框。 |
| 添加/编辑厂商 | 预设选择、HTTPS 地址校验、接口类型切换、API Key 可见性切换与加密保存提示、模型 ID 批量填写、删除确认。 |

界面代码全部为 Jetpack Compose，无 XML 布局。应用图标与主题色也随项目提供。

## 技术栈

- Kotlin `2.0.21`，Android Gradle Plugin `8.7.3`，Gradle `8.10.2`
- Jetpack Compose（BOM `2024.09.03`）+ Material 3；`minSdk 26`、`targetSdk / compileSdk 35`
- OkHttp `4.12.0` + `okhttp-sse`（SSE 流式读取）
- kotlinx.serialization `1.7.3`（JSON 与本地持久化）
- PDFBox-Android `2.0.27.0`（PDF 本地文字提取；传递依赖 BouncyCastle 仅用于 PDF 加密相关能力）
- Kotlin Coroutines / StateFlow、ViewModel、Android Keystore + AES-256-GCM

## 在 E 盘构建（不占用 C 盘项目空间）

本项目的源码、Android SDK、Gradle 用户目录、构建缓存、临时文件全部放在 E 盘：

| 用途 | 路径 |
| --- | --- |
| 工程根目录 | `E:\Android\QingwenAI` |
| Android SDK | `E:\Android\Sdk` |
| Gradle 用户目录 / 依赖缓存 | `E:\Android\gradle-home` |
| 临时目录 | `E:\Android\tmp` |
| Android 用户配置 | `E:\Android\android-user-home` |
| 本地 Gradle 8.10.2（备用） | `E:\Android\tools\gradle-8.10.2` |
| 已下载的发行包 | `E:\Android\downloads` |

`scripts\build-on-e.ps1` 会设置上述环境变量并设置 `JAVA_HOME` 为 JDK 21（`C:\Program Files\Eclipse Adoptium\jdk-21.0.1.12-hotspot`，只读取它来运行工具）。`gradle.properties` 不再硬编码本机 JDK 路径，便于在 GitHub/其他电脑构建；直接运行 `gradlew` 时请确保 `JAVA_HOME` 指向 JDK 17–23（推荐 21）。

```powershell
cd E:\Android\QingwenAI
powershell -ExecutionPolicy Bypass -File .\scripts\build-on-e.ps1 clean testDebugUnitTest lintDebug assembleDebug assembleRelease
```

生成的安装包：

```text
E:\Android\QingwenAI\app\build\outputs\apk\debug\app-debug.apk
```

### 已构建并验证的 APK

| 文件 | 包名 / 版本 | 大小 | SHA-256 |
| --- | --- | --- | --- |
| `dist\qingwen-ai-1.2.0.apk` | `com.qingwen.ai` / `1.2.0`（versionCode 3，本地自签名 release，APK Signature Scheme v2） | 约 7.57 MB | `bfcbbaab622106a41889060879c81197ac2e316156b789455e5f7cb351eb116d` |
| `dist\qingwen-ai-1.2.0-debug.apk` | `com.qingwen.ai.debug` / `1.2.0-debug`（versionCode 3，Android 默认调试签名） | 约 26.68 MB | `a4f0a251e36f3659fb0a48071b62904ef9655dbff4bf03186fb5ba88b36e34ed` |

`dist\SHA256SUMS.txt` 保存 1.0.0 / 1.1.0 / 1.2.0 全部 APK 的校验值。GitHub Release `v1.2.0` 上传的 `qingwen-ai-1.2.0.apk` 与此表一致。推荐安装 release 包：

```powershell
adb install -r E:\Android\QingwenAI\dist\qingwen-ai-1.2.0.apk
```

已安装 1.0.0 / 1.1.0 的设备可直接覆盖升级到 1.2.0（同一签名密钥、versionCode 更高，会话与已保存配置保留）。也可在应用内：设置 → 更新与关于 → 检查更新。Debug 包的包名是 `com.qingwen.ai.debug`，可与 release **同时安装**：

```powershell
adb install -r E:\Android\QingwenAI\dist\qingwen-ai-1.2.0-debug.apk
```

### 签名

`assembleRelease` 启用了 R8 代码压缩与资源压缩。工程根目录的 `keystore.properties` 指向本机 E 盘的 `signing\qingwen-release.jks`（均为个人发布密钥，已在 `.gitignore` 中排除，不会进入版本控制或 APK）。请自行备份这两个文件；丢失后无法对已安装的同一包名应用进行覆盖升级。若要对外发布，请改为使用你自己的正式签名密钥并妥善保管。若删除这两个文件，`assembleRelease` 仍可运行，但只会得到未签名的 release APK。

> 如果要把工程移到其他电脑/目录，请相应修改 `local.properties` 的 `sdk.dir` 以及构建脚本中的 E 盘路径，并让 `JAVA_HOME` 指向 JDK 21（或直接在 Android Studio 中打开）。根目录的 `.gradle`、`.kotlin`、`build`、`app/build`、`local.properties`、`keystore.properties`、`signing/`、`dist/` 都在 `.gitignore` 中排除，不会进入 GitHub 仓库。

### 网络镜像说明

当前网络无法直连 Maven Central 与 Gradle Plugin Portal，因此：

- `settings.gradle.kts` 优先使用阿里云 Maven 镜像（`public`、`google`、`gradle-plugin`），并保留 Google 官方仓库与官方备选仓库；AGP 与 AndroidX 来自 `google()`。
- `gradle/wrapper/gradle-wrapper.properties` 使用华为云 Gradle 镜像，并固定了官方发行版的 SHA-256
  `31c55713e40233a8303827ceb42ca48a47267a0ad4bab9177123121e71524c26`。Gradle Wrapper 已实际下载并通过校验。网络可直连官方源时，可以改回 `https://services.gradle.org/distributions/gradle-8.10.2-bin.zip` 与标准 `mavenCentral()` / `gradlePluginPortal()`。
- 首次构建时 AGP 还自动向 `E:\Android\Sdk` 安装了 `build-tools;34.0.0`（部分任务需要）。

## 首次使用

1. 安装并打开「轻问 AI」。
2. 点击空状态里的「去设置」或左上角菜单 →「模型与设置」。
3. 默认已有「DeepSeek 官方」厂商，点铅笔图标，填入在 DeepSeek 开放平台申请的 API Key，保存。密钥输入框默认隐藏，可用眼睛图标临时查看。
4. 回到聊天页，在顶部或输入栏「切换模型」选择 `deepseek-flash`（联网搜索）或 `deepseek-v4-pro`。
5. 在输入栏上方切换「深度思考」「联网搜索」，输入问题并发送。
6. 点输入栏左侧回形针添加附件：选择图片、文本/代码、PDF 或 DOCX；导入成功后附件卡片显示在输入框上方，点击卡片预览，点 × 移除。可只发附件，也可加一句你的问题再发送。
7. 要接入其他厂商：设置 → 添加厂商 → 选择预设（或「自定义厂商」）→ 填写 API 地址、API Key、模型 ID（每行一个）→ 保存。
8. 在「模型与设置 → 更新与关于」查看当前版本、点「更新日志」阅读版本记录，或点「检查更新」联网检查 GitHub Pages / GitHub Releases 是否有新版本；「更新源设置」可填入自己的 Cloudflare Worker `update.json` 地址。

### DeepSeek 协议说明（2026-12-20 复核）

参考官方文档：

- [Chat Completions API](https://api-docs.deepseek.com/zh-cn/api/create-chat-completion/)
- [思考模式](https://api-docs.deepseek.com/zh-cn/guides/thinking_mode/)
- [联网工具（服务端工具）](https://api-docs.deepseek.com/zh-cn/guides/web_tools/)
- [构建 Chatbot](https://api-docs.deepseek.com/zh-cn/guides/build_a_chatbot/)
- [图像理解](https://api-docs.deepseek.com/zh-cn/guides/vision/)
- [文件解析](https://api-docs.deepseek.com/zh-cn/guides/document_parsing/)

实现要点：

- 默认接口地址 `https://api.deepseek.com`，请求 `POST /chat/completions`，`Authorization: Bearer <API Key>`，`stream: true`。
- 深度思考开关：`"thinking": {"type": "enabled" | "disabled"}`；开启时附带 `reasoning_effort`，支持 `low` / `high` / `max`。官方文档说明思考模式下 `temperature` 等采样参数无效，因此应用不发送这些参数。
- 联网工具通过 Chat Completions 的扩展字段声明：`tools: [{"type":"deepseek_web_search"},{"type":"deepseek_read_url"}]`。按官方说明，联网工具应使用 `deepseek-flash`；因此应用对 `deepseek-v4-pro` 等其他模型不声明联网工具（界面也会提示并禁用联网开关）。`tool_choice` 不强制指定服务端工具。
- 流式响应解析：`delta.reasoning_content`、`delta.content`、`server_tool_event`（`call_started` / `call_completed`）、最终 chunk 的 `delta.server_tool_calls` / `delta.annotations`、`usage` 与 `finish_reason`；SSE `data: [DONE]` 结束。
- 多轮对话：对 DeepSeek 官方协议，应用保留 assistant 消息的 `reasoning_content` 与最终 `server_tool_calls` 原始 JSON，并在后续请求中原样回传（带工具时官方要求回传历史推理）。
- 图片附件：`deepseek-flash` 支持在 `user` 消息的 `content` 数组中使用 `{"type":"image_url","image_url":{"url":"data:image/jpeg;base64,…"}}`；应用读取本地图片并以内联 Base64 发送，支持 JPEG/PNG/GIF/WebP。官方说明图片实际格式由内容判断，单图 ≤ 32 MiB、单边 ≤ 8192 像素；应用采用更保守的单文件 ≤ 20 MB 限制。`deepseek-v4-pro` 或其他 DeepSeek 模型附带图片时会在发送前提示并拦截，需切换 `deepseek-flash` 或移除图片。
- 文档/文本附件：为保证第三方 OpenAI 兼容厂商同样可用，应用在本地提取文本并拼入用户消息（不是上传 DeepSeek Files API，不产生额外的服务端解析费）。PDF 通过 PDFBox-Android 提取文字（加密或扫描件无文字时会拒绝并说明）；DOCX 解析 `word/document.xml` 的段落、Tab 与换行；纯文本先按 UTF-8（含 BOM）/UTF-16 识别，失败时回退 GB18030。单文件提取最多 30,000 字符，超出会在文本块中标记「已截断」。
- 结束原因：`length` 时提示内容可能不完整；`content_filter`、`insufficient_system_resource`、`aborted` 等映射为中文错误提示。

厂商模型 ID 会随时间变化，因此除 DeepSeek 官方预设外，其他预设只填好名称与接口地址，模型 ID 由用户按厂商控制台文档填写。第三方厂商若也提供 DeepSeek 模型，仍走「OpenAI 兼容」协议：可以流式对话和展示推理内容，但**不会**获得 DeepSeek 官方专有的联网工具支持。

## 项目结构

```text
E:\Android\QingwenAI
├─ app/src/main/java/com/qingwen/ai/
│  ├─ MainActivity.kt                入口 Activity
│  ├─ QingwenViewModel.kt            UI 状态、会话、生成、配置管理
│  ├─ data/
│  │  ├─ Models.kt                   Provider / Conversation / ChatMessage 等模型
│  │  ├─ Attachment.kt               附件模型、限制、类型分类与 MIME 规范化
│  │  ├─ AttachmentStore.kt          附件导入/解析/预览位图/发送编码/清理
│  │  ├─ Changelog.kt                软件内版本更新日志（1.0.0 → 1.2.0）
│  │  ├─ ProviderPresets.kt          厂商预设
│  │  ├─ ProviderValidation.kt       表单校验
│  │  └─ AppRepository.kt            JSON 本地持久化（私有 filesDir）
│  ├─ security/SecretStore.kt        Android Keystore AES-256-GCM 密文存储
│  ├─ network/
│  │  ├─ EndpointResolver.kt         HTTPS 与 chat/completions 地址规范化
│  │  ├─ ChatRequestFactory.kt       请求体构建（DeepSeek / OpenAI 兼容）
│  │  ├─ ChatStreamParser.kt         SSE chunk 解析（无 Android 依赖）
│  │  ├─ ChatApiClient.kt            OkHttp SSE + 错误映射
│  │  └─ UpdateChecker.kt            在线更新清单/GitHub Release 解析与多源回退
│  ├─ util/Markdown.kt               Markdown 块解析
│  ├─ util/DocxTextExtractor.kt      DOCX 正文提取（纯 JVM，可单测）
│  ├─ util/TextDecoding.kt           UTF-8/UTF-16/GB18030 文本解码
│  ├─ util/Format.kt                 时间、URL、文件大小展示工具
│  └─ ui/                            Compose 页面、AttachmentUi、UpdateUi、ChangelogScreen、主题
├─ app/src/test/…                    单元测试（JUnit4）
├─ app/src/main/res/…                图标、主题、备份与网络安全配置
├─ docs/ARCHITECTURE.md              架构与关键决策
├─ docs/SECURITY.md                  安全模型、威胁与边界
├─ docs/index.html + assets/         项目介绍网站（GitHub Pages，风格参考 HYJ Space）
├─ docs/update.json                  在线检查更新清单（GitHub Pages）
├─ docs/cloudflare-worker/           Cloudflare Worker 更新清单镜像示例
├─ CHANGELOG.md / LICENSE / CONTRIBUTING.md
├─ scripts/build-on-e.ps1            全 E 盘构建脚本
├─ settings.gradle.kts / build.gradle.kts
└─ gradlew / gradlew.bat / gradle/wrapper
```

## 测试

运行：

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\build-on-e.ps1 testDebugUnitTest
```

单元测试覆盖：

- DeepSeek 请求体构建：`thinking` / `reasoning_effort`、`deepseek_web_search` / `deepseek_read_url` 仅在 `deepseek-flash` + 联网开启时声明、历史 `reasoning_content` 与 `server_tool_calls` 回传、通用厂商不发送 DeepSeek 扩展字段。
- SSE 解析：推理/正文增量、`server_tool_event` 调用进度、最终 `server_tool_calls`、`annotations` 引用、`usage`、`finish_reason`、`[DONE]`、流内 `error`。
- Endpoint 规范化与安全限制：HTTPS、拒绝明文、userinfo、query、fragment。
- 厂商表单校验、模型 ID 解析。
- Markdown 块解析（标题、列表、引用、代码围栏含未闭合状态、分割线）。
- **1.1.0 新增：29 个 JVM 单元测试全部通过**——附件分类与 MIME 规范化、请求体中的文本附件上下文块与图片 `image_url` 多模态内容块、UTF-8/BOM/UTF-16/GB18030 解码、DOCX 段落/Tab/换行提取与截断/缺少正文错误。
- **1.2.0 新增：36 个 JVM 单元测试全部通过**——新增 `UpdateParserTest`（静态清单、GitHub Release API、版本比较、HTTPS 校验）与 `UpdateConsistencyTest`（`Changelog`、`BuildConfig`、`docs/update.json` 版本一致性）。

> 没有包含真机/模拟器 UI 自动化测试；真实账号的 API 调用需要你的 API Key，因此未在仓库中内置或执行付费请求。

## 已知边界

- 仅支持 OpenAI 兼容的 Chat Completions 流式接口；不支持 Anthropic Messages、Responses API、Gemini 原生协议等。
- 附件目前仅支持图片（JPEG/PNG/GIF/WebP）、纯文本/代码类、PDF（可提取文字的文本型 PDF，最多前 200 页）与 DOCX；不支持 PPT/PPTX、XLS/XLSX、旧版 DOC、EPUB、加密 PDF、扫描版 PDF 的 OCR，以及压缩包/音视频。扫描版 PDF 可截图后作为图片发送。
- 附件在本地提取文字后发送（没有接入 DeepSeek Files API / 服务端文档解析），因此复杂版式（表格、公式图像、批注、页眉页脚）可能丢失；文件内容与提取文本会发送给当前配置的模型厂商，请勿上传你不愿分享给该厂商的敏感文件。
- 单条消息最多 5 个附件、单文件 ≤ 20 MB、合计 ≤ 30 MB；单文件提取文本 ≤ 30,000 字符、合计 ≤ 120,000 字符；超出会在预览/消息中提示截断或拒绝。
- 暂不支持语音输入、朗读、提示词管理、导出会话和分支编辑。
- 仅允许 HTTPS API 地址；本机 HTTP 服务（如未加 TLS 的 Ollama）当前会被拒绝。
- 除 DeepSeek 官方协议外，不发送 `thinking`、`reasoning_effort` 或联网工具字段；第三方模型自带的推理内容仍能展示。
- 对话内容以 JSON 明文保存在应用私有目录（Android 应用沙箱）；API Key 单独加密。未对本地会话做额外加密。
- `minSdk 26`（Android 8.0）及以上。
- 当前 `1.2.0` 为个人开源/自用版本，仅提供本机自签名 Release APK 与调试 APK；不适合直接提交到应用商店。签名密钥只应保存在本机并自行备份。
- 在线更新只负责发现版本并打开浏览器下载页，不会自动下载或安装 APK；用户需自行安装，Android 在安装时校验签名（覆盖安装要求同一签名）。GitHub API 未登录限额为 60 次/小时/IP，GitHub Pages 或自定义清单作为优先源可避开 API 限额。
- 自定义更新源必须是 HTTPS 且由你信任的托管方提供；更新清单本身没有额外数字签名，下载的 APK 仍由 Android 系统校验包签名。不要填写来源不明的更新清单。
- 项目网站为静态 GitHub Pages；Cloudflare Worker 仅提供镜像配置/源码，作者未提供 Cloudflare 账号，默认更新源不依赖 Cloudflare。

## 版本历史

- **1.2.0**（versionCode 3，2026-12-20）：新增软件内更新日志、在线检查更新（GitHub Pages / GitHub Raw / GitHub Releases API / 自定义 HTTPS、Cloudflare Worker 示例）、「更新与关于」设置卡；开源到 GitHub 并发布项目介绍网站、MIT License、CHANGELOG 与贡献指南。
- **1.1.0**（versionCode 2，2026-12-20）：新增「Powered by HYJ & DeepSeek」署名、软件内动态版本号显示；新增图片/文本/PDF/DOCX 附件、附件预览与发送、多模态图片输入；新增 PDFBox-Android 依赖。
- **1.0.0**（versionCode 1，2026-12-19）：首个可安装版本；多厂商配置、SSE 流式对话、DeepSeek 深度思考/联网搜索与参考来源、本地会话与安全存储。

## 更多文档

- [架构与关键决策](docs/ARCHITECTURE.md)
- [安全模型](docs/SECURITY.md)
- [CHANGELOG.md](CHANGELOG.md)
- [CONTRIBUTING.md](CONTRIBUTING.md)
- [MIT License](LICENSE)
- [项目网站（GitHub Pages）](https://hyj-hello.github.io/qingwen-ai/)
- [GitHub Releases](https://github.com/HYJ-hello/qingwen-ai/releases)
