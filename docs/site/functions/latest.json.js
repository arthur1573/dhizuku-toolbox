// /latest.json：应用内更新清单，实时读本仓库最新的 GitHub Release。
// 这样发版只管 push，不用再跑一次部署去上传清单。
//
// 不用 api.github.com：未认证限流每 IP 60 次/小时，Workers 共享出口经常整段打满
// （components-update.json 早期就是这么在线上返回空的）。改抓 release 页，不消耗 API 额度：
//   /releases/latest 的 302 Location 给 tag，/releases/expanded_assets/<tag> 给资产名，
//   /releases/tag/<tag> 的正文里由发版流程写好了 versionCode 与 APK SHA-256。
// 抓取失败就退回上一次成功的结果（stale），一次都没成功过才报错，App 会换 R2 那份清单。
const REPO = "arthur1573/dhizuku-toolbox";
const UA = "Mozilla/5.0 (compatible; DhizukuToolbox)";
const TTL = 600;          // 正常结果的边缘缓存
const STALE_TTL = 604800; // 兜底结果最多留 7 天
const R2_BASE = "https://pub-a307354ef46d491a977537361a335951.r2.dev/";
const R2_MANIFEST = "dhizuku-toolbox-latest.json";

// 顺手把清单和包镜像到 R2：发版后总要有东西去更新那份兜底清单，
// 而 GitHub 侧没有「公开仓库发版了」这个信号能给到私有仓库（跨仓库触发要 token）。
// 这个函数每次被请求时本来就在读最新 Release，天然知道发版结束，由它来写最省事。
// 写不进就算了，镜像是附加动作，不能影响清单本身返回。
async function mirror(bucket, manifest, upstream) {
  try {
    const apkKey = `dhizuku-toolbox-${manifest.version}.apk`;
    // 包名固定（版本名不随小版本变），所以只能靠 customMetadata 里的 sha256 判断内容换没换
    const head = await bucket.head(apkKey);
    const oldSha = head && head.customMetadata ? (head.customMetadata.sha256 || "") : "";
    if (oldSha !== manifest.sha256) {
      const r = await fetch(upstream, {
        redirect: "follow",
        headers: { "user-agent": UA },
        signal: AbortSignal.timeout(120000),
      });
      if (r.ok && r.body) {
        await bucket.put(apkKey, r.body, {
          httpMetadata: { contentType: "application/vnd.android.package-archive" },
          customMetadata: { sha256: manifest.sha256, versionCode: String(manifest.versionCode) },
        });
      }
    }
    // 清单：改成指向 R2 上那个包，这样这条线路不依赖 Pages 是否活着
    const wanted = JSON.stringify({ ...manifest, url: R2_BASE + apkKey }, null, 2) + "\n";
    const cur = await bucket.get(R2_MANIFEST);
    let curSha = "";
    if (cur) { try { curSha = (await cur.json()).sha256 || ""; } catch (e) { /* 旧清单坏了就直接覆盖 */ } }
    if (curSha !== manifest.sha256) {
      await bucket.put(R2_MANIFEST, wanted, {
        httpMetadata: { contentType: "application/json; charset=utf-8" },
      });
    }
  } catch (e) { /* 镜像失败不影响这次返回 */ }
}

