package com.github.tvbox.osc.ui.adapter;

import android.graphics.Color;
import android.graphics.Typeface;
import android.view.View;
import android.widget.TextView;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.chad.library.adapter.base.BaseViewHolder;
import com.github.tvbox.osc.R;
import com.github.tvbox.osc.base.BaseActivity;
import com.github.tvbox.osc.bean.VodInfo;

import java.util.ArrayList;

/**
 * @author pj567
 * @date :2020/12/22
 * @description:
 */
public class SeriesAdapter extends BaseQuickAdapter<VodInfo.VodSeries, BaseViewHolder> {
    private boolean jyStyle = false;

    public SeriesAdapter() {
        super(R.layout.item_series, new ArrayList<>());
    }

    public SeriesAdapter(boolean jyStyle) {
        super(jyStyle ? R.layout.item_series_jy : R.layout.item_series, new ArrayList<>());
        this.jyStyle = jyStyle;
    }

    @Override
    protected void convert(BaseViewHolder helper, VodInfo.VodSeries item) {
        TextView tvSeries = helper.getView(R.id.tvSeries);
        if (jyStyle) {
            String label = item.name == null ? "" : item.name;
            int pos = helper.getLayoutPosition();
            if (label.length() > 7) {
                label = "第" + (pos + 1) + "集";
            }
            helper.setText(R.id.tvSeries, label);
            View cell = helper.getView(R.id.jySeriesCell);
            View playing = helper.getView(R.id.tvSeriesPlaying);
            cell.setBackgroundResource(item.selected ? R.drawable.jy_ep_on : R.drawable.jy_ep_off);
            tvSeries.setTextColor(item.selected ? 0xFFFF5A2C : 0xFF2E2119);
            tvSeries.setTypeface(null, item.selected ? Typeface.BOLD : Typeface.NORMAL);
            if (playing != null) {
                playing.setVisibility(item.selected ? View.VISIBLE : View.GONE);
            }
            return;
        }
        if (item.selected) {
            // takagen99: Added Theme Color
//            tvSeries.setTextColor(mContext.getResources().getColor(R.color.color_theme));
            tvSeries.setTextColor(((BaseActivity) mContext).getThemeColor());
        } else {
            tvSeries.setTextColor(Color.WHITE);
        }
        helper.setText(R.id.tvSeries, item.name);
    }
}