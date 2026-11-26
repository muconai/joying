package com.github.tvbox.osc.ui.activity;

import android.content.Intent;
import android.os.Bundle;
import android.content.Context;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.RecyclerView;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.github.catvod.crawler.JsLoader;
import com.github.tvbox.osc.R;
import com.github.tvbox.osc.api.ApiConfig;
import com.github.tvbox.osc.base.BaseActivity;
import com.github.tvbox.osc.bean.AbsXml;
import com.github.tvbox.osc.bean.Movie;
import com.github.tvbox.osc.bean.SourceBean;
import com.github.tvbox.osc.event.RefreshEvent;
import com.github.tvbox.osc.event.ServerEvent;
import com.github.tvbox.osc.ui.adapter.FastListAdapter;
import com.github.tvbox.osc.ui.adapter.FastSearchAdapter;
import com.github.tvbox.osc.ui.adapter.SearchWordAdapter;
import com.github.tvbox.osc.util.FastClickCheckUtil;
import com.github.tvbox.osc.util.HawkConfig;
import com.github.tvbox.osc.util.JyNameMatch;
import com.github.tvbox.osc.util.SearchHelper;
import com.github.tvbox.osc.util.SettingsUtil;
import com.github.tvbox.osc.viewmodel.SourceViewModel;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.lzy.okgo.OkGo;
import com.lzy.okgo.callback.AbsCallback;
import com.lzy.okgo.model.Response;
import com.owen.tvrecyclerview.widget.TvRecyclerView;
import com.owen.tvrecyclerview.widget.V7GridLayoutManager;
import com.owen.tvrecyclerview.widget.V7LinearLayoutManager;

import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * @author pj567
 * @date :2020/12/23
 * @description:
 */
public class FastSearchActivity extends BaseActivity {
    private android.view.ViewGroup llLayout;
    private TextView mSearchTitle;
    private TvRecyclerView mGridView;
    private TvRecyclerView mGridViewFilter;
    private TvRecyclerView mGridViewWord;
    private TvRecyclerView mGridViewWordFenci;
    SourceViewModel sourceViewModel;

    private SearchWordAdapter searchWordAdapter;
    private FastSearchAdapter searchAdapter;
    private FastSearchAdapter searchAdapterFilter;
    private FastListAdapter spListAdapter;
    // 聚映 0.1.78：手机版外壳（顶栏搜索框 + 头像、底栏首页/我的）
    private EditText etJyKeyword;
    private boolean jySearching = false;
    private TextView tvJyStat;
    private ImageView jyFsAvatar;
    private TextView jyFsMode;
    private String searchTitle = "";
    /** 聚映 0.1.78i：真正发给源站的关键词（去「第X季/期/集」后的主标题），与普通搜索页同口径 */
    private String jySourceKey = "";
    /** 聚映 0.1.78i：已收进来的结果去重（片名 + 源），避免同一源重试时重复追加 */
    private final java.util.HashSet<String> jyShown = new java.util.HashSet<>();
    private HashMap<String, String> spNames;
    private boolean isFilterMode = false;
    private String searchFilterKey = "";    // 过滤的key
    private HashMap<String, ArrayList<Movie.Video>> resultVods; // 搜索结果
    private int finishedCount = 0;
    private final List<String> quickSearchWord = new ArrayList<>();
    private HashMap<String, String> mCheckSources = null;

    private final View.OnFocusChangeListener focusChangeListener = new View.OnFocusChangeListener() {
        @Override
        public void onFocusChange(View itemView, boolean hasFocus) {
            try {
                if (!hasFocus) {
                    spListAdapter.onLostFocus(itemView);
                } else {
                    int ret = spListAdapter.onSetFocus(itemView);
                    if (ret < 0) return;
                    TextView v = (TextView) itemView;
                    String sb = v.getText().toString();
                    filterResult(sb);
                }
            } catch (Exception e) {
                Toast.makeText(FastSearchActivity.this, e.toString(), Toast.LENGTH_SHORT).show();
            }
        }
    };

    @Override
    protected int getLayoutResID() {
        return R.layout.activity_fast_search;
    }

