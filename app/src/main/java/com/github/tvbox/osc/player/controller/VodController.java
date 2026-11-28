package com.github.tvbox.osc.player.controller;

import static xyz.doikki.videoplayer.util.PlayerUtils.stringForTimeVod;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.os.Build;
import android.os.Message;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.webkit.WebView;
import android.view.ViewAnimationUtils;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.transition.TransitionManager;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.github.tvbox.osc.R;
import com.github.tvbox.osc.api.ApiConfig;
import com.github.tvbox.osc.base.BaseActivity;
import com.github.tvbox.osc.bean.IJKCode;
import com.github.tvbox.osc.bean.ParseBean;
import com.github.tvbox.osc.bean.SourceBean;
import com.github.tvbox.osc.event.RefreshEvent;
import com.github.tvbox.osc.player.thirdparty.Kodi;
import com.github.tvbox.osc.player.thirdparty.MXPlayer;
import com.github.tvbox.osc.player.thirdparty.ReexPlayer;
import com.github.tvbox.osc.subtitle.widget.SimpleSubtitleView;
import com.github.tvbox.osc.ui.activity.DetailActivity;
import com.github.tvbox.osc.ui.activity.HomeActivity;
import com.github.tvbox.osc.ui.adapter.ParseAdapter;
import com.github.tvbox.osc.ui.adapter.SelectDialogAdapter;
import com.github.tvbox.osc.ui.dialog.SelectDialog;
import com.github.tvbox.osc.util.FastClickCheckUtil;
import com.github.tvbox.osc.util.HawkConfig;
import com.github.tvbox.osc.util.PlayerHelper;
import com.github.tvbox.osc.util.ScreenUtils;
import com.github.tvbox.osc.util.SubtitleHelper;
import com.github.tvbox.osc.util.VideoParseRuler;
import com.orhanobut.hawk.Hawk;
import com.owen.tvrecyclerview.widget.TvRecyclerView;
import com.owen.tvrecyclerview.widget.V7LinearLayoutManager;

import org.greenrobot.eventbus.EventBus;
import org.jetbrains.annotations.NotNull;
import org.json.JSONException;
import org.json.JSONObject;
import org.xwalk.core.XWalkView;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import xyz.doikki.videoplayer.player.VideoView;
import xyz.doikki.videoplayer.util.PlayerUtils;

public class VodController extends BaseController {
    public VodController(@NonNull @NotNull Context context) {
        super(context);
        mHandlerCallback = new HandlerCallback() {
            @Override
            public void callback(Message msg) {
                switch (msg.what) {
                    case 1000: { // seek 刷新
                        mProgressRoot.setVisibility(VISIBLE);
                        if (isPaused) {
                            mProgressTop.setVisibility(GONE);
                        }
                        break;
                    }
                    case 1001: { // seek 关闭
                        mProgressRoot.setVisibility(GONE);
                        if (isPaused) {
                            mProgressTop.setVisibility(VISIBLE);
                        }
                        break;
                    }
                    case 1002: { // 显示底部菜单
//                        mTopHide.setVisibility(GONE);
//                        mTopRoot.setVisibility(VISIBLE);
//                        TranslateAnimation animateT = new TranslateAnimation(
//                                0,                // fromXDelta
//                                0,                  // toXDelta
//                                -mTopRoot.getHeight(),       // fromYDelta
//                                0);                 // toYDelta
//                        animateT.setDuration(400);
//                        animateT.setFillAfter(true);
//                        mTopRoot.startAnimation(animateT);
//
//                        mBottomRoot.setVisibility(VISIBLE);
//                        TranslateAnimation animateB = new TranslateAnimation(
//                                0,                // fromXDelta
//                                0,                  // toXDelta
//                                mBottomRoot.getHeight(),    // fromYDelta
//                                0);                 // toYDelta
//                        animateB.setDuration(400);
//                        animateB.setFillAfter(true);
//                        mBottomRoot.startAnimation(animateB);
//                        mBottomRoot.requestFocus();

                        // takagen99 : Revamp Show & Hide Logic with alpha
//                        mTopHide.setVisibility(GONE);
                        mTopRoot.setVisibility(VISIBLE);
                        mTopRoot.setAlpha(0.0f);
                        mTopRoot.setTranslationY(-mTopRoot.getHeight() / 2);
                        mTopRoot.animate()
                                .translationY(0)
                                .alpha(1.0f)
                                .setDuration(250)
                                .setInterpolator(new DecelerateInterpolator())
                                .setListener(null);

                        mBottomRoot.setVisibility(VISIBLE);
                        mBottomRoot.setAlpha(0.0f);
                        mBottomRoot.setTranslationY(mBottomRoot.getHeight() / 2);
                        mBottomRoot.animate()
                                .translationY(0)
                                .alpha(1.0f)
                                .setDuration(250)
                                .setInterpolator(new DecelerateInterpolator())
                                .setListener(null);
                        mBottomRoot.requestFocus();
                        mHandler.postDelayed(mUpdateLayout, 255);   // Workaround Fix : SurfaceView

                        // takagen99: Check if Touch Screen, show back button
                        if (((BaseActivity) mActivity).supportsTouch()) {
                            mBack.setVisibility(VISIBLE);
                        }
                        updateDanmuBtn();
                        showLockView();

                        if (isKeyUp) {
                            mPlayerTimeStartBtn.requestFocus();
                            isKeyUp = false;
                        } else {
                            mPauseBtn.requestFocus();
                        }
                        break;
                    }
                    case 1003: { // 隐藏底部菜单
//                        TranslateAnimation animateT = new TranslateAnimation(
//                                0,                 // fromXDelta
//                                0,                   // toXDelta
//                                0,                 // fromYDelta
//                                -mTopRoot.getHeight());
//                        animateT.setDuration(400);
//                        animateT.setFillAfter(true);
//                        mTopRoot.startAnimation(animateT);
//                        mTopRoot.setVisibility(GONE);
//
//                        TranslateAnimation animateB = new TranslateAnimation(
//                                0,                 // fromXDelta
//                                0,                   // toXDelta
//                                0,                 // fromYDelta
//                                //mBottomRoot.getHeight());  // toYDelta
//                                // takagen99: Quick fix VOD controller shows after PIP
//                                mBottomRoot.getHeight());
//                        animateB.setDuration(400);
//                        animateB.setFillAfter(true);
//                        mBottomRoot.startAnimation(animateB);
//                        mBottomRoot.setVisibility(GONE);
//
//                        new Handler().postDelayed(new Runnable() {
//                            @Override
//                            public void run() {
//                                mBottomRoot.clearAnimation();
//                            }
//                        }, 450);

                        // takagen99 : Revamp Show & Hide Logic with alpha
                        mTopRoot.animate()
                                .translationY(-mTopRoot.getHeight() / 2)
                                .alpha(0.0f)
                                .setDuration(250)
                                .setInterpolator(new DecelerateInterpolator())
                                .setListener(new AnimatorListenerAdapter() {
                                    @Override
                                    public void onAnimationEnd(Animator animation) {
                                        super.onAnimationEnd(animation);
                                        mTopRoot.setVisibility(View.GONE);
                                        mTopRoot.clearAnimation();
                                    }
                                });

                        mBottomRoot.animate()
                                .translationY(mBottomRoot.getHeight() / 2)
                                .alpha(0.0f)
                                .setDuration(250)
                                .setInterpolator(new DecelerateInterpolator())
                                .setListener(new AnimatorListenerAdapter() {
                                    @Override
                                    public void onAnimationEnd(Animator animation) {
                                        super.onAnimationEnd(animation);
                                        mBottomRoot.setVisibility(View.GONE);
                                        mBottomRoot.clearAnimation();
                                    }
                                });
                        mDanmuSetting.setVisibility(GONE);
                        mBack.setVisibility(GONE);
                        mLockView.setVisibility(GONE);
                        // 聚映 0.1.73：「更多」抽屉随控件一起收回，避免控件隐藏后抽屉还挂在画面上
                        if (jyUtilityRow != null) jyUtilityRow.setVisibility(GONE);
                        break;
                    }
                    case 1004: { // 设置速度
                        if (isInPlaybackState()) {
                            try {
                                float speed = (float) mPlayerConfig.getDouble("sp");
                                mControlWrapper.setSpeed(speed);
                            } catch (JSONException e) {
                                e.printStackTrace();
                            }
                        } else
                            mHandler.sendEmptyMessageDelayed(1004, 100);
                        break;
                    }
                }
            }
        };
    }

    // top container
    LinearLayout mTopHide;
    LinearLayout mTopRoot;
    TextView mPlayTitle;
    TextView mPlayerResolution;
    LinearLayout mSpeedHidell;
    LinearLayout mSpeedll;

    // pause container
    public FrameLayout mProgressTop;
    ImageView mPauseIcon;
    LinearLayout mTapSeek;

    // progress container
    LinearLayout mProgressRoot;
    ImageView mProgressIcon;
    TextView mProgressText;
    ProgressBar mDialogVideoProgressBar;
    ProgressBar mDialogVideoPauseBar;

    // center BACK button
    LinearLayout mBack;

    LinearLayout mDanmuSetting;

    // 聚映 0.1.79：横屏第二行
    private LinearLayout jyRow2;
    private LinearLayout jyRow2Left;
    private LinearLayout jyRow2Right;
    private com.github.tvbox.osc.ui.widget.JyDanmuSwitchView mDanmuSwitch;
    private TextView jyEpisodeBtn;

    private boolean hasDanmu = false;

    //center LOCK button    
    private boolean isLock = false;
    ImageView mLockView;
    View jyUtilityRow;
    LockRunnable lockRunnable = new LockRunnable();

    // screen_display
    TextView mPlayPauseTime;
    TextView mPlayLoadNetSpeedRightTop;
    LinearLayout mTopRoot2;
    TextView seekTime; //右上角进度时间显示
    LinearLayout mScreendisplay; //增加屏显开关

    // bottom container
    LinearLayout mBottomRoot;
    TextView mTime;
    TextView mTimeEnd;
    TextView mCurrentTime;
    SeekBar mSeekBar;
    TextView mTotalTime;
    boolean mIsDragging;

    // 1. media control
    LinearLayout mPreBtn;
    LinearLayout mPauseBtn;
    ImageView mPauseImg;
    LinearLayout mNextBtn;
    float mSpeed;
    LinearLayout mPlayerRetry;

    // Fast Forward Buttons
    LinearLayout mFFwdBtn;
    ImageView mFFwdImg;
    TextView mFFwdTxt;

    // Scale Buttons
    LinearLayout mPlayerScaleBtn;
    ImageView mPlayerScaleImg;
    TextView mPlayerScaleTxt;

