package com.toolbox.dhizuku;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Handler;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * 内置组件的版本检查：问一次上游最新 tag，跟 assets 里打的版本比，有更新就拼一行提示。
 *
 * <p>只查有公开仓库的三个组件；X Labs 幻实验室没有公开仓库，跳过。
 * 每 6 小时最多查一轮（三个请求，走未登录配额），结果写进 prefs，断网时沿用上次的结论。
 */
final class ComponentCheck {

    /** 结果回调，保证在主线程上；line 为空表示没有更新或查不到。 */
    interface Callback {
        void onResult(String line);
    }

    private static final long TTL = 6L * 3600L * 1000L;

    private static final String KEY_AT = "comp_check_at";
    private static final String KEY_LINE = "comp_check_line";

    /** {显示名, 内置版本, 上游仓库}；显示名走 Text.N，英文界面自动换名。 */
    private static final String[][] REMOTE = {
            {"Shizuku", "13.6.0", "RikkaApps/Shizuku"},
            {"Dhizuku", "2.13.1", "iamr0s/Dhizuku"},
            {"遥测组件清理", "1.6", "eynnzerr/TelemetryCleaner"}
    };

    private ComponentCheck() {
    }

    static void check(final Activity act, final Handler handler, final Callback cb) {
        final SharedPreferences sp = act.getSharedPreferences("prefs", Activity.MODE_PRIVATE);
        final String cached = sp.getString(KEY_LINE, "");
        final long at = sp.getLong(KEY_AT, 0L);
        if (System.currentTimeMillis() - at < TTL) {
            cb.onResult(cached);
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                StringBuilder sb = new StringBuilder();
                int ok = 0;
                for (String[] c : REMOTE) {
                    String tag = latestTag(c[2]);
                    if (tag == null) {
                        continue;
                    }
                    ok++;
                    if (UpdateManager.cmpVersion(tag, c[1]) > 0) {
                        if (sb.length() > 0) sb.append(Text.T("、", ", "));
                        sb.append(Text.N(c[0])).append(' ').append(c[1]).append(" → ").append(tag);
                    }
                }
                String line;
                if (ok == 0) {
                    // 一条都没问到（没网 / 被限流），沿用上次结论，别把提示清掉
                    line = cached;
                } else if (sb.length() == 0) {
                    line = "";
                } else {
                    line = Text.T("组件有新版本：", "Component updates: ") + sb
                            + Text.T("（上游已发布，可到各自项目页下载新版）", " (newer builds published upstream; get them from their project pages)");
                }
                if (ok > 0) {
                    sp.edit().putLong(KEY_AT, System.currentTimeMillis()).putString(KEY_LINE, line).apply();
                }
                final String result = line;
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        cb.onResult(result);
                    }
                });
            }
        }).start();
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
