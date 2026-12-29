// /components-update.json：组件在线更新的下载清单。
// 与 /components.json 分开是刻意的：老版本 App 只认 {"仓库": "版本"} 这种扁平结构，
// 往同一个地址塞对象会把它们的「检查更新」整块弄挂。
//
// 返回 {"仓库": {"tag": "2.14.0", "name": "Dhizuku_v2.14.0.apk",
//              "url": "https://github.com/.../Dhizuku_v2.14.0.apk"}}
// App 端只信自己记录过的签名证书：下载后核对包名 + 证书指纹 + versionCode 递增，
// 任一不符就丢弃，所以这里不需要（也没有）sha256 字段，也不给 size。
//
// 取数据不用 api.github.com：未认证限流是每 IP 60 次/小时，Workers 共享出口经常整段打满，
// 之前那一版就是这么在线上返回空对象的。改成抓 release 页：
//   /releases/latest 的 302 Location 给 tag，/releases/expanded_assets/<tag> 给资产列表。
// 网页抓取不消耗 API 额度，解析失败就返回空，App 那边只会回落到内置包，不会装错东西。
// 结果缓存 30 分钟，免得每次点「检查更新」都去抓三个站点。
const REPOS = ["RikkaApps/Shizuku", "iamr0s/Dhizuku", "eynnzerr/TelemetryCleaner"];
const TTL = 1800;
const UA = "Mozilla/5.0 (compatible; DhizukuToolbox)";

async function latestAsset(repo) {
  try {
    const head = await fetch(`https://github.com/${repo}/releases/latest`, {
      redirect: "manual",
      headers: { "user-agent": UA },
      signal: AbortSignal.timeout(6000),
    });
    const loc = head.headers.get("location") || "";
    const m = /\/releases\/tag\/([^/?#]+)/.exec(loc);
    if (!m) return null;
    const rawTag = decodeURIComponent(m[1]);

    const page = await fetch(
      `https://github.com/${repo}/releases/expanded_assets/${encodeURIComponent(rawTag)}`,
      { headers: { "user-agent": UA }, signal: AbortSignal.timeout(6000) },
    );
    if (!page.ok) return null;
    const html = await page.text();

    const found = [];
    const re = /href="([^"]*\/releases\/download\/[^"]*?\/([^"\/]+\.apk))"/gi;
    let mm;
    while ((mm = re.exec(html)) !== null) {
      found.push({ name: mm[2], url: new URL(mm[1], "https://github.com").toString() });
    }
    // 有正式包就挑正式包：上游偶尔同时挂 testkey / debug 变体，签名不同，装了会冲突
    const apk = found.find((a) => !/testkey|debug/i.test(a.name)) || found[0];
    if (!apk) return null;

    const tag = rawTag.replace(/^v/i, "").trim();
    if (!tag) return null;
    return { tag, name: apk.name, path: `${repo}/${rawTag}/${apk.name}` };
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

  const origin = new URL(req.url).origin;
  const out = {};
  await Promise.all(REPOS.map(async (repo) => {
    const a = await latestAsset(repo);
    if (!a) return;
    // 首选走本站中转（Cloudflare 拉取后回给手机，国内比直连 github.com 稳）；
    // upstream 留给 App 兜底：中转不通时它自己直连 GitHub 再试一次。
    const seg = a.path.split("/");
    const owner = seg[0];
    const name = seg[1];
    const tagPath = seg.slice(2, seg.length - 1).map(encodeURIComponent).join("/");
    const fileName = encodeURIComponent(seg[seg.length - 1]);
    out[repo] = {
      tag: a.tag,
      name: a.name,
      url: `${origin}/components-dl/${owner}/${name}/${tagPath}/${fileName}`,
      upstream: `https://github.com/${owner}/${name}/releases/download/${tagPath}/${fileName}`,
    };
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