    // Player Buttons
    LinearLayout mPlayerBtn;
    ImageView mPlayerImg;
    TextView mPlayerTxt;
    TextView mPlayerIJKBtn;
    LinearLayout mSubtitleBtn;

    public SimpleSubtitleView mSubtitleView;
    LinearLayout mAudioTrackBtn;
    TextView mPlayerTimeStartBtn;
    TextView mPlayerTimeSkipBtn;
    TextView mPlayerTimeStepBtn;
    public TextView mPlayerTimeResetBtn;
    public ImageView mLvPortraitBtn;
    public LinearLayout mLandscapePortraitBtn;

    // parse container
    LinearLayout mParseRoot;
    TvRecyclerView mGridView;

    // takagen99 : To get system time
    private final Runnable mTimeRunnable = new Runnable() {
        @Override
        public void run() {
            Date date = new Date();
            SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm:ss", Locale.ENGLISH);
            mPlayPauseTime.setText(timeFormat.format(date));
            mTime.setText(timeFormat.format(date));
            mHandler.postDelayed(this, 1000);
        }
    };

    private final Runnable mUpdateLayout = new Runnable() {
        @Override
        public void run() {
            mBottomRoot.requestLayout();
        }
    };

    private void showLockView() {
        mLockView.setVisibility(ScreenUtils.isTv(getContext()) ? INVISIBLE : VISIBLE);
        mHandler.removeCallbacks(lockRunnable);
        mHandler.postDelayed(lockRunnable, 3000);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        mHandler.removeCallbacks(mTimeRunnable);
    }

    @Override
    protected void initView() {
        super.initView();

        // top container
        mTopHide = findViewById(R.id.top_container_hide);
        mTopRoot = findViewById(R.id.top_container);
        mPlayTitle = findViewById(R.id.tv_title_top);
        mPlayerResolution = findViewById(R.id.tv_resolution);
        mSpeedHidell = findViewById(R.id.tv_speed_top_hide);
        mSpeedll = findViewById(R.id.tv_speed_top);

        // pause container
        mProgressTop = findViewById(R.id.tv_pause_container);
        mPauseIcon = findViewById(R.id.tv_pause_icon);
        mTapSeek = findViewById(R.id.ll_ddtap);

        // progress container
        mProgressRoot = findViewById(R.id.tv_progress_container);
        mProgressIcon = findViewById(R.id.tv_progress_icon);
        mProgressText = findViewById(R.id.tv_progress_text);
        mDialogVideoProgressBar = findViewWithTag("progressbar_video");
        mDialogVideoPauseBar = findViewWithTag("pausebar_video");

        // center back button
        mBack = findViewById(R.id.tvBackButton);
        mDanmuSetting = findViewById(R.id.ll_danmu_setting);

        // center lock button
        mLockView = findViewById(R.id.tv_lock);

        // bottom container
        mBottomRoot = findViewById(R.id.bottom_container);
        mTime = findViewById(R.id.tv_sys_time);
        mTimeEnd = findViewById(R.id.tv_time_end);
        mCurrentTime = findViewById(R.id.curr_time);
        mSeekBar = findViewById(R.id.seekBar);
        mTotalTime = findViewById(R.id.total_time);

        // 1. Media Control Buttons
        mPreBtn = findViewById(R.id.play_prev);
        mPauseBtn = findViewById(R.id.play_pause);
        mPauseImg = findViewById(R.id.play_pauseImg);
        mNextBtn = findViewById(R.id.play_next);
        mPlayerRetry = findViewById(R.id.play_retry);

        // Fast Forward Buttons
        mFFwdBtn = findViewById(R.id.play_speed);
        mFFwdImg = findViewById(R.id.play_speed_img);
        mFFwdTxt = findViewById(R.id.play_speed_txt);

        // Scale Buttons
        mPlayerScaleBtn = findViewById(R.id.play_scale);
        mPlayerScaleImg = findViewById(R.id.play_scale_img);
        mPlayerScaleTxt = findViewById(R.id.play_scale_txt);

        // Player Buttons
        mPlayerBtn = findViewById(R.id.play_player);
        mPlayerImg = findViewById(R.id.play_player_img);
        mPlayerTxt = findViewById(R.id.play_player_txt);
        mPlayerIJKBtn = findViewById(R.id.play_ijk);

        mSubtitleBtn = findViewById(R.id.play_subtitle);
        mSubtitleView = findViewById(R.id.subtitle_view);
        mAudioTrackBtn = findViewById(R.id.play_audio);
        mPlayerTimeStartBtn = findViewById(R.id.play_time_start);
        mPlayerTimeSkipBtn = findViewById(R.id.play_time_end);
        mPlayerTimeStepBtn = findViewById(R.id.play_time_step);
        mPlayerTimeResetBtn = findViewById(R.id.play_time_reset);
        mLandscapePortraitBtn = findViewById(R.id.landscape_portrait);
        mLvPortraitBtn = findViewById(R.id.lv_portrait);

        // 聚映 0.1.71：竖屏隐藏时间、控制条透明；下一集无则隐藏
        setPortraitUi(getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT);

        // 聚映 0.1.31：手机版底部多排按钮收进「更多」抽屉
        final View jyUtilityScroll = findViewById(R.id.jyUtilityScroll);
        jyUtilityRow = jyUtilityScroll;
        View jyMoreBtn = findViewById(R.id.jyMoreBtn);
        if (jyMoreBtn != null && jyUtilityScroll != null) {
            if (ScreenUtils.isTv(getContext())) {
                jyMoreBtn.setVisibility(View.GONE);
                jyUtilityScroll.setVisibility(View.VISIBLE);
            } else {
                jyMoreBtn.setOnClickListener(new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        jyUtilityScroll.setVisibility(jyUtilityScroll.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
                        show();
                    }
                });
            }
        }

        // parse container
        mParseRoot = findViewById(R.id.parse_root);
        mGridView = findViewById(R.id.mGridView);

        // initialize view
        mTopRoot.setVisibility(INVISIBLE);
        mBottomRoot.setVisibility(INVISIBLE);
        mBack.setVisibility(INVISIBLE);
        mDanmuSetting.setVisibility(INVISIBLE);

        // initialize subtitle
        initSubtitleInfo();

        // screen_display
        mPlayPauseTime = findViewById(R.id.tv_system_time);
        mPlayLoadNetSpeedRightTop = findViewById(R.id.tv_play_load_net_speed_right_top);
        mTopRoot2 = findViewById(R.id.tv_top_r_container);
        seekTime = findViewById(R.id.tv_seek_time); //右上角进度时间显示
        mScreendisplay = findViewById(R.id.screen_display); //增加屏显开关

        mLockView.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                isLock = !isLock;
                // 聚映 0.1.72：锁定态用「白锁 + 原尺寸橙点」，未锁态保持原版图标
                mLockView.setImageResource(isLock ? R.drawable.jy_ic_lock_on : R.drawable.icon_unlock);
                if (isLock) {
                    Message obtain = Message.obtain();
                    obtain.what = 1003; //隐藏底部菜单
                    mHandler.sendMessage(obtain);
                }
                showLockView();
            }
        });

        View rootView = findViewById(R.id.rootView);
        rootView.setOnTouchListener(new OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (isLock) {
                    if (event.getAction() == MotionEvent.ACTION_UP) {
                        if (mLockView.getVisibility() == View.VISIBLE) {
                            mLockView.setVisibility(GONE);
                        } else {
                            showLockView();
                        }
                    }
                }
                return isLock;
            }
        });

        mPlayPauseTime.post(new Runnable() {
            @Override
            public void run() {
                mHandler.post(mTimeRunnable);
            }
        });

        mGridView.setLayoutManager(new V7LinearLayoutManager(getContext(), 0, false));
        ParseAdapter parseAdapter = new ParseAdapter();
        parseAdapter.setOnItemClickListener(new BaseQuickAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(BaseQuickAdapter adapter, View view, int position) {
                ParseBean parseBean = parseAdapter.getItem(position);
                // 当前默认解析需要刷新
                int currentDefault = parseAdapter.getData().indexOf(ApiConfig.get().getDefaultParse());
                parseAdapter.notifyItemChanged(currentDefault);
                ApiConfig.get().setDefaultParse(parseBean);
                parseAdapter.notifyItemChanged(position);
                listener.changeParse(parseBean);
                hideBottom();
            }
        });
        mGridView.setAdapter(parseAdapter);
        parseAdapter.setNewData(ApiConfig.get().getParseBeanList());

        mParseRoot.setVisibility(VISIBLE);

        mSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) {
                    return;
                }
                long duration = mControlWrapper.getDuration();
                long newPosition = (duration * progress) / seekBar.getMax();
                if (mCurrentTime != null)
                    mCurrentTime.setText(stringForTimeVod((int) newPosition, (int) duration));
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                mIsDragging = true;
                mControlWrapper.stopProgress();
                mControlWrapper.stopFadeOut();
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                long duration = mControlWrapper.getDuration();
                long newPosition = (duration * seekBar.getProgress()) / seekBar.getMax();
                mControlWrapper.seekTo((int) newPosition);
                mIsDragging = false;
                mControlWrapper.startProgress();
                mControlWrapper.startFadeOut();
            }
        });
        // Text : Share to other App -------------------------------------
        mPlayTitle.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View view) {
                FastClickCheckUtil.check(view);
                listener.openVideo();
            }
        });
        // Button : Play PREV --------------------------------------------
        mPreBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View view) {
                listener.playPre();
                hideBottom();
            }
        });
        // Button : Play PAUSE --------------------------------------------
        mPauseBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View view) {
                togglePlay();
                if (!isPaused) {
                    hideBottom();
                }
            }
        });
        // Button : Play NEXT --------------------------------------------
        mNextBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View view) {
                listener.playNext(false);
                hideBottom();
            }
        });
        // Button : SPEED of video --------------------------------------
        mFFwdBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View view) {
                mHandler.removeCallbacks(mHideBottomRunnable);
                mHandler.postDelayed(mHideBottomRunnable, 8000);
                try {
                    float speed = (float) mPlayerConfig.getDouble("sp");
                    increasePlaySpeed(speed);
                } catch (JSONException e) {
                    e.printStackTrace();
                }
            }
        });
        // takagen99: Add long press to reset speed
        mFFwdBtn.setOnLongClickListener(new OnLongClickListener() {
            @Override
            public boolean onLongClick(View view) {
                float currentSpeed = mControlWrapper.getSpeed();
                if (currentSpeed == 1.0f) {
                    setPlaySpeed(5.0f);
                } else {
                    setPlaySpeed(1.0f);
                }
                return true;
            }
        });
