package com.github.tvbox.osc.ui.activity;

import android.app.PendingIntent;
import android.app.PictureInPictureParams;
import android.app.RemoteAction;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Paint;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Bundle;
import android.text.Html;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextUtils;
import android.util.Rational;
import android.view.KeyEvent;
import android.view.View;
import android.content.pm.ActivityInfo;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.RequiresApi;
import androidx.fragment.app.FragmentContainerView;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;

import com.blankj.utilcode.util.ServiceUtils;
import com.blankj.utilcode.util.ToastUtils;
import com.chad.library.adapter.base.BaseQuickAdapter;
import com.github.tvbox.osc.R;
import com.github.tvbox.osc.api.ApiConfig;
import com.github.tvbox.osc.base.BaseActivity;
import com.github.tvbox.osc.bean.AbsXml;
import com.github.tvbox.osc.bean.Movie;
import com.github.tvbox.osc.bean.SourceBean;
import com.github.tvbox.osc.bean.VodInfo;
import com.github.tvbox.osc.bean.VodSeriesGroup;
import com.github.tvbox.osc.cache.RoomDataManger;
import com.github.tvbox.osc.event.RefreshEvent;
import com.github.tvbox.osc.player.controller.VodController;
import com.github.tvbox.osc.server.PlayService;
import com.github.tvbox.osc.ui.adapter.SeriesAdapter;
import com.github.tvbox.osc.ui.adapter.JySeriesRowAdapter;
import com.github.tvbox.osc.ui.adapter.SeriesFlagAdapter;
import com.github.tvbox.osc.ui.adapter.SeriesGroupAdapter;
import com.github.tvbox.osc.ui.dialog.DescDialog;
import com.github.tvbox.osc.ui.dialog.PushDialog;
import com.github.tvbox.osc.ui.dialog.QuickSearchDialog;
import com.github.tvbox.osc.ui.fragment.PlayFragment;
import com.github.tvbox.osc.util.FastClickCheckUtil;
import com.github.tvbox.osc.util.HawkConfig;
import com.github.tvbox.osc.util.ImgUtil;
import com.github.tvbox.osc.util.ScreenUtils;
import com.github.tvbox.osc.util.SearchHelper;
import com.github.tvbox.osc.util.StringUtils;
import com.github.tvbox.osc.util.SubtitleHelper;
import com.github.tvbox.osc.util.thunder.Thunder;
import com.github.tvbox.osc.viewmodel.SourceViewModel;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.lzy.okgo.OkGo;
import com.lzy.okgo.callback.AbsCallback;
import com.lzy.okgo.model.Response;
import com.orhanobut.hawk.Hawk;
import com.owen.tvrecyclerview.widget.TvRecyclerView;
import com.owen.tvrecyclerview.widget.V7GridLayoutManager;
import com.owen.tvrecyclerview.widget.V7LinearLayoutManager;

import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * @author pj567
 * @date :2020/12/22
 * @description:
 */
public class DetailActivity extends BaseActivity {
    private LinearLayout llLayout;
    private FragmentContainerView llPlayerFragmentContainer;
    private View llPlayerFragmentContainerBlock;
    private View llPlayerPlace;
    private PlayFragment playFragment = null;
    private ImageView ivThumb;
    private TextView tvName;
    private TextView tvYear;
    private TextView tvSite;
    private TextView tvArea;
    private TextView tvLang;
    private TextView tvType;
    private TextView tvActor;
    private TextView tvDirector;
    private TextView tvDes;
    private android.widget.TextView jyDescToggle;
    private boolean jyDescExpanded = false;
    private LinearLayout jyAllPanel;
    private android.widget.TextView jyAllCount;
    private TvRecyclerView jyAllFlagView;
    private TvRecyclerView jyAllListView;
    /** 选集抽屉里「正在播」的那一行，抽屉展开时把它滚到正中 */
    private View jyEpCurrentRow;
    private SeriesFlagAdapter jyAllFlagAdapter;
    private JySeriesRowAdapter jyAllSeriesAdapter;
    private TextView tvDesc;
    private TextView tvPlay;
    private TextView tvSort;
    private TextView tvPush;
    private TextView tvQuickSearch;
    private TextView tvCollect;
    private TvRecyclerView mGridViewFlag;
    private TvRecyclerView mGridView;
    private TvRecyclerView mSeriesGroupView;
    private LinearLayout mEmptyPlayList;
    /** 聚映 0.1.59：详情拉不到数据时的兜底页（带返回/重试，避免困在空页只能杀进程） */
    private android.view.View jyNoDataPanel;
    private SourceViewModel sourceViewModel;
    private Movie.Video mVideo;
    private VodInfo vodInfo;
    private SeriesFlagAdapter seriesFlagAdapter;
    private SeriesAdapter seriesAdapter;
    public String vodId;
    public String sourceKey;
    public String firstsourceKey;
    boolean seriesSelect = false;
    private View seriesFlagFocus = null;
    private HashMap<String, String> mCheckSources = null;
    private V7GridLayoutManager mGridViewLayoutMgr = null;
    /** 聚映 0.1.33 手机端：小窗播放；选集后才启动播放；横屏走 PlayActivity 全屏 */
    private boolean jyPhone = false;
    private boolean jyLandscape = false;
    private boolean jyHasHistory = false;
    /** 聚映 0.1.80m：从历史「继续播放」进来，进专辑页后自动起播一次 */
    private boolean jyAutoPlayPending = false;
    private int jyResumeIndex = 0;
    private TextView jyResumeHint;
    private boolean jyStarted = false;
    private android.widget.TextView jyDetailTitle;
    private android.widget.TextView jySeriesCount;
    /** 聚映 0.1.31 选集：默认横带（横滑），点「全部」切换为方阵 */
    private boolean jySeriesAllMode = false;
    private TextView jySeriesAllBtn;
    /** 聚映 0.1.66：选集标题行的正序/倒序切换 */
    private TextView jySeriesSortBtn;
    /** 聚映 0.1.74：切排序后的定位意图（-1 首集，+1 尾集，0 无）；只定位不改选中 */
    private int jyEdgeHold = 0;
    /** 聚映 0.1.76：切排序回到列表开头后，若用户没操作，延时自动滑回播放集居中（5 秒） */
    private Runnable jyEdgeReturnTask = null;
    /** 聚映 0.1.76：「全部」面板的正序/倒序按钮 */
    private TextView jyAllSortBtn;
    /** 聚映 0.1.76：面板竖列表的 5 秒静默回位任务 */
    private Runnable jyAllReturnTask = null;
    /** 聚映 0.1.76：手指是否真在拖选集带 / 面板列表（用于区分程序滚动） */
    private boolean jyStripDragging = false;
    private boolean jyAllDragging = false;
    /** 该意图的生效时间窗，过期自动失效，避免影响之后无关的刷新 */
    private long jyEdgeHoldAt = 0L;
    /** 聚映 0.1.66：播放区按视频原始比例算高度，0 表示未知（默认按 16:9） */
    private float jyVideoRatio = 0f;
    private Runnable jyRatioPoll = null;
    private String preFlag = "";
    private List<Runnable> pauseRunnable = null;
    private String searchTitle = "";
    private boolean hadQuickStart = false;
    private final List<String> quickSearchWord = new ArrayList<>();
    private ExecutorService searchExecutorService = null;
    private SeriesGroupAdapter seriesGroupAdapter;
    private List<List<VodInfo.VodSeries>> uu;
    private int GroupCount;
    private int GroupIndex = 0;

    // preview : true 开启 false 关闭
    VodInfo previewVodInfo = null;
    boolean showPreview = Hawk.get(HawkConfig.SHOW_PREVIEW, true);
    public boolean fullWindows = false;
    ViewGroup.LayoutParams windowsPreview = null;
    ViewGroup.LayoutParams windowsFull = null;

    private final List<Movie.Video> quickSearchData = new ArrayList<>();
    private BroadcastReceiver pipActionReceiver;
    public static final String BROADCAST_ACTION = "VOD_CONTROL";
    public static final int BROADCAST_ACTION_PREV = 0;
    public static final int BROADCAST_ACTION_PLAYPAUSE = 1;
    public static final int BROADCAST_ACTION_NEXT = 2;

    private ImageView tvPlayUrl;
    /**
     * Home键广播,用于触发后台服务
     */
    private BroadcastReceiver mHomeKeyReceiver;
    /**
     * 是否开启后台播放标记,不在广播开启,onPause根据标记开启
     */
    boolean openBackgroundPlay;

    public static int getNum(String str) {
        try {
            Matcher matcher = Pattern.compile("\\d+")
                    .matcher(str);
            if (!matcher.find()) {
                return 0;
            }
            String group = matcher.group(0);
            if (TextUtils.isEmpty(group)) {
                return 0;
            }
            return Integer.parseInt(group);
        } catch (Exception e) {
            return 0;
        }
    }

    @Override
    protected int getLayoutResID() {
        return ScreenUtils.isTv(this) ? R.layout.activity_detail : R.layout.activity_detail_phone;
    }

    @Override
    protected void init() {
        EventBus.getDefault().register(this);
        jyAutoPlayPending = getIntent().getBooleanExtra("jyAutoPlay", false);
        initReceiver();
        initView();
        initNoDataPanel();
        initViewModel();
        initData();
    }

    private void initNoDataPanel() {
        try {
            jyNoDataPanel = findViewById(R.id.jyNoDataPanel);
            android.view.View back = findViewById(R.id.jyNoDataBack);
            if (back != null) back.setOnClickListener(v -> finish());
            android.view.View retry = findViewById(R.id.jyNoDataRetry);
            if (retry != null) {
                retry.setOnClickListener(v -> {
                    if (jyNoDataPanel != null) jyNoDataPanel.setVisibility(android.view.View.GONE);
                    String key = firstsourceKey == null ? sourceKey : firstsourceKey;
                    if (vodId != null) loadDetail(vodId, key);
                });
            }
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    /** 聚映 0.1.59：空态不再只有白字「没找到数据」，改用带返回键的兜底页 */
    @Override
    protected void showEmpty() {
        // 聚映 0.1.78：不再叠 LoadSir 的默认空态。那层会盖住整页（连左上返回键一起盖掉），
        // 这里先把 LoadSir 收回到成功态（即隐藏覆盖层），再显示自带返回/重试/回首页的兜底面板
        try {
            super.showSuccess();
        } catch (Throwable ignored) {
        }
        try {
            if (jyNoDataPanel != null) {
                jyNoDataPanel.bringToFront();
                jyNoDataPanel.setVisibility(android.view.View.VISIBLE);
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    protected void showSuccess() {
        try {
            if (jyNoDataPanel != null) jyNoDataPanel.setVisibility(android.view.View.GONE);
        } catch (Throwable ignored) {
        }
        super.showSuccess();
    }

    /** 聚映 0.1.69：横屏全屏播放时不按手机端浅色状态栏处理，避免锁屏回来顶部出现白条 */
    @Override
    protected boolean joyingPhoneUi() {
        return !jyLandscape;
    }

    @Override
    protected void onResume() {
        super.onResume();
        openBackgroundPlay = false;
        playServerSwitch(false);
        // 聚映 0.1.69：锁屏解锁/切回前台后重新进沉浸，防止状态栏白条压住播放画面
        if (jyPhone && jyLandscape) {
            jyApplyImmersive(true);
            final View decor = getWindow().getDecorView();
            decor.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (jyLandscape) jyApplyImmersive(true);
                }
            }, 350);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && jyPhone && jyLandscape) {
            // 解锁回来拿到焦点时再补一次，避免系统把状态栏又显示出来
            jyApplyImmersive(true);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (openBackgroundPlay) {
            playServerSwitch(true);
        }
    }

    private void initReceiver() {
        // 注册广播接收器
        if (mHomeKeyReceiver == null) {
            mHomeKeyReceiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    String action = intent.getAction();
                    if (action != null && action.equals(Intent.ACTION_CLOSE_SYSTEM_DIALOGS)) {
                        openBackgroundPlay = Hawk.get(HawkConfig.BACKGROUND_PLAY_TYPE, 0) == 1 && playFragment.getPlayer() != null && playFragment.getPlayer().isPlaying();
                    }
                }
            };
            registerReceiver(mHomeKeyReceiver, new IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS));
        }
    }

