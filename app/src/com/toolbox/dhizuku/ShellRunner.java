package com.toolbox.dhizuku;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 通过 Shizuku 跑 shell 命令的最小封装：一条命令进，字符串出。
 *
 * <p>这里不碰界面、不弹提示，失败也只在返回值里体现，方便被别处复用或单测。
 */
final class ShellRunner {

    private ShellRunner() {
    }

    /** 执行一条 shell 命令，返回 stdout + stderr 合并后的文本。 */
    static String exec(String cmd) {
        StringBuilder sb = new StringBuilder();
        Process p = null;
        try {
            p = rikka.shizuku.Shizuku.newProcess(new String[]{"sh", "-c", cmd}, null, null);
            readAll(p.getInputStream(), sb);
            readAll(p.getErrorStream(), sb);
            p.waitFor();
        } catch (Throwable t) {
            sb.append(Text.T("执行失败：", "Execution failed: ")).append(t.getClass().getSimpleName())
                    .append(' ').append(t.getMessage() == null ? "" : t.getMessage());
        } finally {
            if (p != null) {
                try {
                    p.destroy();
                } catch (Throwable ignored) {
                }
            }
        }
        return sb.toString();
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

    static void readAll(InputStream in, StringBuilder sb) {
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) {
                sb.append(line).append('\n');
            }
        } catch (Throwable ignored) {
        }
    }
}
