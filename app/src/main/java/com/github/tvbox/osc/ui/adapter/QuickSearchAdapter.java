package com.github.tvbox.osc.ui.adapter;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.chad.library.adapter.base.BaseViewHolder;
import com.github.tvbox.osc.R;
import com.github.tvbox.osc.api.ApiConfig;
import com.github.tvbox.osc.bean.Movie;
import com.github.tvbox.osc.util.ImgUtil;

import java.util.ArrayList;

/**
 * @author pj567
 * @date :2020/12/23
 * @description:
 */
public class QuickSearchAdapter extends BaseQuickAdapter<Movie.Video, BaseViewHolder> {
    private boolean jyStyle = false;
    /** 聚映：专辑页已取到的封面，用于结果行缺图时兜底 */
    private String jyFallbackPic = "";

    public QuickSearchAdapter() {
        super(R.layout.item_quick_search_lite, new ArrayList<>());
    }

    public QuickSearchAdapter(boolean jyPhone) {
        super(jyPhone ? R.layout.item_quick_search_jy : R.layout.item_quick_search_lite, new ArrayList<>());
        this.jyStyle = jyPhone;
    }

    public void setJyFallbackPic(String pic) {
        this.jyFallbackPic = pic == null ? "" : pic;
    }

    @Override
    protected void convert(BaseViewHolder helper, Movie.Video item) {
        String src = "";
        try {
            src = ApiConfig.get().getSource(item.sourceKey).getName();
        } catch (Throwable ignored) {
        }
        if (jyStyle) {
            helper.setText(R.id.tvName, item.name == null ? "" : item.name);
            StringBuilder sub = new StringBuilder(src);
            if (item.type != null && !item.type.isEmpty()) {
                sub.append(" · ").append(item.type);
            }
            if (item.note != null && !item.note.isEmpty()) {
                sub.append(" · ").append(item.note);
            }
            helper.setText(R.id.jySub, sub.toString());
            android.widget.ImageView thumb = helper.getView(R.id.jySrcThumb);
            String pic = item.pic;
            if (pic == null || pic.isEmpty()) {
                pic = jyFallbackPic;
            }
            if (thumb != null) {
                if (pic == null || pic.isEmpty()) {
                    thumb.setImageResource(R.drawable.img_loading_placeholder);
                } else {
                    ImgUtil.load(pic, thumb, 6);
                }
            }
            return;
        }
        // lite
        helper.setText(R.id.tvName, String.format("%s  %s %s %s", src, item.name, item.type == null ? "" : item.type, item.note == null ? "" : item.note));
    }
}