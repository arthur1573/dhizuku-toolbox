import os, json, urllib.request
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
def get(u, raw=False):
    r=urllib.request.Request(u, headers={"Authorization":"Bearer "+TOK})
    b=urllib.request.urlopen(r, timeout=30).read()
    return b if raw else json.loads(b)
out=[]
try:
    items=get(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=50").get("result",[])
    out.append(f"KV namespaces: {len(items)}")
    for n in items: out.append(f"- {n.get('title')}")
except Exception as e:
    out.append(f"列 KV 失败: {type(e).__name__} {str(e)[:100]}")
    items=[]
cand=[n for n in items if any(k in (n.get('title') or '').lower() for k in ('edgetunnel','edt'))]
for n in cand:
    for key in ("config.json","cf.json"):
        try:
            raw=get(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{n['id']}/values/{key}", raw=True).decode('utf-8','replace')
            d=json.loads(raw)
            cf=d.get("CF") or {}
            out.append(f"\n[{n.get('title')}/{key}] 字段状态：")
            out.append(f"  Email: {'已填' if cf.get('Email') else 'null'}")
            out.append(f"  GlobalAPIKey: {'已填(长度%d)'%len(str(cf.get('GlobalAPIKey'))) if cf.get('GlobalAPIKey') else 'null'}")
            out.append(f"  APIToken: {'已填(长度%d)'%len(str(cf.get('APIToken'))) if cf.get('APIToken') else 'null'}")
            out.append(f"  AccountID: {'已填' if cf.get('AccountID') else 'null'}")
            out.append(f"  UUID存在: {'是' if d.get('UUID') else '否'}   PROXYIP: {d.get('反代',{}).get('PROXYIP','未设置') if isinstance(d.get('反代'),dict) else '未设置'}")
        except Exception as e:
            out.append(f"\n[{n.get('title')}/{key}] 读取失败: {type(e).__name__} {str(e)[:100]}")
open(".github/ab8-result.md","w",encoding="utf-8").write("# KV 配置审计\n\n"+"\n".join(out)+"\n")
print("\n".join(out))