    private void initView() {
        llLayout = findViewById(R.id.llLayout);
        llPlayerPlace = findViewById(R.id.previewPlayerPlace);
        llPlayerFragmentContainer = findViewById(R.id.previewPlayer);
        llPlayerFragmentContainerBlock = findViewById(R.id.previewPlayerBlock);
        ivThumb = findViewById(R.id.ivThumb);
        jyPhone = !ScreenUtils.isTv(this);
        if (jyPhone) {
            jyDetailTitle = findViewById(R.id.jyDetailTitle);
            jySeriesCount = findViewById(R.id.jySeriesCount);
            jyResumeHint = findViewById(R.id.jyResumeHint);
            jyDetailTitle.setText("");
            View jyDetailBack = findViewById(R.id.jyDetailBack);
            if (jyDetailBack != null) {
                jyDetailBack.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        FastClickCheckUtil.check(v);
                        // 走统一返回：手机端会先释放播放器再 finish，横屏则先退出横屏
                        onBackPressed();
                    }
                });
            }
            llPlayerPlace.setVisibility(View.VISIBLE);
            ivThumb.setVisibility(View.VISIBLE);
            llPlayerFragmentContainerBlock.setVisibility(View.VISIBLE);
            llPlayerFragmentContainer.setVisibility(View.GONE);
        } else {
            llPlayerPlace.setVisibility(showPreview ? View.VISIBLE : View.GONE);
            ivThumb.setVisibility(!showPreview ? View.VISIBLE : View.GONE);
        }
        tvName = findViewById(R.id.tvName);
        tvYear = findViewById(R.id.tvYear);
        tvSite = findViewById(R.id.tvSite);
        tvArea = findViewById(R.id.tvArea);
        tvLang = findViewById(R.id.tvLang);
        tvType = findViewById(R.id.tvType);
        tvActor = findViewById(R.id.tvActor);
        tvDirector = findViewById(R.id.tvDirector);
        tvDes = findViewById(R.id.tvDes);
        tvDesc = findViewById(R.id.tvDesc);
        tvPlay = findViewById(R.id.tvPlay);
        tvSort = findViewById(R.id.tvSort);
        tvPush = findViewById(R.id.tvPush);
        tvCollect = findViewById(R.id.tvCollect);
        tvQuickSearch = findViewById(R.id.tvQuickSearch);
        tvPlayUrl = findViewById(R.id.tvPlayUrl);
        mEmptyPlayList = findViewById(R.id.mEmptyPlaylist);
        mGridView = findViewById(R.id.mGridView);
        // 聚映 0.1.76：用户自己动了选集带就不再做「自动回播放集居中」
        mGridView.addOnScrollListener(new androidx.recyclerview.widget.RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(androidx.recyclerview.widget.RecyclerView rv, int newState) {
                if (newState == androidx.recyclerview.widget.RecyclerView.SCROLL_STATE_DRAGGING) {
                    jyStripDragging = true;
                    jyCancelEdgeReturn();
                } else if (newState == androidx.recyclerview.widget.RecyclerView.SCROLL_STATE_IDLE) {
                    if (jyStripDragging) {
                        jyStripDragging = false;
                        jyArmStripReturn();
                    }
                }
            }
        });
        mGridView.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, android.view.MotionEvent event) {
                if (event.getAction() == android.view.MotionEvent.ACTION_DOWN) jyCancelEdgeReturn();
                return false;
            }
        });
        mGridView.setHasFixedSize(false);
        mGridViewLayoutMgr = new V7GridLayoutManager(this.mContext, 6);
        mGridView.setLayoutManager(new V7LinearLayoutManager(this.mContext, 0, false));
        jySeriesAllBtn = findViewById(R.id.jySeriesAllBtn);
        if (!ScreenUtils.isTv(this)) {
            jyApplySeriesBand();
        }
        if (jySeriesAllBtn != null && !ScreenUtils.isTv(this)) {
            jySeriesAllBtn.setVisibility(View.VISIBLE);
            jySeriesAllBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    FastClickCheckUtil.check(v);
                    openAllPanel();
                }
            });
        }
        jySeriesSortBtn = findViewById(R.id.jySeriesSortBtn);
        if (jySeriesSortBtn != null && !ScreenUtils.isTv(this)) {
            jySeriesSortBtn.setVisibility(View.VISIBLE);
            jySeriesSortBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    FastClickCheckUtil.check(v);
                    jyToggleSort();
                }
            });
            jyUpdateSortBtnText();
        }
        if (jyPhone) {
            // 播放区高宽比：一开始按 16:9 撑满屏宽，等播放器报出真实宽高再校正
            jyApplyCoverHeight();
        }
        jyDescToggle = findViewById(R.id.jyDescToggle);
        if (jyDescToggle != null) {
            jyDescToggle.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    FastClickCheckUtil.check(v);
                    jyDescExpanded = !jyDescExpanded;
                    jyApplyDescState();
                }
            });
        }
        jyAllPanel = findViewById(R.id.jyAllPanel);
        jyAllCount = findViewById(R.id.jyAllCount);
        View jyAllClose = findViewById(R.id.jyAllClose);
        if (jyAllClose != null) {
            jyAllClose.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    FastClickCheckUtil.check(v);
                    closeAllPanel();
                }
            });
        }
        jyAllSortBtn = findViewById(R.id.jyAllSortBtn);
        if (jyAllSortBtn != null) {
            jyAllSortBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    FastClickCheckUtil.check(v);
                    jyToggleSort();
                }
            });
        }
        jyAllListView = findViewById(R.id.jyAllListView);
        if (jyAllListView != null) {
            jyAllListView.setHasFixedSize(false);
            jyAllListView.setLayoutManager(new V7LinearLayoutManager(this.mContext, 1, false));
            jyAllSeriesAdapter = new JySeriesRowAdapter();
            jyAllListView.setAdapter(jyAllSeriesAdapter);
            jyAllListView.addOnScrollListener(new androidx.recyclerview.widget.RecyclerView.OnScrollListener() {
                @Override
                public void onScrollStateChanged(androidx.recyclerview.widget.RecyclerView rv, int newState) {
                    if (newState == androidx.recyclerview.widget.RecyclerView.SCROLL_STATE_DRAGGING) {
                        jyAllDragging = true;
                        jyCancelAllReturn();
                    } else if (newState == androidx.recyclerview.widget.RecyclerView.SCROLL_STATE_IDLE) {
                        if (jyAllDragging) {
                            jyAllDragging = false;
                            jyArmAllReturn();
                        }
                    }
                }
            });
            jyAllSeriesAdapter.setOnItemClickListener(new BaseQuickAdapter.OnItemClickListener() {
                @Override
                public void onItemClick(BaseQuickAdapter adapter, View view, int position) {
                    FastClickCheckUtil.check(view);
                    jySelectSeries(position);
                }
            });
        }
        jyAllFlagView = findViewById(R.id.jyAllFlagView);
        if (jyAllFlagView != null) {
            jyAllFlagView.setHasFixedSize(true);
            jyAllFlagView.setLayoutManager(new V7LinearLayoutManager(this.mContext, 0, false));
            jyAllFlagAdapter = new SeriesFlagAdapter(true);
            jyAllFlagView.setAdapter(jyAllFlagAdapter);
            jyAllFlagAdapter.setOnFlagClickListener(new SeriesFlagAdapter.OnFlagClickListener() {
                @Override
                public void onFlagClick(View v, int position) {
                    FastClickCheckUtil.check(v);
                    switchFlag(v, position);
                }
            });
        }
