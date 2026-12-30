import os, json, urllib.request
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
def get(u):
    return json.loads(urllib.request.urlopen(urllib.request.Request(u, headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
out=[]
def log(s): print(s); out.append(s)
ns=get(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=100")["result"]
log(f"namespace 总数: {len(ns)}")
for n in ns: log(f"  {n['id']}  {n['title']}")
BIND="c841687fea9a4c13aa86dbdd8bdbb1ef"
log(f"\n== 用绑定 id {BIND} 读 config.json ==")
try:
    raw=urllib.request.urlopen(urllib.request.Request(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{BIND}/values/config.json", headers={"Authorization":"Bearer "+TOK}), timeout=40).read().decode()
    c=json.loads(raw)
    U=c["UUID"]; print(f"::add-mask::{U}")
    log("  绑定 KV 的 UUID: "+U[:8]+"****")
    log("  PROXYIP: "+json.dumps(c["反代"].get("PROXYIP"),ensure_ascii=False))
    log("  PATH: "+repr(c.get("PATH"))+"  HOST: "+repr(c.get("HOST")))
    log("  HOSTS: "+json.dumps(c.get("HOSTS"),ensure_ascii=False))
except Exception as e: log("  读取失败: "+str(e)[:200])
# 对比另一个同名
others=[n for n in ns if n["title"]=="edt2"]
log(f"\n名为 edt2 的 namespace: {[n['id'] for n in others]}")
open(".github/up/kvcheck.md","w",encoding="utf-8").write("# KV 绑定核对\n\n```\n"+"\n".join(out)+"\n```\n")
