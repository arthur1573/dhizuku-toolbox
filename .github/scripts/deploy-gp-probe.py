#!/usr/bin/env python3
"""端口对照探针：在同一个账号部署 gp-probe Worker，只做一件事——

用 cloudflare:sockets 的 connect() 连 443 端口的一组公网目标（只看能否 opened），
再对 example.com:80 发一个 HTTP 请求看能否读到回包，用来判断出站 TCP 到底通不通。

不打印任何密钥。
"""
import json
import os
import subprocess
import sys

ACC = "c3cb522015549eba0158360d36da472d"
NAME = "gp-probe"
COMPAT = os.environ.get("PROBE_COMPAT", "2024-09-23")

WORKER = r"""
import { connect } from "cloudflare:sockets";

const T443 = ["www.google.com", "github.com", "api.openai.com", "chatgpt.com", "www.cloudflare.com", "1.1.1.1"];

const enc = new TextEncoder();

export default {
  async fetch(request) {
    const url = new URL(request.url);
    if (url.pathname !== "/diag") return new Response("probe\n", { status: 404 });
    const lines = [];

    for (const host of T443) {
      const t0 = Date.now();
      try {
        const s = connect({ hostname: host, port: 443 });
        const info = await s.opened;
        const ms = Date.now() - t0;
        lines.push(`${host}:443 -> ok (${ms}ms) remote=${(info && info.remoteAddress) || "?"}`);
        try { await s.close(); } catch (_) {}
      } catch (e) {
        lines.push(`${host}:443 -> 失败: ${(e && e.message) || e}`);
      }
    }

    // 80 端口：发一个真实 HTTP 请求，能读到状态行就说明裸 TCP 完全可用
    try {
      const s = connect({ hostname: "example.com", port: 80 });
      await s.opened;
      const w = s.writable.getWriter();
      await w.write(enc.encode("GET / HTTP/1.1\r\nHost: example.com\r\nConnection: close\r\n\r\n"));
      w.releaseLock();
      const r = s.readable.getReader();
      const got = await Promise.race([
        r.read(),
        new Promise((res) => setTimeout(() => res(null), 5000)),
      ]);
      if (got && got.value) {
        const head = new TextDecoder().decode(got.value.slice(0, 40)).replace(/\r?\n/g, " | ");
        lines.push(`example.com:80 -> ok，读到回包：${head}`);
      } else {
        lines.push(`example.com:80 -> 连上了但 5s 无回包`);
      }
      try { await s.close(); } catch (_) {}
    } catch (e) {
      lines.push(`example.com:80 -> 失败: ${(e && e.message) || e}`);
    }

    // 同一个 Worker 里再试一次 443 的二级域名目标，并记录 CF 元信息
    try {
      const s2 = connect({ hostname: "files.pythonhosted.org", port: 443 });
      await s2.opened;
      lines.push("files.pythonhosted.org:443 -> ok");
      try { await s2.close(); } catch (_) {}
    } catch (e) {
      lines.push(`files.pythonhosted.org:443 -> 失败: ${(e && e.message) || e}`);
    }

    lines.push("");
    lines.push("colo: " + ((request.cf && request.cf.colo) || "?"));
    lines.push("compat: PLACEHOLDER_COMPAT");
    return new Response(lines.join("\n"), {
      headers: { "content-type": "text/plain; charset=utf-8" },
    });
  },
};
"""


def main():
    token = os.environ.get("CF_API_TOKEN", "").strip()
    if not token:
        print("缺 CF_API_TOKEN")
        return 1

    body = WORKER.replace("PLACEHOLDER_COMPAT", COMPAT)
    open("probe.js", "w", encoding="utf-8").write(body)

    meta = json.dumps({"main_module": "probe.js", "compatibility_date": COMPAT})
    print("上传 gp-probe…")
    r = subprocess.run(
        [
            "curl", "-sS", "-m", "60", "-X", "PUT",
            f"https://api.cloudflare.com/client/v4/accounts/{ACC}/workers/scripts/{NAME}",
            "-H", f"Authorization: Bearer {token}",
            "-F", f"metadata={meta};type=application/json",
            "-F", "probe.js=@probe.js;type=application/javascript",
        ],
        capture_output=True, text=True,
    )
    print("上传响应:", (r.stdout or r.stderr)[:500])

    r2 = subprocess.run(
        [
            "curl", "-sS", "-m", "30", "-X", "POST",
            f"https://api.cloudflare.com/client/v4/accounts/{ACC}/workers/scripts/{NAME}/subdomain",
            "-H", f"Authorization: Bearer {token}",
            "-H", "Content-Type: application/json",
            "-d", '{"enabled":true}',
        ],
        capture_output=True, text=True,
    )
    print("子域响应:", (r2.stdout or r2.stderr)[:300])
    return 0


if __name__ == "__main__":
    sys.exit(main())
