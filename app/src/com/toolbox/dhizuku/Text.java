package com.toolbox.dhizuku;

import java.util.Locale;

/**
 * 文案入口。
 *
 * <p>T("中文","English") 按当前语言取一份。语言有三种模式：跟随系统（默认）、强制中文、强制英文，
 * 由设置区的「跟随系统 / 中文 / English」切换，结果存在 SharedPreferences 里。
 * N(名字) 用于静态表里的名字，表里已经按语言取好，这里原样返回。
 */
final class Text {

    /** 跟随系统。 */
    static final int AUTO = 0;
    /** 强制中文。 */
    static final int ZH = 1;
    /** 强制英文。 */
    static final int EN = 2;

    private static int mode = AUTO;

    private Text() {
    }

    /** 由 Activity 在建立界面之前写入，T() 全部按它取文案。 */
    static void mode(int m) {
        mode = m;
    }

    static int mode() {
        return mode;
    }

    /** 当前是否用中文：强制模式直接返回，跟随系统时看系统语言（读不到按英文处理）。 */
    static boolean zh() {
        if (mode == ZH) return true;
        if (mode == EN) return false;
        try {
            String lang = Locale.getDefault().getLanguage();
            return lang != null && lang.toLowerCase(Locale.ROOT).startsWith("zh");
        } catch (Throwable t) {
            return false;
        }
    }

    static String T(String zh, String en) {
        return zh() ? zh : en;
    }

    static String N(String zh) {
        return zh;
    }
}
