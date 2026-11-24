package com.github.tvbox.osc.ui.adapter;

import com.chad.library.adapter.base.BaseQuickAdapter;
import android.view.View;

import com.chad.library.adapter.base.BaseViewHolder;
import com.github.tvbox.osc.R;
import com.github.tvbox.osc.bean.MovieSort;

import java.util.ArrayList;

/**
 * @author pj567
 * @date :2020/12/21
 * @description:
 */
public class SortAdapter extends BaseQuickAdapter<MovieSort.SortData, BaseViewHolder> {
    public SortAdapter() {
        super(R.layout.item_home_sort, new ArrayList<>());
    }

    @Override
    protected void convert(BaseViewHolder helper, MovieSort.SortData item) {
        helper.setText(R.id.tvTitle, item.name);
        // 聚映：「我的」不作为首页分类胶囊展示（仍保留为最后一页）
        View itemView = helper.itemView;
        if (item != null && "my0".equals(item.id)) {
            itemView.setVisibility(View.GONE);
            android.view.ViewGroup.LayoutParams lp = itemView.getLayoutParams();
            if (lp != null) {
                lp.width = 0;
                itemView.setLayoutParams(lp);
            }
        } else {
            android.view.ViewGroup.LayoutParams lp = itemView.getLayoutParams();
            if (lp != null) {
                lp.width = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
                itemView.setLayoutParams(lp);
            }
            itemView.setVisibility(View.VISIBLE);
        }
    }
}