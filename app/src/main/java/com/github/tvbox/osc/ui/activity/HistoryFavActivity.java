package com.github.tvbox.osc.ui.activity;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.github.tvbox.osc.R;
import com.github.tvbox.osc.api.ApiConfig;
import com.github.tvbox.osc.bean.SourceBean;
import com.github.tvbox.osc.base.BaseActivity;
import com.github.tvbox.osc.bean.VodInfo;
import com.github.tvbox.osc.cache.RoomDataManger;
import com.github.tvbox.osc.cache.VodCollect;
import com.github.tvbox.osc.ui.adapter.JyHistoryRowAdapter;
import com.github.tvbox.osc.ui.adapter.JyVodGridAdapter;
import com.github.tvbox.osc.ui.widget.JyGridSpaceDecoration;
import com.github.tvbox.osc.util.FastClickCheckUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * 聚映：历史 / 收藏（两个 tab，默认历史）
 */
public class HistoryFavActivity extends BaseActivity {

    public static final int TAB_HISTORY = 0;
    public static final int TAB_FAV = 1;
    public static final int RESULT_OPEN_ME = 3001;

    private TextView tvTabHistory, tvTabFav;
    private RecyclerView rvVod;
    private JyVodGridAdapter adapter;
    private JyHistoryRowAdapter rowAdapter;
    private JyGridSpaceDecoration gridSpace;
    private int tab = TAB_HISTORY;

    @Override
    protected int getLayoutResID() {
        return R.layout.activity_history_fav;
    }

    @Override
    protected void init() {
        tvTabHistory = findViewById(R.id.tvTabHistory);
        tvTabFav = findViewById(R.id.tvTabFav);
        rvVod = findViewById(R.id.rvVod);
        adapter = new JyVodGridAdapter();
        rowAdapter = new JyHistoryRowAdapter();
        int edge = dp(13);
        rvVod.setPadding(edge, dp(6), edge, dp(20));
        rvVod.setClipToPadding(false);
        gridSpace = new JyGridSpaceDecoration(3, dp(7), dp(9));
        JyVodGridAdapter.OnItemClick click = item -> {
            if (item == null || TextUtils.isEmpty(item.id)) return;
            Bundle bundle = new Bundle();
            bundle.putString("id", item.id);
            bundle.putString("sourceKey", item.sourceKey);
            jumpActivity(DetailActivity.class, bundle);
        };
        adapter.setOnItemClick(click);
        rowAdapter.setOnItemClick(click::click);

        View back = findViewById(R.id.llFavBack);
        if (back != null) back.setOnClickListener(v -> finish());
        if (tvTabHistory != null) tvTabHistory.setOnClickListener(v -> switchTab(TAB_HISTORY));
        if (tvTabFav != null) tvTabFav.setOnClickListener(v -> switchTab(TAB_FAV));

        View home = findViewById(R.id.favTabHome);
        if (home != null) home.setOnClickListener(v -> finish());
        View search = findViewById(R.id.favTabSearch);
        if (search != null) search.setOnClickListener(v -> {
            FastClickCheckUtil.check(v);
            jumpActivity(SearchActivity.class);
        });
        View me = findViewById(R.id.favTabMe);
        if (me != null) me.setOnClickListener(v -> {
            FastClickCheckUtil.check(v);
            setResult(RESULT_OPEN_ME, new Intent());
            finish();
        });

        tab = getIntent().getIntExtra("tab", TAB_HISTORY);
        if (tab != TAB_HISTORY && tab != TAB_FAV) tab = TAB_HISTORY;
        switchTab(tab);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void switchTab(int which) {
        tab = which;
        if (tvTabHistory != null) {
            tvTabHistory.setBackgroundResource(which == TAB_HISTORY ? R.drawable.jy_seg_item : 0);
            tvTabHistory.setTextColor(which == TAB_HISTORY ? 0xFFFFFFFF : getResources().getColor(R.color.jy_chip_text));
            tvTabHistory.getPaint().setFakeBoldText(which == TAB_HISTORY);
            tvTabHistory.invalidate();
        }
        if (tvTabFav != null) {
            tvTabFav.setBackgroundResource(which == TAB_FAV ? R.drawable.jy_seg_item : 0);
            tvTabFav.setTextColor(which == TAB_FAV ? 0xFFFFFFFF : getResources().getColor(R.color.jy_chip_text));
            tvTabFav.getPaint().setFakeBoldText(which == TAB_FAV);
            tvTabFav.invalidate();
        }
        loadData();
    }

    private void loadData() {
        List<JyVodGridAdapter.Item> list = new ArrayList<>();
        rvVod.setAdapter(tab == TAB_HISTORY ? rowAdapter : adapter);
        if (tab == TAB_FAV) {
            if (rvVod.getItemDecorationCount() == 0) rvVod.addItemDecoration(gridSpace);
            rvVod.setLayoutManager(new GridLayoutManager(this, 3));
        } else {
            rvVod.setLayoutManager(new LinearLayoutManager(this));
        }
        if (tab == TAB_HISTORY) {
            List<VodInfo> records = RoomDataManger.getAllVodRecord(100);
            for (VodInfo info : records) {
                if (info == null) continue;
                JyVodGridAdapter.Item item = new JyVodGridAdapter.Item();
                item.id = info.id;
                item.sourceKey = info.sourceKey;
                item.name = info.name;
                item.pic = info.pic;
                int total = 0;
                if (info.seriesMap != null && info.playFlag != null) {
                    List<VodInfo.VodSeries> series = info.seriesMap.get(info.playFlag);
                    if (series != null) total = series.size();
                }
                int cur = info.playIndex + 1;
                if (cur < 1) cur = 1;
                if (total > 0) {
                    item.percent = Math.min(100, (int) (cur * 100f / total));
                }
                String ep = info.playNote == null ? "" : info.playNote.trim();
                if (total > 0 && info.seriesMap != null && info.playFlag != null) {
                    List<VodInfo.VodSeries> series = info.seriesMap.get(info.playFlag);
                    int idx = info.playIndex;
                    if (idx < 0) idx = 0;
                    if (idx >= total) idx = total - 1;
                    String n = series.get(idx).name;
                    if (!TextUtils.isEmpty(n)) ep = n;
                }
                item.epLabel = ep;
                item.total = total;
                item.cur = cur;
                item.time = info.last;
                item.note = "看到 " + (TextUtils.isEmpty(ep) ? ("第 " + cur + " 集") : ep);
                SourceBean srcBean = ApiConfig.get().getSource(info.sourceKey);
                item.srcName = srcBean == null ? "" : srcBean.getName();
                list.add(item);
            }
        } else {
            List<VodCollect> collects = RoomDataManger.getAllVodCollect();
            for (VodCollect c : collects) {
                if (c == null) continue;
                JyVodGridAdapter.Item item = new JyVodGridAdapter.Item();
                item.id = c.vodId;
                item.sourceKey = c.sourceKey;
                item.name = c.name;
                item.pic = c.pic;
                SourceBean srcBean = ApiConfig.get().getSource(c.sourceKey);
                String src = srcBean == null ? "" : srcBean.getName();
                item.note = TextUtils.isEmpty(src) ? "已收藏" : (src + " · 已收藏");
                list.add(item);
            }
        }
        if (tab == TAB_HISTORY) {
            rowAdapter.setData(list);
        } else {
            adapter.setData(list);
        }
    }
}
