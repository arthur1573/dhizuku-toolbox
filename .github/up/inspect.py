import os, json, urllib.request
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
def get(u):
    return json.loads(urllib.request.urlopen(urllib.request.Request(u, headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
p=get(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/pages/projects/edgetunnel-2")["result"]
dc=p["deployment_configs"]
out=[]
def log(s): print(s); out.append(s)
for k in ("production","preview"):
    d=dc.get(k,{})
    log(f"== {k} ==")
    log("  compatibility_date: "+repr(d.get("compatibility_date")))
    log("  always_use_latest: "+repr(d.get("always_use_latest_compatibility_date")))
    log("  fail_open: "+repr(d.get("fail_open")))
    log("  usage_model: "+repr(d.get("usage_model")))
    log("  kv: "+json.dumps(d.get("kv_namespaces"),ensure_ascii=False))
    log("  durable: "+json.dumps(d.get("durable_object_namespaces"),ensure_ascii=False)[:120])
    ev=d.get("env_vars") or {}
    log("  env: "+", ".join([f"{n}={'(设值)' if (v or {}).get('value') else '(空)'}" for n,v in ev.items()]))
deps=get(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/pages/projects/edgetunnel-2/deployments?per_page=8")["result"]
log("== 部署历史 ==")
for d in deps:
    log(f"  {d['id'][:8]} {d['created_on'][:19]} env={d['environment']} alias={d.get('aliases')} src={d.get('source')}")
open(".github/up/inspect.md","w",encoding="utf-8").write("# 项目配置快照\n\n```\n"+"\n".join(out)+"\n```\n")
