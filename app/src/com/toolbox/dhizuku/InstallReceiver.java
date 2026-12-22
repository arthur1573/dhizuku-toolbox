package com.toolbox.dhizuku;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;

/**
 * 接收安装会话的结果广播。
 * 关键：会话需要用户确认时系统只发 PENDING_USER_ACTION，并且把安装界面放在
 * EXTRA_INTENT 里——必须由本应用亲手把它 startActivity 起来，否则系统什么都不会弹。
 */
public class InstallReceiver extends BroadcastReceiver {

    /** 自定义状态：系统要求用户确认安装。 */
    public static final int STATUS_NEED_USER_ACTION = -1000;

    public interface Listener {
        void onInstallStatus(int status);
    }

    static volatile Listener listener;

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, Integer.MIN_VALUE);
        if (status == Integer.MIN_VALUE) return;

        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) {
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    context.startActivity(confirm);
                } catch (Throwable ignored) {
                }
            }
            Listener l = listener;
            if (l != null) {
                l.onInstallStatus(STATUS_NEED_USER_ACTION);
            }
            return;
        }

        Listener l = listener;
        if (l != null) {
            l.onInstallStatus(status);
        }
    }
}