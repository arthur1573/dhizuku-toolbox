#!/usr/bin/env python3
"""查 Cloudflare Pages 项目（edgetunnel 常用 Pages 部署），以及 Worker 全名列表。"""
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
        return None, f"HTTP {e.code}: {e.read()[:200].decode('utf-8','ignore')}"
    except Exception as e:
        return None, str(e)

def main():
    out = ["# Pages / Worker 清单", ""]
    try:
        _main(out)
    except Exception as e:
        out.append("")
        out.append(f"脚本异常：{type(e).__name__}: {e}")
    open(".github/pages-result.md", "w", encoding="utf-8").write("\n".join(out))
    print("\n".join(out))

def _main(out):
    data, err = api("/pages/projects")
    if err:
        out.append(f"Pages 列表读取失败：{err}")
    else:
        projects = data.get("result") or []
        out.append(f"## Pages 项目（{len(projects)} 个）")
        out.append("")
        for p in projects:
            try:
                out.append(f"### {p.get('name')}")
                out.append("")
                out.append(f"- 子域：{p.get('subdomain')}")
                doms = [d.get("name") if isinstance(d, dict) else str(d) for d in (p.get("domains") or [])]
                out.append(f"- 自定义域：{', '.join(doms) if doms else '（无）'}")
                latest = p.get("latest_deployment")
                latest_on = latest.get("created_on") if isinstance(latest, dict) else str(latest)
                out.append(f"- 创建：{p.get('created_on')}  最新部署：{latest_on}")
                out.append(f"- 生产分支：{p.get('production_branch')}")
                d2, e2 = api(f"/pages/projects/{p.get('name')}/deployments?per_page=3")
                if not e2:
                    for dep in (d2.get("result") or [])[:3]:
                        out.append(f"  - 部署 {dep.get('short_id')} {dep.get('created_on')} {dep.get('environment')} {dep.get('url')}")
                out.append("")
            except Exception as e:
                out.append(f"- 解析异常：{type(e).__name__}: {e}")
                out.append("")

    # Worker 全名（再列一次，确认没有 edgetunnel2）
    data, err = api("/workers/scripts")
    if not err:
        names = sorted([s["id"] for s in data.get("result", [])])
        out.append("## Worker 全名")
        out.append("")
        out.append("```")
        out.append("\n".join(names))
        out.append("```")


main()
