import os, json, urllib.request
ACC = "c3cb522015549eba0158360d36da472d"; TOK = os.environ["CF_API_TOKEN"]
def get(u):
    r = urllib.request.Request(u, headers={"Authorization": "Bearer " + TOK})
    return json.loads(urllib.request.urlopen(r, timeout=30).read())
out = []
for proj in ["edgetunnel-2"]:
    try:
        d = get(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/pages/projects/{proj}/deployments?per_page=5")
        rs = d.get("result", [])
        out.append(f"## {proj}  共 {len(rs)} 条")
        sc = d.get("result", [{}])[0].get("source", {}) if rs else {}
        for x in rs:
            src = x.get("source", {})
            out.append(f"- {x['created_on'][:19]} | {x.get('environment')} | {src.get('type')} | stage={x.get('latest_stage',{}).get('name')} status={x.get('latest_stage',{}).get('status')} | {src.get('config',{}).get('commit_hash','')[:8] if isinstance(src.get('config'),dict) else ''}")
    except Exception as e:
        out.append(f"## {proj} 失败: {e}")
open(".github/ab7-result.md","w",encoding="utf-8").write("# Pages 部署记录\n\n" + "\n".join(out) + "\n")
print("\n".join(out))
