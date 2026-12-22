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
 * 超过 512 KB 就轮转一份 toolbox.log.1，不会无限长。
 */
final class LogFile {

    private static final long MAX = 512L * 1024L;
    private static final SimpleDateFormat FMT = new SimpleDateFormat("MM-dd HH:mm:ss", Locale.US);

    private LogFile() {
    }

    /** 日志文件位置：/Android/data/包名/files/logs/toolbox.log，不需要存储权限。 */
    static File file(Context c) {
        File dir = new File(c.getExternalFilesDir(null), "logs");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return new File(dir, "toolbox.log");
    }

    static void append(Context c, String text) {
        try {
            File f = file(c);
            if (f.length() > MAX) {
                File old = new File(f.getParentFile(), "toolbox.log.1");
                old.delete();
                f.renameTo(old);
            }
            FileOutputStream out = new FileOutputStream(f, true);
            OutputStreamWriter w = new OutputStreamWriter(out, "UTF-8");
            w.write(FMT.format(new Date()));
            w.write("  ");
            w.write(text);
            w.write('\n');
            w.flush();
            w.close();
        } catch (Throwable ignored) {
            // 外置目录不可用时不写，界面日志照常
        }
    }
}
