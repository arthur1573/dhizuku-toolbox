#!/usr/bin/env python3
"""审计账号内所有 Worker：名字、修改时间、环境变量(是否设了 PROXYIP)、源码特征。"""
import json, os, urllib.request, urllib.error

TOKEN = os.environ.get("CLOUDFLARE_API_TOKEN", "")
ACC = os.environ.get("CLOUDFLARE_ACCOUNT_ID", "")

def api(path, raw=False):
    req = urllib.request.Request(
        f"https://api.cloudflare.com/client/v4/accounts/{ACC}{path}",
        headers={"Authorization": f"Bearer {TOKEN}"})
    with urllib.request.urlopen(req, timeout=90) as r:
        data = r.read()
    return data if raw else json.loads(data)

def main():
    out = ["# Worker 审计", "", f"- 时间（UTC）：{os.popen('date -u +%Y-%m-%dT%H:%M:%SZ').read().strip()}", ""]
    try:
        scripts = api("/workers/scripts")["result"]
    except Exception as e:
        out.append(f"取列表失败：{e}")
        open(".github/audit-result.md", "w", encoding="utf-8").write("\n".join(out))
        return
    out.append(f"共 {len(scripts)} 个脚本。")
    out.append("")
    for s in sorted(scripts, key=lambda x: x.get("modified_on", ""), reverse=True):
        name = s["id"]
        out.append(f"## {name}")
        out.append("")
        out.append(f"- 修改时间：{s.get('modified_on','?')}")
        # 环境变量
        try:
            st = api(f"/workers/scripts/{name}/settings")["result"]
            binds = []
            for b in st.get("bindings", []):
                t = b.get("type")
                if t == "plain_text":
                    binds.append(f"{b.get('name')}={b.get('text','')[:80]}")
                elif t == "secret_text":
                    binds.append(f"{b.get('name')}=<secret>")
            out.append(f"- 变量：{', '.join(binds) if binds else '（无）'}")
        except Exception as e:
            out.append(f"- 变量：读取失败 {e}")
        # 源码特征
        try:
            code = api(f"/workers/scripts/{name}/content", raw=True).decode("utf-8", "ignore")
            out.append(f"- 源码大小：{len(code)} 字节")
            feats = []
            for pat in ["cmliussss", "特征码字典", "edgetunnel", "proxyIP", "PROXYIP", "cloudflare:sockets", "WebSocketPair", "gproxy", "yournote"]:
                n = code.count(pat)
                if n:
                    feats.append(f"{pat}×{n}")
            out.append(f"- 特征：{', '.join(feats) if feats else '（无匹配）'}")
            for line in code.splitlines():
                if "默认反代IP" in line or ("let proxyIP" in line) or ("proxyIP =" in line and len(line) < 200):
                    out.append(f"  > `{line.strip()[:180]}`")
                    break
        except Exception as e:
            out.append(f"- 源码：读取失败 {e}")
        out.append("")
    open(".github/audit-result.md", "w", encoding="utf-8").write("\n".join(out))
    print("\n".join(out))

main()
