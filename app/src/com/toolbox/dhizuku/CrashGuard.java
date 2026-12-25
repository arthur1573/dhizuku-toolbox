package com.toolbox.dhizuku;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 全局兜底：任何线程里没被接住的异常，先把堆栈写进日志文件，再交回系统原来的处理。
 *
 * <p>vivo 上进程被杀以后界面日志就没了，反馈问题时只能靠这个文件；同时留一条
 * 「上次异常退出」的记录，下次打开界面直接显示出来，不至于只剩一句「闪退了」。
 */
final class CrashGuard {

    private static final String PREF = "crash";
    private static final String KEY_LAST = "last";
    private static final String KEY_AT = "at";

    private static volatile boolean installed = false;

    private CrashGuard() {
    }

    /** 进程里装一次就够；重复调用直接返回。 */
    static void install(final Context context) {
        if (installed) return;
        installed = true;
        final Context app = context.getApplicationContext() == null
                ? context : context.getApplicationContext();
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread thread, Throwable error) {
                try {
                    String text = Text.T("未捕获异常（线程 ", "Uncaught exception (thread ")
                            + thread.getName() + Text.T("）：\n", "):\n") + LogFile.stack(error);
                    LogFile.append(app, text);
                    SharedPreferences sp = app.getSharedPreferences(PREF, Context.MODE_PRIVATE);
                    sp.edit().putString(KEY_LAST, text)
                            .putLong(KEY_AT, System.currentTimeMillis()).apply();
                } catch (Throwable ignored) {
                    // 兜底本身绝不能再抛
                }
                if (previous != null) {
                    previous.uncaughtException(thread, error);
                } else {
                    System.exit(2);
                }
            }
        });
    }

    /** 上次运行是否异常退出：有就返回那句话并清空，没有返回 null。 */
    static String takeLast(Context context) {
        try {
            SharedPreferences sp = context.getSharedPreferences(PREF, Context.MODE_PRIVATE);
            String last = sp.getString(KEY_LAST, null);
            if (last == null || last.length() == 0) return null;
            sp.edit().remove(KEY_LAST).remove(KEY_AT).apply();
            return last;
        } catch (Throwable t) {
            return null;
        }
    }
}
