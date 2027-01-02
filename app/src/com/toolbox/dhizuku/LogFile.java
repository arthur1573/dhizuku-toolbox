package com.toolbox.dhizuku;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 把界面日志同时写进文件，反馈问题时直接发这个文件。
 *
 * <p>剪贴板有长度限制，进程被杀日志也没了，落盘才能留住上一次失败的原因。
 * 超过 512 KB 就轮转一份 toolbox.log.1，不会无限长。写不进去就安静跳过，
 * 绝不能因为日志把主流程拖崩。
 */
final class LogFile {

    private static final long MAX = 512L * 1024L;
    private static final SimpleDateFormat FMT = new SimpleDateFormat("MM-dd HH:mm:ss", Locale.US);
    /** quiet() 的去重时间戳，key 由调用点给出。 */
    private static final java.util.concurrent.ConcurrentHashMap<String, Long> QUIET_AT
            = new java.util.concurrent.ConcurrentHashMap<String, Long>();
    private static final long QUIET_WINDOW = 60_000L;

    private LogFile() {
    }

    /** 日志目录：外置目录优先，不可用时退回内部存储，再不行返回 null。 */
    private static File dir(Context c) {
        try {
            File base = c.getExternalFilesDir(null);
            if (base != null) {
                File dir = new File(base, "logs");
                if (dir.exists() || dir.mkdirs()) return dir;
            }
        } catch (Throwable ignored) {
        }
        try {
            File dir = new File(c.getFilesDir(), "logs");
            if (dir.exists() || dir.mkdirs()) return dir;
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** 日志文件位置：/Android/data/包名/files/logs/toolbox.log，不需要存储权限。 */
    static File file(Context c) {
        File d = dir(c);
        if (d == null) {
            return new File(new File(c.getFilesDir(), "logs"), "toolbox.log");
        }
        return new File(d, "toolbox.log");
    }

    static void append(Context c, String text) {
        if (text == null) return;
        OutputStreamWriter w = null;
        try {
            File f = file(c);
            if (f.length() > MAX) {
                File old = new File(f.getParentFile(), "toolbox.log.1");
                old.delete();
                f.renameTo(old);
            }
            w = new OutputStreamWriter(new FileOutputStream(f, true), "UTF-8");
            w.write(FMT.format(new Date()));
            w.write("  ");
            w.write(text);
            w.write('\n');
            w.flush();
        } catch (Throwable ignored) {
            // 外置目录不可用时不写，界面日志照常
        } finally {
            try { if (w != null) w.close(); } catch (Throwable ignored) { }
        }
    }

    /**
     * 记一条被吞掉的异常。同一个 key 60 秒内只写一次：
     * 状态刷新、进度回调这类高频路径失败一次就是一直失败，刷满日志没有额外信息。
     */
    static void quiet(Context c, String key, Throwable t) {
        long now = System.currentTimeMillis();
        Long last = QUIET_AT.get(key);
        if (last != null && now - last < QUIET_WINDOW) return;
        QUIET_AT.put(key, now);
        append(c, key + " → " + (t == null ? "null" : t.getClass().getSimpleName()
                + (t.getMessage() == null ? "" : ": " + t.getMessage())));
    }

    /** 取日志最后若干行，给诊断文本用；读不到就是空串。 */
    static String tail(Context c, int lines) {
        if (lines <= 0) return "";
        java.io.BufferedReader r = null;
        java.util.ArrayDeque<String> keep = new java.util.ArrayDeque<String>();
        try {
            File f = file(c);
            if (!f.exists() || f.length() == 0) return "";
            r = new java.io.BufferedReader(new java.io.InputStreamReader(
                    new java.io.FileInputStream(f), "UTF-8"));
            String ln;
            while ((ln = r.readLine()) != null) {
                keep.addLast(ln);
                if (keep.size() > lines) keep.removeFirst();
            }
        } catch (Throwable t) {
            return "";
        } finally {
            try { if (r != null) r.close(); } catch (Throwable ignored) { }
        }
        StringBuilder sb = new StringBuilder();
        for (String ln : keep) {
            sb.append(ln).append('\n');
        }
        return sb.toString();
    }

    /** 异常堆栈转短文本，最多 8 KB，避免把日志撑爆。 */
    static String stack(Throwable t) {
        if (t == null) return "";
        java.io.StringWriter sw = new java.io.StringWriter();
        java.io.PrintWriter pw = new java.io.PrintWriter(sw);
        try {
            t.printStackTrace(pw);
            pw.flush();
        } catch (Throwable ignored) {
        } finally {
            try { pw.close(); } catch (Throwable ignored) { }
        }
        String s = sw.toString();
        return s.length() > 8192 ? s.substring(0, 8192) + Text.T("\n…（已截断）", "\n… (truncated)") : s;
    }
}
