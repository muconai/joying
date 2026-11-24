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
import com.github.tvbox.osc.util.JyNameMatch;
import com.github.tvbox.osc.util.ScreenUtils;
import com.owen.tvrecyclerview.widget.TvRecyclerView;
import com.owen.tvrecyclerview.widget.V7LinearLayoutManager;

import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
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
    private String jyFallbackPic = "";
    private boolean jyPhone = true;
    private final java.util.Set<String> jyShown = new java.util.HashSet<>();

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
                // 多源分批返回：只往列表末尾追加，不整表重绘（整表重绘会重绑所有行、封面闪一下）
                jyAppendBatch(data);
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
        jyShown.clear();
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

    /** 聚映：专辑页封面地址，结果行没有 pic 时用它填充 */
    public void setJyFallbackPic(String pic) {
        this.jyFallbackPic = pic == null ? "" : pic;
        if (searchAdapter != null) {
            searchAdapter.setJyFallbackPic(jyFallbackPic);
        }
    }

    /**
     * 聚映：逐批追加。之前每来一批结果就 setNewData(过滤后的整表)，所有行重新绑定，
     * 封面重新走 placeholder → 持续闪烁，行数还会来回跳；改成只插入本批新行。
     */
    private void jyAppendBatch(List<Movie.Video> data) {
        if (data == null || data.isEmpty() || searchAdapter == null) return;
        String[] tk = JyNameMatch.tokens(jyQuery);
        final List<Movie.Video> fresh = new ArrayList<>();
        for (Movie.Video v : data) {
            if (v == null || v.name == null) continue;
            int score = JyNameMatch.score(v.name, tk);
            if (score <= 0 && !jyQuery.isEmpty()) continue;
            String key = JyNameMatch.norm(v.name) + "|" + v.sourceKey;
            if (!jyShown.add(key)) continue;
            fresh.add(v);
            if (searchAdapter.getData().size() + fresh.size() >= 60) break;
        }
        if (fresh.isEmpty()) return;
        java.util.Collections.sort(fresh, new java.util.Comparator<Movie.Video>() {
            @Override
            public int compare(Movie.Video a, Movie.Video b) {
                return Integer.compare(JyNameMatch.score(b.name, tk), JyNameMatch.score(a.name, tk));
            }
        });
        searchAdapter.addData(fresh);
        if (jyLoading != null) {
            jyLoading.setVisibility(View.GONE);
        }
        if (mGridView != null) {
            mGridView.setVisibility(View.VISIBLE);
        }
        jyUpdateCount();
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
        searchAdapter.setJyFallbackPic(jyFallbackPic);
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