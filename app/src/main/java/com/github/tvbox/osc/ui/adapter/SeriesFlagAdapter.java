package com.github.tvbox.osc.ui.adapter;

import android.view.View;
import android.widget.TextView;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.chad.library.adapter.base.BaseViewHolder;
import com.github.tvbox.osc.R;
import com.github.tvbox.osc.bean.VodInfo;

import java.util.ArrayList;

/**
 * @author pj567
 * @date :2020/12/22
 * @description:
 */
public class SeriesFlagAdapter extends BaseQuickAdapter<VodInfo.VodSeriesFlag, BaseViewHolder> {
    private boolean jyStyle = false;

    public interface OnFlagClickListener {
        void onFlagClick(android.view.View v, int position);
    }

    private OnFlagClickListener mFlagClickListener;

    public void setOnFlagClickListener(OnFlagClickListener l) {
        mFlagClickListener = l;
    }

    public SeriesFlagAdapter() {
        super(R.layout.item_series_flag, new ArrayList<>());
    }

    public SeriesFlagAdapter(boolean jyStyle) {
        super(jyStyle ? R.layout.item_series_flag_jy : R.layout.item_series_flag, new ArrayList<>());
        this.jyStyle = jyStyle;
    }

    @Override
    protected void convert(BaseViewHolder helper, VodInfo.VodSeriesFlag item) {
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
        if (jyStyle && mFlagClickListener != null) {
            tvSeries.setClickable(true);
            tvSeries.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    int pos = helper.getAdapterPosition();
                    if (pos >= 0) mFlagClickListener.onFlagClick(v, pos);
                }
            });
        }
        helper.setText(R.id.tvSeriesFlag, item.name);
    }
}