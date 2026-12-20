# 参与贡献

感谢你愿意改进轻问 AI！这是一个个人开源项目，欢迎提交 Issue 和 Pull Request。

## 开发环境

- JDK 17+（推荐 JDK 21）
- Android SDK Platform 35、Build-Tools 35；`local.properties` 写入 `sdk.dir`
- Gradle Wrapper（首次会下载 Gradle 8.10.2）
- 本项目作者在 Windows 上使用 `scripts/build-on-e.ps1` 把 Gradle 缓存/SDK 放到 E 盘；其他系统可自行设置 `ANDROID_HOME` 与 `GRADLE_USER_HOME`

## 本地验证

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Windows E 盘脚本：

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\build-on-e.ps1 testDebugUnitTest lintDebug assembleDebug
```

## 提交约定

- 不要提交 `local.properties`、`keystore.properties`、`signing/`、`dist/`、`*.jks` 或任何 API Key。
- 修改版本时同步更新 `app/build.gradle.kts`、`data/Changelog.kt`、`CHANGELOG.md`、`docs/update.json` 与网站更新日志，并运行一致性测试。
- 涉及网络、权限、密钥或附件解析的改动请在 PR 中说明威胁模型与测试方式。
- 保持界面文案为中文（代码标识符使用英文）。

## Bug 报告

请附上：

- 应用版本号（设置 → 更新与关于）
- 设备型号 / Android 版本
- 复现步骤与预期结果（不要包含 API Key、私人对话或敏感附件）
- 如与更新检查相关，请说明使用的更新源（GitHub / 自定义 Cloudflare 地址）以及错误提示
