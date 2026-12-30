import os, json, urllib.request
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
NEWU=os.environ["IN_UUID"].strip(); NEWA=os.environ["IN_ADMIN"].strip()
print(f"::add-mask::{NEWU}"); print(f"::add-mask::{NEWA}")
def api(u, method="GET", body=None):
    r=urllib.request.Request(u, method=method, data=json.dumps(body).encode() if body is not None else None,
        headers={"Authorization":"Bearer "+TOK,"Content-Type":"application/json"})
    return json.loads(urllib.request.urlopen(r, timeout=60).read())
def kv(k):
    return urllib.request.urlopen(urllib.request.Request(
        f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{KVID}/values/{k}",
        headers={"Authorization":"Bearer "+TOK}), timeout=40).read().decode()
ns=api(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=100")["result"]
KVID=[n for n in ns if n.get("title")=="edt2"][0]["id"]
c=json.loads(kv("config.json"))
old=c["UUID"]
print("KV UUID 旧值前8位:", old[:8], "→ 新值前8位:", NEWU[:8])
c["UUID"]=NEWU
# 同步 LINK 与 HOST 保持不变，LINK 里的 UUID 也换掉
if isinstance(c.get("LINK"),str):
    c["LINK"]=c["LINK"].replace(old, NEWU)
api(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{KVID}/values/config.json","PUT",c)
print("✅ KV config.json 已更新")
r=api(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/pages/projects/edgetunnel-2","PATCH",
  {"deployment_configs":{"production":{"env_vars":{"ADMIN":{"value":NEWA}}}}})
print("✅ ADMIN env 已更新:", r.get("success"))