    @Override
    protected void init() {
        spNames = new HashMap<String, String>();
        resultVods = new HashMap<String, ArrayList<Movie.Video>>();
        initView();
        initViewModel();
        initData();
    }

    private List<Runnable> pauseRunnable = null;

    @Override
    protected void onResume() {
        super.onResume();
        refreshFsAvatar();
        if (pauseRunnable != null && pauseRunnable.size() > 0) {
            searchExecutorService = Executors.newFixedThreadPool(5);
            allRunCount.set(pauseRunnable.size());
            for (Runnable runnable : pauseRunnable) {
                searchExecutorService.execute(runnable);
            }
            pauseRunnable.clear();
            pauseRunnable = null;
        }
    }

    private void initView() {
        EventBus.getDefault().register(this);
        llLayout = findViewById(R.id.llLayout);
        mSearchTitle = findViewById(R.id.mSearchTitle);
        mGridView = findViewById(R.id.mGridView);
        mGridViewWord = findViewById(R.id.mGridViewWord);
        mGridViewFilter = findViewById(R.id.mGridViewFilter);
        bindJyChrome();

        mGridViewWord.setHasFixedSize(true);
        mGridViewWord.setLayoutManager(new V7LinearLayoutManager(this.mContext, 1, false));
        spListAdapter = new FastListAdapter();
        mGridViewWord.setAdapter(spListAdapter);
        mGridViewWord.setSpacingWithMargins(0, dp(7));

//        mGridViewWord.setFocusable(true);
//        mGridViewWord.setOnFocusChangeListener(new View.OnFocusChangeListener() {
//            @Override
//            public void onFocusChange(View itemView, boolean hasFocus) {}
//        });

        mGridViewWord.addOnChildAttachStateChangeListener(new RecyclerView.OnChildAttachStateChangeListener() {
            @Override
            public void onChildViewAttachedToWindow(@NonNull View child) {
                child.setFocusable(true);
                child.setOnFocusChangeListener(focusChangeListener);
                TextView t = (TextView) child;
                // 聚映 0.1.78：正在输入关键词时不抢焦点，避免打字途中被"全部显示"抢走焦点、键盘自动收起
                boolean typing = etJyKeyword != null && etJyKeyword.hasFocus();
                if (!typing && t.getText() != null
                        && t.getText().toString().contentEquals(getString(R.string.fs_show_all))) {
                    t.requestFocus();
                }
//                if (child.isFocusable() && null == child.getOnFocusChangeListener()) {
//                    child.setOnFocusChangeListener(focusChangeListener);
//                }
            }

            @Override
            public void onChildViewDetachedFromWindow(@NonNull View view) {
                view.setOnFocusChangeListener(null);
            }
        });

        spListAdapter.setOnItemClickListener(new BaseQuickAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(BaseQuickAdapter adapter, View view, int position) {
                String spName = spListAdapter.getItem(position);
                filterResult(spName);
            }
        });
        // mGridView.setHasFixedSize(true);
        mGridView.setLayoutManager(new V7GridLayoutManager(this.mContext, 2));

        searchAdapter = new FastSearchAdapter();
        mGridView.setAdapter(searchAdapter);
        mGridView.setSpacingWithMargins(dp(12), dp(14));

