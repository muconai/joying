package com.github.tvbox.osc.ui.dialog;

import android.app.Activity;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;

import com.github.tvbox.osc.R;
import com.github.tvbox.osc.bean.SourceBean;
import com.github.tvbox.osc.ui.adapter.CheckboxSearchAdapter;
import com.github.tvbox.osc.util.FastClickCheckUtil;
import com.owen.tvrecyclerview.widget.TvRecyclerView;
import com.owen.tvrecyclerview.widget.V7GridLayoutManager;

import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;

import me.jessyan.autosize.utils.AutoSizeUtils;

public class SearchCheckboxDialog extends BaseDialog{

    private TvRecyclerView mGridView;
    private CheckboxSearchAdapter checkboxSearchAdapter;
    private final List<SourceBean> mSourceList;
    LinearLayout checkAll;
    LinearLayout clearAll;

    public HashMap<String, String> mCheckSourcees;

    public SearchCheckboxDialog(@NonNull @NotNull Context context, List<SourceBean> sourceList, HashMap<String, String> checkedSources) {
        super(context);
        if (context instanceof Activity) {
            setOwnerActivity((Activity) context);
        }
        setCanceledOnTouchOutside(false);
        setCancelable(true);
        mSourceList = sourceList;
        mCheckSourcees = checkedSources;
        setContentView(R.layout.dialog_checkbox_search);
        initView(context);
    }

    protected void initView(Context context) {
        mGridView = findViewById(R.id.mGridView);
        checkAll = findViewById(R.id.checkAll);
        clearAll = findViewById(R.id.clearAll);
        checkboxSearchAdapter = new CheckboxSearchAdapter(new DiffUtil.ItemCallback<SourceBean>() {
            @Override
            public boolean areItemsTheSame(@NonNull SourceBean oldItem, @NonNull SourceBean newItem) {
                return oldItem.getKey().equals(newItem.getKey());
            }

            @Override
            public boolean areContentsTheSame(@NonNull SourceBean oldItem, @NonNull SourceBean newItem) {
                return oldItem.getName().equals(newItem.getName());
            }
        });
        mGridView.setHasFixedSize(true);
        
        // Multi Column Selection
        int size = mSourceList.size();
        int spanCount = (int) Math.floor(size / 10);
        if (spanCount <= 1) spanCount = 2;
        if (spanCount >= 3) spanCount = 3;
        float swdp = getContext().getResources().getDisplayMetrics().widthPixels
                / getContext().getResources().getDisplayMetrics().density;
        if (swdp < 360f) spanCount = 2;
        mGridView.setLayoutManager(new V7GridLayoutManager(getContext(), spanCount));

        mGridView.setAdapter(checkboxSearchAdapter);
        checkboxSearchAdapter.setData(mSourceList, mCheckSourcees);
        int pos = 0;
        if (mSourceList != null && mCheckSourcees != null) {
            for(int i=0; i<mSourceList.size(); i++) {
                String key = mSourceList.get(i).getKey();
                if (mCheckSourcees.containsKey(key)) {
                    pos = i;
                    break;
                }
            }
        }
        final int scrollPosition = pos;
        mGridView.post(new Runnable() {
            @Override
            public void run() {
                mGridView.smoothScrollToPosition(scrollPosition);
            }
        });
        checkAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                FastClickCheckUtil.check(view);                
                for (SourceBean sourceBean : mSourceList) {
                	if (!mCheckSourcees.containsKey(sourceBean.getKey())) {
                        mCheckSourcees.put(sourceBean.getKey(), "1");
                    }
                }
                checkboxSearchAdapter.setData(mSourceList, mCheckSourcees);
            }
        });
        clearAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                FastClickCheckUtil.check(view);
                if (mCheckSourcees.size() <= 0) {
                    return;
                }
                for(SourceBean sourceBean : mSourceList) {
                    if (mCheckSourcees.containsKey(sourceBean.getKey())) {
                        mCheckSourcees.remove(sourceBean.getKey());
                    }
                }
                checkboxSearchAdapter.setData(mSourceList, mCheckSourcees);
            }
        });

        final android.widget.TextView tvCount = findViewById(R.id.tvSelectedCount);
        View close = findViewById(R.id.jyPickClose);
        if (close != null) close.setOnClickListener(v -> cancelPick());
        View cancel = findViewById(R.id.jyPickCancel);
        if (cancel != null) cancel.setOnClickListener(v -> cancelPick());
        View confirm = findViewById(R.id.jyPickConfirm);
        if (confirm != null) confirm.setOnClickListener(v -> {
            listenerConfirmed();
            dismiss();
        });
        if (tvCount != null) tvCount.setText("已选 " + (mCheckSourcees == null ? 0 : mCheckSourcees.size()) + " 个源");
    }

    private HashMap<String, String> backup;

    private void cancelPick() {
        if (listener != null && backup != null) listener.onConfirm(backup);
        dismiss();
    }

    private void listenerConfirmed() {
        if (listener != null) listener.onConfirm(mCheckSourcees);
    }

    public void setOnListener(OnListener listener) {
        this.listener = listener;
        this.backup = mCheckSourcees == null ? null : new HashMap<>(mCheckSourcees);
    }

    OnListener listener = null;

    public interface OnListener {
        void onConfirm(HashMap<String, String> checked);
    }

    @Override
    public void show() {
        super.show();
        try {
            android.view.Window w = getWindow();
            if (w != null) {
                android.util.DisplayMetrics dm = getContext().getResources().getDisplayMetrics();
                int sw = dm.widthPixels - AutoSizeUtils.dp2px(getContext(), 24);
                int sh = (int) (dm.heightPixels * 0.80f);
                w.setLayout(sw, sh);
            }
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }
}
