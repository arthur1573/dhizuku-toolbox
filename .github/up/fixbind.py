import os, json, urllib.request
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]; KVID="c841687fea9a4c13aa86dbdd8bdbb1ef"
def api(u, method="GET", body=None):
    r=urllib.request.Request(u, method=method, data=json.dumps(body).encode() if body is not None else None,
        headers={"Authorization":"Bearer "+TOK,"Content-Type":"application/json"})
    return json.loads(urllib.request.urlopen(r, timeout=60).read())
P=f"https://api.cloudflare.com/client/v4/accounts/{ACC}/pages/projects/edgetunnel-2"
out=[]
def L(s): print(s); out.append(s)
dc=api(P)["result"]["deployment_configs"]
prod=dc.get("production",{})
kv=prod.get("kv_namespaces")
L(f"production kv_namespaces = {json.dumps(kv,ensure_ascii=False)}")
L(f"production env keys = {list((prod.get('env_vars') or {}).keys())}")
L(f"production compat = {prod.get('compatibility_date')}")
L(f"preview kv_namespaces = {json.dumps(dc.get('preview',{}).get('kv_namespaces'),ensure_ascii=False)}")
need = not kv or "KV" not in (kv or {})
if need:
    L("!! KV 绑定缺失，正在补回")
    r=api(P,"PATCH",{"deployment_configs":{"production":{"kv_namespaces":{"KV":{"namespace_id":KVID}}}}})
    L(f"PATCH kv -> success={r.get('success')}")
    dc2=api(P)["result"]["deployment_configs"]["production"]
    L(f"补后 kv_namespaces = {json.dumps(dc2.get('kv_namespaces'),ensure_ascii=False)}")
else:
    L("KV 绑定完好")
c=json.loads(urllib.request.urlopen(urllib.request.Request(
  f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{KVID}/values/config.json",
  headers={"Authorization":"Bearer "+TOK}), timeout=40).read().decode())
L(f"KV UUID 前8 = {c['UUID'][:8]} | PROXYIP = {c['反代'].get('PROXYIP')} | 字段数 = {len(c)} | PATH = {c.get('PATH')}")
open(".github/up/fixbind.md","w",encoding="utf-8").write("# 绑定诊断\n\n```\n"+"\n".join(out)+"\n```\n")
