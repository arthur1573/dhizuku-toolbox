package com.toolbox.dhizuku;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 通过 Shizuku 跑 shell 命令的最小封装：一条命令进，字符串出。
 *
 * <p>这里不碰界面、不弹提示，失败也只在返回值里体现，方便被别处复用或单测。
 * 三条硬化：stdout / stderr 并行读（串行读在输出多时会互相堵死）、
 * 20 秒超时强制中止、输出超过 512 KB 截断，避免一条失控命令把界面卡住。
 */
final class ShellRunner {

    private static final long TIMEOUT_SEC = 20L;
    private static final int MAX_CHARS = 512 * 1024;

    private ShellRunner() {
    }

    /** 执行一条 shell 命令，返回 stdout + stderr 合并后的文本。 */
    static String exec(String cmd) {
        if (cmd == null || cmd.length() == 0) return "";
        StringBuilder out = new StringBuilder();
        StringBuilder err = new StringBuilder();
        Process p = null;
        try {
            p = rikka.shizuku.Shizuku.newProcess(new String[]{"sh", "-c", cmd}, null, null);
            Thread t1 = drain(p.getInputStream(), out);
            Thread t2 = drain(p.getErrorStream(), err);
            t1.start();
            t2.start();
            boolean finished;
            try {
                finished = p.waitFor(TIMEOUT_SEC, TimeUnit.SECONDS);
            } catch (Throwable unsupported) {
                p.waitFor();
                finished = true;
            }
            joinQuietly(t1);
            joinQuietly(t2);
            if (!finished) {
                out.append(Text.T("\n[命令超过 20 秒未结束，已中止]", "\n[command did not finish in 20s, aborted]"));
            }
        } catch (Throwable t) {
            out.append(Text.T("执行失败：", "Execution failed: ")).append(t.getClass().getSimpleName())
                    .append(' ').append(t.getMessage() == null ? "" : t.getMessage());
        } finally {
            if (p != null) {
                try {
                    p.destroy();
                } catch (Throwable ignored) {
                }
            }
        }
        return out.toString() + err.toString();
    }

    /** 列出已装包名；includeRemoved=true 时连已卸载但留有数据的包一起列。 */
    static Set<String> listPackages(boolean includeRemoved) {
        Set<String> set = new LinkedHashSet<>();
        String out = exec(includeRemoved ? "pm list packages -u" : "pm list packages");
        for (String line : out.split("\n")) {
            String s = line.trim();
            if (s.startsWith("package:")) {
                set.add(s.substring(8).trim());
            }
        }
        return set;
    }

    private static Thread drain(final InputStream in, final StringBuilder sb) {
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                readAll(in, sb);
            }
        });
        t.setDaemon(true);
        return t;
    }

    private static void joinQuietly(Thread t) {
        try {
            t.join(3000);
        } catch (Throwable ignored) {
        }
    }

    static void readAll(InputStream in, StringBuilder sb) {
        BufferedReader r = null;
        try {
            r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) {
                if (sb.length() >= MAX_CHARS) {
                    sb.append(Text.T("\n[输出过长，已截断]", "\n[output truncated]"));
                    break;
                }
                sb.append(line).append('\n');
            }
        } catch (Throwable ignored) {
        } finally {
            try { if (r != null) r.close(); } catch (Throwable ignored) { }
        }
    }
}
