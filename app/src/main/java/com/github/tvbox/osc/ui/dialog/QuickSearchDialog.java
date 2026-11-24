package com.github.tvbox.osc.ui.dialog;

import android.content.Context;
import android.content.DialogInterface;
import android.view.View;
import android.os.Handler;
import android.os.Looper;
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
    private final List<Movie.Video> jyRaw = new ArrayList<>();
    private final Handler jyHandler = new Handler(Looper.getMainLooper());
    private final Runnable jyRender = new Runnable() {
        @Override
        public void run() {
            jyRenderList();
        }
    };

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
                // 多源分批返回：先累积，静默 500ms 再统一过滤渲染，避免数字来回跳
                for (Movie.Video v : data) {
                    if (v != null) {
                        jyRaw.add(v);
                    }
                }
                jyHandler.removeCallbacks(jyRender);
                jyHandler.postDelayed(jyRender, 500);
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
        jyRaw.clear();
        jyHandler.removeCallbacks(jyRender);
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

    private void jyRenderList() {
        List<Movie.Video> filtered = jyFilter(jyRaw);
        if (searchAdapter != null) {
            searchAdapter.setNewData(filtered);
        }
        if (jyLoading != null) {
            jyLoading.setVisibility(View.GONE);
        }
        if (mGridView != null) {
            mGridView.setVisibility(filtered.isEmpty() ? View.GONE : View.VISIBLE);
        }
        jyUpdateCount();
    }

    private String jyNorm(String s) {
        if (s == null) return "";
        return s.replaceAll("[^\\p{IsHan}a-zA-Z0-9]", "").toLowerCase();
    }

    /** 精准匹配：主标题 + 季/期号双维度打分，取分数最高的一批；同片名同来源去重 */
    private List<Movie.Video> jyFilter(List<Movie.Video> data) {
        List<Movie.Video> out = new ArrayList<>();
        if (data == null || data.isEmpty()) {
            return out;
        }
        String q = jyNorm(jyQuery);
        if (q.isEmpty()) {
            // 没有关键词就按返回顺序取前 30 条
            Set<String> seen0 = new HashSet<>();
            for (Movie.Video v : data) {
                if (v != null && v.name != null && seen0.add(v.name + "|" + v.sourceKey)) {
                    out.add(v);
                }
                if (out.size() >= 30) break;
            }
            return out;
        }
        List<String> tokens = new ArrayList<>();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("第([一二三四五六七八九十0-9]+)(季|期|集|部|话)").matcher(q);
        String main = q;
        String ep = "";
        if (m.find()) {
            main = q.substring(0, m.start()) + q.substring(m.end());
            ep = m.group(1);
        }
        if (main.length() >= 2) tokens.add(main);
        if (!ep.isEmpty() && ep.length() <= 2) tokens.add(ep);
        if (tokens.isEmpty()) tokens.add(q);
        final List<Integer> scores = new ArrayList<>();
        final List<Movie.Video> ranked = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        int maxScore = 0;
        for (Movie.Video v : data) {
            if (v == null || v.name == null) continue;
            String n = jyNorm(v.name);
            int score = 0;
            for (String t : tokens) {
                if (n.contains(t)) {
                    score += Math.min(t.length(), 12);
                }
            }
            if (score <= 0) continue;
            if (!seen.add(v.name + "|" + v.sourceKey)) continue;
            ranked.add(v);
            scores.add(score);
            if (score > maxScore) maxScore = score;
        }
        if (ranked.isEmpty()) {
            return out;
        }
        final int best = maxScore;
        for (int i = 0; i < ranked.size(); i++) {
            if (scores.get(i) >= Math.max(2, best * 0.6f)) {
                out.add(ranked.get(i));
            }
        }
        if (out.isEmpty()) {
            out.add(ranked.get(0));
        }
        if (out.size() > 20) {
            out = new ArrayList<>(out.subList(0, 20));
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