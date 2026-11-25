package com.github.tvbox.osc.ui.adapter;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.github.tvbox.osc.R;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public class SelectDialogAdapter<T> extends ListAdapter<T, SelectDialogAdapter.SelectViewHolder> {

    private boolean muteCheck = false;

    /** 聚映：选中态配色（与浅色 UI 统一） */
    private static final int COLOR_TEXT = Color.parseColor("#2E2119");
    private static final int COLOR_SUB = Color.parseColor("#A09080");
    private static final int COLOR_SEL_TEXT = Color.parseColor("#E14E1F");
    private static final int COLOR_SEL_SUB = Color.parseColor("#BE6440");

    /** 聚映：数据源名称过长时压缩显示（去掉 http(s):// 取域名，超长截断），避免整格只剩省略号 */
    public static String shortLabel(String raw) {
        if (raw == null) return "";
        String t = raw.trim();
        if (t.isEmpty()) return "";
        String low = t.toLowerCase();
        if (low.startsWith("http://")) t = t.substring(7);
        else if (low.startsWith("https://")) t = t.substring(8);
        int slash = t.indexOf('/');
        if (slash > 0) t = t.substring(0, slash);
        if (t.length() > 18) t = t.substring(0, 17) + "…";
        return t;
    }

    static class SelectViewHolder extends RecyclerView.ViewHolder {

        TextView tvName;
        ImageView ivCheck;

        public SelectViewHolder(@NonNull @NotNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvName);
            ivCheck = itemView.findViewById(R.id.ivCheck);
        }
    }

    public interface SelectDialogInterface<T> {
        void click(T value, int pos);

        String getDisplay(T val);
    }


    public static DiffUtil.ItemCallback<String> stringDiff = new DiffUtil.ItemCallback<String>() {

        @Override
        public boolean areItemsTheSame(@NonNull @NotNull String oldItem, @NonNull @NotNull String newItem) {
            return oldItem.equals(newItem);
        }

        @Override
        public boolean areContentsTheSame(@NonNull @NotNull String oldItem, @NonNull @NotNull String newItem) {
            return oldItem.equals(newItem);
        }
    };


    private ArrayList<T> data = new ArrayList<>();

    private int select = 0;

    private SelectDialogInterface dialogInterface = null;

    public SelectDialogAdapter(SelectDialogInterface dialogInterface, DiffUtil.ItemCallback diffCallback) {
        this(dialogInterface, diffCallback, false);
    }

    public SelectDialogAdapter(SelectDialogInterface dialogInterface, DiffUtil.ItemCallback diffCallback, boolean muteCheck) {
        super(diffCallback);
        this.dialogInterface = dialogInterface;
        this.muteCheck = muteCheck;
    }

    public void setData(List<T> newData, int defaultSelect) {
        data.clear();
        data.addAll(newData);
        select = defaultSelect;
        notifyDataSetChanged();
    }

    @Override
    public int getItemCount() {
        return data.size();
    }


    @Override
    public SelectDialogAdapter.SelectViewHolder onCreateViewHolder(@NonNull @NotNull ViewGroup parent, int viewType) {
        return new SelectViewHolder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_dialog_select_jy, parent, false));
    }

    /** 名称按「名称 | 规格」着色：名称主色、规格次级色，选中时切换为暖橙 */
    private CharSequence buildLabel(String raw, boolean isSel) {
        if (raw == null) raw = "";
        int bar = raw.lastIndexOf('|');
        if (bar <= 0 || bar >= raw.length() - 1) {
            SpannableStringBuilder all = new SpannableStringBuilder(raw);
            all.setSpan(new ForegroundColorSpan(isSel ? COLOR_SEL_TEXT : COLOR_TEXT), 0, all.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            return all;
        }
        SpannableStringBuilder sb = new SpannableStringBuilder();
        sb.append(raw.substring(0, bar));
        sb.setSpan(new ForegroundColorSpan(isSel ? COLOR_SEL_TEXT : COLOR_TEXT), 0, sb.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        int nameEnd = sb.length();
        sb.append(raw.substring(bar));
        sb.setSpan(new ForegroundColorSpan(isSel ? COLOR_SEL_SUB : COLOR_SUB), nameEnd, sb.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        return sb;
    }

    /** 聚映 0.1.70：刷新选中视觉（橙框浅橙底 + 左侧实心勾 + 名称加粗）；隐藏勾选时文字顶格 */
    private void bindSelected(View itemView, boolean isSel) {
        itemView.setSelected(isSel);
        ImageView ivCheck = itemView.findViewById(R.id.ivCheck);
        if (ivCheck != null) {
            boolean show = !muteCheck;
            ivCheck.setVisibility(show ? View.VISIBLE : View.GONE);
            if (show) {
                ivCheck.setImageResource(isSel ? R.drawable.jy_pick_box_on : R.drawable.jy_pick_box_off);
            }
        }
        TextView tvName = itemView.findViewById(R.id.tvName);
        if (tvName != null) {
            tvName.setTypeface(null, (isSel && !muteCheck) ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull @NotNull SelectDialogAdapter.SelectViewHolder holder, @SuppressLint("RecyclerView") int position) {
        T value = data.get(position);
        final boolean isSel = !muteCheck && position == select;
        if (holder.tvName != null) holder.tvName.setText(buildLabel(dialogInterface.getDisplay(value), isSel));
        bindSelected(holder.itemView, isSel);
        holder.itemView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!muteCheck && position == select)
                    return;
                notifyItemChanged(select);
                select = position;
                notifyItemChanged(select);
                dialogInterface.click(value, position);
            }
        });
    }
}
