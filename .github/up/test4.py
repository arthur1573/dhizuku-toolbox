import os, json, subprocess, tempfile, time, urllib.request, base64, socket, ssl
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
def req(u):
    return json.loads(urllib.request.urlopen(urllib.request.Request(u, headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
ns=[n for n in req(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=50")["result"] if n.get("title")=="edt2"]
KV=ns[0]["id"]
def getkv(k):
    try:
        return urllib.request.urlopen(urllib.request.Request(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{KV}/values/{k}", headers={"Authorization":"Bearer "+TOK}), timeout=40).read().decode("utf-8","ignore")
    except Exception as e: return f"<读不到:{e}>"
out=[]
def log(s): print(s); out.append(s)
cfg=json.loads(getkv("config.json"))
log("config 键: " + ", ".join(cfg.keys()))
log("UUID 字段: " + repr(cfg.get("UUID"))[:60])
log("PATH=" + repr(cfg.get("PATH")) + " HOST=" + repr(cfg.get("HOST")) + " OFF_LOG=" + repr(cfg.get("OFF_LOG")))
lg=getkv("log.json")
try:
    j=json.loads(lg) if lg.strip().startswith(("{","[")) else None
    if isinstance(j,dict): items=list(j.items())
    elif isinstance(j,list): items=[(f"#{i}",v) for i,v in enumerate(j)]
    else: items=[]
    log(f"日志条数: {len(items)}")
    for k,v in items[-6:]:
        log(f"  {k} -> {json.dumps(v,ensure_ascii=False)[:170]}")
except Exception as e: log("log.json 解析: "+str(e)+" / 原文前200: "+lg[:200])
# 手动发 VLESS WS 握手，看服务端回什么
UUID=cfg["UUID"]
try:
    ctx=ssl.create_default_context(); ctx.check_hostname=False; ctx.verify_mode=ssl.CERT_NONE
    s=ctx.wrap_socket(socket.create_connection(("edt2.zhaoyatao.com",443),timeout=15),server_hostname="edt2.zhaoyatao.com")
    key=base64.b64encode(os.urandom(16)).decode()
    hh=(f"GET / HTTP/1.1\r\nHost: edt2.zhaoyatao.com\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
        f"Sec-WebSocket-Key: {key}\r\nSec-WebSocket-Version: 13\r\nUser-Agent: Mozilla/5.0\r\n\r\n")
    s.sendall(hh.encode()); resp=s.recv(400)
    log("WS 握手响应首行: " + resp.split(b"\r\n")[0].decode("latin1"))
    # 发一帧 VLESS 请求
    body=bytes([0, UUID.replace("-","").__len__()])  # 占位
    log("（握手 101 后即可进入 VLESS 帧，若 200 说明未被识别为 WS）")
    s.close()
except Exception as e: log("WS 探测异常: "+str(e)[:150])
open(".github/up/test4.md","w",encoding="utf-8").write("# KV 与 WS 握手诊断\n\n```\n"+"\n".join(out)+"\n```\n")
