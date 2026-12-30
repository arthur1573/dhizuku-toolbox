import os, json, urllib.request, subprocess
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
def req(u):
    return json.loads(urllib.request.urlopen(urllib.request.Request(u, headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
ns=[n for n in req(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=50")["result"] if n.get("title")=="edt2"]
cfg=json.loads(urllib.request.urlopen(urllib.request.Request(
  f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{ns[0]['id']}/values/config.json",
  headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
out=[]
safe=["协议类型","传输协议","PATH","路径模板","随机路径","TLS","TLS分片","Fingerprint","ECH","跳过证书验证","HOST","HOSTS","SNI","gRPC模式","反代","优选订阅生成"]
for k in safe:
    v=cfg.get(k)
    if isinstance(v,dict): v={kk:v[kk] for kk in list(v)[:4]}
    out.append(f"{k}: {v}")
out.append(f"UUID: {'有' if cfg.get('UUID') else '无'}")
# WS 探测
for host in ["preview.edgetunnel-2-dqj.pages.dev","edt2.zhaoyatao.com"]:
    r=subprocess.run(f'curl -sS -o /dev/null -w "%{{http_code}}" -m 20 --http1.1 -H "Connection: Upgrade" -H "Upgrade: websocket" -H "Sec-WebSocket-Version: 13" -H "Sec-WebSocket-Key: SGVsbG8sIHdvcmxkIQ==" https://{host}/',
                     shell=True, capture_output=True, text=True)
    out.append(f"WS upgrade {host} -> {r.stdout.strip()}")
open(".up/diag.md","w",encoding="utf-8").write("# 诊断\n\n```\n"+"\n".join(out)+"\n```\n")
print("\n".join(out))
