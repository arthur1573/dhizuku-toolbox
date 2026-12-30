#!/usr/bin/env python3
"""对照实验：同样代码放 Pages Functions，connect 是否可用"""
import os, subprocess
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
  const out = ["pages runtime"];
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
    d = "ab/page-gp"
    os.makedirs(d, exist_ok=True)
    open(d + "/_worker.js", "w", encoding="utf-8").write(W)
    r = subprocess.run(
        "wrangler pages deploy " + d + " --project-name=gp-pages-test --branch=main --commit-dirty=true 2>&1 | tail -8",
        shell=True, capture_output=True, text=True, executable="/bin/bash")
    print("=== deploy ==="); print(r.stdout.strip()[:1000])
main()
