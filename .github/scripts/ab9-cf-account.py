import os, json, urllib.request, urllib.error
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
def get(u):
    r=urllib.request.Request(u, headers={"Authorization":"Bearer "+TOK})
    try:
        return 200, json.loads(urllib.request.urlopen(r, timeout=30).read())
    except urllib.error.HTTPError as e:
        try: body=json.loads(e.read())
        except Exception: body={}
        return e.code, body
    except Exception as e:
        return 0, {"err": str(e)[:80]}
out=[]
# 1 账号级 token 列表
for label,u in [("account tokens", f"https://api.cloudflare.com/client/v4/accounts/{ACC}/tokens?per_page=50"),
                ("user tokens", "https://api.cloudflare.com/client/v4/user/tokens?per_page=50")]:
    code,d=get(u)
    out.append(f"## {label}: HTTP {code}")
    if code==200:
        rs=d.get("result",[])
        out.append(f"  共 {len(rs)} 个")
        for t in rs:
            pol=t.get("policies",[])
            perms=[]
            for p in pol:
                for g in p.get("permission_groups",[]) or []:
                    perms.append(g.get("name") if isinstance(g,dict) else str(g))
                res=p.get("resources",{})
                perms.append("resources:"+",".join(list(res.keys())[:3]))
            out.append(f"  - {t.get('name')} | status={t.get('status')} | expires={t.get('expires_on') or '永不过期'} | {', '.join(perms[:6])}")
    else:
        out.append(f"  {str(d.get('errors') or d)[:160]}")
# 2 账号设置
code,d=get(f"https://api.cloudflare.com/client/v4/accounts/{ACC}")
if code==200:
    r=d.get("result",{})
    out.append(f"\n## 账号: {r.get('name')} | 创建 {str(r.get('created_on'))[:10]} | 2FA强制={r.get('settings',{}).get('enforce_twofactor')}")
# 3 zones
code,d=get("https://api.cloudflare.com/client/v4/zones?per_page=50")
if code==200:
    zs=d.get("result",[])
    out.append(f"\n## Zones: {len(zs)}")
    for z in zs: out.append(f"  - {z['name']} | status={z['status']} | plan={z.get('plan',{}).get('name') if z.get('plan') else '?'}")
else:
    out.append(f"\n## Zones: HTTP {code} {str(d.get('errors'))[:120]}")
open(".github/ab9-result.md","w",encoding="utf-8").write("# CF 账号审计\n\n"+"\n".join(out)+"\n")
print("\n".join(out))
