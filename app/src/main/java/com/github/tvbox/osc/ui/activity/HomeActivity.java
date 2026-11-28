package com.github.tvbox.osc.ui.activity;

import android.Manifest;
import android.content.Context;
import android.animation.Animator;
import android.animation.AnimatorSet;
import android.animation.IntEvaluator;
import android.animation.ObjectAnimator;
import android.annotation.SuppressLint;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.Resources;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Bundle;
import com.github.tvbox.osc.util.AvatarUtil;
import android.content.IntentFilter;
import android.content.BroadcastReceiver;
import android.os.Handler;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.view.animation.BounceInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager.widget.ViewPager;

import com.github.tvbox.osc.R;
import com.github.tvbox.osc.api.ApiConfig;
import com.github.tvbox.osc.base.App;
import com.github.tvbox.osc.base.BaseActivity;
import com.github.tvbox.osc.base.BaseLazyFragment;
import com.github.tvbox.osc.bean.AbsSortXml;
import com.github.tvbox.osc.bean.MovieSort;
import com.github.tvbox.osc.bean.SourceBean;
import com.github.tvbox.osc.event.RefreshEvent;
import com.github.tvbox.osc.server.ControlManager;
import com.github.tvbox.osc.ui.adapter.HomePageAdapter;
import com.github.tvbox.osc.ui.adapter.SelectDialogAdapter;
import com.github.tvbox.osc.ui.adapter.SortAdapter;
import com.github.tvbox.osc.ui.dialog.SelectDialog;
import com.github.tvbox.osc.ui.dialog.TipDialog;
import com.github.tvbox.osc.ui.fragment.GridFragment;
import com.github.tvbox.osc.ui.fragment.UserFragment;
import com.github.tvbox.osc.ui.tv.widget.DefaultTransformer;
import com.github.tvbox.osc.ui.tv.widget.FixedSpeedScroller;
import com.github.tvbox.osc.ui.tv.widget.NoScrollViewPager;
import com.github.tvbox.osc.ui.tv.widget.ViewObj;
import com.github.tvbox.osc.util.AppManager;
import com.github.tvbox.osc.util.DefaultConfig;
import com.github.tvbox.osc.util.FastClickCheckUtil;
import com.github.tvbox.osc.util.FileUtils;
import com.github.tvbox.osc.util.HawkConfig;
import com.github.tvbox.osc.util.LOG;
import com.github.tvbox.osc.util.MD5;
import com.github.tvbox.osc.viewmodel.SourceViewModel;
import com.orhanobut.hawk.Hawk;
import com.owen.tvrecyclerview.widget.TvRecyclerView;
import com.owen.tvrecyclerview.widget.V7GridLayoutManager;
import com.owen.tvrecyclerview.widget.V7LinearLayoutManager;

import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.lang.reflect.Field;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;

import me.jessyan.autosize.utils.AutoSizeUtils;

public class HomeActivity extends BaseActivity {

    private static final int REQ_HISTORY_FAV = 2001;

    // takagen99: Added to allow read string
    private static Resources res;

    private View currentView;
    private LinearLayout topLayout;
    private LinearLayout contentLayout;
    private ImageView ivHomeAvatar;
    private View jySearchBox;
    private LinearLayout jyFilterPanel;
    private int jyFilterPanelTag = -1;
    private TvRecyclerView jyAutoHideGrid;
    private android.view.View.OnTouchListener jyAutoHideTouch;
    private androidx.recyclerview.widget.RecyclerView.OnScrollListener jyAutoHideScroll;
    private android.widget.LinearLayout tabHome, tabMe;
    private BroadcastReceiver avatarReceiver;
    private TextView tvName;
    private ImageView tvWifi;
    private ImageView tvFind;
    private ImageView tvStyle;
    private ImageView tvDraw;
    private ImageView tvMenu;
    private TextView tvDate;
    private TvRecyclerView mGridView;
    private NoScrollViewPager mViewPager;
    private boolean pageListenerAdded = false;
    /** 聚映：当前是否处于「没有影视源」的空态（进入个人中心时需临时隐藏遮罩） */
    private boolean jyNoSource = false;
    private SourceViewModel sourceViewModel;
    private SortAdapter sortAdapter;
    private HomePageAdapter pageAdapter;
    private final List<BaseLazyFragment> fragments = new ArrayList<>();
    private boolean isDownOrUp = false;
    private boolean sortChange = false;
    private int currentSelected = 0;
    /** 聚映 0.1.78：最近一次浏览的分类页（进「我的」不覆盖），回首页时还原到这里 */
    private int lastBrowsePage = 0;
    private int sortFocused = 0;
    public View sortFocusView = null;
    private final Handler mHandler = new Handler();
    private long mExitTime = 0;
    private final Runnable mRunnable = new Runnable() {
        @SuppressLint({"DefaultLocale", "SetTextI18n"})
        @Override
        public void run() {
            Date date = new Date();
            @SuppressLint("SimpleDateFormat")
			//修改时间分隔符
            SimpleDateFormat timeFormat = new SimpleDateFormat(getString(R.string.hm_date1) + " | " + getString(R.string.hm_date2));
            tvDate.setText(timeFormat.format(date));
            mHandler.postDelayed(this, 1000);
        }
    };

    @Override
    protected int getLayoutResID() {
        return R.layout.activity_home;
    }

    boolean useCacheConfig = false;

    @Override
    protected void init() {
        // takagen99: Added to allow read string
        res = getResources();

        EventBus.getDefault().register(this);
        ControlManager.get().startServer();
        App.startWebserver();
        com.github.tvbox.osc.util.JoyingLog.log("首页", "启动 版本=" + getString(R.string.app_name));
        initView();
        initViewModel();
        useCacheConfig = false;
        Intent intent = getIntent();
        if (intent != null && intent.getExtras() != null) {
            Bundle bundle = intent.getExtras();
            useCacheConfig = bundle.getBoolean("useCache", false);
        }
        showLastCrash();
        initData();
    }

