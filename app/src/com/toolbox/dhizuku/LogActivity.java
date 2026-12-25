package com.toolbox.dhizuku;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.BufferedReader;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 日志单独一页：主界面只留「查看日志」入口。 */
public class LogActivity extends Activity {

    /** 只展示尾部这么多字符，日志文件轮转到 512 KB 时界面也不至于卡住。 */
    private static final int TAIL_CHARS = 100 * 1024;

    /** 存成文件时走系统文件选择器，不需要存储权限。 */
    private static final int REQ_SAVE = 4301;

    private TextView logView;
    private TextView diagView;
    private ScrollView scroll;

    private static String T(String zh, String en) {
        return Text.T(zh, en);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#0F1114"));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(26), dp(20), dp(26));

        TextView title = new TextView(this);
        title.setText(T("日志", "Log"));
        title.setTextColor(Color.WHITE);
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setTextColor(Color.parseColor("#8E929A"));
        sub.setTextSize(12);
        sub.setPadding(0, dp(8), 0, 0);
        sub.setText(T("记录本应用的每一次操作。「生成诊断信息」会把机型、系统、组件状态和日志尾部拼成一段，粘贴即用。",
                "Every action this app performed. Generate diagnostics bundles device, OS, component state and the log tail into one paste-ready block."));
        root.addView(sub);

        Button diag = buildButton(T("生成诊断信息", "Generate diagnostics"), true);
        diag.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                generateDiag((Button) v);
            }
        });

        diagView = new TextView(this);
        diagView.setTextColor(Color.parseColor("#B9BEC7"));
        diagView.setTextSize(11);
        diagView.setTypeface(Typeface.MONOSPACE);
        diagView.setPadding(dp(12), dp(12), dp(12), dp(12));
        diagView.setBackgroundColor(Color.parseColor("#12181A"));
        diagView.setTextIsSelectable(true);
        diagView.setVisibility(View.GONE);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = dp(12);
        diagView.setLayoutParams(dlp);

        logView = new TextView(this);
        logView.setTextColor(Color.parseColor("#B9BEC7"));
        logView.setTextSize(11);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setPadding(dp(12), dp(12), dp(12), dp(12));
        logView.setBackgroundColor(Color.parseColor("#08090B"));
        logView.setTextIsSelectable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(14);
        logView.setLayoutParams(lp);
        root.addView(logView);

        Button copy = buildButton(T("复制日志", "Copy log"), false);
        copy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                copyLog();
            }
        });
        root.addView(copy);

        Button save = buildButton(T("保存日志", "Save log"), false);
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveLog();
            }
        });
        root.addView(save);

        // 诊断放在页面下方：日志与两个日志动作之后，读日志时不用回顶部
        LinearLayout.LayoutParams dgp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dgp.topMargin = dp(16);
        root.addView(diag, dgp);
        root.addView(diagView);

        Button close = buildButton(T("关闭", "Close"), true);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        root.addView(close);

        scroll.addView(root);
        setContentView(scroll);

        loadLog();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadLog();
    }

    private void loadLog() {
        String text = readTail();
        if (logView == null) return;
        logView.setText(text.length() == 0 ? T("还没有日志。", "No log yet.") : text);
        if (scroll != null) {
            scroll.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        scroll.fullScroll(View.FOCUS_DOWN);
                    } catch (Throwable ignored) {
                    }
                }
            });
        }
    }

    private String readTail() {
        File f = LogFile.file(this);
        StringBuilder sb = new StringBuilder();
        BufferedReader r = null;
        try {
            if (!f.exists() || f.length() == 0) return "";
            r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
            char[] buf = new char[8192];
            int n;
            while ((n = r.read(buf)) > 0) {
                sb.append(buf, 0, n);
                if (sb.length() > TAIL_CHARS * 2) {
                    sb.delete(0, sb.length() - TAIL_CHARS);
                }
            }
        } catch (Throwable t) {
            sb.append(T("读日志失败：", "Cannot read log: ")).append(t.getClass().getSimpleName());
        } finally {
            try { if (r != null) r.close(); } catch (Throwable ignored) { }
        }
        if (sb.length() > TAIL_CHARS) {
            return "…" + sb.substring(sb.length() - TAIL_CHARS);
        }
        return sb.toString();
    }

    /** 诊断要跑 shell，丢后台；拿到后摊在按钮下方，同时复制到剪贴板。 */
    private void generateDiag(final Button trigger) {
        final String idle = T("生成诊断信息", "Generate diagnostics");
        trigger.setEnabled(false);
        trigger.setText(T("正在读取…", "Reading…"));
        new Thread(new Runnable() {
            @Override
            public void run() {
                String text;
                try {
                    text = Diagnostics.build(getApplicationContext());
                } catch (Throwable t) {
                    text = T("生成诊断信息失败：", "Cannot generate diagnostics: ")
                            + t.getClass().getSimpleName();
                }
                final String result = text;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        trigger.setEnabled(true);
                        trigger.setText(idle);
                        if (diagView != null) {
                            diagView.setVisibility(View.VISIBLE);
                            diagView.setText(result);
                        }
                        copyDiag(result);
                    }
                });
            }
        }).start();
    }

    private void copyDiag(String text) {
        try {
            android.content.ClipboardManager cm =
                    (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("dhizuku-diagnostics", text));
            Toast.makeText(this, T("诊断信息已复制，直接粘贴即可。",
                    "Diagnostics copied; paste it where it is needed."), Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Toast.makeText(this, T("复制失败：", "Copy failed: ") + t.getClass().getSimpleName(),
                    Toast.LENGTH_SHORT).show();
        }
    }

    private void copyLog() {
        try {
            android.content.ClipboardManager cm =
                    (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText(
                    "toolbox-log", logView == null ? "" : logView.getText().toString()));
            Toast.makeText(this, T("日志已复制，文件：", "Log copied. File: ")
                    + LogFile.file(this).getAbsolutePath(), Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Toast.makeText(this, T("复制失败：", "Copy failed: ") + t.getClass().getSimpleName(),
                    Toast.LENGTH_SHORT).show();
        }
    }

    /** 拉起系统「另存为」：文件名带时间，内容取整份日志而不是界面上的尾部。 */
    private void saveLog() {
        try {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TITLE, "dhizuku-toolbox-"
                    + new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date()) + ".log");
            startActivityForResult(i, REQ_SAVE);
        } catch (Throwable t) {
            Toast.makeText(this, T("打不开保存界面：", "Cannot open the save dialog: ")
                    + t.getClass().getSimpleName(), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_SAVE || resultCode != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;
        writeLogTo(uri);
    }

    private void writeLogTo(Uri uri) {
        FileInputStream in = null;
        OutputStream out = null;
        try {
            File f = LogFile.file(this);
            in = new FileInputStream(f);
            out = getContentResolver().openOutputStream(uri, "wt");
            if (out == null) throw new java.io.IOException("no stream");
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            out.flush();
            Toast.makeText(this, T("日志已保存。", "Log saved."), Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, T("保存失败：", "Save failed: ") + t.getClass().getSimpleName(),
                    Toast.LENGTH_SHORT).show();
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) { }
            try { if (out != null) out.close(); } catch (Throwable ignored) { }
        }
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

    private int dp(int v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }
}
