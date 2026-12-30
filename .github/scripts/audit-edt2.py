#!/usr/bin/env python3
"""读取 edgetunnel-2 Pages 项目的部署配置（含环境变量），判断是否设了 PROXYIP。"""
import json, os, urllib.request, urllib.error

TOKEN = os.environ.get("CLOUDFLARE_API_TOKEN", "")
ACC = os.environ.get("CLOUDFLARE_ACCOUNT_ID", "")

def api(path):
    req = urllib.request.Request(
        f"https://api.cloudflare.com/client/v4/accounts/{ACC}{path}",
        headers={"Authorization": f"Bearer {TOKEN}"})
    try:
        with urllib.request.urlopen(req, timeout=90) as r:
            return json.loads(r.read()), None
    except urllib.error.HTTPError as e:
        return None, f"HTTP {e.code}: {e.read()[:300].decode('utf-8','ignore')}"
    except Exception as e:
        return None, str(e)

out = ["# edgetunnel-2 部署配置", ""]
for proj in ["edgetunnel-2", "edgetunnel-2-dqj"]:
    data, err = api(f"/pages/projects/{proj}")
    if err:
        out.append(f"- {proj}：读取失败 {err}")
        continue
    r = data.get("result") or {}
    out.append(f"## {proj}")
    out.append("")
    out.append(f"- 子域：{r.get('subdomain')}")
    cfgs = r.get("deployment_configs") or {}
    for env_name, cfg in cfgs.items():
        out.append(f"- 环境 `{env_name}`：")
        ev = (cfg or {}).get("env_vars") or {}
        if not ev:
            out.append("  - 无变量")
        for k, v in ev.items():
            t = (v or {}).get("type")
            val = (v or {}).get("value") or ""
            if t == "secret_text":
                out.append(f"  - `{k}`: <secret>")
            else:
                out.append(f"  - `{k}`: `{val[:120]}`")
    out.append("")
open(".github/edt2-result.md", "w", encoding="utf-8").write("\n".join(out))
print("\n".join(out))
