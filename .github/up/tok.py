import os, json, urllib.request, urllib.error
TOK=os.environ.get("CF_API_TOKEN","")
print("token 长度:", len(TOK), "| 前4:", TOK[:4] if TOK else "(空)")
def try_get(url, label):
    try:
        r=urllib.request.urlopen(urllib.request.Request(url, headers={"Authorization":"Bearer "+TOK}), timeout=30)
        print(f"{label}: {r.status} ok")
        return True
    except urllib.error.HTTPError as e:
        print(f"{label}: HTTP {e.code} {e.reason}")
    except Exception as e:
        print(f"{label}: {type(e).__name__} {str(e)[:80]}")
    return False
try_get("https://api.cloudflare.com/client/v4/user/tokens/verify","tokens/verify")
try_get("https://api.cloudflare.com/client/v4/accounts","accounts")
try_get(f"https://api.cloudflare.com/client/v4/accounts/{os.environ.get('CLOUDFLARE_ACCOUNT_ID','')}/pages/projects","pages/projects")
