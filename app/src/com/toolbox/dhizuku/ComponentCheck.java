package com.toolbox.dhizuku;

import android.app.Activity;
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
 * <p>上游版本读站点上的 components.json（Pages Function 实时抓取），App 端不直连 GitHub。
 * 只在用户点「检查更新」时查，启动不联网、也不缓存结论。
 */
final class ComponentCheck {

    /** 结果回调，保证在主线程上；tags 是「上游仓库 → 最新版本」。 */
    interface Callback {
        void onResult(java.util.Map<String, String> tags, int state);
    }

    /** 三个组件都是最新。 */
    static final int ST_NONE = 0;
    /** 有组件更新，由调用方判断。 */
    static final int ST_UPDATE = 1;
    /** 清单只问到一部分。 */
    static final int ST_PART = 2;
    /** 清单拿不到，一条都没问出来。 */
    static final int ST_FAIL = 3;


    /** {显示名, 内置版本, 上游仓库}；显示名走 Text.N，英文界面自动换名。 */
    /** 组件版本由站点上的 Pages Function 实时抓取，读它就不必连 GitHub。 */
    private static final String[] TAG_SOURCES = {
            "https://dhizuku-toolbox.pages.dev/components.json"
    };

    private static final String[][] REMOTE = {
            {"Shizuku", "13.6.0", "RikkaApps/Shizuku"},
            {"Dhizuku", "2.13.1", "iamr0s/Dhizuku"},
            {"TelemetryCleaner", "1.7", "eynnzerr/TelemetryCleaner"}
    };

    /** 在线更新清单的地址（与 components.json 分开，见站点 Function 里的注释）。 */
    private static final String ASSET_SOURCE = "https://dhizuku-toolbox.pages.dev/components-update.json";

    /** 上游某个组件的可下载包：tag 是版本，name 是资产名（也当本地缓存文件名），url 是直链。 */
    static final class Asset {
        final String tag;
        final String name;
        /** 首选下载地址：站点代理（Cloudflare 中转）。 */
        final String url;
        /** 备用地址：GitHub 原始下载链接，代理不通时直连。没有就是 null。 */
        final String fallback;

        Asset(String tag, String name, String url, String fallback) {
            this.tag = tag;
            this.name = name;
            this.url = url;
            this.fallback = fallback;
        }
    }

    /** 下载清单回调，主线程；键是上游仓库（REMOTE[i][2]），拿不到就是空表。 */
    interface AssetCallback {
        void onAssets(java.util.Map<String, Asset> assets);
    }

    private ComponentCheck() {
    }

    /** 一共几个组件，调用方算漏了几个用。 */
    static int count() {
        return REMOTE.length;
    }

    /** 点一次查一次：读站点上的清单，把每个仓库的最新版交给调用方去比。 */
    static void check(final Activity act, final Handler handler, final Callback cb) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final JSONObject tags = fetchTags();
                final java.util.Map<String, String> out = new java.util.HashMap<String, String>();
                int hit = 0;
                for (String[] c : REMOTE) {
                    String tag = tags == null ? "" : tags.optString(c[2], "").trim();
                    if (tag.length() == 0) continue;
                    hit++;
                    out.put(c[2], tag);
                }
                final int state = hit == 0 ? ST_FAIL : (hit < REMOTE.length ? ST_PART : ST_NONE);
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        cb.onResult(out, state);
                    }
                });
            }
        }).start();
    }

    /** 拉在线更新的下载清单。失败回来空表，界面按「只能装内置包」处理。 */
    static void checkAssets(final Handler handler, final AssetCallback cb) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final java.util.Map<String, Asset> out = new java.util.HashMap<String, Asset>();
                JSONObject o = fetchJson(ASSET_SOURCE + "?t=" + System.currentTimeMillis());
                if (o != null) {
                    for (String[] c : REMOTE) {
                        JSONObject a = o.optJSONObject(c[2]);
                        if (a == null) continue;
                        String tag = a.optString("tag", "").trim();
                        String name = a.optString("name", "").trim();
                        String url = a.optString("url", "").trim();
                        if (tag.length() == 0 || name.length() == 0 || url.length() == 0) continue;
                        // 文件名要当本地缓存名用，ApkProvider 只认不含分隔符的名字
                        if (name.contains("/") || name.contains("..")) continue;
                        if (!url.startsWith("https://")) continue;
                        String up = a.optString("upstream", "").trim();
                        if (!up.startsWith("https://")) up = null;
                        out.put(c[2], new Asset(tag, name, url, up));
                    }
                }
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        cb.onAssets(out);
                    }
                });
            }
        }).start();
    }

    /** 读组件清单（{"仓库": "版本"}），失败返回 null。 */
    private static JSONObject fetchTags() {
        for (String u : TAG_SOURCES) {
            JSONObject o = fetchJson(u);
            if (o != null) return o;
        }
        return null;
    }

    /** 取一个 JSON 接口，失败返回 null（换线路由调用方决定）。 */
    private static JSONObject fetchJson(String u) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(u).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            c.setRequestProperty("User-Agent", "DhizukuToolbox");
            c.setRequestProperty("Cache-Control", "no-cache");
            if (c.getResponseCode() != 200) return null;
            return new JSONObject(readAll(c.getInputStream()));
        } catch (Throwable t) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static String readAll(InputStream in) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        return new String(bo.toByteArray(), "UTF-8");
    }
}
