package com.toolbox.dhizuku;

import java.util.HashMap;

/**
 * 全局双语文案表。
 *
 * <p>T("中文","English") 按当前语言二选一；N(中文名) 用于静态表里的名字，
 * 因为静态初始化时语言还没定，只能显示时再查表。
 */
final class Text {

    static final String PREF_LANG = "en";

    private static boolean EN = false;

    private static final HashMap<String, String> EN_NAMES = new HashMap<>();

    static {
        EN_NAMES.put("权限桥，无线调试启动", "Permission bridge, started over wireless debugging");
        EN_NAMES.put("设备所有者共享工具", "Shares device-owner privileges");
        EN_NAMES.put("X Labs 幻实验室", "X Labs");
        EN_NAMES.put("执行 shell 命令", "Runs shell commands");
        EN_NAMES.put("遥测组件清理", "Telemetry Cleaner");
        EN_NAMES.put("清理预装遥测组件", "Removes preinstalled telemetry");
        EN_NAMES.put("vivo 设备注册（遥测上报）", "vivo device registration (telemetry)");
        EN_NAMES.put("vivo 行为分析", "vivo behavior analytics");
        EN_NAMES.put("厂商设备注册（通用）", "Vendor device registration (generic)");
        EN_NAMES.put("厂商遥测（通用）", "Vendor telemetry (generic)");
        EN_NAMES.put("预装推广组件", "Preinstalled promo component");
        EN_NAMES.put("小米统计", "Xiaomi analytics");
        EN_NAMES.put("小米 MiSight 采集", "Xiaomi MiSight collection");
        EN_NAMES.put("小米 OneTrack", "Xiaomi OneTrack");
        EN_NAMES.put("小米设备注册", "Xiaomi device registration");
        EN_NAMES.put("小米账号注册服务", "Xiaomi account registration");
        EN_NAMES.put("华为设备注册", "Huawei device registration");
        EN_NAMES.put("华为 UE 信息检查", "Huawei UE info check");
        EN_NAMES.put("华为自动注册短信", "Huawei auto-registration SMS");
        EN_NAMES.put("荣耀设备注册", "Honor device registration");
        EN_NAMES.put("荣耀 UE 信息检查", "Honor UE info check");
        EN_NAMES.put("荣耀自动注册短信", "Honor auto-registration SMS");
        EN_NAMES.put("OPPO/一加设备注册", "OPPO/OnePlus device registration");
        EN_NAMES.put("OPPO 自动注册", "OPPO auto registration");
        EN_NAMES.put("OPPO 日志采集", "OPPO log collection");
        EN_NAMES.put("魅族设备注册", "Meizu device registration");
        EN_NAMES.put("努比亚设备注册", "Nubia device registration");
    }

    private Text() {
    }

    static boolean isEnglish() {
        return EN;
    }

    static void setEnglish(boolean en) {
        EN = en;
    }

    /** 取当前语言的文案：T("中文","English")。 */
    static String T(String zh, String en) {
        return EN ? en : zh;
    }

    /** 静态表里的中文名按语言取，未收录的原样返回。 */
    static String N(String zh) {
        if (!EN) {
            return zh;
        }
        String en = EN_NAMES.get(zh);
        return en != null ? en : zh;
    }
}
