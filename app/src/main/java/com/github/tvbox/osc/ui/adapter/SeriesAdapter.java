package com.github.tvbox.osc.ui.adapter;

import android.graphics.Color;
import android.graphics.Typeface;
import android.widget.ImageView;
import android.view.View;
import android.widget.TextView;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.chad.library.adapter.base.BaseViewHolder;
import com.github.tvbox.osc.R;
import com.github.tvbox.osc.base.BaseActivity;
import com.github.tvbox.osc.bean.VodInfo;
import com.github.tvbox.osc.util.ImgUtil;

import java.util.ArrayList;

/**
 * @author pj567
 * @date :2020/12/22
 * @description:
 */
public class SeriesAdapter extends BaseQuickAdapter<VodInfo.VodSeries, BaseViewHolder> {
    private boolean jyStyle = false;
    private String jyCover = "";

    public void setJyCover(String cover) {
        jyCover = cover == null ? "" : cover;
    }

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
            float d = mContext.getResources().getDisplayMetrics().density;
            helper.setText(R.id.tvSeries, item.name == null ? "" : item.name);
            ImageView cover = helper.getView(R.id.ivSeriesCover);
            if (cover != null) {
                cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
                ImgUtil.load(jyCover, cover, Math.round(10 * d), Math.round(160 * d), Math.round(90 * d));
            }
            // 聚映 0.1.66：当前播放集封面套橙色描边
            View box = helper.getView(R.id.jySeriesCoverBox);
            if (box != null) {
                box.setBackgroundResource(item.selected ? R.drawable.jy_ep_frame_on : R.drawable.jy_ep_off);
            }
            View playing = helper.getView(R.id.tvSeriesPlaying);
            if (playing != null) {
                playing.setVisibility(item.selected ? View.VISIBLE : View.GONE);
            }
            tvSeries.setTextColor(item.selected ? 0xFFD2451B : 0xFF2E2119);
            tvSeries.setTypeface(null, item.selected ? Typeface.BOLD : Typeface.NORMAL);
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