# 账号内 Worker 分析

## Worker 列表

- `cf-worker-ws-dev` 创建 2024-06-03，handlers=fetch，modules=True
- `d1-template` 创建 2025-11-13，handlers=fetch，modules=True
- `gproxy` 创建 2026-12-30，handlers=fetch，modules=True
- `llama2` 创建 2024-04-23，handlers=fetch，modules=True
- `llama3` 创建 2024-05-08，handlers=fetch，modules=True
- `llm-chat-app-template` 创建 2025-11-13，handlers=fetch，modules=True
- `openauth-template` 创建 2025-11-13，handlers=fetch，modules=True
- `shrill-rain-28ee` 创建 2026-07-08，handlers=fetch，modules=False
- `tunnel` 创建 2024-04-12，handlers=fetch，modules=True
- `yournote-log-upload` 创建 2026-09-13，handlers=fetch，modules=True

## `cf-worker-ws-dev` 源码特征

- 源码长度：35715 字符
- 含 `cloudflare:sockets`：是
- 出现 `connect(`：是
- 出现 `vless`：否
- 出现 `proxyIP`/`proxyip`：否
- 出现 `WebSocketPair`：是
- 硬编码 UUID（32 位 hex-4-4… 形态）：是
- 出现 `TCP Loop` 字样：否
- 文件头几行（去掉可能的敏感值后前 3 条）：
  - `--3aab5de3336e0620794e5eda77a7766ac227e5107eb8ef1a8a3bb2116a8b`
  - `Content-Disposition: form-data; name="_worker.js"`
  - `// _worker.js`

## `gproxy` 源码特征

- 源码长度：10250 字符
- 含 `cloudflare:sockets`：是
- 出现 `connect(`：是
- 出现 `vless`：否
- 出现 `proxyIP`/`proxyip`：否
- 出现 `WebSocketPair`：是
- 硬编码 UUID（32 位 hex-4-4… 形态）：否
- 出现 `TCP Loop` 字样：否
- 文件头几行（去掉可能的敏感值后前 3 条）：
  - `--659407f015fd6fff267af21ad61eae781c594c98ed8f0e862611ea11a887`
  - `Content-Disposition: form-data; name="worker.js"`
  - `var __defProp = Object.defineProperty;`

## 结论要点

- 若老 Worker 也依赖 `cloudflare:sockets`，说明它和 gproxy 用的是同一条出站通道，差别只在配置。
