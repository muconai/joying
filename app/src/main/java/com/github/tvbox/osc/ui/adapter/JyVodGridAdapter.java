package com.github.tvbox.osc.ui.adapter;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.github.tvbox.osc.R;
import com.github.tvbox.osc.util.ImgUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * 聚映：历史 / 收藏 三列卡片（带播放进度）
 */
public class JyVodGridAdapter extends RecyclerView.Adapter<JyVodGridAdapter.VH> {

    public static class Item {
        public String id;
        public String sourceKey;
        public String name;
        public String pic;
        public String note;
        public int percent;
    }

    public interface OnItemClick {
        void click(Item item);
    }

    private final List<Item> data = new ArrayList<>();
    private OnItemClick listener;

    public void setOnItemClick(OnItemClick l) {
        this.listener = l;
    }

    public void setData(List<Item> list) {
        data.clear();
        if (list != null) data.addAll(list);
        notifyDataSetChanged();
    }

    public List<Item> getData() {
        return data;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_jy_vod, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Item item = data.get(position);
        holder.tvName.setText(TextUtils.isEmpty(item.name) ? "未知影片" : item.name);
        holder.tvNote.setText(TextUtils.isEmpty(item.note) ? "" : item.note);
        if (!TextUtils.isEmpty(item.pic)) {
            ImgUtil.load(item.pic, holder.ivThumb, 8);
        } else {
            holder.ivThumb.setImageResource(R.drawable.jy_avatar_default);
        }
        if (item.percent > 0) {
            holder.progressBg.setVisibility(View.VISIBLE);
            holder.progressFg.setVisibility(View.VISIBLE);
            ViewGroup.LayoutParams lp = holder.progressFg.getLayoutParams();
            int w = holder.ivThumb.getWidth();
            if (w <= 0) w = 300;
            lp.width = Math.max(2, (int) (w * item.percent / 100f));
            holder.progressFg.setLayoutParams(lp);
        } else {
            holder.progressBg.setVisibility(View.GONE);
            holder.progressFg.setVisibility(View.GONE);
        }
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.click(item);
        });
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        ImageView ivThumb;
        TextView tvName, tvNote;
        View progressBg, progressFg;

        VH(@NonNull View itemView) {
            super(itemView);
            ivThumb = itemView.findViewById(R.id.ivThumb);
            tvName = itemView.findViewById(R.id.tvName);
            tvNote = itemView.findViewById(R.id.tvNote);
            progressBg = itemView.findViewById(R.id.progressBg);
            progressFg = itemView.findViewById(R.id.progressFg);
        }
    }
}
