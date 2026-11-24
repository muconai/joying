package com.github.tvbox.osc.ui.activity;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.github.tvbox.osc.R;
import com.github.tvbox.osc.base.BaseActivity;
import com.github.tvbox.osc.util.AvatarUtil;
import com.github.tvbox.osc.util.BackupManager;
import com.github.tvbox.osc.util.FastClickCheckUtil;
import com.github.tvbox.osc.util.HawkConfig;
import com.orhanobut.hawk.Hawk;

import java.io.File;

/**
 * 聚映：编辑资料（本地用户）—— 头像、昵称、配置备份与恢复
 */
public class EditProfileActivity extends BaseActivity implements View.OnClickListener {

    private static final int REQ_PICK = 2101;
    private static final int REQ_EXPORT = 2103;

    private ImageView ivAvatar;
    private EditText etNick;
    private TextView tvLastBackup;
    private String pendingAvatarPath;

    @Override
    protected int getLayoutResID() {
        return R.layout.activity_edit_profile;
    }

    @Override
    protected void init() {
        try {
            com.github.tvbox.osc.util.JoyingLog.log("页面", "进入编辑资料");
        } catch (Throwable ignored) {
        }
        ivAvatar = findViewById(R.id.ivEditAvatar);
        etNick = findViewById(R.id.etNick);
        tvLastBackup = findViewById(R.id.tvLastBackup);

        findViewById(R.id.llEditBack).setOnClickListener(this);
        findViewById(R.id.flEditAvatar).setOnClickListener(this);
        findViewById(R.id.tvChangeAvatar).setOnClickListener(this);
        findViewById(R.id.ivNickClear).setOnClickListener(this);
        findViewById(R.id.tvSaveProfile).setOnClickListener(this);
        findViewById(R.id.llSaveConfig).setOnClickListener(this);
        findViewById(R.id.llExportConfig).setOnClickListener(this);
        findViewById(R.id.llRestoreConfig).setOnClickListener(this);

        etNick.setText(Hawk.get(HawkConfig.USER_NICK, "本地用户"));
        refreshAvatar();
        refreshLastBackup();
    }

    private void refreshAvatar() {
        Bitmap bm = AvatarUtil.loadCircle(this, 300);
        if (bm != null) ivAvatar.setImageBitmap(bm);
        else ivAvatar.setImageResource(R.drawable.jy_avatar_default);
    }

    private void refreshLastBackup() {
        long t = BackupManager.newestTime(this);
        if (t <= 0) {
            tvLastBackup.setText("还没有备份");
        } else {
            tvLastBackup.setText("上次保存 " + BackupManager.stamp(t, "MM-dd HH:mm"));
        }
    }

    private void pickImage() {
        try {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("image/*");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(Intent.createChooser(intent, "选择头像"), REQ_PICK);
        } catch (Throwable th) {
            Toast.makeText(mContext, "无法打开相册", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK && resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            Intent it = new Intent(this, CropAvatarActivity.class);
            it.setData(uri);
            startActivityForResult(it, CropAvatarActivity.REQ_CROP);
        } else if (requestCode == REQ_EXPORT && resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
            doExport(data.getData());
        } else if (requestCode == CropAvatarActivity.REQ_CROP && resultCode == Activity.RESULT_OK) {
            if (data != null && data.getStringExtra("path") != null) {
                pendingAvatarPath = data.getStringExtra("path");
            }
            refreshAvatar();
            Toast.makeText(this, "头像已更新", Toast.LENGTH_SHORT).show();
            notifyAvatarChanged();
        }
    }

    private void notifyAvatarChanged() {
        try {
            Intent it = new Intent("com.joying.AVATAR_CHANGED");
            it.setPackage(getPackageName());
            sendBroadcast(it);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onClick(View v) {
        FastClickCheckUtil.check(v);
        int id = v.getId();
        if (id == R.id.llEditBack) {
            finish();
        } else if (id == R.id.flEditAvatar || id == R.id.tvChangeAvatar) {
            pickImage();
        } else if (id == R.id.ivNickClear) {
            etNick.setText("");
        } else if (id == R.id.tvSaveProfile) {
            saveProfile();
        } else if (id == R.id.llSaveConfig) {
            doBackup();
        } else if (id == R.id.llExportConfig) {
            exportToFile();
        } else if (id == R.id.llRestoreConfig) {
            startActivity(new Intent(this, RestoreActivity.class));
        }
    }

    private void saveProfile() {
        String nick = etNick.getText() == null ? "" : etNick.getText().toString().trim();
        if (TextUtils.isEmpty(nick)) nick = "本地用户";
        Hawk.put(HawkConfig.USER_NICK, nick);
        notifyAvatarChanged();
        Toast.makeText(this, "资料已保存", Toast.LENGTH_SHORT).show();
        finish();
    }

    private void exportToFile() {
        Toast.makeText(this, "正在准备配置文件…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final File f = BackupManager.backupNow(mContext);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (f == null || !f.exists()) {
                            Toast.makeText(mContext, "生成配置失败，请重试", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        refreshLastBackup();
                        try {
                            Intent it = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                            it.addCategory(Intent.CATEGORY_OPENABLE);
                            it.setType("application/zip");
                            it.putExtra(Intent.EXTRA_TITLE, BackupManager.suggestName());
                            startActivityForResult(it, REQ_EXPORT);
                        } catch (Throwable th) {
                            Toast.makeText(mContext, "无法打开文件选择器", Toast.LENGTH_SHORT).show();
                        }
                    }
                });
            }
        }).start();
    }

    private void doExport(final android.net.Uri uri) {
        final File src = BackupManager.one(this);
        if (src == null) {
            Toast.makeText(this, "没有可导出的配置", Toast.LENGTH_SHORT).show();
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                boolean done;
                try {
                    BackupManager.exportTo(mContext, src, uri);
                    done = true;
                } catch (Throwable th) {
                    th.printStackTrace();
                    done = false;
                }
                final boolean ok = done;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(mContext, ok ? "配置已保存到文件" : "保存失败，请换个位置再试", Toast.LENGTH_SHORT).show();
                        if (ok) {
                            try {
                                com.github.tvbox.osc.util.JoyingLog.log("配置", "导出配置到文件");
                            } catch (Throwable ignored) {
                            }
                        }
                    }
                });
            }
        }).start();
    }

    private void doBackup() {
        Toast.makeText(this, "正在保存配置…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final File f = BackupManager.backupNow(mContext);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (f != null && f.exists()) {
                            refreshLastBackup();
                            Toast.makeText(mContext, "已保存配置 " + BackupManager.sizeText(f), Toast.LENGTH_SHORT).show();
                            try {
                                com.github.tvbox.osc.util.JoyingLog.log("配置", "保存成功 " + f.getName());
                            } catch (Throwable ignored) {
                            }
                        } else {
                            Toast.makeText(mContext, "保存失败，请重试", Toast.LENGTH_SHORT).show();
                        }
                    }
                });
            }
        }).start();
    }
}
