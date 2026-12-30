import os, json, subprocess, tempfile, time, urllib.request
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
def req(u):
    return json.loads(urllib.request.urlopen(urllib.request.Request(u, headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
ns=[n for n in req(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=50")["result"] if n.get("title")=="edt2"]
cfg=json.loads(urllib.request.urlopen(urllib.request.Request(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{ns[0]['id']}/values/config.json", headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
UUID=cfg["UUID"]; print(f"::add-mask::{UUID}")
out=[]
def log(s): print(s); out.append(s)
def test(host, label):
    tmp=tempfile.mkdtemp()
    conf={"log":{"loglevel":"warning"},
     "inbounds":[{"listen":"127.0.0.1","port":10899,"protocol":"socks","settings":{"auth":"noauth","udp":False}}],
     "outbounds":[{"protocol":"vless","settings":{"vnext":[{"address":host,"port":443,"users":[{"id":UUID,"encryption":"none"}]}]},
      "streamSettings":{"network":"ws","security":"tls",
       "tlsSettings":{"serverName":host,"allowInsecure":True,"fingerprint":"chrome","alpn":["http/1.1"]},
       "wsSettings":{"path":"/","headers":{"Host":host}}}}]}
    open(tmp+"/c.json","w").write(json.dumps(conf))
    p=subprocess.Popen(["/tmp/v2ray","run","-c",tmp+"/c.json"], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
    time.sleep(6)
    r=subprocess.run("curl -s -o /dev/null -w '%{http_code}' -m 25 --socks5-hostname 127.0.0.1:10899 http://cp.cloudflare.com/generate_204", shell=True, capture_output=True, text=True).stdout.strip()
    r2=subprocess.run("curl -s -o /dev/null -w '%{http_code}' -m 30 --socks5-hostname 127.0.0.1:10899 https://chatgpt.com/", shell=True, capture_output=True, text=True).stdout.strip()
    p.kill()
    log(f"{label}: 204={r} chatgpt={r2}")
for h,l in [("edt2.zhaoyatao.com","production"),("preview.edgetunnel-2-dqj.pages.dev","preview")]:
    test(h,l)
open(".github/up/test6.md","w",encoding="utf-8").write("# alpn=http/1.1 重测\n\n```\n"+"\n".join(out)+"\n```\n")
