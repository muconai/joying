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
        // 聚映 0.1.78j：封面框由 JyRatioImageView 在 onMeasure 里锁定 3:4，
        // 不再在 convert 里 post 读宽度写高度（旧宽度/首帧未测量都会算出错误高度）
        if (!TextUtils.isEmpty(item.pic)) {
            ImgUtil.loadCover(item.pic, ivThumb, 10);
        } else {
            ivThumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
            ivThumb.setImageResource(R.drawable.img_loading_placeholder);
        }
    }
}
