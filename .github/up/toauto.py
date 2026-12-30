import os, json, urllib.request
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]; KVID="c841687fea9a4c13aa86dbdd8bdbb1ef"
base=f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{KVID}/values/"
c=json.loads(urllib.request.urlopen(urllib.request.Request(base+"config.json", headers={"Authorization":"Bearer "+TOK}), timeout=40).read().decode())
print("旧 PROXYIP:", c["反代"].get("PROXYIP"), "| UUID 前8:", c["UUID"][:8])
c["反代"]["PROXYIP"]="auto"
urllib.request.urlopen(urllib.request.Request(base+"config.json", data=json.dumps(c).encode(), method="PUT",
  headers={"Authorization":"Bearer "+TOK,"Content-Type":"application/json"}), timeout=60)
print("✅ PROXYIP 已改为 auto")
