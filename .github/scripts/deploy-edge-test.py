#!/usr/bin/env python3
"""对照实验：把 edgetunnel（zizifn/edgetunnel）原样部署成 edge-test，只注入一个 /diag。

用法（CI 里）：
  CF_API_TOKEN 环境变量提供鉴权；脚本自己下载上游源码、注入 diag、上传、开启子域。
不打印 UUID，不打印任何密钥。
"""
import json
import os
import re
import subprocess
import sys
import uuid

ACC = "c3cb522015549eba0158360d36da472d"
NAME = "edge-test"
COMPAT = "2024-09-23"
UPSTREAM = "https://raw.githubusercontent.com/zizifn/edgetunnel/main/src/worker-vless.js"

DIAG_LINES = [
    "",
    "    if (new URL(request.url).pathname === '/diag') {",
    "      const out = [];",
    "      const tries = [[\"example.com\",443],[\"www.google.com\",443],[\"1.1.1.1\",443],[\"93.184.216.34\",443],[\"example.com\",80]];",
    "      for (const [h, p] of tries) {",
    "        try {",
    "          const s = connect({hostname: h, port: p});",
    "          await s.opened;",
    "          out.push(h + ':' + p + ' -> ok');",
    "          try { await s.close(); } catch (_) {}",
    "        } catch (e) {",
    "          out.push(h + ':' + p + ' -> 失败: ' + ((e && e.message) || e));",
    "        }",
    "      }",
    "      return new Response(out.join('\\n'), {headers: {'content-type': 'text/plain;charset=utf-8'}});",
    "    }",
]


def main():
    token = os.environ.get("CF_API_TOKEN", "").strip()
    if not token:
        print("缺 CF_API_TOKEN")
        return 1

    print("下载上游源码…")
    subprocess.run(["curl", "-fsSL", "-o", "upstream.js", UPSTREAM], check=True)
    src = open("upstream.js", encoding="utf-8").read()
    print(f"上游字节数：{len(src)}")

    m = re.search(r"const upgradeHeader\s*=\s*request\.headers\.get\('Upgrade'\);", src)
    if not m:
        m = re.search(r"const upgradeHeader[^;]*;", src)
    if not m:
        print("没找到注入点，上游结构变了")
        return 2

    diag = "\n".join(DIAG_LINES)
    injected = src[: m.start()] + diag + "\n    " + src[m.start() :]

    new_uuid = str(uuid.uuid4())
    injected, n = re.subn(r"(let\s+userID\s*=\s*)'[^']*'", r"\1'" + new_uuid + "'", injected)
    print(f"UUID 替换次数：{n}")
    open("worker.js", "w", encoding="utf-8").write(injected)
    print(f"注入后字节数：{len(injected)}")

    meta = json.dumps({"main_module": "worker.js", "compatibility_date": COMPAT})
    print("上传 Worker…")
    r = subprocess.run(
        [
            "curl", "-sS", "-m", "60", "-X", "PUT",
            f"https://api.cloudflare.com/client/v4/accounts/{ACC}/workers/scripts/{NAME}",
            "-H", f"Authorization: Bearer {token}",
            "-F", f"metadata={meta};type=application/json",
            "-F", "worker.js=@worker.js;type=application/javascript",
        ],
        capture_output=True, text=True,
    )
    print("上传响应:", r.stdout[:600] or r.stderr[:300])

    print("开启 workers.dev 子域…")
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
    print("子域响应:", r2.stdout[:300] or r2.stderr[:200])
    return 0


if __name__ == "__main__":
    sys.exit(main())
