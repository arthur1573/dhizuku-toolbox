import os, json, urllib.request
ACC = os.environ["CF_ACC"]
TOK = os.environ["CF_API_TOKEN"]
NEWU = os.environ["NEW_UUID"].strip()
NEWA = os.environ["NEW_ADMIN"].strip()
assert len(NEWU) == 36 and len(NEWA) >= 16, "secret 未注入"


def api(u, method="GET", body=None):
    r = urllib.request.Request(
        u, method=method,
        data=json.dumps(body).encode() if body is not None else None,
        headers={"Authorization": "Bearer " + TOK, "Content-Type": "application/json"})
    return json.loads(urllib.request.urlopen(r, timeout=60).read())


def kvget(k):
    return urllib.request.urlopen(urllib.request.Request(
        f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{KVID}/values/{k}",
        headers={"Authorization": "Bearer " + TOK}), timeout=40).read().decode()


ns = api(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=100")["result"]
KVID = [n for n in ns if n.get("title") == "edt2"][0]["id"]
c = json.loads(kvget("config.json"))
old = c["UUID"]
print("KV 旧 UUID 前8:", old[:8], "-> 新:", NEWU[:8])
c["UUID"] = NEWU
if isinstance(c.get("LINK"), str):
    c["LINK"] = c["LINK"].replace(old, NEWU)
api(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{KVID}/values/config.json", "PUT", c)
chk = json.loads(kvget("config.json"))
print("回读 KV UUID 前8:", chk["UUID"][:8],
      "| LINK 含新 UUID:", NEWU in str(chk.get("LINK", "")),
      "| 字段数:", len(chk))
r = api(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/pages/projects/edgetunnel-2", "PATCH",
        {"deployment_configs": {"production": {"env_vars": {"ADMIN": {"value": NEWA}}}}})
print("ADMIN 写入 success:", r.get("success"))
p = api(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/pages/projects/edgetunnel-2")["result"]
ev = p["deployment_configs"]["production"]["env_vars"].get("ADMIN", {})
print("回读 ADMIN 长度:", len(ev.get("value", "") or ""), "| 前2位:", (ev.get("value") or "??")[:2])
