package com.github.tvbox.osc.ui.dialog;

import android.content.Context;
import android.content.DialogInterface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.github.tvbox.osc.R;
import com.github.tvbox.osc.bean.Movie;
import com.github.tvbox.osc.event.RefreshEvent;
import com.github.tvbox.osc.ui.adapter.QuickSearchAdapter;
import com.github.tvbox.osc.ui.adapter.SearchWordAdapter;
import com.github.tvbox.osc.util.ScreenUtils;
import com.owen.tvrecyclerview.widget.TvRecyclerView;
import com.owen.tvrecyclerview.widget.V7LinearLayoutManager;

import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class QuickSearchDialog extends BaseDialog {
    private SearchWordAdapter searchWordAdapter;
    private QuickSearchAdapter searchAdapter;
    private TvRecyclerView mGridView;
    private TvRecyclerView mGridViewWord;
    private TextView jyCount;
    private View jyLoading;
    private String jyQuery = "";
    private boolean jyPhone = true;

    @Override
    public void show() {
        super.show();
        jyResetState();
        try {
            int screenW = getContext().getResources().getDisplayMetrics().widthPixels;
            int screenH = getContext().getResources().getDisplayMetrics().heightPixels;
            int w = screenW - (int) (32 * getContext().getResources().getDisplayMetrics().density);
            int h = Math.min((int) (560 * getContext().getResources().getDisplayMetrics().density),
                    (int) (screenH * 0.78f));
            getWindow().setLayout(w, h);
            if (mGridView != null) {
                mGridView.post(new Runnable() {
                    @Override
                    public void run() {
                        if (searchAdapter != null) {
                            searchAdapter.notifyDataSetChanged();
                        }
                    }
                });
            }
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    public QuickSearchDialog(@NonNull @NotNull Context context) {
        super(context, R.style.CustomDialogStyleDim);
        setCanceledOnTouchOutside(true);
        setCancelable(true);
        setContentView(R.layout.dialog_quick_search);
        init(context);
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void refresh(RefreshEvent event) {
        if (event.type == RefreshEvent.TYPE_QUICK_SEARCH) {
            if (event.obj != null) {
                List<Movie.Video> data = (List<Movie.Video>) event.obj;
                List<Movie.Video> filtered = jyFilter(data);
                searchAdapter.setNewData(filtered);
                if (jyLoading != null) {
                    jyLoading.setVisibility(View.GONE);
                }
                if (mGridView != null) {
                    mGridView.setVisibility(filtered.isEmpty() ? View.GONE : View.VISIBLE);
                }
                jyUpdateCount();
            }
        } else if (event.type == RefreshEvent.TYPE_QUICK_SEARCH_WORD) {
            if (event.obj != null) {
                List<String> data = (List<String>) event.obj;
                searchWordAdapter.setNewData(data);
                if (data != null && !data.isEmpty()) {
                    jyQuery = data.get(0);
                }
            }
        }
    }

    private void jyResetState() {
        if (searchAdapter != null) {
            searchAdapter.setNewData(new ArrayList<Movie.Video>());
        }
        if (jyLoading != null) {
            jyLoading.setVisibility(View.VISIBLE);
        }
        if (mGridView != null) {
            mGridView.setVisibility(View.GONE);
        }
        if (jyCount != null) {
            jyCount.setText("正在其他片源里搜索…");
        }
    }

    /** 精准匹配：片名需命中全部关键词；都在一个都没命中时，取命中率最高的一批；同片名同来源去重 */
    private List<Movie.Video> jyFilter(List<Movie.Video> data) {
        List<Movie.Video> out = new ArrayList<>();
        if (data == null || data.isEmpty()) {
            return out;
        }
        List<String> tokens = new ArrayList<>();
        if (jyQuery != null) {
            for (String t : jyQuery.split("[\\s，,。·、|｜/()（）\\[\\]【】]+")) {
                if (!t.isEmpty()) {
                    tokens.add(t);
                }
            }
        }
        if (tokens.isEmpty()) {
            return data;
        }
        Set<String> seen = new HashSet<>();
        for (Movie.Video v : data) {
            if (v == null || v.name == null) {
                continue;
            }
            int hit = 0;
            for (String t : tokens) {
                if (v.name.replaceAll("\\s", "").contains(t)) {
                    hit++;
                }
            }
            if (hit < tokens.size()) {
                continue;
            }
            String key = v.name + "|" + v.sourceKey;
            if (!seen.add(key)) {
                continue;
            }
            out.add(v);
        }
        if (out.isEmpty()) {
            // 没有全命中的，退回命中率最高的一批，避免“搜不到”
            int best = 0;
            for (Movie.Video v : data) {
                if (v == null || v.name == null) continue;
                int hit = 0;
                for (String t : tokens) {
                    if (v.name.contains(t)) hit++;
                }
                if (hit > best) best = hit;
            }
            if (best > 0) {
                for (Movie.Video v : data) {
                    if (v == null || v.name == null) continue;
                    int hit = 0;
                    for (String t : tokens) {
                        if (v.name.contains(t)) hit++;
                    }
                    if (hit == best && seen.add(v.name + "|" + v.sourceKey)) {
                        out.add(v);
                    }
                }
            }
        }
        return out;
    }

    private void jyUpdateCount() {
        if (jyCount == null) {
            return;
        }
        int n = searchAdapter == null ? 0 : searchAdapter.getData().size();
        if (n == 0) {
            jyCount.setText("没有找到其他片源");
            if (jyLoading != null) jyLoading.setVisibility(View.GONE);
        } else {
            jyCount.setText("为你找到 " + n + " 个精准匹配的片源");
        }
    }

    private void init(Context context) {
        EventBus.getDefault().register(this);
        setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface dialog) {
                EventBus.getDefault().unregister(this);
            }
        });
        jyPhone = !ScreenUtils.isTv(context);
        jyCount = findViewById(R.id.jyQSCount);
        jyLoading = findViewById(R.id.jyQSLoading);
        View close = findViewById(R.id.jyQSClose);
        View closeBtn = findViewById(R.id.jyQSCloseBtn);
        View.OnClickListener dismissClick = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
            }
        };
        if (close != null) close.setOnClickListener(dismissClick);
        if (closeBtn != null) closeBtn.setOnClickListener(dismissClick);
        mGridView = findViewById(R.id.mGridView);
        searchAdapter = new QuickSearchAdapter(jyPhone);
        mGridView.setHasFixedSize(true);
        // lite
        mGridView.setLayoutManager(new V7LinearLayoutManager(getContext(), 1, false));
        // with preview
        // mGridView.setLayoutManager(new V7GridLayoutManager(getContext(), 3));
        mGridView.setAdapter(searchAdapter);
        searchAdapter.setOnItemClickListener(new BaseQuickAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(BaseQuickAdapter adapter, View view, int position) {
                Movie.Video video = searchAdapter.getData().get(position);
                EventBus.getDefault().post(new RefreshEvent(RefreshEvent.TYPE_QUICK_SEARCH_SELECT, video));
                dismiss();
            }
        });
        searchAdapter.setNewData(new ArrayList<>());
        jyResetState();
        searchWordAdapter = new SearchWordAdapter(jyPhone);
        mGridViewWord = findViewById(R.id.mGridViewWord);
        mGridViewWord.setAdapter(searchWordAdapter);
        mGridViewWord.setLayoutManager(new V7LinearLayoutManager(context, 0, false));
        searchWordAdapter.setOnItemClickListener(new BaseQuickAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(BaseQuickAdapter adapter, View view, int position) {
                searchAdapter.getData().clear();
                searchAdapter.notifyDataSetChanged();
                EventBus.getDefault().post(new RefreshEvent(RefreshEvent.TYPE_QUICK_SEARCH_WORD_CHANGE, searchWordAdapter.getData().get(position)));
            }
        });
        searchWordAdapter.setNewData(new ArrayList<>());
    }
}