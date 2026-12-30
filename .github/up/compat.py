import os, json, urllib.request
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
def api(u, method="GET", body=None):
    r=urllib.request.Request(u, method=method, data=json.dumps(body).encode() if body else None,
        headers={"Authorization":"Bearer "+TOK,"Content-Type":"application/json"})
    return json.loads(urllib.request.urlopen(r, timeout=40).read())
def get(u):
    return json.loads(urllib.request.urlopen(urllib.request.Request(u, headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
P=f"https://api.cloudflare.com/client/v4/accounts/{ACC}/pages/projects/edgetunnel-2"
p=get(P)["result"]; dc=p["deployment_configs"]
print("改前 compatibility_date:", dc["production"].get("compatibility_date"))
patch={"deployment_configs":{"production":{"compatibility_date":"2023-01-01","compatibility_flags":[]}}}
r=api(P, "PATCH", patch)
print("PATCH ok:", r.get("success"))
p2=get(P)["result"]
print("改后 compatibility_date:", p2["deployment_configs"]["production"].get("compatibility_date"))
# 恢复 PATH 为 /
ns=get(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=100")["result"]
KV=[n for n in ns if n.get("title")=="edt2"][0]["id"]
base=f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{KV}/values/"
c=json.loads(urllib.request.urlopen(urllib.request.Request(base+"config.json", headers={"Authorization":"Bearer "+TOK}), timeout=40).read().decode())
c["PATH"]="/"; c["完整节点路径"]="/"; c["随机路径"]=False
urllib.request.urlopen(urllib.request.Request(base+"config.json", data=json.dumps(c).encode(), method="PUT",
  headers={"Authorization":"Bearer "+TOK,"Content-Type":"application/json"}), timeout=40)
print("PATH 已恢复为 /")
