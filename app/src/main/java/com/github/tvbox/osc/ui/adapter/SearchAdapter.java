package com.github.tvbox.osc.ui.adapter;

import android.text.TextUtils;
import android.widget.ImageView;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.chad.library.adapter.base.BaseViewHolder;
import com.github.tvbox.osc.R;
import com.github.tvbox.osc.api.ApiConfig;
import com.github.tvbox.osc.bean.Movie;
import com.github.tvbox.osc.util.HawkConfig;
import com.github.tvbox.osc.util.ImgUtil;
import com.orhanobut.hawk.Hawk;

import java.util.ArrayList;
import me.jessyan.autosize.utils.AutoSizeUtils;
public class SearchAdapter extends BaseQuickAdapter<Movie.Video, BaseViewHolder> {

    private final boolean jyGrid;

    public SearchAdapter() {
        this(false);
    }

    public SearchAdapter(boolean jyGrid) {
        super(jyGrid ? R.layout.item_search_grid : R.layout.item_search, new ArrayList<>());
        this.jyGrid = jyGrid;
    }

    @Override
    protected void convert(BaseViewHolder helper, Movie.Video item) {
        if (jyGrid) {
            convertGrid(helper, item);
            return;
        }
        // 聚映：列表行 = 封面 + 片名 + 来源/类型 + 更新备注
        helper.setText(R.id.tvName, com.github.tvbox.osc.util.JyNameMatch.pretty(item.name));
        String site = "";
        try {
            site = ApiConfig.get().getSource(item.sourceKey).getName();
        } catch (Throwable ignored) {
        }
        if (item.type != null && !item.type.isEmpty()) {
            site = site + " · " + item.type;
        }
        helper.setText(R.id.tvSite, site);
        helper.setVisible(R.id.tvNote, item.note != null && !item.note.isEmpty());
        if (item.note != null && !item.note.isEmpty()) {
            helper.setText(R.id.tvNote, item.note);
        }
        ImageView ivThumb = helper.getView(R.id.ivThumb);
        if (!TextUtils.isEmpty(item.pic)) {
            ImgUtil.load(item.pic, ivThumb, 6);
        } else {
            ivThumb.setImageResource(R.drawable.img_loading_placeholder);
        }
    }

    /** 三列网格：封面 + 左下角播放源 + 片名两行 + 集数/类型 */
    private void convertGrid(BaseViewHolder helper, Movie.Video item) {
        helper.setText(R.id.tvName, com.github.tvbox.osc.util.JyNameMatch.pretty(item.name));
        String site = "";
        try {
            com.github.tvbox.osc.bean.SourceBean b = ApiConfig.get().getSource(item.sourceKey);
            site = b == null ? "" : com.github.tvbox.osc.util.JyNameMatch.pretty(b.getName());
        } catch (Throwable ignored) {
        }
        android.widget.TextView src = helper.getView(R.id.jySrc);
        if (src != null) {
            if (site.isEmpty()) {
                src.setVisibility(android.view.View.GONE);
            } else {
                src.setVisibility(android.view.View.VISIBLE);
                src.setText(site);
            }
        }
        String meta = "";
        if (item.type != null && !item.type.isEmpty()) {
            meta = item.type;
        }
        if (item.note != null && !item.note.isEmpty()) {
            meta = meta.isEmpty() ? item.note : meta + " · " + item.note;
        }
        helper.setText(R.id.tvSite, meta);
        ImageView ivThumb = helper.getView(R.id.ivThumb);
        if (!TextUtils.isEmpty(item.pic)) {
            ImgUtil.load(item.pic, ivThumb, 6);
        } else {
            ivThumb.setImageResource(R.drawable.img_loading_placeholder);
        }
    }
}
