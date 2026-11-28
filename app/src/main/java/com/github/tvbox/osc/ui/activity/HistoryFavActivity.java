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
import com.github.tvbox.osc.ui.dialog.JyConfirmDialog;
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

    private TextView tvTabHistory, tvTabFav, tvSelAction, tvSelCancel, tvSelHint;
    private View jySeg;
    private boolean editMode;
    private final List<JyVodGridAdapter.Item> selected = new ArrayList<>();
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
            if (item == null) return;
            if (editMode) {
                toggleSelect(item);
                return;
            }
            if (TextUtils.isEmpty(item.id)) return;
            Bundle bundle = new Bundle();
            bundle.putString("id", item.id);
            bundle.putString("sourceKey", item.sourceKey);
            jumpActivity(DetailActivity.class, bundle);
        };
        adapter.setOnItemClick(click);
        rowAdapter.setOnItemClick(new JyHistoryRowAdapter.OnItemClick() {
            @Override
            public void click(JyVodGridAdapter.Item item) {
                click.click(item);
            }

            /** 聚映 0.1.80m：点「继续播放」仍进专辑页，但带上自动起播标记 */
            @Override
            public void continueClick(JyVodGridAdapter.Item item) {
                if (item == null) return;
                if (editMode) {
                    toggleSelect(item);
                    return;
                }
                if (TextUtils.isEmpty(item.id)) return;
                Bundle bundle = new Bundle();
                bundle.putString("id", item.id);
                bundle.putString("sourceKey", item.sourceKey);
                bundle.putBoolean("jyAutoPlay", true);
                jumpActivity(DetailActivity.class, bundle);
            }
        });

        tvSelAction = findViewById(R.id.tvSelAction);
        tvSelCancel = findViewById(R.id.tvSelCancel);
        tvSelHint = findViewById(R.id.tvSelHint);
        jySeg = findViewById(R.id.jySeg);
        if (tvSelAction != null) tvSelAction.setOnClickListener(v -> {
            if (editMode) {
                deleteSelected();
            } else {
                enterEdit();
            }
        });
        if (tvSelCancel != null) tvSelCancel.setOnClickListener(v -> exitEdit());

        View back = findViewById(R.id.llFavBack);
        if (back != null) back.setOnClickListener(v -> {
            if (editMode) {
                exitEdit();
            } else {
                finish();
            }
        });
        if (tvTabHistory != null) tvTabHistory.setOnClickListener(v -> switchTab(TAB_HISTORY));
        if (tvTabFav != null) tvTabFav.setOnClickListener(v -> switchTab(TAB_FAV));

        View home = findViewById(R.id.favTabHome);
        if (home != null) home.setOnClickListener(v -> finish());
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
        if (editMode) exitEdit();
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

    private void enterEdit() {
        editMode = true;
        selected.clear();
        rowAdapter.setEditMode(true);
        adapter.setEditMode(true);
        if (tvSelCancel != null) tvSelCancel.setVisibility(View.VISIBLE);
        if (tvSelHint != null) tvSelHint.setVisibility(View.VISIBLE);
        if (jySeg != null) jySeg.setVisibility(View.GONE);
        updateSelText();
    }

    private void exitEdit() {
        editMode = false;
        selected.clear();
        rowAdapter.setEditMode(false);
        adapter.setEditMode(false);
        if (tvSelCancel != null) tvSelCancel.setVisibility(View.GONE);
        if (tvSelHint != null) tvSelHint.setVisibility(View.GONE);
        if (jySeg != null) jySeg.setVisibility(View.VISIBLE);
        updateSelText();
    }

    private void toggleSelect(JyVodGridAdapter.Item item) {
        if (item.checked) {
            item.checked = false;
            for (int i = 0; i < selected.size(); i++) {
                if (selected.get(i).key().equals(item.key())) {
                    selected.remove(i);
                    break;
                }
            }
        } else {
            item.checked = true;
            selected.add(item);
        }
        rowAdapter.notifyDataSetChanged();
        adapter.notifyDataSetChanged();
        updateSelText();
    }

    private void updateSelText() {
        if (tvSelAction == null) return;
        if (tvSelHint != null && editMode) {
            tvSelHint.setText("已选 " + selected.size() + " 项");
        }
        if (!editMode) {
            tvSelAction.setText("选择");
            tvSelAction.setTextColor(getResources().getColor(R.color.jy_brand));
            tvSelAction.setAlpha(1f);
        } else {
            int n = selected.size();
            tvSelAction.setText(n > 0 ? ("删除(" + n + ")") : "删除");
            tvSelAction.setTextColor(0xFFD93A2B);
            tvSelAction.setAlpha(n > 0 ? 1f : 0.4f);
        }
    }

    private void deleteSelected() {
        if (selected.isEmpty()) return;
        final int n = selected.size();
        String tip = tab == TAB_HISTORY ? "删除后这条观看记录会消失，可重新播放再生成。" : "删除后需要重新收藏才能恢复。";
        new JyConfirmDialog(this, (tab == TAB_HISTORY ? "删除 " : "取消收藏 ") + n + " 项", tip, "删除", () -> {
            List<JyVodGridAdapter.Item> copy = new ArrayList<>(selected);
            for (JyVodGridAdapter.Item item : copy) {
                if (tab == TAB_HISTORY) {
                    RoomDataManger.deleteVodRecordByKey(item.sourceKey, item.id);
                } else {
                    RoomDataManger.deleteVodCollectByKey(item.sourceKey, item.id);
                }
            }
            exitEdit();
            loadData();
        }).show();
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
