import os, json, urllib.request
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
def req(u):
    return json.loads(urllib.request.urlopen(urllib.request.Request(u, headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
ns=[n for n in req(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=50")["result"] if n.get("title")=="edt2"]
KV=ns[0]["id"]
def getkv(k):
    return urllib.request.urlopen(urllib.request.Request(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{KV}/values/{k}", headers={"Authorization":"Bearer "+TOK}), timeout=40).read().decode("utf-8","ignore")
cfg=json.loads(getkv("config.json"))
out=[]
def log(s): print(s); out.append(s)
U=cfg.get("UUID")
for k in ("LINK","完整节点路径","协议类型","传输协议","PATH","HOST","HOSTS","SNI","Fingerprint","ECH","ALPN","随机路径","反代","TLS","跳过证书验证","启用0RTT","gRPC模式"):
    v=cfg.get(k)
    s=json.dumps(v,ensure_ascii=False) if not isinstance(v,str) else v
    s=s.replace(U,"<UUID>") if isinstance(s,str) and U else s
    log(f"{k} = {s[:300]}")
open(".github/up/test5.md","w",encoding="utf-8").write("# 节点参数\n\n```\n"+"\n".join(out)+"\n```\n")
