import os, json, urllib.request
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
def get(u):
    return json.loads(urllib.request.urlopen(urllib.request.Request(u, headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
ns=get(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=100")["result"]
KV=[n for n in ns if n.get("title")=="edt2"][0]["id"]
cur=json.loads(urllib.request.urlopen(urllib.request.Request(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{KV}/values/config.json", headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
old=json.load(open(".github/up/prev.json"))
out=[]
def log(s): print(s); out.append(s)
U=cur.get("UUID") or ""; print(f"::add-mask::{U}")
def mask(v): return str(v).replace(U,"<UUID>") if U else str(v)
for k in sorted(set(list(old.keys())+list(cur.keys()))):
    a,b=old.get(k,"<缺>"),cur.get(k,"<缺>")
    if json.dumps(a,ensure_ascii=False,sort_keys=True)!=json.dumps(b,ensure_ascii=False,sort_keys=True):
        log(f"差异 {k}:\n  之前={mask(json.dumps(a,ensure_ascii=False))[:260]}\n  现在={mask(json.dumps(b,ensure_ascii=False))[:260]}")
log("== 关键字段 ==")
for k in ("PATH","HOST","HOSTS","协议类型","传输协议","随机路径","完整节点路径","UUID"):
    log(f"  {k} = {mask(json.dumps(cur.get(k),ensure_ascii=False))[:120]}")
log("  反代.PROXYIP = " + str(cur.get("反代",{}).get("PROXYIP")))
link=cur.get("LINK") or ""
log("  LINK 含 edt2: " + str("edt2.zhaoyatao.com" in link) + " 含 pages.dev: " + str("pages.dev" in link))
open(".github/up/diff.md","w",encoding="utf-8").write("# 配置差异\n\n```\n"+"\n".join(out)+"\n```\n")
