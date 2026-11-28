package com.github.tvbox.osc.ui.adapter;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.github.tvbox.osc.R;
import com.github.tvbox.osc.util.ImgUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * 聚映：历史记录列表行
 * 封面 + 片名 + 看到第N集/共M集·百分比 + 进度条 + 观看时间 + 播放源 + 继续播放
 */
public class JyHistoryRowAdapter extends RecyclerView.Adapter<JyHistoryRowAdapter.VH> {

    public interface OnItemClick {
        void click(JyVodGridAdapter.Item item);

        /** 聚映 0.1.80m：行内「继续播放」单独的回调，默认退回整行点击 */
        default void continueClick(JyVodGridAdapter.Item item) {
            click(item);
        }
    }

    private final List<JyVodGridAdapter.Item> data = new ArrayList<>();
    private OnItemClick listener;
    private boolean editMode;

    public void setEditMode(boolean on) {
        editMode = on;
        notifyDataSetChanged();
    }

    public void setOnItemClick(OnItemClick l) {
        this.listener = l;
    }

    public void setData(List<JyVodGridAdapter.Item> list) {
        data.clear();
        if (list != null) data.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_jy_vod_row, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        JyVodGridAdapter.Item item = data.get(position);
        h.tvName.setText(TextUtils.isEmpty(item.name) ? "未知影片" : item.name);

        int total = item.total;
        int pct = item.percent < 0 ? 0 : (item.percent > 100 ? 100 : item.percent);
        String ep = TextUtils.isEmpty(item.epLabel) ? "" : item.epLabel;

        if (total > 1) {
            h.tvProgress.setText("看到 " + (TextUtils.isEmpty(ep) ? ("第" + Math.max(1, item.cur) + "集") : ep));
            h.tvTotal.setText("共 " + total + " 集");
            h.tvPct.setText(pct + "%");
            h.progBar.setVisibility(View.VISIBLE);
            LinearLayout.LayoutParams fg = (LinearLayout.LayoutParams) h.progFg.getLayoutParams();
            LinearLayout.LayoutParams rest = (LinearLayout.LayoutParams) h.progRest.getLayoutParams();
            fg.weight = Math.max(1, pct);
            rest.weight = Math.max(0, 100 - pct);
            h.progFg.setLayoutParams(fg);
            h.progRest.setLayoutParams(rest);
        } else {
            h.tvProgress.setText(TextUtils.isEmpty(ep) ? "已看" : "看到 " + ep);
            h.tvTotal.setText("");
            h.tvPct.setText("");
            h.progBar.setVisibility(View.GONE);
        }

        h.tvTime.setText(TextUtils.isEmpty(item.time) ? "" : item.time);

        if (TextUtils.isEmpty(item.srcName)) {
            h.tvSrc.setVisibility(View.GONE);
        } else {
            h.tvSrc.setVisibility(View.VISIBLE);
            h.tvSrc.setText(item.srcName);
        }

        if (!TextUtils.isEmpty(item.pic)) {
            ImgUtil.load(item.pic, h.ivThumb, 8);
        } else {
            h.ivThumb.setImageResource(R.drawable.img_loading_placeholder);
        }

        h.jyCheck.setVisibility(editMode ? View.VISIBLE : View.GONE);
        h.jyDimSel.setVisibility(editMode && item.checked ? View.VISIBLE : View.GONE);
        h.jyCheck.setBackgroundResource(item.checked ? R.drawable.jy_sel_circle_on : R.drawable.jy_sel_circle_off);
        h.jyCheckIcon.setVisibility(item.checked ? View.VISIBLE : View.GONE);

        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.click(item);
        });
        h.tvContinue.setOnClickListener(v -> {
            if (listener != null) listener.continueClick(item);
        });
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        ImageView ivThumb;
        TextView tvName, tvProgress, tvTotal, tvPct, tvTime, tvSrc, tvContinue;
        LinearLayout progBar;
        View progFg, progRest;
        View jyDimSel, jyCheck, jyCheckIcon;

        VH(@NonNull View v) {
            super(v);
            ivThumb = v.findViewById(R.id.ivThumb);
            tvName = v.findViewById(R.id.tvName);
            tvProgress = v.findViewById(R.id.tvProgress);
            tvTotal = v.findViewById(R.id.tvTotal);
            tvPct = v.findViewById(R.id.tvPct);
            tvTime = v.findViewById(R.id.tvTime);
            tvSrc = v.findViewById(R.id.tvSrc);
            tvContinue = v.findViewById(R.id.tvContinue);
            progBar = v.findViewById(R.id.progBar);
            progFg = v.findViewById(R.id.progFg);
            progRest = v.findViewById(R.id.progRest);
            jyDimSel = v.findViewById(R.id.jyDimSel);
            jyCheck = v.findViewById(R.id.jyCheck);
            jyCheckIcon = v.findViewById(R.id.jyCheckIcon);
        }
    }
}