async function readLatest() {
  const head = await fetch(`https://github.com/${REPO}/releases/latest`, {
    redirect: "manual",
    headers: { "user-agent": UA },
    signal: AbortSignal.timeout(6000),
  });
  const loc = head.headers.get("location") || "";
  const m = /\/releases\/tag\/([^/?#]+)/.exec(loc);
  if (!m) return null;
  const tag = decodeURIComponent(m[1]);

  // 资产名：发版时固定成 DhizukuToolbox-v<版本>.apk，每次覆盖
  const assets = await fetch(
    `https://github.com/${REPO}/releases/expanded_assets/${encodeURIComponent(tag)}`,
    { headers: { "user-agent": UA }, signal: AbortSignal.timeout(6000) },
  );
  if (!assets.ok) return null;
  const assetHtml = await assets.text();
  let file = "";
  let re = /href="[^"]*\/releases\/download\/[^"]*?\/([^"\/]+\.apk)"/gi;
  let mm;
  while ((mm = re.exec(assetHtml)) !== null) {
    // 只认正式包，testkey/debug 变体签名不同，装了会冲突
    if (!/testkey|debug/i.test(mm[1])) { file = mm[1]; break; }
    if (!file) file = mm[1];
  }
  if (!file) return null;

  // versionCode 与 sha256 只写在 Release 说明里，去 tag 页读渲染后的正文
  const page = await fetch(`https://github.com/${REPO}/releases/tag/${encodeURIComponent(tag)}`, {
    headers: { "user-agent": UA },
    signal: AbortSignal.timeout(8000),
  });
  if (!page.ok) return null;
  const html = await page.text();

  const vcMatch = /versionCode\s+(\d+)/.exec(html);
  if (!vcMatch) return null;
  const vc = parseInt(vcMatch[1], 10);
  if (!(vc > 0)) return null;

  // 说明里有两个 64 位十六进制（签名证书、APK），且 meta description 里那段是截断的正文，
  // 裸抓第一个 64 hex 会拿到 og:image 里的哈希。只认正文 <code> 里的那个。
  let sha = "";
  const shaMatch = /APK SHA-256[^<]*<code>([0-9a-f]{64})<\/code>/i.exec(html);
  if (shaMatch) sha = shaMatch[1].toLowerCase();
  if (!sha) return null;

  return { tag, versionCode: vc, file, sha256: sha };
}

async function contentLength(url) {
  try {
    const r = await fetch(url, {
      method: "HEAD",
      redirect: "follow",
      headers: { "user-agent": UA },
      signal: AbortSignal.timeout(5000),
    });
    const len = parseInt(r.headers.get("content-length") || "0", 10);
    return len > 0 ? len : 0;
  } catch (e) {
    return 0;
  }
}

export async function onRequestGet(context) {
  const origin = new URL(context.request.url).origin;
  const cache = caches.default;
  const key = new Request(`${origin}/latest.json`, { method: "GET" });
  const staleKey = new Request(`${origin}/latest.json?keep=1`, { method: "GET" });

  const hit = await cache.match(key);
  if (hit) return hit;

  let meta = null;
  try {
    meta = await readLatest();
  } catch (e) {
    meta = null;
  }

  if (!meta) {
    // 抓不到上游时优先给出上一次成功的清单，总比让用户看到「检查失败」好
    const stale = await cache.match(staleKey);
    if (stale) {
      const body = await stale.text();
      return new Response(body, {
        headers: { "content-type": "application/json; charset=utf-8", "cache-control": "public, max-age=60" },
      });
    }
    return new Response('{"error":"upstream unavailable"}\n', {
      status: 502,
      headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" },
    });
  }

  const version = meta.tag.replace(/^v/i, "");
  const upstream = `https://github.com/${REPO}/releases/latest/download/${encodeURIComponent(meta.file)}`;
  const size = await contentLength(upstream);
  const manifest = {
    version,
    versionCode: meta.versionCode,
    file: meta.file,
    // 走本站中转：Cloudflare 拉一次后按 URL 缓存，手机侧比直连 GitHub 稳
    url: `${origin}/apk/${encodeURIComponent(meta.file)}?v=${meta.versionCode}`,
    size,
    sha256: meta.sha256,
  };
  const body = JSON.stringify(manifest, null, 2) + "\n";

  const res = new Response(body, {
    headers: { "content-type": "application/json; charset=utf-8", "cache-control": `public, max-age=${TTL}` },
  });
  const keep = new Response(body, {
    headers: { "content-type": "application/json; charset=utf-8", "cache-control": `public, max-age=${STALE_TTL}` },
  });
  try {
    context.waitUntil(cache.put(key, res.clone()));
    context.waitUntil(cache.put(staleKey, keep));
  } catch (e) { /* 缓存写失败不影响这次返回 */ }

  // R2 镜像：没配 binding 就跳过（本地预览或未绑定 R2 的部署）
  const bucket = context.env && context.env.APK_R2;
  if (bucket) context.waitUntil(mirror(bucket, manifest, upstream));
  return res;
}
