package com.toolbox.dhizuku;

/**
 * 文案入口。
 *
 * <p>T("中文","English") 只取中文；第二个参数留着是为了不改两百多处调用点。
 * N(中文名) 用于静态表里的名字，原样返回。
 */
final class Text {

    private Text() {
    }

    static String T(String zh, String en) {
        return zh;
    }

    static String N(String zh) {
        return zh;
    }
}
