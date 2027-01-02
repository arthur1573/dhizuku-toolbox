package com.toolbox.dhizuku;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 把几条系统命令的文本输出解析成预检要用的事实。
 *
 * <p>纯字符串进、纯数据出，不碰 Android API：{@code pm list users}、
 * {@code dumpsys account}、{@code dpm list-owners} 的输出格式各厂商不一致，
 * 这里是最容易随 ROM 变化而出错的一段，独立出来才能把真实机器的输出当用例跑。
 */
final class PrecheckScanner {

    /** UserInfo{10:Guest} / UserInfo{0:机主:c13}，只认冒号前那个用户 id。 */
    private static final Pattern USER = Pattern.compile("UserInfo\\{(\\d+):");

    /** Account {name=xxx@vivo.com, type=com.vivo.account}，name 和 type 都可能含空格。 */
    private static final Pattern ACCOUNT = Pattern.compile("Account \\{name=([^,]+), type=([^}]+)\\}");

    private PrecheckScanner() {
    }

    /** 一条系统账号：name 是账号本身，type 多数就是认证器包名。 */
    static final class Account {
        final String name;
        final String type;

        Account(String name, String type) {
            this.name = name;
            this.type = type;
        }
    }

    /** 设备所有者现状。any 表示已有 owner，dhizuku 表示其中一个是 Dhizuku 自己。 */
    static final class Owner {
        final boolean any;
        final boolean dhizuku;

        Owner(boolean any, boolean dhizuku) {
            this.any = any;
            this.dhizuku = dhizuku;
        }
    }

    /**
     * {@code pm list users}：返回机主（0）以外的用户 id，按出现顺序。
     * 输出为空或命令不被支持时返回空表。
     */
    static List<Integer> extraUsers(String out) {
        List<Integer> ids = new ArrayList<Integer>();
        if (out == null || out.isEmpty()) return ids;
        Matcher m = USER.matcher(out);
        while (m.find()) {
            int id;
            try {
                id = Integer.parseInt(m.group(1));
            } catch (NumberFormatException e) {
                continue;
            }
            if (id != 0) ids.add(id);
        }
        return ids;
    }

    /**
     * {@code dumpsys account}：按出现顺序返回账号，同类型只留第一个。
     * 预检只关心类型（认证器），重复的账号类型对判断没有额外信息。
     */
    static List<Account> accounts(String out) {
        List<Account> list = new ArrayList<Account>();
        if (out == null || out.isEmpty()) return list;
        LinkedHashSet<String> seen = new LinkedHashSet<String>();
        Matcher m = ACCOUNT.matcher(out);
        while (m.find()) {
            String name = m.group(1).trim();
            String type = m.group(2).trim();
            if (type.isEmpty() || !seen.add(type)) continue;
            list.add(new Account(name, type));
        }
        return list;
    }

    /**
     * {@code dpm list-owners} 或 {@code dumpsys device_policy} 的文本：
     * 判断有没有设备所有者/资料所有者，以及是不是 dhizukuPkg 自己。
     *
     * <p>连写形式 {@code ...,DeviceOwner} 和旧写法 {@code Device Owner} 都要认，
     * 所以比较前把空白去掉再转小写。
     */
    static Owner owner(String out, String dhizukuPkg) {
        String raw = out == null ? "" : out;
        String flat = raw.replace(" ", "").toLowerCase(Locale.ROOT);
        boolean any = flat.contains("deviceowner") || flat.contains("profileowner");
        boolean dhizuku = dhizukuPkg != null && !dhizukuPkg.isEmpty() && raw.contains(dhizukuPkg);
        return new Owner(any, dhizuku);
    }
}
