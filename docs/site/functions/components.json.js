// /components.json：实时抓三个上游组件的 releases/latest 跳转，返回 {"仓库": "版本"}。
// 挂在 dhizuku-toolbox.pages.dev 上，App 端读它 —— 不去连 GitHub，也不依赖定时任务。
const REPOS = ["RikkaApps/Shizuku", "iamr0s/Dhizuku", "eynnzerr/TelemetryCleaner"];

async function latestTag(repo) {
  const r = await fetch(`https://github.com/${repo}/releases/latest`, { redirect: "manual" });
  const loc = r.headers.get("location") || "";
  const i = loc.lastIndexOf("/tag/");
  if (i < 0) return null;
  const tag = loc.slice(i + 5).trim();
  return tag.replace(/^v/i, "");
}

export async function onRequestGet(context) {
  const out = {};
  await Promise.all(REPOS.map(async (repo) => {
    try {
      const tag = await latestTag(repo);
      if (tag) out[repo] = tag;
    } catch (e) {
      // 单个仓库失败不影响其它两条
    }
  }));
  const fresh = new URL(context.request.url).searchParams.has("nocache");
  return new Response(JSON.stringify(out, null, 2) + "\n", {
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": fresh ? "no-store" : "public, max-age=1800, s-maxage=3600",
    },
  });
}
