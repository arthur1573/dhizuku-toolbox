import os, json, urllib.request
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
def get(u):
    return json.loads(urllib.request.urlopen(urllib.request.Request(u, headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
ns=get(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=100")["result"]
KV=[n for n in ns if n.get("title")=="edt2"][0]["id"]
base=f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{KV}/values/"
raw=urllib.request.urlopen(urllib.request.Request(base+"config.json", headers={"Authorization":"Bearer "+TOK}), timeout=40).read().decode()
c=json.loads(raw)
print("旧值:", c["反代"].get("PROXYIP"))
c["反代"]["PROXYIP"]="proxyip.cmliussss.net:443"
urllib.request.urlopen(urllib.request.Request(base+"config.json", data=json.dumps(c).encode(), method="PUT",
  headers={"Authorization":"Bearer "+TOK,"Content-Type":"application/json"}), timeout=40)
print("已写入 proxyip.cmliussss.net:443")
