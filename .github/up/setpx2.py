import os, json, urllib.request
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
def api(u, method="GET", body=None):
    r=urllib.request.Request(u, method=method, data=json.dumps(body).encode() if body is not None else None,
        headers={"Authorization":"Bearer "+TOK,"Content-Type":"application/json"})
    return json.loads(urllib.request.urlopen(r, timeout=60).read())
ns=api(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=100")["result"]
KVID=[n for n in ns if n.get("title")=="edt2"][0]["id"]
U=os.environ["IN_UUID"].strip(); print(f"::add-mask::{U}")
base=f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{KVID}/values/"
c=json.loads(urllib.request.urlopen(urllib.request.Request(base+"config.json", headers={"Authorization":"Bearer "+TOK}), timeout=40).read().decode())
print("当前 UUID 前8:", c["UUID"][:8], "| PROXYIP:", c["反代"].get("PROXYIP"))
c["UUID"]=U
c["反代"]["PROXYIP"]="proxyip.cmliussss.net:443"
if isinstance(c.get("LINK"),str):
    import re
    c["LINK"]=re.sub(r'vless://[0-9a-fA-F-]{36}@', f'vless://{U}@', c["LINK"])
urllib.request.urlopen(urllib.request.Request(base+"config.json", data=json.dumps(c).encode(), method="PUT",
  headers={"Authorization":"Bearer "+TOK,"Content-Type":"application/json"}), timeout=60)
chk=json.loads(urllib.request.urlopen(urllib.request.Request(base+"config.json", headers={"Authorization":"Bearer "+TOK}), timeout=40).read().decode())
print("✅ 回读 UUID 前8:", chk["UUID"][:8], "| PROXYIP:", chk["反代"].get("PROXYIP"), "| 字段数:", len(chk))
