package com.github.tvbox.osc.ui.dialog;

import android.content.Context;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.github.tvbox.osc.R;
import com.github.tvbox.osc.ui.adapter.SelectDialogAdapter;
import com.owen.tvrecyclerview.widget.TvRecyclerView;

import org.jetbrains.annotations.NotNull;

import java.util.List;

public class SelectDialog<T> extends BaseDialog {

    public interface OnConfirmListener {
        /** 用户点了「确认」：此时才把临时选择真正应用 */
        void onConfirm();
    }

    private boolean muteCheck = false;

    public SelectDialog(@NonNull @NotNull Context context) {
        super(context);
        setContentView(R.layout.dialog_select);
    }

    public SelectDialog(@NonNull @NotNull Context context, int resId) {
        super(context);
        setContentView(resId);
    }

    public void setItemCheckDisplay(boolean shouldShowCheck) {
        muteCheck = !shouldShowCheck;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // 聚映 0.1.70：右上角关闭
        View close = findViewById(R.id.jySelectClose);
        if (close != null) close.setOnClickListener(v -> dismiss());
        // 聚映 0.1.72：手机端把弹窗拉到「屏宽 - 48dp」，避免固定宽度的底部按钮溢出被裁
        if (!com.github.tvbox.osc.util.ScreenUtils.isTv(getContext())) {
            try {
                Window w = getWindow();
                if (w != null) {
                    DisplayMetrics dm = getContext().getResources().getDisplayMetrics();
                    int wpx = dm.widthPixels - (int) (48 * dm.density);
                    w.setLayout(wpx, WindowManager.LayoutParams.WRAP_CONTENT);
                }
            } catch (Throwable th) {
                th.printStackTrace();
            }
        }
    }

    /** 多选/需要二次确认的场景：底部显示「确认」按钮，点它才应用并关闭 */
    public void setConfirmMode(final OnConfirmListener listener) {
        android.widget.TextView btn = findViewById(R.id.tvConfirm);
        if (btn == null) return;
        android.view.View footer = findViewById(R.id.jySelectFooter);
        if (footer != null) footer.setVisibility(android.view.View.VISIBLE);
        android.view.View cancel = findViewById(R.id.tvCancel);
        if (cancel != null) cancel.setOnClickListener(new android.view.View.OnClickListener() {
            @Override
            public void onClick(android.view.View v) {
                dismiss();
            }
        });
        btn.setOnClickListener(new android.view.View.OnClickListener() {
            @Override
            public void onClick(android.view.View v) {
                try {
                    if (listener != null) listener.onConfirm();
                } catch (Throwable th) {
                    th.printStackTrace();
                }
                dismiss();
            }
        });
    }

    public void setTip(String tip) {
        ((TextView) findViewById(R.id.title)).setText(tip);
    }

    public void setAdapter(TvRecyclerView tvRecyclerView, SelectDialogAdapter.SelectDialogInterface<T> sourceBeanSelectDialogInterface, DiffUtil.ItemCallback<T> sourceBeanItemCallback, List<T> data, int select) {
        if (select >= data.size() || select < 0) select = 0;//if source update, data item count maybe smaller than before
        final int selectIdx = select;
        SelectDialogAdapter<T> adapter = new SelectDialogAdapter<>(sourceBeanSelectDialogInterface, sourceBeanItemCallback, muteCheck);
        adapter.setData(data, select);
        if(tvRecyclerView == null){
            tvRecyclerView = findViewById(R.id.list);
        }
        tvRecyclerView.setAdapter(adapter);
        tvRecyclerView.setSelectedPosition(select);
        TvRecyclerView finalTvRecyclerView = tvRecyclerView;
        // 聚映 0.1.70：已选中项自动滚到可视区并尽量居中（两列时按行滚）
        tvRecyclerView.post(new Runnable() {
            @Override
            public void run() {
                try {
                    finalTvRecyclerView.scrollToPosition(selectIdx);
                } catch (Throwable th) {
                    th.printStackTrace();
                }
                finalTvRecyclerView.post(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            RecyclerView.LayoutManager lm = finalTvRecyclerView.getLayoutManager();
                            if (lm == null) return;
                            View child = lm.findViewByPosition(selectIdx);
                            if (child == null || child.getHeight() <= 0) return;
                            int dy = (finalTvRecyclerView.getHeight() - child.getHeight()) / 2 - child.getTop();
                            if (dy != 0) finalTvRecyclerView.smoothScrollBy(0, dy);
                            finalTvRecyclerView.setSelectedPosition(selectIdx);
                        } catch (Throwable th) {
                            th.printStackTrace();
                        }
                    }
                });
            }
        });
    }
}
