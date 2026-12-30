import os, json, urllib.request
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
NEWU=os.environ["IN_UUID"].strip(); print(f"::add-mask::{NEWU}")
def api(u, method="GET", body=None):
    r=urllib.request.Request(u, method=method, data=json.dumps(body).encode() if body is not None else None,
        headers={"Authorization":"Bearer "+TOK,"Content-Type":"application/json"})
    return json.loads(urllib.request.urlopen(r, timeout=60).read())
ns=api(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=100")["result"]
KVID=[n for n in ns if n.get("title")=="edt2"][0]["id"]
raw=open(".github/up/config.backup.json",encoding="utf-8").read()
c=json.loads(raw); old=c["UUID"]
print("备份里的 UUID 前8位:", old[:8])
print("目标 UUID 前8位:", NEWU[:8])
new_raw = raw.replace(old, NEWU)   # 纯文本替换，保留原格式
urllib.request.urlopen(urllib.request.Request(
  f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{KVID}/values/config.json",
  data=new_raw.encode(), method="PUT", headers={"Authorization":"Bearer "+TOK,"Content-Type":"application/json"}), timeout=60)
print("✅ 已用原始备份全文写回，仅替换 UUID")
chk=json.loads(urllib.request.urlopen(urllib.request.Request(
  f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{KVID}/values/config.json",
  headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
print("回读 UUID 前8位:", chk["UUID"][:8], "| 字段数:", len(chk), "| PATH:", chk.get("PATH"), "| LINK含edt2:", "edt2" in (chk.get("LINK") or ""))
