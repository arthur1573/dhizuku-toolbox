// /apk/<文件名>.apk：把本仓库最新 Release 里的包从边缘中转给手机。
// 和 /components-dl/ 一个思路：App 不必直连 github.com，国内更稳；
// 首次拉回后按完整 URL（含 ?v=<versionCode>）缓存，发新版自然换 key，不会吃到旧包。
//
// 只服务于自己仓库的 Release：文件名必须是单段 .apk，不接受任意 URL。
// 用 releases/latest/download/<file> 而不是拼 tag：后者要求文件名与 tag 对得上，
// 前者总是指向最新 Release 的同名资产。
const REPO = "arthur1573/dhizuku-toolbox";
const UA = "Mozilla/5.0 (compatible; DhizukuToolbox)";
const TTL = 86400;

export async function onRequestGet(context) {
  const u = new URL(context.request.url);
  let file;
  try {
    file = decodeURIComponent(u.pathname.replace(/^\/apk\//, ""));
  } catch (e) {
    return new Response("bad encoding\n", { status: 400 });
  }
  // 单段文件名，不含分隔符、不以点开头，防止退化成任意路径拼接
  if (!/^[A-Za-z0-9][A-Za-z0-9._-]*\.apk$/i.test(file)) {
    return new Response("not allowed\n", { status: 403 });
  }

  const target = `https://github.com/${REPO}/releases/latest/download/${encodeURIComponent(file)}`;
  const cache = caches.default;
  // 把 ?v= 一起纳入缓存 key：清单换了版本号就是新 key，旧的包不会再被返回
  const key = new Request(target + (u.search || ""), { method: "GET" });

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
  // App 下载后会核对清单里的 sha256，这里不额外计算

  const res = new Response(r.body, { status: 200, headers });
  try {
    context.waitUntil(cache.put(key, res.clone()));
  } catch (e) { /* 缓存写失败不影响这次下载 */ }
  return res;
}
