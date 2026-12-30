import os, json, subprocess, tempfile, time, urllib.request, urllib.error
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
PROJ="edgetunnel-2"
def api(u):
    r=urllib.request.Request(u, headers={"Authorization":"Bearer "+TOK})
    return json.loads(urllib.request.urlopen(r, timeout=40).read())
out=[]
def log(s):
    print(s); out.append(s)
# ---------- 1 读 KV 配置（不打印敏感值）----------
ns=[n for n in api(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=50")["result"] if n.get("title")=="edt2"]
if not ns: log("KV namespace edt2 未找到"); raise SystemExit(1)
raw=urllib.request.urlopen(urllib.request.Request(
    f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{ns[0]['id']}/values/config.json",
    headers={"Authorization":"Bearer "+TOK}), timeout=40).read()
cfg=json.loads(raw)
UUID=cfg.get("UUID"); PATH=cfg.get("PATH") or "/"
log(f"配置读取完成：UUID {'存在' if UUID else '缺失'}，PATH={PATH}，PROXYIP={(cfg.get('反代') or {}).get('PROXYIP')}")
if not UUID: log("无 UUID，终止"); raise SystemExit(1)
print(f"::add-mask::{UUID}")
# 记录当前 production deployment，便于回滚
deps=api(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/pages/projects/{PROJ}/deployments?per_page=3")["result"]
prev=deps[0]["id"]; log(f"当前线上部署: {deps[0]['created_on'][:19]} ({prev[:8]})")

def deploy(branch):
    r=subprocess.run(f"npx wrangler pages deploy dist --project-name={PROJ} --branch={branch} --commit-dirty=true 2>&1 | tail -6",
                     shell=True, capture_output=True, text=True)
    log(f"[deploy {branch}] " + r.stdout.strip()[-400:])
    return r.stdout

def vless_test(host):
    tmp=tempfile.mkdtemp()
    conf={"log":{"loglevel":"warning"},
     "inbounds":[{"port":10899,"listen":"127.0.0.1","protocol":"socks","settings":{"udp":False}}],
     "outbounds":[{"protocol":"vless","settings":{"vnext":[{"address":host,"port":443,"users":[{"id":UUID,"encryption":"none"}]}]},
       "streamSettings":{"network":"ws","security":"tls","tlsSettings":{"serverName":host,"allowInsecure":True},"wsSettings":{"path":PATH}}}]}
    open(tmp+"/c.json","w").write(json.dumps(conf))
    p=subprocess.Popen(["/tmp/v2ray","run","-c",tmp+"/c.json"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    time.sleep(4)
    try:
        r=subprocess.run("curl -s -o /dev/null -w '%{http_code}' -m 25 --socks5-hostname 127.0.0.1:10899 http://cp.cloudflare.com/generate_204",
                         shell=True, capture_output=True, text=True)
        code=r.stdout.strip()
        r2=subprocess.run("curl -s -o /dev/null -w '%{http_code}' -m 25 --socks5-hostname 127.0.0.1:10899 https://chatgpt.com/",
                          shell=True, capture_output=True, text=True)
        return code, r2.stdout.strip()
    finally:
        p.kill()

# ---------- 2 部署 preview ----------
log("\n## 1) 部署 preview")
deploy("preview")
prev_host=f"preview.{PROJ}-dqj.pages.dev"
time.sleep(25)
c1=subprocess.run(f"curl -s -o /dev/null -w '%{{http_code}}' -m 30 https://{prev_host}/", shell=True, capture_output=True, text=True).stdout.strip()
log(f"preview 伪装页 HTTP {c1}")

# ---------- 3 VLESS 连通测试 ----------
log("\n## 2) preview 的 VLESS 实测")
g,cg=vless_test(prev_host)
log(f"generate_204 -> {g}   chatgpt.com -> {cg}")
ok = g=="204"
if not ok:
    log("\npreview 测试未通过，**不切换 production**")
else:
    log("\npreview 通过，开始切换 production")
    log("\n## 3) 部署 production")
    deploy("main")
    time.sleep(25)
    c2=subprocess.run("curl -s -o /dev/null -w '%{http_code}' -m 30 https://edt2.zhaoyatao.com/", shell=True, capture_output=True, text=True).stdout.strip()
    log(f"production 伪装页 HTTP {c2}")
    log("\n## 4) production 的 VLESS 实测")
    g2,cg2=vless_test("edt2.zhaoyatao.com")
    log(f"generate_204 -> {g2}   chatgpt.com -> {cg2}")
    if g2!="204":
        log(f"\nproduction 测试失败，触发回滚到 {prev[:8]}")
        try:
            req=urllib.request.Request(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/pages/projects/{PROJ}/deployments/{prev}/rollback",
                                       headers={"Authorization":"Bearer "+TOK}, method="POST")
            urllib.request.urlopen(req, timeout=40)
            log("回滚已发起")
        except Exception as e:
            log(f"回滚失败: {str(e)[:120]}")
    else:
        log("\n升级完成，production 已验证可用")
open(".up/result.md","w",encoding="utf-8").write("# edt2 升级结果\n\n```\n"+"\n".join(out)+"\n```\n")
