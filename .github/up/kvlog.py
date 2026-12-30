import os, json, urllib.request
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
def get(u):
    return json.loads(urllib.request.urlopen(urllib.request.Request(u, headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
ns=get(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=100")["result"]
KV=[n for n in ns if n.get("title")=="edt2"][0]["id"]
def val(k):
    try: return urllib.request.urlopen(urllib.request.Request(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{KV}/values/{k}", headers={"Authorization":"Bearer "+TOK}), timeout=40).read().decode("utf-8","ignore")
    except Exception as e: return f"<err {e}>"
out=[]
def log(s): print(s); out.append(s)
c=json.loads(val("config.json"))
log("UUID 字段类型: " + type(c.get("UUID")).__name__ + " / 值长度 " + str(len(str(c.get("UUID")))))
log("UUID 是否含逗号: " + str("," in str(c.get("UUID"))))
add=val("ADD.txt")
log("ADD.txt 内容: " + (add[:200] if add else "(空/不存在)"))
lg=val("log.json")
try:
    j=json.loads(lg)
    items=list(j.items()) if isinstance(j,dict) else [(f"#{i}",v) for i,v in enumerate(j)]
    log(f"log.json 条数: {len(items)}")
    for k,v in items[-10:]:
        t=v.get("TYPE") if isinstance(v,dict) else "?"
        log(f"  [{t}] {json.dumps(v,ensure_ascii=False)[:150]}")
except Exception as e: log("log 解析失败: "+str(e)[:120]); log(lg[:300])
open(".github/up/kvlog.md","w",encoding="utf-8").write("# KV 结构核对\n\n```\n"+"\n".join(out)+"\n```\n")
