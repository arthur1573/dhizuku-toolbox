import os, json, urllib.request
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
def get(u):
    return json.loads(urllib.request.urlopen(urllib.request.Request(u, headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
p=get(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/pages/projects/edgetunnel-2")["result"]
dc=p["deployment_configs"]["production"]
print("kv_namespaces:", json.dumps(dc.get("kv_namespaces"),ensure_ascii=False))
print("env keys:", list((dc.get("env_vars") or {}).keys()))
print("compat:", dc.get("compatibility_date"), "| fail_open:", dc.get("fail_open"))
deps=get(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/pages/projects/edgetunnel-2/deployments?per_page=6")["result"]
for d in deps: print(" ", d["id"][:8], d["created_on"][:19], d["environment"], d.get("aliases"))
ns=get(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=100")["result"]
KV=[n for n in ns if n.get("title")=="edt2"][0]["id"]
c=json.loads(urllib.request.urlopen(urllib.request.Request(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{KV}/values/config.json", headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
print("KV UUID 前8:", c["UUID"][:8], "| PROXYIP:", c["反代"].get("PROXYIP"), "| PATH:", c.get("PATH"))