//        mGridView.setLayoutManager(new V7GridLayoutManager(this.mContext, isBaseOnWidth() ? 6 : 7));
        seriesAdapter = new SeriesAdapter(jyPhone);
        mGridView.setAdapter(seriesAdapter);
        mGridViewFlag = findViewById(R.id.mGridViewFlag);
        mGridViewFlag.setHasFixedSize(true);
        mGridViewFlag.setLayoutManager(new V7LinearLayoutManager(this.mContext, 0, false));
        seriesFlagAdapter = new SeriesFlagAdapter(jyPhone);
        mGridViewFlag.setAdapter(seriesFlagAdapter);
        if (showPreview) {
            playFragment = new PlayFragment();
            getSupportFragmentManager().beginTransaction().add(R.id.previewPlayer, playFragment).commit();
            getSupportFragmentManager().beginTransaction().show(playFragment).commitAllowingStateLoss();
            tvPlay.setText(getString(R.string.det_expand));
            tvPlay.setVisibility(View.GONE);
        }
        if (jyPhone) {
            tvPlay.setText("播放");
            tvPlay.setVisibility(View.VISIBLE);
        } else {
            tvPlay.setVisibility(View.VISIBLE);
            tvPlay.requestFocus();
        }

        mSeriesGroupView = findViewById(R.id.mSeriesGroupView);
        mSeriesGroupView.setHasFixedSize(true);
        mSeriesGroupView.setLayoutManager(new V7LinearLayoutManager(this.mContext, 0, false));
        seriesGroupAdapter = new SeriesGroupAdapter(jyPhone);
        mSeriesGroupView.setAdapter(seriesGroupAdapter);

        tvSort.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                List<VodInfo.VodSeries> jySortList = jySeries();
                if (jySortList != null && !jySortList.isEmpty()) {
                    vodInfo.reverseSort = !vodInfo.reverseSort;
                    preFlag = "";
                    if (jySortList.size() > vodInfo.getplayIndex()) {
                        jySortList.get(vodInfo.getplayIndex()).selected = false;
                    }
                    vodInfo.reverse();
                    if (jySortList.size() > vodInfo.getplayIndex()) {
                        jySortList.get(vodInfo.getplayIndex()).selected = true;
                    }
                    refreshList();
                    insertVod(firstsourceKey, vodInfo);
                    updateSortButtonText();
                }
            }
        });

        tvPush.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PushDialog pushDialog = new PushDialog(mContext);
                pushDialog.show();
            }
        });
        tvPlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                FastClickCheckUtil.check(v);
                if (jyPhone) {
                    if (jyStarted) jyEnterLandscape(); else jumpToPlay();
                    return;
                }
                if (showPreview) {
                    toggleFullPreview();
                } else {
                    jumpToPlay();
                }
            }
        });
        // takagen99 : Added click Image Thummb or Preview Window to play video
        ivThumb.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                FastClickCheckUtil.check(v);
                jumpToPlay();
            }
        });
        llPlayerFragmentContainerBlock.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                FastClickCheckUtil.check(v);
                if (jyPhone) {
                    if (jyStarted) {
                        // 已在小窗播放：点一下显示/隐藏控件，再点右下角旋转按钮进横屏全屏
                        if (playFragment != null && playFragment.getVodController() != null) {
                            playFragment.getVodController().show();
                        }
                    } else {
                        jumpToPlay();
                    }
                    return;
                }
                toggleFullPreview();
            }
        });
        tvQuickSearch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startQuickSearch();
                QuickSearchDialog quickSearchDialog = new QuickSearchDialog(DetailActivity.this);
                quickSearchDialog.setJyFallbackPic(mVideo == null ? "" : mVideo.pic);
                EventBus.getDefault().post(new RefreshEvent(RefreshEvent.TYPE_QUICK_SEARCH, quickSearchData));
                EventBus.getDefault().post(new RefreshEvent(RefreshEvent.TYPE_QUICK_SEARCH_WORD, quickSearchWord));
                quickSearchDialog.show();
                if (pauseRunnable != null && pauseRunnable.size() > 0) {
                    searchExecutorService = Executors.newFixedThreadPool(5);
                    for (Runnable runnable : pauseRunnable) {
                        searchExecutorService.execute(runnable);
                    }
                    pauseRunnable.clear();
                    pauseRunnable = null;
                }
                quickSearchDialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
                    @Override
                    public void onDismiss(DialogInterface dialog) {
                        try {
                            if (searchExecutorService != null) {
                                pauseRunnable = searchExecutorService.shutdownNow();
                                searchExecutorService = null;
                            }
                        } catch (Throwable th) {
                            th.printStackTrace();
                        }
                    }
                });
            }
        });
        tvCollect.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String text = tvCollect.getText().toString();
                if (getString(R.string.det_fav_unstar).equals(text)) {
                    RoomDataManger.insertVodCollect(sourceKey, vodInfo);
                    Toast.makeText(DetailActivity.this, getString(R.string.det_fav_add), Toast.LENGTH_SHORT).show();
                    tvCollect.setText(getString(R.string.det_fav_star));
                } else {
                    RoomDataManger.deleteVodCollect(sourceKey, vodInfo);
                    Toast.makeText(DetailActivity.this, getString(R.string.det_fav_del), Toast.LENGTH_SHORT).show();
                    tvCollect.setText(getString(R.string.det_fav_unstar));
                }
            }
        });
        tvDesc.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        FastClickCheckUtil.check(v);
                        DescDialog dialog = new DescDialog(mContext);
                        //  dialog.setTip("内容简介");
                        dialog.setDescribe(removeHtmlTag(mVideo.des));
                        dialog.show();
                    }
                });
            }
        });

        tvDesc.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        FastClickCheckUtil.check(v);
                        ClipboardManager clipprofile = (ClipboardManager) DetailActivity.this.getSystemService(Context.CLIPBOARD_SERVICE);
                        String cpContent = removeHtmlTag(mVideo.des);
                        ClipData clipData = ClipData.newPlainText(null, cpContent);
                        clipprofile.setPrimaryClip(clipData);
                        Toast.makeText(DetailActivity.this, "已复制：" + cpContent, Toast.LENGTH_SHORT).show();
                    }
                });
                return true;
            }
        });

        tvPlayUrl.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                //获取剪切板管理器
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                //设置内容到剪切板
                List<VodInfo.VodSeries> jyUrlList = jySeries();
                if (jyUrlList == null || jyUrlList.isEmpty()) {
                    Toast.makeText(DetailActivity.this, "该片源暂无播放数据", Toast.LENGTH_SHORT).show();
                    return;
                }
                int jyUrlIndex = Math.min(vodInfo.getplayIndex(), jyUrlList.size() - 1);
                cm.setPrimaryClip(ClipData.newPlainText(null, jyUrlList.get(jyUrlIndex).url));
                Toast.makeText(DetailActivity.this, getString(R.string.det_url), Toast.LENGTH_SHORT).show();
            }
        });
        mGridView.setOnItemListener(new TvRecyclerView.OnItemListener() {
            @Override
            public void onItemPreSelected(TvRecyclerView parent, View itemView, int position) {
                seriesSelect = false;
            }

            @Override
            public void onItemSelected(TvRecyclerView parent, View itemView, int position) {
                seriesSelect = true;
            }

            @Override
            public void onItemClick(TvRecyclerView parent, View itemView, int position) {
            }
        });
        mGridViewFlag.setOnItemListener(new TvRecyclerView.OnItemListener() {
            @Override
            public void onItemPreSelected(TvRecyclerView parent, View itemView, int position) {
            }

            @Override
            public void onItemSelected(TvRecyclerView parent, View itemView, int position) {
                if (!jyPhone) switchFlag(itemView, position);
            }

            @Override
            public void onItemClick(TvRecyclerView parent, View itemView, int position) {
                switchFlag(itemView, position);
            }
        });
        // 聚映 0.1.64：手机端 TvRecyclerView 的触摸只当滚动处理，不走 OnItemListener.onItemClick，
        // 线路只能左右滑、点了没反应。这里补上适配器级别的点击，点一下就切线路。
        if (jyPhone) {
            seriesFlagAdapter.setOnFlagClickListener((v, position) -> {
                com.github.tvbox.osc.util.FastClickCheckUtil.check(v);
                switchFlag(v, position);
            });
            seriesFlagAdapter.setOnItemClickListener(new BaseQuickAdapter.OnItemClickListener() {
                @Override
                public void onItemClick(BaseQuickAdapter adapter, View view, int position) {
                    FastClickCheckUtil.check(view);
                    switchFlag(view, position);
                }
            });
        }
        seriesAdapter.setOnItemClickListener(new BaseQuickAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(BaseQuickAdapter adapter, View view, int position) {
                FastClickCheckUtil.check(view);
                List<VodInfo.VodSeries> jyClickList = jySeries();
                if (jyClickList != null && !jyClickList.isEmpty()) {
                    boolean reload = false;
                    if (vodInfo.getplayIndex() != GroupIndex * GroupCount + position) {
                        for (int i = 0; i < seriesAdapter.getData().size(); i++) {
                            VodInfo.VodSeries Series = seriesAdapter.getData().get(i);
                            Series.selected = false;
                            seriesAdapter.notifyItemChanged(i);
                        }
                        seriesAdapter.getData().get(position).selected = true;
                        seriesAdapter.notifyItemChanged(position);
                        vodInfo.playIndex = position;
                        vodInfo.playGroup = GroupIndex;
                        reload = true;
                        jyClearEdgeHold();
                        jyCancelEdgeReturn();
                        if (jyPhone) jyCenterSeries(position);
                    }
                    //解决当前集不刷新的BUG
                    if (!vodInfo.playFlag.equals(preFlag)) {
                        reload = true;
                    }
                    //选集全屏 想选集不全屏的注释下面一行
                    if (!jyPhone && showPreview && !fullWindows && playFragment.getPlayer().isPlaying())
                        toggleFullPreview();
                    if (reload || !showPreview) jumpToPlay();
                }
            }
        });

        mSeriesGroupView.setOnItemListener(new TvRecyclerView.OnItemListener() {
            public void refresh(View itemView, int position) {

                if (GroupIndex != position) {
                    seriesGroupAdapter.getData().get(GroupIndex).selected = false;
                    seriesGroupAdapter.notifyItemChanged(GroupIndex);
                    seriesGroupAdapter.getData().get(position).selected = true;
                    seriesGroupAdapter.notifyItemChanged(position);
                    GroupIndex = position;
                    seriesAdapter.setNewData(uu.get(position));
                }
            }

            @Override
            public void onItemPreSelected(TvRecyclerView parent, View itemView, int position) {

            }

            @Override
            public void onItemSelected(TvRecyclerView parent, View itemView, int position) {
                refresh(itemView, position);
            }

            @Override
            public void onItemClick(TvRecyclerView parent, View itemView, int position) {
                refresh(itemView, position);
            }
        });

        setLoadSir(jyPhone ? findViewById(R.id.jyDetailRoot) : llLayout);

        tvName.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ClipboardManager clipboard = (ClipboardManager) DetailActivity.this.getSystemService(Context.CLIPBOARD_SERVICE);
                String cpContent = "视频ID：" + vodId + "，图片地址：" + (mVideo == null ? "" : mVideo.pic);
                ClipData clipData = ClipData.newPlainText(null, cpContent);
                clipboard.setPrimaryClip(clipData);
                Toast.makeText(DetailActivity.this, "已复制" + cpContent, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void jumpToPlay() {
        List<VodInfo.VodSeries> jyPlayList = jySeries();
        if (jyPlayList == null || jyPlayList.isEmpty()) {
            Toast.makeText(this, "该片源暂无播放数据", Toast.LENGTH_SHORT).show();
            return;
        }
        if (jyPlayList != null && !jyPlayList.isEmpty()) {
            if (jyPhone) {
                jyStarted = true;
                llPlayerFragmentContainer.setVisibility(View.VISIBLE);
                llPlayerFragmentContainerBlock.setVisibility(View.GONE);
                ivThumb.setVisibility(View.GONE);
                jyBigBackVisible(false);
                // 起了播放器之后等它报出真实视频宽高，再把播放区高度校正成原始比例
                jyWatchVideoRatio();
            }
            preFlag = vodInfo.playFlag;
            Bundle bundle = new Bundle();
            //保存历史
            insertVod(firstsourceKey, vodInfo);
            bundle.putString("sourceKey", sourceKey);
            bundle.putSerializable("VodInfo", vodInfo);
            if (showPreview) {
                if (previewVodInfo == null) {
                    try {
                        ByteArrayOutputStream bos = new ByteArrayOutputStream();
                        ObjectOutputStream oos = new ObjectOutputStream(bos);
                        oos.writeObject(vodInfo);
                        oos.flush();
                        oos.close();
                        ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(bos.toByteArray()));
                        previewVodInfo = (VodInfo) ois.readObject();
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }
                if (previewVodInfo != null) {
                    previewVodInfo.playerCfg = vodInfo.playerCfg;
                    previewVodInfo.playFlag = vodInfo.playFlag;
                    previewVodInfo.playIndex = vodInfo.playIndex;
                    previewVodInfo.playGroup = vodInfo.playGroup;
                    previewVodInfo.reverseSort = vodInfo.reverseSort;
                    previewVodInfo.playGroupCount = vodInfo.playGroupCount;
                    previewVodInfo.seriesMap = vodInfo.seriesMap;
                    bundle.putSerializable("VodInfo", previewVodInfo);
                }
                playFragment.setData(bundle);
            } else {
                jumpActivity(PlayActivity.class, bundle);
            }
        }
    }

    /** 聚映 0.1.80：片源没有选集数据时 seriesMap/playFlag 可能为 null，统一在这里判空 */
    private List<VodInfo.VodSeries> jySeries() {
        if (vodInfo == null || vodInfo.seriesMap == null || vodInfo.playFlag == null) return null;
        return vodInfo.seriesMap.get(vodInfo.playFlag);
    }

    private void refreshList() {
        try {
            List<VodInfo.VodSeries> jyRefreshList = jySeries();
            if (jyRefreshList == null || jyRefreshList.isEmpty()) return;
            if (jyRefreshList.size() <= vodInfo.getplayIndex()) {
                vodInfo.playIndex = 0;
            }
            int playIndex = this.vodInfo.getplayIndex();
            if (jyRefreshList.size() > playIndex) {
                jyRefreshList.get(playIndex).selected = true;
            } else {
                // 到了这里说明当前选中的播放源总播放集数 小于 上次选中的播放源的总集数
                vodInfo.playGroup = 0;
            }

            List<VodInfo.VodSeries> list = jyRefreshList;
            int index = 0;
            for (VodInfo.VodSeries vodSeries : list) {
                index++;
                if (TextUtils.isEmpty(vodSeries.name)) {
                    if (list.size() == 1) {
                        vodSeries.name = vodInfo.name;
                    }
                    if (TextUtils.isEmpty(vodSeries.name)) {
                        vodSeries.name = "" + index;
                    }
                }
            }

            // Dynamic series list width
            Paint pFont = new Paint();
            //List<VodInfo.VodSeries> list = vodInfo.seriesMap.get(vodInfo.playFlag);
            int listSize = list.size();
            int w = 1;
            for (int i = 0; i < listSize; ++i) {
                String name = list.get(i).name;
                if (w < (int) pFont.measureText(name)) {
                    w = (int) pFont.measureText(name);
                }
            }
            w += 32;
            int screenWidth = getWindowManager().getDefaultDisplay().getWidth() / 3;
            int offset = screenWidth / w;
            if (offset <= 2) offset = 2;
            if (offset > 6) offset = 6;
            if (jySeriesAllMode) {
                mGridViewLayoutMgr.setSpanCount(5);
            }

            List<VodSeriesGroup> seriesGroupList = getSeriesGroupList();
            // 聚映 0.1.74：只有一集（没有下一集）时隐藏「正序/倒序」，选集行更清爽
            jyUpdateSortBtnVisibility(list.size());
            if (jyPhone) {
                // 手机端不分页：所有集数合并成一条横向选集带
                if (mGridViewFlag != null) {
                    mGridViewFlag.setVisibility(vodInfo.seriesFlags != null && vodInfo.seriesFlags.size() > 1 ? View.VISIBLE : View.GONE);
                }
                seriesGroupAdapter.setNewData(seriesGroupList);
                seriesAdapter.setJyCover(mVideo == null ? "" : mVideo.pic);
                seriesAdapter.setNewData(uu.isEmpty() ? new ArrayList<VodInfo.VodSeries>() : uu.get(0));
                jyRefreshAllPanel();
            } else {
                seriesGroupList.get(vodInfo.playGroup).selected = true;
                seriesGroupAdapter.setNewData(seriesGroupList);
                seriesAdapter.setNewData(uu.get(vodInfo.playGroup));
            }

            mGridView.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (jyPhone) {
                        // 聚映 0.1.75：切排序后一律回到列表开头
                        // 正序开头=第1集（最老），倒序开头=最新一集；只定位，不动选中、不动播放集
                        if (jyEdgeHoldValid()) {
                            jyJumpToHead();
                        } else {
                            // 手机端：把正在播放的那一集挪到选集带正中
                            jyCenterSeries(vodInfo == null ? 0 : vodInfo.getplayIndex());
                        }
                    } else {
                        mGridView.scrollToPosition(vodInfo.playGroup);
                        mSeriesGroupView.scrollToPosition(vodInfo.playGroup);
                    }
                }
            }, 100);
            jyUpdatePlayEntry();
            jyUpdateSortBtnText();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /** 聚映 0.1.37：主按钮文案按是否有历史记录切换（播放 / 继续播放 · 第N集） */
    private void jyUpdatePlayEntry() {
        if (!jyPhone || tvPlay == null || vodInfo == null) {
            return;
        }
        try {
            int idx = Math.max(vodInfo.getplayIndex(), 0) + 1;
            String ep = "第" + idx + "集";
            if (jyHasHistory) {
                tvPlay.setText("继续播放 · " + ep);
                if (jyResumeHint != null) {
                    jyResumeHint.setText("上次看到" + ep + "，点继续接着播");
                    jyResumeHint.setVisibility(View.VISIBLE);
                }
            } else {
                tvPlay.setText("播放");
                if (jyResumeHint != null) {
                    jyResumeHint.setText("选集后开始播放，不会自动播");
                    jyResumeHint.setVisibility(View.VISIBLE);
                }
            }
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    private List<VodSeriesGroup> getSeriesGroupList() {
        List<VodSeriesGroup> arrayList = new ArrayList<>();
        if (uu != null) {
            uu.clear();
        } else {
            uu = new ArrayList<>();
        }
        try {
            List<VodInfo.VodSeries> vodSeries = vodInfo.seriesMap.get(vodInfo.playFlag);
            int size = vodSeries.size();
            if (jyPhone) {
                GroupCount = size;
                vodInfo.playGroupCount = size;
                GroupIndex = 0;
                uu.clear();
                uu.add(new ArrayList<>(vodSeries));
                if (mSeriesGroupView != null) {
                    mSeriesGroupView.setVisibility(View.GONE);
                }
                return arrayList;
            }
            GroupCount = size > 2500.0d ? 300 : size > 1500.0d ? 200 : size > 1000.0d ? 150 : size > 500.0d ? 100 : size > 300.0d ? 50 : size > 100.0d ? 30 : 20;
            vodInfo.playGroupCount = GroupCount;
            GroupIndex = (int) Math.floor(vodInfo.getplayIndex() / (GroupCount + 0.0f));
            if (GroupIndex < 0) {
                GroupIndex = 0;
            }
            int Groups = (int) Math.ceil(size / (GroupCount + 0.0f));
            for (int i = 0; i < Groups; i++) {
                mSeriesGroupView.setVisibility(View.VISIBLE);
                int s = (i * GroupCount) + 1;
                int e = (i + 1) * GroupCount;
                int name_s = s;
                int name_e = e;
                if (vodInfo.reverseSort) {
                    name_s = size - i * GroupCount;
                    name_e = size - (i + 1) * GroupCount;
                }
                List<VodInfo.VodSeries> info = new ArrayList<>();
                if (e < size) {
                    for (int j = s - 1; j < e; j++) {
                        info.add(vodSeries.get(j));
                    }
                    arrayList.add(new VodSeriesGroup(name_s + "-" + name_e));
                } else {
                    for (int j = s - 1; j < size; j++) {
                        info.add(vodSeries.get(j));
                    }
                    if (vodInfo.reverseSort) {
                        arrayList.add(new VodSeriesGroup(name_s + "-" + 1));
                    } else {
                        arrayList.add(new VodSeriesGroup(name_s + "-" + size));
                    }
                }
                uu.add(info);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return arrayList;
    }

    private void setTextShow(TextView view, String tag, String info) {
        if (info == null || info.trim().isEmpty()) {
            view.setVisibility(View.GONE);
            return;
        }
        view.setVisibility(View.VISIBLE);
        view.setText(Html.fromHtml(getHtml(tag, info)));
    }

    private String removeHtmlTag(String info) {
        if (info == null)
            return "";
        return info.replaceAll("\\<.*?\\>", "").replaceAll("\\s", "");
    }

    private void initViewModel() {
        sourceViewModel = new ViewModelProvider(this).get(SourceViewModel.class);
        sourceViewModel.detailResult.observe(this, new Observer<AbsXml>() {
            @Override
            public void onChanged(AbsXml absXml) {
                if (absXml != null && absXml.movie != null && absXml.movie.videoList != null && absXml.movie.videoList.size() > 0) {
                    showSuccess();
                    if (!TextUtils.isEmpty(absXml.msg) && !absXml.msg.equals("数据列表")) {
                        Toast.makeText(DetailActivity.this, absXml.msg, Toast.LENGTH_SHORT).show();
                        showEmpty();
                        return;
                    }
                    mVideo = absXml.movie.videoList.get(0);
                    mVideo.id = vodId;
                    if (TextUtils.isEmpty(mVideo.name)) mVideo.name = "片名";
                    vodInfo = new VodInfo();
                    vodInfo.setVideo(mVideo);
                    vodInfo.sourceKey = mVideo.sourceKey;
                    sourceKey = mVideo.sourceKey;

                    tvName.setText(mVideo.name);
                    if (jyDetailTitle != null) jyDetailTitle.setText(mVideo.name);
                    setTextShow(tvSite, getString(R.string.det_source), ApiConfig.get().getSource(firstsourceKey).getName());
                    if (jyPhone) {
                        tvSite.setText(ApiConfig.get().getSource(firstsourceKey).getName());
                        tvSite.setTextColor(0xFFFF5A2C);
                        tvSite.setVisibility(View.VISIBLE);
                    }
                    setTextShow(tvYear, getString(R.string.det_year), mVideo.year == 0 ? "" : String.valueOf(mVideo.year));
                    setTextShow(tvArea, getString(R.string.det_area), mVideo.area);
                    setTextShow(tvLang, getString(R.string.det_lang), mVideo.lang);
                    if (!firstsourceKey.equals(sourceKey)) {
                        setTextShow(tvType, getString(R.string.det_type), "[" + ApiConfig.get().getSource(sourceKey).getName() + "] 解析");
                    } else {
                        setTextShow(tvType, getString(R.string.det_type), mVideo.type);
                    }
                    setTextShow(tvActor, getString(R.string.det_actor), mVideo.actor);
                    setTextShow(tvDirector, getString(R.string.det_dir), mVideo.director);
                    String jyDes = removeHtmlTag(mVideo.des);
                    if (TextUtils.isEmpty(jyDes) && !TextUtils.isEmpty(removeHtmlTag(vodInfo.des))) {
                        jyDes = removeHtmlTag(vodInfo.des);
                    }
                    if (TextUtils.isEmpty(jyDes)) {
                        jyDes = "暂无简介";
                    }
                    setTextShow(tvDes, getString(R.string.det_des), jyDes);
                    if (jyPhone) {
                        tvDes.setText(jyDes);
                        tvDes.setTextColor(0xFF8C7466);
                        tvDes.setVisibility(View.VISIBLE);
                        // 聚映 0.1.65：简介默认两行，超出才给「展开全部」
                        jyDescExpanded = false;
                        jyApplyDescState();
                        jyCheckDescOverflow();
                    }
                    if (!TextUtils.isEmpty(mVideo.pic)) {
                        // takagen99 : Use Glide instead : Rounding Radius is in pixel
                        ImgUtil.load(mVideo.pic, ivThumb, 14);
                    } else {
                        ivThumb.setImageResource(R.drawable.img_loading_placeholder);
                    }

                    if (vodInfo.seriesMap != null && vodInfo.seriesMap.size() > 0) {
                        mGridViewFlag.setVisibility(View.VISIBLE);
                        mGridView.setVisibility(View.VISIBLE);
                        mEmptyPlayList.setVisibility(View.GONE);

                        VodInfo vodInfoRecord = RoomDataManger.getVodInfo(sourceKey, vodId);
                        // 读取历史记录
                        if (vodInfoRecord != null) {
                            jyHasHistory = true;
                            jyResumeIndex = Math.max(vodInfoRecord.playIndex, 0);
                            vodInfo.playIndex = Math.max(vodInfoRecord.playIndex, 0);
                            vodInfo.playGroup = Math.max(vodInfoRecord.playGroup, 0);
                            GroupIndex = vodInfo.playGroup;
                            vodInfo.playGroupCount = Math.max(vodInfoRecord.playGroupCount, 0);
                            GroupCount = vodInfo.playGroupCount;
                            vodInfo.playFlag = vodInfoRecord.playFlag;
                            vodInfo.playerCfg = vodInfoRecord.playerCfg;
                            vodInfo.reverseSort = vodInfoRecord.reverseSort;
                        } else {
                            jyHasHistory = false;
                            jyResumeIndex = 0;
                            vodInfo.playIndex = 0;
                            vodInfo.playGroup = 0;
                            vodInfo.playFlag = null;
                            vodInfo.playerCfg = "";
                            vodInfo.reverseSort = false;
                        }

                        if (vodInfo.reverseSort) {
                            vodInfo.reverse();
                        }

                        updateSortButtonText();

                        if (vodInfo.playFlag == null || !vodInfo.seriesMap.containsKey(vodInfo.playFlag))
                            vodInfo.playFlag = (String) vodInfo.seriesMap.keySet().toArray()[0];

                        int flagScrollTo = 0;
                        for (int j = 0; j < vodInfo.seriesFlags.size(); j++) {
                            VodInfo.VodSeriesFlag flag = vodInfo.seriesFlags.get(j);
                            if (flag.name.equals(vodInfo.playFlag)) {
                                flagScrollTo = j;
                                flag.selected = true;
                            } else
                                flag.selected = false;
                        }

                        seriesFlagAdapter.setNewData(vodInfo.seriesFlags);
                        mGridViewFlag.scrollToPosition(flagScrollTo);

                        refreshList();
                        if (jyPhone) {
                            // 聚映 0.1.33：手机端进入专辑先看介绍/分集，用户选中集数后才播放
                            llPlayerFragmentContainer.setVisibility(View.GONE);
                            llPlayerFragmentContainerBlock.setVisibility(View.VISIBLE);
                            ivThumb.setVisibility(View.VISIBLE);
                            jyPostAutoPlayIfNeeded();
                        } else if (showPreview) {
                            jumpToPlay();
                            llPlayerFragmentContainer.setVisibility(View.VISIBLE);
                            llPlayerFragmentContainerBlock.setVisibility(View.VISIBLE);
                            llPlayerFragmentContainerBlock.requestFocus();
                            toggleSubtitleTextSize();
                        }
                    } else {
                        mGridViewFlag.setVisibility(View.GONE);
                        mGridView.setVisibility(View.GONE);
                        tvPlay.setVisibility(View.GONE);
                        tvSort.setVisibility(View.GONE);
                        mEmptyPlayList.setVisibility(View.VISIBLE);
                    }
                } else {
                    showEmpty();
                    llPlayerFragmentContainer.setVisibility(View.GONE);
                    llPlayerFragmentContainerBlock.setVisibility(View.GONE);
                }
            }
        });
    }

    /**
     * 聚映 0.1.80m：历史页点「继续播放」→ 进专辑页后自动起播一次（等价于点播放键 jumpToPlay）。
     * 只在有历史进度、且剧集已就绪时触发；不再重复触发，从播放返回后不会二次起播。
     */
    private void jyPostAutoPlayIfNeeded() {
        if (!jyAutoPlayPending) return;
        jyAutoPlayPending = false;
        if (!jyHasHistory || vodInfo == null || vodInfo.seriesMap == null
                || vodInfo.seriesMap.isEmpty() || tvPlay == null) return;
        tvPlay.postDelayed(new Runnable() {
            @Override
            public void run() {
                try {
                    if (isFinishing() || jyStarted) return;
                    if (tvPlay.getVisibility() != View.VISIBLE) return;
                    com.github.tvbox.osc.util.JoyingLog.log("历史", "继续播放：自动起播 "
                            + (vodInfo == null ? "" : vodInfo.name));
                    jumpToPlay();
                } catch (Throwable th) {
                    com.github.tvbox.osc.util.JoyingLog.error("历史", "自动起播失败", th);
                }
            }
        }, 600);
    }

    /** 聚映：切换播放线路（原 refresh 内联逻辑抽出来，触摸点击与遥控选中共用） */
    private void switchFlag(View itemView, int position) {
        try {
            if (seriesFlagAdapter == null || position < 0 || position >= seriesFlagAdapter.getData().size()) {
                return;
            }
            String newFlag = seriesFlagAdapter.getData().get(position).name;
            if (vodInfo == null || vodInfo.seriesMap == null) {
                return;
            }
            if (!vodInfo.playFlag.equals(newFlag)) {
                for (int i = 0; i < vodInfo.seriesFlags.size(); i++) {
                    VodInfo.VodSeriesFlag flag = vodInfo.seriesFlags.get(i);
                    if (flag.name.equals(vodInfo.playFlag)) {
                        flag.selected = false;
                        seriesFlagAdapter.notifyItemChanged(i);
                        break;
                    }
                }
                VodInfo.VodSeriesFlag flag = vodInfo.seriesFlags.get(position);
                flag.selected = true;
                // clean pre flag select status
                java.util.List<VodInfo.VodSeries> old = vodInfo.seriesMap.get(vodInfo.playFlag);
                if (old != null && old.size() > vodInfo.getplayIndex()) {
                    old.get(vodInfo.playIndex).selected = false;
                }
                vodInfo.playFlag = newFlag;
                seriesFlagAdapter.notifyItemChanged(position);
                jyClearEdgeHold();
                jyCancelEdgeReturn();
                refreshList();
            }
            seriesFlagFocus = itemView;
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    private void updateSortButtonText() {
        if (vodInfo != null && vodInfo.seriesMap != null && vodInfo.seriesMap.size() > 0) {
            tvSort.setText(vodInfo.reverseSort ? R.string.det_sort_normal : R.string.det_sort);
        }
    }

    private String getHtml(String label, String content) {
        if (content == null) {
            content = "";
        }
        if (label.length() > 0) {
            label = label + ": ";
        }
        return label + "<font color=\"#FFFFFF\">" + content + "</font>";
    }

    private void initData() {
        Intent intent = getIntent();
        if (intent != null && intent.getExtras() != null) {
            Bundle bundle = intent.getExtras();
            loadDetail(bundle.getString("id", null), bundle.getString("sourceKey", ""));
        }
    }

    private void loadDetail(String vid, String key) {
        if (vid != null) {
            vodId = vid;
            sourceKey = key;
            firstsourceKey = key;
            showLoading();
            sourceViewModel.getDetail(sourceKey, vodId);

            boolean isVodCollect = RoomDataManger.isVodCollect(sourceKey, vodId);
            if (isVodCollect) {
                tvCollect.setText(getString(R.string.det_fav_star));
            } else {
                tvCollect.setText(getString(R.string.det_fav_unstar));
            }
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void refresh(RefreshEvent event) {
        if (event.type == RefreshEvent.TYPE_REFRESH) {
            if (event.obj != null) {
                if (event.obj instanceof Integer) {
                    int index = (int) event.obj;
                    int mGroupIndex = (int) Math.floor(index / (GroupCount + 0.0f));
                    boolean changeGroup = false;
                    if (mGroupIndex != GroupIndex) {
                        changeGroup = true;
                        seriesAdapter.getData().get(vodInfo.playIndex).selected = false;
                        seriesAdapter.notifyItemChanged(vodInfo.playIndex);
                        seriesGroupAdapter.getData().get(GroupIndex).selected = false;
                        seriesGroupAdapter.notifyItemChanged(GroupIndex);
                        seriesGroupAdapter.getData().get(mGroupIndex).selected = true;
                        seriesGroupAdapter.notifyItemChanged(mGroupIndex);
                        seriesAdapter.setNewData(uu.get(mGroupIndex));
                        GroupIndex = mGroupIndex;
                        mSeriesGroupView.scrollToPosition(mGroupIndex);
                    }
                    if (index != vodInfo.getplayIndex()) {
                        if (!changeGroup) {
                            seriesAdapter.getData().get(vodInfo.playIndex).selected = false;
                            seriesAdapter.notifyItemChanged(vodInfo.playIndex);
                        }
                        vodInfo.playIndex = index % GroupCount;
                        vodInfo.playGroup = index / GroupCount;
                        seriesAdapter.getData().get(vodInfo.playIndex).selected = true;
                        seriesAdapter.notifyItemChanged(vodInfo.playIndex);
                        mGridView.scrollToPosition(vodInfo.playIndex);
                        //保存历史
                        insertVod(firstsourceKey, vodInfo);
                    }
                } else if (event.obj instanceof JSONObject) {
                    vodInfo.playerCfg = ((JSONObject) event.obj).toString();
                    //保存历史
                    insertVod(firstsourceKey, vodInfo);
                }
            }
        } else if (event.type == RefreshEvent.TYPE_QUICK_SEARCH_SELECT) {
            if (event.obj != null) {
                Movie.Video video = (Movie.Video) event.obj;
                loadDetail(video.id, video.sourceKey);
            }
        } else if (event.type == RefreshEvent.TYPE_QUICK_SEARCH_WORD_CHANGE) {
            if (event.obj != null) {
                String word = (String) event.obj;
                switchSearchWord(word);
            }
        } else if (event.type == RefreshEvent.TYPE_QUICK_SEARCH_RESULT) {
            try {
                searchData(event.obj == null ? null : (AbsXml) event.obj);
            } catch (Exception e) {
                searchData(null);
            }
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void pushVod(RefreshEvent event) {
        if (event.type == RefreshEvent.TYPE_PUSH_VOD) {
            if (event.obj != null) {
                List<String> data = (List<String>) event.obj;
                OkGo.getInstance().cancelTag("pushVod");
                OkGo.<String>post("http://" + data.get(0) + ":" + data.get(1) + "/action")
                        .tag("pushVod")
                        .params("id", vodId)
                        .params("sourceKey", sourceKey)
                        .params("do", "mirror")
                        .execute(new AbsCallback<String>() {
                            @Override
                            public String convertResponse(okhttp3.Response response) throws Throwable {
                                if (response.body() != null) {
                                    return response.body().string();
                                } else {
                                    Toast.makeText(DetailActivity.this, "推送失败，填的地址可能不对", Toast.LENGTH_SHORT).show();
                                    throw new IllegalStateException("网络请求错误");
                                }
                            }

                            @Override
                            public void onSuccess(Response<String> response) {
                                String r = response.body();
                                if ("mirrored".equals(r))
                                    Toast.makeText(DetailActivity.this, "推送成功", Toast.LENGTH_SHORT).show();
                                else
                                    Toast.makeText(DetailActivity.this, "推送失败，远端tvbox版本不支持", Toast.LENGTH_SHORT).show();
                            }

                            @Override
                            public void onError(Response<String> response) {
                                super.onError(response);
                                Toast.makeText(DetailActivity.this, "推送失败，填的地址可能不对", Toast.LENGTH_SHORT).show();
                            }
                        });
            }
        }
    }

    private void switchSearchWord(String word) {
        OkGo.getInstance().cancelTag("quick_search");
        quickSearchData.clear();
        searchTitle = word;
        searchResult();
    }

    private void initCheckedSourcesForSearch() {
        mCheckSources = SearchHelper.getSourcesForSearch();
    }

    private void startQuickSearch() {
        initCheckedSourcesForSearch();
        if (hadQuickStart)
            return;
        hadQuickStart = true;
        OkGo.getInstance().cancelTag("quick_search");
        quickSearchWord.clear();
        searchTitle = mVideo.name;
        quickSearchData.clear();
        quickSearchWord.add(searchTitle);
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

        searchResult();
    }

    private void searchResult() {
        try {
            if (searchExecutorService != null) {
                searchExecutorService.shutdownNow();
                searchExecutorService = null;
            }
        } catch (Throwable th) {
            th.printStackTrace();
        }
        searchExecutorService = Executors.newFixedThreadPool(5);
        List<SourceBean> searchRequestList = new ArrayList<>();
        searchRequestList.addAll(ApiConfig.get().getSourceBeanList());
        SourceBean home = ApiConfig.get().getHomeSourceBean();
        searchRequestList.remove(home);
        searchRequestList.add(0, home);

        ArrayList<String> siteKey = new ArrayList<>();
        for (SourceBean bean : searchRequestList) {
            if (!bean.isSearchable() || !bean.isQuickSearch()) {
                continue;
            }
            if (mCheckSources != null && !mCheckSources.containsKey(bean.getKey())) {
                continue;
            }
            siteKey.add(bean.getKey());
        }
        for (String key : siteKey) {
            searchExecutorService.execute(new Runnable() {
                @Override
                public void run() {
                    sourceViewModel.getQuickSearch(key, searchTitle);
                }
            });
        }
    }

    private void searchData(AbsXml absXml) {
        if (absXml != null && absXml.movie != null && absXml.movie.videoList != null && absXml.movie.videoList.size() > 0) {
            List<Movie.Video> data = new ArrayList<>();
            for (Movie.Video video : absXml.movie.videoList) {
                // 去除当前相同的影片
                if (video.sourceKey.equals(sourceKey) && video.id.equals(vodId))
                    continue;
                data.add(video);
            }
            quickSearchData.addAll(data);
            EventBus.getDefault().post(new RefreshEvent(RefreshEvent.TYPE_QUICK_SEARCH, data));
        }
    }

    private void insertVod(String sourceKey, VodInfo vodInfo) {
        try {
            vodInfo.playNote = vodInfo.seriesMap.get(vodInfo.playFlag).get(vodInfo.getplayIndex()).name;
        } catch (Throwable th) {
            vodInfo.playNote = "";
        }
        RoomDataManger.insertVodRecord(sourceKey, vodInfo);
        EventBus.getDefault().post(new RefreshEvent(RefreshEvent.TYPE_HISTORY_REFRESH));
    }

    @Override
    protected void onDestroy() {
        jyCancelEdgeReturn();
        jyCancelAllReturn();
        super.onDestroy();
        // 注销广播接收器
        if (mHomeKeyReceiver != null) {
            unregisterReceiver(mHomeKeyReceiver);
            mHomeKeyReceiver = null;
        }
        try {
            if (searchExecutorService != null) {
                searchExecutorService.shutdownNow();
                searchExecutorService = null;
            }
        } catch (Throwable th) {
            th.printStackTrace();
        }
        OkGo.getInstance().cancelTag("fenci");
        OkGo.getInstance().cancelTag("detail");
        OkGo.getInstance().cancelTag("quick_search");
        OkGo.getInstance().cancelTag("pushVod");
        EventBus.getDefault().unregister(this);
        if (!showPreview) Thunder.stop(true);
    }

    @Override
    public void onUserLeaveHint() {
        // takagen99 : Additional check for external player
        if (supportsPiPMode() && showPreview && !playFragment.extPlay && Hawk.get(HawkConfig.BACKGROUND_PLAY_TYPE, 0) == 2) {
            // 创建一个Intent对象，模拟按下Home键
            try { //部分电视使用该方法启动首页闪退比如小米的澎湃OS
                Intent intent = new Intent(Intent.ACTION_MAIN);
                intent.addCategory(Intent.CATEGORY_HOME);
                startActivity(intent);
            } catch (SecurityException e) {
                e.printStackTrace();
                ToastUtils.showShort("画中画 开启失败!");
                return;
            }
            // Calculate Video Resolution
            int vWidth = playFragment.mVideoView.getVideoSize()[0];
            int vHeight = playFragment.mVideoView.getVideoSize()[1];
            Rational ratio = null;
            if (vWidth != 0) {
                if ((((double) vWidth) / ((double) vHeight)) > 2.39) {
                    vHeight = (int) (((double) vWidth) / 2.35);
                }
                ratio = new Rational(vWidth, vHeight);
            } else {
                ratio = new Rational(16, 9);
            }
            List<RemoteAction> actions = new ArrayList<>();
            actions.add(generateRemoteAction(android.R.drawable.ic_media_previous, BROADCAST_ACTION_PREV, "Prev", "Play Previous"));
            actions.add(generateRemoteAction(android.R.drawable.ic_media_play, BROADCAST_ACTION_PLAYPAUSE, "Play", "Play/Pause"));
            actions.add(generateRemoteAction(android.R.drawable.ic_media_next, BROADCAST_ACTION_NEXT, "Next", "Play Next"));
            PictureInPictureParams params = new PictureInPictureParams.Builder()
                    .setAspectRatio(ratio)
                    .setActions(actions).build();
            if (!fullWindows) {
                toggleFullPreview();
            }
            enterPictureInPictureMode(params);
            playFragment.getVodController().hideBottom();
            playFragment.getPlayer().postDelayed(() -> {
                if (!playFragment.getPlayer().isPlaying()) {
                    playFragment.getVodController().togglePlay();
                }
            }, 400);
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.O)
    private RemoteAction generateRemoteAction(int iconResId, int actionCode, String title, String desc) {
        final PendingIntent intent =
                PendingIntent.getBroadcast(
                        DetailActivity.this,
                        actionCode,
                        new Intent(BROADCAST_ACTION).putExtra("action", actionCode),
                        0);
        final Icon icon = Icon.createWithResource(DetailActivity.this, iconResId);
        return (new RemoteAction(icon, title, desc, intent));
    }

    /**
     * 事件接收广播(画中画/后台播放点击事件)
     *
     * @param isRegister 注册/注销
     */
    private void registerActionReceiver(boolean isRegister) {
        if (isRegister) {
            pipActionReceiver = new BroadcastReceiver() {

                @Override
                public void onReceive(Context context, Intent intent) {
                    if (intent == null || !intent.getAction().equals(BROADCAST_ACTION) || playFragment.getVodController() == null) {
                        return;
                    }

                    int currentStatus = intent.getIntExtra("action", 1);
                    if (currentStatus == BROADCAST_ACTION_PREV) {
                        playFragment.playPrevious();
                    } else if (currentStatus == BROADCAST_ACTION_PLAYPAUSE) {
                        playFragment.getVodController().togglePlay();
                    } else if (currentStatus == BROADCAST_ACTION_NEXT) {
                        playFragment.playNext(false);
                    }
                }
            };
            registerReceiver(pipActionReceiver, new IntentFilter(BROADCAST_ACTION));

        } else {
            if (pipActionReceiver != null) {
                unregisterReceiver(pipActionReceiver);
                pipActionReceiver = null;
            }
            if (playFragment.getPlayer().isPlaying()) {
                playFragment.getVodController().togglePlay();
            }
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode);
        registerActionReceiver(supportsPiPMode() && isInPictureInPictureMode);
    }

    /**
     * 后台播放服务开关,开启时注册操作广播,关闭时注销
     */
    private void playServerSwitch(boolean open) {
        if (open) {
            VodInfo.VodSeries vod = vodInfo.seriesMap.get(vodInfo.playFlag).get(vodInfo.playIndex);
            PlayService.start(playFragment.getPlayer(), vodInfo.name + "&&" + vod.name);
            registerActionReceiver(true);
        } else {
            if (ServiceUtils.isServiceRunning(PlayService.class)) {
                PlayService.stop();
                registerActionReceiver(false);
            }
        }
    }

    /** 聚映 0.1.67：横竖屏切换后按当前方向重新校正播放区高度（防止残留横屏尺寸导致上下黑边） */
    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // 0.1.79s：横竖屏切换先收掉右侧抽屉，避免浮层留在旧坐标上
        try {
            com.github.tvbox.osc.ui.widget.JyPopPanel.dismissShowing();
        } catch (Throwable ignored) {
        }
        if (jyPhone && !jyLandscape) {
            jyApplyCoverHeight();
            jyWatchVideoRatio();
        }
        // 聚映 0.1.76：横屏是整屏播放，选集面板必须收回，否则会盖住下半屏
        closeAllPanel();
        jyCancelEdgeReturn();
        // 聚映 0.1.71：横竖屏切换后刷新控制条（竖屏不显示时间）
        if (playFragment != null) playFragment.applyOrientationUi();
    }

    public void onBackPressed() {
        if (jyPhone && jyLandscape) {
            jyExitLandscape();
            return;
        }
        if (jyPhone) {
            if (playFragment != null && playFragment.getPlayer() != null) {
                playFragment.mVideoView.release();
            }
            super.onBackPressed();
            return;
        }
        boolean showPreview = Hawk.get(HawkConfig.SHOW_PREVIEW, true);
        if (fullWindows) {
            if (playFragment.onBackPressed())
                return;
            playFragment.getVodController().mProgressTop.setVisibility(View.INVISIBLE);
            toggleFullPreview();
            mGridView.requestFocus();
            return;
        } else if (seriesSelect) {
            if (seriesFlagFocus != null && !seriesFlagFocus.isFocused()) {
                seriesFlagFocus.requestFocus();
                return;
            }
        } else if (showPreview && playFragment != null) {
            playFragment.setPlayTitle(false);
            playFragment.mVideoView.release();
        }
        super.onBackPressed();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event != null && playFragment != null && fullWindows) {
            if (playFragment.dispatchKeyEvent(event)) {
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    // takagen99 : Commented out to allow monitor Click Event
    //@Override
    //public boolean dispatchTouchEvent(MotionEvent ev) {
    //    if (showPreview && !fullWindows) {
    //        Rect editTextRect = new Rect();
    //        llPlayerFragmentContainerBlock.getHitRect(editTextRect);
    //        if (editTextRect.contains((int) ev.getX(), (int) ev.getY())) {
    //            return true;
    //        }
    //    }
    //    return super.dispatchTouchEvent(ev);
    //}


    /**
     * 聚映 0.1.31 选集布局：横带 <-> 方阵
     */
    private void jyApplySeriesBand() {
        jySeriesAllMode = false;
        mGridView.setLayoutManager(new V7LinearLayoutManager(this.mContext, 0, false));
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) mGridView.getLayoutParams();
        lp.height = Math.round(140 * getResources().getDisplayMetrics().density);
        mGridView.setLayoutParams(lp);
        mGridView.setPadding(getResources().getDimensionPixelSize(R.dimen.vs_10), 0,
                getResources().getDimensionPixelSize(R.dimen.vs_10), 0);
        mGridView.setClipToPadding(false);
        if (jySeriesAllBtn != null) jySeriesAllBtn.setText("全部");
    }

    /** 聚映 0.1.66：播放区宽度铺满屏宽，高度按视频原始比例算（不再固定高度导致拉伸/黑边） */
    private void jyApplyCoverHeight() {
        if (!jyPhone || jyLandscape) return;
        View cover = findViewById(R.id.jyCoverFrame);
        View root = findViewById(R.id.jyDetailRoot);
        if (cover == null) return;
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) cover.getLayoutParams();
        if (lp == null) return;
        // 竖屏恒定取"屏幕短边"作宽度：横屏刚切回时 root 还是横屏尺寸，
        // 用短边可以避免把横屏宽度（如 2400px）当成竖屏宽度算出超高播放区（上下大黑边）
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        int w = Math.min(dm.widthPixels, dm.heightPixels);
        if (w <= 0) return;
        float ratio = (jyVideoRatio > 0.2f && jyVideoRatio < 3.2f) ? jyVideoRatio : 9f / 16f;
        int h = Math.round(w * ratio);
        if (lp.height != h) {
            lp.height = h;
            cover.setLayoutParams(lp);
        }
    }

    /** 聚映 0.1.66：轮询播放器上报的视频宽高，拿到真实比例后校正播放区高度 */
    private void jyWatchVideoRatio() {
        if (!jyPhone || llPlayerFragmentContainer == null) return;
        if (jyRatioPoll != null) {
            llPlayerFragmentContainer.removeCallbacks(jyRatioPoll);
            jyRatioPoll = null;
        }
        final int[] tries = {0};
        jyRatioPoll = new Runnable() {
            @Override
            public void run() {
                tries[0]++;
                int vw = 0;
                int vh = 0;
                try {
                    if (playFragment != null && playFragment.mVideoView != null) {
                        int[] sz = playFragment.mVideoView.getVideoSize();
                        if (sz != null && sz.length >= 2) {
                            vw = sz[0];
                            vh = sz[1];
                        }
                    }
                } catch (Throwable th) {
                    th.printStackTrace();
                }
                if (vw > 1 && vh > 1) {
                    float r = vh / (float) vw;
                    if (Math.abs(r - jyVideoRatio) > 0.01f) {
                        jyVideoRatio = r;
                        jyApplyCoverHeight();
                    }
                }
                if (tries[0] < 30 && llPlayerFragmentContainer != null) {
                    llPlayerFragmentContainer.postDelayed(this, 400);
                }
            }
        };
        llPlayerFragmentContainer.postDelayed(jyRatioPoll, 400);
    }

    /** 聚映 0.1.66：把当前播放集挪到选集带正中（只在播集变化时触发一次，之后用户可自由滑动） */
    private void jyCenterSeries(final int index) {
        if (mGridView == null || index < 0) return;
        final int target = index;
        mGridView.postDelayed(new Runnable() {
            int tries = 0;

            @Override
            public void run() {
                tries++;
                int w = mGridView.getWidth();
                if (w <= 0) {
                    if (tries < 4) mGridView.postDelayed(this, 120);
                    return;
                }
                for (int i = 0; i < mGridView.getChildCount(); i++) {
                    View c = mGridView.getChildAt(i);
                    if (c == null) continue;
                    int p;
                    try {
                        p = mGridView.getChildAdapterPosition(c);
                    } catch (Throwable th) {
                        continue;
                    }
                    if (p == target) {
                        int dx = (c.getLeft() + c.getRight()) / 2 - w / 2;
                        if (Math.abs(dx) > 1) mGridView.smoothScrollBy(dx, 0);
                        return;
                    }
                }
                mGridView.scrollToPosition(target);
                if (tries < 4) mGridView.postDelayed(this, 150);
            }
        }, 80);
    }

    /** 聚映 0.1.66：正序/倒序切换，播集本身不变（只换排列方向） */
    private void jyToggleSort() {
        if (vodInfo == null || vodInfo.seriesMap == null || vodInfo.seriesMap.size() <= 0) return;
        try {
            List<VodInfo.VodSeries> list = vodInfo.seriesMap.get(vodInfo.playFlag);
            if (list == null || list.isEmpty()) return;
            int cur = Math.max(vodInfo.getplayIndex(), 0);
            VodInfo.VodSeries curItem = cur < list.size() ? list.get(cur) : null;
            if (curItem != null) curItem.selected = false;
            vodInfo.reverseSort = !vodInfo.reverseSort;
            preFlag = "";
            vodInfo.reverse();
            if (curItem != null) {
                int ni = list.indexOf(curItem);
                if (ni >= 0) {
                    vodInfo.playIndex = ni;
                    vodInfo.playGroup = 0;
                }
                curItem.selected = true;
            }
            // 聚映 0.1.75：正序/倒序都回到列表开头（只定位，不改选中/播放集）
            jyEdgeHold = 1;
            jyEdgeHoldAt = android.os.SystemClock.uptimeMillis();
            refreshList();
            insertVod(firstsourceKey, vodInfo);
            updateSortButtonText();
            jyUpdateSortBtnText();
            // 聚映 0.1.76：面板开着时点排序，跟横带一样回到列表顶部
            if (jyAllPanel != null && jyAllPanel.getVisibility() == View.VISIBLE) {
                jyAllJumpToTop();
            }
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    /** 聚映 0.1.74：定位意图是否仍在生效（2 秒内），过期即失效，避免拖累后续刷新 */
    private boolean jyEdgeHoldValid() {
        return jyEdgeHold != 0
                && (android.os.SystemClock.uptimeMillis() - jyEdgeHoldAt) < 2000L;
    }

    private void jyClearEdgeHold() {
        jyEdgeHold = 0;
    }

    /**
     * 聚映 0.1.75：把选集带回滚到列表开头。
     * scrollToPosition 在 V7 布局管理器下不可靠（数据刚换、目标项还没布局时会被忽略，只挪了一格就停住），
     * 所以直接按像素滚到最左，再用 0 号子项的真实坐标补一次对齐，隔 260ms 复校两拍防止被后续刷新改回。
     */
    private void jyJumpToHead() {
        if (mGridView == null) return;
        mGridView.scrollBy(-1000000, 0);
        jyHeadAlign(0);
        jyScheduleEdgeReturn();
    }

    /** 聚映 0.1.76：5 秒内用户没点选集、也没自己滑选集带，就回到正在播放那一集居中 */
    private void jyScheduleEdgeReturn() {
        if (mGridView == null || jyEdgeReturnTask != null) return;
        jyEdgeReturnTask = new Runnable() {
            @Override
            public void run() {
                jyEdgeReturnTask = null;
                try {
                    if (isFinishing() || mGridView == null || vodInfo == null) return;
                    jyEdgeHold = 0;
                    jyCenterSeries(Math.max(vodInfo.getplayIndex(), 0));
                } catch (Throwable th) {
                    th.printStackTrace();
                }
            }
        };
        mGridView.postDelayed(jyEdgeReturnTask, 5000L);
    }

    private void jyCancelEdgeReturn() {
        if (jyEdgeReturnTask != null && mGridView != null) {
            mGridView.removeCallbacks(jyEdgeReturnTask);
        }
        jyEdgeReturnTask = null;
    }

    /** 聚映 0.1.76：横带手动滑完、停稳后，若播放集不在正中才挂 5 秒回位 */
    private void jyArmStripReturn() {
        try {
            if (isFinishing() || mGridView == null || vodInfo == null) return;
            if (jyAllPanel != null && jyAllPanel.getVisibility() == View.VISIBLE) return;
            if (jyStripPlayingCentered()) return;
            jyScheduleEdgeReturn();
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    private boolean jyStripPlayingCentered() {
        if (mGridView == null || vodInfo == null) return false;
        int idx = Math.max(vodInfo.getplayIndex(), 0);
        int tolerance = (int) (40 * getResources().getDisplayMetrics().density);
        for (int i = 0; i < mGridView.getChildCount(); i++) {
            View c = mGridView.getChildAt(i);
            if (c == null) continue;
            int p;
            try {
                p = mGridView.getChildAdapterPosition(c);
            } catch (Throwable th) {
                continue;
            }
            if (p == idx) {
                int dx = (c.getLeft() + c.getRight()) / 2 - mGridView.getWidth() / 2;
                return Math.abs(dx) <= tolerance;
            }
        }
        return false;
    }

    /** 聚映 0.1.76：面板竖列表手动滑完停稳后，5 秒没动作就回播放集 */
    private void jyArmAllReturn() {
        try {
            if (isFinishing() || jyAllListView == null || vodInfo == null) return;
            if (jyAllPanel == null || jyAllPanel.getVisibility() != View.VISIBLE) return;
            jyAllScheduleReturn();
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    private void jyAllScheduleReturn() {
        if (jyAllListView == null || jyAllReturnTask != null) return;
        jyAllReturnTask = new Runnable() {
            @Override
            public void run() {
                jyAllReturnTask = null;
                try {
                    if (isFinishing() || jyAllListView == null || vodInfo == null) return;
                    if (jyAllPanel == null || jyAllPanel.getVisibility() != View.VISIBLE) return;
                    jyAllScrollToPlaying();
                } catch (Throwable th) {
                    th.printStackTrace();
                }
            }
        };
        jyAllListView.postDelayed(jyAllReturnTask, 5000L);
    }

    private void jyCancelAllReturn() {
        if (jyAllReturnTask != null && jyAllListView != null) {
            jyAllListView.removeCallbacks(jyAllReturnTask);
        }
        jyAllReturnTask = null;
    }

    /** 聚映 0.1.76：面板点排序后回到列表顶部（与横带一致），然后再挂 5 秒回位 */
    private void jyAllJumpToTop() {
        if (jyAllListView == null) return;
        jyAllListView.scrollBy(0, -1000000);
        jyAllAlignTop(0);
        jyAllScheduleReturn();
    }

    private void jyAllAlignTop(final int pass) {
        if (jyAllListView == null) return;
        jyAllListView.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (jyAllListView == null) return;
                if (jyAllPanel == null || jyAllPanel.getVisibility() != View.VISIBLE) return;
                View first = null;
                for (int i = 0; i < jyAllListView.getChildCount(); i++) {
                    View c = jyAllListView.getChildAt(i);
                    if (c == null) continue;
                    int p;
                    try {
                        p = jyAllListView.getChildAdapterPosition(c);
                    } catch (Throwable th) {
                        continue;
                    }
                    if (p == 0) {
                        first = c;
                        break;
                    }
                }
                if (first != null) {
                    int dx = first.getTop() - jyAllListView.getPaddingTop();
                    if (Math.abs(dx) > 1) jyAllListView.scrollBy(0, dx);
                }
                if (pass < 2) {
                    jyAllListView.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            jyAllAlignTop(pass + 1);
                        }
                    }, 260);
                }
            }
        }, 90);
    }

    /** 聚映 0.1.76：面板竖列表滚回正在播放那一集，尽量放到视口中间 */
    private void jyAllScrollToPlaying() {
        jyAllScrollToPlaying(0);
    }

    private void jyAllScrollToPlaying(final int tries) {
        if (jyAllListView == null || vodInfo == null || tries > 3) return;
        final int idx = Math.max(vodInfo.getplayIndex(), 0);
        jyAllListView.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (jyAllListView == null) return;
                View child = null;
                for (int i = 0; i < jyAllListView.getChildCount(); i++) {
                    View c = jyAllListView.getChildAt(i);
                    if (c == null) continue;
                    int p;
                    try {
                        p = jyAllListView.getChildAdapterPosition(c);
                    } catch (Throwable th) {
                        continue;
                    }
                    if (p == idx) {
                        child = c;
                        break;
                    }
                }
                if (child != null) {
                    int dy = (child.getTop() + child.getBottom()) / 2 - jyAllListView.getHeight() / 2;
                    if (Math.abs(dy) > 2) jyAllListView.smoothScrollBy(0, dy);
                } else {
                    jyAllListView.scrollToPosition(idx);
                    jyAllListView.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            jyAllScrollToPlaying(tries + 1);
                        }
                    }, 150);
                }
            }
        }, 90);
    }

    private void jyHeadAlign(final int pass) {
        if (mGridView == null || !jyEdgeHoldValid()) return;
        mGridView.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (mGridView == null || !jyEdgeHoldValid()) return;
                View first = null;
                for (int i = 0; i < mGridView.getChildCount(); i++) {
                    View c = mGridView.getChildAt(i);
                    if (c == null) continue;
                    int p;
                    try {
                        p = mGridView.getChildAdapterPosition(c);
                    } catch (Throwable th) {
                        continue;
                    }
                    if (p == 0) {
                        first = c;
                        break;
                    }
                }
                if (first != null) {
                    int dx = first.getLeft() - mGridView.getPaddingLeft();
                    if (Math.abs(dx) > 1) mGridView.scrollBy(dx, 0);
                }
                if (pass < 2) {
                    mGridView.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            jyHeadAlign(pass + 1);
                        }
                    }, 260);
                }
            }
        }, 90);
    }

    /** 聚映 0.1.74：集数 ≤ 1 时隐藏「正序/倒序」，> 1 时恢复（电视端本就不显示） */
    private void jyUpdateSortBtnVisibility(int count) {
        if (jySeriesSortBtn == null) return;
        if (ScreenUtils.isTv(this)) {
            jySeriesSortBtn.setVisibility(View.GONE);
            if (jyAllSortBtn != null) jyAllSortBtn.setVisibility(View.GONE);
            return;
        }
        jySeriesSortBtn.setVisibility(count <= 1 ? View.GONE : View.VISIBLE);
        if (jyAllSortBtn != null) {
            jyAllSortBtn.setVisibility(count <= 1 ? View.GONE : View.VISIBLE);
        }
    }

    private void jyUpdateSortBtnText() {
        String txt = vodInfo != null && vodInfo.reverseSort ? "倒序" : "正序";
        if (jySeriesSortBtn != null) jySeriesSortBtn.setText(txt);
        // 聚映 0.1.76：面板里的排序按钮与横带同文案
        if (jyAllSortBtn != null) jyAllSortBtn.setText(txt);
    }

    /** 聚映 0.1.65：打开「全部」面板，从播放画面下沿开始，不遮挡播放区 */
    private void openAllPanel() {
        if (jyAllPanel == null || vodInfo == null) return;
        jyRefreshAllPanel();
        final View scroll = findViewById(R.id.jyDetailScroll);
        if (scroll instanceof ScrollView) {
            ((ScrollView) scroll).smoothScrollTo(0, 0);
        }
        jyAllPanel.post(new Runnable() {
            @Override
            public void run() {
                int top = 0;
                View cover = findViewById(R.id.jyCoverFrame);
                View root = findViewById(R.id.jyDetailRoot);
                if (cover != null && root != null) {
                    int[] a = new int[2];
                    int[] b = new int[2];
                    cover.getLocationInWindow(a);
                    root.getLocationInWindow(b);
                    top = a[1] + cover.getHeight() - b[1];
                }
                if (top < 0) top = 0;
                ViewGroup.LayoutParams raw = jyAllPanel.getLayoutParams();
                if (raw instanceof ViewGroup.MarginLayoutParams) {
                    ((ViewGroup.MarginLayoutParams) raw).topMargin = top;
                    jyAllPanel.setLayoutParams(raw);
                }
                jyAllPanel.setVisibility(View.VISIBLE);
                jyAllPanel.bringToFront();
                if (jyAllListView != null && vodInfo != null) {
                    final int idx = Math.max(vodInfo.getplayIndex(), 0);
                    jyAllListView.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            jyAllListView.scrollToPosition(idx);
                        }
                    }, 80);
                }
            }
        });
    }

    private void closeAllPanel() {
        jyCancelAllReturn();
        if (jyAllPanel != null) jyAllPanel.setVisibility(View.GONE);
    }

    /** 面板里的数据：当前线路的全部集数 + 线路列表 + 集数统计 */
    private void jyRefreshAllPanel() {
        try {
            if (vodInfo == null) return;
            List<VodInfo.VodSeries> list = vodInfo.seriesMap == null ? null : vodInfo.seriesMap.get(vodInfo.playFlag);
            if (list == null) list = new ArrayList<>();
            if (jyAllSeriesAdapter != null) {
                jyAllSeriesAdapter.setCover(mVideo == null ? "" : mVideo.pic);
                jyAllSeriesAdapter.setNewData(list);
            }
            if (jyAllFlagAdapter != null && vodInfo.seriesFlags != null) {
                jyAllFlagAdapter.setNewData(vodInfo.seriesFlags);
            }
            if (jyAllCount != null) jyAllCount.setText("共 " + list.size() + " 集");
            // 聚映 0.1.76：面板排序按钮的文案/显隐跟集数同步
            jyUpdateSortBtnVisibility(list.size());
            jyUpdateSortBtnText();
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    /** 面板里点了某一集：直接切到这一集并开始播放 */
    private void jySelectSeries(int position) {
        try {
            if (vodInfo == null) return;
            List<VodInfo.VodSeries> list = vodInfo.seriesMap.get(vodInfo.playFlag);
            if (list == null || position < 0 || position >= list.size()) return;
            for (int i = 0; i < list.size(); i++) {
                list.get(i).selected = (i == position);
            }
            vodInfo.playIndex = position;
            vodInfo.playGroup = 0;
            if (seriesAdapter != null) seriesAdapter.notifyDataSetChanged();
            if (jyAllSeriesAdapter != null) jyAllSeriesAdapter.notifyDataSetChanged();
            closeAllPanel();
            jyClearEdgeHold();
            jyCancelEdgeReturn();
            jyCancelAllReturn();
            jyCenterSeries(position);
            jumpToPlay();
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    /** 简介默认两行，超出才显示展开入口 */
    private void jyApplyDescState() {
        if (tvDes == null) return;
        tvDes.setMaxLines(jyDescExpanded ? 200 : 2);
        tvDes.setEllipsize(jyDescExpanded ? null : TextUtils.TruncateAt.END);
        if (jyDescToggle != null) {
            jyDescToggle.setText(jyDescExpanded ? "收起 ∧" : "展开全部 ∨");
        }
    }

    private void jyCheckDescOverflow() {
        if (tvDes == null || jyDescToggle == null) return;
        tvDes.post(new Runnable() {
            @Override
            public void run() {
                try {
                    CharSequence t = tvDes.getText();
                    if (t == null) return;
                    int w = tvDes.getWidth() - tvDes.getPaddingLeft() - tvDes.getPaddingRight();
                    if (w <= 0) return;
                    StaticLayout sl = new StaticLayout(t, tvDes.getPaint(), w,
                            Layout.Alignment.ALIGN_NORMAL, 1.0f, tvDes.getLineSpacingExtra(), false);
                    jyDescToggle.setVisibility(sl.getLineCount() > 2 ? View.VISIBLE : View.GONE);
                } catch (Throwable th) {
                    th.printStackTrace();
                }
            }
        });
    }

    // ===================== 聚映 0.1.79：播放页右侧「选集」抽屉 =====================

    private int jyPanelDp(int v) {
        return (int) (getResources().getDisplayMetrics().density * v + 0.5f);
    }

    private com.github.tvbox.osc.ui.widget.JyPopPanel jyEpPanel;

    public void jyShowEpisodePanel(View anchor) {
        if (vodInfo == null || vodInfo.seriesMap == null || vodInfo.playFlag == null) return;
        final java.util.List<VodInfo.VodSeries> list = vodInfo.seriesMap.get(vodInfo.playFlag);
        if (list == null || list.isEmpty()) return;

        jyEpPanel = new com.github.tvbox.osc.ui.widget.JyPopPanel(this,
                com.github.tvbox.osc.ui.widget.JyPopPanel.WIDTH_DP);
        final com.github.tvbox.osc.ui.widget.JyPopPanel panel = jyEpPanel;
        panel.setHeader("选集", "共 " + list.size() + " 集");
        jyFillEpisodeHeader(panel);
        jyFillEpisodeBody(panel);
        // 0.1.79l：和其它二级页一样，从播放窗口右上角展开
        if (playFragment != null && playFragment.getVodController() != null) {
            playFragment.getVodController().jyShowPanel(panel);
        } else {
            panel.showRight(anchor);
        }
        // 0.1.79：默认落在「正在播」的那一集上（居中），不再永远从第 1 集开始
        panel.scrollBodyToCenter(jyEpCurrentRow);
    }

    /** 标题与副标题：共 N 集 · 当前第 X 集（排序胶囊放到「剧集」分段行右侧，跟参考图一致） */
    private void jyFillEpisodeHeader(com.github.tvbox.osc.ui.widget.JyPopPanel panel) {
        if (vodInfo == null || vodInfo.playFlag == null) return;
        java.util.List<VodInfo.VodSeries> list = vodInfo.seriesMap.get(vodInfo.playFlag);
        int cur = vodInfo.getplayIndex() + 1;
        if (list != null && cur < 1) cur = 1;
        panel.setSubtitle("共 " + (list == null ? 0 : list.size()) + " 集 · 当前第 " + cur
                + " 集 · " + (vodInfo.playFlag == null ? "" : vodInfo.playFlag));
        panel.getHeaderActions().removeAllViews();
    }

    /** 浮层内容：多线路 chips + 「剧集」分段（右侧正序/倒序胶囊）+ 全集卡片行 */
    private void jyFillEpisodeBody(com.github.tvbox.osc.ui.widget.JyPopPanel panel) {
        if (vodInfo == null || vodInfo.playFlag == null) return;
        final java.util.List<VodInfo.VodSeries> list = vodInfo.seriesMap.get(vodInfo.playFlag);
        if (list == null) return;

        LinearLayout body = panel.getBody();
        body.removeAllViews();

        // 线路 chips（0.1.79r：线路多时超宽，改成横向可滑动，滑到最右能看到最后一条线路）
        if (vodInfo.seriesFlags != null && vodInfo.seriesFlags.size() > 1) {
            android.widget.HorizontalScrollView hsv = new android.widget.HorizontalScrollView(this);
            hsv.setHorizontalScrollBarEnabled(false);
            hsv.setOverScrollMode(View.OVER_SCROLL_NEVER);
            hsv.setFillViewport(true);

            LinearLayout flags = new LinearLayout(this);
            flags.setOrientation(LinearLayout.HORIZONTAL);
            flags.setGravity(android.view.Gravity.CENTER_VERTICAL);
            for (final VodInfo.VodSeriesFlag flag : vodInfo.seriesFlags) {
                boolean on = flag.name != null && flag.name.equals(vodInfo.playFlag);
                TextView chip = jyEpisodeChip(flag.name, on);
                chip.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        panel.dismiss();
                        jySwitchFlagFromPanel(flag.name);
                    }
                });
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, jyPanelDp(26));
                clp.setMarginEnd(jyPanelDp(6));
                flags.addView(chip, clp);
            }
            hsv.addView(flags, new android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            flp.topMargin = jyPanelDp(12);
            body.addView(hsv, flp);

            // 选中线路若在可视区外，进入面板时自动滚到能看见的位置
            final android.widget.HorizontalScrollView sc = hsv;
            final LinearLayout fl = flags;
            sc.post(new Runnable() {
                @Override
                public void run() {
                    for (int i = 0; i < fl.getChildCount(); i++) {
                        View ch = fl.getChildAt(i);
                        if (ch instanceof TextView && ((TextView) ch).getCurrentTextColor() == 0xFFFFFFFF) {
                            int left = ch.getLeft() - jyPanelDp(8);
                            sc.smoothScrollTo(Math.max(0, left), 0);
                            break;
                        }
                    }
                }
            });
        }

        // 「剧集 ——— 正序⇅」
        LinearLayout sec = new LinearLayout(this);
        sec.setOrientation(LinearLayout.HORIZONTAL);
        sec.setGravity(android.view.Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, jyPanelDp(24));
        slp.topMargin = jyPanelDp(12);
        slp.bottomMargin = jyPanelDp(8);
        sec.setLayoutParams(slp);

        TextView lbl = new TextView(this);
        lbl.setText("剧集");
        lbl.setTextSize(10.5f);
        lbl.setTextColor(0xFF9E9893);
        lbl.setLetterSpacing(0.12f);
        sec.addView(lbl, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View line = new View(this);
        line.setBackgroundColor(0x1FFFFFFF);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0, jyPanelDp(1), 1f);
        llp.setMarginStart(jyPanelDp(8));
        sec.addView(line, llp);

        boolean desc = vodInfo.reverseSort;
        TextView sort = new TextView(this);
        sort.setText(desc ? "倒序" : "正序");
        sort.setTextSize(10.5f);
        sort.setTextColor(0xFF8C7466);
        sort.setGravity(android.view.Gravity.CENTER);
        sort.setBackgroundResource(R.drawable.jy_sort_pill);
        sort.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.jy_ic_sort_arrows, 0, 0, 0);
        sort.setCompoundDrawablePadding(jyPanelDp(3));
        sort.setPadding(jyPanelDp(8), 0, jyPanelDp(8), 0);
        sort.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                jyToggleEpisodeOrder(panel);
            }
        });
        LinearLayout.LayoutParams sortLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, jyPanelDp(22));
        sortLp.setMarginStart(jyPanelDp(8));
        sec.addView(sort, sortLp);
        body.addView(sec);

        int current = vodInfo.getplayIndex();
        jyEpCurrentRow = null;
        for (int i = 0; i < list.size(); i++) {
            VodInfo.VodSeries series = list.get(i);
            boolean on = i == current;
            String nm = series.name;
            if (nm == null || nm.trim().length() == 0) nm = "第 " + (i + 1) + " 集";

            LinearLayout row = com.github.tvbox.osc.ui.widget.JyPlayerPanels
                    .cardRow(this, nm, on, "播放 ›", "在播");
            if (on) jyEpCurrentRow = row;
            final String seriesUrl = series.url;
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    panel.dismiss();
                    // 用 url 找下标：正序/倒序切过之后下标会变，按 url 定位最稳
                    java.util.List<VodInfo.VodSeries> cur = vodInfo.seriesMap.get(vodInfo.playFlag);
                    int idx = -1;
                    for (int k = 0; cur != null && k < cur.size(); k++) {
                        if (cur.get(k).url != null && cur.get(k).url.equals(seriesUrl)) {
                            idx = k;
                            break;
                        }
                    }
                    if (idx >= 0) jyPlaySeriesFromPanel(idx);
                }
            });
            body.addView(row);
        }
    }

    /** 正序 / 倒序：只把数据反过来 + 原地重排浮层，不关闭、不重开 */
    private void jyToggleEpisodeOrder(com.github.tvbox.osc.ui.widget.JyPopPanel panel) {
        if (vodInfo == null || vodInfo.playFlag == null) return;
        java.util.List<VodInfo.VodSeries> list = vodInfo.seriesMap.get(vodInfo.playFlag);
        if (list == null || list.size() == 0) return;

        int old = vodInfo.getplayIndex();
        if (old < 0 || old >= list.size()) old = 0;
        for (VodInfo.VodSeries series : list) series.selected = false;

        vodInfo.reverseSort = !vodInfo.reverseSort;
        preFlag = "";
        vodInfo.reverse();

        int newIdx = list.size() - 1 - old;
        if (newIdx < 0) newIdx = 0;
        if (newIdx >= list.size()) newIdx = list.size() - 1;
        vodInfo.playIndex = newIdx;
        vodInfo.playGroup = 0;
        GroupIndex = 0;
        list.get(newIdx).selected = true;

        updateSortButtonText();
        jyFillEpisodeHeader(panel);
        jyFillEpisodeBody(panel);
        panel.update();
        // 详情页自己的选集列表同步一下（不弹窗、不重开、不打断播放）
        try {
            refreshList();
            insertVod(firstsourceKey, vodInfo);
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    private TextView jyOrderChip(String text, boolean on) {
        TextView chip = new TextView(this);
        chip.setText(text);
        chip.setTextSize(10.5f);
        chip.setTextColor(on ? 0xFFFFFFFF : 0xFFC9C9C9);
        chip.setGravity(android.view.Gravity.CENTER);
        chip.setPadding(jyPanelDp(8), 0, jyPanelDp(8), 0);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(on ? 0xFFFF5A2C : 0x22FFFFFF);
        g.setCornerRadius(jyPanelDp(9));
        chip.setBackground(g);
        return chip;
    }

    private TextView jyEpisodeChip(String text, boolean on) {
        TextView chip = new TextView(this);
        chip.setText(text);
        chip.setTextSize(11);
        chip.setTextColor(on ? 0xFFFFFFFF : 0xFFD9D4CF);
        chip.setGravity(android.view.Gravity.CENTER);
        chip.setPadding(jyPanelDp(12), 0, jyPanelDp(12), 0);
        if (on) chip.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(on ? 0xFFFF5A2C : 0xFF2A2A2C);
        g.setCornerRadius(jyPanelDp(13));
        chip.setBackground(g);
        return chip;
    }

    /** 抽屉里点一集：直接切集并继续横屏播放 */
    private void jyPlaySeriesFromPanel(int index) {
        if (vodInfo == null || vodInfo.seriesMap == null) return;
        java.util.List<VodInfo.VodSeries> list = vodInfo.seriesMap.get(vodInfo.playFlag);
        if (list == null || index < 0 || index >= list.size()) return;
        if (index == vodInfo.getplayIndex()) return;
        for (VodInfo.VodSeries series : list) series.selected = false;
        list.get(index).selected = true;
        vodInfo.playIndex = index;
        vodInfo.playGroup = 0;
        GroupIndex = 0;
        preFlag = "";
        refreshList();
        insertVod(firstsourceKey, vodInfo);
        jumpToPlay();
    }

    /** 抽屉里切线路 */
    private void jySwitchFlagFromPanel(String flag) {
        if (vodInfo == null || flag == null || flag.equals(vodInfo.playFlag)) return;
        if (vodInfo.seriesMap == null || !vodInfo.seriesMap.containsKey(flag)) return;
        vodInfo.playFlag = flag;
        vodInfo.playIndex = 0;
        vodInfo.playGroup = 0;
        GroupIndex = 0;
        preFlag = "";
        if (vodInfo.seriesFlags != null) {
            for (VodInfo.VodSeriesFlag f : vodInfo.seriesFlags) {
                f.selected = f.name != null && f.name.equals(flag);
            }
        }
        refreshList();
        insertVod(firstsourceKey, vodInfo);
        jumpToPlay();
    }

    /** 聚映 0.1.33：手机端点旋转 -> 直接进横屏全屏播放（不再走竖屏全屏） */
    public boolean isJyLandscape() {
        return jyLandscape;
    }

    /** 聚映 0.1.38：小窗直接原地铺满横屏，复用同一个播放器，避免重新起播缓冲 */
    public void jyEnterLandscape() {
        if (!jyPhone) {
            return;
        }
        if (vodInfo == null) {
            return;
        }
        try {
            insertVod(firstsourceKey, vodInfo);
        } catch (Throwable ignored) {
        }
        jyStarted = true;
        jyLandscape = true;
        llPlayerFragmentContainer.setVisibility(View.VISIBLE);
        llPlayerFragmentContainerBlock.setVisibility(View.GONE);
        ivThumb.setVisibility(View.GONE);
        jyApplyLandscapeUi(true);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        jyApplyImmersive(true);
        jyBigBackVisible(false);
        View cover = findViewById(R.id.jyCoverFrame);
        if (cover != null) {
            cover.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (jyLandscape) {
                        jyApplyLandscapeUi(true);
                    }
                }
            }, 320);
        }
        if (playFragment != null && playFragment.getVodController() != null) {
            playFragment.getVodController().show();
        }
    }

    /** 横屏 -> 竖屏：播放器缩回小窗，进度延续 */
    public void jyExitLandscape() {
        if (!jyPhone || !jyLandscape) {
            return;
        }
        jyLandscape = false;
        // 0.1.79s：退出横屏前先把右侧抽屉收掉，否则会漂在竖屏详情页上
        try {
            com.github.tvbox.osc.ui.widget.JyPopPanel.dismissShowing();
        } catch (Throwable ignored) {
        }
        jyApplyLandscapeUi(false);
        jyBigBackVisible(false);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        jyApplyImmersive(false);
        // 旋回竖屏是异步的：等系统真正转过来后再按竖屏宽度重算播放区高度，并重新读取视频比例
        final View cover = findViewById(R.id.jyCoverFrame);
        if (cover != null) {
            cover.requestLayout();
            cover.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (!jyLandscape) {
                        jyApplyCoverHeight();
                        jyWatchVideoRatio();
                    }
                }
            }, 500);
            cover.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (!jyLandscape) jyApplyCoverHeight();
                }
            }, 1200);
        }
    }

    private void jyApplyLandscapeUi(boolean landscape) {
        View cover = findViewById(R.id.jyCoverFrame);
        View info = findViewById(R.id.jyInfoBlock);
        View intro = findViewById(R.id.jyIntroCard);
        View series = findViewById(R.id.jySeriesCard);
        View root = findViewById(R.id.jyDetailRoot);
        View scroll = findViewById(R.id.jyDetailScroll);
        View ll = findViewById(R.id.llLayout);
        if (cover != null) {
            // 封面父容器是 LinearLayout，必须用 LinearLayout.LayoutParams（0.1.38 崩溃点）
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) cover.getLayoutParams();
            if (landscape) {
                // 用整屏高度，避免 wrap_content 父容器留下底部空白条
                int h = (root != null && root.getHeight() > 0) ? root.getHeight()
                        : getResources().getDisplayMetrics().heightPixels;
                lp.height = h;
                cover.setLayoutParams(lp);
            } else {
                // 聚映 0.1.66：竖屏按视频原始比例撑满屏宽
                cover.setLayoutParams(lp);
                jyApplyCoverHeight();
            }
        }
        if (ll != null) {
            int padBottom = landscape ? 0 : Math.round(20 * getResources().getDisplayMetrics().density);
            ll.setPadding(0, 0, 0, padBottom);
        }
        if (scroll instanceof ScrollView) {
            ((ScrollView) scroll).setFillViewport(!landscape);
        }
        if (info != null) info.setVisibility(landscape ? View.GONE : View.VISIBLE);
        if (intro != null) intro.setVisibility(landscape ? View.GONE : View.VISIBLE);
        if (series != null) series.setVisibility(landscape ? View.GONE : View.VISIBLE);
    }

    /** 聚映 0.1.41：大返回只在“没有播放”或“播放失败”时出现，正常播放只保留控件里的小返回 */
    public void jyBigBackVisible(boolean visible) {
        View back = findViewById(R.id.jyDetailBack);
        if (back != null) {
            back.setVisibility(visible ? View.VISIBLE : View.GONE);
        }
    }

    public void jyOnPlayError() {
        jyBigBackVisible(true);
    }

    private void jyApplyImmersive(boolean immersive) {
        try {
            View decor = getWindow().getDecorView();
            if (immersive) {
                // FLAG_FULLSCREEN 是窗口级标志，锁屏解锁后仍有效，能兜住系统重新显示状态栏的情况
                getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
                getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
                getWindow().setStatusBarColor(0x00000000);
                getWindow().setNavigationBarColor(0x00000000);
                decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
            } else {
                getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
                decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
                com.github.tvbox.osc.util.JoyingUi.lightStatusBar(this);
            }
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    public void toggleFullPreview() {
        if (windowsPreview == null) {
            windowsPreview = llPlayerFragmentContainer.getLayoutParams();
        }
        if (windowsFull == null) {
            windowsFull = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }

        // Full Window flag
        fullWindows = !fullWindows;
        llPlayerFragmentContainer.setLayoutParams(fullWindows ? windowsFull : windowsPreview);
        llPlayerFragmentContainerBlock.setVisibility(fullWindows ? View.GONE : View.VISIBLE);
        mGridView.setVisibility(fullWindows ? View.GONE : View.VISIBLE);
        mGridViewFlag.setVisibility(fullWindows ? View.GONE : View.VISIBLE);

        // 全屏下禁用详情页几个按键的焦点 防止上键跑过来 : Disable buttons when full window
        tvPlay.setFocusable(!fullWindows);
        tvSort.setFocusable(!fullWindows);
        tvPush.setFocusable(!fullWindows);
        tvDesc.setFocusable(!fullWindows);
        tvCollect.setFocusable(!fullWindows);
        tvQuickSearch.setFocusable(!fullWindows);
        toggleSubtitleTextSize();

        // Hide navbar only when video playing on full window, else show navbar
        if (fullWindows) {
            hideSystemUI(false);
        } else {
            showSystemUI();
        }
    }

    void toggleSubtitleTextSize() {
        int subtitleTextSize = SubtitleHelper.getTextSize(this);
        if (!fullWindows) {
            subtitleTextSize *= 0.5;
        }
        EventBus.getDefault().post(new RefreshEvent(RefreshEvent.TYPE_SUBTITLE_SIZE_CHANGE, subtitleTextSize));
    }
}
