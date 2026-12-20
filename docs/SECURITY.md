# 安全模型

## 资产与信任边界

| 资产 | 保护方式 |
| --- | --- |
| 厂商 API Key | Android Keystore AES-256-GCM 加密；随机 IV；密文存于应用私有 SharedPreferences；不参与备份 |
| 对话内容 | 应用私有 `filesDir/qingwen/conversations.json`；不参与系统备份；不加密（依赖 Android 应用沙箱） |
| 非敏感配置 | 应用私有 JSON（厂商名、HTTPS 地址、模型 ID） |
| 附件（1.1.0） | 通过系统文件选择器选择，复制到应用私有 `filesDir/qingwen/attachments/`；仅应用生成的 UUID 文件名用于路径；随会话删除/清空或孤立清理删除 |
| 传输中的请求 | HTTPS（系统 CA、TLS）；禁止明文 HTTP；不跟随重定向 |
| 更新清单（1.2.0） | 只读取公开的 `update.json` / GitHub Releases JSON，不含 API Key；只展示结果并打开外部 HTTPS 下载链接，不自动安装 APK |

信任根：设备锁屏/系统安全、Android Keystore、系统 CA 与所配置的 API 厂商服务端。应用不设自建服务器、不做数据上报。

## 实现细节

1. **Keystore**：首次保存时在 `AndroidKeyStore` 生成不可导出的 AES-256 密钥（别名 `qingwen_ai_master_key_v1`），GCM 认证加密，`setRandomizedEncryptionRequired(true)`；仅保存 `iv || ciphertext` 的 Base64 密文。解密失败返回 `null`，提示用户重新输入，不崩溃也不回退到明文。
2. **Key 不落日志**：项目没有 `HttpLoggingInterceptor`，没有打印请求头/请求体/SharedPreferences 内容。错误展示使用固定状态映射或去除多余空白并截断的 JSON `error.message`。
3. **输入校验**：
   - 名称：非空、≤60 字符、不含控制字符；
   - API Key：首尾去空白、≤4096、不含控制字符；新厂商必须填写，编辑时留空保持原密钥；
   - 模型 ID：至少一个、≤128 字符、不含空白/控制字符；
   - 基础 URL 用 OkHttp `HttpUrl` 解析：必须 `https`、禁止 userinfo、query、fragment；接受根地址或 `/chat/completions` 完整地址，统一规范化为 HTTPS 的 chat completions 端点。
4. **传输**：`OkHttpClient` 不跟随 HTTP/HTTPS 重定向（防止 Authorization 跨主机泄漏）；不自动重试失败请求（避免重复计费）；请求头只有 `Authorization`、`Accept: text/event-stream`、`Cache-Control`、`User-Agent`。默认 OkHttp 不带 Cookie。
5. **Android 清单**：
   - 应用自身只申请 `INTERNET`，没有存储、位置、通讯录等权限；`aapt2 dump permissions` 可见的 `com.qingwen.ai.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` 是 AndroidX Core 自动合并的「应用私有签名权限」，用于限制动态接收器，不是用户可授予的敏感权限；
   - `android:usesCleartextTraffic="false"` + `network_security_config.xml` 只信任系统 CA 且禁止明文；
   - `android:allowBackup="false"`，并提供 `backup_rules.xml` / `data_extraction_rules.xml` 将 root/file/database/sharedpref/external 全部排除出云备份与设备迁移；
   - 唯一 exported 组件是带 Launcher intent-filter 的 `MainActivity`，未导出其他组件/Receiver/Service。
6. **UI 输入**：API Key 输入框默认 `PasswordVisualTransformation`，仅用户主动点眼睛时明文显示；保存后不再回显密钥，只展示「已加密保存」状态。输入框内容用 `rememberSaveable` 暂存在进程内状态，保存后页面离开即丢弃。
7. **第三方依赖最小化**：仅 Compose/Material3、Lifecycle、Activity、OkHttp、kotlinx.serialization、Coroutines、PDFBox-Android（及其 BouncyCastle 传递依赖），无统计、广告、崩溃上报、远程配置依赖。
8. **附件（1.1.0）**：
   - 使用 Android Storage Access Framework 多选文件，不申请任何存储权限；只读取用户明确选择的 URI，随后复制到应用私有目录。
   - 本地文件名不使用原始文件名：磁盘名为服务端随机 UUID + 白名单扩展名；`storedName` 经正则校验与 `canonicalFile.parent == attachmentsDir` 校验，杜绝 `../` 路径穿越；预览、发送编码、删除均只使用该安全路径。
   - 大小限制：单文件 20 MB、单条消息 5 个、合计 30 MB；提取文本 30,000 字符/文件、合计 120,000 字符；图片单边 ≤ 8192 像素；PDF 只读前 200 页；DOCX XML 正文入口 ≤ 8 MB。超限被拒绝或标记截断，避免内存/上下文滥用。
   - DOCX 解析器使用命名空间感知 DOM，阻止 DOCTYPE 与外部实体（XXE），并设置空实体解析器；PDFBox-Android 仅本地解析已选择的 PDF，不联网。PDF/TXT/DOCX 的 `extractedText` 随会话 JSON 存于应用私有目录。
   - 发送：文本类附件内容作为带分隔符的资料文本块拼入用户消息；图片作为 base64 data URL `image_url` 内容块。附件内容会发送给当前配置的 API 厂商（这是该功能的必要数据流）；UI/README 提示不要上传不愿分享给厂商的敏感文件。
   - 清理：移除草稿、删除会话、清空全部会话会删除对应私有附件文件；应用启动时（界面可交互前）清理未被任何会话引用的孤立附件。

