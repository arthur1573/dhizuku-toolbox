package com.toolbox.dhizuku;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Handler;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * 内置组件的版本检查：问一次上游最新 tag，跟 assets 里打的版本比，有更新就拼一行提示。
 *
 * <p>Shizuku / Dhizuku / 遥测组件清理查 GitHub 的 releases/latest，X Labs 幻实验室没有公开仓库，
 * 改查作者资源站（AList）的目录列表，从文件名里取版本。
 * 每 6 小时最多查一轮，结果写进 prefs，断网时沿用上次的结论。
 */
final class ComponentCheck {

    /** 结果回调，保证在主线程上；line 为空表示没有更新或查不到。 */
    interface Callback {
        void onResult(String line);
    }

    private static final long TTL = 6L * 3600L * 1000L;

    private static final String KEY_AT = "comp_check_at";
    /** 缓存的是「组件名<tab>内置版本<tab>上游版本」这种中间数据，不是成句文案 ——
     *  切换语言时要用当时的语言重新拼一次。 */
    private static final String KEY_ITEMS = "comp_check_items";

    /** 幻实验室：没有公开仓库，只有作者的资源站，列目录取文件名里的版本。 */
    private static final String SHELLBOX_PATH = "/itos开发的app/幻·实验室";
    private static final java.util.regex.Pattern SHELLBOX_NAME =
            java.util.regex.Pattern.compile("幻[·.]?实验室[_vV\\- ]?([0-9]+(?:\\.[0-9]+)*)");

    /** {显示名, 内置版本, 上游仓库}；显示名走 Text.N，英文界面自动换名。 */
    private static final String[][] REMOTE = {
            {"Shizuku", "13.6.0", "RikkaApps/Shizuku"},
            {"Dhizuku", "2.13.1", "iamr0s/Dhizuku"},
            {"遥测组件清理", "1.7", "eynnzerr/TelemetryCleaner"}
    };

    private ComponentCheck() {
    }

    static void check(final Activity act, final Handler handler, final Callback cb) {
        final SharedPreferences sp = act.getSharedPreferences("prefs", Activity.MODE_PRIVATE);
        final String cachedItems = sp.getString(KEY_ITEMS, "");
        final long at = sp.getLong(KEY_AT, 0L);
        if (System.currentTimeMillis() - at < TTL) {
            cb.onResult(compose(cachedItems));
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                StringBuilder items = new StringBuilder();
                int ok = 0;
                for (String[] c : REMOTE) {
                    String tag = latestTag(c[2]);
                    if (tag == null) {
                        continue;
                    }
                    ok++;
                    if (UpdateManager.cmpVersion(tag, c[1]) > 0) {
                        if (items.length() > 0) items.append('\n');
                        items.append(c[0]).append('\t').append(c[1]).append('\t').append(tag);
                    }
                }
                String box = latestShellBox();
                if (box != null) {
                    ok++;
                    if (UpdateManager.cmpVersion(box, "5.0") > 0) {
                        if (items.length() > 0) items.append('\n');
                        items.append("X Labs 幻实验室").append('\t').append("5.0").append('\t').append(box);
                    }
                }
                // 一条都没问到（没网 / 被限流）时沿用上次结论，别把提示清掉
                final String finalItems = ok == 0 ? cachedItems : items.toString();
                if (ok > 0) {
                    sp.edit().putLong(KEY_AT, System.currentTimeMillis()).putString(KEY_ITEMS, finalItems).apply();
                }
                final String result = compose(finalItems);
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        cb.onResult(result);
                    }
                });
            }
        }).start();
    }

    /** 把中间数据拼成当前语言的一句话；没有条目返回空串。 */
    private static String compose(String items) {
        if (items == null || items.length() == 0) return "";
        StringBuilder sb = new StringBuilder();
        for (String row : items.split("\n")) {
            String[] p = row.split("\t");
            if (p.length < 3) continue;
            if (sb.length() > 0) sb.append(Text.T("、", ", "));
            sb.append(Text.N(p[0])).append(' ').append(p[1]).append(" → ").append(p[2]);
        }
        if (sb.length() == 0) return "";
        return Text.T("组件有新版本：", "Component updates: ") + sb
                + Text.T("（上游已发布，可到各自项目页下载新版）", " (newer builds published upstream; get them from their project pages)");
    }

    /**
     * 幻实验室的最新版本：向作者的资源站（AList）列一次目录，从 幻·实验室_5.0.apk
     * 这类文件名里取版本号，多个文件取最大的一版。站点不可用或命名变了返回 null。
     */
    private static String latestShellBox() {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL("https://down.itostar.com.cn/api/fs/list").openConnection();
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("User-Agent", "DhizukuToolbox");
            byte[] body = ("{\"path\":\"" + SHELLBOX_PATH
                    + "\",\"password\":\"\",\"page\":1,\"per_page\":100}").getBytes("UTF-8");
            OutputStream out = c.getOutputStream();
            out.write(body);
            out.flush();
            out.close();
            if (c.getResponseCode() != 200) return null;
            JSONObject data = new JSONObject(readAll(c.getInputStream())).optJSONObject("data");
            if (data == null) return null;
            org.json.JSONArray arr = data.optJSONArray("content");
            if (arr == null) return null;
            String best = null;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject f = arr.optJSONObject(i);
                if (f == null || f.optBoolean("is_dir")) continue;
                java.util.regex.Matcher m = SHELLBOX_NAME.matcher(f.optString("name", ""));
                if (!m.find()) continue;
                String v = m.group(1);
                if (best == null || UpdateManager.cmpVersion(v, best) > 0) best = v;
            }
            return best;
        } catch (Throwable t) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** 取上游最新 release 的版本号（去掉 v 前缀），失败返回 null。 */
    private static String latestTag(String repo) {
        // 先读 releases/latest 的跳转地址：不打 API、不吃 60 次/小时的配额
        String tag = tagViaRedirect(repo);
        if (tag != null) return tag;
        return tagViaApi(repo);
    }

    private static String tagViaRedirect(String repo) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL("https://github.com/" + repo + "/releases/latest").openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            c.setRequestProperty("User-Agent", "DhizukuToolbox");
            c.getResponseCode();
            String loc = c.getHeaderField("Location");
            if (loc == null) return null;
            int i = loc.lastIndexOf("/tag/");
            if (i < 0) return null;
            return stripV(loc.substring(i + 5).trim());
        } catch (Throwable t) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static String tagViaApi(String repo) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(
                    "https://api.github.com/repos/" + repo + "/releases/latest").openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            c.setRequestProperty("User-Agent", "DhizukuToolbox");
            c.setRequestProperty("Accept", "application/vnd.github+json");
            if (c.getResponseCode() != 200) {
                return null;
            }
            String tag = new JSONObject(readAll(c.getInputStream())).optString("tag_name", "").trim();
            if (tag.length() == 0) return null;
            return stripV(tag);
        } catch (Throwable t) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static String stripV(String tag) {
        if (tag.length() > 0 && (tag.charAt(0) == 'v' || tag.charAt(0) == 'V')) {
            return tag.substring(1);
        }
        return tag;
    }

    private static String readAll(InputStream in) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        return new String(bo.toByteArray(), "UTF-8");
    }
}