    /** 聚映 0.1.32：不再弹窗打扰，上次崩溃只写入运行记录 */
    private void showLastCrash() {
        try {
            String crash = com.github.tvbox.osc.util.CrashHandler.readLast(this);
            if (crash == null || crash.isEmpty()) return;
            com.github.tvbox.osc.util.CrashHandler.clear(this);
            com.github.tvbox.osc.util.JoyingLog.log("崩溃", "上次启动崩溃记录：" + crash);
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    // takagen99: Added to allow read string
    public static Resources getRes() {
        // 聚映 0.1.80：进程被重建、HomeActivity 尚未 init 时兜底到 Application 资源
        if (res == null && App.getInstance() != null) res = App.getInstance().getResources();
        return res;
    }

    private void initView() {
        this.topLayout = findViewById(R.id.topLayout);
        this.tvName = findViewById(R.id.tvName);
        this.tvWifi = findViewById(R.id.tvWifi);
        this.tvFind = findViewById(R.id.tvFind);
        this.tvStyle = findViewById(R.id.tvStyle);
        this.tvDraw = findViewById(R.id.tvDrawer);
        this.tvMenu = findViewById(R.id.tvMenu);
        this.tvDate = findViewById(R.id.tvDate);
        this.contentLayout = findViewById(R.id.contentLayout);
        this.mGridView = findViewById(R.id.mGridViewCategory);
        this.mViewPager = findViewById(R.id.mViewPager);
        this.jyFilterPanel = findViewById(R.id.jyFilterPanel);
        this.ivHomeAvatar = findViewById(R.id.ivHomeAvatar);
        this.jySearchBox = findViewById(R.id.searchBox);
        this.tabHome = findViewById(R.id.tabHome);
        this.tabMe = findViewById(R.id.tabMe);
        if (this.ivHomeAvatar != null) {
            this.ivHomeAvatar.setOnClickListener(v -> openHistoryFav());
        }
        if (this.tabHome != null) this.tabHome.setOnClickListener(v -> backToLastBrowse());
        if (this.tabMe != null) this.tabMe.setOnClickListener(v -> openMePage());
        View emptyConfig = findViewById(R.id.tvEmptyConfig);
        if (emptyConfig != null) emptyConfig.setOnClickListener(v -> showApiConfigDialog());
        View importConfig = findViewById(R.id.tvImportConfig);
        if (importConfig != null) importConfig.setOnClickListener(v -> jumpActivity(com.github.tvbox.osc.ui.activity.RestoreActivity.class));
        View searchBox = findViewById(R.id.searchBox);
        if (searchBox != null) searchBox.setOnClickListener(v -> jumpActivity(SearchActivity.class));
        View searchHint = findViewById(R.id.tvSearchHint);
        if (searchHint != null) searchHint.setOnClickListener(v -> jumpActivity(SearchActivity.class));
        this.sortAdapter = new SortAdapter();
        this.mGridView.setLayoutManager(new V7LinearLayoutManager(this.mContext, 0, false));
        this.mGridView.setSpacingWithMargins(0, AutoSizeUtils.dp2px(this.mContext, 10.0f));
        this.mGridView.setAdapter(this.sortAdapter);
        sortAdapter.registerAdapterDataObserver(new RecyclerView.AdapterDataObserver() {
            @Override
            public void onChanged() {
                mGridView.post(() -> {
                    View firstChild = Objects.requireNonNull(mGridView.getLayoutManager()).findViewByPosition(0);
                    if (firstChild != null) {
                        mGridView.setSelectedPosition(0);
                        firstChild.requestFocus();
                    }
                });
            }
        });
        this.mGridView.setOnItemListener(new TvRecyclerView.OnItemListener() {
            public void onItemPreSelected(TvRecyclerView tvRecyclerView, View view, int position) {
                if (view != null && !HomeActivity.this.isDownOrUp) {
                    view.setSelected(false);
                    view.animate().scaleX(1.0f).scaleY(1.0f).setDuration(250).start();
                    TextView textView = view.findViewById(R.id.tvTitle);
                    textView.getPaint().setFakeBoldText(false);
                    textView.setTextColor(HomeActivity.this.getResources().getColor(R.color.jy_chip_text));
                    textView.invalidate();
                    view.findViewById(R.id.tvFilter).setVisibility(View.GONE);
                }
            }

            public void onItemSelected(TvRecyclerView tvRecyclerView, View view, int position) {
                if (view != null) {
                    view.setSelected(true);
                    HomeActivity.this.currentView = view;
                    HomeActivity.this.isDownOrUp = false;
                    HomeActivity.this.sortChange = true;
                    view.animate().scaleX(1.0f).scaleY(1.0f).setInterpolator(new BounceInterpolator()).setDuration(250).start();
                    TextView textView = view.findViewById(R.id.tvTitle);
                    textView.getPaint().setFakeBoldText(true);
                    textView.setTextColor(HomeActivity.this.getResources().getColor(R.color.jy_white));
                    textView.invalidate();
//                    if (!sortAdapter.getItem(position).filters.isEmpty())
//                        view.findViewById(R.id.tvFilter).setVisibility(View.VISIBLE);
                    if (position == -1) {
                        position = 0;
                        HomeActivity.this.mGridView.setSelection(0);
                    }
                    MovieSort.SortData sortData = sortAdapter.getItem(position);
                    if (null != sortData && !sortData.filters.isEmpty()) {
                        showFilterIcon(sortData.filterSelectCount());
                    }
                    HomeActivity.this.sortFocusView = view;
                    HomeActivity.this.sortFocused = position;
                    try {
                        selectTab(null != sortData && "my0".equals(sortData.id) ? 2 : 0);
                    } catch (Throwable ignored) {
                    }
                    mHandler.removeCallbacks(mDataRunnable);
                    mHandler.postDelayed(mDataRunnable, 200);
                }
            }

            @Override
            public void onItemClick(TvRecyclerView parent, View itemView, int position) {
                if (itemView == null) return;
                MovieSort.SortData sd = sortAdapter.getItem(position);
                if (sd != null && sd.filters != null && !sd.filters.isEmpty()) {
                    // 聚映：点主分类即在其正下方展开二级筛选气泡（再点同一胶囊则收起）
                    currentSelected = position;
                    sortFocused = position;
                    if (mViewPager.getCurrentItem() != position) {
                        mViewPager.setCurrentItem(position, false);
                    }
                    toggleFilterPanel(position);
                } else {
                    hideFilterPanel();
                    if (currentSelected == position && position < fragments.size()
                            && fragments.get(position) instanceof UserFragment) {
                        showSiteSwitch();
                    }
                }
            }
        });
        this.mGridView.setOnInBorderKeyEventListener(new TvRecyclerView.OnInBorderKeyEventListener() {
            public boolean onInBorderKeyEvent(int direction, View view) {
                if (direction == View.FOCUS_UP) {
                    BaseLazyFragment baseLazyFragment = fragments.get(sortFocused);
                    if ((baseLazyFragment instanceof GridFragment)) {// 弹出筛选
                        ((GridFragment) baseLazyFragment).forceRefresh();
                    }
                }
                if (direction != View.FOCUS_DOWN) {
                    return false;
                }
                BaseLazyFragment baseLazyFragment = fragments.get(sortFocused);
                if (!(baseLazyFragment instanceof GridFragment)) {
                    return false;
                }
                return !((GridFragment) baseLazyFragment).isLoad();
            }
        });
        // Button : TVBOX >> Delete Cache / Longclick to Refresh Source --
        tvName.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                FastClickCheckUtil.check(v);
                File dir = getCacheDir();
                FileUtils.recursiveDelete(dir);
                dir = getExternalCacheDir();
                FileUtils.recursiveDelete(dir);
                Toast.makeText(HomeActivity.this, getString(R.string.hm_cache_del), Toast.LENGTH_SHORT).show();
                if(dataInitOk && jarInitOk){
                    String cspCachePath = FileUtils.getFilePath()+"/csp/";
                    String jar=ApiConfig.get().getHomeSourceBean().getJar();
                    String jarUrl=!jar.isEmpty()?jar:ApiConfig.get().getSpider();
                    File cspCacheDir = new File(cspCachePath + MD5.string2MD5(jarUrl)+".jar");
                    if (!cspCacheDir.exists()){
                        reloadHome();
                        return;
                    }
                    new Thread(() -> {
                        try {
                            FileUtils.deleteFile(cspCacheDir);
                            ApiConfig.get().clearJarLoader();
                            reloadHome();
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    }).start();
                }
            }
        });
        tvName.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                reloadHome();
                return true;
            }
        });
        // Button : Wifi >> Go into Android Wifi Settings -------------
        tvWifi.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                try {
                    startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS));
                }catch (Exception ignored){
                }
            }
        });
        // Button : Search --------------------------------------------
        tvFind.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                jumpActivity(SearchActivity.class);
            }
        });
        // Button : Style --------------------------------------------
        tvStyle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                try {
                    Hawk.put(HawkConfig.HOME_REC_STYLE, !Hawk.get(HawkConfig.HOME_REC_STYLE, false));
                    if (Hawk.get(HawkConfig.HOME_REC_STYLE, false)) {
                        if (UserFragment.tvHotListForGrid == null || UserFragment.tvHotListForLine == null) return;
                        UserFragment.tvHotListForGrid.setVisibility(View.VISIBLE);
                        UserFragment.tvHotListForLine.setVisibility(View.GONE);
                        Toast.makeText(HomeActivity.this, getString(R.string.hm_style_grid), Toast.LENGTH_SHORT).show();
                        tvStyle.setImageResource(R.drawable.hm_up_down);
                    } else {
                        if (UserFragment.tvHotListForGrid == null || UserFragment.tvHotListForLine == null) return;
                        UserFragment.tvHotListForGrid.setVisibility(View.GONE);
                        UserFragment.tvHotListForLine.setVisibility(View.VISIBLE);
                        Toast.makeText(HomeActivity.this, getString(R.string.hm_style_line), Toast.LENGTH_SHORT).show();
                        tvStyle.setImageResource(R.drawable.hm_left_right);
                    }
                } catch (Exception ex) {
                }
            }
        });
        // Button : Drawer >> To go into App Drawer -------------------
        tvDraw.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                jumpActivity(AppsActivity.class);
            }
        });
        // Button : Settings >> To go into Settings --------------------
        tvMenu.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                jumpActivity(SettingActivity.class);
            }
        });
        // Button : Settings >> To go into App Settings ----------------
        tvMenu.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View view) {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null)));
                return true;
            }
        });
        // Button : Date >> Go into Android Date Settings --------------
        tvDate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                startActivity(new Intent(Settings.ACTION_DATE_SETTINGS));
            }
        });
        setLoadSir(this.contentLayout);
        //mHandler.postDelayed(mFindFocus, 250);
    }
    //站点切换
    public static void homeRecf() {
        int homeRec = Hawk.get(HawkConfig.HOME_REC, -1);
        int limit = 2;
        if (homeRec == limit) homeRec = -1;
        homeRec++;
        Hawk.put(HawkConfig.HOME_REC, homeRec);
    }
    
    public static boolean reHome(Context appContext) {
        Intent intent = new Intent(appContext, HomeActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK);
        Bundle bundle = new Bundle();
        bundle.putBoolean("useCache", true);
        intent.putExtras(bundle);
        appContext.startActivity(intent);
        return true;
    }

    private boolean skipNextUpdate = false;
    /** 聚映 0.1.30：上次已应用到 ViewPager 的分类签名，用于避免同一批分类重复重建（切源时 initData + 800ms 补发会造成两次结果） */
    private String jyAppliedSortSig = null;

    private String jySortSignature(AbsSortXml absXml) {
        try {
            StringBuilder sb = new StringBuilder();
            SourceBean home = ApiConfig.get().getHomeSourceBean();
            sb.append(home == null ? "" : home.getKey());
            if (absXml != null && absXml.classes != null && absXml.classes.sortList != null) {
                sb.append('#').append(absXml.classes.sortList.size());
                for (MovieSort.SortData d : absXml.classes.sortList) {
                    sb.append('|').append(d == null ? "" : d.id);
                }
            } else {
                sb.append("#none");
            }
            return sb.toString();
        } catch (Throwable th) {
            return null;
        }
    }

    private void initViewModel() {
        sourceViewModel = new ViewModelProvider(this).get(SourceViewModel.class);
        sourceViewModel.sortResult.observe(this, new Observer<AbsSortXml>() {
            @Override
            public void onChanged(AbsSortXml absXml) {
                if (skipNextUpdate) {
                    skipNextUpdate = false;
                    return;
                }
                try {
                showSuccess();
                // 聚映 0.1.30：同一源 + 同一批分类已经建过 ViewPager 时直接跳过，避免二次推倒重建
                // （历史现象：切源后 initData 与 800ms 补发各回一次分类，导致 FragmentPagerAdapter 复用旧 Fragment，页面空白）
                String jySig = jySortSignature(absXml);
                if (jySig != null && jySig.equals(jyAppliedSortSig)
                        && mViewPager != null && mViewPager.getAdapter() != null && mViewPager.getAdapter().getCount() > 0) {
                    com.github.tvbox.osc.util.JoyingLog.log("分类", "签名未变，跳过重复重建");
                    return;
                }
                jyAppliedSortSig = jySig;
                if (absXml != null && absXml.classes != null && absXml.classes.sortList != null && !absXml.classes.sortList.isEmpty()) {
                    if (jySortReadyAt <= 0L) {
                        long jyCost = jyBootAt > 0L ? (System.currentTimeMillis() - jyBootAt) : -1L;
                        com.github.tvbox.osc.util.JoyingLog.log("分类", "首屏就绪 " + absXml.classes.sortList.size()
                                + " 个分类，启动后 " + jyCost + "ms");
                    }
                    jySortReadyAt = System.currentTimeMillis();
                } else if (!jyFallbackDone) {
                    // 聚映：订阅源分类拿不到（爬虫超时）时，自动切到内置片库，保证不空转
                    jyFallbackDone = true;
                    try {
                        String homeKey = ApiConfig.get().getHomeSourceBean().getKey();
                        if (!ApiConfig.JY_BUILTIN_KEY.equals(homeKey)) {
                            SourceBean fb = ApiConfig.get().getSource(ApiConfig.JY_BUILTIN_KEY);
                            if (fb != null) {
                                ApiConfig.get().setSourceBean(fb);
                                Toast.makeText(HomeActivity.this, "订阅源响应慢，已切到内置片库", Toast.LENGTH_SHORT).show();
                                sourceViewModel.getSort(fb.getKey());
                                return;
                            }
                        }
                    } catch (Throwable th) {
                        th.printStackTrace();
                    }
                }
                java.util.List<MovieSort.SortData> jyList;
                if (absXml != null && absXml.classes != null && absXml.classes.sortList != null) {
                    jyList = new java.util.ArrayList<>(DefaultConfig.adjustSort(ApiConfig.get().getHomeSourceBean().getKey(), absXml.classes.sortList, true));
                } else {
                    jyList = new java.util.ArrayList<>();
                }
                boolean jyHasMe = false;
                for (MovieSort.SortData d : jyList) {
                    if (d != null && "my0".equals(d.id)) { jyHasMe = true; break; }
                }
                // 聚映：任何数据源都保证有「我的」页，否则底部"我的"点了没反应
                if (!jyHasMe) jyList.add(new MovieSort.SortData("my0", "我的"));
                sortAdapter.setNewData(jyList);
                initViewPager(absXml);
                // takagen99 : Switch to show / hide source title
                SourceBean home = ApiConfig.get().getHomeSourceBean();
                if (HomeShow) {
                    if (home != null && home.getName() != null && !home.getName().isEmpty()) tvName.setText(home.getName());
                        tvName.clearAnimation();
                }
                } catch (Throwable th) {
                    th.printStackTrace();
                }
            }
        });
    }

    private boolean dataInitOk = false;
    private boolean jyFallbackDone = false;
    private final Runnable jySlowHintTask = new Runnable() {
        @Override
        public void run() {
            try {
                if (isFinishing()) return;
                int n = sortAdapter == null ? 0 : sortAdapter.getData().size();
                if (n <= 1) showEmptySource();
            } catch (Throwable th) {
                th.printStackTrace();
            }
        }
    };
    private volatile boolean jarInitOk = false;
    /** 聚映 0.1.75：启动时刻（用于日志里算首屏分类耗时） */
    private long jyBootAt = 0L;
    /** 聚映 0.1.75：内核加载是否已在后台跑，防止重复起线程 */
    private volatile boolean jyJarLoading = false;

    // takagen99 : Switch to show / hide source title
    boolean HomeShow = Hawk.get(HawkConfig.HOME_SHOW_SOURCE, false);

    // takagen99 : Check if network is available
    boolean isNetworkAvailable() {
        ConnectivityManager cm
                = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        NetworkInfo activeNetworkInfo = cm.getActiveNetworkInfo();
        return activeNetworkInfo != null && activeNetworkInfo.isConnectedOrConnecting();
    }

    private void initData() {
        // takagen99: If network available, check connected Wifi or Lan
        if (isNetworkAvailable()) {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            if (cm.getActiveNetworkInfo().getType() == ConnectivityManager.TYPE_WIFI) {
                tvWifi.setImageDrawable(res.getDrawable(R.drawable.hm_wifi));
            } else if (cm.getActiveNetworkInfo().getType() == ConnectivityManager.TYPE_MOBILE) {
                tvWifi.setImageDrawable(res.getDrawable(R.drawable.hm_mobile));
            } else if (cm.getActiveNetworkInfo().getType() == ConnectivityManager.TYPE_ETHERNET) {
                tvWifi.setImageDrawable(res.getDrawable(R.drawable.hm_lan));
            }
        }

        // takagen99: Set Style either Grid or Line
        if (Hawk.get(HawkConfig.HOME_REC_STYLE, false)) {
            tvStyle.setImageResource(R.drawable.hm_up_down);
        } else {
            tvStyle.setImageResource(R.drawable.hm_left_right);
        }

        mGridView.requestFocus();

        if (dataInitOk && jarInitOk) {
            if (ApiConfig.get().getSourceBeanList().isEmpty()) {
                showEmptySource();
                return;
            }
            hideEmptySource();
            sourceViewModel.getSort(ApiConfig.get().getHomeSourceBean().getKey());
            // 聚映 0.1.75：看门狗已在 showLoading 处挂好，这里不再重复
            if (hasPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
                LOG.e("有");
            } else {
                LOG.e("无");
            }
            if (Hawk.get(HawkConfig.HOME_DEFAULT_SHOW, false)) {
                jumpActivity(LivePlayActivity.class);
            }         
            return;
        }
        tvNameAnimation();
        showLoading();
        // 聚映 0.1.75：看门狗提前到这里——内核卡住时也能在 8 秒后落到空态，不再无限转圈
        if (jyBootAt <= 0L) {
            jyBootAt = System.currentTimeMillis();
            com.github.tvbox.osc.util.JoyingLog.log("首页", "开始加载，线程=" + Thread.currentThread().getName());
        }
        mHandler.removeCallbacks(jySlowHintTask);
        mHandler.postDelayed(jySlowHintTask, 8000);
        if (dataInitOk && !jarInitOk) {
            if (!ApiConfig.get().getSpider().isEmpty()) {
                if (jyJarLoading) return;
                jyJarLoading = true;
                final boolean jyUseCache = useCacheConfig;
                // 聚映 0.1.75：内核加载整体挪到后台线程，主线程不再等它
                // （原来主线程同步等 Init，网络一抖动就出现 192893ms 那种整页卡死）
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        com.github.tvbox.osc.util.JoyingLog.log("内核", "后台线程开始加载 线程="
                                + Thread.currentThread().getName());
                        try {
                    ApiConfig.get().loadJar(useCacheConfig, ApiConfig.get().getSpider(), new ApiConfig.LoadConfigCallback() {
                        @Override
                        public void success() {
                            jyJarLoading = false;
                            jarInitOk = true;
                            mHandler.postDelayed(new Runnable() {
                                @Override
                                public void run() {
                                    initData();
                                    // 聚映 0.1.22：保险绳——800ms 后若首页还没分类，直接补发一次分类请求，
                                    // 不再依赖 initData 的内部时序（历史现象：内核好了但 getSort 没发出去）
                                    mHandler.postDelayed(new Runnable() {
                                        @Override
                                        public void run() {
                                            try {
                                                int n = sortAdapter == null ? 0 : sortAdapter.getData().size();
                                                if (n > 1) return;
                                                String key = ApiConfig.get().getHomeSourceBean().getKey();
                                                com.github.tvbox.osc.util.JoyingLog.log("分类", "补发分类请求 " + key);
                                                sourceViewModel.getSort(key);
                                            } catch (Throwable th) {
                                                com.github.tvbox.osc.util.JoyingLog.error("分类", "补发失败 " + th);
                                            }
                                        }
                                    }, 800L);
                                }
                            }, 50);
                        }

                        @Override
                        public void retry() {

                        }

                        @Override
                        public void error(String msg) {
                            jyJarLoading = false;
                            jarInitOk = true;
                            dataInitOk = true;
                            mHandler.postDelayed(new Runnable() {
                                @Override
                                public void run() {
                                    if ("".equals(msg))
                                        Toast.makeText(HomeActivity.this, getString(R.string.hm_notok), Toast.LENGTH_SHORT).show();
                                    else
                                        Toast.makeText(HomeActivity.this, msg, Toast.LENGTH_SHORT).show();
                                    initData();
                                }
                            },50);
                        }
                    });
                        } catch (Throwable th) {
                            jyJarLoading = false;
                            com.github.tvbox.osc.util.JoyingLog.error("内核", "后台加载异常 " + th);
                        }
                    }
                }, "jy-jar-loader").start();
            }
            return;
        }
        ApiConfig.get().loadConfig(useCacheConfig, new ApiConfig.LoadConfigCallback() {
            TipDialog dialog = null;

            @Override
            public void retry() {
                mHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        initData();
                    }
                });
            }

            @Override
            public void success() {
                dataInitOk = true;
                if (ApiConfig.get().getSpider().isEmpty()) {
                    jarInitOk = true;
                }
                mHandler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        initData();
                    }
                }, 50);
            }

            @Override
            public void error(String msg) {
                if (msg.equalsIgnoreCase("-1")) {
                    mHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            dataInitOk = true;
                            jarInitOk = true;
                            initData();
                        }
                    });
                    return;
                }
                if (msg != null && msg.contains("为空")) {
                    mHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            dataInitOk = true;
                            jarInitOk = true;
                            initData();
                        }
                    });
                    return;
                }
                mHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        dialog = new TipDialog(HomeActivity.this, msg, getString(R.string.hm_retry), getString(R.string.hm_cancel), new TipDialog.OnListener() {
                                @Override
                                public void left() {
                                    mHandler.post(new Runnable() {
                                        @Override
                                        public void run() {
                                            initData();
                                            dialog.hide();
                                        }
                                    });
                                }

                                @Override
                                public void right() {
                                    dataInitOk = true;
                                    jarInitOk = true;
                                    mHandler.post(new Runnable() {
                                        @Override
                                        public void run() {
                                            initData();
                                            dialog.hide();
                                        }
                                    });
                                }

                                @Override
                                public void cancel() {
                                    dataInitOk = true;
                                    jarInitOk = true;
                                    mHandler.post(new Runnable() {
                                        @Override
                                        public void run() {
                                            initData();
                                            dialog.hide();
                                        }
                                    });
                                }
                            });
                        if (!dialog.isShowing())
                            dialog.show();
                    }
                });
            }
        }, this);
    }

    private void initViewPager(AbsSortXml absXml) {
        if (!ApiConfig.get().getSourceBeanList().isEmpty()) hideEmptySource();
        // 聚映 0.1.30：重建前先解绑旧 adapter，并把这个 Activity 里上一轮的列表页 Fragment 从 FragmentManager 摘掉。
        // 否则 FragmentPagerAdapter 会按 tag 命中旧实例（android:switcher:<id>:<pos>），把旧 Fragment 重新 attach，
        // 新 new 出来的 GridFragment 永远挂不上去——表现就是「日志有数据、屏幕空白」。
        try {
            if (mViewPager != null && mViewPager.getAdapter() != null) {
                mViewPager.setAdapter(null);
            }
        } catch (Throwable ignored) {
        }
        try {
            java.util.List<androidx.fragment.app.Fragment> jyOld = getSupportFragmentManager().getFragments();
            if (jyOld != null && !jyOld.isEmpty()) {
                androidx.fragment.app.FragmentTransaction ft = getSupportFragmentManager().beginTransaction();
                boolean changed = false;
                for (androidx.fragment.app.Fragment f : new java.util.ArrayList<>(jyOld)) {
                    if (f instanceof GridFragment || f instanceof UserFragment) {
                        ft.remove(f);
                        changed = true;
                    }
                }
                if (changed) ft.commitNowAllowingStateLoss();
                com.github.tvbox.osc.util.JoyingLog.log("分页", "摘除旧列表页 " + jyOld.size() + " 个 Fragment");
            }
        } catch (Throwable th) {
            com.github.tvbox.osc.util.JoyingLog.warn("分页", "摘除旧 Fragment 失败 " + th);
        }
        // 聚映 0.1.25：分类可能被请求两次，重建前先清空，避免页面重复导致内容区空白
        try { fragments.clear(); } catch (Throwable ignored) {}
        if (sortAdapter.getData().isEmpty()) {
            // 聚映：无可用源时也保留一个「我的」页，避免空白
            sortAdapter.setNewData(java.util.Collections.singletonList(new MovieSort.SortData("my0", "我的")));
            showEmptySource();
        }
        if (sortAdapter.getData().size() > 0) {
            for (MovieSort.SortData data : sortAdapter.getData()) {
                if (data.id.equals("my0")) {
                    if (Hawk.get(HawkConfig.HOME_REC, 0) == 1 && absXml != null && absXml.videoList != null && absXml.videoList.size() > 0) {
                        fragments.add(UserFragment.newInstance(absXml.videoList));
                    } else {
                        fragments.add(UserFragment.newInstance(null));
                    }
                } else {
                    fragments.add(GridFragment.newInstance(data));
                }
            }
            pageAdapter = new HomePageAdapter(getSupportFragmentManager(), fragments);
            try {
                Field field = ViewPager.class.getDeclaredField("mScroller");
                field.setAccessible(true);
                FixedSpeedScroller scroller = new FixedSpeedScroller(mContext, new AccelerateInterpolator());
                field.set(mViewPager, scroller);
                scroller.setmDuration(300);
            } catch (Exception e) {
            }
            mViewPager.setPageTransformer(true, new DefaultTransformer());
            mViewPager.setAdapter(pageAdapter);
            if (!pageListenerAdded) {
                pageListenerAdded = true;
                mViewPager.addOnPageChangeListener(new androidx.viewpager.widget.ViewPager.OnPageChangeListener() {
                    @Override
                    public void onPageScrolled(int position, float positionOffset, int positionOffsetPixels) {
                    }

                    @Override
                    public void onPageSelected(int position) {
                        applyPageChrome(position);
                        rememberBrowsePage(position);
                        selectSortChip(position);
                    }

                    @Override
                    public void onPageScrollStateChanged(int state) {
                    }
                });
            }
            if (currentSelected >= fragments.size()) currentSelected = 0;
            mViewPager.setCurrentItem(currentSelected, false);
            applyPageChrome(currentSelected);
            com.github.tvbox.osc.util.JoyingLog.log("分页", "重建完成 页数=" + fragments.size() + " 当前=" + currentSelected);
            // 聚映 0.1.30 诊断：400ms 后看当前页到底挂上了哪个 Fragment、子视图有没有布局出来
            mViewPager.postDelayed(new Runnable() {
                @Override
                public void run() {
                    try {
                        int cnt = fragments.size();
                        String info = "vp高=" + mViewPager.getHeight() + " 可见=" + (mViewPager.getVisibility() == android.view.View.VISIBLE ? 1 : 0)
                                + " 页数=" + cnt + " 当前=" + currentSelected;
                        if (currentSelected >= 0 && currentSelected < cnt) {
                            androidx.fragment.app.Fragment f = fragments.get(currentSelected);
                            android.view.View fv = f == null ? null : f.getView();
                            info += " frag=" + (f == null ? "null" : f.getClass().getSimpleName() + "@" + Integer.toHexString(f.hashCode()))
                                    + " fv=" + (fv == null ? "null" : fv.getWidth() + "x" + fv.getHeight())
                                    + " 列表子项=" + (fv == null ? -1 : countGridChildren(fv));
                        }
                        com.github.tvbox.osc.util.JoyingLog.log("分页", "400ms 检查 " + info);
                    } catch (Throwable th) {
                        com.github.tvbox.osc.util.JoyingLog.warn("分页", "400ms 检查失败 " + th);
                    }
                }
            }, 400L);
        }
    }

    private int countGridChildren(android.view.View v) {
        try {
            android.view.View gv = v.findViewById(R.id.mGridView);
            if (gv instanceof android.view.ViewGroup) {
                return ((android.view.ViewGroup) gv).getChildCount();
            }
        } catch (Throwable ignored) {
        }
        return -1;
    }

    /** 聚映：切到「我的」页时隐藏首页那排分类胶囊，其它页恢复 */
    private void applyPageChrome(int position) {
        try {
            boolean isMe = position >= 0 && sortAdapter != null && position < sortAdapter.getData().size()
                    && "my0".equals(sortAdapter.getData().get(position).id);
            if (topLayout != null) {
                topLayout.setVisibility(isMe ? View.GONE : View.VISIBLE);
                if (!isMe) {
                    topLayout.setAlpha(1.0f);
                    ViewGroup.LayoutParams tlp = topLayout.getLayoutParams();
                    tlp.height = AutoSizeUtils.dp2px(mContext, 60.0f);
                    topLayout.setLayoutParams(tlp);
                }
            }
            // 聚映 0.1.58：没有影视源时也要能进个人中心，切到「我的」页先收起空态遮罩，回列表页再恢复
            View empty = findViewById(R.id.jyEmptyState);
            if (empty != null) {
                if (isMe) {
                    empty.setVisibility(View.GONE);
                } else if (jyNoSource) {
                    empty.bringToFront();
                    empty.setVisibility(View.VISIBLE);
                }
            }
            if (jySearchBox != null) jySearchBox.setVisibility(isMe ? View.GONE : View.VISIBLE);
            if (ivHomeAvatar != null) ivHomeAvatar.setVisibility(isMe ? View.GONE : View.VISIBLE);
            // 聚映 0.1.61：无源时内容区只有空态提示，把分页藏起来，避免底下残留的个人中心透出来
            if (jyNoSource && mViewPager != null) {
                mViewPager.setVisibility(isMe ? View.VISIBLE : View.GONE);
            }
            if (mGridView != null) {
                mGridView.setVisibility(isMe ? View.GONE : View.VISIBLE);
                android.view.ViewGroup.LayoutParams lp = mGridView.getLayoutParams();
                lp.height = isMe ? 0 : android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
                mGridView.setLayoutParams(lp);
            }
            selectTab(isMe ? 2 : 0);
            hideFilterPanel();
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    /** 聚映：展开/收起主分类胶囊下方的二级筛选气泡 */
    private void toggleFilterPanel(int position) {
        try {
            if (jyFilterPanel == null) return;
            if (jyFilterPanel.getVisibility() == View.VISIBLE && jyFilterPanelTag == position) {
                hideFilterPanel();
                return;
            }
            if (position < 0 || position >= fragments.size()) return;
            BaseLazyFragment f = fragments.get(position);
            if (!(f instanceof GridFragment)) {
                hideFilterPanel();
                return;
            }
            jyFilterPanel.removeAllViews();
            ((GridFragment) f).buildFilterPanel(jyFilterPanel);
            if (jyFilterPanel.getChildCount() <= 0) {
                hideFilterPanel();
                return;
            }
            jyFilterPanel.setVisibility(View.VISIBLE);
            jyFilterPanelTag = position;
            jyBindAutoHide(f);
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    /** 聚映：列表上滑或点击空白（列表区域）时自动收起二级筛选面板 */
    private void jyBindAutoHide(BaseLazyFragment fragment) {
        jyUnbindAutoHide();
        if (!(fragment instanceof GridFragment)) return;
        final TvRecyclerView gv = ((GridFragment) fragment).getJyGridView();
        if (gv == null) return;
        jyAutoHideGrid = gv;
        jyAutoHideTouch = (v, event) -> {
            if (event.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) {
                hideFilterPanel();
            }
            return false;
        };
        jyAutoHideScroll = new androidx.recyclerview.widget.RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(androidx.recyclerview.widget.RecyclerView rv, int dx, int dy) {
                if (dx != 0 || dy != 0) {
                    rv.post(HomeActivity.this::hideFilterPanel);
                }
            }
        };
        gv.setOnTouchListener(jyAutoHideTouch);
        gv.addOnScrollListener(jyAutoHideScroll);
    }

    private void jyUnbindAutoHide() {
        try {
            if (jyAutoHideGrid != null) {
                if (jyAutoHideTouch != null) jyAutoHideGrid.setOnTouchListener(null);
                if (jyAutoHideScroll != null) jyAutoHideGrid.removeOnScrollListener(jyAutoHideScroll);
            }
        } catch (Throwable ignored) {
        }
        jyAutoHideGrid = null;
        jyAutoHideTouch = null;
        jyAutoHideScroll = null;
    }

    private void hideFilterPanel() {
        try {
            jyUnbindAutoHide();
            if (jyFilterPanel == null) return;
            if (jyFilterPanel.getVisibility() != View.GONE) {
                jyFilterPanel.setVisibility(View.GONE);
                jyFilterPanel.removeAllViews();
            }
            jyFilterPanelTag = -1;
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onBackPressed() {
        //打断加载
        if(isLoading()){
            refreshEmpty();
            return;
        }
        // 如果处于 VOD 删除模式，则退出该模式并刷新界面
        if (HawkConfig.hotVodDelete) {
            HawkConfig.hotVodDelete = false;
            if (UserFragment.homeHotVodAdapter != null) UserFragment.homeHotVodAdapter.notifyDataSetChanged();
            return;
        }

        // 检查 fragments 状态
        if (this.fragments.size() <= 0 || this.sortFocused >= this.fragments.size() || this.sortFocused < 0) {
            doExit();
            return;
        }

        BaseLazyFragment baseLazyFragment = this.fragments.get(this.sortFocused);
        if (baseLazyFragment instanceof GridFragment) {
            GridFragment grid = (GridFragment) baseLazyFragment;
            // 如果当前 Fragment 能恢复之前保存的 UI 状态，则直接返回
            if (grid.restoreView()) {
                return;
            }
            // 如果 sortFocusView 存在且没有获取焦点，则请求焦点
            if (this.sortFocusView != null && !this.sortFocusView.isFocused()) {
                this.sortFocusView.requestFocus();
            }
            // 如果当前不是第一个界面，则将列表设置到第一项
            else if (this.sortFocused != 0) {
                this.mGridView.setSelection(0);
            } else {
                doExit();
            }
        } else if (baseLazyFragment instanceof UserFragment && UserFragment.tvHotListForGrid != null && UserFragment.tvHotListForGrid.canScrollVertically(-1)) {
            // 如果 UserFragment 列表可以向上滚动，则滚动到顶部
            UserFragment.tvHotListForGrid.scrollToPosition(0);
            this.mGridView.setSelection(0);
        } else {
            doExit();
        }
    }


    /** 聚映：打开「历史 / 收藏」页 */
    private void openHistoryFav() {
        try {
            Intent it = new Intent(this, HistoryFavActivity.class);
            startActivityForResult(it, REQ_HISTORY_FAV);
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    /** 聚映：跳到「我的」页（分类行不再展示「我的」，因此直接切页） */
    private void openMePage() {
        try {
            int index = -1;
            for (int i = 0; i < sortAdapter.getData().size(); i++) {
                MovieSort.SortData d = sortAdapter.getData().get(i);
                if (d != null && "my0".equals(d.id)) {
                    index = i;
                    break;
                }
            }
            int total = sortAdapter == null ? 0 : sortAdapter.getData().size();
            com.github.tvbox.osc.util.JoyingLog.log("我的", "打开个人中心 index=" + index + " 共" + total + "项");
            if (index < 0) {
                // 聚映 0.1.24：没有「我的」分类项时不再静默无反应，直接切到最后一页（末尾就是个人中心）
                int cnt = mViewPager == null || mViewPager.getAdapter() == null ? 0 : mViewPager.getAdapter().getCount();
                if (cnt > 0) {
                    currentSelected = cnt - 1;
                    sortFocused = cnt - 1;
                    mViewPager.setCurrentItem(cnt - 1, false);
                    applyPageChrome(cnt - 1);
                    selectTab(2);
                    changeTop(true);
                } else {
                    // 聚映 0.1.60：全新安装还没导入订阅源时，分页是空的；这里现场搭一个「我的」页，保证随时随地能进个人中心
                    if (buildMeOnlyPage()) {
                        selectTab(2);
                        changeTop(true);
                        return;
                    }
                    Toast.makeText(this, "片库还没加载好，稍后再点「我的」", Toast.LENGTH_SHORT).show();
                }
                return;
            }
            currentSelected = index;
            sortFocused = index;
            if (mViewPager != null && mViewPager.getAdapter() != null) {
                mViewPager.setCurrentItem(index, false);
            }
            // 聚映 0.1.62：本来就停在这一页时 setCurrentItem 不会回调 onPageSelected，
            // 无源场景下分页还被空态藏成 GONE，必须主动刷一次页面显隐，否则第二次点「我的」毫无反应
            applyPageChrome(index);
            selectTab(2);
            changeTop(true);
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    /** 聚映 0.1.60：没有可用源时分页是空的，单独构建一个只有「我的」的分页，保证个人中心随时可达 */
    private boolean buildMeOnlyPage() {
        try {
            if (sortAdapter == null || mViewPager == null) return false;
            sortAdapter.setNewData(java.util.Collections.singletonList(new MovieSort.SortData("my0", "我的")));
            fragments.clear();
            fragments.add(UserFragment.newInstance(null));
            pageAdapter = new HomePageAdapter(getSupportFragmentManager(), fragments);
            mViewPager.setAdapter(pageAdapter);
            if (!pageListenerAdded) {
                pageListenerAdded = true;
                mViewPager.addOnPageChangeListener(new androidx.viewpager.widget.ViewPager.OnPageChangeListener() {
                    @Override
                    public void onPageScrolled(int position, float positionOffset, int positionOffsetPixels) {
                    }

                    @Override
                    public void onPageSelected(int position) {
                        applyPageChrome(position);
                    }

                    @Override
                    public void onPageScrollStateChanged(int state) {
                    }
                });
            }
            currentSelected = 0;
            sortFocused = 0;
            mViewPager.setCurrentItem(0, false);
            applyPageChrome(0);
            com.github.tvbox.osc.util.JoyingLog.log("我的", "无源兜底：单独构建个人中心页");
            return true;
        } catch (Throwable th) {
            com.github.tvbox.osc.util.JoyingLog.warn("我的", "构建个人中心页失败 " + th);
            return false;
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_HISTORY_FAV) {
            if (resultCode == HistoryFavActivity.RESULT_OPEN_ME) {
                openMePage();
            } else {
                backToLastBrowse();
            }
        }
    }

    /** 聚映：从个人中心返回首页（回到上次浏览的分类页） */
    public void backToHome() {
        backToLastBrowse();
    }

    /** 聚映 0.1.78：记住最近浏览的分类页；个人中心（my0）不算 */
    private void rememberBrowsePage(int index) {
        try {
            if (index < 0) return;
            if (isMePage(index)) return;
            lastBrowsePage = index;
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    private boolean isMePage(int index) {
        try {
            if (sortAdapter == null || index < 0 || index >= sortAdapter.getData().size()) return false;
            MovieSort.SortData d = sortAdapter.getData().get(index);
            return d != null && "my0".equals(d.id);
        } catch (Throwable th) {
            return false;
        }
    }

    /** 聚映 0.1.78：回首页统一落点——上次浏览的分类页，越界/指向个人中心则回落第 0 页 */
    private int resolveBrowsePage() {
        int cnt = (mViewPager == null || mViewPager.getAdapter() == null) ? 0 : mViewPager.getAdapter().getCount();
        int target = lastBrowsePage;
        if (target < 0 || target >= cnt || isMePage(target)) target = 0;
        if (cnt <= 0) target = 0;
        return target;
    }

    private void backToLastBrowse() {
        try {
            selectTab(0);
            int target = resolveBrowsePage();
            currentSelected = target;
            sortFocused = target;
            int cnt = (mViewPager == null || mViewPager.getAdapter() == null) ? 0 : mViewPager.getAdapter().getCount();
            if (cnt > 0) mViewPager.setCurrentItem(target, false);
            applyPageChrome(target);
            changeTop(false);
            hideFilterPanel();
            selectSortChip(target);
            if (jyNoSource && sortAdapter != null && sortAdapter.getData().size() <= 1) {
                applyPageChrome(-1);
                showEmptySource();
            }
            com.github.tvbox.osc.util.JoyingLog.log("分页", "回首页→第" + target + "页（上次浏览=" + lastBrowsePage + "）");
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    /** 聚映 0.1.78：把高亮打到第 position 个分类胶囊上（不依赖焦点，回首页/滑动换页都靠它兜） */
    private void selectSortChip(int position) {
        try {
            if (mGridView == null || sortAdapter == null || position < 0) return;
            if (position >= sortAdapter.getData().size()) return;
            MovieSort.SortData sd0 = sortAdapter.getData().get(position);
            if (sd0 != null && "my0".equals(sd0.id)) return;
            final Runnable paint = new Runnable() {
                @Override
                public void run() {
                    try {
                        if (mGridView == null || mGridView.getChildCount() <= 0) return;
                        for (int i = 0; i < mGridView.getChildCount(); i++) {
                            View child = mGridView.getChildAt(i);
                            if (child == null) continue;
                            int p = mGridView.getChildAdapterPosition(child);
                            if (p == position) continue;
                            child.setSelected(false);
                            TextView tv0 = child.findViewById(R.id.tvTitle);
                            if (tv0 != null) {
                                tv0.getPaint().setFakeBoldText(false);
                                tv0.setTextColor(getResources().getColor(R.color.jy_chip_text));
                                tv0.invalidate();
                            }
                            View fil = child.findViewById(R.id.tvFilter);
                            if (fil != null) fil.setVisibility(View.GONE);
                        }
                        androidx.recyclerview.widget.RecyclerView.ViewHolder vh =
                                mGridView.findViewHolderForAdapterPosition(position);
                        View target = vh == null ? null : vh.itemView;
                        if (target == null) {
                            mGridView.setSelection(position);
                            return;
                        }
                        target.setSelected(true);
                        currentView = target;
                        sortFocusView = target;
                        sortFocused = position;
                        TextView tv = target.findViewById(R.id.tvTitle);
                        if (tv != null) {
                            tv.getPaint().setFakeBoldText(true);
                            tv.setTextColor(getResources().getColor(R.color.jy_white));
                            tv.invalidate();
                        }
                        MovieSort.SortData sd = sortAdapter.getData().get(position);
                        if (sd != null && sd.filters != null && !sd.filters.isEmpty()) {
                            showFilterIcon(sd.filterSelectCount());
                        }
                    } catch (Throwable th) {
                        th.printStackTrace();
                    }
                }
            };
            mGridView.post(paint);
            // 刚从 GONE 恢复时首帧还取不到 ViewHolder，再补一次
            mGridView.postDelayed(paint, 260);
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    /** 聚映：底部 tab（0 首页 / 2 我的） */
    private void selectTab(int which) {
        if (tabHome != null) tabHome.setSelected(which == 0);
        if (tabMe != null) tabMe.setSelected(which == 2);
    }

    private void refreshHomeAvatar() {
        if (ivHomeAvatar == null) return;
        android.graphics.Bitmap bm = AvatarUtil.loadCircle(this, (int) (36 * getResources().getDisplayMetrics().density));
        if (bm != null) {
            ivHomeAvatar.setImageBitmap(bm);
        } else {
            ivHomeAvatar.setImageResource(R.drawable.jy_avatar_default);
        }
    }

    private void registerAvatarReceiver() {
        if (avatarReceiver != null) return;
        avatarReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, android.content.Intent intent) {
                refreshHomeAvatar();
            }
        };
        try {
            IntentFilter filter = new IntentFilter("com.joying.AVATAR_CHANGED");
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                registerReceiver(avatarReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(avatarReceiver, filter);
            }
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }


    /** 聚映：没有订阅源时的首页空态 */
    private void showEmptySource() {
        jyNoSource = true;
        try {
            View v = findViewById(R.id.jyEmptyState);
            if (v != null) {
                v.bringToFront();
                v.setVisibility(View.VISIBLE);
            }
            showSuccess();
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    private void hideEmptySource() {
        jyNoSource = false;
        try {
            if (mViewPager != null) mViewPager.setVisibility(View.VISIBLE);
            View v = findViewById(R.id.jyEmptyState);
            if (v != null) v.setVisibility(View.GONE);
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    /** 聚映：弹出「配置地址」，填好即重载首页（与原版设置页同一入口） */
    public void openApiDialog() {
        showApiConfigDialog();
    }

    private void showApiConfigDialog() {
        if (isFinishing()) return;
        com.github.tvbox.osc.ui.dialog.ApiDialog dialog = new com.github.tvbox.osc.ui.dialog.ApiDialog(this);
        org.greenrobot.eventbus.EventBus.getDefault().register(dialog);
        dialog.setOnListener(new com.github.tvbox.osc.ui.dialog.ApiDialog.OnListener() {
            @Override
            public void onchange(String api) {
                String oldApi = com.orhanobut.hawk.Hawk.get(HawkConfig.API_URL, "");
                boolean apiChanged = !api.equals(oldApi);
                com.orhanobut.hawk.Hawk.put(HawkConfig.API_URL, api);
                // 聚映 0.1.18：只清图片/接口缓存，保留已下载的 csp 内核（按 jar 地址隔离，删了反而要重下 10 秒+）
                com.github.tvbox.osc.util.JoyingCache.clearRuntimeCache(HomeActivity.this);
                // 换了订阅源就重新挑首页站点（清掉上一次记住的站点 key）
                if (apiChanged) {
                    com.orhanobut.hawk.Hawk.put(HawkConfig.HOME_API, "");
                }
                com.orhanobut.hawk.Hawk.put(HawkConfig.API_HISTORY, buildApiHistory(api));
                Toast.makeText(HomeActivity.this, "已导入订阅源，正在加载片库", Toast.LENGTH_SHORT).show();
                // 聚映 0.1.17：就地重载，不重启进程/Activity（原来重启要白等 20 秒以上）
                reloadInPlace();
                if (apiChanged) {
                    // 兜底：就地重载 12 秒还拿不到分类，才退回「重启一次」的老路子
                    scheduleAutoReload(getApplicationContext());
                }
            }
        });
        dialog.setOnDismissListener(d -> {
            try {
                com.github.tvbox.osc.util.JoyingUi.lightStatusBar(HomeActivity.this);
                org.greenrobot.eventbus.EventBus.getDefault().unregister(dialog);
            } catch (Throwable th) {
                th.printStackTrace();
            }
        });
        dialog.show();
    }

    /** 聚映：把新地址写进配置历史，便于下次直接选 */
    private java.util.ArrayList<String> buildApiHistory(String api) {
        java.util.ArrayList<String> history = Hawk.get(HawkConfig.API_HISTORY, new java.util.ArrayList<String>());
        if (history == null) history = new java.util.ArrayList<>();
        history.remove(api);
        history.add(0, api);
        if (history.size() > 20) history = new java.util.ArrayList<>(history.subList(0, 20));
        return history;
    }

    private void doExit() {
        // 如果两次返回间隔小于 2000 毫秒，则退出应用
        if (System.currentTimeMillis() - mExitTime < 2000) {
            AppManager.getInstance().finishAllActivity();
            EventBus.getDefault().unregister(this);
            ControlManager.get().stopServer();
            finish();
            android.os.Process.killProcess(android.os.Process.myPid());
            System.exit(0);
        } else {
            // 否则仅提示用户，再按一次退出应用
            mExitTime = System.currentTimeMillis();
            Toast.makeText(mContext, getString(R.string.hm_exit), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshHomeAvatar();
        registerAvatarReceiver();
        jyCheckOpenMe(getIntent());

        // takagen99 : Switch to show / hide source title
        SourceBean home = ApiConfig.get().getHomeSourceBean();
        if (Hawk.get(HawkConfig.HOME_SHOW_SOURCE, false)) {
            if (home != null && home.getName() != null && !home.getName().isEmpty()) {
                tvName.setText(home.getName());
                tvName.clearAnimation();
            }
        } else {
            tvName.setText(R.string.app_name);
        }

        // 聚映 0.1.76：移除「首页图标」设置项后，搜索放大镜固定隐藏（搜索入口走搜索栏整条点击）
        mHandler.post(mRunnable);
    }

    @Override
    protected void onPause() {
        super.onPause();
        mHandler.removeCallbacksAndMessages(null);
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void refresh(RefreshEvent event) {
        if (event.type == RefreshEvent.TYPE_PUSH_URL) {
            if (ApiConfig.get().getSource("push_agent") != null) {
                Intent newIntent = new Intent(mContext, DetailActivity.class);
                newIntent.putExtra("id", (String) event.obj);
                newIntent.putExtra("sourceKey", "push_agent");
                newIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                HomeActivity.this.startActivity(newIntent);
            }
        } else if (event.type == RefreshEvent.TYPE_FILTER_CHANGE) {
            if (currentView != null) {
//                showFilterIcon((int) event.obj);
            }
        }
    }

    private void showFilterIcon(int count) {
        boolean activated = count > 0;
        currentView.findViewById(R.id.tvFilter).setVisibility(View.VISIBLE);
        ImageView imgView = currentView.findViewById(R.id.tvFilter);
        imgView.setColorFilter(activated ? this.getThemeColor() : Color.WHITE);
    }

    private final Runnable mDataRunnable = new Runnable() {
        @Override
        public void run() {
            if (sortChange) {
                sortChange = false;
                if (sortFocused != currentSelected) {
                    currentSelected = sortFocused;
                    mViewPager.setCurrentItem(sortFocused, false);
                    changeTop(sortFocused != 0);
                }
            }
        }
    };

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (topHide < 0)
            return false;
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (event.getKeyCode() == KeyEvent.KEYCODE_MENU) {
                showSiteSwitch();
            }
//            if (event.getKeyCode() == KeyEvent.KEYCODE_DPAD_DOWN) {
//                if () {
//
//                }
//            }
        } else if (event.getAction() == KeyEvent.ACTION_UP) {

        }
        return super.dispatchKeyEvent(event);
    }

    byte topHide = 0;

    private void changeTop(boolean hideRequest) {
        // 聚映手机版：顶栏（搜索框+头像）常驻，不做收起动画，避免搜索栏偶发消失
        final boolean hide = false;
        ViewObj viewObj = new ViewObj(topLayout, (ViewGroup.MarginLayoutParams) topLayout.getLayoutParams());
        AnimatorSet animatorSet = new AnimatorSet();
        animatorSet.addListener(new Animator.AnimatorListener() {
            @Override
            public void onAnimationStart(Animator animation) {

            }

            @Override
            public void onAnimationEnd(Animator animation) {
                topHide = (byte) (hide ? 1 : 0);
            }

            @Override
            public void onAnimationCancel(Animator animation) {

            }

            @Override
            public void onAnimationRepeat(Animator animation) {

            }
        });
        // Hide Top =======================================================
        if (hide && topHide == 0) {
            animatorSet.playTogether(ObjectAnimator.ofObject(viewObj, "marginTop", new IntEvaluator(),
                            Integer.valueOf(0),
                            Integer.valueOf(0)),
                    ObjectAnimator.ofObject(viewObj, "height", new IntEvaluator(),
                            Integer.valueOf(AutoSizeUtils.dp2px(this.mContext, 56.0f)),
                            Integer.valueOf(0)),
                    ObjectAnimator.ofFloat(this.topLayout, "alpha", 1.0f, 0.0f));
            animatorSet.setDuration(250);
            animatorSet.start();
            tvName.setFocusable(false);
            tvWifi.setFocusable(false);
            tvFind.setFocusable(false);
            tvStyle.setFocusable(false);
            tvDraw.setFocusable(false);
            tvMenu.setFocusable(false);
            return;
        }
        // Show Top =======================================================
        if (!hide && topHide == 1) {
            animatorSet.playTogether(ObjectAnimator.ofObject(viewObj, "marginTop", new IntEvaluator(),
                            Integer.valueOf(0),
                            Integer.valueOf(0)),
                    ObjectAnimator.ofObject(viewObj, "height", new IntEvaluator(),
                            Integer.valueOf(0),
                            Integer.valueOf(AutoSizeUtils.dp2px(this.mContext, 56.0f))),
                    ObjectAnimator.ofFloat(this.topLayout, "alpha", 0.0f, 1.0f));
            animatorSet.setDuration(250);
            animatorSet.start();
            tvName.setFocusable(true);
            tvWifi.setFocusable(true);
            tvFind.setFocusable(true);
            tvStyle.setFocusable(true);
            tvDraw.setFocusable(true);
            tvMenu.setFocusable(true);
        }
    }

    /** 聚映 0.1.78：从聚合搜索页底栏「我的」跳回时，进来直接切个人中心 */
    private void jyCheckOpenMe(Intent it) {
        try {
            if (it == null || !it.getBooleanExtra("jy_open_me", false)) return;
            it.removeExtra("jy_open_me");
            getWindow().getDecorView().postDelayed(this::openMePage, 240);
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        jyCheckOpenMe(intent);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (avatarReceiver != null) {
            try { unregisterReceiver(avatarReceiver); } catch (Throwable ignored) {}
            avatarReceiver = null;
        }
        EventBus.getDefault().unregister(this);
        // 聚映 0.1.19：重载/重建首页的时间窗内不杀进程（否则用户看到的是「闪退」）
        if (!jyInReloadGuard()) {
            AppManager.getInstance().appExit(0);
        }
        ControlManager.get().stopServer();
    }

    // Site Switch on Home Button
    void showSiteSwitch() {
        List<SourceBean> sites = new ArrayList<>();
        for (SourceBean sb : ApiConfig.get().getSourceBeanList()) {
            if (sb.getHide() == 0) sites.add(sb);
        }
        if (sites.size() > 0) {
            SelectDialog<SourceBean> dialog = new SelectDialog<>(HomeActivity.this);

            // Multi Column Selection
            int spanCount = (int) Math.floor(sites.size() / 10);
            if (spanCount <= 1) spanCount = 1;
            if (spanCount >= 3) spanCount = 3;
            // 聚映 0.1.71：手机竖屏改单列列表行（两列时源名被 emoji 挤成「【免…」）
            float swdpJ = getResources().getDisplayMetrics().widthPixels / getResources().getDisplayMetrics().density;
            if (swdpJ < 480f) spanCount = 1;

            TvRecyclerView tvRecyclerView = dialog.findViewById(R.id.list);
            // 聚映 0.1.72：单列时保留 XML 里的线性布局，避免 Grid span=1 把条目宽度算窄
            if (spanCount > 1) {
                tvRecyclerView.setLayoutManager(new V7GridLayoutManager(dialog.getContext(), spanCount));
            }
            // 聚映 0.1.29：去掉按列数定宽（旧公式 3 列算出 920px，超过 900px 屏宽导致弹窗左右溢出、首列被裁），
            // 宽度统一交给 match_parent + 左右 margin，由三列自适应均分

            dialog.setTip(getString(R.string.dia_source));
            final SourceBean[] pendingHome = new SourceBean[]{ApiConfig.get().getHomeSourceBean()};
            dialog.setAdapter(tvRecyclerView, new SelectDialogAdapter.SelectDialogInterface<SourceBean>() {
                @Override
                public void click(SourceBean value, int pos) {
                    // 点选只改临时选择，点「确认」才真正切换
                    pendingHome[0] = value;
                }

                @Override
                public String getDisplay(SourceBean val) {
                    return SelectDialogAdapter.shortLabel(val.getName());
                }
            }, new DiffUtil.ItemCallback<SourceBean>() {
                @Override
                public boolean areItemsTheSame(@NonNull @NotNull SourceBean oldItem, @NonNull @NotNull SourceBean newItem) {
                    return oldItem == newItem;
                }

                @Override
                public boolean areContentsTheSame(@NonNull @NotNull SourceBean oldItem, @NonNull @NotNull SourceBean newItem) {
                    return oldItem.getKey().equals(newItem.getKey());
                }
            }, sites, sites.indexOf(ApiConfig.get().getHomeSourceBean()));
            dialog.setConfirmMode(new com.github.tvbox.osc.ui.dialog.SelectDialog.OnConfirmListener() {
                @Override
                public void onConfirm() {
                    if (pendingHome[0] != null) {
                        ApiConfig.get().setSourceBean(pendingHome[0]);
                        // 聚映 0.1.29：切源后清运行期缓存 + 以 useCache=false 重建首页，避免有分类但信息流空白
                        android.widget.Toast.makeText(HomeActivity.this, "已切换数据源，正在重新加载", android.widget.Toast.LENGTH_SHORT).show();
                        reloadAfterSourceChanged(getApplicationContext());
                    }
                }
            });
            dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
                @Override
                public void onDismiss(DialogInterface dialog) {
//                    if (homeSourceKey != null && !homeSourceKey.equals(Hawk.get(HawkConfig.HOME_API, ""))) {
//                        Intent intent = new Intent(getApplicationContext(), HomeActivity.class);
//                        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK);
//                        Bundle bundle = new Bundle();
//                        bundle.putBoolean("useCache", true);
//                        intent.putExtras(bundle);
//                        HomeActivity.this.startActivity(intent);
//                    }
                }
            });
            dialog.show();
        }
    }

    private static final android.os.Handler JY_RELOAD_HANDLER = new android.os.Handler(android.os.Looper.getMainLooper());
    private static Runnable jyReloadTask = null;

    /** 聚映：导入订阅源后延时自动重载一次（只清数据缓存，保留配置与内核缓存） */
    private static long jySortReadyAt = 0L;

    private static void scheduleAutoReload(final android.content.Context appCtx) {
        if (jyReloadTask != null) {
            JY_RELOAD_HANDLER.removeCallbacks(jyReloadTask);
            jyReloadTask = null;
        }
        jySortReadyAt = 0L;
        final long startAt = System.currentTimeMillis();
        jyReloadTask = new Runnable() {
            @Override
            public void run() {
                long elapsed = System.currentTimeMillis() - startAt;
                boolean ready = jySortReadyAt > startAt;
                // 聚映 0.1.17：就地重载已经出分类 → 撤销兜底；12 秒还没分类才重启兜底
                if (ready) {
                    jyReloadTask = null;
                    com.github.tvbox.osc.util.JoyingLog.log("重载", "就地重载成功，撤销兜底重启");
                    return;
                }
                if (elapsed >= 20000L) {
                    com.github.tvbox.osc.util.JoyingLog.warn("重载", "就地重载 20 秒无分类，兜底重建首页（不杀进程）");
                    doReload(appCtx);
                    return;
                }
                JY_RELOAD_HANDLER.postDelayed(this, 500L);
            }
        };
        JY_RELOAD_HANDLER.postDelayed(jyReloadTask, 500L);
    }

    /** 聚映 0.1.19：重载/重建首页的时间窗内，任何 Activity 销毁都不允许杀进程，否则用户看到的就是「闪退」 */
    private static long jyReloadGuardUntil = 0L;

    public static void jyGuardReload(long ms) {
        jyReloadGuardUntil = System.currentTimeMillis() + ms;
    }

    public static boolean jyInReloadGuard() {
        return System.currentTimeMillis() < jyReloadGuardUntil;
    }

    private static void doReload(final android.content.Context appCtx) {
        jyReloadTask = null;
        jyGuardReload(25000L);
        try {
                    com.github.tvbox.osc.util.JoyingCache.clearRuntimeCache(appCtx);
                    Intent intent = new Intent(appCtx, HomeActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    Bundle bundle = new Bundle();
                    bundle.putBoolean("useCache", true);
                    intent.putExtras(bundle);
                    appCtx.startActivity(intent);
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    /**
     * 聚映 0.1.29：切换数据源后自动执行「个人中心-清除缓存并重新加载」的等效操作。
     * 1）清运行期缓存（getCacheDir / getExternalCacheDir，不动 csp 内核与收藏历史）；
     * 2）以 NEW_TASK | CLEAR_TASK 重建首页，且 useCache=false 强制按新源重拉配置；
     * 3）复用 25 秒重载保护窗，窗口内 Activity 销毁不杀进程，避免用户看到「闪退」。
     */
    public static void reloadAfterSourceChanged(final android.content.Context appCtx) {
        if (appCtx == null) return;
        if (jyReloadTask != null) {
            try {
                JY_RELOAD_HANDLER.removeCallbacks(jyReloadTask);
            } catch (Throwable ignored) {
            }
            jyReloadTask = null;
        }
        jySortReadyAt = 0L;
        jyGuardReload(25000L);
        try {
            com.github.tvbox.osc.util.JoyingLog.log("切源", "清除运行期缓存并重建首页");
            com.github.tvbox.osc.util.JoyingCache.clearRuntimeCache(appCtx);
            Intent intent = new Intent(appCtx, HomeActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            Bundle bundle = new Bundle();
            bundle.putBoolean("useCache", false);
            intent.putExtras(bundle);
            appCtx.startActivity(intent);
        } catch (Throwable th) {
            com.github.tvbox.osc.util.JoyingLog.error("切源", "重建首页失败 " + th);
            th.printStackTrace();
        }
    }

    void reloadHome() {
        Intent intent = new Intent(getApplicationContext(), HomeActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK);
        Bundle bundle = new Bundle();
        bundle.putBoolean("useCache", true);
        intent.putExtras(bundle);
        HomeActivity.this.startActivity(intent);
    }

    /** 聚映 0.1.19：导入订阅源后重建首页（不杀进程，走已验证的缓存加载链路，约 2-3 秒出片） */
    void reloadInPlace() {
        try {
            com.github.tvbox.osc.util.JoyingLog.log("重载", "重建首页（不杀进程）");
            jyGuardReload(25000L);
            doReload(getApplicationContext());
        } catch (Throwable th) {
            com.github.tvbox.osc.util.JoyingLog.error("重载", "重建首页失败 " + th);
        }
    }

    /** 聚映 0.1.17 旧实现（就地 reload，已弃用，保留备查） */
    void reloadInPlaceOld() {
        try {
            com.github.tvbox.osc.util.JoyingLog.log("重载", "就地重载开始");
            dataInitOk = false;
            jarInitOk = false;
            jySortReadyAt = 0L;
            jyFallbackDone = false;
            useCacheConfig = false;
            currentSelected = 0;
            mHandler.removeCallbacks(jySlowHintTask);
            hideFilterPanel();
            try { tvName.clearAnimation(); } catch (Throwable ignored) {}
            try { fragments.clear(); } catch (Throwable ignored) {}
            try {
                if (sortAdapter != null) sortAdapter.setNewData(new java.util.ArrayList<>());
            } catch (Throwable ignored) {}
            try {
                if (mViewPager != null) mViewPager.setAdapter(null);
            } catch (Throwable ignored) {}
            com.github.tvbox.osc.viewmodel.SourceViewModel.clearSortCache();
            showLoading();
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        com.github.tvbox.osc.util.JoyingCache.clearRuntimeCache(getApplicationContext());
                    } catch (Throwable th) {
                        com.github.tvbox.osc.util.JoyingLog.error("重载", "清缓存失败 " + th);
                    }
                    com.github.tvbox.osc.util.JoyingLog.log("重载", "缓存已清，就地重新拉配置");
                    mHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing()) return;
                            initData();
                        }
                    });
                }
            }).start();
        } catch (Throwable th) {
            com.github.tvbox.osc.util.JoyingLog.error("重载", "就地重载异常，退回重启 " + th);
            try {
                doReload(getApplicationContext());
            } catch (Throwable ignored) {
            }
        }
    }

    private void refreshEmpty() {
        skipNextUpdate=true;
        showSuccess();
        sortAdapter.setNewData(DefaultConfig.adjustSort(ApiConfig.get().getHomeSourceBean().getKey(), new ArrayList<>(), true));
        initViewPager(null);
        tvName.clearAnimation();
    }

    private void tvNameAnimation()
    {
        AlphaAnimation blinkAnimation = new AlphaAnimation(0.0f, 1.0f);
        blinkAnimation.setDuration(500);
        blinkAnimation.setStartOffset(20);
        blinkAnimation.setRepeatMode(Animation.REVERSE);
        blinkAnimation.setRepeatCount(Animation.INFINITE);
        tvName.startAnimation(blinkAnimation);
    }
//    public void onClick(View v) {
//        FastClickCheckUtil.check(v);
//        if (v.getId() == R.id.tvFind) {
//            jumpActivity(SearchActivity.class);
//        } else if (v.getId() == R.id.tvMenu) {
//            jumpActivity(SettingActivity.class);
//        }
//    }

}
