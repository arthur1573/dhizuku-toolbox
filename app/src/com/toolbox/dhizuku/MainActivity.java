package com.toolbox.dhizuku;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageInstaller;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {

    private static final String[][] APPS = {
            {"Shizuku", "moe.shizuku.privileged.api", "Shizuku-v13.6.0.apk", "权限桥，无线调试启动"},
            {"Dhizuku", "com.rosan.dhizuku", "Dhizuku_v2.13.1.apk", "设备所有者共享工具"},
            {"X Labs 幻实验室", "com.itos.shellbox", "幻实验室_5.0.apk", "执行 shell 命令"},
            {"遥测组件清理", "com.eynnzerr.telemetrycleaner", "TelemetryCleaner-v1.6.apk", "清理预装遥测组件"}
    };

    /** 设备注册 / 遥测上报类组件，只处理本机真实存在的项。 */
    private static final String[][] TELEMETRY = {
            {"com.vivo.devicereg", "vivo 设备注册（遥测上报）"},
            {"com.vivo.abe", "vivo 行为分析"},
            {"com.vendor.regservice", "厂商设备注册（通用）"},
            {"com.vendor.customtelemetry", "厂商遥测（通用）"},
            {"com.mobiletools.systemhelper", "预装推广组件"},
            {"com.miui.analytics", "小米统计"},
            {"com.miui.misightservice", "小米 MiSight 采集"},
            {"com.xiaomi.security.onetrack", "小米 OneTrack"},
            {"com.miui.dmregservice", "小米设备注册"},
            {"com.xiaomi.registration", "小米账号注册服务"},
            {"com.huawei.regservice", "华为设备注册"},
            {"com.huawei.android.UEInfoCheck", "华为 UE 信息检查"},
            {"com.huawei.android.AutoRegSms", "华为自动注册短信"},
            {"com.hihonor.regservice", "荣耀设备注册"},
            {"com.hihonor.android.UEInfoCheck", "荣耀 UE 信息检查"},
            {"com.hihonor.android.AutoRegSms", "荣耀自动注册短信"},
            {"com.coloros.regservice", "OPPO/一加设备注册"},
            {"com.oppo.ctautoregist", "OPPO 自动注册"},
            {"com.oplus.olc", "OPPO 日志采集"},
            {"com.meizu.regservice", "魅族设备注册"},
            {"cn.nubia.register", "努比亚设备注册"}
    };

    private static final String DHIZUKU_PKG = "com.rosan.dhizuku";
    private static final String SHIZUKU_PKG = "moe.shizuku.privileged.api";
    private static final String DOUBAO_PKG = "com.larus.nova";
    private static final String TELEMETRY_PKG = "com.eynnzerr.telemetrycleaner";
    private static final String DHIZUKU_ADMIN = "com.rosan.dhizuku/.server.DhizukuDAReceiver";
    private static final int REQ_SHIZUKU = 4211;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final TextView[] statusViews = new TextView[APPS.length];

    private Button installButton;
    private Button activateButton;
    private Button removeUsersButton;
    private Button uninstallButton;
    private Button cleanButton;
    private Button restoreButton;
    private TextView installHint;
    private TextView stateView;
    private TextView telemetryView;
    private EditText customInput;
    private TextView logView;

    private volatile boolean busyInstall = false;
    private volatile boolean busyActivate = false;
    private volatile boolean busyClean = false;
    private volatile boolean fallbackTried = false;
    private TextView dhizukuView;
    private Button dhizukuOpenButton;
    private TextView shizukuView;
    private Button shizukuButton;
    private Button debugButton;
    private int currentIndex = -1;

    /** 自更新：仓库地址、当前查询/下载状态 */
    private static final String UPDATE_REPO = "arthur1573/dhizuku-toolbox";

    /**
     * 更新清单的镜像地址（国内直连，不必先连 GitHub）。清单格式：
     * {"version":"3.5","url":"...apk","size":11429143,"sha256":"..."}
     */
    private static final String[] MIRROR_MANIFESTS = {
            "https://dhizuku-toolbox.pages.dev/latest.json",
            "https://pub-a307354ef46d491a977537361a335951.r2.dev/dhizuku-toolbox-latest.json"
    };
    private Button updateButton;
    private TextView updateView;
    private volatile boolean checkingUpdate = false;
    private volatile boolean updatingSelf = false;

    private final List<Integer> extraUsers = new ArrayList<>();
    private final Set<String> accountPackages = new LinkedHashSet<>();
    private final List<String[]> targets = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
        InstallReceiver.listener = new InstallReceiver.Listener() {
            @Override
            public void onInstallStatus(final int status) {
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (updatingSelf) {
                            if (status == InstallReceiver.STATUS_NEED_USER_ACTION) {
                                updateView.setText("系统安装界面已拉起，点「安装」即可覆盖当前版本。");
                                return;
                            }
                            if (status == PackageInstaller.STATUS_SUCCESS) {
                                updateView.setText("已更新，重启本应用后生效。");
                                updateButton.setText("检查更新");
                                updateButton.setEnabled(true);
                                updatingSelf = false;
                                return;
                            }
                            updatingSelf = false;
                            updateButton.setText("检查更新");
                            updateButton.setEnabled(true);
                            updateView.setText("更新未完成：" + statusText(status) + "，可再点一次「检查更新」。");
                            return;
                        }
                        if (status == PackageInstaller.STATUS_SUCCESS) {
                            return;
                        }
                        if (status == InstallReceiver.STATUS_NEED_USER_ACTION) {
                            int idx0 = currentIndex;
                            if (idx0 >= 0) {
                                statusViews[idx0].setText("等待确认");
                                statusViews[idx0].setTextColor(Color.parseColor("#F2B33D"));
                            }
                            installHint.setText("系统安装界面已拉起，点「安装」即可，装完返回本页自动继续。");
                            return;
                        }
                        // 会话被拒时不要停在“安装中”，直接切备用通道
                        int idx = currentIndex;
                        if (idx >= 0 && !isInstalled(APPS[idx][1])) {
                            statusViews[idx].setText(statusText(status));
                            statusViews[idx].setTextColor(Color.parseColor("#F2B33D"));
                            installHint.setText("会话返回结果码 " + status + "（"
                                    + statusText(status) + "），改用系统安装器重试。");
                            busyInstall = false;
                            fallbackInstall(idx);
                            return;
                        }
                        busyInstall = false;
                        installButton.setEnabled(true);
                        installButton.setText("一键安装全部");
                        installHint.setText("系统返回结果码 " + status + "，可再点一次继续。");
                    }
                });
            }
        };
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshInstalled();
        refreshShizukuState();
        refreshDhizukuState();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        // 从系统安装器返回时补一次刷新，避免停留在旧状态
        if (hasFocus) {
            refreshInstalled();
            refreshShizukuState();
            refreshDhizukuState();
        }
    }

    @Override
    protected void onDestroy() {
        InstallReceiver.listener = null;
        super.onDestroy();
    }

    private int dp(float v) {
        return (int) (getResources().getDisplayMetrics().density * v);
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#111215"));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(32), dp(22), dp(32));

        TextView title = new TextView(this);
        title.setText("Dhizuku 工具包");
        title.setTextColor(Color.WHITE);
        title.setTextSize(24);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("vivo / OriginOS 专用 · 四个组件已内置，装完可一键下发设备所有者");
        sub.setTextColor(Color.parseColor("#8E929A"));
        sub.setTextSize(13);
        sub.setPadding(0, dp(8), 0, dp(20));
        root.addView(sub);

        TextView flow = new TextView(this);
        flow.setText(FLOW);
        flow.setTextColor(Color.parseColor("#B9BEC7"));
        flow.setTextSize(12);
        flow.setLineSpacing(dp(3), 1f);
        flow.setPadding(dp(14), dp(14), dp(14), dp(14));
        flow.setBackgroundColor(Color.parseColor("#1A1C21"));
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.topMargin = dp(4);
        flp.bottomMargin = dp(8);
        flow.setLayoutParams(flp);
        root.addView(flow);

        for (int i = 0; i < APPS.length; i++) {
            root.addView(buildRow(i));
        }

        installButton = buildButton("一键安装全部", false);
        installButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onInstallClick();
            }
        });
        root.addView(installButton);

        installHint = new TextView(this);
        installHint.setTextColor(Color.parseColor("#8E929A"));
        installHint.setTextSize(12);
        installHint.setPadding(0, dp(10), 0, 0);
        installHint.setText("首次安装需允许本应用安装未知应用。");
        root.addView(installHint);

        Button refreshButton = buildButton("刷新安装状态", false);
        refreshButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                refreshWithDiagnosis();
            }
        });
        root.addView(refreshButton);

        Button restartButton = buildButton("重启本应用（刷新包信息）", false);
        restartButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                restartSelf();
            }
        });
        root.addView(restartButton);

        updateView = new TextView(this);
        updateView.setTextColor(Color.parseColor("#8E929A"));
        updateView.setTextSize(12);
        updateView.setPadding(0, dp(10), 0, 0);
        updateView.setText("当前版本 v" + versionName() + "，可在这里直接检查更新并覆盖安装。");
        root.addView(updateView);

        updateButton = buildButton("检查更新", false);
        updateButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                checkUpdate();
            }
        });
        root.addView(updateButton);

        root.addView(buildDivider());

        TextView secTitle = new TextView(this);
        secTitle.setText("一键激活");
        secTitle.setTextColor(Color.WHITE);
        secTitle.setTextSize(18);
        secTitle.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(secTitle);

        stateView = new TextView(this);
        stateView.setTextColor(Color.parseColor("#8E929A"));
        stateView.setTextSize(12);
        stateView.setPadding(0, dp(8), 0, dp(12));
        stateView.setText("点下面的按钮，自动预检多用户与账号，再下发设备所有者。");
        root.addView(stateView);

        dhizukuView = new TextView(this);
        dhizukuView.setTextColor(Color.parseColor("#8E929A"));
        dhizukuView.setTextSize(13);
        dhizukuView.setPadding(0, 0, 0, dp(6));
        root.addView(dhizukuView);

        shizukuView = new TextView(this);
        shizukuView.setTextColor(Color.parseColor("#8E929A"));
        shizukuView.setTextSize(13);
        shizukuView.setPadding(0, 0, 0, dp(10));
        root.addView(shizukuView);

        shizukuButton = buildButton("一键配对并启动 Shizuku", false);
        shizukuButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                launchShizuku();
            }
        });
        root.addView(shizukuButton);

        debugButton = buildButton("无线调试设置（启动 Shizuku 用）", false);
        debugButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openWirelessDebugSettings();
            }
        });
        root.addView(debugButton);

        activateButton = buildButton("一键激活 Dhizuku", true);
        activateButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivation();
            }
        });
        root.addView(activateButton);

        removeUsersButton = buildButton("删除非机主用户", false);
        removeUsersButton.setVisibility(View.GONE);
        removeUsersButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                removeExtraUsers();
            }
        });
        root.addView(removeUsersButton);

        uninstallButton = buildButton("卸载账号所属应用", false);
        uninstallButton.setVisibility(View.GONE);
        uninstallButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                uninstallAccountApp();
            }
        });
        root.addView(uninstallButton);

        dhizukuOpenButton = buildButton("打开遥测组件清理（设置里启动增强版）", false);
        dhizukuOpenButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                launchTelemetryCleaner();
            }
        });
        root.addView(dhizukuOpenButton);


        root.addView(buildDivider());

        TextView fixTitle = new TextView(this);
        fixTitle.setText("清理阻塞项（按顺序做）");
        fixTitle.setTextColor(Color.WHITE);
        fixTitle.setTextSize(18);
        fixTitle.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(fixTitle);

        TextView fixSub = new TextView(this);
        fixSub.setTextColor(Color.parseColor("#8E929A"));
        fixSub.setTextSize(12);
        fixSub.setPadding(0, dp(8), 0, dp(4));
        fixSub.setText("这三项任意一项没清，系统都会拒绝设置设备所有者。");
        root.addView(fixSub);

        Button accButton = buildButton("① 删除账户（含手动步骤）", false);
        accButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showGuide("① 删除账户",
                        ACC_GUIDE,
                        "自动尝试删除",
                        new Runnable() {
                            @Override
                            public void run() {
                                removeAllAccounts();
                            }
                        });
            }
        });
        root.addView(accButton);

        Button privacyButton = buildButton("② 重置原子隐私系统（含手动步骤）", false);
        privacyButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showGuide("② 重置原子隐私系统",
                        PRIVACY_GUIDE,
                        "自动移除该用户",
                        new Runnable() {
                            @Override
                            public void run() {
                                resetPrivacySpace();
                            }
                        });
            }
        });
        root.addView(privacyButton);

        Button doubaoButton = buildButton("③ 卸载豆包", false);
        doubaoButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmRun("卸载豆包",
                        "豆包自己就挂着一个账号，不卸载无法激活。卸载后需要重新安装使用。确定继续？",
                        new Runnable() {
                            @Override
                            public void run() {
                                uninstallDoubao();
                            }
                        });
            }
        });
        root.addView(doubaoButton);

        root.addView(buildDivider());

        TextView telTitle = new TextView(this);
        telTitle.setText("一键清理遥测组件");
        telTitle.setTextColor(Color.WHITE);
        telTitle.setTextSize(18);
        telTitle.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(telTitle);

        TextView telSub = new TextView(this);
        telSub.setText("设备注册、行为分析、自动注册短信这类上报组件，只动本机真实存在的那几个");
        telSub.setTextColor(Color.parseColor("#767B84"));
        telSub.setTextSize(12);
        telSub.setPadding(0, dp(6), 0, dp(10));
        root.addView(telSub);

        telemetryView = new TextView(this);
        telemetryView.setTextColor(Color.parseColor("#B9BEC7"));
        telemetryView.setTextSize(12);
        telemetryView.setBackgroundColor(Color.parseColor("#1B1D22"));
        telemetryView.setPadding(dp(14), dp(12), dp(14), dp(12));
        telemetryView.setText("还没扫描。点下面的按钮先看清单。");
        root.addView(telemetryView);

        cleanButton = buildButton("扫描并一键清理", true);
        cleanButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startClean(false);
            }
        });
        root.addView(cleanButton);

        restoreButton = buildButton("恢复已清理的组件", false);
        restoreButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startRestore();
            }
        });
        root.addView(restoreButton);

        customInput = new EditText(this);
        customInput.setHint("额外包名，例如 com.vendor.regservice");
        customInput.setHintTextColor(Color.parseColor("#5F646D"));
        customInput.setTextColor(Color.WHITE);
        customInput.setTextSize(13);
        customInput.setSingleLine(true);
        customInput.setBackgroundColor(Color.parseColor("#1B1D22"));
        customInput.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.topMargin = dp(10);
        customInput.setLayoutParams(cp);
        root.addView(customInput);

        Button addButton = buildButton("加入清单并扫描", false);
        addButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                addCustomTarget();
            }
        });
        root.addView(addButton);

        logView = new TextView(this);
        logView.setTextColor(Color.parseColor("#B9BEC7"));
        logView.setTextSize(11);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setPadding(dp(12), dp(12), dp(12), dp(12));
        logView.setBackgroundColor(Color.parseColor("#08090B"));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(14);
        logView.setLayoutParams(lp);
        logView.setText("等待操作…");
        logView.setTextIsSelectable(true);
        root.addView(logView);

        Button copyLog = buildButton("复制日志（反馈问题用）", false);
        copyLog.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    android.content.ClipboardManager cm =
                            (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(android.content.ClipData.newPlainText(
                            "toolbox-log", logView.getText().toString()));
                    Toast.makeText(MainActivity.this, "日志已复制", Toast.LENGTH_SHORT).show();
                } catch (Throwable t) {
                    Toast.makeText(MainActivity.this, "复制失败：" + t.getClass().getSimpleName(),
                            Toast.LENGTH_SHORT).show();
                }
            }
        });
        root.addView(copyLog);

        root.addView(buildDivider());

        TextView stopTitle = new TextView(this);
        stopTitle.setText("停用 Dhizuku");
        stopTitle.setTextColor(Color.WHITE);
        stopTitle.setTextSize(18);
        stopTitle.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(stopTitle);

        TextView stopSub = new TextView(this);
        stopSub.setTextColor(Color.parseColor("#8E929A"));
        stopSub.setTextSize(12);
        stopSub.setPadding(0, dp(8), 0, dp(4));
        stopSub.setText("撤销 Dhizuku 的设备所有者身份，不停用前它一直保持激活。");
        root.addView(stopSub);

        Button revokeButton = buildButton("取消 Dhizuku 激活（停止运行）", false);
        revokeButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmRun("取消 Dhizuku 激活",
                        "会撤销 Dhizuku 的设备所有者身份，它带来的功能立即失效（不会卸载应用）。确定继续？",
                        new Runnable() {
                            @Override
                            public void run() {
                                revokeDhizuku();
                            }
                        });
            }
        });
        root.addView(revokeButton);

        scroll.addView(root);
        setContentView(scroll);
    }

    // ===== 应用内更新：查 GitHub Release → 下载 → 覆盖安装 =====

    /** 当前应用版本名，取不到返回 "?"。 */
    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "?";
        }
    }

    /** 只比数字段，3.10 大于 3.9。 */
    private static int cmpVersion(String a, String b) {
        int[] x = versionNums(a);
        int[] y = versionNums(b);
        int n = Math.max(x.length, y.length);
        for (int i = 0; i < n; i++) {
            int p = i < x.length ? x[i] : 0;
            int q = i < y.length ? y[i] : 0;
            if (p != q) return p > q ? 1 : -1;
        }
        return 0;
    }

    private static int[] versionNums(String v) {
        java.util.List<Integer> out = new java.util.ArrayList<>();
        if (v != null) {
            StringBuilder cur = new StringBuilder();
            for (int i = 0; i < v.length(); i++) {
                char c = v.charAt(i);
                if (c >= '0' && c <= '9') {
                    cur.append(c);
                } else if (cur.length() > 0) {
                    out.add(Integer.parseInt(cur.toString()));
                    cur.setLength(0);
                }
            }
            if (cur.length() > 0) out.add(Integer.parseInt(cur.toString()));
        }
        int[] r = new int[out.size()];
        for (int i = 0; i < r.length; i++) r[i] = out.get(i);
        return r;
    }

    private void checkUpdate() {
        if (checkingUpdate || updatingSelf) return;
        checkingUpdate = true;
        updateButton.setEnabled(false);
        updateButton.setText("检查中…");
        updateView.setText("正在查询 GitHub 上的最新版本…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final String[] rel = fetchLatest();
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        checkingUpdate = false;
                        updateButton.setEnabled(true);
                        updateButton.setText("检查更新");
                        if (rel == null) {
                            updateView.setText("检查失败：网络不通或 GitHub 访问不了，可到 Release 页手动下载。");
                            return;
                        }
                        final String tag = rel[0];
                        final String url = rel[1];
                        String latest = tag.startsWith("v") ? tag.substring(1) : tag;
                        if (cmpVersion(latest, versionName()) <= 0) {
                            updateView.setText("已是最新版本 v" + versionName() + "。");
                            return;
                        }
                        confirmRun("发现新版本 " + tag,
                                "当前 v" + versionName() + "，最新 " + tag + "（" + rel[2] + "）。\n\n"
                                        + "下载后在本应用内直接覆盖安装，不用去网页重新下载；设备所有者与应用数据都不受影响。",
                                new Runnable() {
                                    @Override
                                    public void run() {
                                        downloadUpdate(url, tag, rel[3]);
                                    }
                                });
                    }
                });
            }
        }).start();
    }

    /** 返回 {tag, 下载直链, 体积文本}，失败返回 null。 */
    private String[] fetchLatest() {
        String[] viaMirror = fetchFromMirror();
        if (viaMirror != null) return viaMirror;
        String[] viaApi = fetchViaApi();
        if (viaApi != null) return viaApi;
        return fetchViaRedirect();
    }

    private String[] fetchViaApi() {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(
                    "https://api.github.com/repos/" + UPDATE_REPO + "/releases/latest").openConnection();
            c.setConnectTimeout(12000);
            c.setReadTimeout(15000);
            c.setRequestProperty("User-Agent", "DhizukuToolbox");
            c.setRequestProperty("Accept", "application/vnd.github+json");
            if (c.getResponseCode() != 200) return null;
            org.json.JSONObject o = new org.json.JSONObject(readAll(c.getInputStream()));
            String tag = o.optString("tag_name", "");
            if (tag.length() == 0) return null;
            String url = null;
            long size = 0;
            org.json.JSONArray arr = o.optJSONArray("assets");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    org.json.JSONObject a = arr.optJSONObject(i);
                    if (a == null) continue;
                    String u = a.optString("browser_download_url", "");
                    if (u.endsWith(".apk")) {
                        url = u;
                        size = a.optLong("size", 0);
                        break;
                    }
                }
            }
            if (url == null) url = assetUrl(tag);
            return new String[]{tag, url, size > 0 ? (size / 1048576) + " MB" : "未知大小", ""};
        } catch (Throwable t) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** 从镜像清单拿版本，成功返回 {tag, apk 地址, 体积文本, sha256}。 */
    private String[] fetchFromMirror() {
        for (String manifest : MIRROR_MANIFESTS) {
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(manifest).openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                c.setRequestProperty("User-Agent", "DhizukuToolbox");
                c.setRequestProperty("Cache-Control", "no-cache");
                if (c.getResponseCode() != 200) continue;
                org.json.JSONObject o = new org.json.JSONObject(readAll(c.getInputStream()));
                String ver = o.optString("version", "").trim();
                String url = o.optString("url", "").trim();
                if (ver.length() == 0 || url.length() == 0) continue;
                String tag = ver.startsWith("v") ? ver : "v" + ver;
                long size = o.optLong("size", 0);
                String sha = o.optString("sha256", "").trim();
                return new String[]{tag, url, size > 0 ? (size / 1048576) + " MB" : "未知大小", sha};
            } catch (Throwable ignored) {
            } finally {
                if (c != null) c.disconnect();
            }
        }
        return null;
    }

    private static String sha256Of(File f) {
        java.io.FileInputStream in = null;
        try {
            in = new java.io.FileInputStream(f);
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest()) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Throwable t) {
            return "";
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) { }
        }
    }

    private String assetUrl(String tag) {
        return "https://github.com/" + UPDATE_REPO + "/releases/download/" + tag
                + "/DhizukuToolbox-" + tag + ".apk";
    }

    /** API 限流时兜底：读 releases/latest 的跳转地址拿 tag。 */
    private String[] fetchViaRedirect() {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(
                    "https://github.com/" + UPDATE_REPO + "/releases/latest").openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(12000);
            c.setReadTimeout(15000);
            c.setRequestProperty("User-Agent", "DhizukuToolbox");
            c.getResponseCode();
            String loc = c.getHeaderField("Location");
            if (loc == null) return null;
            int idx = loc.lastIndexOf("/tag/");
            if (idx < 0) return null;
            String tag = loc.substring(idx + 5).trim();
            if (tag.length() == 0) return null;
            return new String[]{tag, assetUrl(tag), "约 11 MB", ""};
        } catch (Throwable t) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private void downloadUpdate(final String url, final String tag, final String expectSha) {
        updatingSelf = true;
        updateButton.setEnabled(false);
        updateButton.setText("下载中 0%");
        updateView.setText("正在下载 " + tag + "…");
        // 候选：先镜像给的地址，再试 GitHub Release，任何一条通就够
        final java.util.List<String> candidates = new java.util.ArrayList<>();
        if (url != null && url.length() > 0) candidates.add(url);
        String gh = assetUrl(tag);
        if (!candidates.contains(gh)) candidates.add(gh);
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    File dir = new File(getCacheDir(), "apk");
                    if (!dir.exists() && !dir.mkdirs()) throw new RuntimeException("无法创建缓存目录");
                    final File target = new File(dir, "DhizukuToolbox-" + tag + ".apk");
                    String src = null;
                    for (String cand : candidates) {
                        try {
                            downloadTo(cand, target);
                            src = cand;
                            break;
                        } catch (Throwable ignored) {
                            // 换下一条线路
                        }
                    }
                    if (src == null) throw new RuntimeException("所有下载线路都不通");
                    if (target.length() < 1024 * 1024) throw new RuntimeException("下载内容过小，可能被网关拦截");
                    if (expectSha != null && expectSha.length() == 64) {
                        String got = sha256Of(target);
                        if (!expectSha.equalsIgnoreCase(got)) {
                            target.delete();
                            throw new RuntimeException("校验不通过，文件可能被损坏或被替换");
                        }
                    }
                    installUpdate(target);
                    return;
                } catch (final Throwable t) {
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            updatingSelf = false;
                            updateButton.setEnabled(true);
                            updateButton.setText("检查更新");
                            updateView.setText("下载失败：" + t.getClass().getSimpleName()
                                    + (t.getMessage() == null ? "" : "（" + t.getMessage() + "）")
                                    + "，可重试，或到 dhizuku-toolbox.pages.dev 手动下载。");
                        }
                    });
                }
            }
        }).start();
    }

    /** 单条线路下载到目标文件，失败抛异常。 */
    private void downloadTo(String url, File target) throws Exception {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setInstanceFollowRedirects(true);
            c.setConnectTimeout(12000);
            c.setReadTimeout(30000);
            c.setRequestProperty("User-Agent", "DhizukuToolbox");
            int code = c.getResponseCode();
            if (code / 100 != 2 && code / 100 != 3) throw new RuntimeException("HTTP " + code);
            long total = c.getContentLength();
            InputStream in = c.getInputStream();
            OutputStream out = new FileOutputStream(target);
            byte[] buf = new byte[65536];
            long done = 0;
            int lastPct = -1;
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                done += n;
                if (total > 0) {
                    final int pct = (int) (done * 100 / total);
                    if (pct != lastPct && pct % 2 == 0) {
                        lastPct = pct;
                        handler.post(new Runnable() {
                            @Override
                            public void run() {
                                updateButton.setText("下载中 " + pct + "%");
                            }
                        });
                    }
                }
            }
            out.flush();
            out.close();
            in.close();
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private void installUpdate(final File apk) {
        handler.post(new Runnable() {
            @Override
            public void run() {
                updateButton.setText("安装中…");
                updateView.setText("下载完成，正在拉起系统安装界面…");
            }
        });
        try {
            PackageInstaller installer = getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams params =
                    new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            params.setAppPackageName(getPackageName());
            int sessionId = installer.createSession(params);
            PackageInstaller.Session session = installer.openSession(sessionId);
            InputStream in = new FileInputStream(apk);
            OutputStream out = session.openWrite("base.apk", 0, -1);
            byte[] buffer = new byte[65536];
            int read;
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
            }
            out.flush();
            session.fsync(out);
            out.close();
            in.close();
            Intent resultIntent = new Intent(this, InstallReceiver.class);
            resultIntent.setAction("com.toolbox.dhizuku.UPDATE_RESULT");
            android.app.PendingIntent pending = android.app.PendingIntent.getBroadcast(
                    this, sessionId, resultIntent,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT
                            | android.app.PendingIntent.FLAG_MUTABLE);
            session.commit(pending.getIntentSender());
            session.close();
        } catch (Throwable t) {
            // 会话不可用时退回系统安装器，包已经落在 ApkProvider 能读到的同名路径上
            try {
                Uri uri = Uri.parse("content://" + ApkProvider.AUTHORITY + "/" + apk.getName());
                Intent intent = new Intent(Intent.ACTION_VIEW);
                intent.setDataAndType(uri, "application/vnd.android.package-archive");
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
                return;
            } catch (Throwable ignored) {
            }
            updatingSelf = false;
            updateButton.setEnabled(true);
            updateButton.setText("检查更新");
            updateView.setText("安装失败：" + t.getClass().getSimpleName());
        }
    }

    private static String readAll(InputStream in) throws Exception {
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        return new String(bo.toByteArray(), "UTF-8");
    }

    private Button buildButton(String text, boolean primary) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(15);
        if (!primary) {
            b.setBackgroundColor(Color.parseColor("#2A2D33"));
            b.setTextColor(Color.WHITE);
        }
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
        p.topMargin = dp(10);
        b.setLayoutParams(p);
        return b;
    }

    private View buildDivider() {
        View v = new View(this);
        v.setBackgroundColor(Color.parseColor("#262A31"));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        p.topMargin = dp(26);
        p.bottomMargin = dp(24);
        v.setLayoutParams(p);
        return v;
    }

    private View buildRow(final int index) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(14));
        row.setBackgroundColor(Color.parseColor("#1B1D22"));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.bottomMargin = dp(10);
        row.setLayoutParams(rp);

        LinearLayout textBox = new LinearLayout(this);
        textBox.setOrientation(LinearLayout.VERTICAL);
        textBox.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView name = new TextView(this);
        name.setText(APPS[index][0]);
        name.setTextColor(Color.WHITE);
        name.setTextSize(15);
        textBox.addView(name);

        TextView desc = new TextView(this);
        desc.setText(APPS[index][3] + "  ·  " + APPS[index][1]);
        desc.setTextColor(Color.parseColor("#767B84"));
        desc.setTextSize(11);
        textBox.addView(desc);
        row.addView(textBox);

        TextView status = new TextView(this);
        status.setTextSize(12);
        statusViews[index] = status;
        row.addView(status);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!busyInstall) {
                    installAt(index);
                }
            }
        });
        return row;
    }

    private void refreshInstalled() {
        for (int i = 0; i < APPS.length; i++) {
            String version = installedVersion(APPS[i][1]);
            boolean ok = version != null;
            statusViews[i].setText(ok ? ("已安装 " + version) : "待安装");
            statusViews[i].setTextColor(ok
                    ? Color.parseColor("#4CD07D") : Color.parseColor("#8E929A"));
        }
    }

    /** 返回版本号；未安装返回 null。多条路径兜底，避免包可见性限制导致误判。 */
    private String installedVersion(String pkg) {
        try {
            return getPackageManager().getPackageInfo(pkg, 0).versionName;
        } catch (Throwable ignored) {
        }
        try {
            android.content.pm.PackageInfo info = getPackageManager().getPackageInfo(pkg, 0);
            return info.versionName;
        } catch (Throwable ignored) {
        }
        try {
            for (android.content.pm.PackageInfo pi : getPackageManager().getInstalledPackages(0)) {
                if (pkg.equals(pi.packageName)) {
                    return pi.versionName;
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private boolean isInstalled(String pkg) {
        return installedVersion(pkg) != null;
    }

    private void refreshWithDiagnosis() {
        refreshInstalled();
        new Thread(new Runnable() {
            @Override
            public void run() {
                diagnose();
            }
        }).start();
    }

    private void diagnose() {
        StringBuilder sb = new StringBuilder();
        sb.append("包管理器可见性自检：\n");
        int total = -1;
        try {
            total = getPackageManager().getInstalledPackages(0).size();
        } catch (Throwable ignored) {
        }
        sb.append("  queryAllPackages=")
                .append(checkSelfPermission("android.permission.QUERY_ALL_PACKAGES")
                        == PackageManager.PERMISSION_GRANTED ? "已授予" : "未授予")
                .append("，可见包数=").append(total).append('\n');
        for (String[] app : APPS) {
            String v;
            try {
                v = getPackageManager().getPackageInfo(app[1], 0).versionName;
            } catch (Throwable t) {
                v = "查不到（" + t.getClass().getSimpleName() + "）";
            }
            sb.append("· ").append(app[1]).append(" → ").append(v).append('\n');
        }
        log(sb.toString());
        // 按关键词把真实存在的相近包名列出来，防止包名再次对不上
        try {
            StringBuilder kw = new StringBuilder("含关键词的已装包：\n");
            String[] keys = {"shizuku", "dhizuku", "shellbox", "telemetry", "labs"};
            int hit = 0;
            for (android.content.pm.PackageInfo pi : getPackageManager().getInstalledPackages(0)) {
                String lower = pi.packageName.toLowerCase();
                for (String k : keys) {
                    if (lower.contains(k)) {
                        kw.append("· ").append(pi.packageName)
                                .append("  ").append(pi.versionName).append('\n');
                        hit++;
                        break;
                    }
                }
            }
            if (hit == 0) {
                kw.append("（一个都没有，说明这些应用确实没装到本机）\n");
            }
            log(kw.toString());
        } catch (Throwable t) {
            log("关键词扫描失败：" + t);
        }
        // Shizuku 已授权时用 shell 再核一遍，这条路径不受包可见性限制
        try {
            if (rikka.shizuku.Shizuku.pingBinder()
                    && rikka.shizuku.Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                String out = exec("pm list packages | grep -iE "
                        + "\"shizuku|dhizuku|shellbox|telemetry\"");
                log("shell 核查（pm list packages）：\n" + (out.trim().isEmpty() ? "（空）" : out.trim()));
                for (String[] app : APPS) {
                    String path = exec("pm path " + app[1]).trim();
                    log("pm path " + app[1] + " → " + (path.isEmpty() ? "（空）" : path));
                }
            } else {
                log("Shizuku 未运行或未授权，跳过 shell 核查。");
            }
        } catch (Throwable t) {
            log("shell 核查失败：" + t);
        }
    }

    /** 重启本进程，用于确认是否为包信息缓存未刷新。 */
    private void restartSelf() {
        try {
            Intent i = getPackageManager().getLaunchIntentForPackage(getPackageName());
            if (i != null) {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                android.app.PendingIntent pi = android.app.PendingIntent.getActivity(
                        this, 0, i, android.app.PendingIntent.FLAG_UPDATE_CURRENT
                                | android.app.PendingIntent.FLAG_IMMUTABLE);
                android.app.AlarmManager am =
                        (android.app.AlarmManager) getSystemService(ALARM_SERVICE);
                if (am != null) {
                    am.set(android.app.AlarmManager.RTC, System.currentTimeMillis() + 400, pi);
                }
            }
        } catch (Throwable ignored) {
        }
        finish();
        android.os.Process.killProcess(android.os.Process.myPid());
        System.exit(0);
    }

    private boolean canInstall() {
        return getPackageManager().canRequestPackageInstalls();
    }

    private void onInstallClick() {
        if (busyInstall) {
            return;
        }
        if (!canInstall()) {
            installHint.setText("请在本页打开「允许安装未知应用」，返回后再点一次。");
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getPackageName())));
            } catch (Throwable t) {
                startActivity(new Intent(Settings.ACTION_SECURITY_SETTINGS));
            }
            return;
        }
        int next = -1;
        for (int i = 0; i < APPS.length; i++) {
            if (!isInstalled(APPS[i][1])) {
                next = i;
                break;
            }
        }
        if (next == -1) {
            installHint.setText("四个组件都已安装，可以点下面的「一键激活」。");
            return;
        }
        installAt(next);
    }

    private void installAt(final int index) {
        if (isInstalled(APPS[index][1])) {
            advanceFrom(index);
            return;
        }
        if (!canInstall()) {
            installHint.setText("请先允许安装未知应用。");
            return;
        }
        busyInstall = true;
        fallbackTried = false;
        currentIndex = index;
        installButton.setEnabled(false);
        installButton.setText("安装中…");
        statusViews[index].setText("安装中");
        statusViews[index].setTextColor(Color.parseColor("#F2B33D"));
        installHint.setText("正在拉起系统安装界面：" + APPS[index][0] + "，点「安装」后自动进下一个。");

        try {
            PackageInstaller installer = getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams params =
                    new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            params.setAppPackageName(APPS[index][1]);
            int sessionId = installer.createSession(params);
            PackageInstaller.Session session = installer.openSession(sessionId);

            InputStream in = getAssets().open(APPS[index][2]);
            OutputStream out = session.openWrite("base.apk", 0, -1);
            byte[] buffer = new byte[65536];
            int read;
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
            }
            out.flush();
            // 必须 fsync，否则系统可能读到还没落盘的半截文件，判定为无效（结果码 4）
            session.fsync(out);
            out.close();
            in.close();

            Intent resultIntent = new Intent(this, InstallReceiver.class);
            resultIntent.setAction("com.toolbox.dhizuku.INSTALL_RESULT");
            android.app.PendingIntent pending = android.app.PendingIntent.getBroadcast(
                    this, sessionId, resultIntent,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT
                            | android.app.PendingIntent.FLAG_MUTABLE);
            session.commit(pending.getIntentSender());
            session.close();

            pollInstalled(index, System.currentTimeMillis());
        } catch (Throwable t) {
            statusViews[index].setText("改用系统安装器");
            statusViews[index].setTextColor(Color.parseColor("#F2B33D"));
            installHint.setText("安装会话不可用（" + t.getClass().getSimpleName()
                    + "），改用系统安装器打开同一个包。");
            fallbackInstall(index);
        }
    }

    /** 备用通道：把 assets 里的包交给系统安装器，绕开会话被拒的情况。 */
    private void fallbackInstall(final int index) {
        busyInstall = true;
        currentIndex = index;
        installButton.setEnabled(false);
        installButton.setText("安装中…");
        try {
            Uri uri = Uri.parse("content://" + ApkProvider.AUTHORITY + "/" + APPS[index][2]);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            installHint.setText("已交给系统安装器：" + APPS[index][0] + "，装完返回本页会自动继续。");
        } catch (Throwable t) {
            busyInstall = false;
            installButton.setEnabled(true);
            installButton.setText("一键安装全部");
            statusViews[index].setText("失败");
            statusViews[index].setTextColor(Color.parseColor("#E05B5B"));
            installHint.setText("两种安装方式都没打开：" + t);
            return;
        }
        pollInstalled(index, System.currentTimeMillis());
    }

    private String statusText(int code) {
        switch (code) {
            case 1:
                return "通用失败";
            case 2:
                return "被系统拦截";
            case 3:
                return "已取消";
            case 4:
                return "安装包无效或解析失败";
            case 5:
                return "与已装版本冲突（签名不同）";
            case 6:
                return "存储空间不足";
            case 7:
                return "与系统不兼容";
            case 8:
                return "超时";
            default:
                return "结果码 " + code;
        }
    }

    private void pollInstalled(final int index, final long startAt) {
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (isInstalled(APPS[index][1])) {
                    refreshInstalled();
                    busyInstall = false;
                    installButton.setEnabled(true);
                    installButton.setText("一键安装全部");
                    advanceFrom(index);
                    return;
                }
                if (System.currentTimeMillis() - startAt > 150000L) {
                    statusViews[index].setText("未完成");
                    statusViews[index].setTextColor(Color.parseColor("#8E929A"));
                    busyInstall = false;
                    installButton.setEnabled(true);
                    installButton.setText("继续安装");
                    installHint.setText(APPS[index][0] + " 没装完，可再点一次继续。");
                    return;
                }
                // 25 秒还看不到安装界面，说明系统把确认界面拦了，直接切系统安装器
                if (!fallbackTried && System.currentTimeMillis() - startAt > 25000L) {
                    fallbackTried = true;
                    installHint.setText("没等到安装界面，改用系统安装器打开同一个包。");
                    fallbackInstall(index);
                    return;
                }
                handler.postDelayed(this, 700);
            }
        }, 900);
    }

    private void advanceFrom(int index) {
        for (int i = index + 1; i < APPS.length; i++) {
            if (!isInstalled(APPS[i][1])) {
                final int next = i;
                handler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        installAt(next);
                    }
                }, 600);
                return;
            }
        }
        refreshInstalled();
        installButton.setEnabled(true);
        installButton.setText("一键安装全部");
        installHint.setText("四个组件都已安装，可以点下面的「一键激活」。");
    }

    // ---------------- 一键激活 ----------------

    private boolean shizukuRunning() {
        try {
            return rikka.shizuku.Shizuku.pingBinder();
        } catch (Throwable t) {
            return false;
        }
    }

    /** Dhizuku 的运行状态：是否已作为设备所有者/管理员在跑。 */
    private void refreshDhizukuState() {
        if (dhizukuView == null) {
            return;
        }
        boolean installed = isInstalled(DHIZUKU_PKG);
        if (!installed) {
            dhizukuView.setText("Dhizuku：未安装。点上面的安装。");
            dhizukuView.setTextColor(Color.parseColor("#F2B33D"));
            return;
        }
        String ver = "";
        try {
            ver = getPackageManager().getPackageInfo(DHIZUKU_PKG, 0).versionName;
        } catch (Throwable ignored) {
        }
        boolean owner = false;
        boolean admin = false;
        try {
            android.app.admin.DevicePolicyManager dpm =
                    (android.app.admin.DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
            if (dpm != null) {
                owner = dpm.isDeviceOwnerApp(DHIZUKU_PKG);
                admin = dpm.isAdminActive(new ComponentName(DHIZUKU_PKG,
                        "com.rosan.dhizuku.server.DhizukuDAReceiver"));
            }
        } catch (Throwable ignored) {
        }

        if (owner) {
            dhizukuView.setText("Dhizuku：" + ver + " 已激活运行中（设备所有者）");
            dhizukuView.setTextColor(Color.parseColor("#4CC38A"));
        } else if (admin) {
            dhizukuView.setText("Dhizuku：" + ver + " 已注册为设备管理员，但还不是设备所有者");
            dhizukuView.setTextColor(Color.parseColor("#F2B33D"));
        } else {
            dhizukuView.setText("Dhizuku：" + ver + " 已安装，未激活");
            dhizukuView.setTextColor(Color.parseColor("#F2B33D"));
        }
    }

    private void refreshShizukuState() {
        if (shizukuView == null) {
            return;
        }
        final boolean running = shizukuRunning();
        boolean installed = isInstalled(SHIZUKU_PKG);
        if (!installed) {
            shizukuView.setText("Shizuku：未安装。请先在上面安装。");
            shizukuView.setTextColor(Color.parseColor("#F2B33D"));
        } else if (running) {
            shizukuView.setText("Shizuku：已运行，可以直接一键激活。");
            shizukuView.setTextColor(Color.parseColor("#4CC38A"));
        } else {
            shizukuView.setText("Shizuku：未运行。点下面启动，用无线调试配对一次即可。");
            shizukuView.setTextColor(Color.parseColor("#F2B33D"));
        }
        if (shizukuButton != null) {
            shizukuButton.setText(running ? "Shizuku 已运行" : "一键配对并启动 Shizuku");
        }
    }

    /** 打开 Shizuku 的启动界面。非 root 启动必须走无线调试，这一步只能由 Shizuku 自己完成。 */
    /** 无线调试开关是否已打开（Android 11+ 才会暴露这个键）。 */
    private boolean wirelessDebuggingOn() {
        try {
            return Settings.Global.getInt(getContentResolver(), "adb_wifi_enabled", 0) == 1;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean startActivityQuiet(Intent it) {
        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(it);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * 一键配对：按 无线调试开关 → Shizuku 配对页 的顺序自动推进，
     * 只剩「在 Shizuku 里填 6 位配对码」这一步必须人工完成。
     */
    private void launchShizuku() {
        if (shizukuRunning()) {
            Toast.makeText(this, "Shizuku 已在运行", Toast.LENGTH_SHORT).show();
            refreshShizukuState();
            return;
        }
        if (!isInstalled(SHIZUKU_PKG)) {
            Toast.makeText(this, "Shizuku 还没装，先点上面的安装", Toast.LENGTH_LONG).show();
            return;
        }

        if (!wirelessDebuggingOn()) {
            Intent wifi = new Intent("android.settings.WIRELESS_DEBUGGING");
            if (!startActivityQuiet(wifi)) {
                openWirelessDebugSettings();
            }
            installHint.setText("先把「无线调试」打开（保持手机连 Wi-Fi），再回来点一次，我会直接拉起配对。");
            Toast.makeText(this, "已打开无线调试设置，打开开关后回来再点一次", Toast.LENGTH_LONG).show();
            return;
        }

        // 无线调试已开：直接进 Shizuku 的配对页
        Intent pair = new Intent();
        pair.setComponent(new ComponentName(SHIZUKU_PKG, "moe.shizuku.manager.adb.AdbPairingTutorialActivity"));
        if (startActivityQuiet(pair)) {
            installHint.setText("配对输入框在通知栏里。下拉通知找 Shizuku 那条，输 6 位码后回弹窗点「配对」。");
            return;
        }
        Intent starter = new Intent();
        starter.setComponent(new ComponentName(SHIZUKU_PKG, "moe.shizuku.manager.starter.StarterActivity"));
        if (startActivityQuiet(starter)) {
            installHint.setText("点「通过无线调试启动」，配对码输入框在通知栏里；填完点「配对」，再回本页。");
            return;
        }
        Intent main = getPackageManager().getLaunchIntentForPackage(SHIZUKU_PKG);
        if (main != null && startActivityQuiet(main)) {
            installHint.setText("在 Shizuku 主界面点「启动」，按提示配对并启动。");
            return;
        }
        Toast.makeText(this, "打不开 Shizuku，可能未安装", Toast.LENGTH_SHORT).show();
    }

    /** 打开遥测组件清理；增强版开关在它自己的设置里，需要手动打开。 */
    private void launchTelemetryCleaner() {
        if (!isInstalled(TELEMETRY_PKG)) {
            Toast.makeText(this, "遥测组件清理还没装，先点上面的安装", Toast.LENGTH_LONG).show();
            return;
        }
        Intent main = getPackageManager().getLaunchIntentForPackage(TELEMETRY_PKG);
        if (main != null && startActivityQuiet(main)) {
            installHint.setText("进「设置」把「增强版」打开，清理才会走 Dhizuku 增强权限。");
            return;
        }
        Toast.makeText(this, "打不开遥测组件清理", Toast.LENGTH_SHORT).show();
    }

    private void openWirelessDebugSettings() {
        Intent it = new Intent(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(it);
            installHint.setText("打开「无线调试」开关后回 Shizuku 点「启动」，会弹出配对码。");
        } catch (Throwable t) {
            Toast.makeText(this, "打不开开发者选项：" + t.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
        }
    }

    private void startActivation() {
        if (busyActivate) {
            return;
        }
        if (!isInstalled(DHIZUKU_PKG)) {
            log("没检测到 Dhizuku 安装记录，仍然继续尝试：如果确实没装，系统会直接报 unknown admin。");
        }
        busyActivate = true;
        activateButton.setEnabled(false);
        activateButton.setText("处理中…");
        logView.setText("");
        removeUsersButton.setVisibility(View.GONE);
        uninstallButton.setVisibility(View.GONE);

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    doActivate();
                } catch (Throwable t) {
                    log("出错：" + t.getClass().getSimpleName() + " "
                            + (t.getMessage() == null ? "" : t.getMessage()));
                } finally {
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            busyActivate = false;
                            activateButton.setEnabled(true);
                            activateButton.setText("一键激活 Dhizuku");
                        }
                    });
                }
            }
        }).start();
    }

    private void doActivate() {
        log("① 检查 Shizuku 状态");
        if (!rikka.shizuku.Shizuku.pingBinder()) {
            log("Shizuku 未运行。已帮你打开 Shizuku，用无线调试启动后回来再点一次。");
            setState("Shizuku 未运行，已打开 Shizuku。");
            handler.post(new Runnable() {
                @Override
                public void run() {
                    launchShizuku();
                }
            });
            return;
        }
        int perm = rikka.shizuku.Shizuku.checkSelfPermission();
        if (perm != PackageManager.PERMISSION_GRANTED) {
            log("Shizuku 已运行，但本应用还没有授权。正在弹出授权请求…");
            handler.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        rikka.shizuku.Shizuku.requestPermission(REQ_SHIZUKU);
                    } catch (Throwable t) {
                        log("请求授权失败：" + t);
                    }
                }
            });
            setState("请在弹窗里允许 Shizuku 授权，然后再点一次。");
            return;
        }
        log("Shizuku 已运行且已授权。");

        log("② 预检：多用户");
        String users = exec("pm list users");
        extraUsers.clear();
        Matcher um = Pattern.compile("UserInfo\\{(\\d+):").matcher(users);
        while (um.find()) {
            int id = Integer.parseInt(um.group(1));
            if (id != 0) {
                extraUsers.add(id);
            }
        }
        if (extraUsers.isEmpty()) {
            log("只剩机主用户，通过。");
        } else {
            log("发现额外用户：" + extraUsers + "，这是 Android 拒绝设置设备所有者的原因。");
        }

        log("③ 预检：系统账号");
        String accounts = exec("dumpsys account");
        accountPackages.clear();
        Matcher am = Pattern.compile("Account \\{name=([^,]+), type=([^}]+)\\}").matcher(accounts);
        while (am.find()) {
            accountPackages.add(am.group(2).trim());
            log("账号 " + am.group(1).trim() + " → " + am.group(2).trim());
        }
        if (accountPackages.isEmpty()) {
            log("没有系统账号，通过。");
        }

        log("④ 预检：是否已有设备所有者");
        String owners = exec("dpm list owners");
        log("dpm list owners → " + (owners.trim().isEmpty() ? "（空）" : owners.trim()));
        String policy = exec("dumpsys device_policy");
        if (policy.contains(DHIZUKU_PKG)) {
            log("检测到 Dhizuku 已在设备策略里，尝试确认状态…");
        }
        if (owners.contains("Device Owner") || owners.contains("Profile Owner")) {
            log("注意：系统里已经有设备所有者了。一个设备只能有一个，先撤销它才能激活 Dhizuku。");
            setState("系统已有设备所有者，需先撤销再激活。");
        }

        if (!extraUsers.isEmpty() || !accountPackages.isEmpty()) {
            log("");
            log("结论：先清掉上面这些再激活，否则系统会直接拒绝。");
            setState("存在阻塞项：" + (extraUsers.isEmpty() ? "" : "额外用户 ")
                    + (accountPackages.isEmpty() ? "" : "系统账号 "));
            handler.post(new Runnable() {
                @Override
                public void run() {
                    if (!extraUsers.isEmpty()) {
                        removeUsersButton.setText("删除非机主用户（" + extraUsers.size() + " 个）");
                        removeUsersButton.setVisibility(View.VISIBLE);
                    }
                    if (!accountPackages.isEmpty()) {
                        uninstallButton.setText("卸载账号所属应用（" + accountPackages.size() + " 个）");
                        uninstallButton.setVisibility(View.VISIBLE);
                    }
                }
            });
            return;
        }

        log("⑤ 下发设备所有者命令");
        String out = exec("dpm set-device-owner " + DHIZUKU_ADMIN);
        log(out.trim().isEmpty() ? "（无输出）" : out.trim());

        log("⑥ 复查");
        String check = exec("dumpsys device_policy");
        boolean ok = check.contains("Device Owner") && check.contains(DHIZUKU_PKG);
        if (ok) {
            log("Dhizuku 已成为设备所有者。");
            log("下一步：打开「遥测组件清理」→ 设置 → 启动「增强版」，它才会走 Dhizuku；只走 Shizuku 时是普通权限。");
            setState("已激活。去遥测组件清理 → 设置 → 启动「增强版」。");
            handler.post(new Runnable() {
                @Override
                public void run() {
                    if (dhizukuOpenButton != null) {
                        dhizukuOpenButton.setText("① 打开遥测组件清理 → 设置 → 启动增强版");
                    }
                }
            });
        } else {
            log("没有读到设备所有者状态。若命令成功但显示未变，可在 Dhizuku 里强制停止后重开。");
            setState("命令已执行，状态待确认。");
        }
    }

    private static final String FLOW =
            "适用机型：vivo（OriginOS / Funtouch OS）。\n"
            + "清理步骤是按 vivo 的原子隐私系统、vivo 账号结构写的，其它品牌请换成对应入口。\n\n"
            + "操作流程（从上往下做，别跳步）\n\n"
            + "1. 四个组件逐个装好，四行都显示「已安装」才算完。\n\n"
            + "2. 「一键配对并启动 Shizuku」：开无线调试 → 在 Shizuku 里点「通过无线调试启动」。\n"
            + "    配对输入框其实是一条通知，常被系统折叠：先给 Shizuku 开通知权限、关「静默通知」、\n"
            + "    开横幅，并在 i管家放行自启动与后台高耗电；六位码出现后别关弹窗，\n"
            + "    下拉通知栏展开 Shizuku 通知输入配对码，再回系统弹窗点「配对」。\n"
            + "    回到本页 Shizuku 状态行变绿，并在弹窗里点「允许」授权。\n\n"
            + "3. 「清理阻塞项」三步按顺序做：\n"
            + "    ① 删除账户 → ② 重置原子隐私系统 → ③ 卸载豆包。\n"
            + "    每步都有手动指引，做完回本页确认日志里账号为空、只剩机主用户。\n\n"
            + "4. 回顶部点「一键激活 Dhizuku」，等日志跑完。\n\n"
            + "5. 看激活区第一行：变绿显示「已激活运行中（设备所有者）」即成功。\n\n"
            + "6. 打开「遥测组件清理」，进它的设置把「增强版」开关打开——\n"
            + "    不打开就只走 Shizuku 的普通权限，增强功能不生效。\n\n"
            + "7. 之后可把豆包装回来；页尾的「取消 Dhizuku 激活」只在需要回退时用。";

    private static final String ACC_GUIDE =
            "厂商系统里账号常常删不掉，按下面的步骤走最稳：\n\n"
            + "1. 打开「设置 → 账户与同步」（部分机型叫「账户」）。\n\n"
            + "2. 逐个点开列表里的账户：vivo 账号、Google、以及各大 App 账号。\n\n"
            + "3. 点右上角「⋮」或滑到页面底部，选「移除账户」并确认。\n\n"
            + "4. 如果账号是某个 App 自己挂的（豆包 / 微信 这类），光删账号不行：\n"
            + "    设置 → 应用 → 该应用 → 存储 → 清除数据；或者直接卸载该应用。\n\n"
            + "5. 清完回本页点「自动尝试删除」或「复查安装状态」，日志里账号列表为空即通过。\n\n"
            + "提示：账号没清完时，dpm 一定报「already has accounts」，这是最常见的失败原因。";

    private static final String PRIVACY_GUIDE =
            "原子隐私系统本质是系统创建的一个独立用户，存在就无法设置设备所有者：\n\n"
            + "1. 打开「设置 → 原子隐私系统」。\n\n"
            + "2. 页面右上角「⋮ / 设置」→ 选「重置原子隐私系统」。\n\n"
            + "3. 输入锁屏密码确认，等待重置完成（空间内数据会全部清空）。\n\n"
            + "4. 找不到入口时：桌面长按「原子隐私系统」图标 → 应用信息 → 存储 → 清除数据，\n"
            + "    再回设置里关闭该功能。\n\n"
            + "5. 回本页点「自动移除该用户」，用户列表只剩 UserInfo{0:...} 即通过。";

    private void showGuide(String title, String guide, String autoLabel, final Runnable auto) {
        new android.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(guide)
                .setNegativeButton("知道了", null)
                .setPositiveButton(autoLabel, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int w) {
                        auto.run();
                    }
                })
                .show();
    }

    private void confirmRun(String title, String msg, final Runnable action) {
        new android.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(msg)
                .setNegativeButton("取消", null)
                .setPositiveButton("继续", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int w) {
                        action.run();
                    }
                })
                .show();
    }

    /** ① 删除系统里所有账号：账号本质属于其应用，清应用数据即可连带删除账号。 */
    private void removeAllAccounts() {
        if (busyActivate) {
            return;
        }
        busyActivate = true;
        log("");
        log("① 删除账户");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!requireShizuku()) {
                        return;
                    }
                    String dump = exec("dumpsys account");
                    java.util.LinkedHashSet<String> types = new java.util.LinkedHashSet<>();
                    Matcher am = Pattern.compile("Account \\{name=([^,]+), type=([^}]+)\\}").matcher(dump);
                    while (am.find()) {
                        types.add(am.group(2).trim());
                        log("账号 " + am.group(1).trim() + " → " + am.group(2).trim());
                    }
                    if (types.isEmpty()) {
                        log("没有账号，已通过。");
                        return;
                    }
                    for (String type : types) {
                        String pkg = type;
                        if (!isInstalled(pkg)) {
                            log("账号类型 " + type + " 不对应已安装应用，需要在 设置→账号 里手动删除。");
                            continue;
                        }
                        String r = exec("pm clear " + pkg);
                        log("pm clear " + pkg + " → " + r.trim().replace("\n", " "));
                    }
                    String after = exec("dumpsys account");
                    Matcher am2 = Pattern.compile("Account \\{name=([^,]+), type=([^}]+)\\}").matcher(after);
                    int left = 0;
                    while (am2.find()) {
                        left++;
                        log("仍存在：" + am2.group(1).trim() + " → " + am2.group(2).trim());
                    }
                    log(left == 0 ? "账号已全部清空。" : "还剩 " + left + " 个账号，去 设置→账号 手动删掉。");
                } finally {
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            busyActivate = false;
                        }
                    });
                }
            }
        }).start();
    }

    /** ② 原子隐私系统会创建一个额外用户，直接 remove-user 即可解除阻塞。 */
    private void resetPrivacySpace() {
        if (busyActivate) {
            return;
        }
        busyActivate = true;
        log("");
        log("② 重置原子隐私系统");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!requireShizuku()) {
                        return;
                    }
                    String users = exec("pm list users");
                    log(users.trim());
                    java.util.LinkedHashSet<Integer> ids = new java.util.LinkedHashSet<>();
                    Matcher um = Pattern.compile("UserInfo\\{(\\d+):([^:}]*):").matcher(users);
                    while (um.find()) {
                        int id = Integer.parseInt(um.group(1));
                        String name = um.group(2);
                        if (id != 0) {
                            ids.add(id);
                            log("发现额外用户 " + id + "（" + name + "）");
                        }
                    }
                    if (ids.isEmpty()) {
                        log("只有机主用户，已通过。");
                        return;
                    }
                    for (Integer id : ids) {
                        String r = exec("pm remove-user " + id);
                        log("pm remove-user " + id + " → " + r.trim().replace("\n", " "));
                    }
                    log("用户列表复查：");
                    log(exec("pm list users").trim());
                    log("如果还有残留，去 设置→原子隐私系统→右上角设置→重置 一次。");
                } finally {
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            busyActivate = false;
                        }
                    });
                }
            }
        }).start();
    }

    /** ③ 豆包自己带账号，不卸载无法激活。 */
    private void uninstallDoubao() {
        if (busyActivate) {
            return;
        }
        busyActivate = true;
        log("");
        log("③ 卸载豆包");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!requireShizuku()) {
                        return;
                    }
                    if (!isInstalled(DOUBAO_PKG)) {
                        log("没检测到豆包安装记录，跳过。");
                        return;
                    }
                    String r = exec("pm uninstall --user 0 " + DOUBAO_PKG);
                    log("pm uninstall " + DOUBAO_PKG + " → " + r.trim().replace("\n", " "));
                    log(isInstalled(DOUBAO_PKG) ? "卸载未成功，去 设置→应用 手动卸载。" : "豆包已卸载，可以回去点「一键激活」。");
                } finally {
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            busyActivate = false;
                        }
                    });
                }
            }
        }).start();
    }

    private boolean requireShizuku() {
        if (!rikka.shizuku.Shizuku.pingBinder()) {
            log("Shizuku 未运行，先点上面的「一键配对并启动 Shizuku」。");
            return false;
        }
        if (rikka.shizuku.Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            log("还没有 Shizuku 授权，先在一键激活里允许授权。");
            handler.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        rikka.shizuku.Shizuku.requestPermission(REQ_SHIZUKU);
                    } catch (Throwable ignored) {
                    }
                }
            });
            return false;
        }
        return true;
    }

    /** ④ 撤销 Dhizuku 的设备所有者身份。 */
    private void revokeDhizuku() {
        if (busyActivate) {
            return;
        }
        busyActivate = true;
        log("");
        log("④ 取消 Dhizuku 激活");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!requireShizuku()) {
                        return;
                    }
                    String before = exec("dpm list owners");
                    log("当前所有者：" + (before.trim().isEmpty() ? "（空）" : before.trim().replace("\n", " ; ")));

                    String r = exec("dpm remove-active-admin " + DHIZUKU_ADMIN);
                    log("dpm remove-active-admin → " + (r.trim().isEmpty() ? "（无输出）" : r.trim().replace("\n", " ")));

                    String after = exec("dpm list owners");
                    log("复查所有者：" + (after.trim().isEmpty() ? "（空）" : after.trim().replace("\n", " ; ")));

                    boolean stillOwner = after.contains(DHIZUKU_PKG);
                    if (!stillOwner) {
                        log("已取消，Dhizuku 不再是设备所有者。");
                        return;
                    }
                    // dpm 拒绝时（正式版系统的常见结果），改从 Dhizuku 自己的界面撤销
                    log("dpm 没能移除。厂商系统通常只允许所有者自己被移除，改从 Dhizuku 界面撤销。");
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            Intent it = new Intent();
                            it.setComponent(new ComponentName(DHIZUKU_PKG,
                                    "com.rosan.dhizuku.ui.activity.SettingsActivity"));
                            if (!startActivityQuiet(it)) {
                                Intent main = getPackageManager().getLaunchIntentForPackage(DHIZUKU_PKG);
                                if (main == null || !startActivityQuiet(main)) {
                                    Toast.makeText(MainActivity.this, "打不开 Dhizuku", Toast.LENGTH_SHORT).show();
                                }
                            } else {
                                installHint.setText("在 Dhizuku 里点右上角菜单 →「取消激活 / 停用」，完成后回本页复查。");
                            }
                        }
                    });
                } finally {
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            busyActivate = false;
                        }
                    });
                }
            }
        }).start();
    }

    private void removeExtraUsers() {
        if (busyActivate || extraUsers.isEmpty()) {
            return;
        }
        busyActivate = true;
        activateButton.setEnabled(false);
        log("");
        log("开始删除多余用户…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!rikka.shizuku.Shizuku.pingBinder()) {
                        log("Shizuku 已断开，重新启动后再试。");
                        return;
                    }
                    for (Integer id : new ArrayList<>(extraUsers)) {
                        String r = exec("pm remove-user " + id);
                        log("pm remove-user " + id + " → " + r.trim().replace("\n", " "));
                    }
                    String users = exec("pm list users");
                    log("现在用户列表：");
                    log(users.trim());
                } finally {
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            busyActivate = false;
                            activateButton.setEnabled(true);
                        }
                    });
                }
            }
        }).start();
    }

    private void uninstallAccountApp() {
        if (accountPackages.isEmpty()) {
            return;
        }
        String pkg = accountPackages.iterator().next();
        log("");
        log("准备卸载账号所属应用：" + pkg + "（应用内账号清数据无效，只能卸载）");
        try {
            startActivity(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + pkg)));
        } catch (Throwable t) {
            log("打不开卸载界面：" + t);
        }
    }

    // ---------------- 一键清理遥测组件 ----------------

    private void addCustomTarget() {
        final String pkg = customInput.getText().toString().trim();
        if (pkg.length() == 0) {
            logView.setText("先填一个包名。");
            return;
        }
        for (String[] t : targets) {
            if (t[0].equals(pkg)) {
                logView.setText("清单里已有 " + pkg);
                return;
            }
        }
        targets.add(new String[]{pkg, "自定义"});
        customInput.setText("");
        logView.setText("已加入清单：" + pkg);
        startClean(true);
    }

    private void startClean(final boolean scanOnly) {
        if (busyClean) {
            return;
        }
        if (targets.isEmpty()) {
            for (String[] t : TELEMETRY) {
                targets.add(new String[]{t[0], t[1]});
            }
        }
        busyClean = true;
        cleanButton.setEnabled(false);
        restoreButton.setEnabled(false);
        cleanButton.setText(scanOnly ? "扫描中…" : "清理中…");
        if (!scanOnly) {
            logView.setText("");
        }

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!ensureShizuku()) {
                        return;
                    }
                    Set<String> installed = listPackages(false);
                    Set<String> known = listPackages(true);
                    StringBuilder sb = new StringBuilder();
                    int found = 0;
                    for (String[] t : targets) {
                        if (installed.contains(t[0])) {
                            found++;
                        }
                    }
                    sb.append("本机命中 ").append(found).append(" 项（清单共 ")
                            .append(targets.size()).append(" 项）\n");
                    for (String[] t : targets) {
                        String state;
                        if (installed.contains(t[0])) {
                            state = "待清理";
                        } else if (known.contains(t[0])) {
                            state = "已清理";
                        } else {
                            continue;
                        }
                        sb.append("· ").append(t[0]).append("  [").append(state).append("]\n   ")
                                .append(t[1]).append('\n');
                    }
                    final String summary = sb.toString();
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            telemetryView.setText(summary);
                        }
                    });

                    if (scanOnly) {
                        log("扫描完成，未做改动。");
                        return;
                    }

                    int ok = 0;
                    int fail = 0;
                    for (String[] t : targets) {
                        if (!installed.contains(t[0])) {
                            continue;
                        }
                        String r = exec("pm uninstall --user 0 " + t[0]);
                        String flat = r.trim().replace("\n", " ");
                        if (flat.contains("Success")) {
                            ok++;
                            log("卸载 " + t[0] + " → 成功");
                            continue;
                        }
                        log("卸载 " + t[0] + " → " + (flat.isEmpty() ? "无输出" : flat));
                        String d = exec("pm disable-user --user 0 " + t[0]);
                        String dflat = d.trim().replace("\n", " ");
                        if (dflat.contains("disabled")) {
                            ok++;
                            log("改建停用 " + t[0] + " → 成功");
                        } else {
                            fail++;
                            log("停用 " + t[0] + " → " + (dflat.isEmpty() ? "无输出" : dflat));
                        }
                    }
                    log("");
                    log("清理结束：成功 " + ok + " 项，失败 " + fail + " 项。");
                    if (fail > 0) {
                        log("失败的通常是受系统保护的组件，需要 Root 或设备所有者权限才能动。");
                    }
                } catch (Throwable t) {
                    log("出错：" + t.getClass().getSimpleName() + " "
                            + (t.getMessage() == null ? "" : t.getMessage()));
                } finally {
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            busyClean = false;
                            cleanButton.setEnabled(true);
                            restoreButton.setEnabled(true);
                            cleanButton.setText("扫描并一键清理");
                        }
                    });
                }
            }
        }).start();
    }

    private void startRestore() {
        if (busyClean) {
            return;
        }
        if (targets.isEmpty()) {
            for (String[] t : TELEMETRY) {
                targets.add(new String[]{t[0], t[1]});
            }
        }
        busyClean = true;
        cleanButton.setEnabled(false);
        restoreButton.setEnabled(false);
        restoreButton.setText("恢复中…");

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!ensureShizuku()) {
                        return;
                    }
                    Set<String> installed = listPackages(false);
                    Set<String> known = listPackages(true);
                    int ok = 0;
                    for (String[] t : targets) {
                        if (installed.contains(t[0]) || !known.contains(t[0])) {
                            continue;
                        }
                        String r = exec("cmd package install-existing " + t[0]);
                        String flat = r.trim().replace("\n", " ");
                        if (flat.contains("installed for user") || flat.contains("Success")) {
                            ok++;
                            log("恢复 " + t[0] + " → 成功");
                        } else {
                            exec("pm enable " + t[0]);
                            log("恢复 " + t[0] + " → " + (flat.isEmpty() ? "已尝试 pm enable" : flat));
                        }
                    }
                    log("");
                    log("恢复结束，共处理 " + ok + " 项。");
                } catch (Throwable t) {
                    log("出错：" + t);
                } finally {
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            busyClean = false;
                            cleanButton.setEnabled(true);
                            restoreButton.setEnabled(true);
                            restoreButton.setText("恢复已清理的组件");
                        }
                    });
                }
            }
        }).start();
    }

    private Set<String> listPackages(boolean includeRemoved) {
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

    private boolean ensureShizuku() {
        if (!rikka.shizuku.Shizuku.pingBinder()) {
            log("Shizuku 未运行。先去启动 Shizuku，再回来点一次。");
            return false;
        }
        if (rikka.shizuku.Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            log("本应用还没有 Shizuku 授权，正在弹窗请求，请允许后再点一次。");
            handler.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        rikka.shizuku.Shizuku.requestPermission(REQ_SHIZUKU);
                    } catch (Throwable ignored) {
                    }
                }
            });
            return false;
        }
        return true;
    }

    private String exec(String cmd) {
        StringBuilder sb = new StringBuilder();
        Process p = null;
        try {
            p = rikka.shizuku.Shizuku.newProcess(new String[]{"sh", "-c", cmd}, null, null);
            readAll(p.getInputStream(), sb);
            readAll(p.getErrorStream(), sb);
            p.waitFor();
        } catch (Throwable t) {
            sb.append("执行失败：").append(t.getClass().getSimpleName())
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

    private void readAll(InputStream in, StringBuilder sb) {
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) {
                sb.append(line).append('\n');
            }
        } catch (Throwable ignored) {
        }
    }

    private void log(final String text) {
        handler.post(new Runnable() {
            @Override
            public void run() {
                logView.append(text + "\n");
            }
        });
    }

    private void setState(final String text) {
        handler.post(new Runnable() {
            @Override
            public void run() {
                stateView.setText(text);
                refreshDhizukuState();
            }
        });
    }
}