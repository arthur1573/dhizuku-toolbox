import os, json, urllib.request, urllib.error
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
def get(u):
    r=urllib.request.Request(u, headers={"Authorization":"Bearer "+TOK})
    try: return 200, json.loads(urllib.request.urlopen(r, timeout=30).read())
    except urllib.error.HTTPError as e:
        try: b=json.loads(e.read())
        except Exception: b={}
        return e.code, b
    except Exception as e: return 0, {"err":str(e)[:80]}
out=[]
tests=[
 ("audit_logs", f"https://api.cloudflare.com/client/v4/accounts/{ACC}/audit_logs?per_page=20&direction=desc"),
 ("user", "https://api.cloudflare.com/client/v4/user"),
 ("members", f"https://api.cloudflare.com/client/v4/accounts/{ACC}/members?per_page=20"),
 ("account_roles", f"https://api.cloudflare.com/client/v4/accounts/{ACC}/roles?per_page=5"),
]
for label,u in tests:
    c,d=get(u)
    out.append(f"## {label}: HTTP {c}")
    if c==200:
        r=d.get("result")
        if label=="user":
            out.append(f"  email域={str(r.get('email','')).split('@')[-1] if isinstance(r,dict) else '?'} 2FA={r.get('two_factor_authentication_enabled') if isinstance(r,dict) else '?'}")
        elif label=="audit_logs":
            out.append(f"  事件数 {len(r) if isinstance(r,list) else 0}")
            for e in (r or [])[:12]:
                out.append(f"  - {str(e.get('when',''))[:19]} | {e.get('action',{}).get('type','')} | {e.get('actor',{}).get('type','')} | {str(e.get('resource',{}).get('type',''))}")
        elif label=="members":
            out.append(f"  成员数 {len(r) if isinstance(r,list) else 0}")
            for m in (r or []):
                out.append(f"  - {m.get('status')} | roles={[x.get('name') for x in (m.get('roles') or [])]}")
        else:
            out.append("  "+json.dumps(r, ensure_ascii=False)[:300])
    else:
        out.append("  "+str(d.get("errors") or d)[:200])
open(".tmp-audit/result.md","w",encoding="utf-8").write("# CF Global Key 检查\n\n"+"\n".join(out)+"\n")
print("\n".join(out))
