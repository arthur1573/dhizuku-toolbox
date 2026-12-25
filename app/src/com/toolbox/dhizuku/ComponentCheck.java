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
