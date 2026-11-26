package com.github.tvbox.osc.ui.adapter;

import android.text.TextUtils;
import android.view.View;
import android.widget.ImageView;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.chad.library.adapter.base.BaseViewHolder;
import com.github.tvbox.osc.R;
import com.github.tvbox.osc.api.ApiConfig;
import com.github.tvbox.osc.bean.Movie;
import com.github.tvbox.osc.util.ImgUtil;

import java.util.ArrayList;

/**
 * 聚映 0.1.78：聚合搜索结果改为竖版卡片（item_fast_search_card），两列布局
 */
public class FastSearchAdapter extends BaseQuickAdapter<Movie.Video, BaseViewHolder> {
    public FastSearchAdapter() {
        super(R.layout.item_fast_search_card, new ArrayList<>());
    }

    @Override
    protected void convert(BaseViewHolder helper, Movie.Video item) {
        helper.setText(R.id.tvName, item.name);
        String siteName = "";
        try {
            siteName = ApiConfig.get().getSource(item.sourceKey).getName();
        } catch (Throwable ignored) {
        }
        helper.setText(R.id.tvSite, siteName);
        View note = helper.getView(R.id.tvNote);
        if (item.note != null && !item.note.isEmpty()) {
            note.setVisibility(View.VISIBLE);
            helper.setText(R.id.tvNote, item.note);
        } else {
            note.setVisibility(View.INVISIBLE);
        }
        ImageView ivThumb = helper.getView(R.id.ivThumb);
        // 聚映 0.1.78：封面框按 3:4 跟宽度走，避免固定高度在窄列里把海报上下裁掉、看着像变形
        ivThumb.post(() -> {
            try {
                int w = ivThumb.getWidth();
                if (w <= 0) return;
                int h = Math.round(w * 4f / 3f);
                android.view.ViewGroup.LayoutParams lp = ivThumb.getLayoutParams();
                if (lp != null && lp.height != h) {
                    lp.height = h;
                    ivThumb.setLayoutParams(lp);
                }
            } catch (Throwable ignored) {
            }
        });
        if (!TextUtils.isEmpty(item.pic)) {
            ImgUtil.load(item.pic, ivThumb, 10);
        } else {
            ivThumb.setImageResource(R.drawable.img_loading_placeholder);
        }
    }
}
