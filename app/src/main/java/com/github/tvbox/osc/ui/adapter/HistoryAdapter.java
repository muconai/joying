package com.github.tvbox.osc.ui.adapter;

import android.text.TextUtils;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ImageView;
import android.widget.TextView;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.chad.library.adapter.base.BaseViewHolder;
import com.github.tvbox.osc.R;
import com.github.tvbox.osc.api.ApiConfig;
import com.github.tvbox.osc.bean.VodInfo;
import com.github.tvbox.osc.util.DefaultConfig;
import com.github.tvbox.osc.util.HawkConfig;
import com.github.tvbox.osc.util.ImgUtil;

import java.util.ArrayList;
import me.jessyan.autosize.utils.AutoSizeUtils;
/**
 * @author pj567
 * @date :2020/12/21
 * @description:
 */
public class HistoryAdapter extends BaseQuickAdapter<VodInfo, BaseViewHolder> {
    /** 手机版：列表行样式（封面缩小 + 进度 + 时间 + 播放源 + 继续播放） */
    private final boolean jyRow;

    public HistoryAdapter() {
        this(false);
    }

    public HistoryAdapter(boolean jyRow) {
        super(jyRow ? R.layout.item_jy_vod_row : R.layout.item_grid, new ArrayList<>());
        this.jyRow = jyRow;
    }

    @Override
    protected void convert(BaseViewHolder helper, VodInfo item) {
        if (jyRow) {
            convertRow(helper, item);
            return;
        }
        // takagen99: Add Delete Mode
        FrameLayout tvDel = helper.getView(R.id.delFrameLayout);
        if (HawkConfig.hotVodDelete) {
            tvDel.setVisibility(View.VISIBLE);
        } else {
            tvDel.setVisibility(View.GONE);
        }

        TextView tvYear = helper.getView(R.id.tvYear);
        tvYear.setText(ApiConfig.get().getSource(item.sourceKey).getName());
        /*if (item.year <= 0) {
            tvYear.setVisibility(View.GONE);
        } else {
            tvYear.setText(String.valueOf(item.year));
            tvYear.setVisibility(View.VISIBLE);
        }*/
        /*TextView tvLang = helper.getView(R.id.tvLang);
        if (TextUtils.isEmpty(item.lang)) {
            tvLang.setVisibility(View.GONE);
        } else {
            tvLang.setText(item.lang);
            tvLang.setVisibility(View.VISIBLE);
        }
        TextView tvArea = helper.getView(R.id.tvArea);
        if (TextUtils.isEmpty(item.area)) {
            tvArea.setVisibility(View.GONE);
        } else {
            tvArea.setText(item.area);
            tvArea.setVisibility(View.VISIBLE);
        }
        TextView tvNote = helper.getView(R.id.tvNote);
        if (TextUtils.isEmpty(item.note)) {
            tvNote.setVisibility(View.GONE);
        } else {
            tvNote.setText(item.note);
            tvNote.setVisibility(View.VISIBLE);
        }*/

        helper.setVisible(R.id.tvLang, false);
        helper.setVisible(R.id.tvArea, false);
        if (item.note == null || item.note.isEmpty()) {
            helper.setVisible(R.id.tvNote, false);
        } else {
            helper.setText(R.id.tvNote, item.note);
        }
        helper.setText(R.id.tvName, item.name);
        // helper.setText(R.id.tvActor, item.actor);
        ImageView ivThumb = helper.getView(R.id.ivThumb);
        //由于部分电视机使用glide报错
        if (!TextUtils.isEmpty(item.pic)) {
            // takagen99 : Use Glide instead
            ImgUtil.load(item.pic, ivThumb, 14); 
        } else {
            ivThumb.setImageResource(R.drawable.img_loading_placeholder);
        }
    }

    /**
     * 手机版列表行：封面右侧显示 片名 / 看到第N集共M集·百分比 / 进度条 / 时间 / 播放源 / 继续播放
     */
    private void convertRow(BaseViewHolder helper, VodInfo item) {
        FrameLayout tvDel = helper.getView(R.id.delFrameLayout);
        tvDel.setVisibility(HawkConfig.hotVodDelete ? View.VISIBLE : View.GONE);

        helper.setText(R.id.tvName, item.name == null ? "" : item.name);

        String epName = item.playNote == null ? "" : item.playNote.trim();
        int total = 0;
        if (item.seriesMap != null && item.playFlag != null) {
            java.util.List<VodInfo.VodSeries> list = item.seriesMap.get(item.playFlag);
            if (list != null && !list.isEmpty()) {
                total = list.size();
                int idx = item.playIndex;
                if (idx < 0) idx = 0;
                if (idx >= total) idx = total - 1;
                String n = list.get(idx).name;
                if (!TextUtils.isEmpty(n)) epName = n;
            }
        }

        TextView tvProgress = helper.getView(R.id.tvProgress);
        TextView tvTotal = helper.getView(R.id.tvTotal);
        TextView tvPct = helper.getView(R.id.tvPct);
        LinearLayout progBar = helper.getView(R.id.progBar);
        View progFg = helper.getView(R.id.progFg);
        View progRest = helper.getView(R.id.progRest);

        if (total > 1) {
            int idx = item.playIndex < 0 ? 0 : Math.min(item.playIndex, total - 1);
            int pct = (int) Math.round((idx + 1) * 100.0 / total);
            if (pct < 1) pct = 1;
            if (pct > 100) pct = 100;
            tvProgress.setText("看到 " + (TextUtils.isEmpty(epName) ? "第" + (idx + 1) + "集" : epName));
            tvTotal.setText("共 " + total + " 集");
            tvPct.setText(pct + "%");
            progBar.setVisibility(View.VISIBLE);
            ((LinearLayout.LayoutParams) progFg.getLayoutParams()).weight = pct;
            ((LinearLayout.LayoutParams) progRest.getLayoutParams()).weight = 100 - pct;
            progFg.requestLayout();
        } else {
            tvProgress.setText(TextUtils.isEmpty(epName) ? "已看" : "看到 " + epName);
            tvTotal.setText("");
            tvPct.setText("");
            progBar.setVisibility(View.GONE);
        }

        String time = TextUtils.isEmpty(item.last) ? "" : item.last;
        helper.setText(R.id.tvTime, TextUtils.isEmpty(time) ? "上次观看" : time);

        String src = "";
        try {
            src = ApiConfig.get().getSource(item.sourceKey).getName();
        } catch (Exception ignored) {
        }
        TextView tvSrc = helper.getView(R.id.tvSrc);
        if (TextUtils.isEmpty(src)) {
            tvSrc.setVisibility(View.GONE);
        } else {
            tvSrc.setVisibility(View.VISIBLE);
            tvSrc.setText(src);
        }

        ImageView ivThumb = helper.getView(R.id.ivThumb);
        if (!TextUtils.isEmpty(item.pic)) {
            ImgUtil.load(item.pic, ivThumb, 6);
        } else {
            ivThumb.setImageResource(R.drawable.img_loading_placeholder);
        }
    }
}
