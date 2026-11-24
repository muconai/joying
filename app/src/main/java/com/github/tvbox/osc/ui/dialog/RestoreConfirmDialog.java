package com.github.tvbox.osc.ui.dialog;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.github.tvbox.osc.R;

import org.json.JSONObject;
import org.jetbrains.annotations.NotNull;

import java.io.File;

/**
 * 聚映：恢复配置确认弹窗
 */
public class RestoreConfirmDialog extends BaseDialog {

    public interface OnConfirm {
        void onConfirm(File zip);
    }

    private final File zip;

    public RestoreConfirmDialog(@NonNull @NotNull Context context, File zip, JSONObject meta, OnConfirm cb) {
        super(context);
        this.zip = zip;
        setContentView(R.layout.dialog_jy_restore);
        setCanceledOnTouchOutside(true);

        TextView title = findViewById(R.id.tvDlgTitle);
        TextView sub = findViewById(R.id.tvDlgSub);
        LinearLayout items = findViewById(R.id.llDlgItems);

        title.setText("恢复这份配置？");
        String nick = meta.optString("nick", "本地用户");
        sub.setText(meta.optString("version", "") + " · " + meta.optInt("cfgCount", 0) + " 项设置");

        addItem(items, "昵称「" + nick + "」与头像");
        addItem(items, "收藏 " + meta.optInt("fav", 0) + " 条 · 历史 " + meta.optInt("his", 0) + " 条");
        addItem(items, "订阅源 " + meta.optInt("src", 0) + " 个站点 · 配置地址");
        addItem(items, "首页、播放器与系统设置共 " + meta.optInt("cfgCount", 0) + " 项");

        findViewById(R.id.btnDlgCancel).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
            }
        });
        findViewById(R.id.btnDlgOk).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
                if (cb != null) cb.onConfirm(RestoreConfirmDialog.this.zip);
            }
        });
    }

    private void addItem(LinearLayout parent, String text) {
        TextView tv = new TextView(parent.getContext());
        tv.setText("· " + text);
        tv.setTextSize(12);
        tv.setTextColor(parent.getContext().getResources().getColor(R.color.jy_text));
        tv.setPadding(0, dp(3), 0, dp(3));
        parent.addView(tv);
    }

    private int dp(int v) {
        return (int) (v * getContext().getResources().getDisplayMetrics().density);
    }
}
