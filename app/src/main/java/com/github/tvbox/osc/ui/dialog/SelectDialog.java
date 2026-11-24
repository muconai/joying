package com.github.tvbox.osc.ui.dialog;

import android.content.Context;
import android.os.Bundle;
import android.view.ViewTreeObserver;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;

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
    }

    /** 多选/需要二次确认的场景：底部显示「确认」按钮，点它才应用并关闭 */
    public void setConfirmMode(final OnConfirmListener listener) {
        android.widget.TextView btn = findViewById(R.id.tvConfirm);
        if (btn == null) return;
        btn.setVisibility(android.view.View.VISIBLE);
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
        if (select<10){
            tvRecyclerView.setSelection(select);
        }
        TvRecyclerView finalTvRecyclerView = tvRecyclerView;
        tvRecyclerView.post(new Runnable() {
            @Override
            public void run() {//不清楚会不会存在什么问题
                if (selectIdx >= 10) {
                    finalTvRecyclerView.smoothScrollToPosition(selectIdx);
                    finalTvRecyclerView.setSelectionWithSmooth(selectIdx);
                }
            }
        });
    }
}
