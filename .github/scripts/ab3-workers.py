#!/usr/bin/env python3
"""验证：CF 是否只禁止「明文 TCP 到 80/443」，而允许 secureTransport=on 的 TLS 连接。"""
import os, subprocess, sys

COMPAT = "2024-09-23"

TLS_WORKER = """import { connect } from "cloudflare:sockets";
const enc = new TextEncoder();
export default { async fetch() {
  const out = [];
  try {
    const s = connect({hostname: "example.com", port: 443}, {secureTransport: "on"});
    await s.opened;
    out.push("TLS example.com:443 -> opened ok");
    try {
      const w = s.writable.getWriter();
      await w.write(enc.encode("GET / HTTP/1.1\\r\\nHost: example.com\\r\\nConnection: close\\r\\n\\r\\n"));
      w.releaseLock();
      const r = s.readable.getReader();
      const g = await Promise.race([r.read(), new Promise(res => setTimeout(() => res(null), 5000))]);
      if (g && g.value) {
        const head = new TextDecoder().decode(g.value.slice(0, 60)).replace(/\\r?\\n/g, " | ");
        out.push("读到 " + g.value.length + " 字节：" + head);
      } else {
        out.push("opened 但 5s 无回包");
      }
    } catch (e) {
      out.push("读写出错: " + ((e && (e.message || e)) || "?"));
    }
    try { await s.close(); } catch (_) {}
  } catch (e) {
    out.push("TLS example.com:443 -> 失败: " + ((e && (e.message || e)) || "?"));
  }
  try {
    const s2 = connect({hostname: "example.com", port: 8443});
    await s2.opened;
    out.push("明文 example.com:8443 -> opened ok");
    try { await s2.close(); } catch (_) {}
  } catch (e) {
    out.push("明文 example.com:8443 -> 失败: " + ((e && (e.message || e)) || "?"));
  }
  return new Response(out.join("\\n") + "\\n", {headers: {"content-type": "text/plain; charset=utf-8"}});
} };
"""

CASES = {"gp-tls": (TLS_WORKER, "secureTransport=on 的 443 + 明文 8443")}

def main():
    if not os.environ.get("CLOUDFLARE_API_TOKEN"):
        print("缺 token"); return 1
    for name, (code, desc) in CASES.items():
        os.makedirs(f"ab/{name}", exist_ok=True)
        open(f"ab/{name}/w.js", "w", encoding="utf-8").write(code)
        open(f"ab/{name}/wrangler.toml", "w", encoding="utf-8").write(
            f'name = "{name}"\nmain = "w.js"\ncompatibility_date = "{COMPAT}"\n')
        r = subprocess.run("wrangler deploy 2>&1 | tail -4", shell=True, cwd=f"ab/{name}",
                           capture_output=True, text=True, executable="/bin/bash")
        print(f"== {name}（{desc}）==")
        print(r.stdout.strip()[:600])
    return 0

sys.exit(main())
