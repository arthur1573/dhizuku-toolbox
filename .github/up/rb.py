import os, json, urllib.request
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
def api(u, method="GET", body=None):
    r=urllib.request.Request(u, method=method, data=json.dumps(body).encode() if body is not None else None,
        headers={"Authorization":"Bearer "+TOK,"Content-Type":"application/json"})
    return json.loads(urllib.request.urlopen(r, timeout=60).read())
deps=api(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/pages/projects/edgetunnel-2/deployments?per_page=20")["result"]
for d in deps: print(d["id"][:8], d["created_on"][:19], d["environment"], d.get("aliases"))
tgt=[d for d in deps if d["id"].startswith("807b371f")]
if not tgt: print("!! 找不到 807b371f"); raise SystemExit
tid=tgt[0]["id"]
r=api(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/pages/projects/edgetunnel-2/deployments/{tid}/rollback","POST",{})
print("rollback ->", r.get("success"), "| 新环境:", r.get("result",{}).get("environment"))
