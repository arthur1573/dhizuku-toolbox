package com.toolbox.dhizuku;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.graphics.Color;
import android.net.Uri;
import android.os.Handler;
import android.provider.Settings;
import android.widget.Button;
import android.widget.TextView;

import java.io.InputStream;
import java.io.OutputStream;

/**
 * 三个内置组件的安装流程：PackageInstaller 会话逐个拉起，轮询包状态，装完自动进下一个。
 *
 * <p>失败退路有两条，顺序固定：会话被拒 → 立刻切系统安装器；25 秒没等到确认界面 →
 * 同样切系统安装器（同一个包，ApkProvider 提供 content:// 地址）。
 * 组件清单由宿主传入，本类只管推进；「装了没、要不要升级」由宿主判断。
 */
final class Installer {

    /** 宿主需要回答三件事：某个包装了没、内置包里是不是更新、刷新三行状态。 */
    interface Host {
        boolean isInstalled(String pkg);

        /** 已装版本低于内置包的 versionCode（需要覆盖升级）。未安装返回 false。 */
        boolean needsUpgrade(int index);

        /** 内置包要求的 Android 版本高于本机。 */
        boolean unsupported(int index);

        /** 内置包的签名证书是否与记录一致，不一致就不装。 */
        boolean signatureOk(int index);

        /** 内置包不需要升级，但上游有可下载的新版。 */
        boolean needsOnlineUpdate(int index);

        /** 让宿主去下载上游新版，下好后再回调 {@link #installFromFile}。 */
        void startOnlineInstall(int index);

        void refreshInstalled();
    }

    private final Activity act;
    private final Handler handler;
    private final String[][] apps;
    private final TextView[] statusViews;
    private final Button installButton;
    private final TextView installHint;
    private final Host host;

    /** 本次安装的来源：null 表示 assets 里的内置包，否则是宿主下载并校验过的文件。 */
    private java.io.File sourceFile;
    private String sourceName;

    private volatile boolean busy = false;
    private volatile boolean fallbackTried = false;
    private volatile long busySince = 0L;
    private int currentIndex = -1;

    Installer(Activity act, Handler handler, String[][] apps, TextView[] statusViews,
              Button installButton, TextView installHint, Host host) {
        this.act = act;
        this.handler = handler;
        this.apps = apps;
        this.statusViews = statusViews;
        this.installButton = installButton;
        this.installHint = installHint;
        this.host = host;
    }

    boolean isBusy() {
        return busy;
    }

    boolean canInstall() {
        return act.getPackageManager().canRequestPackageInstalls();
    }

