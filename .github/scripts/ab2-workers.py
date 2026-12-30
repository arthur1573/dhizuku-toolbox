#!/usr/bin/env python3
"""验证假设：域名经 connect() 被解析到不可连地址（疑似 CF 网段），而字面 IP 可连。"""
import os, subprocess, sys

COMPAT = "2024-09-23"

CASES = {
    "gp-d": ("""import { connect } from "cloudflare:sockets";
export default { async fetch() {
  const out = [];
  // 1) 先 DoH 解析出真实 IPv4
  let ip = "";
  try {
    const r = await fetch("https://1.1.1.1/dns-query?name=github.com&type=A", {headers: {accept: "application/dns-json"}});
    const j = await r.json();
    ip = (j.Answer || []).filter(a => a.type === 1).map(a => a.data)[0] || "";
    out.push("DoH github.com -> " + (ip || "无"));
  } catch (e) {
    out.push("DoH 失败: " + ((e && (e.message || e)) || "?"));
  }
  // 2) 用字面 IP 连 443
  if (ip) {
    try {
      const s = connect({hostname: ip, port: 443});
      await s.opened;
      out.push("connect " + ip + ":443 -> ok");
      try { await s.close(); } catch (_) {}
    } catch (e) {
      out.push("connect " + ip + ":443 -> 失败: " + ((e && (e.message || e)) || "?"));
    }
  }
  // 3) 同一目标用域名连 443（对照）
  try {
    const s = connect({hostname: "github.com", port: 443});
    await s.opened;
    out.push("connect github.com:443 -> ok");
    try { await s.close(); } catch (_) {}
  } catch (e) {
    out.push("connect github.com:443 -> 失败: " + ((e && (e.message || e)) || "?"));
  }
  // 4) 另一个已知公网 IP 对照
  try {
    const s = connect({hostname: "93.184.216.34", port: 443});
    await s.opened;
    out.push("connect 93.184.216.34:443 -> ok");
    try { await s.close(); } catch (_) {}
  } catch (e) {
    out.push("connect 93.184.216.34:443 -> 失败: " + ((e && (e.message || e)) || "?"));
  }
  out.push("colo: " + ((typeof request !== "undefined" && request.cf && request.cf.colo) || "?"));
  return new Response(out.join("\\n") + "\\n");
} };
""", "DoH 解析 + 字面 IP 443 + 域名 443 对照"),
}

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
