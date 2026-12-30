# edt2 升级结果 v2

```
production 配置项: env_vars, kv_namespaces, fail_open, always_use_latest_compatibility_date, compatibility_date, compatibility_flags, build_image_major_version, usage_model
production KV 绑定: ['KV']
production env 变量名: ['ADMIN']
已把 KV / env 绑定复制到 preview
回滚锚点（production）: 1c666136

## 1) 重新部署 preview
[deploy preview] ✨ Uploading Worker bundle
🌎 Deploying...
✨ Deployment complete! Take a peek over at https://c7ac27a1.edgetunnel-2-dqj.pages.dev
✨ Deployment alias URL: https://preview.edgetunnel-2-dqj.pages.dev
preview 伪装页 HTTP 200
preview VLESS: 204->000  chatgpt->000

**preview 仍不通过，不切 production，线上保持 9-08 版**
```
