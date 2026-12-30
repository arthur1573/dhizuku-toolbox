import os, json, urllib.request
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
def req(u):
    return json.loads(urllib.request.urlopen(urllib.request.Request(u, headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
ns=[n for n in req(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=50")["result"] if n.get("title")=="edt2"]
KV=ns[0]["id"]
base=f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{KV}/values/"
raw=urllib.request.urlopen(urllib.request.Request(base+"config.json", headers={"Authorization":"Bearer "+TOK}), timeout=40).read().decode()
open(".github/up/config.backup.json","w").write(raw)   # 备份
cfg=json.loads(raw)
old=cfg["反代"].get("PROXYIP")
cfg["反代"]["PROXYIP"]="proxyip.cmliussss.net:443"
body=json.dumps(cfg).encode()
r=urllib.request.urlopen(urllib.request.Request(base+"config.json", data=body, method="PUT",
  headers={"Authorization":"Bearer "+TOK,"Content-Type":"application/json"}), timeout=40)
print("备份已写 .github/up/config.backup.json")
print(f"PROXYIP: {old} -> proxyip.cmliussss.net:443  (PUT {r.status})")
