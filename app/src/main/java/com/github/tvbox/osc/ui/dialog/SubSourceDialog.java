package com.github.tvbox.osc.ui.dialog;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.util.DisplayMetrics;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.github.tvbox.osc.R;
import com.github.tvbox.osc.bean.SubSource;

/**
 * 聚映：添加 / 编辑订阅源（名称选填，点播源必填，另有直播源 / EPG / socks 代理）
 */
public class SubSourceDialog extends BaseDialog {

    public interface OnSave {
        void onSave(SubSource source, boolean isNew);
    }

    private final OnSave onSave;
    private final SubSource editing;
    private final boolean isNew;

    public SubSourceDialog(@NonNull Context context, SubSource editing, OnSave onSave) {
        super(context);
        this.editing = editing;
        this.isNew = editing == null;
        this.onSave = onSave;
        setContentView(R.layout.dialog_sub_source);
        setCanceledOnTouchOutside(true);

        TextView tvTitle = findViewById(R.id.tvDlgTitle);
        tvTitle.setText(isNew ? "添加订阅源" : "编辑订阅源");

        EditText etName = findViewById(R.id.etSubName);
        EditText etApi = findViewById(R.id.etSubApi);
        EditText etLive = findViewById(R.id.etSubLive);
        EditText etEpg = findViewById(R.id.etSubEpg);
        EditText etProxy = findViewById(R.id.etSubProxy);
        if (!isNew) {
            etName.setText(editing.name);
            etApi.setText(editing.api);
            etLive.setText(editing.live);
            etEpg.setText(editing.epg);
            etProxy.setText(editing.proxy);
        }

        findViewById(R.id.ivDlgClose).setOnClickListener(v -> dismiss());
        findViewById(R.id.tvDlgCancel).setOnClickListener(v -> dismiss());
        findViewById(R.id.ivSubPaste).setOnClickListener(v -> {
            try {
                ClipboardManager cm = (ClipboardManager) getContext().getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null && cm.hasPrimaryClip()) {
                    ClipData clip = cm.getPrimaryClip();
                    if (clip != null && clip.getItemCount() > 0) {
                        CharSequence text = clip.getItemAt(0).coerceToText(getContext());
                        if (text != null && text.length() > 0) {
                            etApi.setText(text.toString().trim());
                            etApi.setSelection(etApi.getText().length());
                            return;
                        }
                    }
                }
                Toast.makeText(getContext(), "剪贴板没有可用内容", Toast.LENGTH_SHORT).show();
            } catch (Throwable th) {
                Toast.makeText(getContext(), "读取剪贴板失败", Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.tvDlgOk).setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            String api = etApi.getText().toString().trim();
            String live = etLive.getText().toString().trim();
            String epg = etEpg.getText().toString().trim();
            String proxy = etProxy.getText().toString().trim();
            if (api.isEmpty()) {
                Toast.makeText(getContext(), "点播源地址不能为空", Toast.LENGTH_SHORT).show();
                return;
            }
            if (api.startsWith("file://")) {
                api = api.replace("file://", "clan://localhost/");
            } else if (api.startsWith("./")) {
                api = api.replace("./", "clan://localhost/");
            }
            SubSource target = isNew ? new SubSource() : editing;
            target.name = name;
            target.api = api;
            target.live = live;
            target.epg = epg;
            target.proxy = proxy;
            if (onSave != null) onSave.onSave(target, isNew);
            dismiss();
        });
    }

    @Override
    public void show() {
        super.show();
        Window window = getWindow();
        if (window != null) {
            DisplayMetrics dm = getContext().getResources().getDisplayMetrics();
            int side = (int) (18 * dm.density + 0.5f);
            int width = dm.widthPixels - side * 2;
            window.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT);
        }
    }
}
