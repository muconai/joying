package com.github.tvbox.osc.ui.adapter;

import android.graphics.Typeface;
import android.widget.ImageView;
import android.widget.TextView;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.chad.library.adapter.base.BaseViewHolder;
import com.github.tvbox.osc.R;
import com.github.tvbox.osc.bean.VodInfo;
import com.github.tvbox.osc.util.ImgUtil;

import java.util.ArrayList;

/** 聚映 0.1.65：选集「全部」面板里的竖向条目（左封面 + 右两行标题） */
public class JySeriesRowAdapter extends BaseQuickAdapter<VodInfo.VodSeries, BaseViewHolder> {

    private String cover = "";

    public JySeriesRowAdapter() {
        super(R.layout.item_series_row_jy, new ArrayList<>());
    }

    public void setCover(String c) {
        cover = c == null ? "" : c;
    }

    @Override
    protected void convert(BaseViewHolder helper, VodInfo.VodSeries item) {
        float d = mContext.getResources().getDisplayMetrics().density;
        TextView name = helper.getView(R.id.tvRowName);
        name.setText(item.name == null ? "" : item.name);
        name.setTextColor(item.selected ? 0xFFD2451B : 0xFF2E2119);
        name.setTypeface(null, item.selected ? Typeface.BOLD : Typeface.NORMAL);
        ImageView iv = helper.getView(R.id.ivRowCover);
        ImgUtil.load(cover, iv, Math.round(8 * d), Math.round(128 * d), Math.round(72 * d));
        helper.getView(R.id.jyRowRoot).setSelected(item.selected);
        helper.getView(R.id.tvRowPlaying).setVisibility(item.selected ? android.view.View.VISIBLE : android.view.View.GONE);
    }
}
