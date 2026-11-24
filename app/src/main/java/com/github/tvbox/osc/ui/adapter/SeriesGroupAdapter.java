package com.github.tvbox.osc.ui.adapter;

import android.view.View;
import android.widget.TextView;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.chad.library.adapter.base.BaseViewHolder;
import com.github.tvbox.osc.R;
import com.github.tvbox.osc.bean.VodSeriesGroup;

import java.util.ArrayList;

public class SeriesGroupAdapter extends BaseQuickAdapter<VodSeriesGroup, BaseViewHolder> {
    private boolean jyStyle = false;

    public SeriesGroupAdapter() {
        super(R.layout.item_series_flag, new ArrayList<>());
    }

    public SeriesGroupAdapter(boolean jyStyle) {
        super(jyStyle ? R.layout.item_series_flag_jy : R.layout.item_series_flag, new ArrayList<>());
        this.jyStyle = jyStyle;
    }

    @Override
    protected void convert(BaseViewHolder helper, VodSeriesGroup item) {
        TextView tvSeries = helper.getView(R.id.tvSeriesFlag);
        View select = helper.getView(R.id.tvSeriesFlagSelect);
        if (item.selected) {
            select.setVisibility(View.VISIBLE);
        } else {
            select.setVisibility(View.GONE);
        }
        if (jyStyle) {
            tvSeries.setBackgroundResource(item.selected ? R.drawable.jy_chip_on : R.drawable.jy_chip_off);
            tvSeries.setTextColor(item.selected ? 0xFFFF5A2C : 0xFF6B5748);
            tvSeries.setTypeface(null, item.selected ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        }
        tvSeries.setText(item.name);
    }

}