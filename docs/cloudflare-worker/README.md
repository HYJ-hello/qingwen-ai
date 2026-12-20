# Cloudflare Worker 更新清单镜像

轻问 AI 的在线更新默认读取 GitHub Pages 的 `update.json`，GitHub 不可达时回退到 GitHub Raw 与 GitHub Releases API。
如果希望使用 Cloudflare 作为镜像，可部署这个极简 Worker：

```powershell
cd docs/cloudflare-worker
npm install -g wrangler
wrangler login
wrangler deploy
```

部署后 Wrangler 会输出类似 `https://qingwen-ai-update.<subdomain>.workers.dev` 的地址。
在应用里打开：**模型与设置 → 更新与关于 → 更新源设置**，填入：

```text
https://qingwen-ai-update.<subdomain>.workers.dev/update.json
```

Worker 会代理 GitHub Pages 的同一份 `update.json`，并缓存 300 秒；输出前校验了
`versionName` / `versionCode` / `downloadUrl` 类型与 HTTPS 下载链接，不会把上游错误页当成更新数据。
`GET /` 会重定向到项目网站。CORS 对所有来源开放，应用 Android 客户端直接使用 OkHttp 请求即可。

> 仅提供源码与部署说明；是否部署、使用哪个 Cloudflare 账号由你决定。未部署也不影响 GitHub 更新源。
