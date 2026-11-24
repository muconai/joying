package com.github.tvbox.osc.ui.activity;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.widget.SeekBar;
import android.widget.Toast;

import com.github.tvbox.osc.R;
import com.github.tvbox.osc.base.BaseActivity;
import com.github.tvbox.osc.ui.widget.AvatarCropView;
import com.github.tvbox.osc.util.AvatarUtil;

import java.io.InputStream;

/**
 * 聚映：头像裁剪页 —— 圆形取景，支持拖动 / 双指缩放 / 滑杆缩放
 */
public class CropAvatarActivity extends BaseActivity {

    public static final int REQ_CROP = 2102;

    private AvatarCropView cropView;

    @Override
    protected int getLayoutResID() {
        return R.layout.activity_crop_avatar;
    }

    @Override
    protected void init() {
        cropView = findViewById(R.id.cropView);
        SeekBar seek = findViewById(R.id.seekZoom);

        findViewById(R.id.tvCropCancel).setOnClickListener(v -> finish());
        findViewById(R.id.tvCropDone).setOnClickListener(v -> doCrop());
        findViewById(R.id.tvCropOk).setOnClickListener(v -> doCrop());

        Bitmap bm = decode(getIntent() == null ? null : getIntent().getData());
        if (bm == null) {
            Toast.makeText(this, "图片读取失败", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        cropView.setBitmap(bm);

        cropView.setOnZoomListener(p -> seek.setProgress((int) (p * 100)));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) cropView.setZoomProgress(progress / 100f);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
    }

    private void doCrop() {
        Bitmap out = cropView.crop(512);
        if (out == null) {
            Toast.makeText(this, "裁剪失败", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!AvatarUtil.saveBitmap(this, out)) {
            Toast.makeText(this, "头像保存失败", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent data = new Intent();
        data.putExtra("path", AvatarUtil.avatarFile(this).getAbsolutePath());
        setResult(RESULT_OK, data);
        finish();
    }

    private Bitmap decode(Uri uri) {
        if (uri == null) return null;
        try {
            InputStream is = getContentResolver().openInputStream(uri);
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(is, null, opts);
            if (is != null) is.close();
            int sample = 1;
            int max = Math.max(opts.outWidth, opts.outHeight);
            while (max / sample > 1600) sample *= 2;
            opts.inJustDecodeBounds = false;
            opts.inSampleSize = sample;
            is = getContentResolver().openInputStream(uri);
            Bitmap bm = BitmapFactory.decodeStream(is, null, opts);
            if (is != null) is.close();
            return bm;
        } catch (Throwable th) {
            th.printStackTrace();
            return null;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            com.github.tvbox.osc.util.JoyingLog.log("页面", "进入头像裁剪");
        } catch (Throwable ignored) {
        }
    }
}