## 威胁与残余风险

- **已 root 或系统被攻破的设备**：Keystore 的保护可能被削弱；应用不额外做 root 检测（root 检测容易被绕过且会误报）。
- **恶意输入法/剪贴板监听/屏幕录制**：属于系统或用户环境风险。输入 API Key 时是否切换安全键盘由用户自行决定；应用不申请 `FLAG_SECURE`，因此不阻止用户自己截图/使用录屏工具。
- **API 厂商**：请求内容与 Key 必然发送给你配置的厂商，受其隐私政策与服务条款约束；请只配置可信的 HTTPS 厂商端点。自定义地址即信任该地址。
- **明文对话存储**：会话不加密；能访问已解锁设备或备份/调试数据的人可读取。本应用通过 `allowBackup=false`、排除备份规则与系统沙箱降低风险，且设置页提供「清空全部会话」。
- **明文 HTTP 本地服务**：不支持，因此不能直接连接未配置 TLS 的局域网/本机模型服务；这是有意的安全取舍。
- **共享屏幕/通知**：应用不会把 Key 或对话内容发到通知；系统最近任务缩略图可能显示聊天内容。
- **网络中间人**：仅信任系统 CA；不信任用户级 CA（`<certificates src="system" />`）。若网络环境安装了企业代理 CA，连接会失败而非降级。
- **错误信息**：服务端 400/404/409/413/422 的 JSON `error.message` 会展示给用户；其中理论上可能包含请求相关内容，但不会读取或展示请求头。其余状态码只展示固定文案。
- **附件内容的隐私**：附件与提取文本属于明文本地数据，并会按设计发送给当前厂商；不要附加包含密钥、身份证号、未公开合同等你不愿让该厂商处理的文件。应用不会主动将附件发送给其他服务器或做 OCR/云端解析。
- **本地解析器的健壮性**：PDF/DOCX 是不可信输入；应用限制了大小/页数/XML 体积并关闭外部实体，但 PDFBox 与 Android 图片解码器仍可能存在未公开漏洞，应保持系统安全更新。第三方传递依赖 BouncyCastle 中一个未使用的 X509TrustManager 会被 Lint `TrustAllX509TrustManager` 标记，已在 Gradle lint 配置中只禁用这一条警告；应用网络 TLS 完全由 OkHttp + 系统 CA 处理，不使用该类。
- **在线更新（1.2.0）**：`UpdateChecker` 使用独立 OkHttpClient（10s 连接 / 20s 读取 / 35s 总超时）GET 公开清单与 GitHub API，不携带 API Key 或 Cookie。自定义更新源必须是 HTTPS 且不能内嵌用户名/密码；清单里的下载/发布 URL 必须同样是 HTTPS，否则解析被拒绝。用户仍应只填写可信托管方的更新清单；清单本身未做数字签名，存在被托管方篡改的风险，但应用只会在浏览器中打开链接，最终 APK 由 Android 系统校验签名，且覆盖安装需要与已安装应用相同的签名。应用绝不自动下载或安装 APK。GitHub API 匿名访问有速率限制，失败会回退到 Pages / Raw 或显示中文错误；检查更新为手动触发，不在后台定时联网。
- **项目网站（1.2.0）**：`docs/` 为静态 GitHub Pages，不含登录、表单收集、统计脚本或第三方字体/CDN 请求；主题切换存储仅使用 `localStorage` 中的 `qingwen_theme`。网站上的外链指向 GitHub 与本项目仓库。Cloudflare Worker 示例不含账号凭据；部署后其只读取公开 update.json。

## 验证清单

- [x] 单元测试（36 个全部通过）：HTTPS 校验、userinfo/query/fragment 拒绝、请求体不含未授权扩展字段、流式扩展解析；附件分类/MIME 规范化、文本/PDF/DOCX 内容块与图片多模态块请求体、UTF-8/UTF-16/GB18030 解码、DOCX 段落/Tab/换行与截断；更新清单/GitHub Release 解析、版本比较、HTTPS URL 校验、Changelog/BuildConfig/update.json 一致性。
- [x] `allowBackup=false` 与备份排除规则、无明文传输配置写入清单/资源。
- [x] 构建产物、Gradle 缓存、SDK 与临时目录均在 E 盘。
- [ ] 真机抓包/安全审计（需安装并配置个人 API Key 后由用户自行验证）。
- [x] 个人自用 release 签名：`signing\qingwen-release.jks` + `keystore.properties` 仅存 E 盘、已 git-ignore；APK 通过 `apksigner` 验证（v2），启用 R8 与资源压缩。正式对外发布仍需自备独立签名密钥。
- [x] 1.2.0 版本已构建：Release `7,566,236` 字节（SHA-256 `bfcbbaab622106a41889060879c81197ac2e316156b789455e5f7cb351eb116d`）/ Debug `26,683,562` 字节；Lint `No issues found`；版本号 `1.2.0 (3)`、署名、更新日志与在线更新已内置。GitHub Pages / GitHub Release 发布过程详见仓库 CHANGELOG。
