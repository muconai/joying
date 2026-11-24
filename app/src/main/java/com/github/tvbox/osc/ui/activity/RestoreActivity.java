package com.github.tvbox.osc.ui.activity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.github.tvbox.osc.R;
import com.github.tvbox.osc.base.BaseActivity;
import com.github.tvbox.osc.ui.dialog.RestoreConfirmDialog;
import com.github.tvbox.osc.util.BackupManager;
import com.github.tvbox.osc.util.FastClickCheckUtil;

import org.json.JSONObject;

import java.io.File;

/**
 * 聚映：恢复配置
 *
 * 这一页只做「恢复」：本机最新那一份 + 从文件（zip）恢复。
 * 保存相关的入口统一放在「编辑资料」页，避免两处重复。
 */
public class RestoreActivity extends BaseActivity implements View.OnClickListener {

    private static final int REQ_IMPORT = 2202;

    private LinearLayout listContainer;
    private TextView tvEmpty;

    @Override
    protected int getLayoutResID() {
        return R.layout.activity_restore;
    }

    @Override
    protected void init() {
        listContainer = findViewById(R.id.llBackupList);
        tvEmpty = findViewById(R.id.tvBackupEmpty);
        findViewById(R.id.llRestoreBack).setOnClickListener(this);
        findViewById(R.id.tvImportFile).setOnClickListener(this);
        render();
    }

    private void render() {
        listContainer.removeAllViews();
        File one = BackupManager.one(this);
        tvEmpty.setVisibility(one == null ? View.VISIBLE : View.GONE);
        if (one != null) addRow(one);
    }

    private void addRow(final File f) {
        View row = getLayoutInflater().inflate(R.layout.item_jy_backup, listContainer, false);
        TextView title = row.findViewById(R.id.tvBackupTitle);
        TextView sub = row.findViewById(R.id.tvBackupSub);
        TextView action = row.findViewById(R.id.tvBackupAction);
        JSONObject meta = BackupManager.readMeta(f);

        long time = meta.optLong("time", f.lastModified());
        title.setText(BackupManager.stamp(time, "MM月dd日 HH:mm"));
        sub.setText(BackupManager.sizeText(f)
                + " · 收藏 " + meta.optInt("fav", 0)
                + " · 历史 " + meta.optInt("his", 0)
                + " · 订阅源 " + meta.optInt("src", 0)
                + " · 设置 " + meta.optInt("cfgCount", 0) + " 项");
        action.setText("恢复");

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                FastClickCheckUtil.check(v);
                RestoreConfirmDialog dialog = new RestoreConfirmDialog(mContext, f, BackupManager.readMeta(f), new RestoreConfirmDialog.OnConfirm() {
                    @Override
                    public void onConfirm(File zip) {
                        doRestore(zip);
                    }
                });
                dialog.show();
            }
        });

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        listContainer.addView(row, lp);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private void pickImportFile() {
        try {
            Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            it.addCategory(Intent.CATEGORY_OPENABLE);
            it.setType("*/*");
            it.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/zip", "application/x-zip-compressed", "application/octet-stream"});
            startActivityForResult(it, REQ_IMPORT);
        } catch (Throwable th) {
            Toast.makeText(this, "无法打开文件选择器", Toast.LENGTH_SHORT).show();
        }
    }

    private void doRestore(final File zip) {
        Toast.makeText(this, "正在恢复配置…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final boolean ok = BackupManager.restore(mContext, zip);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (ok) {
                            try {
                                com.github.tvbox.osc.util.JoyingLog.log("配置", "恢复完成 " + zip.getName());
                            } catch (Throwable ignored) {
                            }
                            Toast.makeText(mContext, "已恢复，正在重启", Toast.LENGTH_LONG).show();
                            new android.os.Handler().postDelayed(new Runnable() {
                                @Override
                                public void run() {
                                    BackupManager.restart(mContext);
                                }
                            }, 1800);
                        } else {
                            Toast.makeText(mContext, "恢复失败，当前数据未变动", Toast.LENGTH_LONG).show();
                            render();
                        }
                    }
                });
            }
        }).start();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_IMPORT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            final File zip = BackupManager.importFromUri(this, data.getData());
            if (zip == null) {
                Toast.makeText(this, "读取文件失败，请换个位置再试", Toast.LENGTH_SHORT).show();
                return;
            }
            JSONObject meta = BackupManager.readMeta(zip);
            if (meta.length() == 0) {
                Toast.makeText(this, "这不是聚映的配置包", Toast.LENGTH_SHORT).show();
                return;
            }
            RestoreConfirmDialog dialog = new RestoreConfirmDialog(this, zip, meta, new RestoreConfirmDialog.OnConfirm() {
                @Override
                public void onConfirm(File z) {
                    doRestore(z);
                }
            });
            dialog.show();
        }
    }

    @Override
    public void onClick(View v) {
        FastClickCheckUtil.check(v);
        int id = v.getId();
        if (id == R.id.llRestoreBack) {
            finish();
        } else if (id == R.id.tvImportFile) {
            pickImportFile();
        }
    }
}
