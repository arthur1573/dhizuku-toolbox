// /components-update.json：组件在线更新的下载清单。
// 与 /components.json 分开是刻意的：老版本 App 只认 {"仓库": "版本"} 这种扁平结构，
// 往同一个地址塞对象会把它们的「检查更新」整块弄挂。
//
// 返回 {"仓库": {"tag": "2.15.0", "name": "Dhizuku_v2.15.0.apk",
//              "url": "https://github.com/.../Dhizuku_v2.15.0.apk", "size": 3105044}}
// App 端只信自己记录过的签名证书：下载后核对包名 + 证书指纹 + versionCode 递增，
// 任一不符就丢弃，所以这里不需要（也没有）sha256 字段。
// 结果缓存 30 分钟，GitHub API 未认证限流 60 次/小时，三个仓 6 次/小时足够。
const REPOS = ["RikkaApps/Shizuku", "iamr0s/Dhizuku", "eynnzerr/TelemetryCleaner"];
const TTL = 1800;

async function latestAsset(repo) {
  try {
    const r = await fetch(`https://api.github.com/repos/${repo}/releases/latest`, {
      headers: {
        "user-agent": "DhizukuToolbox",
        accept: "application/vnd.github+json",
      },
      signal: AbortSignal.timeout(6000),
    });
    if (!r.ok) return null;
    const d = await r.json();
    const tag = String(d.tag_name || "").replace(/^v/i, "").trim();
    const assets = Array.isArray(d.assets) ? d.assets : [];
    // 有正式包就挑正式包：上游偶尔同时挂 testkey / debug 变体，签名不同，装了会冲突
    const apk = assets.find((a) => /\.apk$/i.test(a.name) && !/testkey|debug/i.test(a.name))
      || assets.find((a) => /\.apk$/i.test(a.name));
    if (!tag || !apk) return null;
    return { tag, name: apk.name, url: apk.browser_download_url, size: apk.size };
  } catch (e) {
    return null;
  }
}

export async function onRequestGet(context) {
  const req = context.request;
  const noCache = new URL(req.url).searchParams.has("nocache");
  const cache = caches.default;
  const key = new Request(new URL("/components-update.json", req.url).toString(), { method: "GET" });

  if (!noCache) {
    const hit = await cache.match(key);
    if (hit) return hit;
  }

  const out = {};
  await Promise.all(REPOS.map(async (repo) => {
    const a = await latestAsset(repo);
    if (a) out[repo] = a;
  }));

  const res = new Response(JSON.stringify(out, null, 1), {
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": `public, max-age=${TTL}`,
    },
  });
  try {
    context.waitUntil(cache.put(key, res.clone()));
  } catch (e) { /* 缓存写失败不影响返回 */ }
  return res;
}