    /** 「安装全部」：从第一个未装的组件开始。 */
    void startAll() {
        if (busy) {
            return;
        }
        if (!canInstall()) {
            installHint.setText(Text.T("请在本页打开「允许安装未知应用」，返回后会自动继续。",
                    "Enable install-unknown-apps for this app on this screen; it continues automatically when you come back."));
            try {
                act.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + act.getPackageName())));
            } catch (Throwable t) {
                act.startActivity(new Intent(Settings.ACTION_SECURITY_SETTINGS));
            }
            return;
        }
        int next = -1;
        for (int i = 0; i < apps.length; i++) {
            if (host.unsupported(i)) continue;
            if (!host.isInstalled(apps[i][1]) || host.needsUpgrade(i) || host.needsOnlineUpdate(i)) {
                next = i;
                break;
            }
        }
        if (next == -1) {
            installHint.setText(Text.T("内置的组件都已装上且是最新，可以点下面的「激活」。",
                    "Every bundled component is installed and up to date; you can activate below."));
            return;
        }
        dispatch(next);
    }

    /** 统一入口：内置包能升就装内置包（离线、快），否则上游有新版就交给宿主下载。 */
    void dispatch(final int index) {
        if (index < 0 || index >= apps.length) return;
        boolean bundledNeeded = !host.isInstalled(apps[index][1]) || host.needsUpgrade(index);
        if (!bundledNeeded && host.needsOnlineUpdate(index)) {
            host.startOnlineInstall(index);
            return;
        }
        installAt(index);
    }

    void installAt(final int index) {
        sourceFile = null;
        sourceName = index >= 0 && index < apps.length ? apps[index][2] : null;
        if (index < 0 || index >= apps.length || statusViews == null || index >= statusViews.length) {
            // 索引越界只可能是调用方写错，宁可什么都不做，也不让界面崩
            return;
        }
        if (host.unsupported(index)) {
            statusViews[index].setText(Text.T("本机不支持", "Not supported"));
            statusViews[index].setTextColor(Color.parseColor("#767B84"));
            advanceFrom(index);
            return;
        }
        if (host.isInstalled(apps[index][1]) && !host.needsUpgrade(index)) {
            // 内置包没得升，但上游有新版：交给宿主下载后再装
            if (host.needsOnlineUpdate(index)) {
                host.startOnlineInstall(index);
                return;
            }
            advanceFrom(index);
            return;
        }
        if (!host.signatureOk(index)) {
            statusViews[index].setText(Text.T("校验失败", "Check failed"));
            statusViews[index].setTextColor(Color.parseColor("#E05B5B"));
            installHint.setText(Text.N(apps[index][0]) + Text.T(
                    " 的内置安装包签名与记录不一致，已停止安装：请重新下载本应用，不要用被改动过的版本。",
                    "'s bundled APK does not match its recorded signature; install stopped. Re-download this app instead of using a modified copy."));
            return;
        }
        if (!canInstall()) {
            installHint.setText(Text.T("请先允许安装未知应用，返回后会自动继续。",
                    "Allow installing unknown apps first; it continues automatically when you come back."));
            try {
                act.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + act.getPackageName())));
            } catch (Throwable t2) {
                act.startActivity(new Intent(Settings.ACTION_SECURITY_SETTINGS));
            }
            return;
        }
        if (!assetReady(index)) {
            statusViews[index].setText(Text.T("内置包缺失", "Bundled APK missing"));
            statusViews[index].setTextColor(Color.parseColor("#E05B5B"));
            installHint.setText(Text.T("内置的 ", "The bundled ") + Text.N(apps[index][0]) + Text.T(
                    " 安装包为空或读不出来，已跳过：请重新下载本应用。",
                    " APK is empty or unreadable, skipped. Re-download this app."));
            return;
        }
        beginSession(index);
    }

    /** 在线更新：源换成宿主下载并校验过的文件，回退通道也用同一个文件名。 */
    void installFromFile(final java.io.File file, final int index) {
        if (index < 0 || index >= apps.length || statusViews == null || index >= statusViews.length) {
            return;
        }
        if (file == null || !file.isFile() || file.length() == 0) {
            installHint.setText(Text.T("下载的安装包读不出来，改用内置包。",
                    "The downloaded APK is unreadable; using the bundled one."));
            installAt(index);
            return;
        }
        if (host.unsupported(index)) {
            statusViews[index].setText(Text.T("本机不支持", "Not supported"));
            statusViews[index].setTextColor(Color.parseColor("#767B84"));
            advanceFrom(index);
            return;
        }
        if (!canInstall()) {
            installHint.setText(Text.T("请先允许安装未知应用，返回后会自动继续。",
                    "Allow installing unknown apps first; it continues automatically when you come back."));
            try {
                act.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + act.getPackageName())));
            } catch (Throwable t) {
                act.startActivity(new Intent(Settings.ACTION_SECURITY_SETTINGS));
            }
            return;
        }
        sourceFile = file;
        sourceName = file.getName();
        beginSession(index);
    }

    private void beginSession(final int index) {
        busy = true;
        busySince = System.currentTimeMillis();
        fallbackTried = false;
        currentIndex = index;
        installButton.setEnabled(false);
        installButton.setText(Text.T("安装中…", "Installing…"));
        statusViews[index].setText(Text.T("安装中", "Installing"));
        statusViews[index].setTextColor(Color.parseColor("#F2B33D"));
        installHint.setText(Text.T("正在拉起系统安装界面：", "Opening the system installer: ") + Text.N(apps[index][0]) + Text.T("，点「安装」后自动进下一个。", ". Tap Install and it moves on to the next one."));

        InputStream in = null;
        OutputStream out = null;
        PackageInstaller.Session session = null;
        try {
            PackageInstaller pi = act.getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams params =
                    new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            params.setAppPackageName(apps[index][1]);
            int sessionId = pi.createSession(params);
            session = pi.openSession(sessionId);

            long expect = sourceFile == null ? assetSize(index) : sourceFile.length();
            in = sourceFile == null
                    ? act.getAssets().open(apps[index][2])
                    : new java.io.FileInputStream(sourceFile);
            out = session.openWrite("base.apk", 0, -1);
            byte[] buffer = new byte[65536];
            int read;
            long written = 0;
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
                written += read;
            }
            out.flush();
            // 必须 fsync，否则系统可能读到还没落盘的半截文件，判定为无效（结果码 4）
            session.fsync(out);
            if (expect > 0 && written != expect) {
                throw new java.io.IOException(Text.T("写入不完整 ", "incomplete write ")
                        + written + "/" + expect);
            }
            out.close();
            out = null;
            in.close();
            in = null;

            Intent resultIntent = new Intent(act, InstallReceiver.class);
            resultIntent.setAction("com.toolbox.dhizuku.INSTALL_RESULT");
            PendingIntent pending = PendingIntent.getBroadcast(
                    act, sessionId, resultIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
            session.commit(pending.getIntentSender());
            session.close();
            session = null;

            pollInstalled(index, System.currentTimeMillis());
        } catch (Throwable t) {
            statusViews[index].setText(Text.T("改用系统安装器", "System installer"));
            statusViews[index].setTextColor(Color.parseColor("#F2B33D"));
            installHint.setText(Text.T("安装会话不可用（", "Install session unavailable (") + t.getClass().getSimpleName()
                    + Text.T("），改用系统安装器打开同一个包。", "); opening the same package with the system installer."));
            fallbackInstall(index);
        } finally {
            closeQuietly(in);
            closeQuietly(out);
            try { if (session != null) session.close(); } catch (Throwable ignored) { }
        }
    }

    /** 内置包在 assets 里的大小；读不到返回 -1。 */
    private long assetSize(int index) {
        android.content.res.AssetFileDescriptor fd = null;
        try {
            fd = act.getAssets().openFd(apps[index][2]);
            return fd.getLength();
        } catch (Throwable t) {
            return -1L;
        } finally {
            try { if (fd != null) fd.close(); } catch (Throwable ignored) { }
        }
    }

    /** assets 里的包是否存在且有内容，缺包时不要建安装会话。 */
    private boolean assetReady(int index) {
        long size = assetSize(index);
        if (size > 0) return true;
        // openFd 对压缩条目会失败，退回按流读，能读到至少一个字节就算有
        InputStream in = null;
        try {
            in = act.getAssets().open(apps[index][2]);
            int first = in.read();
            return first >= 0;
        } catch (Throwable t) {
            return false;
        } finally {
            closeQuietly(in);
        }
    }

    private static void closeQuietly(java.io.Closeable c) {
        if (c == null) return;
        try { c.close(); } catch (Throwable ignored) { }
    }

    /** 备用通道：把 assets 里的包交给系统安装器，绕开会话被拒的情况。 */
    void fallbackInstall(final int index) {
        busy = true;
        busySince = System.currentTimeMillis();
        currentIndex = index;
        installButton.setEnabled(false);
        installButton.setText(Text.T("安装中…", "Installing…"));
        try {
            String name = sourceName == null ? apps[index][2] : sourceName;
            Uri uri = Uri.parse("content://" + ApkProvider.AUTHORITY + "/" + name);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            act.startActivity(intent);
            installHint.setText(Text.T("已交给系统安装器：", "Handed to the system installer: ") + Text.N(apps[index][0]) + Text.T("，装完返回本页会自动继续。", ". Come back here after installing and it continues."));
        } catch (Throwable t) {
            busy = false;
            installButton.setEnabled(true);
            installButton.setText(Text.T("安装全部", "Install all"));
            statusViews[index].setText(Text.T("失败", "Failed"));
            statusViews[index].setTextColor(Color.parseColor("#E05B5B"));
            installHint.setText(Text.T("两种安装方式都没打开：", "Neither install path opened: ") + t);
            return;
        }
        pollInstalled(index, System.currentTimeMillis());
    }

    static String statusText(int code) {
        switch (code) {
            case 1:
                return Text.T("通用失败", "Generic failure");
            case 2:
                return Text.T("被系统拦截", "Blocked by the system");
            case 3:
                return Text.T("已取消", "Cancelled");
            case 4:
                return Text.T("安装包无效或解析失败", "Invalid or unparsable package");
            case 5:
                return Text.T("与已装版本冲突（签名不同）", "Conflicts with the installed version (different signature)");
            case 6:
                return Text.T("存储空间不足", "Not enough storage");
            case 7:
                return Text.T("与系统不兼容", "Incompatible with this system");
            case 8:
                return Text.T("超时", "Timed out");
            default:
                return Text.T("结果码 ", "code ") + code;
        }
    }

    private void pollInstalled(final int index, final long startAt) {
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                try {
                    pollOnce(index, startAt);
                } catch (Throwable t) {
                    // 轮询里的任何意外都不能把界面卡在「安装中」
                    finishWithError(index, t);
                }
            }

            private void pollOnce(int index, long startAt) {
                // 升级场景下「已装旧版」也为真，必须等版本号真的变新才算装完
                if (host.isInstalled(apps[index][1]) && !host.needsUpgrade(index)) {
                    host.refreshInstalled();
                    busy = false;
                    installButton.setEnabled(true);
                    installButton.setText(Text.T("安装全部", "Install all"));
                    advanceFrom(index);
                    return;
                }
                if (System.currentTimeMillis() - startAt > 150000L) {
                    statusViews[index].setText(Text.T("未完成", "Not finished"));
                    statusViews[index].setTextColor(Color.parseColor("#8E929A"));
                    busy = false;
                    installButton.setEnabled(true);
                    installButton.setText(Text.T("继续安装", "Resume install"));
                    installHint.setText(Text.N(apps[index][0]) + Text.T(" 没装完，可再点一次继续。", " did not finish; tap once more to continue."));
                    return;
                }
                // 25 秒还看不到安装界面，说明系统把确认界面拦了，直接切系统安装器
                if (!fallbackTried && System.currentTimeMillis() - startAt > 25000L) {
                    fallbackTried = true;
                    installHint.setText(Text.T("没等到安装界面，改用系统安装器打开同一个包。", "The installer never appeared; opening the same package with the system installer."));
                    fallbackInstall(index);
                    return;
                }
                handler.postDelayed(this, 700);
            }
        }, 900);
    }

    /** 轮询过程中抛异常时的收尾：恢复按钮、给一行可读的原因，不留下死状态。 */
    private void finishWithError(int index, Throwable t) {
        busy = false;
        installButton.setEnabled(true);
        installButton.setText(Text.T("继续安装", "Resume install"));
        if (index >= 0 && index < statusViews.length) {
            statusViews[index].setText(Text.T("未完成", "Not finished"));
            statusViews[index].setTextColor(Color.parseColor("#8E929A"));
        }
        installHint.setText(Text.T("安装过程中出现异常（", "Something went wrong during install (")
                + t.getClass().getSimpleName() + Text.T("），可再点一次继续。", "). Tap once more to continue."));
    }

    /**
     * 回到前台时对账：安装过程中本应用可能被系统杀掉（vivo 后台管理很激进），
     * 广播就丢了，界面会一直停在「安装中」。这里按真实的包状态收尾，不依赖广播。
     */
    void reconcile() {
        if (!busy || currentIndex < 0) return;
        if (System.currentTimeMillis() - busySince < 15000L) return; // 刚发起，交给轮询
        int i = currentIndex;
        if (host.isInstalled(apps[i][1]) && !host.needsUpgrade(i)) {
            host.refreshInstalled();
            busy = false;
            installButton.setEnabled(true);
            installButton.setText(Text.T("安装全部", "Install all"));
            installHint.setText(Text.N(apps[i][0]) + Text.T(" 已装好，继续下一个。", " is installed; moving on."));
            advanceFrom(i);
            return;
        }
        busy = false;
        installButton.setEnabled(true);
        installButton.setText(Text.T("继续安装", "Resume install"));
        statusViews[i].setText(Text.T("未完成", "Not finished"));
        statusViews[i].setTextColor(Color.parseColor("#8E929A"));
        installHint.setText(Text.N(apps[i][0]) + Text.T(
                " 没有装完：可能被系统拦下，或本应用在安装过程中被结束。点「继续安装」再试一次。",
                " did not finish: the system may have blocked it, or this app was killed mid-install. Tap Resume install to retry."));
    }

    private void advanceFrom(int index) {
        for (int i = index + 1; i < apps.length; i++) {
            if (!host.isInstalled(apps[i][1]) || host.needsUpgrade(i)) {
                final int next = i;
                handler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        dispatch(next);
                    }
                }, 600);
                return;
            }
        }
        host.refreshInstalled();
        installButton.setEnabled(true);
        installButton.setText(Text.T("安装全部", "Install all"));
        installHint.setText(Text.T("可装的组件都已是最新，可以点下面的「激活」。", "Every installable component is up to date; you can activate below."));
    }

    /**
     * 处理安装结果广播里「装组件」那一支（自身更新由 {@link UpdateManager} 认领在先）。
     * 调用方需保证在主线程上。
     */
    void handleInstallStatus(int status) {
        if (status == PackageInstaller.STATUS_SUCCESS) {
            return;
        }
        if (status == InstallReceiver.STATUS_NEED_USER_ACTION) {
            int idx0 = currentIndex;
            if (idx0 >= 0 && idx0 < statusViews.length) {
                statusViews[idx0].setText(Text.T("等待确认", "Waiting for confirmation"));
                statusViews[idx0].setTextColor(Color.parseColor("#F2B33D"));
            }
            installHint.setText(Text.T("系统安装界面已拉起，点「安装」即可，装完返回本页自动继续。", "The system installer is open; tap Install, then come back and it continues."));
            return;
        }
        // 会话被拒时不要停在“安装中”，直接切备用通道
        int idx = currentIndex;
        if (idx >= 0 && idx < apps.length && (!host.isInstalled(apps[idx][1]) || host.needsUpgrade(idx))) {
            statusViews[idx].setText(statusText(status));
            statusViews[idx].setTextColor(Color.parseColor("#F2B33D"));
            installHint.setText(Text.T("会话返回结果码 ", "Install session returned code ") + status + Text.T("（", " (")
                    + statusText(status) + Text.T("），改用系统安装器重试。", ", retrying with the system installer."));
            busy = false;
            fallbackInstall(idx);
            return;
        }
        busy = false;
        installButton.setEnabled(true);
        installButton.setText(Text.T("安装全部", "Install all"));
        installHint.setText(Text.T("系统返回结果码 ", "System returned code ") + status + Text.T("，可再点一次继续。", ". Tap again to continue."));
    }
}
