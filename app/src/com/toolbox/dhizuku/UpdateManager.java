package com.toolbox.dhizuku;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Handler;
import android.widget.Button;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/**
 * 应用内更新：查最新版本（镜像清单 → GitHub API → Release 跳转）→ 下载校验 → 覆盖安装。
 *
 * <p>只认版本号和文件，不关心界面长什么样；文案的落点由构造时传入的按钮和文本框决定，
 * 「发现新版本」的确认弹窗交回 {@link Host}，避免把对话框逻辑也搬进来。
 */
final class UpdateManager {

    /** 宿主提供的两件事：弹确认框、判断当前语言下的结果文案。 */
    interface Host {
        void confirm(String title, String message, Runnable onOk);
    }

    private static final String UPDATE_REPO = "arthur1573/dhizuku-toolbox";

    /**
     * 更新清单的镜像地址（国内直连，不必先连 GitHub）。清单格式：
     * {"version":"3.5","url":"...apk","size":11429143,"sha256":"..."}
     */
    private static final String[] MIRROR_MANIFESTS = {
            "https://dhizuku-toolbox.pages.dev/latest.json",
            "https://pub-a307354ef46d491a977537361a335951.r2.dev/dhizuku-toolbox-latest.json"
    };

    private final Activity act;
    private final Handler handler;
    private final Button button;
    private final TextView view;
    private final Host host;

    /** 状态行三色：进行中灰、成功绿、失败红。 */
    private static final int C_IDLE = 0xFF8E929A;
    private static final int C_OK = 0xFF4CC38A;
    private static final int C_ERR = 0xFFFF6B6B;

    /** 哈希对不上：同一条线路返回的还是同一份缓存，重试没有意义，直接换下一条。 */
    private static final class ChecksumMismatch extends RuntimeException {
        ChecksumMismatch(String message) {
            super(message);
        }
    }

    private volatile boolean checking = false;
    private volatile boolean updating = false;

    UpdateManager(Activity act, Handler handler, Button button, TextView view, Host host) {
        this.act = act;
        this.handler = handler;
        this.button = button;
        this.view = view;
        this.host = host;
    }

    /** 写状态行并按结果着色：已是最新/已更新绿，失败红，其余灰。 */
    private void status(String text, int color) {
        if (view == null) return;
        view.setText(text);
        try {
            view.setTextColor(color);
        } catch (Throwable ignored) {
        }
    }

    /** 是否正在下载/安装自身更新，供外部避开重复触发。 */
    boolean isUpdating() {
        return updating;
    }

