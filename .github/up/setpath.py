import os, json, urllib.request
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
def get(u):
    return json.loads(urllib.request.urlopen(urllib.request.Request(u, headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
ns=get(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=100")["result"]
KV=[n for n in ns if n.get("title")=="edt2"][0]["id"]
base=f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{KV}/values/"
c=json.loads(urllib.request.urlopen(urllib.request.Request(base+"config.json", headers={"Authorization":"Bearer "+TOK}), timeout=40).read().decode())
print("旧 PATH:", repr(c.get("PATH")), "完整节点路径:", repr(c.get("完整节点路径")))
c["PATH"]="/ws"; c["完整节点路径"]="/ws"; c["随机路径"]=False
urllib.request.urlopen(urllib.request.Request(base+"config.json", data=json.dumps(c).encode(), method="PUT",
  headers={"Authorization":"Bearer "+TOK,"Content-Type":"application/json"}), timeout=40)
print("已改为 /ws")
