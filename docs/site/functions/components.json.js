// /components.json：实时抓三个上游组件的 releases/latest 跳转，返回 {"仓库": "版本"}。
// 挂在 dhizuku-toolbox.pages.dev 上，App 端读它 —— 不去连 GitHub，也不依赖定时任务。
//
// GitHub 从 Cloudflare 出口抓时常抖动（漏仓、超时），所以分三层兜：
//   1. 每个仓库 5 秒超时、失败重试一次，用自动跟随重定向后的最终 URL 取 tag；
//   2. 仍缺的，用同站静态快照 /components-fallback.json 补齐（发版时生成）；
//   3. 完整结果写进 Cache API 缓存 30 分钟，App 每次带随机 ?t= 也只真正回源一次。
const REPOS = ["RikkaApps/Shizuku", "iamr0s/Dhizuku", "eynnzerr/TelemetryCleaner"];
const TTL = 1800;

async function latestTag(repo) {
  for (let attempt = 0; attempt < 2; attempt++) {
    try {
      const r = await fetch(`https://github.com/${repo}/releases/latest`, {
        redirect: "follow",
        signal: AbortSignal.timeout(5000),
        headers: { "user-agent": "DhizukuToolbox" },
      });
      const loc = r.url || "";
      const i = loc.indexOf("/tag/");
      if (i > 0) {
        const tag = decodeURIComponent(loc.slice(i + 5).split(/[?#]/)[0]).trim();
        if (tag) return tag.replace(/^v/i, "");
      }
    } catch (e) {
      // 超时或网络错，重试一次
    }
  }
  return null;
}

async function fallbackTags(context) {
  try {
    const u = new URL("/components-fallback.json", context.request.url);
    const r = await fetch(u.toString(), { signal: AbortSignal.timeout(3000) });
    if (!r.ok) return {};
    return await r.json();
  } catch (e) {
    return {};
  }
}

export async function onRequestGet(context) {
  const req = context.request;
  const noCache = new URL(req.url).searchParams.has("nocache");
  const cache = caches.default;
  // App 端每次带随机 ?t= 绕外部缓存，这里用不带参数的 URL 当缓存键
  const key = new Request(new URL("/components.json", req.url).toString(), { method: "GET" });

  if (!noCache) {
    const hit = await cache.match(key);
    if (hit) return hit;
  }

  const out = {};
  await Promise.all(REPOS.map(async (repo) => {
    try {
      const tag = await latestTag(repo);
      if (tag) out[repo] = tag;
    } catch (e) {
      // 单个仓库失败不影响其它两条
    }
  }));

  const missing = REPOS.filter((repo) => !out[repo]);
  if (missing.length) {
    const fb = await fallbackTags(context);
    for (const repo of missing) {
      const tag = String(fb[repo] || "").trim();
      if (tag) out[repo] = tag;
    }
  }

  const complete = REPOS.every((repo) => out[repo]);
  const body = JSON.stringify(out, null, 2) + "\n";
  const res = new Response(body, {
    headers: {
      "content-type": "application/json; charset=utf-8",
      // 完整才缓存；残缺的让下一次请求重新抓
      "cache-control": noCache || !complete ? "no-store" : `public, max-age=60, s-maxage=${TTL}`,
    },
  });

  if (complete && !noCache) {
    context.waitUntil(cache.put(key, new Response(body, {
      headers: {
        "content-type": "application/json; charset=utf-8",
        "cache-control": `public, max-age=${TTL}`,
      },
    })));
  }
  return res;
}
