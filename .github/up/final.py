import os, json, urllib.request
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
def get(u):
    return json.loads(urllib.request.urlopen(urllib.request.Request(u, headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
ns=get(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=100")["result"]
KV=[n for n in ns if n.get("title")=="edt2"][0]["id"]
base=f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{KV}/values/"
try:
    urllib.request.urlopen(urllib.request.Request(base+"ADD.txt", method="DELETE",
      headers={"Authorization":"Bearer "+TOK}), timeout=40)
    print("ADD.txt 已删除（恢复原本的缺失状态）")
except Exception as e: print("ADD.txt 删除:", str(e)[:80])
c=json.loads(urllib.request.urlopen(urllib.request.Request(base+"config.json", headers={"Authorization":"Bearer "+TOK}), timeout=40).read().decode())
c["PATH"]="/"; c["完整节点路径"]="/"; c["随机路径"]=False; c["反代"]["PROXYIP"]="auto"
urllib.request.urlopen(urllib.request.Request(base+"config.json", data=json.dumps(c).encode(), method="PUT",
  headers={"Authorization":"Bearer "+TOK,"Content-Type":"application/json"}), timeout=40)
print("KV: PATH=/ PROXYIP=auto （原值）")
keys=get(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{KV}/keys")["result"]
print("KV 键:", [k["name"] for k in keys])