//        mFFwdBtn.setOnFocusChangeListener(new OnFocusChangeListener() {
//            @Override
//            public void onFocusChange(View v, boolean isFocus) {
//                if (isFocus) {
//                    mFFwdImg.setVisibility(GONE);
//                    mFFwdTxt.setVisibility(VISIBLE);
//                } else {
//                    mFFwdImg.setVisibility(VISIBLE);
//                    mFFwdTxt.setVisibility(GONE);
//                }
//            }
//        });
//        mFFwdBtn.setOnTouchListener(new View.OnTouchListener() {
//            @Override
//            public boolean onTouch(View view, MotionEvent event) {
//                if (event.getAction() == MotionEvent.ACTION_DOWN) {
//                    mFFwdImg.setVisibility(GONE);
//                    mFFwdTxt.setVisibility(VISIBLE);
//                    return true;
//                } else if (event.getAction() == MotionEvent.ACTION_UP) {
//                    mFFwdImg.setVisibility(VISIBLE);
//                    mFFwdTxt.setVisibility(GONE);
//                    return true;
//                }
//                return false;
//            }
//        });
        // Button : REPLAY from start ------------------------------------
        mPlayerRetry.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.replay(false);
                hideBottom();
            }
        });
        // takagen99: Add long press to refresh from same position (not from start)
        mPlayerRetry.setOnLongClickListener(new OnLongClickListener() {
            @Override
            public boolean onLongClick(View view) {
                listener.replay(true);
                hideBottom();
                return true;
            }
        });
        // Button : SCALE video size ------------------------------------
        // 聚映 0.1.79q：点「缩放」改成右侧「画面比例」抽屉，长按仍然是横竖屏切换
        mPlayerScaleBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View view) {
                jyShowScalePanel();
                jyHoldBottom();
            }
        });
        // takagen99 : Long Press to change orientation
        mPlayerScaleBtn.setOnLongClickListener(new OnLongClickListener() {
            @Override
            public boolean onLongClick(View view) {
                int checkOrientation = mActivity.getRequestedOrientation();
                if (checkOrientation == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE || checkOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE || checkOrientation == ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE) {
                    mActivity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT);
                } else if (checkOrientation == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT || checkOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT || checkOrientation == ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT) {
                    mActivity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
                }
                return true;
            }
        });
        // Button : CHANGE player type ------------------------------------
        mPlayerBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View view) {
                FastClickCheckUtil.check(view);
                try {
                    int defaultPos = mPlayerConfig.getInt("pl");
                    ArrayList<Integer> players = new ArrayList<>();
                    players.add(0);  // System
                    players.add(1);  // IJK
                    players.add(2);  // Exo
                    players.add(3);  // Ali
                    if (mxPlayerExist) players.add(10);
                    if (reexPlayerExist) players.add(11);
                    if (KodiExist) players.add(12);

                    // 聚映 0.1.79q：右侧满高抽屉，选中行=近白底 + 橙条 + 橙「当前」胶囊
                    final com.github.tvbox.osc.ui.widget.JyPopPanel panel =
                            new com.github.tvbox.osc.ui.widget.JyPopPanel(mActivity,
                                    com.github.tvbox.osc.ui.widget.JyPopPanel.WIDTH_DP);
                    panel.setHeader("选择播放器", "当前 " + PlayerHelper.getPlayerName(defaultPos));
                    LinearLayout list = new LinearLayout(getContext());
                    list.setOrientation(LinearLayout.VERTICAL);
                    for (int i = 0; i < players.size(); i++) {
                        final int type = players.get(i);
                        boolean cur = type == defaultPos;
                        LinearLayout row = com.github.tvbox.osc.ui.widget.JyPlayerPanels
                                .cardRow(getContext(),
                                        PlayerHelper.getPlayerName(type),
                                        cur, "播放 ›", "当前");
                        row.setOnClickListener(new OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                panel.dismiss();
                                try {
                                    mPlayerConfig.put("pl", type);
                                    updatePlayerCfgView();
                                    listener.updatePlayerCfg();
                                    listener.replay(false);
                                } catch (Exception e) {
                                    e.printStackTrace();
                                }
                            }
                        });
                        list.addView(row);
                    }
                    panel.getBody().addView(list);
                    panel.getBody().addView(com.github.tvbox.osc.ui.widget.JyPlayerPanels
                            .note(getContext(), "切换后当前集重新起播，进度会保留"));
                    jyShowPanel(panel);
                } catch (JSONException e) {
                    e.printStackTrace();
                }
            }
        });
        // Button : 解码方式（0.1.79q：从「点一次循环」改成右侧抽屉，选项来自配置里的 ijk 组）
        mPlayerIJKBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View view) {
                jyShowDecodePanel();
                jyHoldBottom();
            }
        });
        // Button : Subtitle selection ----------------------------------------
        mSubtitleBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View view) {
                FastClickCheckUtil.check(view);
                listener.selectSubtitle();
            }
        });
        mSubtitleBtn.setOnLongClickListener(new OnLongClickListener() {
            @Override
            public boolean onLongClick(View view) {
                if (mSubtitleView.getVisibility() == View.GONE) {
                    mSubtitleView.setVisibility(VISIBLE);
                    hideBottom();
                    Toast.makeText(getContext(), HomeActivity.getRes().getString(R.string.vod_sub_on), Toast.LENGTH_SHORT).show();
                } else {
                    mSubtitleView.setVisibility(View.GONE);
                    // mSubtitleView.destroy();
                    // mSubtitleView.clearSubtitleCache();
                    // mSubtitleView.isInternal = false;
                    hideBottom();
                    Toast.makeText(getContext(), HomeActivity.getRes().getString(R.string.vod_sub_off), Toast.LENGTH_SHORT).show();
                }
                return true;
            }
        });

        // Button : AUDIO track selection --------------------------------------
        mAudioTrackBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View view) {
                FastClickCheckUtil.check(view);
                listener.selectAudioTrack();
            }
        });
        //        增加播放页面片头片尾时间重置
        mPlayerTimeResetBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                mHandler.removeCallbacks(mHideBottomRunnable);
                mHandler.postDelayed(mHideBottomRunnable, 8000);
                try {
                    mPlayerConfig.put("et", 0);
                    mPlayerConfig.put("st", 0);
                    updatePlayerCfgView();
                    listener.updatePlayerCfg();
                } catch (JSONException e) {
                    e.printStackTrace();
                }
            }
        });
        mPlayerTimeResetBtn.setOnLongClickListener(new OnLongClickListener() {
            @Override
            public boolean onLongClick(View view) {
                try {
                    mPlayerConfig.put("st", 110);
                    mPlayerConfig.put("et", 150);
                    updatePlayerCfgView();
                    listener.updatePlayerCfg();
                } catch (JSONException e) {
                    e.printStackTrace();
                }
                Toast.makeText(getContext(), "已预设片头片尾", Toast.LENGTH_SHORT).show();
                return true;
            }
        });
        // Button : SKIP time start -----------------------------------------
        mPlayerTimeStartBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View view) {
                mHandler.removeCallbacks(mHideBottomRunnable);
                mHandler.postDelayed(mHideBottomRunnable, 8000);
                try {
//                    int step = Hawk.get(HawkConfig.PLAY_TIME_STEP, 5);
//                    int st = mPlayerConfig.getInt("st");
//                    st += step;
//                    if (st > 60 * 10)
//                        st = 0;          600 = 10 mins

                    // takagen99: Reference FongMi to get exact opening skip time
                    int current = (int) mControlWrapper.getCurrentPosition();
                    int duration = (int) mControlWrapper.getDuration();
                    if (current > duration / 2) return;
                    mPlayerConfig.put("st", current / 1000);

                    updatePlayerCfgView();
                    listener.updatePlayerCfg();
                } catch (JSONException e) {
                    e.printStackTrace();
                }
            }
        });
        // takagen99: Add long press to reset counter
        mPlayerTimeStartBtn.setOnLongClickListener(new OnLongClickListener() {
            @Override
            public boolean onLongClick(View view) {
                try {
                    mPlayerConfig.put("st", 0);
                    updatePlayerCfgView();
                    listener.updatePlayerCfg();
                } catch (JSONException e) {
                    e.printStackTrace();
                }
                return true;
            }
        });
        // Button : SKIP time end -------------------------------------------
        mPlayerTimeSkipBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View view) {
                mHandler.removeCallbacks(mHideBottomRunnable);
                mHandler.postDelayed(mHideBottomRunnable, 8000);
                try {
//                    int step = Hawk.get(HawkConfig.PLAY_TIME_STEP, 5);
//                    int et = mPlayerConfig.getInt("et");
//                    et += step;
//                    if (et > 60 * 10)
//                        et = 0;

                    // takagen99: Reference FongMi to get exact ending skip time
                    int current = (int) mControlWrapper.getCurrentPosition();
                    int duration = (int) mControlWrapper.getDuration();
                    if (current < duration / 2) return;
                    mPlayerConfig.put("et", (duration - current) / 1000);

                    updatePlayerCfgView();
                    listener.updatePlayerCfg();
                } catch (JSONException e) {
                    e.printStackTrace();
                }
            }
        });
        // takagen99: Add long press to reset counter
        mPlayerTimeSkipBtn.setOnLongClickListener(new OnLongClickListener() {
            @Override
            public boolean onLongClick(View view) {
                try {
                    mPlayerConfig.put("et", 0);
                    updatePlayerCfgView();
                    listener.updatePlayerCfg();
                } catch (JSONException e) {
                    e.printStackTrace();
                }
                return true;
            }
        });
        // Button : SKIP time step -----------------------------------------
        mPlayerTimeStepBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View view) {
                int step = Hawk.get(HawkConfig.PLAY_TIME_STEP, 5);
                step += 5;
                if (step > 30) {
                    step = 5;
                }
                Hawk.put(HawkConfig.PLAY_TIME_STEP, step);
                updatePlayerCfgView();
            }
        });
        // takagen99: Add long press to reset counter
        mPlayerTimeStepBtn.setOnLongClickListener(new OnLongClickListener() {
            @Override
            public boolean onLongClick(View view) {
                Hawk.put(HawkConfig.PLAY_TIME_STEP, 5);
                updatePlayerCfgView();
                return true;
            }
        });
        mLandscapePortraitBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View view) {
                FastClickCheckUtil.check(view);
                setLandscapePortrait();
                hideBottom();
            }
        });
        // Button: BACK click to go back to previous page -------------------
        mBack.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View view) {
                boolean showPreview = Hawk.get(HawkConfig.SHOW_PREVIEW, true);
                if (showPreview) {
                    mTopRoot.setVisibility(GONE);
                    mBottomRoot.setVisibility(GONE);
                    mBack.setVisibility(GONE);
                    mLockView.setVisibility(GONE);
                    if (jyUtilityRow != null) jyUtilityRow.setVisibility(GONE);
                    mProgressTop.setVisibility(GONE);
                    mDanmuSetting.setVisibility(GONE);
                    mHandler.removeCallbacks(mHideBottomRunnable);
                    if (mActivity != null) {
                        if (mActivity.getClass().getSimpleName().equals("DetailActivity")) {
                            if (ScreenUtils.isTv(mActivity)) {
                                ((DetailActivity) mActivity).toggleFullPreview();
                            } else {
                                DetailActivity detail = (DetailActivity) mActivity;
                                if (detail.isJyLandscape()) {
                                    detail.jyExitLandscape();
                                } else {
                                    mActivity.finish();
                                }
                            }
                        } else {
                            mActivity.finish();
                        }
                    }
                } else {
                    if (mActivity != null) {
                        mActivity.finish();
                    }
                }
            }
        });

        //屏显开关
        mTopRoot2.setVisibility(Hawk.get(HawkConfig.SCREEN_DISPLAY, GONE));
        mScreendisplay.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View view) {
                mTopRoot2.setVisibility(mTopRoot2.getVisibility() == VISIBLE ? GONE : VISIBLE);
                Hawk.put(HawkConfig.SCREEN_DISPLAY, mTopRoot2.getVisibility());
                hideBottom();
                //Toast.makeText(getContext(), "点击显示网速 播放进度 时间", Toast.LENGTH_SHORT).show();
            }
        });

        mDanmuSetting.setOnClickListener(view -> {
            listener.showDanmuSetting();
        });

        // 聚映 0.1.79j：第二行的点击逻辑必须最后挂，否则会被上面原有的监听覆盖
        jyBuildSecondRow();

    }

    /** 聚映 0.1.40：小窗时不显示播放器自带返回（页面已有返回），横屏时再显示 */
    public void setJyBackVisible(boolean visible) {
        if (mBack != null) {
            mBack.setVisibility(visible ? View.VISIBLE : View.GONE);
        }
    }

    public void initLandscapePortraitBtnInfo() {
        if (!ScreenUtils.isTv(getContext())) {
            mLandscapePortraitBtn.setVisibility(View.VISIBLE);
            mLvPortraitBtn.setImageResource(mActivity.getRequestedOrientation() == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    ? R.drawable.vtoh : R.drawable.htov);
            return;
        }
        if (mControlWrapper != null) {
            int width = mControlWrapper.getVideoSize()[0];
            int height = mControlWrapper.getVideoSize()[1];
            if (width < height) {
                mLandscapePortraitBtn.setVisibility(View.VISIBLE);
                mLvPortraitBtn.setImageResource(R.drawable.htov);
            }
        }
    }

    void setLandscapePortrait() {
        // 聚映 0.1.33：手机端 小窗 -> 横屏全屏；横屏播放页 -> 回到竖屏专辑页
        if (mActivity != null && !ScreenUtils.isTv(mActivity)) {
            String cls = mActivity.getClass().getSimpleName();
            if (cls.equals("DetailActivity")) {
                DetailActivity detail = (DetailActivity) mActivity;
                if (detail.isJyLandscape()) {
                    detail.jyExitLandscape();
                } else {
                    detail.jyEnterLandscape();
                }
                return;
            }
            if (cls.equals("PlayActivity") || cls.equals("LivePlayActivity")) {
                mActivity.finish();
                return;
            }
        }
        int requestedOrientation = mActivity.getRequestedOrientation();
        if (requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE || requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE || requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE) {
            mLvPortraitBtn.setImageResource(R.drawable.vtoh);
            mActivity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT);
        } else if (requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT || requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT || requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT) {
            mLvPortraitBtn.setImageResource(R.drawable.htov);
            mActivity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        }
    }

    void initSubtitleInfo() {
        int subtitleTextSize = SubtitleHelper.getTextSize(mActivity);
        mSubtitleView.setTextSize(subtitleTextSize);
        SubtitleHelper.upTextStyle(mSubtitleView);
    }

    @Override
    protected int getLayoutId() {
        return R.layout.player_vod_control_view;
    }

    public void showParse(boolean userJxList) {
        mParseRoot.setVisibility(userJxList ? VISIBLE : GONE);
    }

    private JSONObject mPlayerConfig = null;

    private boolean mxPlayerExist = false;
    private boolean reexPlayerExist = false;
    private boolean KodiExist = false;

    public void setPlayerConfig(JSONObject playerCfg) {
        this.mPlayerConfig = playerCfg;
        updatePlayerCfgView();
        mxPlayerExist = MXPlayer.getPackageInfo() != null;
        reexPlayerExist = ReexPlayer.getPackageInfo() != null;
        KodiExist = Kodi.getPackageInfo() != null;
    }

    void updatePlayerCfgView() {
        try {
            int playerType = mPlayerConfig.getInt("pl");
            mPlayerTxt.setText(PlayerHelper.getPlayerName(playerType));
            mPlayerScaleTxt.setText(PlayerHelper.getScaleName(mPlayerConfig.getInt("sc")));
            mPlayerIJKBtn.setText(mPlayerConfig.getString("ijk"));
            mPlayerIJKBtn.setVisibility(playerType == 1 ? VISIBLE : GONE);
            // 聚映 0.1.79：手机横屏第二行倍速只显示文字，倍数进抽屉里看
            if (ScreenUtils.isTv(getContext())) {
                mFFwdTxt.setText("x" + mPlayerConfig.getDouble("sp"));
            } else {
                mFFwdTxt.setText("倍速");
            }
            mPlayerTimeStartBtn.setText(PlayerUtils.stringForTime(mPlayerConfig.getInt("st") * 1000));
            mPlayerTimeSkipBtn.setText(PlayerUtils.stringForTime(mPlayerConfig.getInt("et") * 1000));
            mPlayerTimeStepBtn.setText(Hawk.get(HawkConfig.PLAY_TIME_STEP, 5) + "s");
//            mSubtitleBtn.setVisibility(playerType == 1 ? VISIBLE : GONE);
//            mAudioTrackBtn.setVisibility(playerType == 1 ? VISIBLE : GONE);
        } catch (JSONException e) {
            e.printStackTrace();
        }
    }

    /** 聚映 0.1.71：竖屏控制条不显示时间（横屏保留） */
    /** 上一次是竖屏还是横屏：用来判断「方向真的变了」，变了才收二级抽屉 */
    private Boolean jyLastPortrait = null;

    public void setPortraitUi(boolean portrait) {
        // 聚映 0.1.79s：横竖屏切换时右侧抽屉必须立刻收回，
        // 否则 PopupWindow 还留在旧坐标上，转回竖屏会飘在小窗外面
        if (jyLastPortrait == null) {
            jyLastPortrait = portrait;
        } else if (jyLastPortrait != portrait) {
            jyLastPortrait = portrait;
            com.github.tvbox.osc.ui.widget.JyPopPanel.dismissShowing();
        }
        View g = findViewById(R.id.jyTimeGroup);
        // 聚映 0.1.79：竖屏小窗底栏加时间进度（当前/总时长）
        if (g != null) g.setVisibility(portrait ? GONE : VISIBLE);
        // 聚映 0.1.79：竖屏小窗隐藏「更多」与其功能行；横屏改成常驻两行
        if (!ScreenUtils.isTv(getContext())) {
            View jyMore = findViewById(R.id.jyMoreBtn);
            View jyScroll = findViewById(R.id.jyUtilityScroll);
            if (jyMore != null) jyMore.setVisibility(GONE);
            if (jyScroll != null) jyScroll.setVisibility(GONE);
            View row2 = findViewById(R.id.jyRow2);
            if (row2 != null) row2.setVisibility(portrait ? GONE : VISIBLE);
        }
        // 聚映 0.1.79：上一集图标与下一集统一（22dp → 30dp），只改手机端
        if (!ScreenUtils.isTv(getContext()) && mPreBtn instanceof ViewGroup) {
            View preIcon = ((ViewGroup) mPreBtn).getChildAt(0);
            if (preIcon != null) {
                int sz = xyz.doikki.videoplayer.util.PlayerUtils.dp2px(getContext(), 30);
                LinearLayout.LayoutParams plp = (LinearLayout.LayoutParams) preIcon.getLayoutParams();
                if (plp == null) plp = new LinearLayout.LayoutParams(sz, sz);
                if (plp.width != sz || plp.height != sz) {
                    plp.width = sz;
                    plp.height = sz;
                    preIcon.setLayoutParams(plp);
                }
            }
        }
        // 聚映 0.1.79h：横屏 暂停 / 下一集 40dp（1.33 倍），点击区 46dp；
        // 竖屏必须显式复位成 XML 原值（暂停 26dp / 下一集 30dp，点击区 34dp），
        // 否则横屏放大后转回竖屏会保留 40dp，看起来“变大了”。
        if (!ScreenUtils.isTv(getContext())) {
            // 聚映 0.1.79o：进度行 56dp -> 32dp（横屏），竖屏小窗复位 56dp
            jySetHeight(findViewById(R.id.vod_control_bar), portrait ? 56 : 32);
            jySetHeight(findViewById(R.id.jyMoreBtn), portrait ? 56 : 32);
            if (portrait) {
                jyScaleButton(mPauseBtn, 26, 34, 56);
                jyScaleButton(mNextBtn, 30, 34, 56);
            } else {
                jyScaleButton(mPauseBtn, 40, 46, 32);
                jyScaleButton(mNextBtn, 40, 46, 32);
            }
        }
        if (mNextBtn != null && mNextBtn.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams nlp = (ViewGroup.MarginLayoutParams) mNextBtn.getLayoutParams();
            int ms = xyz.doikki.videoplayer.util.PlayerUtils.dp2px(getContext(), portrait ? -6 : 0);
            if (nlp.getMarginStart() != ms) {
                nlp.setMarginStart(ms);
                mNextBtn.setLayoutParams(nlp);
            }
        }
        // 聚映 0.1.79h：横屏 横竖屏按钮 27dp（图形是满框的，按图形高度与 40dp 暂停对齐），点击区 35dp；
        // 竖屏小窗维持 20dp / 42dp
        if (mLvPortraitBtn != null && !ScreenUtils.isTv(getContext())) {
            jyScaleButton(findViewById(R.id.landscape_portrait), portrait ? 20 : 27,
                    portrait ? 42 : 35, portrait ? 56 : 32);
        }
        // 聚映 0.1.73：横屏时前置摄像头孔位落在屏幕左侧居中，锁右移避开；竖屏保持原 12dp
        // 聚映 0.1.74：竖屏 22dp 不变，横屏放大到 26dp（实机反馈横屏偏小）
        if (mLockView != null) {
            ViewGroup.LayoutParams lp = mLockView.getLayoutParams();
            int size = xyz.doikki.videoplayer.util.PlayerUtils.dp2px(getContext(), portrait ? 22 : 26);
            if (lp.width != size || lp.height != size) {
                lp.width = size;
                lp.height = size;
            }
            if (lp instanceof ViewGroup.MarginLayoutParams) {
                ((ViewGroup.MarginLayoutParams) lp).setMarginStart(
                        xyz.doikki.videoplayer.util.PlayerUtils.dp2px(getContext(), portrait ? 12 : 56));
            }
            mLockView.setLayoutParams(lp);
        }
    }

    // ===================== 聚映 0.1.79：横屏第二行 =====================

    private int jyDp(int v) {
        return xyz.doikki.videoplayer.util.PlayerUtils.dp2px(getContext(), v);
    }

    private void jyHoldBottom() {
        mHandler.removeCallbacks(mHideBottomRunnable);
        mHandler.postDelayed(mHideBottomRunnable, 8000);
    }

    private void jyMoveToLeftRow(View v, int marginStartDp) {
        if (v == null || jyRow2Left == null) return;
        ViewGroup parent = (ViewGroup) v.getParent();
        if (parent != null) parent.removeView(v);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, jyDp(32));
        lp.setMarginStart(jyDp(marginStartDp));
        lp.gravity = android.view.Gravity.CENTER_VERTICAL;
        jyRow2Left.addView(v, lp);
    }

    private void jyMoveToRightRow(View v, int marginStartDp) {
        if (v == null || jyRow2Right == null) return;
        ViewGroup parent = (ViewGroup) v.getParent();
        if (parent != null) parent.removeView(v);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, jyDp(32));
        lp.setMarginStart(jyDp(marginStartDp));
        lp.gravity = android.view.Gravity.CENTER_VERTICAL;
        jyRow2Right.addView(v, 0, lp);
    }

    /** 把 jyUtilityRow 里的图标搬进第二行，图标本身与点击逻辑都不动 */
    private void jyBuildSecondRow() {
        jyRow2 = findViewById(R.id.jyRow2);
        jyRow2Left = findViewById(R.id.jyRow2Left);
        jyRow2Right = findViewById(R.id.jyRow2Right);
        jyEpisodeBtn = findViewById(R.id.jyEpisodeBtn);
        if (jyRow2 == null || jyRow2Left == null || ScreenUtils.isTv(getContext())) {
            return;
        }

        // 0. 左右对位（0.1.79o）：左 50dp = 「下一集」按钮左缘（4dp 边距 + 46dp 暂停点击区）；
        //    右 41dp = 进度时间右缘（4dp 边距 + 35dp 横竖屏按钮 + 2dp 间距），选集「集」字与时间末位数字右对齐
        if (jyRow2Left != null) jyRow2Left.setPadding(jyDp(50), 0, 0, 0);
        if (jyRow2Right != null) jyRow2Right.setPadding(0, 0, jyDp(41), 0);

        // 1. 弹幕（0.1.79q）：还原原版图标 v_danmu 20dp，点一下=打开「弹幕设置」，开关在弹窗首行
        if (mDanmuSetting != null) {
            mDanmuSetting.removeAllViews();
            mDanmuSwitch = null;
            ImageView danmuIcon = new ImageView(getContext());
            danmuIcon.setImageResource(R.drawable.v_danmu);
            danmuIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            mDanmuSetting.addView(danmuIcon, new LinearLayout.LayoutParams(jyDp(20), jyDp(20)));
            mDanmuSetting.setBackground(null);
            mDanmuSetting.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (listener != null) listener.showDanmuSetting();
                    jyHoldBottom();
                }
            });
            mDanmuSetting.setOnLongClickListener(new OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    if (listener != null) listener.showDanmuSetting();
                    jyHoldBottom();
                    return true;
                }
            });
            jyMoveToLeftRow(mDanmuSetting, 0);
        }

        // 2. 缩放（图标 + 16:9）
        if (mPlayerScaleBtn != null) {
            mPlayerScaleBtn.setBackground(null);
            jySetIconSize(mPlayerScaleBtn, 25, 25);
            jyMoveToLeftRow(mPlayerScaleBtn, 20);
            if (mPlayerScaleTxt != null) {
                mPlayerScaleTxt.setTextSize(12.5f);
                jyMoveToLeftRow(mPlayerScaleTxt, 3);
            }
        }

        // 3. 字幕
        if (mSubtitleBtn != null) {
            mSubtitleBtn.setBackground(null);
            jySetIconSize(mSubtitleBtn, 28, 28);
            jyMoveToLeftRow(mSubtitleBtn, 22);
        }

        // 4. 音轨
        if (mAudioTrackBtn != null) {
            mAudioTrackBtn.setBackground(null);
            jySetIconSize(mAudioTrackBtn, 25, 25);
            jyMoveToLeftRow(mAudioTrackBtn, 22);
        }

        // 5. 内核（图标 + 播放器名）
        if (mPlayerBtn != null) {
            mPlayerBtn.setBackground(null);
            jySetIconSize(mPlayerBtn, 25, 25);
            jyMoveToLeftRow(mPlayerBtn, 22);
            if (mPlayerTxt != null) {
                mPlayerTxt.setVisibility(View.VISIBLE);
                mPlayerTxt.setTextSize(12.5f);
                mPlayerTxt.setTextColor(0xFFFFFFFF);
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                tlp.setMarginStart(jyDp(3));
                mPlayerTxt.setLayoutParams(tlp);
            }
        }

        // 6. 硬解
        if (mPlayerIJKBtn != null) {
            mPlayerIJKBtn.setBackground(null);
            mPlayerIJKBtn.setTextSize(12.5f);
            jyMoveToLeftRow(mPlayerIJKBtn, 22);
        }

        // 7. 片头（原「跳片」，片头片尾合并成一个二级菜单）
        if (mPlayerTimeResetBtn != null) {
            mPlayerTimeResetBtn.setText("片头");
            mPlayerTimeResetBtn.setTextSize(12.5f);
            mPlayerTimeResetBtn.setBackground(null);
            mPlayerTimeResetBtn.setCompoundDrawablesWithIntrinsicBounds(0, 0, 0, 0);
            mPlayerTimeResetBtn.setPadding(jyDp(2), 0, jyDp(2), 0);
            mPlayerTimeResetBtn.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    jyShowSkipDialog();
                    jyHoldBottom();
                }
            });
            mPlayerTimeResetBtn.setOnLongClickListener(null);
            jyMoveToLeftRow(mPlayerTimeResetBtn, 22);
        }

        // 8. 倍速（只留文字，点开右侧抽屉）
        if (mFFwdBtn != null) {
            if (mFFwdImg != null) mFFwdImg.setVisibility(View.GONE);
            mFFwdBtn.setBackground(null);
            mFFwdBtn.setPadding(jyDp(2), 0, jyDp(2), 0);
            mFFwdTxt.setText("倍速");
            mFFwdTxt.setTextSize(12.5f);
            mFFwdTxt.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            mFFwdBtn.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    jyShowSpeedPanel();
                    jyHoldBottom();
                }
            });
            mFFwdBtn.setOnLongClickListener(null);
            jyMoveToRightRow(mFFwdBtn, 0);
        }

        // 9. 选集（点开右侧抽屉）
        if (jyEpisodeBtn != null) {
            jyEpisodeBtn.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (mActivity instanceof DetailActivity) {
                        try {
                            ((DetailActivity) mActivity).jyShowEpisodePanel(jyEpisodeBtn);
                        } catch (Throwable th) {
                            th.printStackTrace();
                        }
                    }
                    jyHoldBottom();
                }
            });
        }
    }

    /**
     * 倍速抽屉（0.1.79q）：3 列 × 4 行网格；点任意一档立即生效但**不自动收回**，
     * 只有点 ✕、控件栏隐藏（点画面 / 超时）、切集或退出时才收。
     */
    private void jyShowSpeedPanel() {
        if (mActivity == null || mFFwdBtn == null) return;
        float cur = 1.0f;
        try {
            cur = (float) mPlayerConfig.getDouble("sp");
        } catch (Exception ignored) {
        }
        final com.github.tvbox.osc.ui.widget.JyPopPanel panel =
                new com.github.tvbox.osc.ui.widget.JyPopPanel(mActivity,
                        com.github.tvbox.osc.ui.widget.JyPopPanel.WIDTH_DP);
        panel.setHeader("倍速设置", "当前 " + jySpeedLabel(cur));

        final float[] speeds = {0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 3.0f, 4.0f, 5.0f};
        final TextView[] cells = new TextView[speeds.length];
        LinearLayout grid = new LinearLayout(getContext());
        grid.setOrientation(LinearLayout.VERTICAL);
        for (int r = 0; r < 4; r++) {
            LinearLayout line = new LinearLayout(getContext());
            line.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 3; c++) {
                int idx = r * 3 + c;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, jyDp(40), 1f);
                lp.setMarginStart(c == 0 ? 0 : jyDp(7));
                lp.bottomMargin = r == 3 ? 0 : jyDp(7);
                if (idx >= speeds.length) {
                    // 10 档按 3 列排，最后一行留空位保持网格对齐
                    View hole = new View(getContext());
                    hole.setBackgroundColor(0x00000000);
                    line.addView(hole, lp);
                    continue;
                }
                final float v = speeds[idx];
                boolean isCur = Math.abs(v - cur) < 0.001f;
                TextView cell = com.github.tvbox.osc.ui.widget.JyPlayerPanels
                        .gridCell(getContext(), jySpeedLabel(v), isCur);
                cell.setLayoutParams(lp);
                cell.setOnClickListener(new OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        jySetSpeed(v);
                        for (int k = 0; k < speeds.length; k++) {
                            if (cells[k] != null) {
                                com.github.tvbox.osc.ui.widget.JyPlayerPanels
                                        .applyGrid(cells[k], Math.abs(speeds[k] - v) < 0.001f);
                            }
                        }
                        panel.setSubtitle("当前 " + jySpeedLabel(v));
                        // 只重置控件自动隐藏计时，不关面板
                        jyHoldBottom();
                    }
                });
                cells[idx] = cell;
                line.addView(cell, lp);
            }
            grid.addView(line, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        panel.getBody().addView(grid);

        jyShowPanel(panel);
    }

    private String jySpeedLabel(float v) {
        if (Math.abs(v - Math.round(v)) < 0.001f) return ((int) v) + ".0X";
        String s = String.valueOf(v);
        if (s.length() > 4) s = s.substring(0, 4);
        if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        return s + "X";
    }

    /** 片头二级菜单（原名「跳片」）：片头结束点 + 片尾起点合并，0.1.79q 换成同一套抽屉 */
    /** 解码方式抽屉（0.1.79q）：选项来自配置里的 ijk 组，切完当前集重新起播 */
    private void jyShowDecodePanel() {
        if (mActivity == null) return;
        String cur = "硬解码";
        try {
            cur = mPlayerConfig.getString("ijk");
        } catch (Exception ignored) {
        }
        final List<IJKCode> codecs = ApiConfig.get().getIjkCodes();
        final com.github.tvbox.osc.ui.widget.JyPopPanel panel =
                new com.github.tvbox.osc.ui.widget.JyPopPanel(mActivity,
                        com.github.tvbox.osc.ui.widget.JyPopPanel.WIDTH_DP);
        panel.setHeader("解码方式", "当前 " + cur);
        for (int i = 0; i < codecs.size(); i++) {
            final String name = codecs.get(i).getName();
            boolean on = name.equals(cur);
            LinearLayout row = com.github.tvbox.osc.ui.widget.JyPlayerPanels
                    .cardRow(getContext(), name, on, "切换 ›", "当前");
            row.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    panel.dismiss();
                    try {
                        mPlayerConfig.put("ijk", name);
                        updatePlayerCfgView();
                        listener.updatePlayerCfg();
                        listener.replay(false);
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }
            });
            panel.getBody().addView(row);
        }
        panel.getBody().addView(com.github.tvbox.osc.ui.widget.JyPlayerPanels
                .note(getContext(), "硬解更省电、发热低；画面花屏或卡顿时切软解"));
        jyShowPanel(panel);
    }

    /** 画面比例抽屉（0.1.79q）：0 默认 / 16:9 / 4:3 / 填充 / 原始 / 裁剪 */
    private void jyShowScalePanel() {
        if (mActivity == null) return;
        int cur = 0;
        try {
            cur = mPlayerConfig.getInt("sc");
        } catch (Exception ignored) {
        }
        final com.github.tvbox.osc.ui.widget.JyPopPanel panel =
                new com.github.tvbox.osc.ui.widget.JyPopPanel(mActivity,
                        com.github.tvbox.osc.ui.widget.JyPopPanel.WIDTH_DP);
        panel.setHeader("画面比例", "当前 " + PlayerHelper.getScaleName(cur));
        for (int i = 0; i < 6; i++) {
            final int sc = i;
            boolean on = i == cur;
            LinearLayout row = com.github.tvbox.osc.ui.widget.JyPlayerPanels
                    .cardRow(getContext(), PlayerHelper.getScaleName(i), on, "切换 ›", "当前");
            row.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    panel.dismiss();
                    try {
                        mPlayerConfig.put("sc", sc);
                        updatePlayerCfgView();
                        listener.updatePlayerCfg();
                        mControlWrapper.setScreenScaleType(sc);
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }
            });
            panel.getBody().addView(row);
        }
        panel.getBody().addView(com.github.tvbox.osc.ui.widget.JyPlayerPanels
                .note(getContext(), "长按「缩放」按钮可直接切换横竖屏"));
        jyShowPanel(panel);
    }

    private void jyShowSkipDialog() {
        if (mActivity == null) return;
        final com.github.tvbox.osc.ui.widget.JyPopPanel panel =
                new com.github.tvbox.osc.ui.widget.JyPopPanel(mActivity,
                        com.github.tvbox.osc.ui.widget.JyPopPanel.WIDTH_DP);

        final int[] state = new int[]{jySkipStart(), jySkipEnd()};
        final boolean[] autoOn = new boolean[]{state[0] > 0 || state[1] > 0};
        panel.setHeader("片头", "当前：片头 " + jyTimeShort(state[0]) + " / 片尾 "
                + (state[1] > 0 ? jyTimeShort(state[1]) : "未设"));

        // 自动跳过开关（关掉时把两个值一起清零，否则列表状态会不一致）
        final TextView[] labels = new TextView[2];
        panel.getBody().addView(com.github.tvbox.osc.ui.widget.JyPlayerPanels
                .switchRow(getContext(), "自动跳过片头片尾", autoOn[0],
                        new com.github.tvbox.osc.ui.widget.JyPlayerPanels.OnSwitch() {
                            @Override
                            public void onSwitch(boolean on) {
                                autoOn[0] = on;
                                if (!on) {
                                    jyApplySkip(0, 0);
                                    if (labels[0] != null) labels[0].setText("00:00");
                                    if (labels[1] != null) labels[1].setText("00:00");
                                }
                            }
                        }));

        // 片头结束点
        final TextView stValue = com.github.tvbox.osc.ui.widget.JyPlayerPanels.valueText(getContext());
        labels[0] = stValue;
        LinearLayout stRow = com.github.tvbox.osc.ui.widget.JyPlayerPanels
                .valueRow(getContext(), "片头结束点", stValue, new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        int current = (int) (mControlWrapper.getCurrentPosition() / 1000);
                        jyApplySkip(current, jySkipEnd());
                        stValue.setText(jyTimeShort(current));
                        autoOn[0] = true;
                        panel.update();
                    }
                });
        panel.getBody().addView(stRow);

        // 片尾起点
        final TextView etValue = com.github.tvbox.osc.ui.widget.JyPlayerPanels.valueText(getContext());
        labels[1] = etValue;
        LinearLayout etRow = com.github.tvbox.osc.ui.widget.JyPlayerPanels
                .valueRow(getContext(), "片尾起点", etValue, new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        int duration = (int) (mControlWrapper.getDuration() / 1000);
                        int current = (int) (mControlWrapper.getCurrentPosition() / 1000);
                        int et = Math.max(0, duration - current);
                        jyApplySkip(jySkipStart(), et);
                        etValue.setText(jyTimeShort(et));
                        autoOn[0] = true;
                        panel.update();
                    }
                });
        panel.getBody().addView(etRow);

        stValue.setText(jyTimeShort(state[0]));
        etValue.setText(jyTimeShort(state[1]));

        TextView reset = com.github.tvbox.osc.ui.widget.JyPlayerPanels.ghost(getContext(), "恢复默认");
        reset.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                jyApplySkip(0, 0);
                stValue.setText("00:00");
                etValue.setText("00:00");
                autoOn[0] = false;
                panel.dismiss();
            }
        });
        panel.getBody().addView(reset);
        panel.getBody().addView(com.github.tvbox.osc.ui.widget.JyPlayerPanels
                .note(getContext(), "点「取当前」把当前播放进度设为片头结束 / 片尾起点"));

        jyShowPanel(panel);
    }

    /** 片头面板里的短时间：分秒即可（hh:mm:ss 太长） */
    private String jyTimeShort(int seconds) {
        if (seconds <= 0) return "00:00";
        int h = seconds / 3600;
        int m = (seconds % 3600) / 60;
        int sec = seconds % 60;
        if (h > 0) return String.format("%d:%02d:%02d", h, m, sec);
        return String.format("%02d:%02d", m, sec);
    }

    private TextView jySkipValue() {
        TextView tv = new TextView(getContext());
        tv.setTextSize(12);
        tv.setTextColor(0xFFFF5A2C);
        tv.setGravity(android.view.Gravity.CENTER);
        return tv;
    }

    private LinearLayout jySkipRow(String label, TextView value, OnClickListener onTake) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView name = new TextView(getContext());
        name.setText(label);
        name.setTextSize(13);
        name.setTextColor(0xFFEEEEEE);
        row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        value.setText(PlayerUtils.stringForTime(
                (label.startsWith("片头") ? jySkipStart() : jySkipEnd()) * 1000));
        row.addView(value, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView take = new TextView(getContext());
        take.setText("取当前");
        take.setTextSize(11);
        take.setTextColor(0xFFBBBBBB);
        take.setGravity(android.view.Gravity.CENTER);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(0x1AFFFFFF);
        g.setCornerRadius(jyDp(4));
        take.setBackground(g);
        take.setPadding(jyDp(8), jyDp(4), jyDp(8), jyDp(4));
        take.setOnClickListener(onTake);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, jyDp(26));
        tlp.setMarginStart(jyDp(10));
        row.addView(take, tlp);
        return row;
    }

    private int jySkipStart() {
        try {
            return mPlayerConfig.getInt("st");
        } catch (Exception e) {
            return 0;
        }
    }

    private int jySkipEnd() {
        try {
            return mPlayerConfig.getInt("et");
        } catch (Exception e) {
            return 0;
        }
    }

    private void jyApplySkip(int st, int et) {
        try {
            mPlayerConfig.put("st", Math.max(0, st));
            mPlayerConfig.put("et", Math.max(0, et));
            updatePlayerCfgView();
            listener.updatePlayerCfg();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /** 统一把二级浮层从播放窗口右上角弹出来（anchor 只用来算「不能压到哪里」） */
    public void jyShowPanel(com.github.tvbox.osc.ui.widget.JyPopPanel panel) {
        if (panel == null || mActivity == null) return;
        // 0.1.79s：这套抽屉只属于横屏大画面，竖屏小窗里不弹（否则会盖住详情页）
        if (getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_PORTRAIT) {
            return;
        }
        mHandler.removeCallbacks(mHideBottomRunnable);
        panel.setOnDismiss(new Runnable() {
            @Override
            public void run() {
                jyHoldBottom();
            }
        });
        View playRoot = null;
        try {
            playRoot = mActivity.findViewById(R.id.rootView);
        } catch (Throwable ignored) {
        }
        View row = jyPanelAnchor();
        panel.showTopRight(playRoot != null ? playRoot : row, row);
    }

    /** 二级浮层的统一定位锚点：横屏第二行控件 */ 
    public View jyPanelAnchor() {
        if (jyRow2 != null) return jyRow2;
        return mPlayerTimeResetBtn != null ? mPlayerTimeResetBtn : mFFwdBtn;
    }

    /** 二级页里改了弹幕开关，同步第二行的自绘开关 */
    public void jySetDanmuSwitch(boolean on) {
        if (mDanmuSwitch != null) mDanmuSwitch.setOn(on);
    }

    /** 倍速抽屉点选后立刻生效 */
    public void jySetSpeed(float value) {
        setPlaySpeed(value);
        if (mFFwdTxt != null) mFFwdTxt.setText("倍速");
    }

    /** 聚映 0.1.79l：第二行图标按「墨迹等高」单独给尺寸，不再一律 24dp 画框 */
    private void jySetIconSize(View box, int wDp, int hDp) {
        if (box == null || !(box instanceof ViewGroup)) return;
        View icon = ((ViewGroup) box).getChildAt(0);
        if (icon == null) return;
        ViewGroup.LayoutParams lp = icon.getLayoutParams();
        int w = jyDp(wDp);
        int h = jyDp(hDp);
        if (lp == null) {
            lp = new ViewGroup.LayoutParams(w, h);
        } else {
            lp.width = w;
            lp.height = h;
        }
        icon.setLayoutParams(lp);
    }

    /** 聚映 0.1.79f：按 dp 缩放按钮内图标，并同步点击区宽度（横屏放大 1.5 倍用） */
    private void jyScaleButton(View box, int iconDp, int boxWidthDp) {
        jyScaleButton(box, iconDp, boxWidthDp, 0);
    }

    /** 只改高度（0 表示不改），用于竖屏/横屏之间复位进度行 */
    private void jySetHeight(View v, int dp) {
        if (v == null || dp <= 0) return;
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp == null) return;
        int h = xyz.doikki.videoplayer.util.PlayerUtils.dp2px(getContext(), dp);
        if (lp.height != h) {
            lp.height = h;
            v.setLayoutParams(lp);
        }
    }

    private void jyScaleButton(View box, int iconDp, int boxWidthDp, int boxHeightDp) {
        if (box == null) return;
        jySetHeight(box, boxHeightDp);
        int icon = xyz.doikki.videoplayer.util.PlayerUtils.dp2px(getContext(), iconDp);
        ViewGroup.LayoutParams lp = box.getLayoutParams();
        if (lp != null && boxWidthDp > 0) {
            int bw = xyz.doikki.videoplayer.util.PlayerUtils.dp2px(getContext(), boxWidthDp);
            if (lp.width != bw) {
                lp.width = bw;
                box.setLayoutParams(lp);
            }
        }
        if (box instanceof ViewGroup) {
            View iconView = ((ViewGroup) box).getChildAt(0);
            if (iconView != null) {
                ViewGroup.LayoutParams ilp = iconView.getLayoutParams();
                if (ilp == null) ilp = new ViewGroup.LayoutParams(icon, icon);
                if (ilp.width != icon || ilp.height != icon) {
                    ilp.width = icon;
                    ilp.height = icon;
                    iconView.setLayoutParams(ilp);
                }
            }
        }
    }

    /** 聚映 0.1.71：有下一集才显示「下一集」按钮 */
    public void setNextVisible(boolean hasNext) {
        if (mNextBtn != null) mNextBtn.setVisibility(hasNext ? VISIBLE : GONE);
    }

    public void setTitle(String playTitleInfo) {
        mPlayTitle.setText(playTitleInfo);
    }

    public void resetSpeed() {
        skipEnd = true;
        mHandler.removeMessages(1004);
        mHandler.sendEmptyMessageDelayed(1004, 100);
    }

    public interface VodControlListener {
        void playNext(boolean rmProgress);

        void playPre();

        void prepared();

        void changeParse(ParseBean pb);

        void updatePlayerCfg();

        void replay(boolean replay);

        void errReplay();

        void selectSubtitle();

        void selectAudioTrack();

        void openVideo();

        void showDanmuSetting();

        /** 聚映 0.1.79：弹幕开关（图标即开关） */
        void toggleDanmu(boolean open);

    }

    public void setListener(VodControlListener listener) {
        this.listener = listener;
    }

    private VodControlListener listener;

    private boolean skipEnd = true;

    @SuppressLint("SetTextI18n")
    @Override
    protected void setProgress(int duration, int position) {
        if (mIsDragging) {
            return;
        }
        super.setProgress(duration, position);
        if (skipEnd && position != 0 && duration != 0) {
            int et = 0;
            try {
                et = mPlayerConfig.getInt("et");
            } catch (JSONException e) {
                e.printStackTrace();
            }
            if (et > 0 && position + (et * 1000) >= duration) {
                skipEnd = false;
                listener.playNext(true);
            }
        }
        // takagen99 : Calculate finish time
        long TimeRemaining = mControlWrapper.getDuration() - mControlWrapper.getCurrentPosition();
        Calendar date = Calendar.getInstance();
        long t = date.getTimeInMillis();
        Date afterAdd = new Date(t + TimeRemaining);
        SimpleDateFormat timeEnd = new SimpleDateFormat("HH:mm:ss", Locale.ENGLISH);
        if (isPaused) {
            mTimeEnd.setText(getContext().getString(R.string.vod_remaining_time) + " " + PlayerUtils.stringForTime((int) TimeRemaining) + " | " + getContext().getString(R.string.vod_ends_at) + " " + timeEnd.format(afterAdd));
        } else {
            mTimeEnd.setText(getContext().getString(R.string.vod_ends_at) + " " + timeEnd.format(afterAdd));
        }
        mCurrentTime.setText(PlayerUtils.stringForTimeVod((int) position, (int) duration));
        mTotalTime.setText(PlayerUtils.stringForTimeVod((int) duration, (int) duration));
        seekTime.setText((PlayerUtils.stringForTime(position)) + " | " + (PlayerUtils.stringForTime(duration))); //右上角进度条时间显示
        if (duration > 0) {
            mSeekBar.setEnabled(true);
            int pos = (int) (position * 1.0 / duration * mSeekBar.getMax());
            mSeekBar.setProgress(pos);
        } else {
            mSeekBar.setEnabled(false);
        }
        // 聚映 0.1.80f：二级进度条改为「整集真实缓存进度」，不再显示内存缓冲窗口
        int cachePercent = 0;
        try {
            cachePercent = com.github.tvbox.osc.player.cache.JyHlsPrefetcher.currentCachePercent();
        } catch (Throwable ignored) {
        }
        mSeekBar.setSecondaryProgress(cachePercent * 10);
    }

    private boolean simSlideStart = false;
    private int simSeekPosition = 0;
    private long simSlideOffset = 0;
    private int tapDirection;
    private long lastSlideTime = 0;

    public void tvSlideStop() {
        if (!simSlideStart)
            return;
        mControlWrapper.seekTo(simSeekPosition);
        if (!mControlWrapper.isPlaying())
            mControlWrapper.start();
        simSlideStart = false;
        simSeekPosition = 0;
        simSlideOffset = 0;
    }

    public void tvSlideStart(int dir) {
        int duration = (int) mControlWrapper.getDuration();
        if (duration <= 0)
            return;

        long currentTime = System.currentTimeMillis();
        final int baseSkip = 10000; // 基础跳转10秒
        final float accelerationFactor = 1.5f; // 连续操作时的加速因子
        final long threshold = 500; // 操作间隔阈值500ms

        if (!simSlideStart) {
            simSlideStart = true;
            simSlideOffset = (long) baseSkip * dir;
        } else {
            if (currentTime - lastSlideTime <= threshold) {
                simSlideOffset += (baseSkip * accelerationFactor * dir);
            } else {
                simSlideOffset = (long) baseSkip * dir;
            }
        }
        lastSlideTime = currentTime;
        int currentPosition = (int) mControlWrapper.getCurrentPosition();
        int position = (int) (currentPosition + simSlideOffset);
        if (position > duration) position = duration;
        if (position < 0) position = 0;
        updateSeekUI(currentPosition, position, duration);
        simSeekPosition = position;
    }

    @Override
    protected void updateSeekUI(int curr, int seekTo, int duration) {
        super.updateSeekUI(curr, seekTo, duration);
        if (seekTo > curr) {
            mProgressIcon.setImageResource(R.drawable.play_ffwd);
        } else {
            mProgressIcon.setImageResource(R.drawable.play_rewind);
        }
        mProgressText.setText(PlayerUtils.stringForTime(seekTo) + " / " + PlayerUtils.stringForTime(duration));

        // takagen99: Update Minibar
        int percent = (int) (((double) seekTo / (double) duration) * 100);
        mDialogVideoPauseBar.setProgress(percent);
        mDialogVideoProgressBar.setProgress(percent);

        mHandler.sendEmptyMessage(1000);
        mHandler.removeMessages(1001);
        mHandler.sendEmptyMessageDelayed(1001, 1000);
    }

    // takagen99: (Optional) Hide Bottom Control if trigger Brightness / Volume Slider
//    @Override
//    protected void slideToChangeBrightness(float deltaY) {
//        if (isBottomVisible()) {
//            hideBottom();
//        }
//        super.slideToChangeBrightness(deltaY);
//    }
//    @Override
//    protected void slideToChangeVolume(float deltaY) {
//        if (isBottomVisible()) {
//            hideBottom();
//        }
//        super.slideToChangeVolume(deltaY);
//    }

    @Override
    protected void onPlayStateChanged(int playState) {
        super.onPlayStateChanged(playState);
        EventBus.getDefault().post(new RefreshEvent(RefreshEvent.TYPE_REFRESH_NOTIFY, null));
        switch (playState) {
            case VideoView.STATE_IDLE:
                break;
            case VideoView.STATE_PLAYING:
                isPaused = false;
                mPauseImg.setImageDrawable(getResources().getDrawable(R.drawable.v_pause));
                startProgress();
                break;
            case VideoView.STATE_PAUSED:
                isPaused = true;
                mPauseImg.setImageDrawable(getResources().getDrawable(R.drawable.v_play));
                break;
            case VideoView.STATE_ERROR:
                listener.errReplay();
                break;
            case VideoView.STATE_PREPARED:
                listener.prepared();
                // takagen99 : Add Video Resolution
                if (mControlWrapper.getVideoSize().length >= 2) {
                    mPlayerResolution.setText(mControlWrapper.getVideoSize()[0] + " x " + mControlWrapper.getVideoSize()[1]);
                    initLandscapePortraitBtnInfo();
                }
            case VideoView.STATE_BUFFERED:
                break;
            case VideoView.STATE_PREPARING:
            case VideoView.STATE_BUFFERING:
                break;
            case VideoView.STATE_PLAYBACK_COMPLETED:
                listener.playNext(true);
                break;
        }
    }

    boolean isBottomVisible() {
        return mBottomRoot.getVisibility() == VISIBLE;
    }

    void showBottom() {
        mHandler.removeMessages(1003);
        mHandler.sendEmptyMessage(1002);
        mHandler.post(mTimeRunnable);
        mHandler.postDelayed(mHideBottomRunnable, 8000);
    }

    Runnable mHideBottomRunnable = new Runnable() {
        @Override
        public void run() {
            hideBottom();
        }
    };

    public void hideBottom() {
        com.github.tvbox.osc.ui.widget.JyPopPanel.dismissShowing();
        mHandler.removeMessages(1002);
        mHandler.sendEmptyMessage(1003);
        mHandler.removeCallbacks(mHideBottomRunnable);
    }

    void increasePlaySpeed(float speed) {
        if (speed == 5) {
            speed = 0.25f;
        } else if (speed >= 2 & speed < 3) {
            speed += 0.5f;
        } else if (speed >= 3) {
            speed += 1.0f;
        } else {
            speed += 0.25f;
        }
        setPlaySpeed(speed);
    }

    void decreasePlaySpeed(float speed) {
        if (speed == 0.25f) {
            speed = 5.0f;
        } else if (speed > 3) {
            speed -= 1.0f;
        } else if (speed > 2 & speed <= 3) {
            speed -= 0.5f;
        } else {
            speed -= 0.25f;
        }
        setPlaySpeed(speed);
    }

    void setPlaySpeed(float value) {
        try {
            mPlayerConfig.put("sp", value);
            updatePlayerCfgView();
            listener.updatePlayerCfg();
            mControlWrapper.setSpeed(value);
        } catch (JSONException err) {
            err.printStackTrace();
        }
    }

    void increaseTime(String type) {
        try {
            int step = Hawk.get(HawkConfig.PLAY_TIME_STEP, 5);
            int time = mPlayerConfig.getInt(type);
            time += step;
            if (time > 30 * 10)
                time = 0;          // 600 = 10 mins
            mPlayerConfig.put(type, time);

//            // takagen99: Reference FongMi to get exact opening skip time
//            int current = (int) mControlWrapper.getCurrentPosition();
//            int duration = (int) mControlWrapper.getDuration();
//            if (current > duration / 2) return;
//            mPlayerConfig.put("st", current / 1000);

            updatePlayerCfgView();
            listener.updatePlayerCfg();
        } catch (JSONException e) {
            e.printStackTrace();
        }
    }

    void decreaseTime(String type) {
        try {
            int step = Hawk.get(HawkConfig.PLAY_TIME_STEP, 5);
            int time = mPlayerConfig.getInt(type);
            time -= step;
            if (time < 0)
                time = (30 * 10);
            mPlayerConfig.put(type, time);

//            // takagen99: Reference FongMi to get exact ending skip time
//            int current = (int) mControlWrapper.getCurrentPosition();
//            int duration = (int) mControlWrapper.getDuration();
//            if (current < duration / 2) return;
//            mPlayerConfig.put("et", (duration - current) / 1000);

            updatePlayerCfgView();
            listener.updatePlayerCfg();
        } catch (JSONException e) {
            e.printStackTrace();
        }
    }

    // takagen99 : Check Pause
    private boolean isPaused = false;
    private boolean isKeyUp = false;

    @Override
    public boolean onKeyEvent(KeyEvent event) {
        int keyCode = event.getKeyCode();
        int action = event.getAction();
        boolean isInPlayback = isInPlaybackState();

        if (super.onKeyEvent(event)) {
            return true;
        }
        if (isBottomVisible()) {
            mHandler.removeCallbacks(mHideBottomRunnable);
            mHandler.postDelayed(mHideBottomRunnable, 8000);
            return super.dispatchKeyEvent(event);
        }
        if (action == KeyEvent.ACTION_DOWN) {
            if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT || keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                if (isInPlayback) {
                    tvSlideStart(keyCode == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1);
                    return true;
                }
            } else if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
                if (isInPlayback) {
                    togglePlay();
                    if (!isBottomVisible() && isPaused) {
                        showBottom();
                    }
                    return true;
                }
                // takagen99 : Key Up to focus Start Time Skip
            } else if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                if (!isBottomVisible()) {
                    showBottom();
                    isKeyUp = true;
                    return true;
                }
            } else if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                if (!isBottomVisible()) {
                    showBottom();
                    return true;
                }
            }
        } else if (action == KeyEvent.ACTION_UP) {
            if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT || keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                if (isInPlayback) {
                    tvSlideStop();
                    return true;
                }
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int keyCode = event.getKeyCode();
        if (isBottomVisible() && mFFwdBtn.isFocused()) {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                    try {
                        float speed = (float) mPlayerConfig.getDouble("sp");
                        increasePlaySpeed(speed);
                    } catch (JSONException e) {
                        e.printStackTrace();
                    }
                } else if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                    try {
                        float speed = (float) mPlayerConfig.getDouble("sp");
                        decreasePlaySpeed(speed);
                    } catch (JSONException e) {
                        e.printStackTrace();
                    }
                }
            }
        } else if (isBottomVisible() && mPlayerTimeStartBtn.isFocused()) {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                    increaseTime("st");
                } else if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                    decreaseTime("st");
                }
            }
        } else if (isBottomVisible() && mPlayerTimeSkipBtn.isFocused()) {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                    increaseTime("et");
                } else if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                    decreaseTime("et");
                }
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public boolean onSingleTapConfirmed(MotionEvent e) {
        if (!isBottomVisible()) {
            showBottom();
        } else {
            hideBottom();
        }
        return true;
    }

    // takagen99 : Add long press to fast forward x3 speed
    private boolean fromLongPress;
    private float currentSpeed;

    @Override
    public void onLongPress(MotionEvent e) {
        if (!isPaused) {
            fromLongPress = true;
            try {
                currentSpeed = (float) mPlayerConfig.getDouble("sp");
                circularReveal(mTapSeek, 1);
                // Set Fast Forward Icon
                mProgressTop.setVisibility(VISIBLE);
                mPauseIcon.setImageResource(R.drawable.play_ffwd);
                // Set x3 Speed only if less than x3
                if (currentSpeed < 3.0f) {
                    mSpeed = 3.0f;
                } else {
                    mSpeed = currentSpeed;
                }
                setPlaySpeed(mSpeed);
            } catch (JSONException f) {
                f.printStackTrace();
            }
        }
    }

    // takagen99 : On release long press, resume previous speed
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_UP) {
            if (fromLongPress) {
                // Set back to Pause Icon
                mProgressTop.setVisibility(GONE);
                mPauseIcon.setImageResource(R.drawable.play_pause);
                // Set back to current speed
                mSpeed = currentSpeed;
                setPlaySpeed(mSpeed);
                fromLongPress = false;
            }
        }
        return super.onTouchEvent(e);
    }

    // takagen99 : Added double tap to rewind or fast forward with animation
    @Override
    public boolean onDoubleTap(MotionEvent e) {
        int threeScreen = PlayerUtils.getScreenWidth(getContext(), true) / 3;

        if (e.getX() > 0 && e.getX() < threeScreen) {
            // left side <<<<<
            tapDirection = -1;
        } else if ((e.getX() > threeScreen) && (e.getX() < (threeScreen * 2))) {
            // middle screen
            tapDirection = 0;
        } else if (e.getX() > (threeScreen * 2)) {
            // right side >>>>>
            tapDirection = 1;
        }
        if (tapDirection == 0 || isPaused) {
            togglePlay();
        } else {
            circularReveal(mTapSeek, tapDirection);
            int duration = (int) mControlWrapper.getDuration();
            int currentPosition = (int) mControlWrapper.getCurrentPosition();
            // Fast Forward or Backward by 10 seconds
            int position = (int) (10000.0f * tapDirection) + currentPosition;
            if (position > duration) position = duration;
            if (position < 0) position = 0;
            updateSeekUI(currentPosition, position, duration);
            mControlWrapper.seekTo(position);
        }
        return true;
    }

    @TargetApi(Build.VERSION_CODES.LOLLIPOP)
    public static void circularReveal(View v, int direction) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            int radius = Math.max(v.getWidth(), v.getHeight()) / 2;
            int width = 0;
            if (direction == 1) {
                width = v.getWidth();
            }
            TransitionManager.beginDelayedTransition((ViewGroup) v);
            Animator anim = ViewAnimationUtils.createCircularReveal(v, width, v.getHeight() / 2, 0, radius);
            anim.addListener(new Animator.AnimatorListener() {
                @Override
                public void onAnimationStart(Animator animation) {
                    v.setVisibility(VISIBLE);
                }

                @Override
                public void onAnimationEnd(Animator animation) {
                    v.setVisibility(GONE);
                }

                @Override
                public void onAnimationCancel(Animator animation) {

                }

                @Override
                public void onAnimationRepeat(Animator animation) {

                }
            });
            anim.setDuration(600);
            anim.start();
        }
    }

    private class LockRunnable implements Runnable {
        @Override
        public void run() {
            mLockView.setVisibility(GONE);
        }
    }

    @Override
    public boolean onBackPressed() {
        if (super.onBackPressed()) {
            return true;
        }
        if (isBottomVisible()) {
            hideBottom();
            return true;
        }
        int checkOrientation = mActivity.getRequestedOrientation();
        if (checkOrientation == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT || checkOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT || checkOrientation == ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT) {
            mActivity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        }
        return false;
    }

    public void updateDanmuBtn(){
        if (ScreenUtils.isTv(getContext())) {
            if(hasDanmu){
                mDanmuSetting.setVisibility(VISIBLE);
            }else{
                mDanmuSetting.setVisibility(GONE);
            }
        } else if (mDanmuSetting != null) {
            // 聚映 0.1.79：手机端弹幕开关常驻在第二行，没有弹幕源时降透明度，不隐藏
            mDanmuSetting.setVisibility(VISIBLE);
            mDanmuSetting.setAlpha(hasDanmu ? 1f : 0.35f);
        }
    }

    public void setHasDanmu(boolean hasDanmu){
        this.hasDanmu = hasDanmu;
    }

    public void evaluateScript(SourceBean sourceBean,String url, WebView web_view, XWalkView xWalk_view){
        String clickSelector = sourceBean.getClickSelector().trim();
        clickSelector=clickSelector.isEmpty()?VideoParseRuler.getHostScript(url):clickSelector;
        if (!clickSelector.isEmpty()) {
            String selector;
            if (clickSelector.contains(";") && !clickSelector.endsWith(";")) {
                String[] parts = clickSelector.split(";", 2);
                if (!url.contains(parts[0])) {
                    return;
                }
                selector = parts[1].trim();
            } else {
                selector = clickSelector.trim();
            }
            // 构造点击的 JS 代码
            String js = selector;
//            if(!selector.contains("click()"))js+=".click();";
            if(web_view!=null){
                //4.4以上才支持这种写法
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                    web_view.evaluateJavascript(js, null);
                } else {
                    web_view.loadUrl("javascript:" + js);
                }
            }
            if(xWalk_view!=null){
                //4.0+开始全部支持这种写法
                xWalk_view.evaluateJavascript(js, null);
            }
        }
    }	    
}
