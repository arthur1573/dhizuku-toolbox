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
 * 四个内置组件的安装流程：PackageInstaller 会话逐个拉起，轮询包状态，装完自动进下一个。
 *
 * <p>失败退路有两条，顺序固定：会话被拒 → 立刻切系统安装器；25 秒没等到确认界面 →
 * 同样切系统安装器（同一个包，ApkProvider 提供 content:// 地址）。
 * 组件清单由宿主传入，本类只管推进；「装了没、要不要升级」由宿主判断。
 */
final class Installer {

    /** 宿主需要回答三件事：某个包装了没、内置包里是不是更新、刷新四行状态。 */
    interface Host {
        boolean isInstalled(String pkg);

        /** 已装版本低于内置包的 versionCode（需要覆盖升级）。未安装返回 false。 */
        boolean needsUpgrade(int index);

        void refreshInstalled();
    }

    private final Activity act;
    private final Handler handler;
    private final String[][] apps;
    private final TextView[] statusViews;
    private final Button installButton;
    private final TextView installHint;
    private final Host host;

    private volatile boolean busy = false;
    private volatile boolean fallbackTried = false;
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

    /** 「一键安装全部」：从第一个未装的组件开始。 */
    void startAll() {
        if (busy) {
            return;
        }
        if (!canInstall()) {
            installHint.setText(Text.T("请在本页打开「允许安装未知应用」，返回后再点一次。", "Enable install-unknown-apps for this app on this screen, then come back and tap again."));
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
            if (!host.isInstalled(apps[i][1]) || host.needsUpgrade(i)) {
                next = i;
                break;
            }
        }
        if (next == -1) {
            installHint.setText(Text.T("四个组件都已是最新，可以点下面的「一键激活」。", "All four components are up to date; you can activate below."));
            return;
        }
        installAt(next);
    }

    void installAt(final int index) {
        if (host.isInstalled(apps[index][1]) && !host.needsUpgrade(index)) {
            advanceFrom(index);
            return;
        }
        if (!canInstall()) {
            installHint.setText(Text.T("请先允许安装未知应用。", "Allow installing unknown apps first."));
            return;
        }
        busy = true;
        fallbackTried = false;
        currentIndex = index;
        installButton.setEnabled(false);
        installButton.setText(Text.T("安装中…", "Installing…"));
        statusViews[index].setText(Text.T("安装中", "Installing"));
        statusViews[index].setTextColor(Color.parseColor("#F2B33D"));
        installHint.setText(Text.T("正在拉起系统安装界面：", "Opening the system installer: ") + Text.N(apps[index][0]) + Text.T("，点「安装」后自动进下一个。", ". Tap Install and it moves on to the next one."));

        try {
            PackageInstaller pi = act.getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams params =
                    new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            params.setAppPackageName(apps[index][1]);
            int sessionId = pi.createSession(params);
            PackageInstaller.Session session = pi.openSession(sessionId);

            InputStream in = act.getAssets().open(apps[index][2]);
            OutputStream out = session.openWrite("base.apk", 0, -1);
            byte[] buffer = new byte[65536];
            int read;
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
            }
            out.flush();
            // 必须 fsync，否则系统可能读到还没落盘的半截文件，判定为无效（结果码 4）
            session.fsync(out);
            out.close();
            in.close();

            Intent resultIntent = new Intent(act, InstallReceiver.class);
            resultIntent.setAction("com.toolbox.dhizuku.INSTALL_RESULT");
            PendingIntent pending = PendingIntent.getBroadcast(
                    act, sessionId, resultIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
            session.commit(pending.getIntentSender());
            session.close();

            pollInstalled(index, System.currentTimeMillis());
        } catch (Throwable t) {
            statusViews[index].setText(Text.T("改用系统安装器", "System installer"));
            statusViews[index].setTextColor(Color.parseColor("#F2B33D"));
            installHint.setText(Text.T("安装会话不可用（", "Install session unavailable (") + t.getClass().getSimpleName()
                    + Text.T("），改用系统安装器打开同一个包。", "); opening the same package with the system installer."));
            fallbackInstall(index);
        }
    }

    /** 备用通道：把 assets 里的包交给系统安装器，绕开会话被拒的情况。 */
    void fallbackInstall(final int index) {
        busy = true;
        currentIndex = index;
        installButton.setEnabled(false);
        installButton.setText(Text.T("安装中…", "Installing…"));
        try {
            Uri uri = Uri.parse("content://" + ApkProvider.AUTHORITY + "/" + apps[index][2]);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            act.startActivity(intent);
            installHint.setText(Text.T("已交给系统安装器：", "Handed to the system installer: ") + Text.N(apps[index][0]) + Text.T("，装完返回本页会自动继续。", ". Come back here after installing and it continues."));
        } catch (Throwable t) {
            busy = false;
            installButton.setEnabled(true);
            installButton.setText(Text.T("一键安装全部", "Install all"));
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
                // 升级场景下「已装旧版」也为真，必须等版本号真的变新才算装完
                if (host.isInstalled(apps[index][1]) && !host.needsUpgrade(index)) {
                    host.refreshInstalled();
                    busy = false;
                    installButton.setEnabled(true);
                    installButton.setText(Text.T("一键安装全部", "Install all"));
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

    private void advanceFrom(int index) {
        for (int i = index + 1; i < apps.length; i++) {
            if (!host.isInstalled(apps[i][1]) || host.needsUpgrade(i)) {
                final int next = i;
                handler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        installAt(next);
                    }
                }, 600);
                return;
            }
        }
        host.refreshInstalled();
        installButton.setEnabled(true);
        installButton.setText(Text.T("一键安装全部", "Install all"));
        installHint.setText(Text.T("四个组件都已是最新，可以点下面的「一键激活」。", "All four components are up to date; you can activate below."));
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
            if (idx0 >= 0) {
                statusViews[idx0].setText(Text.T("等待确认", "Waiting for confirmation"));
                statusViews[idx0].setTextColor(Color.parseColor("#F2B33D"));
            }
            installHint.setText(Text.T("系统安装界面已拉起，点「安装」即可，装完返回本页自动继续。", "The system installer is open; tap Install, then come back and it continues."));
            return;
        }
        // 会话被拒时不要停在“安装中”，直接切备用通道
        int idx = currentIndex;
        if (idx >= 0 && (!host.isInstalled(apps[idx][1]) || host.needsUpgrade(idx))) {
            statusViews[idx].setText(statusText(status));
            statusViews[idx].setTextColor(Color.parseColor("#F2B33D"));
            installHint.setText(Text.T("会话返回结果码 ", "Install session returned code ") + status + "（"
                    + statusText(status) + Text.T("），改用系统安装器重试。", ", retrying with the system installer."));
            busy = false;
            fallbackInstall(idx);
            return;
        }
        busy = false;
        installButton.setEnabled(true);
        installButton.setText(Text.T("一键安装全部", "Install all"));
        installHint.setText(Text.T("系统返回结果码 ", "System returned code ") + status + Text.T("，可再点一次继续。", ". Tap again to continue."));
    }
}
