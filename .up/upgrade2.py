import os, json, subprocess, tempfile, time, urllib.request
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]; PROJ="edgetunnel-2"
def req(u, method="GET", body=None):
    data=json.dumps(body).encode() if body else None
    r=urllib.request.Request(u, data=data, method=method,
        headers={"Authorization":"Bearer "+TOK,"Content-Type":"application/json"})
    return json.loads(urllib.request.urlopen(r, timeout=60).read())
out=[]
def log(s): print(s); out.append(s)
# 读项目配置
proj=req(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/pages/projects/{PROJ}")["result"]
dc=proj.get("deployment_configs") or {}
prod=dc.get("production") or {}
log("production 配置项: " + ", ".join(k for k in prod.keys()))
log("production KV 绑定: " + str(list((prod.get("kv_namespaces") or {}).keys())))
log("production env 变量名: " + str(list((prod.get("env_vars") or {}).keys())))
# 复制给 preview
body={"deployment_configs":{"preview":{
    "kv_namespaces": prod.get("kv_namespaces") or {},
    "env_vars": prod.get("env_vars") or {},
}}}
try:
    req(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/pages/projects/{PROJ}", "PATCH", body)
    log("已把 KV / env 绑定复制到 preview")
except Exception as e:
    log(f"PATCH 失败: {str(e)[:200]}")
# 取 UUID/PATH
ns=[n for n in req(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=50")["result"] if n.get("title")=="edt2"]
raw=urllib.request.urlopen(urllib.request.Request(
    f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{ns[0]['id']}/values/config.json",
    headers={"Authorization":"Bearer "+TOK}), timeout=40).read()
cfg=json.loads(raw); UUID=cfg.get("UUID"); PATH=cfg.get("PATH") or "/"
print(f"::add-mask::{UUID}")
def deploy(branch):
    r=subprocess.run(f"npx wrangler pages deploy dist --project-name={PROJ} --branch={branch} --commit-dirty=true 2>&1 | tail -4",
                     shell=True, capture_output=True, text=True)
    log(f"[deploy {branch}] " + r.stdout.strip()[-300:])
def vless(host):
    tmp=tempfile.mkdtemp()
    conf={"log":{"loglevel":"warning"},
      "inbounds":[{"port":10899,"listen":"127.0.0.1","protocol":"socks","settings":{"udp":False}}],
      "outbounds":[{"protocol":"vless","settings":{"vnext":[{"address":host,"port":443,"users":[{"id":UUID,"encryption":"none"}]}]},
        "streamSettings":{"network":"ws","security":"tls","tlsSettings":{"serverName":host,"allowInsecure":True},"wsSettings":{"path":PATH}}}]}
    open(tmp+"/c.json","w").write(json.dumps(conf))
    p=subprocess.Popen(["/tmp/v2ray","run","-c",tmp+"/c.json"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    time.sleep(4)
    try:
        g=subprocess.run("curl -s -o /dev/null -w '%{http_code}' -m 25 --socks5-hostname 127.0.0.1:10899 http://cp.cloudflare.com/generate_204", shell=True, capture_output=True, text=True).stdout.strip()
        c=subprocess.run("curl -s -o /dev/null -w '%{http_code}' -m 30 --socks5-hostname 127.0.0.1:10899 https://chatgpt.com/", shell=True, capture_output=True, text=True).stdout.strip()
        return g,c
    finally: p.kill()
deps=req(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/pages/projects/{PROJ}/deployments?per_page=5")["result"]
prev=[d for d in deps if d.get("environment")=="production"][0]["id"]
log(f"回滚锚点（production）: {prev[:8]}")
log("\n## 1) 重新部署 preview")
deploy("preview"); time.sleep(30)
host=f"preview.{PROJ}-dqj.pages.dev"
code=subprocess.run(f"curl -s -o /dev/null -w '%{{http_code}}' -m 30 https://{host}/", shell=True, capture_output=True, text=True).stdout.strip()
log(f"preview 伪装页 HTTP {code}")
g,c=vless(host); log(f"preview VLESS: 204->{g}  chatgpt->{c}")
if g!="204":
    log("\n**preview 仍不通过，不切 production，线上保持 9-08 版**")
else:
    log("\npreview 通过 → 部署 production")
    deploy("main"); time.sleep(30)
    code2=subprocess.run("curl -s -o /dev/null -w '%{http_code}' -m 30 https://edt2.zhaoyatao.com/", shell=True, capture_output=True, text=True).stdout.strip()
    log(f"production 伪装页 HTTP {code2}")
    g2,c2=vless("edt2.zhaoyatao.com"); log(f"production VLESS: 204->{g2}  chatgpt->{c2}")
    if g2!="204":
        log(f"production 失败，回滚到 {prev[:8]}")
        try:
            req(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/pages/projects/{PROJ}/deployments/{prev}/rollback","POST",{})
            log("回滚已发起")
        except Exception as e: log(f"回滚失败: {str(e)[:150]}")
    else: log("\n✅ 升级完成并验证通过")
open(".up/result.md","w",encoding="utf-8").write("# edt2 升级结果 v2\n\n```\n"+"\n".join(out)+"\n```\n")
