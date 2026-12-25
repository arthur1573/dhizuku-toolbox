package com.toolbox.dhizuku;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 一键诊断：把反馈问题时一定会被问到的那几项拼成一段可以直接粘贴的文本。
 *
 * <p>全部是读操作——包信息、Build、{@code pm list users}、{@code dumpsys account}、
 * {@code dumpsys device_policy}、{@code getprop}，不含卸载、禁用、清理这类写操作，
 * 所以即使引导用户去点也不会越权。
 *
 * <p>Shizuku 不可用时只跳过 shell 那一段并注明，其余照常给出：用户不必先解决权限
 * 才能把机型、版本、组件状态报上来，这才是诊断的意义。
 */
final class Diagnostics {

    private static final String SHIZUKU_PKG = "moe.shizuku.privileged.api";
    private static final String DHIZUKU_PKG = "com.rosan.dhizuku";

    /** 一条命令跑完几项检查，避免多次起进程把单条 20 秒的超时摊成几分钟。 */
    private static final String SHELL_PROBE =
            "echo '## users'; pm list users 2>&1"
            + "; echo '## accounts'; dumpsys account 2>&1 | grep 'Account {' | head -15"
            + "; echo '## device policy'; dumpsys device_policy 2>&1 | grep -iE 'Device Owner|admin=' | head -8"
            + "; echo '## rom'; getprop ro.build.display.id 2>&1";

    private Diagnostics() {
    }

    /** 拼出整段诊断文本；调用方负责放到后台线程，里面会跑 shell。 */
    static String build(Context ctx) {
        StringBuilder sb = new StringBuilder();
        sb.append("==== ").append(Text.T("Dhizuku 工具箱诊断", "Dhizuku Toolbox diagnostics"))
                .append(" ====\n");
        sb.append(Text.T("时间 ", "Time ")).append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",
                Locale.US).format(new Date())).append('\n');

        String[] self = versionOf(ctx, ctx.getPackageName());
        sb.append(Text.T("应用 ", "App "))
                .append(self == null ? "?" : self[0])
                .append(" (versionCode ").append(self == null ? "?" : self[1]).append(")\n");
        sb.append(Text.T("机型 ", "Device "))
                .append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n');
        sb.append(Text.T("系统 ", "OS ")).append("Android ").append(Build.VERSION.RELEASE)
                .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        sb.append("Shizuku ").append(shizukuState(ctx)).append('\n');
        sb.append("Dhizuku ").append(dhizukuState(ctx)).append('\n');

        sb.append('\n').append("---- shell ----").append('\n');
        if (shizukuReady()) {
            String out = ShellRunner.exec(SHELL_PROBE);
            sb.append(out == null || out.trim().length() == 0
                    ? Text.T("（无输出）", "(no output)") + "\n" : out);
            if (out == null || !out.endsWith("\n")) sb.append('\n');
        } else {
            sb.append(Text.T("已跳过：Shizuku 未运行或本应用未授权。启动 Shizuku 后重新生成即可补上用户与账号列表。",
                    "Skipped: Shizuku is not running or this app is not authorized. Start it and generate again to include users and accounts."))
                    .append('\n');
        }

        sb.append('\n').append(Text.T("---- 日志尾部 60 行 ----", "---- last 60 log lines ----"))
                .append('\n');
        String tail = LogFile.tail(ctx, 60);
        sb.append(tail.length() == 0 ? Text.T("（日志为空）", "(log is empty)") + "\n" : tail);
        return sb.toString();
    }

    /** Shizuku 进程在跑且本应用拿到了授权，才允许去跑 shell 探针。 */
    private static boolean shizukuReady() {
        try {
            return rikka.shizuku.Shizuku.pingBinder()
                    && rikka.shizuku.Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    private static String shizukuState(Context ctx) {
        String[] v = versionOf(ctx, SHIZUKU_PKG);
        if (v == null) return Text.T("未安装", "not installed");
        boolean alive = false;
        boolean granted = false;
        try {
            alive = rikka.shizuku.Shizuku.pingBinder();
            granted = alive && rikka.shizuku.Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable ignored) {
        }
        String s = v[0] + " · ";
        if (granted) return s + Text.T("运行中，已授权", "running, authorized");
        if (alive) return s + Text.T("运行中，本应用未授权", "running, not authorized for this app");
        return s + Text.T("已安装，未运行", "installed, not running");
    }

    private static String dhizukuState(Context ctx) {
        String[] v = versionOf(ctx, DHIZUKU_PKG);
        if (v == null) return Text.T("未安装", "not installed");
        boolean owner = false;
        boolean admin = false;
        try {
            android.app.admin.DevicePolicyManager dpm = (android.app.admin.DevicePolicyManager)
                    ctx.getSystemService(Context.DEVICE_POLICY_SERVICE);
            if (dpm != null) {
                owner = dpm.isDeviceOwnerApp(DHIZUKU_PKG);
                admin = dpm.isAdminActive(new android.content.ComponentName(DHIZUKU_PKG,
                        "com.rosan.dhizuku.server.DhizukuDAReceiver"));
            }
        } catch (Throwable ignored) {
        }
        String s = v[0] + " · ";
        if (owner) return s + Text.T("已激活运行中（设备所有者）", "active as device owner");
        if (admin) return s + Text.T("已注册设备管理员，还不是设备所有者",
                "device admin, not device owner yet");
        return s + Text.T("已安装，未激活", "installed, not active");
    }

    /** 返回 {versionName, versionCode}；没装着返回 null。 */
    private static String[] versionOf(Context ctx, String pkg) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(pkg, 0);
            return new String[]{
                    pi.versionName == null ? "?" : pi.versionName,
                    String.valueOf(pi.getLongVersionCode())};
        } catch (Throwable t) {
            return null;
        }
    }
}
