#!/usr/bin/env python3
"""A/B 最小化探测：分别部署只返回文本的 worker 与调用 connect 的 worker，定位 1042 来源。"""
import os, subprocess, sys

ACC = "c3cb522015549eba0158360d36da472d"
COMPAT = "2024-09-23"

CASES = {
    "gp-a": ("""export default { async fetch() { return new Response("A ok\\n"); } };
""", "只返回文本"),
    "gp-b": ("""import { connect } from "cloudflare:sockets";
export default { async fetch() {
  try {
    const s = connect({ hostname: "example.com", port: 443 });
    await s.opened;
    try { await s.close(); } catch (_) {}
    return new Response("B ok: 443 连接成功\\n");
  } catch (e) {
    return new Response("B err: " + ((e && (e.message || e)) || "?") + "\\n");
  }
} };
""", "connect example.com:443"),
    "gp-c": ("""import { connect } from "cloudflare:sockets";
export default { async fetch() {
  try {
    const s = connect({ hostname: "example.com", port: 80 });
    await s.opened;
    try { await s.close(); } catch (_) {}
    return new Response("C ok: 80 连接成功\\n");
  } catch (e) {
    return new Response("C err: " + ((e && (e.message || e)) || "?") + "\\n");
  }
} };
""", "connect example.com:80"),
}

def main():
    if not os.environ.get("CLOUDFLARE_API_TOKEN"):
        print("缺 token"); return 1
    ok = True
    for name, (code, desc) in CASES.items():
        os.makedirs(f"ab/{name}", exist_ok=True)
        open(f"ab/{name}/w.js", "w", encoding="utf-8").write(code)
        open(f"ab/{name}/wrangler.toml", "w", encoding="utf-8").write(
            f'name = "{name}"\nmain = "w.js"\ncompatibility_date = "{COMPAT}"\n')
        r = subprocess.run("wrangler deploy 2>&1 | tail -4", shell=True, cwd=f"ab/{name}",
                           capture_output=True, text=True, executable="/bin/bash")
        print(f"== {name}（{desc}）部署输出 ==")
        print(r.stdout.strip()[:600])
    return 0

sys.exit(main())
