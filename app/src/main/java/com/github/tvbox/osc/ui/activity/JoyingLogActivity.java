package com.github.tvbox.osc.ui.activity;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.TextView;
import android.widget.Toast;

import com.github.tvbox.osc.R;
import com.github.tvbox.osc.base.BaseActivity;
import com.github.tvbox.osc.util.JoyingLog;

import java.io.File;
import java.util.Locale;

/**
 * 聚映：运行日志页（调试期用，正式版走 JoyingLog.setEnabled(false) 关闭）
 */
public class JoyingLogActivity extends BaseActivity {

    private TextView logText;
    private TextView logSize;
    private TextView logDiag;
    private String versionName = "";

    @Override
    protected int getLayoutResID() {
        return R.layout.activity_joying_log;
    }

    @Override
    protected void init() {
        logText = findViewById(R.id.jyLogText);
        logSize = findViewById(R.id.jyLogSize);
        logDiag = findViewById(R.id.jyLogDiag);
        findViewById(R.id.jyLogBack).setOnClickListener(v -> finish());
        findViewById(R.id.jyLogCopy).setOnClickListener(v -> copyAll());
        findViewById(R.id.jyLogShare).setOnClickListener(v -> shareFile());
        findViewById(R.id.jyLogShareTop).setOnClickListener(v -> shareFile());
        findViewById(R.id.jyLogClear).setOnClickListener(v -> {
            JoyingLog.clear(this);
            refresh();
            Toast.makeText(this, "运行记录已清除，继续记录中", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.jyLogRefresh).setOnClickListener(v -> {
            JoyingLog.log("诊断", "手动刷新日志页");
            refresh();
            Toast.makeText(this, "已刷新", Toast.LENGTH_SHORT).show();
        });
        try {
            versionName = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable ignored) {
        }
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        JoyingLog.log("诊断", "进入运行日志页");
        refresh();
    }

    private void refresh() {
        try {
            logDiag.setText(JoyingLog.diagnostics(this, versionName));
            String text = JoyingLog.read(this);
            logText.setText(text);
            long size = JoyingLog.size(this);
            logSize.setText(String.format(Locale.US, "共 %d 行 · 文件 %.1f KB · 长按可选可复制",
                    text.split("\n").length, size / 1024.0));
        } catch (Throwable th) {
            th.printStackTrace();
            logText.setText("读取日志失败：" + th);
        }
    }

    private void copyAll() {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            String text = JoyingLog.diagnostics(this, versionName) + "\n\n" + JoyingLog.read(this);
            cm.setPrimaryClip(ClipData.newPlainText("joying_log", text));
            Toast.makeText(this, "日志已复制到剪贴板", Toast.LENGTH_SHORT).show();
        } catch (Throwable th) {
            Toast.makeText(this, "复制失败：" + th, Toast.LENGTH_SHORT).show();
        }
    }

    private void shareFile() {
        try {
            File f = JoyingLog.getFile(this);
            Intent it = new Intent(Intent.ACTION_SEND);
            it.setType("text/plain");
            if (f != null && f.exists() && f.length() > 0) {
                Uri uri = androidx.core.content.FileProvider.getUriForFile(this,
                        getPackageName() + ".fileprovider", f);
                it.putExtra(Intent.EXTRA_STREAM, uri);
                it.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            }
            it.putExtra(Intent.EXTRA_SUBJECT, "聚映运行日志");
            it.putExtra(Intent.EXTRA_TEXT, JoyingLog.diagnostics(this, versionName) + "\n\n" + JoyingLog.read(this));
            startActivity(Intent.createChooser(it, "分享运行日志"));
        } catch (Throwable th) {
            th.printStackTrace();
            Toast.makeText(this, "分享失败：" + th, Toast.LENGTH_SHORT).show();
        }
    }
}
