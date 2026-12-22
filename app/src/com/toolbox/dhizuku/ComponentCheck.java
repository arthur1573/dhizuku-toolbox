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
 * <p>上游版本走 Cloudflare 分发的 components.json（Pages 静态文件 + R2 对象），
 * App 端不直连 GitHub；跟 assets 里打的版本比。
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

    /** {显示名, 内置版本, 上游仓库}；显示名走 Text.N，英文界面自动换名。 */
    /** 组件版本由站点上的 Pages Function 实时抓取，读它就不必连 GitHub。 */
    private static final String[] TAG_SOURCES = {
            "https://dhizuku-toolbox.pages.dev/components.json"
    };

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
                final JSONObject tags = fetchTags();
                for (String[] c : REMOTE) {
                    String tag = tags == null ? "" : tags.optString(c[2], "").trim();
                    if (tag.length() == 0) {
                        continue;
                    }
                    ok++;
                    if (UpdateManager.cmpVersion(tag, c[1]) > 0) {
                        if (items.length() > 0) items.append('\n');
                        items.append(c[0]).append('\t').append(c[1]).append('\t').append(tag);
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

    /** 读组件清单（{"仓库": "版本"}），失败返回 null。 */
    private static JSONObject fetchTags() {
        for (String u : TAG_SOURCES) {
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(u).openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                c.setRequestProperty("User-Agent", "DhizukuToolbox");
                c.setRequestProperty("Cache-Control", "no-cache");
                if (c.getResponseCode() != 200) continue;
                return new JSONObject(readAll(c.getInputStream()));
            } catch (Throwable t) {
                // 换下一条
            } finally {
                if (c != null) c.disconnect();
            }
        }
        return null;
    }

    private static String readAll(InputStream in) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        return new String(bo.toByteArray(), "UTF-8");
    }
}
