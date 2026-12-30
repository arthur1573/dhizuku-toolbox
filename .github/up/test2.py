import os, json, subprocess, tempfile, time, urllib.request
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]; PROJ="edgetunnel-2"
def req(u):
    return json.loads(urllib.request.urlopen(urllib.request.Request(u, headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
ns=[n for n in req(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=50")["result"] if n.get("title")=="edt2"]
cfg=json.loads(urllib.request.urlopen(urllib.request.Request(
  f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{ns[0]['id']}/values/config.json",
  headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
UUID=cfg["UUID"]; print(f"::add-mask::{UUID}")
out=[]
def log(s): print(s); out.append(s)
log(subprocess.run("/tmp/v2ray version 2>&1 | head -2", shell=True, capture_output=True, text=True).stdout.strip())
tmp=tempfile.mkdtemp()
conf={"log":{"loglevel":"info"},
 "inbounds":[{"listen":"127.0.0.1","port":10899,"protocol":"socks","settings":{"auth":"noauth","udp":False}}],
 "outbounds":[{"protocol":"vless","settings":{"vnext":[{"address":"preview.edgetunnel-2-dqj.pages.dev","port":443,
   "users":[{"id":UUID,"encryption":"none","flow":""}]}]},
  "streamSettings":{"network":"ws","security":"tls",
   "tlsSettings":{"serverName":"preview.edgetunnel-2-dqj.pages.dev","allowInsecure":True,"fingerprint":"chrome"},
   "wsSettings":{"path":"/"}}}]}
open(tmp+"/c.json","w").write(json.dumps(conf))
t=subprocess.run(f"/tmp/v2ray test -c {tmp}/c.json", shell=True, capture_output=True, text=True)
log("配置校验: " + (t.stdout+t.stderr).strip()[:200])
p=subprocess.Popen(["/tmp/v2ray","run","-c",tmp+"/c.json"], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
time.sleep(7)
log("端口监听: " + subprocess.run("ss -lnt | grep 10899 || echo 无", shell=True, capture_output=True, text=True).stdout.strip())
for url,label in [("http://cp.cloudflare.com/generate_204","204"),("https://www.google.com/generate_204","google204"),("https://chatgpt.com/","chatgpt")]:
    r=subprocess.run(f"curl -s -o /dev/null -w '%{{http_code}}' -m 30 --socks5-hostname 127.0.0.1:10899 {url}", shell=True, capture_output=True, text=True)
    log(f"{label} -> {r.stdout.strip()}")
p.kill()
try: log("v2ray 输出: " + (p.stdout.read() or "")[:500])
except Exception: pass
open(".github/up/test2.md","w",encoding="utf-8").write("# preview VLESS 复测\n\n```\n"+"\n".join(out)+"\n```\n")
