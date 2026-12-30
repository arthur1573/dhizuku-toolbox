import os, json, subprocess, tempfile, time, urllib.request
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
def req(u):
    return json.loads(urllib.request.urlopen(urllib.request.Request(u, headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
ns=[n for n in req(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=50")["result"] if n.get("title")=="edt2"]
cfg=json.loads(urllib.request.urlopen(urllib.request.Request(
  f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{ns[0]['id']}/values/config.json",
  headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
UUID=cfg["UUID"]; print(f"::add-mask::{UUID}")
out=[]
def log(s): print(s); out.append(s)
def test(host, port=443, label=""):
    tmp=tempfile.mkdtemp()
    conf={"log":{"loglevel":"info"},
     "inbounds":[{"listen":"127.0.0.1","port":10899,"protocol":"socks","settings":{"auth":"noauth","udp":False}}],
     "outbounds":[{"protocol":"vless","settings":{"vnext":[{"address":host,"port":port,"users":[{"id":UUID,"encryption":"none"}]}]},
      "streamSettings":{"network":"ws","security":"tls","tlsSettings":{"serverName":host,"allowInsecure":True,"fingerprint":"chrome"},"wsSettings":{"path":"/"}}}]}
    open(tmp+"/c.json","w").write(json.dumps(conf))
    p=subprocess.Popen(["/tmp/v2ray","run","-c",tmp+"/c.json"], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
    time.sleep(6)
    r=subprocess.run("curl -s -o /dev/null -w '%{http_code}' -m 25 --socks5-hostname 127.0.0.1:10899 http://cp.cloudflare.com/generate_204", shell=True, capture_output=True, text=True)
    time.sleep(1); p.kill()
    try: tail=" | ".join([l for l in (p.stdout.read() or "").splitlines() if any(k in l for k in ("fail","Fail","error","Error","reject","refused","timeout"))][:3])
    except Exception: tail=""
    log(f"{label or host} 204->{r.stdout.strip()}  {tail[:180]}")
for h,l in [("edt2.zhaoyatao.com","production(9-08版)"),("preview.edgetunnel-2-dqj.pages.dev","preview(12-15版)")]:
    test(h, label=l)
open(".github/up/test3.md","w",encoding="utf-8").write("# 对照测试\n\n```\n"+"\n".join(out)+"\n```\n")
