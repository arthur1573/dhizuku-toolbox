import os, json, urllib.request
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
def req(u):
    return json.loads(urllib.request.urlopen(urllib.request.Request(u, headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
ns=[n for n in req(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=50")["result"] if n.get("title")=="edt2"]
KV=ns[0]["id"]; base=f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{KV}/values/"
raw=open(".github/up/config.backup.json",encoding="utf-8").read()
b=json.loads(raw)
print("备份中的 PROXYIP:", b["反代"].get("PROXYIP"))
r=urllib.request.urlopen(urllib.request.Request(base+"config.json", data=raw.encode(), method="PUT",
  headers={"Authorization":"Bearer "+TOK,"Content-Type":"application/json"}), timeout=40)
print("已恢复原值, PUT", r.status)
