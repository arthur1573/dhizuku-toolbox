import os, json, subprocess, tempfile, time, urllib.request, socket
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
def req(u):
    return json.loads(urllib.request.urlopen(urllib.request.Request(u, headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
ns=[n for n in req(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=50")["result"] if n.get("title")=="edt2"]
cfg=json.loads(urllib.request.urlopen(urllib.request.Request(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{ns[0]['id']}/values/config.json", headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
UUID=cfg["UUID"]; print(f"::add-mask::{UUID}")
out=[]
def log(s): print(s); out.append(s)
def tcp(h,p=443,t=6):
    try:
        s=socket.create_connection((h,p),timeout=t); s.close(); return "通"
    except Exception as e: return "不通("+type(e).__name__+")"
for h in ["lax.proxyip.cmliussss.net","proxyip.cmliussss.net","sjc.cf.proxyip.fast-ip.eu.org","www.baidu.com","www.google.com"]:
    log(f"TCP {h}:443 -> {tcp(h)}")
tmp=tempfile.mkdtemp()
conf={"log":{"loglevel":"warning"},
 "inbounds":[{"listen":"127.0.0.1","port":10899,"protocol":"socks","settings":{"auth":"noauth"}}],
 "outbounds":[{"protocol":"vless","settings":{"vnext":[{"address":"edgetunnel-2-dqj.pages.dev","port":443,"users":[{"id":UUID,"encryption":"none"}]}]},
  "streamSettings":{"network":"ws","security":"tls","tlsSettings":{"serverName":"edgetunnel-2-dqj.pages.dev","allowInsecure":True,"fingerprint":"chrome","alpn":["http/1.1"]},
   "wsSettings":{"path":"/","headers":{"Host":"edgetunnel-2-dqj.pages.dev"}}}}]}
open(tmp+"/c.json","w").write(json.dumps(conf))
p=subprocess.Popen(["/tmp/v2ray","run","-c",tmp+"/c.json"], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
time.sleep(6)
r=subprocess.run("curl -s -o /dev/null -w '%{http_code}' -m 25 --socks5-hostname 127.0.0.1:10899 http://cp.cloudflare.com/generate_204", shell=True, capture_output=True, text=True).stdout.strip()
p.kill()
log(f"v2ray 走 LINK 原样(pages.dev): 204={r}")
open(".github/up/test7.md","w",encoding="utf-8").write("# 出站与反代探测\n\n```\n"+"\n".join(out)+"\n```\n")
