#!/usr/bin/env python3
"""定性实验：CF 允许 connect 到哪些目标？(CM 反代 IP / 字面 CF IP / 外部 IP / 国内站)"""
import os, subprocess, sys
COMPAT = "2026-12-01"
W = """import { connect } from "cloudflare:sockets";
const T = [
  ["lax.proxyip.cmliussss.net", 443],
  ["104.23.251.78", 443],
  ["162.158.186.183", 443],
  ["20.169.109.160", 443],
  ["93.184.216.34", 443],
  ["www.baidu.com", 443],
];
export default { async fetch() {
  const out = [];
  for (const [h, p] of T) {
    const t0 = Date.now();
    try {
      const s = connect({ hostname: h, port: p }, { secureTransport: "on", allowHalfOpen: false });
      await s.opened;
      out.push(h + " -> ok " + (Date.now() - t0) + "ms");
      try { await s.close(); } catch (_) {}
    } catch (e) {
      out.push(h + " -> " + (Date.now() - t0) + "ms " + String((e && (e.message || e)) || "?").slice(0, 90));
    }
  }
  return new Response(out.join("\\n") + "\\n", { headers: { "content-type": "text/plain; charset=utf-8" } });
} };
"""
def main():
    os.makedirs("ab/gp-loop", exist_ok=True)
    open("ab/gp-loop/w.js", "w", encoding="utf-8").write(W)
    open("ab/gp-loop/wrangler.toml", "w", encoding="utf-8").write(
        f'name = "gp-loop"\nmain = "w.js"\ncompatibility_date = "{COMPAT}"\n')
    r = subprocess.run("wrangler deploy 2>&1 | tail -6", shell=True, cwd="ab/gp-loop",
                       capture_output=True, text=True, executable="/bin/bash")
    print("=== deploy ==="); print(r.stdout.strip()[:800])
sys.exit(main())
