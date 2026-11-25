package com.github.tvbox.osc.ui.dialog;

import android.content.Context;
import android.util.DisplayMetrics;
import android.view.Window;
import android.view.WindowManager;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.github.tvbox.osc.R;

/**
 * 聚映：手机版确认弹窗（固定宽度，避免被内容压窄）
 */
public class JyConfirmDialog extends BaseDialog {

    public interface OnConfirm {
        void onConfirm();
    }

    public JyConfirmDialog(@NonNull Context context, String title, String msg, String yesText, OnConfirm onConfirm) {
        super(context);
        setContentView(R.layout.dialog_jy_confirm);
        setCanceledOnTouchOutside(true);
        TextView tvTitle = findViewById(R.id.jyConfirmTitle);
        TextView tvMsg = findViewById(R.id.jyConfirmMsg);
        TextView tvYes = findViewById(R.id.jyConfirmYes);
        tvTitle.setText(title == null ? "确认" : title);
        if (msg == null || msg.isEmpty()) {
            tvMsg.setVisibility(android.view.View.GONE);
        } else {
            tvMsg.setText(msg);
        }
        if (yesText != null) tvYes.setText(yesText);
        tvYes.setOnClickListener(v -> {
            dismiss();
            if (onConfirm != null) onConfirm.onConfirm();
        });
        findViewById(R.id.jyConfirmNo).setOnClickListener(v -> dismiss());
    }

    @Override
    public void show() {
        super.show();
        Window window = getWindow();
        if (window != null) {
            DisplayMetrics dm = getContext().getResources().getDisplayMetrics();
            int side = (int) (28 * dm.density + 0.5f);
            window.setLayout(dm.widthPixels - side * 2, WindowManager.LayoutParams.WRAP_CONTENT);
        }
    }
}