        searchAdapter.setOnItemClickListener(new BaseQuickAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(BaseQuickAdapter adapter, View view, int position) {
                FastClickCheckUtil.check(view);
                Movie.Video video = searchAdapter.getData().get(position);
                if (video != null) {
                    try {
                        if (searchExecutorService != null) {
                            pauseRunnable = searchExecutorService.shutdownNow();
                            searchExecutorService = null;
                            JsLoader.stopAll();
                        }
                    } catch (Throwable th) {
                        th.printStackTrace();
                    }
                    Bundle bundle = new Bundle();
                    bundle.putString("id", video.id);
                    bundle.putString("sourceKey", video.sourceKey);
                    jumpActivity(DetailActivity.class, bundle);
                }
            }
        });

        mGridViewFilter.setLayoutManager(new V7GridLayoutManager(this.mContext, 2));
        searchAdapterFilter = new FastSearchAdapter();
        mGridViewFilter.setAdapter(searchAdapterFilter);
        mGridViewFilter.setSpacingWithMargins(dp(12), dp(14));
        searchAdapterFilter.setOnItemClickListener(new BaseQuickAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(BaseQuickAdapter adapter, View view, int position) {
                FastClickCheckUtil.check(view);
                Movie.Video video = searchAdapterFilter.getData().get(position);
                if (video != null) {
                    try {
                        if (searchExecutorService != null) {
                            pauseRunnable = searchExecutorService.shutdownNow();
                            searchExecutorService = null;
                            JsLoader.stopAll();
                        }
                    } catch (Throwable th) {
                        th.printStackTrace();
                    }
                    Bundle bundle = new Bundle();
                    bundle.putString("id", video.id);
                    bundle.putString("sourceKey", video.sourceKey);
                    jumpActivity(DetailActivity.class, bundle);
                }
            }
        });

        setLoadSir(llLayout);

        // 分词
        searchWordAdapter = new SearchWordAdapter();
        mGridViewWordFenci = findViewById(R.id.mGridViewWordFenci);
        mGridViewWordFenci.setAdapter(searchWordAdapter);
        mGridViewWordFenci.setLayoutManager(new V7LinearLayoutManager(this.mContext, 0, false));
        searchWordAdapter.setOnItemClickListener(new BaseQuickAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(BaseQuickAdapter adapter, View view, int position) {
                String str = searchWordAdapter.getData().get(position);
                search(str);
            }
        });
        searchWordAdapter.setNewData(new ArrayList<>());
    }

    /** 聚映 0.1.78：源名里的 emoji 会吃掉 2~3 个汉字宽，左栏装不下，展示和匹配都统一去掉 */
    private String stripEmoji(String src) {
        if (src == null) return "";
        StringBuilder sb = new StringBuilder();
        int i = 0;
        while (i < src.length()) {
            char c = src.charAt(i);
            if (Character.isHighSurrogate(c) && i + 1 < src.length()) {
                int cp = Character.toCodePoint(c, src.charAt(i + 1));
                if (isEmojiCodePoint(cp)) {
                    i += 2;
                    continue;
                }
                sb.append(c).append(src.charAt(i + 1));
                i += 2;
                continue;
            }
            if (c == '\uFE0F' || c == '\u200D' || c == '\u20E3' || c == '\uFE0E') {
                i++;
                continue;
            }
            if (c >= 0x2600 && c <= 0x27BF) { // BMP 里的 ☀ ✨ ✔ 这类
                i++;
                continue;
            }
            sb.append(c);
            i++;
        }
        return sb.toString().trim();
    }

    private boolean isEmojiCodePoint(int cp) {
        return (cp >= 0x1F000 && cp <= 0x1FAFF)
                || (cp >= 0x1F1E6 && cp <= 0x1F1FF)   // 区域旗帜
                || (cp >= 0xE0020 && cp <= 0xE007F);  // tag 字符
    }

    /** 聚映 0.1.78：顶栏/底栏外壳绑定 */
    private void bindJyChrome() {
        ImageView back = findViewById(R.id.jyFsBack);
        if (back != null) back.setOnClickListener(v -> backToHome());
        etJyKeyword = findViewById(R.id.etJyKeyword);
        tvJyStat = findViewById(R.id.tvJyStat);
        jyFsAvatar = findViewById(R.id.jyFsAvatar);
        jyFsMode = findViewById(R.id.jyFsMode);
        com.orhanobut.hawk.Hawk.put(com.github.tvbox.osc.util.HawkConfig.FAST_SEARCH_MODE, true);
        if (jyFsMode != null) {
            jyFsMode.setSelected(true);
            jyFsMode.setOnClickListener(v -> switchToNormalSearch());
        }
        TextView clear = findViewById(R.id.tvJyClear);
        if (clear != null) {
            clear.setOnClickListener(v -> {
                if (etJyKeyword != null) {
                    etJyKeyword.setText("");
                    etJyKeyword.requestFocus();
                    showKeyboard(etJyKeyword);
                }
            });
        }
        if (etJyKeyword != null) {
            etJyKeyword.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_SEARCH
                        || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                    String kw = v.getText().toString().trim();
                    if (kw.isEmpty()) {
                        Toast.makeText(FastSearchActivity.this, "请输入关键词", Toast.LENGTH_SHORT).show();
                        return true;
                    }
                    if (jySearching) {
                        Toast.makeText(FastSearchActivity.this, "正在搜索，稍等一下", Toast.LENGTH_SHORT).show();
                        return true;
                    }
                    search(kw);
                    return true;
                }
                return false;
            });
        }
        if (jyFsAvatar != null) {
            refreshFsAvatar();
            jyFsAvatar.setOnClickListener(v -> jumpActivity(HistoryFavActivity.class));
        }
    }

    private void refreshFsAvatar() {
        if (jyFsAvatar == null) return;
        try {
            android.graphics.Bitmap bm = com.github.tvbox.osc.util.AvatarUtil.loadCircle(this, dp(36));
            if (bm != null) {
                jyFsAvatar.setImageBitmap(bm);
            } else {
                jyFsAvatar.setImageResource(R.drawable.jy_avatar_default);
            }
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    /** 聚映 0.1.78：聚合页点胶囊 → 同词切回普通搜索结果页（模式写回 false，本页不留在栈里） */
    private void switchToNormalSearch() {
        try {
            com.orhanobut.hawk.Hawk.put(com.github.tvbox.osc.util.HawkConfig.FAST_SEARCH_MODE, false);
            String kw = etJyKeyword == null ? "" : etJyKeyword.getText().toString().trim();
            Intent it = new Intent(this, SearchActivity.class);
            if (!kw.isEmpty()) it.putExtra("title", kw);
            startActivity(it);
            finish();
            com.github.tvbox.osc.util.JoyingLog.log("搜索", "聚合页→普通搜索 kw=「" + kw + "」");
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    /** 聚映 0.1.78：聚合页没有上一级页面可回，统一回主界面 */
    private void backToHome() {
        try {
            Intent it = new Intent(this, HomeActivity.class);
            it.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(it);
        } catch (Throwable th) {
            th.printStackTrace();
        }
        finish();
    }

    @Override
    public void onBackPressed() {
        backToHome();
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void showKeyboard(View v) {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(v, InputMethodManager.SHOW_IMPLICIT);
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    private void hideKeyboard(View v) {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    /** 左侧源胶囊选中态：直接刷可见子 View，避免 notifyDataSetChanged 触发焦点回弹 */
    private void markSelectedSite(String name) {
        if (spListAdapter != null) spListAdapter.setSelectedName(name);
        if (mGridViewWord == null) return;
        for (int i = 0; i < mGridViewWord.getChildCount(); i++) {
            View child = mGridViewWord.getChildAt(i);
            if (!(child instanceof TextView)) continue;
            CharSequence txt = ((TextView) child).getText();
            child.setSelected(name != null && txt != null && name.contentEquals(txt));
        }
    }

    private void initViewModel() {
        sourceViewModel = new ViewModelProvider(this).get(SourceViewModel.class);
    }

    private void filterResult(String spName) {
        markSelectedSite(spName);
        if (spName != null && spName.contentEquals(getString(R.string.fs_show_all))) {
            mGridView.setVisibility(View.VISIBLE);
            mGridViewFilter.setVisibility(View.GONE);
            return;
        }
        String key = spNames.get(spName);
        if (key == null || key.isEmpty()) return;

        if (searchFilterKey == key) return;
        searchFilterKey = key;

        List<Movie.Video> list = resultVods.get(key);
        searchAdapterFilter.setNewData(list);
        mGridView.setVisibility(View.GONE);
        mGridViewFilter.setVisibility(View.VISIBLE);
    }

    private void fenci() {
        if (!quickSearchWord.isEmpty()) return; // 如果经有分词了，不再进行二次分词
        // 分词
        OkGo.<String>get("https://api.yesapi.cn/?service=App.Scws.GetWords&text=" + searchTitle + "&app_key=CEE4B8A091578B252AC4C92FB4E893C3&sign=CB7602F3AC922808AF5D475D8DA33302")
                .tag("fenci")
                .execute(new AbsCallback<String>() {
                    @Override
                    public String convertResponse(okhttp3.Response response) throws Throwable {
                        if (response.body() != null) {
                            return response.body().string();
                        } else {
                            throw new IllegalStateException("网络请求错误");
                        }
                    }

                    @Override
                    public void onSuccess(Response<String> response) {
                        String json = response.body();
                        quickSearchWord.clear();
                        try {
                            JsonObject resJson = JsonParser.parseString(json).getAsJsonObject();
                            JsonElement wordsJson = resJson.get("data").getAsJsonObject().get("words");

                            for (JsonElement je : wordsJson.getAsJsonArray()) {
                                quickSearchWord.add(je.getAsJsonObject().get("word").getAsString());
                            }
                        } catch (Throwable th) {
                            th.printStackTrace();
                        }
                        quickSearchWord.add(searchTitle);
                        EventBus.getDefault().post(new RefreshEvent(RefreshEvent.TYPE_QUICK_SEARCH_WORD, quickSearchWord));
                    }

                    @Override
                    public void onError(Response<String> response) {
                        super.onError(response);
                    }
                });
    }

    private void initCheckedSourcesForSearch() {
        mCheckSources = SearchHelper.getSourcesForSearch();
    }

    private void initData() {
        initCheckedSourcesForSearch();
        Intent intent = getIntent();
        if (intent != null && intent.hasExtra("title")) {
            String title = intent.getStringExtra("title");
            if (etJyKeyword != null) etJyKeyword.setText(title);
            showLoading();
            search(title);
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void server(ServerEvent event) {
        if (event.type == ServerEvent.SERVER_SEARCH) {
            String title = (String) event.obj;
            showLoading();
            search(title);
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void refresh(RefreshEvent event) {
        if (mSearchTitle != null) {
//            mSearchTitle.setText(String.format(getString(R.string.fs_results) + " : %d/%d", finishedCount, spNames.size()));
            finishedCount = searchAdapter.getData().size();
            mSearchTitle.setText(String.format(getString(R.string.fs_results) + " : %d", finishedCount));
            if (tvJyStat != null) {
                int sources = spNames == null ? 0 : spNames.size();
                tvJyStat.setText(finishedCount + " 条 · 已聚合 " + sources + " 个数据源");
            }
        }
        if (event.type == RefreshEvent.TYPE_SEARCH_RESULT) {
            try {
                searchData(event.obj == null ? null : (AbsXml) event.obj);
            } catch (Exception e) {
                searchData(null);
            }
        } else if (event.type == RefreshEvent.TYPE_QUICK_SEARCH_WORD) {
            if (event.obj != null) {
                List<String> data = (List<String>) event.obj;
                searchWordAdapter.setNewData(data);
            }
        }
    }

    private void search(String title) {
        if (title == null) return;
        title = title.trim();
        if (title.isEmpty()) return;
        cancel();
        jySearching = true;
        if (etJyKeyword != null && !title.contentEquals(etJyKeyword.getText().toString().trim())) {
            etJyKeyword.setText(title);
        }
        if (etJyKeyword != null) hideKeyboard(etJyKeyword);
        showLoading();
        this.searchTitle = title;
        // 聚映 0.1.78i：与普通搜索页同口径——源站只收主标题，季期号留在本地做打分
        String[] tk = JyNameMatch.tokens(title);
        this.jySourceKey = (tk[0] != null && tk[0].length() >= 2) ? tk[0] : title;
        com.github.tvbox.osc.util.JoyingLog.log("搜索", "聚合开始「" + title + "」发源关键词=「" + jySourceKey + "」");

        // 先停掉上一轮的检索线程和 JS，再清状态，避免两次搜索的结果互相串
        try {
            if (searchExecutorService != null) {
                searchExecutorService.shutdownNow();
                searchExecutorService = null;
                JsLoader.stopAll();
            }
        } catch (Throwable th) {
            th.printStackTrace();
        }
        pauseRunnable = null;
        quickSearchWord.clear();
        jyShown.clear();

        mGridView.setVisibility(View.INVISIBLE);
        mGridViewFilter.setVisibility(View.GONE);
        searchAdapter.setNewData(new ArrayList<>());
        searchAdapterFilter.setNewData(new ArrayList<>());

        spListAdapter.reset();
        spListAdapter.setSelectedName(null);
        spListAdapter.setNewData(new ArrayList<>());
        resultVods.clear();
        searchFilterKey = "";
        isFilterMode = false;
        spNames.clear();
        finishedCount = 0;
        markSelectedSite(null);
        if (tvJyStat != null) tvJyStat.setText("正在搜索…");

        fenci();
        searchResult();
    }

    private ExecutorService searchExecutorService = null;
    private final AtomicInteger allRunCount = new AtomicInteger(0);

    private void searchResult() {
        try {
            if (searchExecutorService != null) {
                searchExecutorService.shutdownNow();
                searchExecutorService = null;
                JsLoader.stopAll();
            }
        } catch (Throwable th) {
            th.printStackTrace();
        } finally {
            searchAdapter.setNewData(new ArrayList<>());
            searchAdapterFilter.setNewData(new ArrayList<>());
            allRunCount.set(0);
        }
        searchExecutorService = Executors.newFixedThreadPool(5);
        List<SourceBean> allSources = new ArrayList<>();
        // 聚映 0.1.78：配置为空 / 首页源为空时这里曾经会塞进 null，
        // 后面的 bean.isSearchable() 直接 NPE 闪退，这里逐层判空再收口
        SourceBean home = null;
        try {
            if (ApiConfig.get() != null) {
                if (ApiConfig.get().getSourceBeanList() != null) {
                    allSources.addAll(ApiConfig.get().getSourceBeanList());
                }
                home = ApiConfig.get().getHomeSourceBean();
            }
        } catch (Throwable th) {
            th.printStackTrace();
        }

        // 聚映 0.1.78i：聚合页也要认范围胶囊（全局 / 默认源 / 自定义范围），
        // 之前一律全源通搜，从「默认源」切过来会突然从 1 个源变几十个源，结果对不上
        String sKey = "";
        try {
            sKey = (String) SettingsUtil.hkGet(HawkConfig.SEARCH_FILTER_KEY, "");
        } catch (Throwable th) {
            th.printStackTrace();
        }
        if (sKey == null) sKey = "";
        boolean homeOnly = "filter__home".equals(sKey);
        SourceBean singleSource = null;
        if (!homeOnly && !sKey.isEmpty()) {
            try {
                singleSource = ApiConfig.get().getSource(sKey);
            } catch (Throwable th) {
                th.printStackTrace();
            }
        }

        List<SourceBean> searchRequestList;
        boolean homeSearchable = home != null;
        if (home != null) {
            try {
                homeSearchable = home.isSearchable();
            } catch (Throwable ignored) {
            }
        }
        if (homeOnly && homeSearchable) {
            searchRequestList = new ArrayList<>();
            searchRequestList.add(home);
        } else if (singleSource != null) {
            searchRequestList = new ArrayList<>();
            searchRequestList.add(singleSource);
        } else {
            // 全局：原列表 + 首页源置顶；默认源不可搜时也退化成全局，与普通页一致
            searchRequestList = allSources;
            if (home != null) {
                searchRequestList.remove(home);
                searchRequestList.add(0, home);
            }
        }

        ArrayList<String> siteKey = new ArrayList<>();
        ArrayList<String> hots = new ArrayList<>();

        spListAdapter.setNewData(hots);
        spListAdapter.addData(getString(R.string.fs_show_all));
        for (SourceBean bean : searchRequestList) {
            if (bean == null) continue;
            String key = bean.getKey();
            if (key == null || key.isEmpty()) continue;
            boolean searchable = true;
            try {
                searchable = bean.isSearchable();
            } catch (Throwable ignored) {
            }
            if (!searchable) {
                continue;
            }
            if (!homeOnly && mCheckSources != null && !mCheckSources.containsKey(key)) {
                continue;
            }
            siteKey.add(key);
            String name = stripEmoji(bean.getName());
            if (name == null || name.isEmpty()) name = stripEmoji(key);
            if (name.isEmpty()) name = key;
            while (this.spNames.containsKey(name)) {
                name = name + "·";
            }
            this.spNames.put(name, key);
            allRunCount.incrementAndGet();
        }
        if (siteKey.isEmpty()) {
            jySearching = false;
            showEmpty();
            if (tvJyStat != null) tvJyStat.setText("没有可用的搜索源");
            return;
        }

        for (String key : siteKey) {
            searchExecutorService.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        sourceViewModel.getSearch(key, jySourceKey);
                    } catch (Exception e) {

                    }
                }
            });
        }
    }

    // 向过滤栏添加有结果的spname
    private String addWordAdapterIfNeed(String key) {
        try {
            String name = "";
            for (String n : spNames.keySet()) {
                String k = spNames.get(n);
                if (k != null && k.equals(key)) {
                    name = n;
                }
            }
            if (name.isEmpty()) return key;

            List<String> names = spListAdapter.getData();
            for (int i = 0; i < names.size(); ++i) {
                if (name.equals(names.get(i))) {
                    return key;
                }
            }

            spListAdapter.addData(name);
            return key;
        } catch (Exception e) {
            return key;
        }
    }

    private void searchData(AbsXml absXml) {
        String lastSourceKey = "";

        if (absXml != null && absXml.movie != null && absXml.movie.videoList != null && absXml.movie.videoList.size() > 0) {
            // 聚映 0.1.78i：与普通搜索页同口径——和关键词无关的结果直接丢，
            // 之前是源站吐什么就全塞什么，「短剧｜小猫」这类按单字模糊命中的源
            // 能把「假面危情」「我本将心向明月」全推上来，看着就是"搜的东西完全不相关"
            final String[] tk = JyNameMatch.tokens(searchTitle);
            final List<Movie.Video> data = new ArrayList<>();
            for (Movie.Video video : absXml.movie.videoList) {
                if (video == null || video.name == null) continue;
                if (!searchTitle.isEmpty() && JyNameMatch.score(video.name, tk) <= 0) continue;
                String dedupeKey = JyNameMatch.norm(video.name) + "|" + video.sourceKey;
                if (!jyShown.add(dedupeKey)) continue;
                data.add(video);
                if (!resultVods.containsKey(video.sourceKey)) {
                    resultVods.put(video.sourceKey, new ArrayList<Movie.Video>());
                }
                resultVods.get(video.sourceKey).add(video);
                if (video.sourceKey != lastSourceKey) {
                    lastSourceKey = this.addWordAdapterIfNeed(video.sourceKey);
                }
            }

            if (!data.isEmpty()) {
                // 本批按相关度从高到低插入，避免「命中主标题的」被弱匹配压在下面
                java.util.Collections.sort(data, new java.util.Comparator<Movie.Video>() {
                    @Override
                    public int compare(Movie.Video a, Movie.Video b) {
                        return Integer.compare(JyNameMatch.score(b.name, tk), JyNameMatch.score(a.name, tk));
                    }
                });
                if (searchAdapter.getData().size() > 0) {
                    searchAdapter.addData(data);
                } else {
                    showSuccess();
                    if (!isFilterMode)
                        mGridView.setVisibility(View.VISIBLE);
                    searchAdapter.setNewData(data);
                }
            }
        }

        int count = allRunCount.decrementAndGet();
        if (count <= 0) {
            jySearching = false;
            if (searchAdapter.getData().size() <= 0) {
                showEmpty();
            }
            cancel();
        }
    }

    private void cancel() {
        OkGo.getInstance().cancelTag("search");
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        cancel();
        try {
            if (searchExecutorService != null) {
                searchExecutorService.shutdownNow();
                searchExecutorService = null;
                JsLoader.stopAll();
            }
        } catch (Throwable th) {
            th.printStackTrace();
        }
        EventBus.getDefault().unregister(this);
    }
}