    /** 当前应用版本名，取不到返回 "?"。静态是因为建界面时就要显示，那时本类还没实例化。 */
    static String versionName(Activity act) {
        try {
            return act.getPackageManager().getPackageInfo(act.getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "?";
        }
    }

    /** 只比数字段，3.10 大于 3.9。 */
    static int installedVersionCode(Activity act) {
        try {
            return (int) act.getPackageManager().getPackageInfo(act.getPackageName(), 0).getLongVersionCode();
        } catch (Throwable t) {
            return 0;
        }
    }

    static int cmpVersion(String a, String b) {
        int[] x = versionNums(a);
        int[] y = versionNums(b);
        int n = Math.max(x.length, y.length);
        for (int i = 0; i < n; i++) {
            int p = i < x.length ? x[i] : 0;
            int q = i < y.length ? y[i] : 0;
            if (p != q) return p > q ? 1 : -1;
        }
        return 0;
    }

    private static int[] versionNums(String v) {
        java.util.List<Integer> out = new java.util.ArrayList<>();
        if (v != null) {
            StringBuilder cur = new StringBuilder();
            for (int i = 0; i < v.length(); i++) {
                char c = v.charAt(i);
                if (c >= '0' && c <= '9') {
                    cur.append(c);
                } else if (cur.length() > 0) {
                    out.add(Integer.parseInt(cur.toString()));
                    cur.setLength(0);
                }
            }
            if (cur.length() > 0) out.add(Integer.parseInt(cur.toString()));
        }
        int[] r = new int[out.size()];
        for (int i = 0; i < r.length; i++) r[i] = out.get(i);
        return r;
    }

    /** 「检查更新」按钮的全部流程。 */
    void check() {
        if (checking || updating) return;
        checking = true;
        button.setEnabled(false);
        button.setText(Text.T("检查中…", "Checking…"));
        status(Text.T("正在查询 GitHub 上的最新版本…", "Looking up the latest release…"), C_IDLE);
        new Thread(new Runnable() {
            @Override
            public void run() {
                final String[] rel = fetchLatest();
                // 版本号相同不等于同一个包：同一 tag 反复重建时 versionCode 未必跳得够快，
                // 所以顺手算一下自己这份 APK 的哈希，跟清单一比就能判断线上到底换没换文件
                String ownSha = "";
                if (rel != null) {
                    try {
                        ownSha = sha256Of(new File(act.getApplicationInfo().sourceDir));
                    } catch (Throwable ignored) {
                    }
                }
                final String selfSha = ownSha;
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        checking = false;
                        button.setEnabled(true);
                        button.setText(Text.T("检查更新", "Check for updates"));
                        if (rel == null) {
                            status(Text.T("检查失败：网络不通或 GitHub 访问不了，可到 Release 页手动下载。", "Check failed: no network, or GitHub and the mirrors are unreachable. You can download manually from the release page."), C_ERR);
                            return;
                        }
                        final String tag = rel[0];
                        final String url = rel[1];
                        String latest = tag.startsWith("v") ? tag.substring(1) : tag;
                        int latestVc = 0;
                        if (rel.length > 4 && rel[4] != null && rel[4].length() > 0) {
                            try {
                                latestVc = Integer.parseInt(rel[4].trim());
                            } catch (Throwable ignored) {
                            }
                        }
                        String latestSha = rel.length > 3 && rel[3] != null ? rel[3].trim() : "";
                        // 分支线固定为 3.9、只有 versionCode 递增，所以先比 versionCode，拿不到再退回到版本名比较
                        boolean newer = latestVc > 0
                                ? latestVc > installedVersionCode(act)
                                : cmpVersion(latest, versionName(act)) > 0;
                        // 版本号一样但线上文件不是手机上这一份（重建包），同样提示可覆盖安装
                        boolean rebuilt = !newer && latestSha.length() == 64 && selfSha.length() == 64
                                && !latestSha.equalsIgnoreCase(selfSha);
                        if (!newer && !rebuilt) {
                            status(Text.T("已是最新版本 v", "Already up to date, v") + versionName(act)
                                    + "（versionCode " + installedVersionCode(act)
                                    + Text.T("，与线上包一致", ", identical to the online build") + "）。", C_OK);
                            return;
                        }
                        host.confirm(Text.T(rebuilt ? "发现同一版本的新构建 " : "发现新版本 ", "New version ") + tag,
                                Text.T("当前 v", "Current v") + versionName(act) + "（versionCode " + installedVersionCode(act) + "）"
                                        + Text.T("，最新 ", ", latest ") + tag
                                        + (latestVc > 0 ? "（versionCode " + latestVc + "，" : "（") + rel[2] + Text.T("）。\n\n", ").\n\n")
                                        + Text.T("下载后在本应用内直接覆盖安装，不用去网页重新下载；设备所有者与应用数据都不受影响。", "It downloads and installs over this build inside the app; no trip back to the website, and device owner plus app data stay intact."),
                                new Runnable() {
                                    @Override
                                    public void run() {
                                        downloadUpdate(url, tag, rel[3]);
                                    }
                                });
                    }
                });
            }
        }).start();
    }

    /** 返回 {tag, 下载直链, 体积文本, sha256, versionCode}，失败返回 null。 */
    private String[] fetchLatest() {
        String[] viaMirror = fetchFromMirror();
        if (viaMirror != null) return viaMirror;
        String[] viaApi = fetchViaApi();
        if (viaApi != null) return viaApi;
        return fetchViaRedirect();
    }

    private String[] fetchViaApi() {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(
                    "https://api.github.com/repos/" + UPDATE_REPO + "/releases/latest").openConnection();
            c.setConnectTimeout(12000);
            c.setReadTimeout(15000);
            c.setRequestProperty("User-Agent", "DhizukuToolbox");
            c.setRequestProperty("Accept", "application/vnd.github+json");
            if (c.getResponseCode() != 200) return null;
            JSONObject o = new JSONObject(readAllText(c.getInputStream()));
            String tag = o.optString("tag_name", "");
            if (tag.length() == 0) return null;
            String url = null;
            long size = 0;
            JSONArray arr = o.optJSONArray("assets");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject a = arr.optJSONObject(i);
                    if (a == null) continue;
                    String u = a.optString("browser_download_url", "");
                    if (u.endsWith(".apk")) {
                        url = u;
                        size = a.optLong("size", 0);
                        break;
                    }
                }
            }
            if (url == null) url = assetUrl(tag);
            return new String[]{tag, url, size > 0 ? (size / 1048576) + " MB" : Text.T("未知大小", "Unknown size"), "", ""};
        } catch (Throwable t) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** 从镜像清单拿版本，成功返回 {tag, apk 地址, 体积文本, sha256, versionCode}。 */
    private String[] fetchFromMirror() {
        for (String manifest : MIRROR_MANIFESTS) {
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(manifest).openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                c.setRequestProperty("User-Agent", "DhizukuToolbox");
                c.setRequestProperty("Cache-Control", "no-cache");
                if (c.getResponseCode() != 200) continue;
                JSONObject o = new JSONObject(readAllText(c.getInputStream()));
                String ver = o.optString("version", "").trim();
                String url = o.optString("url", "").trim();
                if (ver.length() == 0 || url.length() == 0) continue;
                String tag = ver.startsWith("v") ? ver : "v" + ver;
                long size = o.optLong("size", 0);
                String sha = o.optString("sha256", "").trim();
                String vc = o.has("versionCode") ? String.valueOf(o.optInt("versionCode", 0)) : "";
                return new String[]{tag, url, size > 0 ? (size / 1048576) + " MB" : Text.T("未知大小", "Unknown size"), sha, vc};
            } catch (Throwable ignored) {
            } finally {
                if (c != null) c.disconnect();
            }
        }
        return null;
    }

    private static String sha256Of(File f) {
        FileInputStream in = null;
        try {
            in = new FileInputStream(f);
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest()) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Throwable t) {
            return "";
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) { }
        }
    }

    private String assetUrl(String tag) {
        return "https://github.com/" + UPDATE_REPO + "/releases/download/" + tag
                + "/DhizukuToolbox-" + tag + ".apk";
    }

    /** API 限流时兜底：读 releases/latest 的跳转地址拿 tag。 */
    private String[] fetchViaRedirect() {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(
                    "https://github.com/" + UPDATE_REPO + "/releases/latest").openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(12000);
            c.setReadTimeout(15000);
            c.setRequestProperty("User-Agent", "DhizukuToolbox");
            c.getResponseCode();
            String loc = c.getHeaderField("Location");
            if (loc == null) return null;
            int idx = loc.lastIndexOf("/tag/");
            if (idx < 0) return null;
            String tag = loc.substring(idx + 5).trim();
            if (tag.length() == 0) return null;
            return new String[]{tag, assetUrl(tag), Text.T("约 11 MB", "about 11 MB"), ""};
        } catch (Throwable t) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private void downloadUpdate(final String url, final String tag, final String expectSha) {
        updating = true;
        button.setEnabled(false);
        button.setText(Text.T("下载中 0%", "Downloading 0%"));
        status(Text.T("正在下载 ", "Downloading ") + tag + "…", C_IDLE);
        // 候选：先镜像给的地址，再试 GitHub Release，任何一条通就够
        final java.util.List<String> candidates = new java.util.ArrayList<>();
        if (url != null && url.length() > 0) candidates.add(url);
        String gh = assetUrl(tag);
        if (!candidates.contains(gh)) candidates.add(gh);
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    File dir = new File(act.getCacheDir(), "apk");
                    if (!dir.exists() && !dir.mkdirs()) throw new RuntimeException(Text.T("无法创建缓存目录", "Cannot create the cache folder"));
                    // 下载前先清掉上一轮留下的包，避免空间不够还傻等到一半才断
                    cleanOldApks(dir);
                    final File target = new File(dir, "DhizukuToolbox-" + tag + ".apk");
                    long usable = dir.getUsableSpace();
                    if (usable > 0 && usable < 40L * 1024L * 1024L) {
                        throw new RuntimeException(Text.T("剩余空间不足 40 MB，先清理一下再试", "Less than 40 MB free; free up some space and retry"));
                    }
                    String src = null;
                    Throwable lastErr = null;
                    for (String cand : candidates) {
                        for (int attempt = 0; attempt < 2; attempt++) {
                            try {
                                downloadTo(cand, target);
                                if (target.length() < 1024L * 1024L) {
                                    throw new RuntimeException(Text.T("下载内容过小，可能被网关拦截", "Downloaded file too small; maybe intercepted"));
                                }
                                if (expectSha != null && expectSha.length() == 64) {
                                    String got = sha256Of(target);
                                    if (!expectSha.equalsIgnoreCase(got)) {
                                        target.delete();
                                        throw new ChecksumMismatch(Text.T("校验不通过，文件可能被损坏或被替换", "Checksum mismatch: the file is corrupt or was replaced"));
                                    }
                                }
                                src = cand;
                                break;
                            } catch (ChecksumMismatch cse) {
                                // 这条线路给的是错的包（缓存没刷新），重试同一地址还是错的，换线路
                                lastErr = cse;
                                deleteQuietly(target);
                                break;
                            } catch (Throwable ignored) {
                                // 同一条线路再试一次，仍然失败就换下一条
                                lastErr = ignored;
                                deleteQuietly(target);
                            }
                        }
                        if (src != null) break;
                    }
                    if (src == null) {
                        throw lastErr != null ? lastErr
                                : new RuntimeException(Text.T("所有下载线路都不通", "Every download mirror failed"));
                    }
                    installUpdate(target);
                    return;
                } catch (final Throwable t) {
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            updating = false;
                            button.setEnabled(true);
                            button.setText(Text.T("检查更新", "Check for updates"));
                            String cls = t instanceof ChecksumMismatch ? "" : t.getClass().getSimpleName();
                            String msg = t.getMessage() == null ? "" : t.getMessage();
                            status(Text.T("下载失败：", "Download failed: ")
                                    + (cls.length() == 0 ? msg : cls + (msg.length() == 0 ? "" : "（" + msg + "）"))
                                    + Text.T("，可重试，或到 dhizuku-toolbox.pages.dev 手动下载。", ". Retry, or download manually from dhizuku-toolbox.pages.dev."), C_ERR);
                        }
                    });
                }
            }
        }).start();
    }

    /** 单条线路下载到目标文件，失败抛异常。 */
    private void downloadTo(String url, File target) throws Exception {
        HttpURLConnection c = null;
        InputStream in = null;
        OutputStream out = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setInstanceFollowRedirects(true);
            c.setConnectTimeout(12000);
            c.setReadTimeout(30000);
            c.setRequestProperty("User-Agent", "DhizukuToolbox");
            int code = c.getResponseCode();
            if (code / 100 != 2 && code / 100 != 3) throw new RuntimeException("HTTP " + code);
            long total = c.getContentLength();
            in = c.getInputStream();
            out = new FileOutputStream(target);
            byte[] buf = new byte[65536];
            long done = 0;
            int lastPct = -1;
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                done += n;
                if (total > 0) {
                    final int pct = (int) (done * 100 / total);
                    if (pct != lastPct && pct % 2 == 0) {
                        lastPct = pct;
                        handler.post(new Runnable() {
                            @Override
                            public void run() {
                                button.setText(Text.T("下载中 ", "Downloading ") + pct + "%");
                            }
                        });
                    }
                }
            }
            out.flush();
            // 服务器报了长度就必须收满，否则这次下载作废，交给重试
            if (total > 0 && done != total) {
                throw new RuntimeException("short read " + done + "/" + total);
            }
        } finally {
            try { if (out != null) out.close(); } catch (Throwable ignored) { }
            try { if (in != null) in.close(); } catch (Throwable ignored) { }
            if (c != null) c.disconnect();
        }
    }

    /** 清掉缓存目录里上一轮下载的包，只保留当前进程要用的那份。 */
    private void cleanOldApks(File dir) {
        try {
            File[] list = dir.listFiles();
            if (list == null) return;
            for (File f : list) {
                if (f.isFile() && f.getName().endsWith(".apk")) f.delete();
            }
        } catch (Throwable ignored) {
        }
    }

    private static void deleteQuietly(File f) {
        try { if (f != null) f.delete(); } catch (Throwable ignored) { }
    }

    private void installUpdate(final File apk) {
        handler.post(new Runnable() {
            @Override
            public void run() {
                button.setText(Text.T("安装中…", "Installing…"));
                status(Text.T("下载完成，正在拉起系统安装界面…", "Download complete, opening the system installer…"), C_IDLE);
            }
        });
        // 没有「安装未知应用」权限时会话一定失败，提前把人引到设置页，别白等
        if (!act.getPackageManager().canRequestPackageInstalls()) {
            updating = false;
            handler.post(new Runnable() {
                @Override
                public void run() {
                    button.setEnabled(true);
                    button.setText(Text.T("检查更新", "Check for updates"));
                    status(Text.T("新版本已下载好，但本应用还没有「安装未知应用」权限：请在设置里打开后，再点一次「检查更新」。",
                            "The new build is downloaded, but this app may not install packages. Allow it in Settings, then tap Check for updates again."), C_ERR);
                }
            });
            try {
                act.startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + act.getPackageName()))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Throwable ignored) {
            }
            return;
        }
        PackageInstaller.Session session = null;
        InputStream in = null;
        OutputStream out = null;
        try {
            PackageInstaller installer = act.getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams params =
                    new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            params.setAppPackageName(act.getPackageName());
            int sessionId = installer.createSession(params);
            session = installer.openSession(sessionId);
            in = new FileInputStream(apk);
            out = session.openWrite("base.apk", 0, -1);
            byte[] buffer = new byte[65536];
            int read;
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
            }
            out.flush();
            session.fsync(out);
            out.close();
            out = null;
            in.close();
            in = null;
            Intent resultIntent = new Intent(act, InstallReceiver.class);
            resultIntent.setAction("com.toolbox.dhizuku.UPDATE_RESULT");
            PendingIntent pending = PendingIntent.getBroadcast(
                    act, sessionId, resultIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
            session.commit(pending.getIntentSender());
            session.close();
            session = null;
        } catch (Throwable t) {
            // 会话不可用时退回系统安装器，包已经在 cacheDir/apk 下，ApkProvider 读得到
            try {
                Uri uri = Uri.parse("content://" + ApkProvider.AUTHORITY + "/" + apk.getName());
                Intent intent = new Intent(Intent.ACTION_VIEW);
                intent.setDataAndType(uri, "application/vnd.android.package-archive");
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                act.startActivity(intent);
                return;
            } catch (Throwable ignored) {
            }
            updating = false;
            button.setEnabled(true);
            button.setText(Text.T("检查更新", "Check for updates"));
            status(Text.T("安装失败：", "Install failed: ") + t.getClass().getSimpleName(), C_ERR);
        } finally {
            try { if (out != null) out.close(); } catch (Throwable ignored) { }
            try { if (in != null) in.close(); } catch (Throwable ignored) { }
            try { if (session != null) session.close(); } catch (Throwable ignored) { }
        }
    }

    /**
     * 处理安装结果广播。只有本类在更新自己时才认领，返回 true 表示已处理。
     * 调用方需保证在主线程上。
     */
    boolean handleInstallStatus(int status) {
        if (!updating) return false;
        if (status == InstallReceiver.STATUS_NEED_USER_ACTION) {
            status(Text.T("系统安装界面已拉起，点「安装」即可覆盖当前版本。", "The system installer is open; tap Install to update over this version."), C_IDLE);
            return true;
        }
        if (status == PackageInstaller.STATUS_SUCCESS) {
            status(Text.T("已更新，重启本应用后生效。", "Updated. Restart this app to apply."), C_OK);
            button.setText(Text.T("检查更新", "Check for updates"));
            button.setEnabled(true);
            updating = false;
            return true;
        }
        updating = false;
        button.setText(Text.T("检查更新", "Check for updates"));
        button.setEnabled(true);
        status(Text.T("更新未完成：", "Update not finished: ") + Installer.statusText(status) + Text.T("，可再点一次「检查更新」。", ". Tap Check for updates again."), C_ERR);
        return true;
    }

    private static String readAllText(InputStream in) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        return new String(bo.toByteArray(), "UTF-8");
    }
}
