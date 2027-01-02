package com.toolbox.dhizuku;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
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
import android.text.TextUtils;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {

    /** 双语文案放在 Text 里，这里保留同名快捷方法，免得 200 多处调用都改一遍。 */
    private static String T(String zh, String en) {
        return Text.T(zh, en);
    }

    private static String N(String zh) {
        return Text.N(zh);
    }

    /** 组件表按当前语言构建；切语言后要重建，所以不是 final 常量。 */
    private static String[][] APPS = buildApps();

    private static String[][] buildApps() {
        return new String[][]{
                {"Shizuku", "moe.shizuku.privileged.api", "Shizuku-v13.6.0.apk",
                        T("权限桥，无线调试启动", "privilege bridge, started via wireless debugging")},
                {"Dhizuku", "com.rosan.dhizuku", "Dhizuku_v2.13.1.apk",
                        T("设备所有者共享工具", "shares the device-owner role")},
                {T("遥测组件清理", "Telemetry Cleaner"), "com.eynnzerr.telemetrycleaner", "TelemetryCleaner-v1.7.apk",
                        T("清理预装遥测组件", "removes preinstalled telemetry components")}
        };
    }

    /** 设备注册 / 遥测上报类组件，只处理本机真实存在的项。 */
    private static final String DHIZUKU_PKG = "com.rosan.dhizuku";
    private static final String SHIZUKU_PKG = "moe.shizuku.privileged.api";
    private static final String DOUBAO_PKG = "com.larus.nova";
    private static final String TELEMETRY_PKG = "com.eynnzerr.telemetrycleaner";

    /** Shell 区块下方的常备命令：点一下复制并填入输入框。格式：{命令, 中文说明, English}。 */
    private static final String[][] SHELL_PRESETS = {
            {"dumpsys account",
                    "列出所有系统账号；设备所有者要求账号数为 0",
                    "Lists every system account; a device owner needs zero"},
            {"pm list users",
                    "列出用户；除机主外还有其他用户会让激活被拒",
                    "Lists users; any user besides the owner blocks setup"},
            {"dumpsys account | grep \"Account {\"",
                    "只看账号行，能同时看到账号名和所属包",
                    "Account lines only — name plus the owning package"},
            {"dumpsys device_policy | grep -iE \"Device Owner|admin=\"",
                    "只看设备所有者与管理员，判断激活是否生效",
                    "Device owner and admin lines only, to check activation"},
            {"dumpsys device_policy",
                    "完整设备策略，激活失败时看这个排错",
                    "Full device policy dump, for troubleshooting"}
    };
    private static final int REQ_SHIZUKU = 4211;

    /** 语言偏好：auto（默认，跟随系统）/ zh / en。 */
    private static final String PREF_FILE = "prefs";
    private static final String PREF_LANG = "lang";

    /** 切语言后要重建界面，把当前滚动位置带过去，免得页面跳回顶部；-1 表示不恢复。 */
    private static int pendingScrollY = -1;

    /** 上次异常退出的堆栈，首屏要挂一条可见提示，不能只写进日志里没人看。 */
    private String pendingCrash;

    /** 读语言偏好，先定 Text 的模式再重建组件表，之后所有 T() 才按对的语种取。 */
    private void applyLang() {
        String v = langPref();
        if ("zh".equals(v)) {
            Text.mode(Text.ZH);
        } else if ("en".equals(v)) {
            Text.mode(Text.EN);
        } else {
            Text.mode(Text.AUTO);
        }
        APPS = buildApps();
    }

    /** 只认 auto / zh / en，其它值（含没存过）一律按 auto。 */
    private String langPref() {
        String v = getSharedPreferences(PREF_FILE, MODE_PRIVATE).getString(PREF_LANG, "auto");
        return "zh".equals(v) || "en".equals(v) ? v : "auto";
    }

    /** 等用户去设置里开「安装未知应用」时记下来意：-1 无，-2 安装全部，>=0 单个组件。 */
    private static final int PENDING_NONE = -1;
    private static final int PENDING_ALL = -2;
    private int pendingInstall = PENDING_NONE;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final TextView[] statusViews = new TextView[APPS.length];

    private Button installButton;
    private Button activateButton;
    private TextView installHint;
    /** 顶部临时提示：配对、增强版这类一次性指引放这里，不挤在安装区。 */
    /** 上游仓库，跟 APPS 的下标一一对应。 */
    private static final String[] REPOS = {
            "RikkaApps/Shizuku", "iamr0s/Dhizuku", "eynnzerr/TelemetryCleaner"
    };

    /** 点「检查更新」后拿到的上游最新版本（仓库 → tag），没查过就是空。 */
    private final java.util.Map<String, String> latestTags = new java.util.HashMap<String, String>();

    /** 上游可下载的包（组件下标 → 资产信息），没查到就是空，此时只能装内置包。 */
    private final java.util.HashMap<Integer, ComponentCheck.Asset> onlineAssets =
            new java.util.HashMap<Integer, ComponentCheck.Asset>();

    /** 正在下载组件，避免连点触发多条下载。 */
    private volatile boolean downloadingComponent = false;
    private volatile int downloadingPct = -1;
    private TextView stateView;

    /** 预检清单面板与四行、底部结论。 */
    private LinearLayout precheckPanel;
    private TextView precheckSummary;
    private PrecheckRow[] precheckRows;
    /** 上次进页面自动复查的时间，20 秒内不重复跑 shell。 */
    private long lastPrecheckAt = 0L;

    private volatile boolean busyActivate = false;
    private TextView dhizukuView;
    private EditText shellInput;
    private ScrollView scrollView;
    private TextView shellOut;
    private TextView shizukuView;
    private Button shizukuButton;
    private Button debugButton;

    private Button updateButton;
    private TextView updateView;
    /** 顶部「下一步」提示条：一句话说清现在该按哪儿。 */
    /** 配对等待提示：配对码在通知栏里，这里盯着结果。 */
    private TextView pairView;

    private volatile boolean pairMonitorOn = false;
    private int pairTicks = 0;

    /** 组件安装、应用内更新：逻辑都在各自类里，这里只负责接线。 */
    private Installer installer;
    private UpdateManager update;

    private final List<Integer> extraUsers = new ArrayList<>();
    private final Set<String> accountPackages = new LinkedHashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // 第一件事就装兜底，后面无论哪一步炸都能留下堆栈
        CrashGuard.install(getApplicationContext());
        super.onCreate(savedInstanceState);
        applyLang();
        // 先取出来：首屏要挂提示条，等 buildUi 跑完再取就晚了
        pendingCrash = CrashGuard.takeLast(this);
        try {
            buildUi();
        } catch (Throwable t) {
            showBrokenUi(t);
            return;
        }
        installer = new Installer(this, handler, APPS, statusViews, installButton, installHint,
                new Installer.Host() {
                    @Override
                    public boolean isInstalled(String pkg) {
                        return MainActivity.this.isInstalled(pkg);
                    }

                    @Override
                    public boolean needsUpgrade(int index) {
                        return MainActivity.this.needsUpgrade(index);
                    }

                    @Override
                    public boolean unsupported(int index) {
                        return MainActivity.this.unsupported(index);
                    }

                    @Override
                    public boolean signatureOk(int index) {
                        return MainActivity.this.signatureOk(index);
                    }

                    @Override
                    public boolean needsOnlineUpdate(int index) {
                        return onlineAvailable(index);
                    }

                    @Override
                    public void startOnlineInstall(int index) {
                        downloadComponent(index);
                    }

                    @Override
                    public void refreshInstalled() {
                        MainActivity.this.refreshInstalled();
                    }
                });
        update = new UpdateManager(this, handler, updateButton, updateView,
                new UpdateManager.Host() {
                    @Override
                    public void confirm(String title, String message, Runnable onOk) {
                        confirmRun(title, message, onOk);
                    }
                });
        try {
            InstallReceiver.listener = new InstallReceiver.Listener() {
                @Override
                public void onInstallStatus(final int status) {
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                // 自身更新优先认领，剩下的才是四组件安装
                                if (update != null && update.handleInstallStatus(status)) {
                                    return;
                                }
                                if (installer != null) installer.handleInstallStatus(status);
                            } catch (Throwable t) {
                                log(T("处理安装结果时出错：", "Error while handling install result: ")
                                        + t.getClass().getSimpleName());
                            }
                        }
                    });
                }
            };
        } catch (Throwable t) {
            log(T("安装结果监听没挂上：", "Could not hook the install listener: ")
                    + t.getClass().getSimpleName() + T("，装完请手动刷新。", "; refresh manually after installing."));
        }
        // 上次是不是崩着退的：堆栈留一份到日志里，首屏那条提示只是入口
        if (pendingCrash != null) {
            log(T("上次运行异常退出：", "Last run ended with a crash:") + "\n" + pendingCrash);
        }
    }

    /**
     * 界面都搭不起来时的降级页：至少能看清原因、能复制日志，
     * 而不是黑屏或反复闪退。
     */
    private void showBrokenUi(Throwable t) {
        try {
            CrashGuard.install(getApplicationContext());
            LogFile.append(this, T("buildUi 失败：\n", "buildUi failed:\n") + LogFile.stack(t));
            ScrollView scroll = new ScrollView(this);
            scroll.setBackgroundColor(Color.parseColor("#111215"));
            final TextView tv = new TextView(this);
            tv.setPadding(dp(22), dp(40), dp(22), dp(40));
            tv.setTextColor(Color.parseColor("#E6E8EB"));
            tv.setTextSize(14);
            tv.setText(Text.T("界面初始化失败", "The UI failed to start")
                    + "\n\n" + LogFile.stack(t)
                    + "\n\n" + Text.T("日志文件：", "Log file: ") + LogFile.file(this).getAbsolutePath()
                    + "\n" + Text.T("长按这段文字可复制。", "Long-press this text to copy it."));
            tv.setTextIsSelectable(true);
            scroll.addView(tv);
            setContentView(scroll);
        } catch (Throwable ignored) {
            // 连降级页都建不出来，只能交给系统结束进程
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        try {
            syncSystemLocale();
            refreshInstalled();
            refreshShizukuState();
            refreshDhizukuState();
            refreshPrecheck();
            if (installer != null) installer.reconcile();
            resumePendingInstall();
        } catch (Throwable t) {
            log(T("刷新状态时出错：", "Error while refreshing state: ") + t.getClass().getSimpleName());
        }
    }

    /**
     * 把界面语言同步给系统，桌面图标名、「设置 → 应用」里的名字才会跟着变。
     *
     * <p>API 33 起有 per-app 语言（LocaleManager），可以直接指定；33 以下系统只按全局语言解析
     * 应用名，App 内选了中文/英文也改不了桌面上的名字。空列表表示跟随系统。
     * 已经是目标值时不再调用，避免系统反复重建 Activity。
     */
    private void syncSystemLocale() {
        if (android.os.Build.VERSION.SDK_INT < 33) return;
        try {
            android.app.LocaleManager lm =
                    (android.app.LocaleManager) getSystemService("locale");
            if (lm == null) return;
            String v = langPref();
            android.os.LocaleList want;
            if ("zh".equals(v)) {
                want = android.os.LocaleList.forLanguageTags("zh-CN");
            } else if ("en".equals(v)) {
                want = android.os.LocaleList.forLanguageTags("en");
            } else {
                want = android.os.LocaleList.getEmptyLocaleList();
            }
            if (!want.equals(lm.getApplicationLocales())) {
                lm.setApplicationLocales(want);
            }
        } catch (Throwable ignored) {
            // 个别 ROM 没实现 LocaleManager：保持系统语言即可，界面语言仍然按设置走
        }
    }

    /** 从「安装未知应用」设置页回来且权限已给，就接着装原来那一项。 */
    private void resumePendingInstall() {
        if (pendingInstall == PENDING_NONE) return;
        final int pending = pendingInstall;
        pendingInstall = PENDING_NONE;   // 先清，避免重复触发
        if (installer == null || installer.isBusy() || !installer.canInstall()) return;
        if (pending == PENDING_ALL) {
            installer.startAll();
        } else {
            installer.installAt(pending);
        }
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
        stopPairMonitor();
        // 界面销毁后还挂着的延迟任务（安装轮询、状态刷新）会打到已销毁的 View 上
        try {
            handler.removeCallbacksAndMessages(null);
        } catch (Throwable ignored) {
        }
        super.onDestroy();
    }

    private int dp(float v) {
        return (int) (getResources().getDisplayMetrics().density * v);
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scrollView = scroll;
        scroll.setBackgroundColor(Color.parseColor("#111215"));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(32), dp(22), dp(32));

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText(T("Dhizuku 工具箱","Dhizuku Toolbox"));
        title.setTextColor(Color.WHITE);
        title.setTextSize(24);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        titleRow.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        titleRow.setPadding(0, 0, 0, dp(16));
        root.addView(titleRow);

        if (pendingCrash != null) {
            TextView crashBar = new TextView(this);
            crashBar.setText(T("上次运行异常退出，点这里看日志 →",
                    "Last run ended with a crash. Tap to view the log →"));
            crashBar.setTextSize(13);
            crashBar.setTextColor(Color.parseColor("#FF8A8A"));
            crashBar.setBackgroundColor(Color.parseColor("#3A2225"));
            crashBar.setPadding(dp(14), dp(12), dp(14), dp(12));
            crashBar.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MainActivity.this, LogActivity.class));
                }
            });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.bottomMargin = dp(14);
            root.addView(crashBar, cp);
        }



        root.addView(buildDivider());

        TextView installTitle = new TextView(this);
        installTitle.setText(T("1 安装组件","1 Install components"));
        installTitle.setTextColor(Color.WHITE);
        installTitle.setTextSize(18);
        installTitle.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(installTitle);

        for (int i = 0; i < APPS.length; i++) {
            root.addView(buildRow(i));
        }

        installButton = buildButton(T("安装全部","Install all"), false);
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
        installHint.setText(T("首次安装需允许本应用安装未知应用。","First install needs permission to install unknown apps for this app."));
        root.addView(installHint);

        updateButton = buildButton(T("检查更新","Check for updates"), false);
        updateButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                checkUpdate();
            }
        });
        root.addView(updateButton);

        updateView = new TextView(this);
        updateView.setTextColor(Color.parseColor("#8E929A"));
        updateView.setTextSize(12);
        updateView.setPadding(0, dp(10), 0, 0);
        updateView.setText(T("当前版本 v","Current version v") + versionName() + T("，可在这里直接检查更新并覆盖安装。",". Check for updates and install over it right here."));
        root.addView(updateView);

        root.addView(buildDivider());

        TextView secTitle = new TextView(this);
        secTitle.setText(T("2 Shizuku 设置","2 Shizuku setup"));
        secTitle.setTextColor(Color.WHITE);
        secTitle.setTextSize(18);
        secTitle.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(secTitle);

        stateView = new TextView(this);
        stateView.setTextColor(Color.parseColor("#8E929A"));
        stateView.setTextSize(12);
        stateView.setPadding(0, dp(8), 0, dp(12));
        stateView.setVisibility(View.GONE);
        root.addView(stateView);

        debugButton = buildButton(T("配对 Shizuku","Pair Shizuku"), false);
        debugButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openWirelessDebugSettings();
            }
        });
        root.addView(debugButton);

        shizukuButton = buildButton(T("启动 Shizuku","Start Shizuku"), false);
        shizukuButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                launchShizuku();
            }
        });
        root.addView(shizukuButton);

        pairView = new TextView(this);
        pairView.setTextColor(Color.parseColor("#B9BEC7"));
        pairView.setTextSize(12);
        pairView.setPadding(0, dp(8), 0, 0);
        pairView.setVisibility(View.GONE);
        root.addView(pairView);

        shizukuView = new TextView(this);
        shizukuView.setTextColor(Color.parseColor("#8E929A"));
        shizukuView.setTextSize(13);
        shizukuView.setPadding(0, 0, 0, dp(10));
        root.addView(shizukuView);

        root.addView(buildDivider());

        TextView fixTitle = new TextView(this);
        fixTitle.setText(T("3 Dhizuku 设置","3 Dhizuku setup"));
        fixTitle.setTextColor(Color.WHITE);
        fixTitle.setTextSize(18);
        fixTitle.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(fixTitle);

        // 预检清单：点激活后逐项点亮，代替原来只在日志里刷文字。
        precheckPanel = new LinearLayout(this);
        precheckPanel.setOrientation(LinearLayout.VERTICAL);
        precheckPanel.setPadding(dp(12), dp(10), dp(12), dp(12));
        precheckPanel.setBackgroundColor(Color.parseColor("#1A1C21"));
        precheckPanel.setVisibility(View.GONE);
        LinearLayout.LayoutParams pclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pclp.topMargin = dp(8);
        precheckPanel.setLayoutParams(pclp);
        root.addView(precheckPanel);

        // 只列用户能自己清掉的阻塞项；设备所有者状态不单独成行，冲突时写进下面的总结行。
        String[] precheckZh = {"Shizuku", "其他用户", "系统账号"};
        String[] precheckEn = {"Shizuku", "Extra users", "System accounts"};
        precheckRows = new PrecheckRow[precheckZh.length];
        for (int i = 0; i < precheckRows.length; i++) {
            precheckRows[i] = addPrecheckRow(precheckZh[i], precheckEn[i]);
        }
        precheckSummary = new TextView(this);
        precheckSummary.setTextSize(12);
        precheckSummary.setPadding(0, dp(8), 0, 0);
        precheckSummary.setVisibility(View.GONE);
        precheckPanel.addView(precheckSummary);

        Button accButton = buildButton(T("3.1 删除账户","3.1 Delete accounts"), false);
        accButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showGuide(T("3.1 删除账户","3.1 Delete accounts"), accGuide());
            }
        });
        root.addView(accButton);

        Button privacyButton = buildButton(T("3.2 重置原子隐私系统","3.2 Reset Privacy Space"), false);
        privacyButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showGuide(T("3.2 重置原子隐私系统","3.2 Reset Privacy Space"), privacyGuide());
            }
        });
        root.addView(privacyButton);

        Button doubaoButton = buildButton(T("3.3 卸载豆包","3.3 Uninstall Doubao"), false);
        doubaoButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showGuide(T("卸载豆包","Uninstall Doubao"),
                        T("豆包（com.larus.nova）会在系统账户里注册一个自己的账号 —— 这不是它登录的普通账号，而是挂在 AccountManager 里的账号，在「用户与账号」里手动删不掉。","Doubao (com.larus.nova) registers its own account in AccountManager - not a normal login account, and it cannot be removed from Users & accounts."));
            }
        });
        root.addView(doubaoButton);

        activateButton = buildButton(T("3.4 用 Shizuku 激活 Dhizuku","3.4 Activate Dhizuku via Shizuku"), true);
        activateButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivation();
            }
        });
        root.addView(activateButton);

        dhizukuView = new TextView(this);
        dhizukuView.setTextColor(Color.parseColor("#8E929A"));
        dhizukuView.setTextSize(13);
        dhizukuView.setPadding(0, dp(10), 0, 0);
        root.addView(dhizukuView);


        root.addView(buildDivider());

        TextView telTitle = new TextView(this);
        telTitle.setText(T("4 清理遥测","4 Clean telemetry"));
        telTitle.setTextColor(Color.WHITE);
        telTitle.setTextSize(18);
        telTitle.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(telTitle);

        Button openCleaner = buildButton(T("打开遥测组件清理（设置里启动增强版）","Open Telemetry Cleaner"), true);
        openCleaner.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                launchTelemetryCleaner();
            }
        });
        root.addView(openCleaner);

        TextView stopTitle = new TextView(this);
        stopTitle.setText(T("5 完成","5 Done"));
        stopTitle.setTextColor(Color.WHITE);
        stopTitle.setTextSize(18);
        stopTitle.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(stopTitle);

        Button revokeButton = buildButton(T("取消激活","Deactivate"), false);
        revokeButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmRevoke();
            }
        });
        root.addView(revokeButton);

        root.addView(buildDivider());

        TextView usageTitle = new TextView(this);
        usageTitle.setText(T("使用说明","How to use"));
        usageTitle.setTextColor(Color.WHITE);
        usageTitle.setTextSize(18);
        usageTitle.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(usageTitle);

        TextView flow = new TextView(this);
        flow.setText(flowText());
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

        root.addView(buildDivider());

        Button viewLog = buildButton(T("查看日志","View log"), false);
        viewLog.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, LogActivity.class));
            }
        });
        root.addView(viewLog);

        root.addView(buildDivider());

        TextView shellTitle = new TextView(this);
        shellTitle.setText(T("Shell","Shell"));
        shellTitle.setTextColor(Color.WHITE);
        shellTitle.setTextSize(18);
        shellTitle.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(shellTitle);

        TextView shellSub = new TextView(this);
        shellSub.setTextColor(Color.parseColor("#8E929A"));
        shellSub.setTextSize(12);
        shellSub.setPadding(0, dp(8), 0, 0);
        shellSub.setText(T("以 shell 身份执行命令，需要 Shizuku 授权。下面几条点一下即复制并填入输入框。",
                "Runs commands as shell; needs Shizuku permission. Tap a row below to copy it into the input."));
        root.addView(shellSub);

        for (final String[] preset : SHELL_PRESETS) {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(12), dp(10), dp(12), dp(10));
            box.setBackgroundColor(Color.parseColor("#1A1C21"));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.topMargin = dp(8);
            box.setLayoutParams(blp);

            TextView chip = new TextView(this);
            chip.setText(preset[0]);
            chip.setTextColor(Color.parseColor("#B9BEC7"));
            chip.setTextSize(12);
            chip.setTypeface(Typeface.MONOSPACE);
            chip.setTextIsSelectable(false);
            box.addView(chip);

            TextView desc = new TextView(this);
            desc.setText(T(preset[1], preset[2]));
            desc.setTextColor(Color.parseColor("#8E929A"));
            desc.setTextSize(11);
            desc.setPadding(0, dp(4), 0, 0);
            box.addView(desc);

            box.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    copyText(preset[0]);
                    if (shellInput != null) {
                        shellInput.setText(preset[0]);
                        shellInput.setSelection(preset[0].length());
                    }
                    Toast.makeText(MainActivity.this, T("已复制","Copied"), Toast.LENGTH_SHORT).show();
                }
            });
            root.addView(box);
        }

        shellInput = new EditText(this);
        shellInput.setSingleLine(true);
        shellInput.setTextSize(13);
        shellInput.setTypeface(Typeface.MONOSPACE);
        shellInput.setTextColor(Color.WHITE);
        shellInput.setHintTextColor(Color.parseColor("#767B84"));
        shellInput.setHint(T("输入命令，例如 dumpsys account","Type a command, e.g. dumpsys account"));
        shellInput.setBackgroundColor(Color.parseColor("#08090B"));
        shellInput.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(10);
        shellInput.setLayoutParams(slp);
        root.addView(shellInput);

        Button shellRun = buildButton(T("执行","Run"), false);
        shellRun.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                runShell();
            }
        });
        root.addView(shellRun);

        shellOut = new TextView(this);
        shellOut.setTextColor(Color.parseColor("#B9BEC7"));
        shellOut.setTextSize(11);
        shellOut.setTypeface(Typeface.MONOSPACE);
        shellOut.setTextIsSelectable(true);
        shellOut.setPadding(dp(12), dp(12), dp(12), dp(12));
        shellOut.setBackgroundColor(Color.parseColor("#08090B"));
        LinearLayout.LayoutParams solp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        solp.topMargin = dp(10);
        shellOut.setLayoutParams(solp);
        shellOut.setVisibility(View.GONE);
        root.addView(shellOut);

        // ===== 设置：只有语言一项，放页面最底下（不属于操作流程，不编号） =====
        root.addView(buildDivider());

        TextView setTitle = new TextView(this);
        setTitle.setText(T("设置", "Settings"));
        setTitle.setTextColor(Color.WHITE);
        setTitle.setTextSize(18);
        setTitle.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(setTitle);

        TextView langSub = new TextView(this);
        langSub.setTextColor(Color.parseColor("#8E929A"));
        langSub.setTextSize(12);
        langSub.setPadding(0, dp(8), 0, 0);
        langSub.setText(T("界面语言。默认跟随系统，切换后界面立刻重建。",
                "Interface language. Follows the system by default; the UI rebuilds right after switching."));
        root.addView(langSub);

        LinearLayout langRow = new LinearLayout(this);
        langRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams langRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        langRowLp.topMargin = dp(10);
        langRow.setLayoutParams(langRowLp);

        final String[] langKeys = {"auto", "zh", "en"};
        final String[] langLabels = {T("跟随系统", "System"), "中文", "English"};
        String curLang = langPref();
        for (int i = 0; i < langKeys.length; i++) {
            final String key = langKeys[i];
            boolean on = key.equals(curLang);
            TextView chip = new TextView(this);
            chip.setText(langLabels[i]);
            chip.setTextSize(13);
            chip.setGravity(android.view.Gravity.CENTER);
            chip.setTextIsSelectable(false);
            chip.setPadding(dp(6), dp(11), dp(6), dp(11));
            chip.setTextColor(on ? Color.WHITE : Color.parseColor("#B9BEC7"));
            chip.setBackgroundColor(Color.parseColor(on ? "#5A595B" : "#1A1C21"));
            if (on) chip.setTypeface(Typeface.DEFAULT_BOLD);
            LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) chipLp.leftMargin = dp(8);
            chip.setLayoutParams(chipLp);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (key.equals(langPref())) return;
                    pendingScrollY = scrollView == null ? 0 : scrollView.getScrollY();
                    getSharedPreferences(PREF_FILE, MODE_PRIVATE).edit().putString(PREF_LANG, key).commit();
                    recreate();
                }
            });
            langRow.addView(chip);
        }
        root.addView(langRow);

        scroll.addView(root);
        setContentView(scroll);

        // 切语言重建后回到原来的位置：内容刚加完还没测量，等下一帧再滚
        if (pendingScrollY >= 0) {
            final int backTo = pendingScrollY;
            pendingScrollY = -1;
            scroll.post(new Runnable() {
                @Override
                public void run() {
                    scroll.scrollTo(0, backTo);
                }
            });
        }
    }

    // ===== 应用内更新：查 GitHub Release → 下载 → 覆盖安装 =====

    private String versionName() {
        return UpdateManager.versionName(this);
    }

    private void checkUpdate() {
        update.check();
        ComponentCheck.check(this, handler, new ComponentCheck.Callback() {
            @Override
            public void onResult(java.util.Map<String, String> tags, int state) {
                // 失败就把三行回落成「已安装」灰字，别让上一次的绿字冒充这次结论
                latestTags.clear();
                latestTags.putAll(tags);
                refreshInstalled();
                if (state == ComponentCheck.ST_FAIL) {
                    Toast.makeText(MainActivity.this,
                            T("组件检查失败，稍后重试。", "Component check failed. Try again later."),
                            Toast.LENGTH_SHORT).show();
                } else if (state == ComponentCheck.ST_PART) {
                    int miss = ComponentCheck.count() - tags.size();
                    Toast.makeText(MainActivity.this,
                            T(miss + " 个组件没查到版本", miss + " components not checked"),
                            Toast.LENGTH_SHORT).show();
                }
            }
        });
        // 顺带拉一次「上游可下载的包」，有它才谈得上在线更新；失败就当没有，仍可装内置包
        ComponentCheck.checkAssets(handler, new ComponentCheck.AssetCallback() {
            @Override
            public void onAssets(java.util.Map<String, ComponentCheck.Asset> assets) {
                onlineAssets.clear();
                for (int i = 0; i < APPS.length && i < REPOS.length; i++) {
                    ComponentCheck.Asset a = assets.get(REPOS[i]);
                    if (a != null) onlineAssets.put(i, a);
                }
                refreshInstalled();
            }
        });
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
        name.setText(N(APPS[index][0]));
        name.setTextColor(Color.WHITE);
        name.setTextSize(15);
        textBox.addView(name);

        TextView desc = new TextView(this);
        desc.setText(N(APPS[index][3]) + "  ·  " + APPS[index][1]);
        desc.setTextColor(Color.parseColor("#767B84"));
        desc.setTextSize(11);
        // 单行：包名长了就省略，别把行高撑起来
        desc.setSingleLine(true);
        desc.setEllipsize(TextUtils.TruncateAt.END);
        textBox.addView(desc);
        row.addView(textBox);

        TextView status = new TextView(this);
        status.setTextSize(12);
        status.setMaxLines(2);
        status.setEllipsize(TextUtils.TruncateAt.END);
        status.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        status.setMaxWidth(dp(132));
        statusViews[index] = status;
        row.addView(status);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!installer.isBusy()) {
                    if (!installer.canInstall()) pendingInstall = index;
                    installAt(index);
                }
            }
        });
        return row;
    }

    private void refreshInstalled() {
        for (int i = 0; i < APPS.length; i++) {
            if (statusViews[i] == null) continue;
            try {
                refreshOne(i);
            } catch (Throwable t) {
                // 单个组件读状态失败不能连累另外三行
                statusViews[i].setText(T("状态未知", "Unknown"));
                statusViews[i].setTextColor(Color.parseColor("#8E929A"));
            }
        }
    }

    // ---------------- 顶部「下一步」提示 ----------------

    /** 还差几个组件（未装或可升级），本机不支持的项跳过。 */
    private int pendingCount() {
        int n = 0;
        for (int i = 0; i < APPS.length; i++) {
            if (unsupported(i)) continue;
            try {
                if (!isInstalled(APPS[i][1]) || needsUpgrade(i)) n++;
            } catch (Throwable t) {
                LogFile.quiet(MainActivity.this, "pendingCount", t);
            }
        }
        return n;
    }

    /** 顶部那条提示：只给一句话和该按的按钮名。 */

    /** 配对监测：盯着 Shizuku 是否跑起来，约两分钟没结果就停下给提示。 */
    private void startPairMonitor() {
        if (pairView == null) return;
        pairMonitorOn = true;
        pairTicks = 0;
        pairView.setVisibility(View.VISIBLE);
        pairView.setTextColor(Color.parseColor("#B9BEC7"));
        pairView.setText(T("正在等待配对结果… 配对码在系统通知栏里，填完点「配对」",
                "Waiting for pairing… the code is in the notification shade; type it and tap Pair"));
        handler.removeCallbacks(pairTick);
        handler.postDelayed(pairTick, 1200);
    }

    private void stopPairMonitor() {
        pairMonitorOn = false;
        try {
            handler.removeCallbacks(pairTick);
        } catch (Throwable ignored) {
        }
    }

    private final Runnable pairTick = new Runnable() {
        @Override
        public void run() {
            if (!pairMonitorOn) return;
            pairTicks++;
            try {
                if (shizukuRunning()) {
                    stopPairMonitor();
                    if (pairView != null) {
                        pairView.setVisibility(View.VISIBLE);
                        pairView.setTextColor(Color.parseColor("#4CD07D"));
                        pairView.setText(T("配对成功，Shizuku 已运行", "Paired; Shizuku is running"));
                    }
                    refreshShizukuState();
                    return;
                }
            } catch (Throwable t) {
                LogFile.quiet(MainActivity.this, "pairTick", t);
            }
            if (pairTicks > 100) {
                stopPairMonitor();
                if (pairView != null) {
                    pairView.setTextColor(Color.parseColor("#F2B33D"));
                    pairView.setText(T("还没等到配对完成，可再点一次配对，或看下面的常见问题",
                            "Pairing did not finish; tap pair again, or see the FAQ below"));
                }
                return;
            }
            if (pairView != null && pairTicks % 5 == 0) {
                pairView.setText(T("正在等待配对结果… 已等 " + pairTicks + " 秒，配对码在系统通知栏里",
                        "Waiting for pairing… " + pairTicks + "s; the code is in the notification shade"));
            }
            handler.postDelayed(this, 1200);
        }
    };

    private void refreshOne(int i) {
        if (unsupported(i)) {
            statusViews[i].setText(T("本机不支持", "Not supported") + T("（需 Android ", " (needs Android ")
                    + androidName(bundledMinSdk(i)) + T("）", ")"));
            statusViews[i].setTextColor(Color.parseColor("#767B84"));
            return;
        }
        String version = installedVersion(APPS[i][1]);
        if (version == null) {
            statusViews[i].setText(T("待安装", "Not installed"));
            statusViews[i].setTextColor(Color.parseColor("#8E929A"));
            return;
        }
        // 能装的只有两处来源：内置包，或查到的上游包（在线下载）。
        // 以前拿上游 tag 当「可升级到」的目标却没有下载通道，于是出现能升不能装的错觉。
        String upstream = REPOS.length > i ? latestTags.get(REPOS[i]) : null;
        String bundled = bundledVersionName(i);
        if (needsUpgrade(i) && bundled != null) {
            statusViews[i].setText(T("已安装 ", "Installed ") + shortVersion(version)
                    + T(" · 可升级到 ", " · update to ") + shortVersion(bundled));
            statusViews[i].setTextColor(Color.parseColor("#F2B33D"));
            return;
        }
        if (upstream != null && upstream.length() > 0) {
            if (UpdateManager.cmpVersion(upstream, version) > 0) {
                if (onlineAvailable(i)) {
                    statusViews[i].setText(T("已安装 ", "Installed ") + shortVersion(version)
                            + T(" · 可升级到 ", " · update to ") + upstream);
                } else {
                    // 上游有新版，但下载清单没拿到（或包不可信）：只能等本应用跟版
                    statusViews[i].setText(T("已安装 ", "Installed ") + shortVersion(version)
                            + T(" · 上游 ", " · upstream ") + upstream);
                }
                statusViews[i].setTextColor(Color.parseColor("#F2B33D"));
            } else {
                statusViews[i].setText(T("已是最新版 ", "Up to date, ") + upstream);
                statusViews[i].setTextColor(Color.parseColor("#4CC38A"));
            }
            return;
        }
        statusViews[i].setText(T("已安装 ", "Installed ") + shortVersion(version));
        statusViews[i].setTextColor(Color.parseColor("#8E929A"));
    }

    /** 内置包签名证书的 SHA-256（apksigner 打印的那串），装之前核对，防止 assets 被换掉。 */
    private static final String[] APK_CERT_SHA = {
            "268b5590e868fb08bae7e0ac413564cd1ff88f5ccff74af9dbd0dc918e30db30", // Shizuku 13.6.0
            "8934df3b402d650e0ec7b5d1e3a8cfcc1181b4378e1b8df257ea126d474c685a", // Dhizuku 2.13.1
            "1ba42519397788d5c86d983f5316786e3983d5da5853631673ca092b46714d35"  // 遥测组件清理 1.7
    };

    private final java.util.HashMap<Integer, Boolean> certCache = new java.util.HashMap<>();

    /** 内置包签名是否与记录一致；取不到证书、或包名对不上，一律按不一致处理，宁可不装。 */
    boolean signatureOk(int index) {
        if (index < 0 || index >= APPS.length || index >= APK_CERT_SHA.length) return false;
        Boolean cached = certCache.get(index);
        if (cached != null) return cached;
        boolean ok = false;
        try {
            java.io.File f = bundledFile(index);
            android.content.pm.PackageInfo pi = getPackageManager().getPackageArchiveInfo(
                    f.getAbsolutePath(), android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES);
            // 包名也必须对上：防止有人把同名证书下的另一个应用塞进 assets
            if (pi != null && APPS[index][1].equals(pi.packageName)) {
                String sha = certSha256(pi);
                ok = sha != null && sha.equalsIgnoreCase(APK_CERT_SHA[index]);
            }
        } catch (Throwable t) {
            LogFile.quiet(MainActivity.this, "refreshOne/signature", t);
        }
        certCache.put(index, ok);
        return ok;
    }

    /** assets 里的包先落到 cacheDir，返回那个文件；先写 .tmp 再改名，进程被杀不会留下半截文件。 */
    private java.io.File bundledFile(int index) throws java.io.IOException {
        String asset = APPS[index][2];
        java.io.File f = new java.io.File(getCacheDir(), "bundle-" + asset);
        if (f.exists() && f.length() > 0) return f;
        java.io.File tmp = new java.io.File(getCacheDir(), "bundle-" + asset + ".tmp");
        tmp.delete();
        java.io.InputStream in = null;
        java.io.FileOutputStream out = null;
        try {
            in = getAssets().open(asset);
            out = new java.io.FileOutputStream(tmp);
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            out.flush();
            out.close();
            out = null;
            if (tmp.length() == 0) throw new java.io.IOException("内置包为空：" + asset);
            if (!tmp.renameTo(f)) {
                throw new java.io.IOException("无法写入缓存文件：" + f);
            }
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) { }
            try { if (out != null) out.close(); } catch (Throwable ignored) { }
            if (tmp.exists()) tmp.delete();
        }
        return f;
    }

    /** 内置包要求的最低 API 高于本机时为 true，安装入口整条跳过。 */
    boolean unsupported(int index) {
        int min = bundledMinSdk(index);
        return min > 0 && min > android.os.Build.VERSION.SDK_INT;
    }

    private int bundledMinSdk(int index) {
        android.content.pm.PackageInfo info = bundledInfo(index);
        if (info == null || info.applicationInfo == null) return 0;
        return info.applicationInfo.minSdkVersion;
    }

    /** API 级别换成系统版本名，用于「需 Android 10」这种提示。 */
    private static String androidName(int api) {
        switch (api) {
            case 26: return "8.0";
            case 27: return "8.1";
            case 28: return "9";
            case 29: return "10";
            case 30: return "11";
            case 31: return "12";
            case 32: return "12L";
            case 33: return "13";
            case 34: return "14";
            case 35: return "15";
            case 36: return "16";
            default: return api > 0 ? "API " + api : "?";
        }
    }

    /** 仓库里内置包的版本号缓存：assets 先落到 cacheDir，再交给 PackageManager 解析。 */
    private final java.util.HashMap<String, android.content.pm.PackageInfo> bundledCache = new java.util.HashMap<>();

    private android.content.pm.PackageInfo bundledInfo(int index) {
        String asset = APPS[index][2];
        if (bundledCache.containsKey(asset)) {
            return bundledCache.get(asset);
        }
        android.content.pm.PackageInfo info = null;
        try {
            info = getPackageManager().getPackageArchiveInfo(bundledFile(index).getAbsolutePath(), 0);
        } catch (Throwable t) {
            LogFile.quiet(MainActivity.this, "androidName/archiveInfo", t);
        }
        bundledCache.put(asset, info);
        return info;
    }

    /** 展示用的短版本号：Shizuku 那种 13.6.0.r1086.2650830c 只留 13.6.0，跟上游 tag 对得上。 */
    private static String shortVersion(String v) {
        if (v == null || v.length() == 0) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < v.length(); i++) {
            char c = v.charAt(i);
            if ((c >= '0' && c <= '9') || c == '.') {
                b.append(c);
            } else {
                break;
            }
        }
        String out = b.toString();
        while (out.endsWith(".")) {
            out = out.substring(0, out.length() - 1);
        }
        return out.length() == 0 ? v : out;
    }

    private String bundledVersionName(int index) {
        android.content.pm.PackageInfo info = bundledInfo(index);
        return info == null ? null : info.versionName;
    }

    /** 已装版本低于内置包时返回 true；解析失败一律当作不需要升级，避免误装。 */
    private boolean needsUpgrade(int index) {
        try {
            android.content.pm.PackageInfo bundled = bundledInfo(index);
            if (bundled == null) {
                return false;
            }
            android.content.pm.PackageInfo installed =
                    getPackageManager().getPackageInfo(APPS[index][1], 0);
            return bundled.getLongVersionCode() > installed.getLongVersionCode();
        } catch (Throwable t) {
            // 读不到已装版本就无法判断要不要升级，这里默认「不需要」偏保守，但要留痕。
            LogFile.quiet(MainActivity.this, "needsUpgrade", t);
            return false;
        }
    }

    /** 返回版本号；未安装返回 null。多条路径兜底，避免包可见性限制导致误判。 */
    private String installedVersion(String pkg) {
        // 前两层失败是预期的（部分 ROM 对未声明的包直接抛 NameNotFound），只是换条路再试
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
        } catch (Throwable t) {
            // 三条路全挂才是真异常，要留痕
            LogFile.quiet(this, "installedVersion/allPaths", t);
        }
        return null;
    }


    private boolean isInstalled(String pkg) {
        return installedVersion(pkg) != null;
    }

    private void diagnose() {
        StringBuilder sb = new StringBuilder();
        sb.append(T("包管理器可见性自检：\n","Package visibility self-check:\n"));
        int total = -1;
        try {
            total = getPackageManager().getInstalledPackages(0).size();
        } catch (Throwable t) {
            LogFile.quiet(MainActivity.this, "diagnose/installedPackages", t);
        }
        sb.append("  queryAllPackages=")
                .append(checkSelfPermission("android.permission.QUERY_ALL_PACKAGES")
                        == PackageManager.PERMISSION_GRANTED ? T("已授予","granted") : T("未授予","not granted"))
                .append(T("，可见包数=",", visible packages=")).append(total).append('\n');
        for (String[] app : APPS) {
            String v;
            try {
                v = getPackageManager().getPackageInfo(app[1], 0).versionName;
            } catch (Throwable t) {
                v = T("查不到（","not found (") + t.getClass().getSimpleName() + T("）", ")");
            }
            sb.append("· ").append(app[1]).append(" → ").append(v).append('\n');
        }
        log(sb.toString());
        // 按关键词把真实存在的相近包名列出来，防止包名再次对不上
        try {
            StringBuilder kw = new StringBuilder(T("含关键词的已装包：\n","Installed packages matching keywords:\n"));
            String[] keys = {"shizuku", "dhizuku", "telemetry"};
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
                kw.append(T("（一个都没有，说明这些应用确实没装到本机）\n","(none, so these apps really are not installed here)\n"));
            }
            log(kw.toString());
        } catch (Throwable t) {
            log(T("关键词扫描失败：","Keyword scan failed: ") + t);
        }
        // Shizuku 已授权时用 shell 再核一遍，这条路径不受包可见性限制
        try {
            if (rikka.shizuku.Shizuku.pingBinder()
                    && rikka.shizuku.Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                String out = exec("pm list packages | grep -iE "
                        + "\"shizuku|dhizuku|telemetry\"");
                log(T("shell 核查（pm list packages）：\n","Shell check (pm list packages):\n") + (out.trim().isEmpty() ? T("（空）","(empty)") : out.trim()));
                for (String[] app : APPS) {
                    String path = exec("pm path " + app[1]).trim();
                    log("pm path " + app[1] + " → " + (path.isEmpty() ? T("（空）","(empty)") : path));
                }
            } else {
                log(T("Shizuku 未运行或未授权，跳过 shell 核查。","Shizuku is not running or not authorized; skipping the shell check."));
            }
        } catch (Throwable t) {
            log(T("shell 核查失败：","Shell check failed: ") + t);
        }
    }

    /** 重启本进程，用于确认是否为包信息缓存未刷新。 */
    private void onInstallClick() {
        if (installer == null) return;
        if (!installer.canInstall()) pendingInstall = PENDING_ALL;
        installer.startAll();
    }

    private void installAt(final int index) {
        if (installer == null || index < 0 || index >= APPS.length) return;
        boolean actionable = !isInstalled(APPS[index][1]) || needsUpgrade(index) || onlineAvailable(index);
        if (actionable) {
            installer.dispatch(index);
            return;
        }
        // 点了这一行但确实没有能装的东西：说清是「已经最新」还是「上游有新版但清单没拿到」，
        // 不然点上去什么都不发生，看起来就像按钮坏了。
        String upstream = latestTags.get(REPOS[index]);
        String installed = installedVersion(APPS[index][1]);
        if (upstream != null && installed != null && UpdateManager.cmpVersion(upstream, installed) > 0) {
            installHint.setText(T("上游已到 ", "Upstream is at ") + upstream
                    + T("，但没拿到它的下载信息：先点「检查更新」再试，仍拿不到就只能等本应用跟版。",
                        ", but its download info is unavailable. Tap Check for updates and retry; otherwise wait for this app to catch up."));
        } else {
            installHint.setText(T("这个组件已是最新版，不用再装。", "This component is already up to date."));
        }
    }

    /** 这个组件有没有可下载的上游新版（必须比已装版本新，否则下载没意义）。 */
    private boolean onlineAvailable(int index) {
        ComponentCheck.Asset a = onlineAssets.get(index);
        if (a == null) return false;
        String installed = installedVersion(APPS[index][1]);
        if (installed == null) return false;   // 没装过就走内置包，不必下载
        return UpdateManager.cmpVersion(a.tag, installed) > 0;
    }

    /**
     * 组件在线更新：下载上游包 → 自检 → 交给安装器。
     * 自检不过一律丢弃并从缓存删掉，绝不放行「差不多能用」的包。
     */
    private void downloadComponent(final int index) {
        if (downloadingComponent) return;
        final ComponentCheck.Asset asset = onlineAssets.get(index);
        if (asset == null) return;
        downloadingComponent = true;
        downloadingPct = -1;
        final String label = N(APPS[index][0]);
        installButton.setEnabled(false);
        installButton.setText(T("下载中…", "Downloading…"));
        if (statusViews[index] != null) {
            statusViews[index].setText(T("下载中", "Downloading"));
            statusViews[index].setTextColor(Color.parseColor("#F2B33D"));
        }
        installHint.setText(T("正在从上游下载 ", "Downloading ") + label + " " + asset.tag + " …");
        new Thread(new Runnable() {
            @Override
            public void run() {
                java.io.File dir = new java.io.File(getCacheDir(), "apk");
                java.io.File tmp = new java.io.File(dir, asset.name + ".tmp");
                final java.io.File dst = new java.io.File(dir, asset.name);
                String err = null;
                try {
                    if (!dir.exists() && !dir.mkdirs()) {
                        throw new java.io.IOException(Text.T("无法创建缓存目录", "cannot create cache dir"));
                    }
                    // 首选站点中转（Cloudflare），不通再直连 GitHub
                    try {
                        fetchTo(asset.url, tmp, index, label);
                    } catch (Throwable first) {
                        if (asset.fallback == null || asset.fallback.equals(asset.url)) throw first;
                        tmp.delete();
                        final String why = first.getClass().getSimpleName()
                                + (first.getMessage() == null ? "" : " " + first.getMessage());
                        handler.post(new Runnable() {
                            @Override
                            public void run() {
                                installHint.setText(T("站点中转不通（", "Site proxy failed (") + why
                                        + T("），改直连 GitHub 下载…", "); trying GitHub directly…"));
                            }
                        });
                        fetchTo(asset.fallback, tmp, index, label);
                    }
                    if (tmp.length() == 0) throw new java.io.IOException(Text.T("下载为空", "empty download"));
                    err = verifyDownload(index, tmp);
                    if (err == null) {
                        dst.delete();
                        if (!tmp.renameTo(dst)) throw new java.io.IOException(Text.T("无法保存下载包", "cannot keep the downloaded APK"));
                    }
                } catch (Throwable t) {
                    err = t.getClass().getSimpleName()
                            + (t.getMessage() == null ? "" : " " + t.getMessage());
                } finally {
                    if (err != null) tmp.delete();
                }
                final String fail = err;
                final boolean ok = fail == null;
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        downloadingComponent = false;
                        downloadingPct = -1;
                        installButton.setEnabled(true);
                        installButton.setText(T("安装全部", "Install all"));
                        if (ok) {
                            installHint.setText(T("下载完成、校验通过：", "Downloaded and verified: ")
                                    + label + " " + asset.tag);
                            installer.installFromFile(dst, index);
                        } else {
                            if (statusViews[index] != null) {
                                statusViews[index].setText(T("下载失败", "Download failed"));
                                statusViews[index].setTextColor(Color.parseColor("#E05B5B"));
                            }
                            installHint.setText(T("在线更新失败（", "Online update failed (") + fail
                                    + T("）。网络不通时可装内置包，或稍后重试。",
                                    "). Use the bundled APK when the network is blocked, or retry later."));
                            // 内置包确实比已装新就退回去装内置包
                            if (needsUpgrade(index)) installer.installAt(index);
                        }
                    }
                });
            }
        }).start();
    }

    /** 把 url 拉进 tmp：非 200 与空文件都算失败，抛出去交给调用方。下载中按 120ms 节流回报进度。 */
    private void fetchTo(String url, java.io.File tmp, final int index, final String label)
            throws java.io.IOException {
        HttpURLConnection c = null;
        InputStream in = null;
        OutputStream out = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            c.setInstanceFollowRedirects(true);
            c.setRequestProperty("User-Agent", "DhizukuToolbox");
            int code = c.getResponseCode();
            if (code != 200) throw new java.io.IOException("HTTP " + code);
            tmp.delete();
            // 中转与直连都给 Content-Length；拿不到就退化成「已下载多少」
            long total = c.getContentLengthLong();
            in = c.getInputStream();
            out = new java.io.FileOutputStream(tmp);
            byte[] buffer = new byte[65536];
            long done = 0;
            long lastPost = 0;
            int read;
            progress(index, label, 0, total);
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
                done += read;
                long now = System.currentTimeMillis();
                if (now - lastPost >= 120) {
                    lastPost = now;
                    progress(index, label, done, total);
                }
            }
            out.flush();
            progress(index, label, done, total);
            if (tmp.length() == 0) throw new java.io.IOException(Text.T("下载为空", "empty download"));
        } finally {
            closeQuietly(in);
            closeQuietly(out);
            if (c != null) c.disconnect();
        }
    }

    /** 下载进度：提示栏写百分比与体积，组件行同步显示百分比。total 未知时只显示已下载量。 */
    private void progress(final int index, final String label, final long done, final long total) {
        final int pct = total > 0 ? (int) Math.min(100L, done * 100L / total) : -1;
        final String size = fmtSize(done) + (total > 0 ? " / " + fmtSize(total) : "");
        handler.post(new Runnable() {
            @Override
            public void run() {
                final int prev = downloadingPct;
                downloadingPct = pct;
                // 按钮上按 10% 一档换字，避免每次回报都抖一下
                if (pct >= 0 && installButton != null && (prev < 0 || pct == 100 || pct / 10 != prev / 10)) {
                    installButton.setText(T("下载 ", "Downloading ") + pct + "%");
                }
                installHint.setText(pct >= 0
                        ? T("正在下载 ", "Downloading ") + label + " " + pct + "%（" + size + "）"
                        : T("正在下载 ", "Downloading ") + label + " " + size);
                if (pct >= 0 && statusViews != null && index >= 0 && index < statusViews.length
                        && statusViews[index] != null) {
                    statusViews[index].setText(T("下载中 ", "Downloading ") + pct + "%");
                    statusViews[index].setTextColor(Color.parseColor("#F2B33D"));
                }
            }
        });
    }

    private static String fmtSize(long b) {
        if (b < 1024L) return b + " B";
        if (b < 1024L * 1024L) {
            return String.format(java.util.Locale.ROOT, "%.0f KB", b / 1024.0);
        }
        return String.format(java.util.Locale.ROOT, "%.1f MB", b / 1048576.0);
    }

    /** 下载包自检：包名、签名证书、版本必须比已装新、minSdk 不高于本机。通过返回 null。 */
    private String verifyDownload(int index, java.io.File f) {
        try {
            android.content.pm.PackageManager pm = getPackageManager();
            android.content.pm.PackageInfo pi = pm.getPackageArchiveInfo(f.getAbsolutePath(),
                    android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES);
            if (pi == null || pi.applicationInfo == null) {
                return Text.T("包解析失败", "unparsable APK");
            }
            pi.applicationInfo.sourceDir = f.getAbsolutePath();
            pi.applicationInfo.publicSourceDir = f.getAbsolutePath();
            if (!APPS[index][1].equals(pi.packageName)) {
                return Text.T("包名不对：", "wrong package: ") + pi.packageName;
            }
            String sha = certSha256(pi);
            if (sha == null || !sha.equalsIgnoreCase(APK_CERT_SHA[index])) {
                return Text.T("签名与记录的证书不一致", "signature does not match the recorded certificate");
            }
            long installed = 0L;
            try {
                installed = pm.getPackageInfo(APPS[index][1], 0).getLongVersionCode();
            } catch (Throwable t) {
                LogFile.quiet(MainActivity.this, "verifyDownload/installedVersion", t);
            }
            if (pi.getLongVersionCode() <= installed) {
                return Text.T("不比已装版本新（", "not newer than installed (") + pi.versionName + ")";
            }
            if (pi.applicationInfo.minSdkVersion > android.os.Build.VERSION.SDK_INT) {
                return Text.T("要求 Android ", "needs Android ") + androidName(pi.applicationInfo.minSdkVersion);
            }
            return null;
        } catch (Throwable t) {
            return t.getClass().getSimpleName();
        }
    }

    /** 取 APK 里签名证书的 SHA-256（小写十六进制），取不到返回 null。 */
    private static String certSha256(android.content.pm.PackageInfo pi) {
        try {
            android.content.pm.Signature[] sigs = pi.signingInfo == null
                    ? null : pi.signingInfo.getApkContentsSigners();
            if (sigs == null || sigs.length == 0) return null;
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] dig = md.digest(sigs[0].toByteArray());
            StringBuilder sb = new StringBuilder();
            for (byte b : dig) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Throwable t) {
            return null;
        }
    }

    private static void closeQuietly(java.io.Closeable c) {
        if (c == null) return;
        try {
            c.close();
        } catch (Throwable ignored) {
        }
    }

    private String statusText(int code) {
        return Installer.statusText(code);
    }

    // ---------------- 激活 ----------------

    private boolean shizukuRunning() {
        try {
            return rikka.shizuku.Shizuku.pingBinder();
        } catch (Throwable t) {
            return false;
        }
    }

    /** 开发者选项总开关是否打开（无线调试就藏在它里面）。 */
    private boolean developerOptionsOn() {
        try {
            return Settings.Global.getInt(getContentResolver(),
                    "development_settings_enabled", 0) == 1;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 跳到「关于手机」，用户在那里连点软件版本号开启开发者选项。 */
    private void openAboutPhone() {
        if (!startActivityQuiet(new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS))) {
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
                Toast.makeText(this, T("已打开设置，找「关于手机 → 软件版本号」连点 7 次",
                        "Settings opened; find About phone → Software version and tap it 7 times"),
                        Toast.LENGTH_LONG).show();
            } catch (Throwable t) {
                Toast.makeText(this, T("打不开设置：", "Cannot open Settings: ")
                        + t.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
            }
        }
    }

    private boolean dhizukuOwnerCached = false;

    /** Dhizuku 的运行状态：是否已作为设备所有者/管理员在跑。 */
    private void refreshDhizukuState() {
        if (dhizukuView == null) {
            return;
        }
        boolean installed = isInstalled(DHIZUKU_PKG);
        if (!installed) {
            dhizukuOwnerCached = false;
            dhizukuView.setText(T("Dhizuku：未安装。点上面的安装。","Dhizuku: not installed. Install it above."));
            dhizukuView.setTextColor(Color.parseColor("#F2B33D"));
            return;
        }
        String ver = "";
        try {
            ver = getPackageManager().getPackageInfo(DHIZUKU_PKG, 0).versionName;
        } catch (Throwable t) {
            LogFile.quiet(MainActivity.this, "refreshDhizukuState/version", t);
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
        } catch (Throwable t) {
            LogFile.quiet(MainActivity.this, "refreshDhizukuState/dpm", t);
        }

        dhizukuOwnerCached = owner;
        if (owner) {
            dhizukuView.setText(T("Dhizuku：", "Dhizuku: ") + ver + T(" 已激活运行中（设备所有者）"," · active as device owner"));
            dhizukuView.setTextColor(Color.parseColor("#4CC38A"));
        } else if (admin) {
            dhizukuView.setText(T("Dhizuku：", "Dhizuku: ") + ver + T(" 已注册为设备管理员，但还不是设备所有者"," · registered as device admin, not device owner yet"));
            dhizukuView.setTextColor(Color.parseColor("#F2B33D"));
        } else {
            dhizukuView.setText(T("Dhizuku：", "Dhizuku: ") + ver + T(" 已安装，未激活"," · installed, not active"));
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
            shizukuView.setText(T("Shizuku：未安装。请先在上面安装。","Shizuku: not installed. Install it above first."));
            shizukuView.setTextColor(Color.parseColor("#F2B33D"));
        } else if (running) {
            shizukuView.setText(T("Shizuku：已运行。激活请点「打开 Dhizuku」。","Shizuku: running. Tap Open Dhizuku to activate."));
            shizukuView.setTextColor(Color.parseColor("#4CC38A"));
        } else if (!developerOptionsOn() && !dhizukuOwnerCached) {
            // 没有开发者选项就没有无线调试，Shizuku 起不来，先把这一步指出来
            shizukuView.setText(T("Shizuku：未运行，且开发者选项还没开。点下面「配对 Shizuku」会先给开启步骤。",
                    "Shizuku: not running, and Developer options are off. Tap Wireless debugging below for the steps to enable them."));
            shizukuView.setTextColor(Color.parseColor("#F2B33D"));
        } else {
            shizukuView.setText(T("Shizuku：未运行。点下面启动，用无线调试配对一次即可。","Shizuku: not running. Start it below; one wireless-debugging pairing is enough."));
            shizukuView.setTextColor(Color.parseColor("#F2B33D"));
        }
        if (shizukuButton != null) {
            shizukuButton.setText(running ? T("Shizuku 已运行","Shizuku is running") : T("启动 Shizuku","Start Shizuku"));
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
                    } catch (Throwable t) {
                        LogFile.quiet(MainActivity.this, "startActivityQuiet", t);
                        return false;
                    }
    }

    /** 拉起配对：无线调试没开就先去设置，开了就直接打开 Shizuku 的配对页。 */
    private void launchShizuku() {
        if (shizukuRunning()) {
            Toast.makeText(this, T("Shizuku 已在运行","Shizuku is already running"), Toast.LENGTH_SHORT).show();
            refreshShizukuState();
            return;
        }
        if (!isInstalled(SHIZUKU_PKG)) {
            Toast.makeText(this, T("Shizuku 还没装，先点上面的安装","Shizuku is not installed yet, install it above first"), Toast.LENGTH_LONG).show();
            return;
        }

        if (!wirelessDebuggingOn()) {
            Intent wifi = new Intent("android.settings.WIRELESS_DEBUGGING");
            if (!startActivityQuiet(wifi)) {
                openWirelessDebugSettings();
            }
            log(T("先把「无线调试」打开（保持手机连 Wi-Fi），再回来点一次，我会直接拉起配对。","Turn on Wireless debugging first (keep the phone on Wi-Fi), then come back and tap again; the pairing screen opens directly."));
            Toast.makeText(this, T("已打开无线调试设置，打开开关后回来再点一次","Wireless debugging settings opened; flip the switch, come back and tap again"), Toast.LENGTH_LONG).show();
            return;
        }

        // 无线调试已开：直接进 Shizuku 的配对页
        Intent pair = new Intent();
        pair.setComponent(new ComponentName(SHIZUKU_PKG, "moe.shizuku.manager.adb.AdbPairingTutorialActivity"));
        if (startActivityQuiet(pair)) {
            log(T("配对输入框在通知栏里。下拉通知找 Shizuku 那条，输 6 位码后回弹窗点「配对」。","The pairing field lives in the notification shade. Pull it down, find the Shizuku notification, type the 6-digit code, then tap Pair in the dialog."));
            return;
        }
        Intent starter = new Intent();
        starter.setComponent(new ComponentName(SHIZUKU_PKG, "moe.shizuku.manager.starter.StarterActivity"));
        if (startActivityQuiet(starter)) {
            log(T("点「通过无线调试启动」，配对码输入框在通知栏里；填完点「配对」，再回本页。","Tap Start via wireless debugging; the code field is in the notification shade. After pairing, come back here."));
            return;
        }
        Intent main = getPackageManager().getLaunchIntentForPackage(SHIZUKU_PKG);
        if (main != null && startActivityQuiet(main)) {
            log(T("在 Shizuku 主界面点「启动」，按提示配对并启动。","In Shizuku, tap Start and follow the prompts to pair."));
            return;
        }
        Toast.makeText(this, T("打不开 Shizuku，可能未安装","Cannot open Shizuku; it may not be installed"), Toast.LENGTH_SHORT).show();
    }

    /** 打开遥测组件清理；增强版开关在它自己的设置里，需要手动打开。 */
    private void launchTelemetryCleaner() {
        if (!isInstalled(TELEMETRY_PKG)) {
            Toast.makeText(this, T("遥测组件清理还没装，先点上面的安装","Telemetry Cleaner is not installed yet, install it above first"), Toast.LENGTH_LONG).show();
            return;
        }
        Intent main = getPackageManager().getLaunchIntentForPackage(TELEMETRY_PKG);
        if (main != null && startActivityQuiet(main)) {
            log(T("进「设置」把「增强版」打开，清理才会走 Dhizuku 增强权限。","In its Settings turn on Enhanced mode, otherwise cleanup only gets plain Shizuku permissions."));
            return;
        }
        Toast.makeText(this, T("打不开遥测组件清理","Cannot open Telemetry Cleaner"), Toast.LENGTH_SHORT).show();
    }

    private void openWirelessDebugSettings() {
        if (!developerOptionsOn()) {
            // 没有开发者选项就没有无线调试开关，先给开启步骤
            showGuide(T("开启开发者选项","Enable Developer options"),
                    devGuide(),
                    T("去「关于手机」","Open About phone"),
                    new Runnable() {
                        @Override
                        public void run() {
                            openAboutPhone();
                        }
                    });
            return;
        }
        Intent it = new Intent(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(it);
            log(T("打开「无线调试」开关后回 Shizuku 点「启动」，会弹出配对码。","Enable Wireless debugging, return to Shizuku and tap Start; the pairing code will appear."));
        } catch (Throwable t) {
            Toast.makeText(this, T("打不开开发者选项：","Cannot open developer options: ") + t.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
        }
    }

    private void startActivation() {
        if (busyActivate) {
            return;
        }
        if (!isInstalled(DHIZUKU_PKG)) {
            log(T("没检测到 Dhizuku 安装记录，仍然继续尝试：如果确实没装，系统会直接报 unknown admin。","No Dhizuku install record found; trying anyway. If it truly is not installed the system reports unknown admin."));
        }
        busyActivate = true;
        setStateColor(Color.parseColor("#8E929A"));
        activateButton.setEnabled(false);
        activateButton.setText(T("处理中…","Working…"));

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    doActivate();
                } catch (Throwable t) {
                    log(T("出错：","Error: ") + t.getClass().getSimpleName() + " "
                            + (t.getMessage() == null ? "" : t.getMessage()));
                } finally {
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            busyActivate = false;
                            activateButton.setEnabled(true);
                            activateButton.setText(T("3.4 用 Shizuku 激活 Dhizuku","3.4 Activate Dhizuku via Shizuku"));
                            refreshDhizukuState();
                        }
                    });
                }
            }
        }).start();
    }

    private void doActivate() {
        resetPrecheck();
        log(T("1 检查 Shizuku 状态","1 Check Shizuku state"));
        if (!rikka.shizuku.Shizuku.pingBinder()) {
            log(T("Shizuku 未运行。已帮你打开 Shizuku，用无线调试启动后回来再点一次。","Shizuku is not running. It has been opened for you; start it over wireless debugging, then tap again."));
            setPrecheckRow(0, 2, T("未运行","Not running"));
            setPrecheckSummary(T("先让 Shizuku 跑起来，再点一次激活。","Start Shizuku first, then activate again."), false);
            handler.post(new Runnable() {
                @Override
                public void run() {
                    launchShizuku();
                    Toast.makeText(MainActivity.this,
                            T("Shizuku 未运行，已打开它；用无线调试启动后回来再点一次。","Shizuku is not running; it was opened. Start it over wireless debugging, then tap again."),
                            Toast.LENGTH_LONG).show();
                }
            });
            return;
        }
        int perm = rikka.shizuku.Shizuku.checkSelfPermission();
        if (perm != PackageManager.PERMISSION_GRANTED) {
            log(T("Shizuku 已运行，但本应用还没有授权。正在弹出授权请求…","Shizuku is running but this app is not authorized yet. Requesting permission…"));
            setPrecheckRow(0, 2, T("已运行，未授权本应用","Running, not authorized for this app"));
            setPrecheckSummary(T("在弹窗里允许授权，然后点一次激活。","Allow the permission in the dialog, then activate again."), false);
            handler.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        rikka.shizuku.Shizuku.requestPermission(REQ_SHIZUKU);
                    } catch (Throwable t) {
                        log(T("请求授权失败：","Permission request failed: ") + t);
                    }
                }
            });
            setState(T("请在弹窗里允许 Shizuku 授权，然后再点一次。","Allow the Shizuku permission in the dialog, then tap again."));
            setStateColor(Color.parseColor("#FF9F43"));
            handler.post(new Runnable() {
                @Override
                public void run() {
                    Toast.makeText(MainActivity.this,
                            T("还没授权 Shizuku，在弹窗里点「允许」后再点一次激活。","Shizuku is not authorized yet; tap Allow in the dialog, then activate again."),
                            Toast.LENGTH_LONG).show();
                }
            });
            return;
        }
        log(T("Shizuku 已运行且已授权。","Shizuku is running and authorized."));
        setPrecheckRow(0, 1, T("已运行且已授权","Running and authorized"));

        log(T("2 预检：多用户","2 Pre-check: users"));
        String users = exec("pm list users");
        extraUsers.clear();
        extraUsers.addAll(PrecheckScanner.extraUsers(users));
        if (extraUsers.isEmpty()) {
            log(T("只剩机主用户，通过。","Only the owner user remains. Passed."));
            setPrecheckRow(1, 1, T("只有机主用户","Owner only"));
        } else {
            log(T("发现额外用户：","Extra users found: ") + extraUsers + T("，这是 Android 拒绝设置设备所有者的原因。"," which is why Android refuses device owner."));
            setPrecheckRow(1, 2, extraUsers.size() + T(" 个："," found: ") + extraUsers
                    + T("（按下面 3.1 删除账户清掉）"," (clear it with 3.1 Delete accounts below)"));
        }

        log(T("3 预检：系统账号","3 Pre-check: accounts"));
        accountPackages.clear();
        for (PrecheckScanner.Account a : PrecheckScanner.accounts(exec("dumpsys account"))) {
            accountPackages.add(a.type);
            log(T("账号 ","Account ") + a.name + " → " + accountLabel(a.type));
        }
        if (accountPackages.isEmpty()) {
            log(T("没有系统账号，通过。","No accounts. Passed."));
            setPrecheckRow(2, 1, T("没有系统账号","No accounts"));
        } else {
            setPrecheckRow(2, 2, accountPackages.size() + T(" 个"," found")
                    + "\n" + accountList(accountPackages, 3)
                    + "\n" + T("（按下面 3.1 / 3.3 清掉）"," (clear them with 3.1 / 3.3 below)"));
        }

        log(T("4 预检：是否已有设备所有者","4 Pre-check: existing device owner"));
        String owners = deviceOwners();
        log(T("设备所有者查询 → ","Device owners → ") + (owners.isEmpty() ? T("（无）","(none)") : brief(owners)));
        String policy = exec("dumpsys device_policy");
        if (policy.contains(DHIZUKU_PKG)) {
            log(T("检测到 Dhizuku 已在设备策略里，尝试确认状态…","Dhizuku is already in device policy; confirming its state…"));
        }
        // 清单里不再单列这一项：能不能读、有没有冲突只影响结论行，不影响用户要点的按钮。
        PrecheckScanner.Owner owner = PrecheckScanner.owner(owners, DHIZUKU_PKG);
        boolean otherOwner = owner.any && !owner.dhizuku;
        if (otherOwner) {
            log(T("注意：系统里已经有别的设备所有者了。一个设备只能有一个，先撤销它才能激活 Dhizuku。","Note: another app is already the device owner. Only one is allowed, so revoke it before activating Dhizuku."));
        }

        if (!extraUsers.isEmpty() || !accountPackages.isEmpty() || otherOwner) {
            log("");
            log(T("结论：先清掉上面这些再激活，否则系统会直接拒绝。","Conclusion: clear the items above first, otherwise the system refuses outright."));
            setPrecheckSummary(T("有阻塞项：","Blocking: ")
                    + (extraUsers.isEmpty() ? "" : T("其他用户 ","extra users "))
                    + (accountPackages.isEmpty() ? "" : T("系统账号 ","system accounts "))
                    + (otherOwner ? T("已有设备所有者（先撤销）","another device owner (revoke it) ") : "")
                    + T("，清完再点激活"," - clear them, then activate"), false);
            final String blockMsg = T("系统会拒绝设置设备所有者，还差这几项：","The system refuses a device owner; still outstanding: ")
                    + (extraUsers.isEmpty() ? "" : T("机主之外的用户 ","extra users ") + extraUsers.size() + T(" 个；",";"))
                    + (accountPackages.isEmpty() ? "" : T("系统账号 ","accounts ") + accountPackages.size() + T(" 个；",";"))
                    + (otherOwner ? T("已有别的设备所有者（在系统设置里先撤销）","another device owner (revoke it in system settings)") : "")
                    + T("按顺序清理：3.1 删除账户 → 3.2 重置原子隐私系统 → 3.3 卸载豆包，清完再点激活。",
                    "Clear them in order: 3.1 delete accounts → 3.2 reset Atomic Privacy System → 3.3 uninstall Doubao, then activate again.");
            handler.post(new Runnable() {
                @Override
                public void run() {
                    showFailureToast(blockMsg);
                }
            });
            return;
        }

        log(T("3.4 用 Shizuku 激活 Dhizuku","3.4 Activate Dhizuku via Shizuku"));
        log(T("预检通过，打开 Dhizuku。","Pre-checks passed; opening Dhizuku."));
        setPrecheckSummary(T("三项全部通过，正在打开 Dhizuku。","All three passed; opening Dhizuku."), true);
        setState(T("已打开 Dhizuku，请点击「激活（通过 Shizuku）」","Dhizuku opened; tap Activate (via Shizuku)"));
        setStateColor(Color.parseColor("#8E929A"));
        handler.post(new Runnable() {
            @Override
            public void run() {
                openDhizuku();
                Toast.makeText(MainActivity.this,
                        T("已打开 Dhizuku，请点击「激活（通过 Shizuku）」","Dhizuku opened; tap Activate (via Shizuku)"),
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    /**
     * 账号 type 多数就是认证器包名。换成用户认得出的软件名，后面留包名便于核对；
     * 包查不到（虚拟认证器、未安装、被隐藏）就原样显示 type。
     */
    private String accountLabel(String type) {
        String raw = type == null ? "" : type.trim();
        if (raw.isEmpty()) return raw;
        try {
            PackageManager pm = getPackageManager();
            android.content.pm.ApplicationInfo ai = pm.getApplicationInfo(raw, 0);
            CharSequence label = pm.getApplicationLabel(ai);
            if (label != null) {
                String name = label.toString().trim();
                if (!name.isEmpty() && !name.equalsIgnoreCase(raw)) return name + " · " + raw;
            }
        } catch (Throwable ignored) {
            // 虚拟认证器、已卸载、被隐藏的包查不到，属预期，直接回落显示 type
        }
        return raw;
    }

    /** 把账号 type 列表拼成多行文本，最多列 max 个，余下只报数量。 */
    private String accountList(Set<String> types, int max) {
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (String tp : types) {
            if (shown >= max) break;
            if (shown > 0) sb.append('\n');
            sb.append(accountLabel(tp));
            shown++;
        }
        if (types.size() > shown) {
            sb.append('\n').append(T("…另有 ","…plus ") + (types.size() - shown) + T(" 个"," more"));
        }
        return sb.toString();
    }

    /**
     * 查询设备所有者：优先 dpm list-owners（Android 11+，输出形如 “User  0: admin=…,DeviceOwner”）。
     * 有的 ROM 在 help 里列了这条却报 Unknown command，有的干脆静默返回空（日志里见过 `（无输出）`），
     * 这两种都退回 dumpsys device_policy 里找 owner / admin 行。
     */
    private String deviceOwners() {
        String out = exec("dpm list-owners");
        String t = out == null ? "" : out.trim();
        String lower = t.toLowerCase(java.util.Locale.ROOT);
        if (!t.isEmpty() && !lower.contains("unknown command") && !lower.contains("usage:")) {
            return t;
        }
        StringBuilder sb = new StringBuilder();
        String policy = exec("dumpsys device_policy");
        for (String line : (policy == null ? "" : policy).split("\n")) {
            String s = line.trim();
            String flat = s.toLowerCase(java.util.Locale.ROOT);
            if (s.isEmpty() || flat.contains("null")) continue;
            flat = flat.replace(" ", "");
            if (flat.contains("deviceowner") || flat.contains("profileowner") || flat.contains("admin=")) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append(s);
            }
        }
        return sb.toString();
    }

    /** 去掉 help/usage 这类噪音，只留前两行有内容的文字。 */
    private static String brief(String out) {
        if (out == null) return "";
        StringBuilder sb = new StringBuilder();
        for (String line : out.split("\n")) {
            String t = line.trim();
            if (t.isEmpty()) continue;
            if (t.startsWith("Usage:") || t.equals("help") || t.startsWith("Prints this help")) break;
            if (sb.length() > 0) sb.append(" · ");
            sb.append(t.length() > 100 ? t.substring(0, 100) + "…" : t);
            if (sb.length() > 180) break;
        }
        return sb.toString();
    }

    /**
     * 进页面就查一遍「其他用户 / 系统账号」，填进预检清单，
     * 让用户点激活之前就知道挡路项在哪；20 秒内重复进页面不重查。
     * 设备所有者状态也在这一趟查，但不占一行，冲突时只写进总结行。
     */
    private void refreshPrecheck() {
        if (precheckPanel == null) return;
        boolean running = false;
        try {
            running = rikka.shizuku.Shizuku.pingBinder();
        } catch (Throwable t) {
            LogFile.quiet(MainActivity.this, "refreshPrecheck/pingBinder", t);
        }
        boolean ready = running;
        if (ready) {
            try {
                ready = rikka.shizuku.Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
            } catch (Throwable t) {
                LogFile.quiet(MainActivity.this, "refreshPrecheck/checkSelfPermission", t);
                ready = false;
            }
        }
        if (!ready) {
            final boolean isRunning = running;
            handler.post(new Runnable() {
                @Override
                public void run() {
                    if (precheckPanel == null) return;
                    precheckPanel.setVisibility(View.VISIBLE);
                    setPrecheckRow(0, 2, isRunning
                            ? T("已运行，未授权本应用","Running, not authorized for this app")
                            : T("未运行","Not running"));
                    setPrecheckRow(1, 0, T("等 Shizuku 授权后再查","Needs Shizuku"));
                    setPrecheckRow(2, 0, T("等 Shizuku 授权后再查","Needs Shizuku"));
                    setPrecheckSummary(isRunning
                            ? T("还差一步：在 Shizuku 里给本应用授权。","One step left: authorize this app in Shizuku.")
                            : T("先按「2 Shizuku 设置」把 Shizuku 启动起来。","Start Shizuku in section 2 first."), false);
                }
            });
            return;
        }
        if (System.currentTimeMillis() - lastPrecheckAt < 20000
                && precheckPanel.getVisibility() == View.VISIBLE) {
            return;
        }
        lastPrecheckAt = System.currentTimeMillis();
        resetPrecheck();
        setPrecheckRow(0, 1, T("已运行且已授权","Running and authorized"));
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final List<Integer> users = PrecheckScanner.extraUsers(exec("pm list users"));
                    final java.util.LinkedHashSet<String> accts = new java.util.LinkedHashSet<String>();
                    for (PrecheckScanner.Account a : PrecheckScanner.accounts(exec("dumpsys account"))) {
                        accts.add(a.type);
                    }
                    PrecheckScanner.Owner owner = PrecheckScanner.owner(deviceOwners(), DHIZUKU_PKG);
                    final boolean hasOwner = owner.any && !owner.dhizuku;

                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (users.isEmpty()) {
                                setPrecheckRow(1, 1, T("只有机主用户","Owner only"));
                            } else {
                                setPrecheckRow(1, 2, users.size() + T(" 个："," found: ") + users
                                        + T("（按下面 3.1 删除账户清理）"," (clear with 3.1 Delete accounts below)"));
                            }
                            if (accts.isEmpty()) {
                                setPrecheckRow(2, 1, T("没有系统账号","No accounts"));
                            } else {
                                setPrecheckRow(2, 2, accts.size() + T(" 个"," found")
                                        + "\n" + accountList(accts, 3)
                                        + "\n" + T("（按下面 3.1 / 3.3 清理）"," (clear with 3.1 / 3.3 below)"));
                            }
                            boolean blocked = !users.isEmpty() || !accts.isEmpty() || hasOwner;
                            setPrecheckSummary(blocked
                                            ? (hasOwner
                                                ? T("已有别的设备所有者，先在系统里撤销它再点 3.4","Another app is device owner - revoke it, then tap 3.4")
                                                : T("有阻塞项，清完再点 3.4 激活（本清单会自动复查）","Blocking items - clear them, then tap 3.4 (this list auto-rechecks)"))
                                            : T("三项都干净，可以点 3.4 激活","All clear - tap 3.4 to activate"),
                                    !blocked);
                        }
                    });
                } catch (Throwable t) {
                    LogFile.quiet(MainActivity.this, "refreshPrecheck/scan", t);
                }
            }
        }).start();
    }

    /** 预检清单的一行：状态符号 + 标题 + 说明。 */
    private static final class PrecheckRow {
        TextView mark;
        TextView title;
        TextView detail;
    }

    private PrecheckRow addPrecheckRow(String titleZh, String titleEn) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.TOP);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(6);
        row.setLayoutParams(rlp);

        PrecheckRow r = new PrecheckRow();
        r.mark = new TextView(this);
        r.mark.setText("…");
        r.mark.setTextColor(COLOR_IDLE);
        r.mark.setTextSize(14);
        r.mark.setWidth(dp(24));
        row.addView(r.mark);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        r.title = new TextView(this);
        r.title.setText(T(titleZh, titleEn));
        r.title.setTextColor(Color.parseColor("#D7DBE0"));
        r.title.setTextSize(13);
        col.addView(r.title);

        r.detail = new TextView(this);
        r.detail.setTextColor(COLOR_IDLE);
        r.detail.setTextSize(11);
        r.detail.setPadding(0, dp(2), 0, 0);
        r.detail.setVisibility(View.GONE);
        col.addView(r.detail);

        row.addView(col);
        precheckPanel.addView(row);
        return r;
    }

    private static final int COLOR_IDLE = Color.parseColor("#8E929A");
    private static final int COLOR_PASS = Color.parseColor("#3DD68C");
    private static final int COLOR_BLOCK = Color.parseColor("#FF5C5C");

    /** 清空清单并显示，用于每次点激活时重新走一遍。 */
    private void resetPrecheck() {
        handler.post(new Runnable() {
            @Override
            public void run() {
                if (precheckPanel == null || precheckRows == null) return;
                precheckPanel.setVisibility(View.VISIBLE);
                for (PrecheckRow r : precheckRows) {
                    r.mark.setText("…");
                    r.mark.setTextColor(COLOR_IDLE);
                    r.detail.setText("");
                    r.detail.setVisibility(View.GONE);
                }
                if (precheckSummary != null) precheckSummary.setVisibility(View.GONE);
            }
        });
    }

    /** state：0 检查中、1 通过、2 阻塞。detail 传空则不显示第二行。 */
    private void setPrecheckRow(final int index, final int state, final String detail) {
        handler.post(new Runnable() {
            @Override
            public void run() {
                if (precheckRows == null || index < 0 || index >= precheckRows.length) return;
                PrecheckRow r = precheckRows[index];
                if (state == 1) {
                    r.mark.setText("✓");
                    r.mark.setTextColor(COLOR_PASS);
                } else if (state == 2) {
                    r.mark.setText("✕");
                    r.mark.setTextColor(COLOR_BLOCK);
                } else {
                    r.mark.setText("…");
                    r.mark.setTextColor(COLOR_IDLE);
                }
                if (detail == null || detail.isEmpty()) {
                    r.detail.setVisibility(View.GONE);
                } else {
                    r.detail.setText(detail);
                    r.detail.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    private void setPrecheckSummary(final String text, final boolean ok) {
        handler.post(new Runnable() {
            @Override
            public void run() {
                if (precheckSummary == null) return;
                if (text == null || text.isEmpty()) {
                    precheckSummary.setVisibility(View.GONE);
                    return;
                }
                precheckSummary.setText(text);
                precheckSummary.setTextColor(ok ? COLOR_PASS : COLOR_BLOCK);
                precheckSummary.setVisibility(View.VISIBLE);
            }
        });
    }

    private void setStateColor(final int color) {
        handler.post(new Runnable() {
            @Override
            public void run() {
                if (stateView != null) stateView.setTextColor(color);
            }
        });
    }

    /** 开发者选项未开时的指引：没有它就没有无线调试，Shizuku 起不来。 */
    private static final String DEV_GUIDE_ZH =
            "Shizuku 免电脑启动依赖「无线调试」，而无线调试开关只在开发者选项里。\n\n"
            + "1. 打开「设置 → 关于手机」（部分机型在「设置 → 系统 → 关于手机」）。\n\n"
            + "2. 找到「软件版本号」（有的机型叫「版本号」），连点 7 次。\n\n"
            + "3. 输入锁屏密码，提示「您已处于开发者模式」。\n\n"
            + "4. 返回「设置 → 系统管理 / 更多设置 → 开发者选项」，打开总开关。\n\n"
            + "5. 在开发者选项里找到「无线调试」并打开（手机保持连 Wi-Fi）。\n\n"
            + "6. 回本页点「启动 Shizuku」。\n\n"
            + "已经激活过 Dhizuku 的话不需要这一步：设备所有者身份持久保存，关掉开发者选项也照常工作，"
            + "只有依赖 Shizuku 的清障与遥测清理会提示「Shizuku 未运行」。";

    private static final String DEV_GUIDE_EN =
            "Starting Shizuku without a computer needs Wireless debugging, which only exists in Developer options.\n\n"
            + "1. Open Settings → About phone (on some models: Settings → System → About phone).\n\n"
            + "2. Find Software version (sometimes Build number) and tap it 7 times.\n\n"
            + "3. Enter your lock-screen password; the system says “You are now a developer”.\n\n"
            + "4. Go back to Settings → System management / More settings → Developer options and switch it on.\n\n"
            + "5. Inside Developer options, enable Wireless debugging (keep the phone on Wi-Fi).\n\n"
            + "6. Come back to this page and tap Start Shizuku.\n\n"
            + "If Dhizuku is already activated you can skip all this: the device-owner role persists, so Developer options can stay off.\n"
            + "Only the Shizuku-based blockers and telemetry cleanup will report “Shizuku is not running”.";

    /** 按当前语言取操作流程 / 三份指引。 */
    private String flowText() {
        return T(FLOW_ZH, FLOW_EN);
    }

    private String accGuide() {
        return T(ACC_GUIDE_ZH, ACC_GUIDE_EN);
    }

    private String privacyGuide() {
        return T(PRIVACY_GUIDE_ZH, PRIVACY_GUIDE_EN);
    }

    private String devGuide() {
        return T(DEV_GUIDE_ZH, DEV_GUIDE_EN);
    }

    private static final String FLOW_ZH =
            "适用机型：vivo（OriginOS / Funtouch OS），其它品牌换对应系统入口。第一次用按顺序做，别跳步。\n"
            + "\n"
            + "1. 安装组件：点「安装全部」，允许安装未知应用，三行都变「已安装」。\n"
            + "\n"
            + "2. Shizuku 设置：点「配对 Shizuku」（没有开发者选项时它会带你去「关于手机 → 软件版本号」连点 7 次），开「无线调试」，点「启动 Shizuku」，在 Shizuku 里点「通过无线调试启动」。6 位码在通知栏里，输完点「配对」，本页 Shizuku 那行变「已运行」。\n"
            + "\n"
            + "3. Dhizuku 设置：这区会列出挡路项，先按「3.1 删除账户」「3.2 重置原子隐私系统」「3.3 卸载豆包」逐个点开照指引手动清掉；再点「3.4 用 Shizuku 激活 Dhizuku」，自检通过后它打开 Dhizuku，在那边点「激活（通过 Shizuku）」，本页那行变「已激活运行中」即成功。\n"
            + "\n"
            + "4. 清理遥测：点「打开遥测组件清理」，它的「设置」里开「增强版」，再按它界面清。\n"
            + "\n"
            + "5. 完成：要撤销激活，点「取消激活」，按提示手动确认。";

    private static final String FLOW_EN =
            "vivo (OriginOS / Funtouch OS); use the equivalent screens on other brands. First run: follow the order, don't skip steps.\n"
            + "\n"
            + "1. Install components: tap Install all, allow unknown-app installs, and wait for all three rows to read Installed.\n"
            + "\n"
            + "2. Shizuku setup: tap Pair Shizuku (if Developer options are off it walks you to About phone → Software version, tap it 7 times), turn on Wireless debugging, tap Start Shizuku, then Start via Wireless debugging inside Shizuku. The 6-digit code is in the notification shade; type it, tap Pair, and the Shizuku row reads Running.\n"
            + "\n"
            + "3. Dhizuku setup: this section lists the blockers; open Delete accounts, Reset Privacy Space and Uninstall Doubao one by one and clear them by hand. Then tap Activate Dhizuku via Shizuku; once its checks pass it opens Dhizuku, tap Activate (via Shizuku) there, and the line here reads active when done.\n"
            + "\n"
            + "4. Clean telemetry: tap Open Telemetry Cleaner, turn on Enhanced mode in its settings, then clean from its UI.\n"
            + "\n"
            + "5. Done: to revoke activation, tap Deactivate and confirm it manually.";

    private static final String ACC_GUIDE_ZH =
            "账号请手动删除：设置 → 用户与账号 → 点该账号 → 底部「删除账号」。";

    private static final String ACC_GUIDE_EN =
            "Delete the account by hand: Settings → Users & accounts → tap the account → Delete account at the bottom.";

    private static final String PRIVACY_GUIDE_ZH =
            "原子隐私系统会占一个用户，重置会清空其中数据：进原子隐私系统 → 打开里面的「设置」→ 更多设置 → 底部「重置原子隐私系统」。";

    private static final String PRIVACY_GUIDE_EN =
            "Privacy Space occupies a user and resetting it wipes everything inside: open Privacy Space → open Settings inside it → More settings → Reset Privacy Space at the bottom.";

    /** 只有说明、没有后续动作的提示框。 */
    private void showGuide(String title, String guide) {
        new android.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(guide)
                .setNegativeButton(T("知道了","Got it"), null)
                .show();
    }

    private void showGuide(String title, String guide, String autoLabel, final Runnable auto) {
        new android.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(guide)
                .setNegativeButton(T("知道了","Got it"), null)
                .setPositiveButton(autoLabel, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int w) {
                        auto.run();
                    }
                })
                .show();
    }

    /** 底部 Shell：命令交给 Shizuku 跑，结果显示在输入框下方。 */
    private void runShell() {
        if (shellInput == null) return;
        final String cmd = shellInput.getText().toString().trim();
        if (cmd.length() == 0) {
            showShell(T("先输入命令。", "Type a command first."));
            return;
        }
        if (!rikka.shizuku.Shizuku.pingBinder()) {
            showShell(T("Shizuku 未运行：先到上面「2 Shizuku 设置」启动并授权，再回来执行。",
                    "Shizuku is not running: start and authorize it in step 2 above, then run again."));
            return;
        }
        if (rikka.shizuku.Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            showShell(T("还没有 Shizuku 授权：在系统弹窗里点「允许」，再执行一次。",
                    "No Shizuku permission yet: tap Allow in the system dialog, then run again."));
            try {
                rikka.shizuku.Shizuku.requestPermission(REQ_SHIZUKU);
            } catch (Throwable t) {
                LogFile.quiet(MainActivity.this, "runShell/requestPermission", t);
            }
            return;
        }
        showShell(T("执行中…", "Running…"));
        new Thread(new Runnable() {
            @Override
            public void run() {
                String out = ShellRunner.exec(cmd);
                if (out == null) out = "";
                if (out.trim().length() == 0) out = T("（无输出）", "(no output)");
                showShell(out);
                log("$ " + cmd);
                log(out);
            }
        }).start();
    }

    /** Shell 输出统一走这里：写进页面下方的结果框，并把页面滚到底，保证看得见。 */
    private void showShell(final String text) {
        handler.post(new Runnable() {
            @Override
            public void run() {
                if (shellOut == null) return;
                String body = text == null ? "" : text;
                if (body.length() > 200000) {
                    body = "…" + body.substring(body.length() - 200000);
                }
                shellOut.setText(body);
                shellOut.setVisibility(View.VISIBLE);
                if (scrollView != null) {
                    scrollView.post(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                scrollView.fullScroll(View.FOCUS_DOWN);
                            } catch (Throwable ignored) {
                            }
                        }
                    });
                }
            }
        });
    }

    private void copyText(String text) {
        try {
            android.content.ClipboardManager cm =
                    (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("toolbox-shell", text));
        } catch (Throwable t) {
            LogFile.quiet(MainActivity.this, "copyText", t);
        }
    }

    /** 激活失败只在底部提示一句，不打断操作。 */
    private void showFailureToast(final String reason) {
        try {
            Toast.makeText(this, T("激活失败：","Activation failed: ") + reason, Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            LogFile.quiet(MainActivity.this, "showFailureToast", t);
        }
    }

    private void confirmRun(String title, String msg, final Runnable action) {
        new android.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(msg)
                .setNegativeButton(T("取消","Cancel"), null)
                .setPositiveButton(T("继续","Continue"), new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int w) {
                        action.run();
                    }
                })
                .show();
    }

    private boolean requireShizuku() {
        if (!rikka.shizuku.Shizuku.pingBinder()) {
            log(T("Shizuku 未运行，先点上面的「启动 Shizuku」。","Shizuku is not running; use Start Shizuku above first."));
            return false;
        }
        if (rikka.shizuku.Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            log(T("还没有 Shizuku 授权，先在激活区允许授权。","This app has no Shizuku permission yet; allow it in the activation step."));
            handler.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        rikka.shizuku.Shizuku.requestPermission(REQ_SHIZUKU);
                    } catch (Throwable t) {
                        LogFile.quiet(MainActivity.this, "requestPermission", t);
                    }
                }
            });
            return false;
        }
        return true;
    }


    /** 撤销设备所有者只能在 Dhizuku 里做，这里只给说明并把它打开。 */
    /** 取消激活：打开 Dhizuku，再由提示告诉用户手动取消。 */
    private void confirmRevoke() {
        if (!isInstalled(DHIZUKU_PKG)) {
            Toast.makeText(this, T("没装 Dhizuku，先在「1 安装组件」里装好。",
                    "Dhizuku is not installed; install it in step 1."), Toast.LENGTH_LONG).show();
            return;
        }
        openDhizuku();
        Toast.makeText(this, T("已打开，请手动取消激活",
                "Opened. Please deactivate manually."), Toast.LENGTH_LONG).show();
    }

    /** 打开 Dhizuku；撤销设备所有者由用户在它自己的界面里手动完成。 */
    private void openDhizuku() {
        handler.post(new Runnable() {
            @Override
            public void run() {
                Intent it = new Intent();
                it.setComponent(new ComponentName(DHIZUKU_PKG,
                        "com.rosan.dhizuku.ui.activity.SettingsActivity"));
                if (startActivityQuiet(it)) {
                    log(T("请手动取消激活，完成后回本页复查。",
                            "Please deactivate manually, then come back here to re-check."));
                    return;
                }
                Intent main = getPackageManager().getLaunchIntentForPackage(DHIZUKU_PKG);
                if (main != null && startActivityQuiet(main)) {
                    log(T("请手动取消激活，完成后回本页复查。",
                            "Please deactivate manually, then come back here to re-check."));
                    return;
                }
                Toast.makeText(MainActivity.this, T("打不开 Dhizuku，可能未安装","Cannot open Dhizuku; it may not be installed"), Toast.LENGTH_SHORT).show();
            }
        });
    }

    // ---------------- 清理遥测组件 ----------------

    private boolean ensureShizuku() {
        if (!rikka.shizuku.Shizuku.pingBinder()) {
            log(T("Shizuku 未运行。先去启动 Shizuku，再回来点一次。","Shizuku is not running. Start it, then come back and tap again."));
            return false;
        }
        if (rikka.shizuku.Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            log(T("本应用还没有 Shizuku 授权，正在弹窗请求，请允许后再点一次。","This app has no Shizuku permission; a dialog is opening, allow it and tap again."));
            handler.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        rikka.shizuku.Shizuku.requestPermission(REQ_SHIZUKU);
                    } catch (Throwable t) {
                        LogFile.quiet(MainActivity.this, "requestPermission", t);
                    }
                }
            });
            return false;
        }
        return true;
    }

    private String exec(String cmd) {
        return ShellRunner.exec(cmd);
    }

    /** 写一条日志：只落盘，界面里的日志在「查看日志」那一页看。 */
    private void log(final String text) {
        if (text == null) return;
        LogFile.append(MainActivity.this, text);
    }

    private void setState(final String text) {
        handler.post(new Runnable() {
            @Override
            public void run() {
                try {
                    if (stateView != null) {
                        stateView.setText(text);
                        stateView.setVisibility(View.VISIBLE);
                    }
                } catch (Throwable t) {
                    LogFile.quiet(MainActivity.this, "setState", t);
                }
                refreshDhizukuState();
            }
        });
    }
}