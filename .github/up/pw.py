import os, json, urllib.request
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]; NEWA=os.environ["IN_ADMIN"].strip()
print(f"::add-mask::{NEWA}")
def api(u, method="GET", body=None):
    r=urllib.request.Request(u, method=method, data=json.dumps(body).encode() if body is not None else None,
        headers={"Authorization":"Bearer "+TOK,"Content-Type":"application/json"})
    return json.loads(urllib.request.urlopen(r, timeout=60).read())
P=f"https://api.cloudflare.com/client/v4/accounts/{ACC}/pages/projects/edgetunnel-2"
r=api(P,"PATCH",{"deployment_configs":{"production":{"env_vars":{"ADMIN":{"value":NEWA}}}}})
print("PATCH ADMIN success =", r.get("success"))
dc=api(P)["result"]["deployment_configs"]["production"]
print("env keys =", list((dc.get("env_vars") or {}).keys()), "| kv =", json.dumps(dc.get("kv_namespaces")))
print("ADMIN 已设值 =", bool((dc.get("env_vars") or {}).get("ADMIN",{}).get("value")))
