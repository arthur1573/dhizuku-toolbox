#!/usr/bin/env python3
"""最小验证：secureTransport='on' 连 443 到底行不行（CM 版 edgetunnel 就是这么写的）。"""
import os, subprocess, sys
COMPAT = "2026-12-01"
W = """import { connect } from "cloudflare:sockets";
export default { async fetch(req) {
  const targets = [
    ["example.com", 443],
    ["www.google.com", 443],
    ["chatgpt.com", 443],
  ];
  const out = [];
  for (const [host, port] of targets) {
    const t0 = Date.now();
    try {
      const s = connect({ hostname: host, port }, { secureTransport: "on", allowHalfOpen: false });
      await s.opened;
      out.push(host + ":" + port + " TLS opened ok (" + (Date.now() - t0) + "ms)");
      try { await s.close(); } catch (_) {}
    } catch (e) {
      out.push(host + ":" + port + " 失败 (" + (Date.now() - t0) + "ms): " + ((e && (e.message || e)) || "?"));
    }
  }
  return new Response(out.join("\\n") + "\\n", { headers: { "content-type": "text/plain; charset=utf-8" } });
} };
"""
def main():
    if not os.environ.get("CLOUDFLARE_API_TOKEN"): print("缺 token"); return 1
    os.makedirs("ab/gp-tls3", exist_ok=True)
    open("ab/gp-tls3/w.js", "w", encoding="utf-8").write(W)
    open("ab/gp-tls3/wrangler.toml", "w", encoding="utf-8").write(
        f'name = "gp-tls3"\nmain = "w.js"\ncompatibility_date = "{COMPAT}"\n')
    r = subprocess.run("wrangler deploy 2>&1 | tail -4", shell=True, cwd="ab/gp-tls3",
                       capture_output=True, text=True, executable="/bin/bash")
    print(r.stdout.strip()[:500])
    return 0
sys.exit(main())
