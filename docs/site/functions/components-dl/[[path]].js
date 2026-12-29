// /components-dl/<owner>/<repo>/<tag>/<file>.apk：组件包的中转下载。
// App 不再直连 github.com：国内容易慢或直接断。走这里由 Cloudflare 拉取再流式回给手机，
// 首次拉回后按 URL 缓存 24 小时，后面的人不必再回源。
//
// 只放行三个白名单仓库，且文件名必须以 .apk 结尾、不含分隔符，避免变成任意 URL 代理。
const ALLOW = ["RikkaApps/Shizuku", "iamr0s/Dhizuku", "eynnzerr/TelemetryCleaner"];
const UA = "Mozilla/5.0 (compatible; DhizukuToolbox)";
const TTL = 86400;

export async function onRequestGet(context) {
  const u = new URL(context.request.url);
  const rest = u.pathname.replace(/^\/components-dl\//, "");
  const m = /^([^/]+)\/([^/]+)\/([^/]+)\/([^/]+)$/.exec(rest);
  if (!m) return new Response("bad path\n", { status: 400 });

  const repo = `${m[1]}/${m[2]}`;
  let tag, file;
  try {
    tag = decodeURIComponent(m[3]);
    file = decodeURIComponent(m[4]);
  } catch (e) {
    return new Response("bad encoding\n", { status: 400 });
  }
  if (!ALLOW.includes(repo)) return new Response("not allowed\n", { status: 403 });
  if (!/\.apk$/i.test(file) || file.indexOf("..") >= 0 || file.indexOf("/") >= 0) {
    return new Response("not allowed\n", { status: 403 });
  }

  const target = `https://github.com/${repo}/releases/download/${encodeURIComponent(tag)}/${encodeURIComponent(file)}`;
  const cache = caches.default;
  const key = new Request(target, { method: "GET" });

  const hit = await cache.match(key);
  if (hit) return hit;

  let r;
  try {
    r = await fetch(target, {
      redirect: "follow",
      headers: { "user-agent": UA },
      signal: AbortSignal.timeout(120000),
    });
  } catch (e) {
    return new Response("upstream error\n", { status: 502 });
  }
  if (!r.ok || !r.body) return new Response(`upstream ${r.status}\n`, { status: 502 });

  const headers = new Headers();
  headers.set("content-type", "application/vnd.android.package-archive");
  headers.set("cache-control", `public, max-age=${TTL}`);
  const len = r.headers.get("content-length");
  if (len) headers.set("content-length", len);

  const res = new Response(r.body, { status: 200, headers });
  try {
    context.waitUntil(cache.put(key, res.clone()));
  } catch (e) { /* 缓存写失败不影响这次下载 */ }
  return res;
}
