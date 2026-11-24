package com.github.tvbox.osc.ui.dialog;

import android.app.Dialog;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.github.tvbox.osc.R;

/**
 * 聚映：搜索范围选择（全局 / 默认源 / 自定义站点），替代原本的右上角「白点」入口
 */
public class JySearchScopeDialog extends Dialog {

    public static final int SCOPE_ALL = 0;
    public static final int SCOPE_HOME = 1;
    public static final int SCOPE_CUSTOM = 2;

    public interface OnListener {
        void onPick(int scope);
    }

    private ImageView checkAll, checkHome, checkCustom;
    private TextView homeTitle, customSub, allSub;
    private OnListener listener;

    public JySearchScopeDialog(@NonNull Context context) {
        super(context, R.style.CustomDialogStyleDim);
        setContentView(R.layout.dialog_search_scope);
        checkAll = findViewById(R.id.jyScopeAllCheck);
        checkHome = findViewById(R.id.jyScopeHomeCheck);
        checkCustom = findViewById(R.id.jyScopeCustomCheck);
        homeTitle = findViewById(R.id.jyScopeHomeTitle);
        customSub = findViewById(R.id.jyScopeCustomSub);
        allSub = findViewById(R.id.jyScopeAllSub);

        findViewById(R.id.jyScopeAll).setOnClickListener(v -> pick(SCOPE_ALL));
        findViewById(R.id.jyScopeHome).setOnClickListener(v -> pick(SCOPE_HOME));
        findViewById(R.id.jyScopeCustom).setOnClickListener(v -> pick(SCOPE_CUSTOM));
        findViewById(R.id.jyScopeCancel).setOnClickListener(v -> dismiss());
    }

    public void setOnPickListener(OnListener l) {
        this.listener = l;
    }

    public void setScopeData(int currentScope, String homeName, int sourceCount, int customCount) {
        if (homeName != null && !homeName.isEmpty()) {
            homeTitle.setText("默认源：" + homeName);
        }
        allSub.setText("所有可用站点一起搜，共 " + sourceCount + " 个源");
        if (customCount > 0) {
            customSub.setText("已勾选 " + customCount + " 个站点");
        }
        checkAll.setVisibility(currentScope == SCOPE_ALL ? View.VISIBLE : View.INVISIBLE);
        checkHome.setVisibility(currentScope == SCOPE_HOME ? View.VISIBLE : View.INVISIBLE);
        checkCustom.setVisibility(currentScope == SCOPE_CUSTOM ? View.VISIBLE : View.INVISIBLE);
    }

    private void pick(int scope) {
        dismiss();
        if (listener != null) listener.onPick(scope);
    }

    @Override
    public void show() {
        super.show();
        try {
            Window w = getWindow();
            if (w == null) return;
            w.setBackgroundDrawableResource(android.R.color.transparent);
            WindowManager.LayoutParams lp = w.getAttributes();
            int screenW = getContext().getResources().getDisplayMetrics().widthPixels;
            lp.width = screenW - dp(32);
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.BOTTOM;
            lp.dimAmount = 0.28f;
            w.setAttributes(lp);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    private int dp(float v) {
        return (int) (v * getContext().getResources().getDisplayMetrics().density + 0.5f);
    }
}
