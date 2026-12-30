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
for label,u in [("audit_logs", f"https://api.cloudflare.com/client/v4/accounts/{ACC}/audit_logs?per_page=5"),
                ("user(identity)", "https://api.cloudflare.com/client/v4/user"),
                ("memberships", f"https://api.cloudflare.com/client/v4/memberships?per_page=10")]:
    c,d=get(u)
    out.append(f"## {label}: HTTP {c}")
    if c==200:
        out.append("  "+json.dumps(d.get("result"), ensure_ascii=False)[:600])
    else:
        out.append("  "+str(d.get("errors") or d)[:160])
open(".github/ab10-result.md","w",encoding="utf-8").write("# CF 审计补充\n\n"+"\n".join(out)+"\n")
print("\n".join(out))
