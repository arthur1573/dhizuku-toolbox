import os, json, asyncio, ssl, base64, urllib.request, struct
ACC="c3cb522015549eba0158360d36da472d"; TOK=os.environ["CF_API_TOKEN"]
def req(u):
    return json.loads(urllib.request.urlopen(urllib.request.Request(u, headers={"Authorization":"Bearer "+TOK}), timeout=40).read())
ns=[n for n in req(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces?per_page=50")["result"] if n.get("title")=="edt2"]
KV=ns[0]["id"]
def getkv(k):
    try: return urllib.request.urlopen(urllib.request.Request(f"https://api.cloudflare.com/client/v4/accounts/{ACC}/storage/kv/namespaces/{KV}/values/{k}", headers={"Authorization":"Bearer "+TOK}), timeout=30).read().decode("utf-8","ignore")
    except Exception as e: return ""
cfg=json.loads(getkv("config.json")); UUID=cfg["UUID"]; print(f"::add-mask::{UUID}")
out=[]
def log(s): print(s); out.append(s)
import websockets
async def probe(host):
    ctx=ssl.create_default_context(); ctx.check_hostname=False; ctx.verify_mode=ssl.CERT_NONE
    uri=f"wss://{host}/"
    try:
        async with websockets.connect(uri, ssl=ctx, server_hostname=host, additional_headers={"Host":host,"User-Agent":"Mozilla/5.0"}, open_timeout=12) as ws:
            uid=bytes.fromhex(UUID.replace("-",""))
            # VLESS: ver=0, uuid16, addonlen=0, cmd=1(TCP), port=80, atyp=1(IPv4=93.184.216.34), 数据
            hdr=bytes([0])+uid+bytes([0,1])+struct.pack(">H",80)+bytes([1])+bytes([93,184,216,34])
            await ws.send(hdr+b"GET / HTTP/1.0\r\nHost: example.com\r\n\r\n")
            try:
                r=await asyncio.wait_for(ws.recv(),timeout=12)
                if isinstance(r,bytes): log(f"{host}: 回二进制 {len(r)}B 头={r[:16].hex()}")
                else: log(f"{host}: 回文本 {r[:160]!r}")
            except asyncio.TimeoutError: log(f"{host}: 无响应(超时)")
    except Exception as e: log(f"{host}: 连接异常 {type(e).__name__} {str(e)[:100]}")
for h in ["edt2.zhaoyatao.com","preview.edgetunnel-2-dqj.pages.dev"]:
    asyncio.run(probe(h))
open(".github/up/wsprobe.md","w",encoding="utf-8").write("# WS+VLESS 原始探测\n\n```\n"+"\n".join(out)+"\n```\n")
