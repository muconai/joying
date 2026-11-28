package com.github.tvbox.osc.ui.fragment;

import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Message;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.ConsoleMessage;
import android.webkit.CookieManager;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.webkit.SslErrorHandler;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;
import androidx.media3.common.Player;
import androidx.media3.common.text.Cue;
import androidx.recyclerview.widget.DiffUtil;

import com.github.catvod.crawler.Spider;
import com.github.tvbox.osc.R;
import com.github.tvbox.osc.api.ApiConfig;
import com.github.tvbox.osc.base.App;
import com.github.tvbox.osc.base.BaseLazyFragment;
import com.github.tvbox.osc.bean.ParseBean;
import com.github.tvbox.osc.bean.SourceBean;
import com.github.tvbox.osc.bean.SubtitleBean;
import com.github.tvbox.osc.bean.VodInfo;
import com.github.tvbox.osc.cache.CacheManager;
import com.github.tvbox.osc.event.RefreshEvent;
import com.github.tvbox.osc.player.EXOmPlayer;
import com.github.tvbox.osc.player.IjkmPlayer;
import com.github.tvbox.osc.player.cache.JyHlsPrefetcher;
import com.github.tvbox.osc.player.cache.JyNextEpResolver;
import com.github.tvbox.osc.player.MyVideoView;
import xyz.doikki.videoplayer.player.AndroidMediaPlayer;
import com.github.tvbox.osc.player.TrackInfo;
import com.github.tvbox.osc.player.TrackInfoBean;
import com.github.tvbox.osc.player.controller.VodController;
import com.github.tvbox.osc.player.danmu.Parser;
import com.github.tvbox.osc.player.thirdparty.Kodi;
import com.github.tvbox.osc.player.thirdparty.MXPlayer;
import com.github.tvbox.osc.player.thirdparty.ReexPlayer;
import com.github.tvbox.osc.server.ControlManager;
import com.github.tvbox.osc.server.RemoteServer;
import com.github.tvbox.osc.subtitle.model.Subtitle;
import com.github.tvbox.osc.ui.activity.DetailActivity;
import com.github.tvbox.osc.ui.adapter.SelectDialogAdapter;
import com.github.tvbox.osc.ui.dialog.DanmuSettingDialog;
import com.github.tvbox.osc.ui.dialog.SearchSubtitleDialog;
import com.github.tvbox.osc.ui.dialog.SelectDialog;
import com.github.tvbox.osc.ui.dialog.SubtitleDialog;
import com.github.tvbox.osc.util.AdBlocker;
import com.github.tvbox.osc.util.DefaultConfig;
import com.github.tvbox.osc.util.FileUtils;
import com.github.tvbox.osc.util.HawkConfig;
import com.github.tvbox.osc.util.HawkUtils;
import com.github.tvbox.osc.util.LOG;
import com.github.tvbox.osc.util.M3U8;
import com.github.tvbox.osc.util.MD5;
import com.github.tvbox.osc.util.parser.SuperParse;
import com.github.tvbox.osc.util.PlayerHelper;
import com.github.tvbox.osc.util.StringUtils;
import com.github.tvbox.osc.util.SubtitleHelper;
import com.github.tvbox.osc.util.VideoParseRuler;
import com.github.tvbox.osc.util.XWalkUtils;
import com.github.tvbox.osc.util.thunder.Jianpian;
import com.github.tvbox.osc.util.thunder.Thunder;
import com.github.tvbox.osc.viewmodel.SourceViewModel;
import com.lzy.okgo.OkGo;
import com.lzy.okgo.callback.AbsCallback;
import com.lzy.okgo.model.HttpHeaders;
import com.lzy.okgo.model.Response;
import com.obsez.android.lib.filechooser.ChooserDialog;
import com.orhanobut.hawk.Hawk;

import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;
import org.jetbrains.annotations.NotNull;
import org.json.JSONException;
import org.json.JSONObject;
import org.xwalk.core.XWalkJavascriptResult;
import org.xwalk.core.XWalkResourceClient;
import org.xwalk.core.XWalkSettings;
import org.xwalk.core.XWalkUIClient;
import org.xwalk.core.XWalkView;
import org.xwalk.core.XWalkWebResourceRequest;
import org.xwalk.core.XWalkWebResourceResponse;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import master.flame.danmaku.danmaku.model.BaseDanmaku;
import master.flame.danmaku.danmaku.model.IDisplayer;
import master.flame.danmaku.danmaku.model.android.DanmakuContext;
import master.flame.danmaku.ui.widget.DanmakuView;
import me.jessyan.autosize.AutoSize;
import tv.danmaku.ijk.media.player.IMediaPlayer;
import tv.danmaku.ijk.media.player.IjkTimedText;
import xyz.doikki.videoplayer.player.AbstractPlayer;
import xyz.doikki.videoplayer.player.ProgressManager;

public class PlayFragment extends BaseLazyFragment {
    public MyVideoView mVideoView;
    private TextView mPlayLoadTip;
    private ImageView mPlayLoadErr;
    private View mPlayLoading;
    private View mJyLoadBox;
    /** 弹幕解析出来的真实条数：-1=还没解析，0=源里没有弹幕，>0=可用 */
    private int jyDanmuCount = -1;
    private VodController mController;
    private SourceViewModel sourceViewModel;
    private Handler mHandler;

    ExecutorService executorService;
    private DanmakuView mDanmuView;
    private DanmakuContext mDanmakuContext;
    private String danmuText;

    private String videoURL;
    private long videoDuration = -1;
    private List<String> videoSegmentationURL = new ArrayList<>();

    @Override
    protected int getLayoutResID() {
        return R.layout.activity_play;
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void refresh(RefreshEvent event) {
        if (event.type == RefreshEvent.TYPE_SUBTITLE_SIZE_CHANGE) {
            mController.mSubtitleView.setTextSize((int) event.obj);
        }
        if (event.type == RefreshEvent.TYPE_SET_DANMU_SETTINGS) {
            setDanmuViewSettings((Boolean) event.obj);
        }
    }

    @Override
    protected void init() {
        initView();
        initViewModel();
        initData();
        initDanmuView();
    }
    private void initDanmuView() {
        mDanmuView  = findViewById(R.id.danmaku);
        mDanmakuContext = DanmakuContext.create();
        mVideoView.setDanmuView(mDanmuView);
    }

    private void setDanmuViewSettings(boolean reload) {
        float speed = HawkUtils.getDanmuSpeed();
        float alpha = HawkUtils.getDanmuAlpha();
        float sizeScale = HawkUtils.getDanmuSizeScale();
        int maxLine = HawkUtils.getDanmuMaxLine();
        HashMap<Integer, Integer> maxLines = new HashMap<>();
        maxLines.put(BaseDanmaku.TYPE_FIX_TOP, maxLine);
        maxLines.put(BaseDanmaku.TYPE_SCROLL_RL, maxLine);
        maxLines.put(BaseDanmaku.TYPE_SCROLL_LR, maxLine);
        maxLines.put(BaseDanmaku.TYPE_FIX_BOTTOM, maxLine);
        mDanmakuContext.setMaximumLines(maxLines).setScrollSpeedFactor(speed).setDanmakuTransparency(alpha).setScaleTextSize(sizeScale);
        mDanmakuContext.setDanmakuStyle(IDisplayer.DANMAKU_STYLE_STROKEN, 3).setDanmakuMargin(8);
        if (reload){
            if (executorService != null){
                executorService.shutdownNow();
                executorService = null;
            }
            executorService = Executors.newSingleThreadExecutor();
            executorService.execute(() -> {
                mDanmuView.release();
                Parser parser = new Parser(danmuText);
                mDanmuView.prepare(parser, mDanmakuContext);
                int cnt = 0;
                try {
                    cnt = parser.getDanmakus() == null ? 0 : parser.getDanmakus().size();
                } catch (Throwable ignored) {}
                jyDanmuCount = cnt;
                // 聚映 0.1.79：解析完真的 show()/start()，否则弹幕层永远不滚
                final boolean prepared = mDanmuView.isPrepared();
                final int finalCnt = cnt;
                App.post(()->{
                    if (mDanmuView == null || !prepared) return;
                    // 0.1.79：解析到 0 条说明源地址在、内容没有——别再谎报「正在渲染」
                    if (finalCnt <= 0) {
                        mDanmuView.setVisibility(View.GONE);
                        if (mController != null) {
                            mController.setHasDanmu(false);
                            mController.updateDanmuBtn();
                        }
                        return;
                    }
                    if (mController != null) {
                        mController.setHasDanmu(true);
                        mController.updateDanmuBtn();
                    }
                    if (TextUtils.isEmpty(danmuText) || !HawkUtils.getDanmuOpen()) {
                        mDanmuView.setVisibility(View.GONE);
                        return;
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && mActivity != null
                            && mActivity.isInPictureInPictureMode()) return;
                    mDanmuView.setVisibility(View.VISIBLE);
                    mDanmuView.show();
                    long pos = mVideoView != null ? mVideoView.getCurrentPosition() : 0;
                    mDanmuView.seekTo(pos);
                    mDanmuView.start(pos);
                });
            });
        }
    }

    public VodController getVodController() {
        return mController;
    }

    private void initView() {
        EventBus.getDefault().register(this);
        mHandler = new Handler(new Handler.Callback() {
            @Override
            public boolean handleMessage(@NonNull Message msg) {
                if (msg.what == 100) {
                    stopParse();
                    errorWithRetry("嗅探错误", false);
                } else if (msg.what == 200) {
                    if (mHandler.hasMessages(100)) {
                        setTip("加载完成，嗅探视频中", true, false);
                    }
                } else if (msg.what == 300) {
                    // 聚映 0.1.80d：Exo 播放失败先回退 IJK 重试一次，再报错
                    if (jyTryFallbackToIjk((String) msg.obj)) return true;
                    setTip((String)msg.obj, false, true);
                }
                return false;
            }
        });
        mVideoView = findViewById(R.id.mVideoView);
        mPlayLoadTip = findViewById(R.id.play_load_tip);
        mPlayLoading = findViewById(R.id.play_loading);
        mPlayLoadErr = findViewById(R.id.play_load_error);
        mJyLoadBox = findViewById(R.id.jy_load_box);
        jyApplyLoadingSize();
        mController = new VodController(requireContext());
        mController.setCanChangePosition(true);
        mController.setEnableInNormal(true);
        mController.setGestureEnabled(true);
        ProgressManager progressManager = new ProgressManager() {
            @Override
            public void saveProgress(String url, long progress) {
                if (videoDuration == 0) return;
                CacheManager.save(MD5.string2MD5(url), progress);
            }

            @Override
            public long getSavedProgress(String url) {
                int st = 0;
                try {
                    st = mVodPlayerCfg.getInt("st");
                } catch (JSONException e) {
                    e.printStackTrace();
                }
                long skip = st * 1000L;
                if (CacheManager.getCache(MD5.string2MD5(url)) == null) {
                    return skip;
                }
                long rec = (long) CacheManager.getCache(MD5.string2MD5(url));
                if (rec < skip)
                    return skip;
                return rec;
            }
        };
        mVideoView.setProgressManager(progressManager);
        mController.setListener(new VodController.VodControlListener() {

            @Override
            public void showDanmuSetting() {
                if (mActivity == null || mController == null) return;
                com.github.tvbox.osc.ui.widget.JyPopPanel panel =
                        com.github.tvbox.osc.ui.widget.JyPlayerPanels.danmu(mActivity, mDanmuView, danmuText, jyDanmuCount,
                                new com.github.tvbox.osc.ui.widget.JyPlayerPanels.DanmuSwitchCb() {
                                    @Override
                                    public void onSwitch(boolean open) {
                                        if (mController != null) mController.jySetDanmuSwitch(open);
                                        if (mDanmuView == null) return;
                                        if (!open) {
                                            try {
                                                mDanmuView.pause();
                                            } catch (Throwable ignored) {
                                            }
                                            mDanmuView.setVisibility(View.GONE);
                                            return;
                                        }
                                        if (TextUtils.isEmpty(danmuText)) {
                                            mDanmuView.setVisibility(View.GONE);
                                            return;
                                        }
                                        mDanmuView.setVisibility(View.VISIBLE);
                                        if (!mDanmuView.isPrepared()) {
                                            setDanmuViewSettings(true);
                                        } else {
                                            try {
                                                mDanmuView.show();
                                                mDanmuView.resume();
                                            } catch (Throwable ignored) {
                                            }
                                        }
                                    }
                                });
                mController.jyShowPanel(panel);
            }

            @Override
            public void toggleDanmu(boolean open) {
                HawkUtils.setDanmuOpen(open);
                if (mDanmuView == null || mController == null) return;
                mController.jySetDanmuSwitch(open);
                if (!open) {
                    // 0.1.79k：关弹幕只暂停并隐藏，不再 release 重解析，所以点下去不卡
                    try {
                        mDanmuView.pause();
                    } catch (Throwable ignored) {
                    }
                    mDanmuView.setVisibility(View.GONE);
                    return;
                }
                if (TextUtils.isEmpty(danmuText)) {
                    mDanmuView.setVisibility(View.GONE);
                    return;
                }
                mDanmuView.setVisibility(View.VISIBLE);
                // 只有弹幕还没解析过（比如进来时是关着的）才重新准备一次
                if (!mDanmuView.isPrepared()) {
                    setDanmuViewSettings(true);
                } else {
                    try {
                        mDanmuView.seekTo(mVideoView.getCurrentPosition());
                        mDanmuView.resume();
                    } catch (Throwable ignored) {
                    }
                }
            }

            @Override
            public void playNext(boolean rmProgress) {
                if (videoSegmentationURL.size() > 0) {
                    for (int i=0; i<videoSegmentationURL.size()-1; i++) {
                        if (videoSegmentationURL.get(i).equals(videoURL)) {
                            mVideoView.setPlayFromZeroPositionOnce(true);
                            startPlayUrl(videoSegmentationURL.get(i+1), new HashMap<>());//todo header
                            return;
                        }
                    }
                }
                String preProgressKey = progressKey;
                PlayFragment.this.playNext(rmProgress);
                if (rmProgress && preProgressKey != null)
                    CacheManager.delete(MD5.string2MD5(preProgressKey), 0);
            }

            @Override
            public void playPre() {
                if (videoSegmentationURL.size() > 0) {
                    for (int i=1; i<videoSegmentationURL.size(); i++) {
                        if (videoSegmentationURL.get(i).equals(videoURL)) {
                            mVideoView.setPlayFromZeroPositionOnce(true);
                            startPlayUrl(videoSegmentationURL.get(i-1), new HashMap<>());//todo header
                            return;
                        }
                    }
                }
                PlayFragment.this.playPrevious();
            }

            @Override
            public void changeParse(ParseBean pb) {
                autoRetryCount = 0;
                doParse(pb);
            }

            @Override
            public void updatePlayerCfg() {
                mVodInfo.playerCfg = mVodPlayerCfg.toString();
                EventBus.getDefault().post(new RefreshEvent(RefreshEvent.TYPE_REFRESH, mVodPlayerCfg));
            }

            @Override
            public void replay(boolean replay) {
                autoRetryCount = 0;
                play(replay);
            }

            @Override
            public void errReplay() {
                try {
                    if (getActivity() instanceof com.github.tvbox.osc.ui.activity.DetailActivity) {
                        ((com.github.tvbox.osc.ui.activity.DetailActivity) getActivity()).jyOnPlayError();
                    }
                } catch (Throwable ignored) {
                }
                errorWithRetry("视频播放出错", false);
            }

            @Override
            public void selectSubtitle() {
                try {
                    selectMySubtitle();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }

            @Override
            public void selectAudioTrack() {
                selectMyAudioTrack();
            }

            @Override
            public void openVideo() {
                openMyVideo();
            }

            @Override
            public void prepared() {
                initSubtitleView();
            }

        });
        mVideoView.setVideoController(mController);
        mVideoView.setmHandler(mHandler);
    }

    //设置字幕
    void setSubtitle(String path) {
        if (path != null && path.length() > 0) {
            // 设置字幕
            mController.mSubtitleView.setVisibility(View.GONE);
            mController.mSubtitleView.setSubtitlePath(path);
            mController.mSubtitleView.setVisibility(View.VISIBLE);
        }
    }

    void selectMySubtitle() throws Exception {
        if (getActivity() == null || mController == null) return;
        final android.app.Activity act = getActivity();
        com.github.tvbox.osc.ui.widget.JyPopPanel panel =
                com.github.tvbox.osc.ui.widget.JyPlayerPanels.subtitle(act,
                        SubtitleHelper.getTextSize(act), SubtitleHelper.getTimeDelay(),
                        new com.github.tvbox.osc.ui.widget.JyPlayerPanels.SubtitleCb() {
                            @Override
                            public void internal() {
                                selectMyInternalSubtitle();
                            }

                            @Override
                            public void local() {
                                new ChooserDialog(getActivity())
                                    .withFilter(false, false, "srt", "ass", "scc", "stl", "ttml")
                                    .withStartFile("/storage/emulated/0/Download")
                                    .withChosenListener(new ChooserDialog.Result() {
                                        @Override
                                        public void onChoosePath(String path, File pathFile) {
                                            LOG.i("Local SubtitleBean Path: " + path);
                                            setSubtitle(path);
                                        }
                                    })
                                    .build()
                                    .show();
                            }

                            @Override
                            public void search() {
                                SearchSubtitleDialog searchSubtitleDialog = new SearchSubtitleDialog(getActivity());
                                searchSubtitleDialog.setSubtitleLoader(new SearchSubtitleDialog.SubtitleLoader() {
                                    @Override
                                    public void loadSubtitle(SubtitleBean subtitle) {
                                        if (!isAdded()) return;
                                        requireActivity().runOnUiThread(new Runnable() {
                                            @Override
                                            public void run() {
                                                String zimuUrl = subtitle.getUrl();
                                                LOG.i("Remote SubtitleBean Url: " + zimuUrl);
                                                setSubtitle(zimuUrl);
                                                if (searchSubtitleDialog != null) {
                                                    searchSubtitleDialog.dismiss();
                                                }
                                            }
                                        });
                                    }
                                });
                                if (mVodInfo.playFlag.contains("Ali") || mVodInfo.playFlag.contains("parse")) {
                                    searchSubtitleDialog.setSearchWord(mVodInfo.playNote);
                                } else {
                                    searchSubtitleDialog.setSearchWord(mVodInfo.name);
                                }
                                searchSubtitleDialog.show();
                            }

                            @Override
                            public void setSize(int size) {
                                mController.mSubtitleView.setTextSize(size);
                            }

                            @Override
                            public void setDelay(int deltaMillis) {
                                mController.mSubtitleView.setSubtitleDelay(deltaMillis);
                            }

                            @Override
                            public void setStyle(int delta) {
                                int count = SubtitleHelper.getTextStyleSize();
                                if (count <= 0) return;
                                int cur = (SubtitleHelper.getTextStyle() + delta + count) % count;
                                setSubtitleViewTextStyle(cur);
                            }
                        });
        mController.jyShowPanel(panel);
    }

    void setSubtitleViewTextStyle(int style) {
        SubtitleHelper.upTextStyle(mController.mSubtitleView,style);
    }

    void selectMyInternalSubtitle() {
        AbstractPlayer mediaPlayer = mVideoView.getMediaPlayer();
        TrackInfo trackInfo = null;

        if (mediaPlayer instanceof EXOmPlayer) {
            trackInfo = ((EXOmPlayer) mediaPlayer).getTrackInfo();
        }
        if (mediaPlayer instanceof IjkmPlayer) {
            trackInfo = ((IjkmPlayer) mediaPlayer).getTrackInfo();
        }

        if (trackInfo == null) {
            Toast.makeText(mContext, getString(R.string.vod_sub_na), Toast.LENGTH_SHORT).show();
            return;
        }

        List<TrackInfoBean> bean = trackInfo.getSubtitle();
        if (bean.size() < 1) {
            Toast.makeText(mContext, getString(R.string.vod_sub_na), Toast.LENGTH_SHORT).show();
            return;
        }
        SelectDialog<TrackInfoBean> dialog = new SelectDialog<>(getActivity());
        dialog.setTip(getString(R.string.vod_sub_sel));
        dialog.setAdapter(null, new SelectDialogAdapter.SelectDialogInterface<TrackInfoBean>() {
            @Override
            public void click(TrackInfoBean value, int pos) {
                mController.mSubtitleView.setVisibility(View.VISIBLE);
                try {
                    for (TrackInfoBean subtitle : bean) {
                        subtitle.selected = subtitle.trackId == value.trackId;
                    }
                    mediaPlayer.pause();
                    long progress = mediaPlayer.getCurrentPosition();//保存当前进度，ijk 切换轨道 会有快进几秒
                    if (mediaPlayer instanceof IjkmPlayer) {
                        mController.mSubtitleView.destroy();
                        mController.mSubtitleView.clearSubtitleCache();
                        mController.mSubtitleView.isInternal = true;
                        ((IjkmPlayer) mediaPlayer).setTrack(value.trackId);
                        new Handler().postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                mediaPlayer.seekTo(progress);
                                mediaPlayer.start();
                                mController.startProgress();
                            }
                        }, 800);
                    }
                    if (mediaPlayer instanceof EXOmPlayer) {
                        mController.mSubtitleView.destroy();
                        mController.mSubtitleView.clearSubtitleCache();
                        mController.mSubtitleView.isInternal = true;
                        ((EXOmPlayer) mediaPlayer).selectExoTrack(value);
                        new Handler().postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                mediaPlayer.seekTo(progress);
                                mediaPlayer.start();
                                mController.startProgress();
                            }
                        }, 800);
                    }
                    dialog.dismiss();
                } catch (Exception e) {
                    LOG.e("切换内置字幕出错");
                }
            }

            @Override
            public String getDisplay(TrackInfoBean val) {
                return val.name + (StringUtils.isEmpty(val.language) ? "" : " " + val.language);
            }
        }, new DiffUtil.ItemCallback<TrackInfoBean>() {
            @Override
            public boolean areItemsTheSame(@NonNull @NotNull TrackInfoBean oldItem, @NonNull @NotNull TrackInfoBean newItem) {
                return oldItem.trackId == newItem.trackId;
            }

            @Override
            public boolean areContentsTheSame(@NonNull @NotNull TrackInfoBean oldItem, @NonNull @NotNull TrackInfoBean newItem) {
                return oldItem.trackId == newItem.trackId;
            }
        }, bean, trackInfo.getSubtitleSelected(false));
        dialog.show();
    }

    void selectMyAudioTrack() {
        AbstractPlayer mediaPlayer = mVideoView.getMediaPlayer();

        TrackInfo trackInfo = null;
        if (mediaPlayer instanceof IjkmPlayer) {
            trackInfo = ((IjkmPlayer) mediaPlayer).getTrackInfo();
        }
        if (mediaPlayer instanceof EXOmPlayer) {
            trackInfo = ((EXOmPlayer) mediaPlayer).getTrackInfo();
        }
        if (mediaPlayer instanceof AndroidMediaPlayer) {
            trackInfo = ((AndroidMediaPlayer) mediaPlayer).getTrackInfo();
        }

        if (trackInfo == null) {
            Toast.makeText(mContext, getString(R.string.vod_no_audio), Toast.LENGTH_SHORT).show();
            return;
        }

        List<TrackInfoBean> bean = trackInfo.getAudio();
        if (bean.size() < 1) {
            Toast.makeText(mContext, getString(R.string.vod_no_audio), Toast.LENGTH_SHORT).show();
            return;
        }
        final java.util.List<TrackInfoBean> audioList = bean;
        final com.github.tvbox.osc.ui.widget.JyPopPanel[] holder = new com.github.tvbox.osc.ui.widget.JyPopPanel[1];
        holder[0] = com.github.tvbox.osc.ui.widget.JyPlayerPanels.audio(getActivity(), audioList,
                trackInfo.getAudioSelected(false),
                new com.github.tvbox.osc.ui.widget.JyPlayerPanels.AudioCb() {
                    @Override
                    public void pick(TrackInfoBean value) {
                        try {
                            for (TrackInfoBean audio : audioList) {
                                audio.selected = audio.trackId == value.trackId;
                            }
                            mediaPlayer.pause();
                            long progress = mediaPlayer.getCurrentPosition();//保存当前进度，ijk 切换轨道 会有快进几秒
                            if (mediaPlayer instanceof IjkmPlayer) {
                                ((IjkmPlayer) mediaPlayer).setTrack(value.trackId);
                            }
                            if (mediaPlayer instanceof EXOmPlayer) {
                                ((EXOmPlayer) mediaPlayer).selectExoTrack(value);
                            }
                            if (mediaPlayer instanceof AndroidMediaPlayer) {
                                ((AndroidMediaPlayer) mediaPlayer).setTrack(value.trackId);
                            }
                            new Handler().postDelayed(new Runnable() {
                                @Override
                                public void run() {
                                    mediaPlayer.seekTo(progress);
                                    mediaPlayer.start();
                                    mController.startProgress();
                                }
                            }, 800);
                        } catch (Exception e) {
                            LOG.e("切换音轨出错");
                        }
                    }
                });
        mController.jyShowPanel(holder[0]);
    }

    void openMyVideo() {
        Intent i = new Intent();
        i.addCategory(Intent.CATEGORY_DEFAULT);
        i.setAction(Intent.ACTION_VIEW);
        if (videoURL == null) return;
        i.setDataAndType(Uri.parse(videoURL), "video/*");
        startActivity(Intent.createChooser(i, "Open Video with ..."));
    }

    /** 聚映 0.1.79：小窗加载提示尺寸（44dp 环 + 15sp 加粗 + 底托） */
    private void jyApplyLoadingSize() {
        if (mPlayLoading == null || mPlayLoadTip == null) return;
        boolean landscape = getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        int ring = landscape ? 56 : 44;
        float tip = landscape ? 17f : 15f;
        int gap = landscape ? 18 : 14;
        float d = getResources().getDisplayMetrics().density;
        int ringPx = (int) (ring * d + 0.5f);
        android.view.ViewGroup.LayoutParams lp = mPlayLoading.getLayoutParams();
        if (lp != null) {
            lp.width = ringPx;
            lp.height = ringPx;
            mPlayLoading.setLayoutParams(lp);
        }
        mPlayLoadTip.setTextSize(tip);
        mPlayLoadTip.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        android.view.ViewGroup.LayoutParams tlp = mPlayLoadTip.getLayoutParams();
        int gapPx = (int) (gap * d + 0.5f);
        if (tlp instanceof android.widget.LinearLayout.LayoutParams) {
            ((android.widget.LinearLayout.LayoutParams) tlp).topMargin = gapPx;
            mPlayLoadTip.setLayoutParams(tlp);
        }
        if (mJyLoadBox != null) {
            int padH = (int) ((landscape ? 30 : 20) * d + 0.5f);
            int padV = (int) ((landscape ? 20 : 14) * d + 0.5f);
            mJyLoadBox.setPadding(padH, padV, padH, padV);
        }
    }

    private void jySyncLoadBox() {
        if (mJyLoadBox == null) return;
        boolean show = (mPlayLoading != null && mPlayLoading.getVisibility() == View.VISIBLE)
                || (mPlayLoadErr != null && mPlayLoadErr.getVisibility() == View.VISIBLE)
                || (mPlayLoadTip != null && mPlayLoadTip.getVisibility() == View.VISIBLE);
        mJyLoadBox.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    void setTip(String msg, boolean loading, boolean err) {
        if (!isAdded()) return;
        requireActivity().runOnUiThread(new Runnable() { //影魔
            @Override
            public void run() {
                mPlayLoadTip.setText(msg);
                mPlayLoadTip.setVisibility(View.VISIBLE);
                mPlayLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
                mPlayLoadErr.setVisibility(err ? View.VISIBLE : View.GONE);
                jySyncLoadBox();
            }
        });
    }

    void hideTip() {
        mPlayLoadTip.setVisibility(View.GONE);
        mPlayLoading.setVisibility(View.GONE);
        mPlayLoadErr.setVisibility(View.GONE);
        jySyncLoadBox();
    }

    void errorWithRetry(String err, boolean finish) {
        if (!autoRetry()) {
            if (!isAdded()) return;
            requireActivity().runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (finish) {
                        Toast.makeText(mContext, err, Toast.LENGTH_SHORT).show();
                    } else {
                        setTip(err, false, true);
                    }
                }
            });
        }
    }

    private boolean yxdm(String url, Map<String, String> headers) {
        if (url.startsWith("https://www.ziyuantt.com/") && url.endsWith(".mp4")) {
            int st = url.indexOf("&url=");
            if (st > 1) {
                String [] urls = url.substring(st + 5).split("\\|");
                if (urls.length < 2) return false;
                stopLoadWebView(false);
                videoSegmentationURL.clear();
                videoSegmentationURL.addAll(Arrays.asList(urls));
                HashMap<String, String> hm = new HashMap<>();
                if (headers != null && headers.keySet().size() > 0) {
                    for (String k : headers.keySet()) {
                        hm.put(k, " " + headers.get(k));
                    }
                }
                loadFoundVideoUrls.add(urls[0]);
                loadFoundVideoUrlsHeader.put(videoSegmentationURL.get(0), hm);
                startPlayUrl(videoSegmentationURL.get(0), hm);
                return true;
            }
        }
        return false;
    }

    void playUrl(String url, HashMap<String, String> headers) {
        if (!Hawk.get(HawkConfig.VIDEO_PURIFY, true)) {
            startPlayUrl(url, headers);
            return;
        }
        if (!url.contains("://127.0.0.1/") && !url.contains(".m3u8")) {
            startPlayUrl(url, headers);
            return;
        }
        OkGo.getInstance().cancelTag("m3u8-1");
        OkGo.getInstance().cancelTag("m3u8-2");
        //remove ads in m3u8
        HttpHeaders hheaders = new HttpHeaders();
        if (headers != null) {
            for (Map.Entry<String, String> s : headers.entrySet()) {
                hheaders.put(s.getKey(), s.getValue());
            }
        }


        OkGo.<String>get(url)
                .tag("m3u8-1")
                .headers(hheaders)
                .execute(new AbsCallback<String>() {
                    @Override
                    public void onSuccess(Response<String> response) {
                        String content = response.body();
                        if (!content.startsWith("#EXTM3U")) {
                            startPlayUrl(url, headers);
                            return;
                        }

                        String[] lines = null;
                        if (content.contains("\r\n"))
                            lines = content.split("\r\n", 10);
                        else
                            lines = content.split("\n", 10);
                        String forwardurl = "";
                        boolean dealedFirst = false;
                        for (String line : lines) {
                            if (!"".equals(line) && line.charAt(0) != '#') {
                                if (dealedFirst) {
                                    //跳转行后还有内容，说明不需要跳转
                                    forwardurl = "";
                                    break;
                                }
                                if (line.endsWith(".m3u8") || line.contains(".m3u8?")) {
                                    if (line.startsWith("http://") || line.startsWith("https://")) {
                                        forwardurl = line;
                                    } else if (line.charAt(0) == '/') {
                                        int ifirst = url.indexOf('/', 9);//skip https://, http://
                                        forwardurl = url.substring(0, ifirst) + line;
                                    } else {
                                        int ilast = url.lastIndexOf('/');
                                        forwardurl = url.substring(0, ilast + 1) + line;
                                    }
                                }
                                dealedFirst = true;
                            }
                        }
                        if ("".equals(forwardurl)) {
                            int ilast = url.lastIndexOf('/');

                            RemoteServer.m3u8Content = M3U8.purify(url.substring(0, ilast + 1), content);
                            if (RemoteServer.m3u8Content == null)
                                startPlayUrl(url, headers);
                            else {
                                startPlayUrl("http://127.0.0.1:" + RemoteServer.serverPort + "/m3u8", headers);
                                //Toast.makeText(getContext(), "已移除视频广告", Toast.LENGTH_SHORT).show();
                            }
                            return;
                        }
                        final String finalforwardurl = forwardurl;
                        OkGo.<String>get(forwardurl)
                                .tag("m3u8-2")
                                .headers(hheaders)
                                .execute(new AbsCallback<String>() {
                                    @Override
                                    public void onSuccess(Response<String> response) {
                                        String content = response.body();
                                        int ilast = finalforwardurl.lastIndexOf('/');
                                        RemoteServer.m3u8Content = M3U8.purify(finalforwardurl.substring(0, ilast + 1), content);

                                        if (RemoteServer.m3u8Content == null)
                                            startPlayUrl(finalforwardurl, headers);
                                        else {
                                            startPlayUrl("http://127.0.0.1:" + RemoteServer.serverPort + "/m3u8", headers);
                                            //Toast.makeText(getContext(), "已移除视频广告", Toast.LENGTH_SHORT).show();
                                        }
                                    }

                                    @Override
                                    public String convertResponse(okhttp3.Response response) throws Throwable {
                                        return response.body().string();
                                    }

                                    @Override
                                    public void onError(Response<String> response) {
                                        super.onError(response);
                                        startPlayUrl(url, headers);
                                    }
                                });
                    }

                    @Override
                    public String convertResponse(okhttp3.Response response) throws Throwable {
                        return response.body().string();
                    }

                    @Override
                    public void onError(Response<String> response) {
                        super.onError(response);
                        startPlayUrl(url, headers);
                    }
                });
    }

    void startPlayUrl(String url, HashMap<String, String> headers) {
        if (!isAdded()) return;
        jyLastHeaders = headers;
        jyNextPrefetchFor = -1;
        final String finalUrl = url;
        requireActivity().runOnUiThread(new Runnable() {
            @Override
            public void run() {
                stopParse();
                if (mVideoView != null) {
                    mVideoView.release();
                    if (finalUrl != null) {
                        String url = finalUrl;
                        videoURL = url;                        
                        try {
                            int playerType = mVodPlayerCfg.getInt("pl");
                            // takagen99: Check for External Player
                            extPlay = false;
                            if (playerType >= 10) {
                                VodInfo.VodSeries vs = mVodInfo.seriesMap.get(mVodInfo.playFlag).get(mVodInfo.playIndex);
                                String playTitle = mVodInfo.name + " : " + vs.name;
                                setTip("调用外部播放器" + PlayerHelper.getPlayerName(playerType) + "进行播放", true, false);
                                boolean callResult = false;
                                switch (playerType) {
                                    case 10: {
                                        extPlay = true;
                                        callResult = MXPlayer.run(requireActivity(), url, playTitle, playSubtitle, headers);
                                        break;
                                    }
                                    case 11: {
                                        extPlay = true;
                                        callResult = ReexPlayer.run(requireActivity(), url, playTitle, playSubtitle, headers);
                                        break;
                                    }
                                    case 12: {
                                        extPlay = true;
                                        callResult = Kodi.run(requireActivity(), url, playTitle, playSubtitle, headers);
                                        break;
                                    }
                                }
                                setTip("调用外部播放器" + PlayerHelper.getPlayerName(playerType) + (callResult ? "成功" : "失败"), callResult, !callResult);
                                return;
                            }
                        } catch (JSONException e) {
                            e.printStackTrace();
                        }
                        jyLogPlayStart(url);
                        hideTip();
                        if (url.startsWith("data:application/dash+xml;base64,")) {
                            PlayerHelper.updateCfg(mVideoView, mVodPlayerCfg, 2);
                            App.getInstance().setDashData(url.split("base64,")[1]);
                            url = ControlManager.get().getAddress(true) + "dash/proxy.mpd";
                        } else if (url.contains(".mpd") || url.contains("type=mpd")) {
                            PlayerHelper.updateCfg(mVideoView, mVodPlayerCfg, 2);
                        } else {
                            PlayerHelper.updateCfg(mVideoView, mVodPlayerCfg);
                        }
                        mVideoView.setProgressKey(progressKey);
                        if (headers != null) {
                            mVideoView.setUrl(url, headers);
                        } else {
                            mVideoView.setUrl(url);
                        }
                        mVideoView.start();
                        mController.resetSpeed();
                        jyStartHlsPrefetch(url, headers);
                    }
                }
            }
        });
    }

    private HashMap<String, String> jyLastHeaders;
    /**
     * 聚映 0.1.80l：缓存只接 Exo。m3u8 + 缓存开关开着时强制 Exo，
     * 避免历史记录里存的 pl=1（IJK）绕过 0.1.80d 的默认 Exo 迁移；失败仍会回退 IJK。
     * 同时打一条起播诊断，日志里直接能看出播放器、地址类型和缓存状态。
     */
    private void jyLogPlayStart(String url) {
        boolean hls = url != null && (url.contains("m3u8") || url.endsWith(".m3u"));
        int pl = 1;
        try {
            pl = mVodPlayerCfg.getInt("pl");
        } catch (Throwable ignored) {
        }
        if (hls && jyCacheSwitchOn() && pl != 2) {
            try {
                mVodPlayerCfg.put("pl", 2);
                if (mController != null) mController.setPlayerConfig(mVodPlayerCfg);
                com.github.tvbox.osc.util.JoyingLog.log("缓存", "强制 Exo 启用缓存 原播放器=" + pl);
                pl = 2;
            } catch (Throwable th) {
                com.github.tvbox.osc.util.JoyingLog.error("缓存", "强制 Exo 失败", th);
            }
        }
        String kind = hls ? "m3u8"
                : (url != null && url.contains(".mp4") ? "mp4" : "非m3u8");
        String name = pl == 2 ? "Exo" : (pl == 1 ? "IJK" : String.valueOf(pl));
        // 0.1.80o：缓存键改成「集命名空间 + 分片稳定尾段」，播放端和预取端必须同一个 ns
        String ns = hls && jyCacheSwitchOn() ? jyEpisodeNamespace(-1) : "";
        com.github.tvbox.osc.player.cache.JyCacheKeyFactory.setNamespace(ns);
        com.github.tvbox.osc.util.JoyingLog.log("缓存", "起播 播放器=" + name + " 类型=" + kind
                + " 缓存开关=" + (jyCacheSwitchOn() ? "开" : "关")
                + " 命名空间=" + (ns.isEmpty() ? "无" : ns)
                + " 上限=" + (com.github.tvbox.osc.player.cache.JyVideoCache.maxBytes() / 1024 / 1024) + "MB"
                + " 缓冲参数=" + xyz.doikki.videoplayer.exo.ExoMediaPlayer.jyBufferParams()
                + " 预取窗口=120s(前沿之后) 播存=播放器写前沿内/预取写前沿外");
    }


    /** 集命名空间：源 + 剧id + 线路 + 集号；同一集无论如何重开都得到同一个字符串 */
    private String jyEpisodeNamespace(int idxOverride) {
        try {
            if (mVodInfo == null || mVodInfo.seriesMap == null) return "";
            int idx = idxOverride >= 0 ? idxOverride : mVodInfo.getplayIndex();
            String src = mVodInfo.sourceKey == null ? "" : mVodInfo.sourceKey;
            String id = mVodInfo.id == null ? "" : mVodInfo.id;
            String flag = mVodInfo.playFlag == null ? "" : mVodInfo.playFlag;
            return "ep_" + src + "_" + id + "_" + flag + "_" + idx;
        } catch (Throwable th) {
            return "";
        }
    }

    /** 拖动诊断：从发现跳变到画面重新动起来花了多久，那一片在盘上还是要回源 */
    private volatile boolean jySeekProbing = false;
    private String jySeekProbeStartState = "未知";
    private long jySeekProbeStart = 0L;
    private long jySeekProbeTarget = -1L;
    private long jySeekLastPos = -1L;

    private final Runnable jySeekProbeTick = new Runnable() {
        @Override
        public void run() {
            if (!jySeekProbing) return;
            xyz.doikki.videoplayer.exo.ExoMediaPlayer ep = jyExoPlayer();
            if (ep == null) {
                jySeekProbing = false;
                return;
            }
            long pos = 0L;
            long ahead = 0L;
            boolean playing = false;
            try {
                pos = ep.getCurrentPosition();
                ahead = ep.jyBufferedAheadMs();
                playing = ep.isPlaying();
            } catch (Throwable ignored) {
            }
            long cost = System.currentTimeMillis() - jySeekProbeStart;
            long dataMs = ep.jySeekDataMs();
            boolean resumed = pos >= jySeekProbeTarget + 150L;
            if (resumed || cost > 8000L) {
                jySeekProbing = false;
                jySeekLastPos = pos;
                String endState = com.github.tvbox.osc.player.cache.JyHlsPrefetcher.cachedStateAt(jySeekProbeTarget);
                com.github.tvbox.osc.util.JoyingLog.log("缓存", "seek 目标=" + (jySeekProbeTarget / 1000) + "s"
                        + " 总耗时=" + cost + "ms"
                        + " 数据就绪=" + (dataMs < 0 ? "?" : dataMs + "ms")
                        + " 首帧到播=" + Math.max(0, cost - dataMs) + "ms"
                        + " 落点=" + jySeekProbeStartState + (endState.equals(jySeekProbeStartState) ? "" : "→" + endState)
                        + " 缓冲=" + ahead + "ms 在播=" + (playing ? "是" : "否")
                        + " 本次seek回源=" + com.github.tvbox.osc.player.cache.JyCacheStats.missesSinceSeek() + "次"
                        + (resumed ? "" : " 超时未恢复"));
                return;
            }
            if (mHandler != null) mHandler.postDelayed(this, 30L);
        }
    };

    private String jyFallenBackUrl;
    private int jyNextPrefetchFor = -1;
    private boolean jyNextWatchOn = false;

    /** Exo 播放失败：切 IJK 同地址重试一次；同一地址只回退一次，避免死循环 */
    private boolean jyTryFallbackToIjk(String errMsg) {
        try {
            if (videoURL == null || mVodPlayerCfg == null || mActivity == null) return false;
            if (mVodPlayerCfg.getInt("pl") != 2) return false;
            if (videoURL.equals(jyFallenBackUrl)) return false;
            jyFallenBackUrl = videoURL;
            com.github.tvbox.osc.util.JoyingLog.log("播放", "Exo 播放失败，回退 IJK 重试：" + errMsg);
            // 0.1.80m：Exo 播不了时别甩一个光秃秃的感叹号，明确告诉用户在换播放器
            setTip("正在切换播放器", true, false);
            mVodPlayerCfg.put("pl", 1);
            if (mController != null) mController.setPlayerConfig(mVodPlayerCfg);
            if (mVodInfo != null) mVodInfo.playerCfg = mVodPlayerCfg.toString();
            startPlayUrl(videoURL, jyLastHeaders);
            return true;
        } catch (Throwable th) {
            com.github.tvbox.osc.util.JoyingLog.error("播放", "回退 IJK 失败", th);
            return false;
        }
    }

    /**
     * 聚映 0.1.80c：起播 3 秒后启动 HLS 分片预取。
     * 延迟是为了不和起播抢带宽；只对 Exo + m3u8 生效，IJK 不参与。
     */
    private boolean jyCacheSwitchOn() {
        try {
            // 0.1.80-final：默认关闭。缓存链路仍有已知的 seek 抢 I/O 问题，
            // 默认不干扰播放；需要的人自己到「缓存与下载」里打开。
            return com.orhanobut.hawk.Hawk.get(
                    com.github.tvbox.osc.util.HawkConfig.JY_CACHE_ENABLED, false);
        } catch (Throwable th) {
            return false;
        }
    }

    private boolean jyNextPrefetchOn() {
        try {
            // 总开关关掉时，下一集预取强制关闭，设置页也从属变灰
            if (!jyCacheSwitchOn()) return false;
            return com.orhanobut.hawk.Hawk.get(
                    com.github.tvbox.osc.util.HawkConfig.JY_NEXT_PREFETCH, true);
        } catch (Throwable th) {
            return false;
        }
    }

    private void jyStartHlsPrefetch(final String url, final Map<String, String> headers) {
        if (url == null || !url.startsWith("http") || !url.contains("m3u8")) {
            // 0.1.80n：明确写清为什么没参与缓存，省得以后看日志猜
            com.github.tvbox.osc.util.JoyingLog.log("缓存", "未参与预取 原因=地址不是 m3u8 "
                    + (url == null ? "" : url.length() > 60 ? url.substring(0, 60) : url));
            return;
        }
        if (mHandler == null) return;
        jyStartPrefetchWhenReady(url, headers, 0);
    }

    /**
     * 0.1.80g：等到「真的开始播 + 位置已落到续播点」再预取。
     * 历史续播时 onPrepared 才 seek，过早启动会把起点当成 0，整集队列从片头排。
     */
    private void jyStartPrefetchWhenReady(final String url, final Map<String, String> headers, final int attempt) {
        if (mHandler == null) return;
        if (!jyCacheSwitchOn()) return;
        mHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!isAdded() || mVideoView == null) return;
                    final xyz.doikki.videoplayer.player.AbstractPlayer p = mVideoView.getMediaPlayer();
                    if (!(p instanceof xyz.doikki.videoplayer.exo.ExoMediaPlayer)) return;
                    long pos = 0;
                    boolean playing = false;
                    try {
                        pos = p.getCurrentPosition();
                        playing = p.isPlaying();
                    } catch (Throwable ignored) {
                    }
                    if ((!playing || pos <= 0) && attempt < 30) {
                        jyStartPrefetchWhenReady(url, headers, attempt + 1);
                        return;
                    }
                    com.github.tvbox.osc.util.JoyingLog.log("缓存", "起播位置就绪 " + pos + "ms 等待="
                            + (attempt * 500) + "ms");
                    jyStartPrefetchNow(url, headers, p);
                    jyScheduleNextWatch();
                } catch (Throwable th) {
                    com.github.tvbox.osc.util.JoyingLog.error("缓存", "启动预取失败", th);
                }
            }
        }, attempt == 0 ? 1000 : 500);
    }

    private xyz.doikki.videoplayer.exo.ExoMediaPlayer jyExoPlayer() {
        try {
            if (mVideoView == null) return null;
            xyz.doikki.videoplayer.player.AbstractPlayer p = mVideoView.getMediaPlayer();
            return p instanceof xyz.doikki.videoplayer.exo.ExoMediaPlayer
                    ? (xyz.doikki.videoplayer.exo.ExoMediaPlayer) p : null;
        } catch (Throwable th) {
            return null;
        }
    }

    // ExoPlayer 只允许在主线程访问；预取线程只能读这几个快照，绝不能在子线程碰播放器
    private volatile long jySnapPos = 0L;
    private volatile long jySnapAhead = -1L;
    private volatile boolean jySnapPlaying = false;
    private volatile boolean jySnapWantPlay = false;

    private final Runnable jySnapTick = new Runnable() {
        @Override
        public void run() {
            updateJySnapshot();
            if (mHandler != null) mHandler.postDelayed(this, 500L);
        }
    };

    /** 只在主线程调用 */
    private void updateJySnapshot() {
        xyz.doikki.videoplayer.exo.ExoMediaPlayer ep = jyExoPlayer();
        if (ep == null) {
            jySnapAhead = -1L;
            jySnapPlaying = false;
            jySnapWantPlay = false;
            return;
        }
        try {
            jySnapPos = ep.getCurrentPosition();
            jySnapAhead = ep.jyBufferedAheadMs();
            jySnapPlaying = ep.isPlaying();
            jySnapWantPlay = ep.jyPlayWhenReady();
        } catch (Throwable ignored) {
        }
        try {
            long pos = jySnapPos;
            boolean jump = jySeekLastPos > 0 && Math.abs(pos - jySeekLastPos) > 5_000L;
            if (jump) {
                // 连续拖动时以最后一次落点重新计时，量出来才是「一次 seek」的真实耗时
                jySeekProbing = true;
                jySeekProbeStart = System.currentTimeMillis();
                jySeekProbeTarget = pos;
                jySeekProbeStartState =
                        com.github.tvbox.osc.player.cache.JyHlsPrefetcher.cachedStateAt(pos);
                com.github.tvbox.osc.player.cache.JyCacheStats.markSeek();
                if (mHandler != null) {
                    mHandler.removeCallbacks(jySeekProbeTick);
                    mHandler.postDelayed(jySeekProbeTick, 30L);
                }
            }
            jySeekLastPos = pos;
        } catch (Throwable ignored) {
        }
    }

    private void startJySnapshot() {
        updateJySnapshot();
        if (mHandler != null) {
            mHandler.removeCallbacks(jySnapTick);
            mHandler.postDelayed(jySnapTick, 500L);
        }
    }

    private void jyStartPrefetchNow(final String url, final Map<String, String> headers,
                                    final xyz.doikki.videoplayer.player.AbstractPlayer p) {
        startJySnapshot();
        JyHlsPrefetcher.start(requireContext().getApplicationContext(), url, headers, new JyHlsPrefetcher.PositionProvider() {
            @Override
            public long positionMs() {
                return jySnapPos;
            }

            @Override
            public long bufferedAheadMs() {
                return jySnapAhead;
            }

            @Override
            public boolean playing() {
                return jySnapPlaying;
            }

            @Override
            public boolean playWhenReady() {
                return jySnapWantPlay;
            }
        });
    }


    /** 聚映 0.1.80d：每 15 秒观察一次，后半段触发下一集前 5 分钟预取 */
    private void jyScheduleNextWatch() {
        if (mHandler == null || jyNextWatchOn) return;
        jyNextWatchOn = true;
        mHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!isAdded() || mVideoView == null) {
                        jyNextWatchOn = false;
                        return;
                    }
                    jyMaybePrefetchNext();
                    if (mHandler != null) mHandler.postDelayed(this, 15_000L);
                } catch (Throwable th) {
                    jyNextWatchOn = false;
                }
            }
        }, 10_000L);
    }

    private void jyMaybePrefetchNext() {
        if (!jyCacheSwitchOn()) return;   // 缓存总开关关掉时，下一集前缀也不预取
        if (!jyNextPrefetchOn()) return;
        if (mVodInfo == null || mVodInfo.seriesMap == null) return;
        java.util.List<VodInfo.VodSeries> list = mVodInfo.seriesMap.get(mVodInfo.playFlag);
        if (list == null || list.isEmpty()) return;
        final int idx = mVodInfo.getplayIndex();
        if (idx + 1 >= list.size()) return;
        if (jyNextPrefetchFor == idx) return;
        xyz.doikki.videoplayer.player.AbstractPlayer p = mVideoView.getMediaPlayer();
        if (!(p instanceof xyz.doikki.videoplayer.exo.ExoMediaPlayer)) return;
        long pos;
        long dur;
        long ahead;
        try {
            pos = p.getCurrentPosition();
            dur = p.getDuration();
            ahead = ((xyz.doikki.videoplayer.exo.ExoMediaPlayer) p).jyBufferedAheadMs();
        } catch (Throwable th) {
            return;
        }
        if (dur <= 0 || pos <= 0) return;
        if (ahead < 20_000L) return;
        // 触发条件 B：进度 >40%，或剩余 <8 分钟
        boolean lateHalf = pos > dur * 4 / 10;
        boolean nearEnd = dur - pos < 8L * 60L * 1000L;
        if (!lateHalf && !nearEnd) return;

        jyNextPrefetchFor = idx;
        final String nextEpUrl = list.get(idx + 1).url;
        final String srcKey = sourceKey;
        final String playFlag = mVodInfo.playFlag;
        final int nextIndex = idx + 1;
        final xyz.doikki.videoplayer.exo.ExoMediaPlayer ep = (xyz.doikki.videoplayer.exo.ExoMediaPlayer) p;
        com.github.tvbox.osc.util.JoyingLog.log("缓存", "下一集前缀触发 第" + (nextIndex + 1) + "集 进度="
                + pos + "/" + dur + " 缓冲=" + ahead);
        final android.content.Context appCtx = requireContext().getApplicationContext();
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                JyNextEpResolver.Result r = JyNextEpResolver.resolve(srcKey, playFlag, nextEpUrl);
                if (r == null) return;
                JyHlsPrefetcher.startPrefix(appCtx, r.url, r.headers,
                        new JyHlsPrefetcher.PositionProvider() {
                            @Override
                            public long positionMs() {
                                return 0;
                            }

                            // 0.1.80o：这几个值一律读主线程快照，别在子线程碰播放器
                            @Override
                            public long bufferedAheadMs() {
                                return jySnapAhead;
                            }

                            @Override
                            public boolean playing() {
                                return jySnapPlaying;
                            }

                            @Override
                            public boolean playWhenReady() {
                                return jySnapWantPlay;
                            }
                        }, JyHlsPrefetcher.PREFIX_MS, jyEpisodeNamespace(nextIndex));
            }
        }, "jy-next-ep-resolve");
        t.setDaemon(true);
        t.start();
    }

    private void initSubtitleView() {
    	AbstractPlayer mediaPlayer = mVideoView.getMediaPlayer();
        TrackInfo trackInfo = null;
        if (mVideoView.getMediaPlayer() instanceof IjkmPlayer) {
            trackInfo = ((IjkmPlayer) (mVideoView.getMediaPlayer())).getTrackInfo();
            if (trackInfo != null && trackInfo.getSubtitle().size() > 0) {
                mController.mSubtitleView.hasInternal = true;
            }
            ((IjkmPlayer) (mVideoView.getMediaPlayer())).setOnTimedTextListener(new IMediaPlayer.OnTimedTextListener() {
                @Override
                public void onTimedText(IMediaPlayer mp, IjkTimedText text) {
                    if (mController.mSubtitleView.isInternal) {
                        Subtitle subtitle = new Subtitle();
                        subtitle.content = text.getText();
                        mController.mSubtitleView.onSubtitleChanged(subtitle);
                    }
                }
            });
        }

        if (mVideoView.getMediaPlayer() instanceof EXOmPlayer) {
            trackInfo = ((EXOmPlayer) (mVideoView.getMediaPlayer())).getTrackInfo();
            if (trackInfo != null && trackInfo.getSubtitle().size() > 0) {
                mController.mSubtitleView.hasInternal = true;
            }
            ((EXOmPlayer) (mVideoView.getMediaPlayer())).setOnTimedTextListener(new Player.Listener() {
                @Override
                public void onCues(@NonNull List<Cue> cues) {
                    if (cues.size() > 0) {
                        CharSequence ss = cues.get(0).text;
                        if (ss != null && mController.mSubtitleView.isInternal) {
                            Subtitle subtitle = new Subtitle();
                            subtitle.content = ss.toString();
                            mController.mSubtitleView.onSubtitleChanged(subtitle);
                        }
                    }else{
                        Subtitle subtitle = new Subtitle();
                        subtitle.content = "";
                        mController.mSubtitleView.onSubtitleChanged(subtitle);
                    }
                }
            });
        }

        mController.mSubtitleView.bindToMediaPlayer(mVideoView.getMediaPlayer());
        mController.mSubtitleView.setPlaySubtitleCacheKey(subtitleCacheKey);
        String subtitlePathCache = (String) CacheManager.getCache(MD5.string2MD5(subtitleCacheKey));
        if (subtitlePathCache != null && !subtitlePathCache.isEmpty()) {
            mController.mSubtitleView.setSubtitlePath(subtitlePathCache);
        } else {
            if (playSubtitle != null && playSubtitle.length() > 0) {
                mController.mSubtitleView.setSubtitlePath(playSubtitle);
            } else {
                if (mController.mSubtitleView.hasInternal) {
                    mController.mSubtitleView.isInternal = true;
                    if (mediaPlayer instanceof IjkmPlayer) {
                        if (trackInfo != null && trackInfo.getSubtitle()
                            .size() > 0) {
                            List < TrackInfoBean > subtitleTrackList = trackInfo.getSubtitle();
                            int selectedIndex = trackInfo.getSubtitleSelected(true);
                            boolean hasCh = false;
                            for (TrackInfoBean subtitleTrackInfoBean: subtitleTrackList) {
                                String lowerLang = subtitleTrackInfoBean.language.toLowerCase();
                                if (lowerLang.contains("zh") || lowerLang.contains("ch")) {
                                    hasCh = true;
                                    if (selectedIndex != subtitleTrackInfoBean.trackId) {
                                        ((IjkmPlayer)(mVideoView.getMediaPlayer()))
                                            .setTrack(subtitleTrackInfoBean.trackId);
                                        break;
                                    }
                                }
                            }
                            if (!hasCh)((IjkmPlayer)(mVideoView.getMediaPlayer()))
                                .setTrack(subtitleTrackList.get(0)
                                .trackId);
                        }
                    }
                }
            }
        }
    }

    private void initViewModel() {
        sourceViewModel = new ViewModelProvider(this).get(SourceViewModel.class);
        sourceViewModel.playResult.observeForever(mObserverPlayResult);
    }

    private final Observer<JSONObject> mObserverPlayResult= new Observer<JSONObject>() {
        @Override
        public void onChanged(JSONObject info) {
            if (info != null) {
                try {
                    progressKey = info.optString("proKey", null);
                    boolean parse = info.optString("parse", "1").equals("1");
                    boolean jx = info.optString("jx", "0").equals("1");
                    playSubtitle = info.optString("subt", /*"https://dash.akamaized.net/akamai/test/caption_test/ElephantsDream/ElephantsDream_en.vtt"*/"");
                    if (playSubtitle.isEmpty() && info.has("subs")) {
                        try {
                            JSONObject obj = info.getJSONArray("subs").optJSONObject(0);
                            String url = obj.optString("url", "");
                            if (!TextUtils.isEmpty(url) && !FileUtils.hasExtension(url)) {
                                String format = obj.optString("format", "");
                                String name = obj.optString("name", "字幕");
                                String ext = ".srt";
                                switch (format) {
                                    case "text/x-ssa":
                                        ext = ".ass";
                                        break;
                                    case "text/vtt":
                                        ext = ".vtt";
                                        break;
                                    case "application/x-subrip":
                                        ext = ".srt";
                                        break;
                                    case "text/lrc":
                                        ext = ".lrc";
                                        break;
                                }
                                String filename = name + (name.toLowerCase().endsWith(ext) ? "" : ext);
                                url += "#" + URLEncoder.encode(filename);
                            }
                            playSubtitle = url;
                        } catch (Throwable th) {}
                    }
                    subtitleCacheKey = info.optString("subtKey", null);
                    String playUrl = info.optString("playUrl", "");
                    String msg = info.optString("msg", "");
                    if (!msg.isEmpty()) {
                        Toast.makeText(mContext, msg, Toast.LENGTH_SHORT).show();
                    }
                    String flag = info.optString("flag");
                    String url = info.getString("url");
                    String danmaku = info.optString("danmaku");
                    HashMap<String, String> headers = null;
                    webUserAgent = null;
                    webHeaderMap = null;
                    if (info.has("header")) {
                        try {
                            JSONObject hds = new JSONObject(info.getString("header"));
                            Iterator<String> keys = hds.keys();
                            while (keys.hasNext()) {
                                String key = keys.next();
                                if (headers == null) {
                                    headers = new HashMap<>();
                                }
                                headers.put(key, hds.getString(key));
                                if (key.equalsIgnoreCase("user-agent")) {
                                    webUserAgent = hds.getString(key).trim();
                                } else if (key.equalsIgnoreCase("cookie")) {
                                    for (String split : hds.getString(key).split(";"))
                                        CookieManager.getInstance().setCookie(url, split.trim());
                                }
                            }
                            webHeaderMap = headers;
                        } catch (Throwable th) {

                        }
                    }
                    if (parse || jx) {
                        boolean userJxList = (playUrl.isEmpty() && ApiConfig.get().getVipParseFlags().contains(flag)) || jx;
                        initParse(flag, userJxList, playUrl, url);
                    } else {
                        mController.showParse(false);
                        playUrl(playUrl + url, headers);
                    }
                    checkDanmu(danmaku);
                } catch (Throwable th) {
                    errorWithRetry("获取播放信息错误", true);
                }
            } else {
                errorWithRetry("获取播放信息错误", true);
            }
        }        
    };

    private void checkDanmu(String danmu) {
        danmuText = danmu;
        jyDanmuCount = -1;
        mDanmuView.release();
        // 0.1.79：等 prepare 成功后再显示
        mDanmuView.setVisibility(View.GONE);
        if (TextUtils.isEmpty(danmuText)
                || !HawkUtils.getDanmuOpen()
                || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && mActivity.isInPictureInPictureMode())) return;
        if (!danmuText.isEmpty()) {
            mController.setHasDanmu(true);
            setDanmuViewSettings(true);
        }
    }

    public void setData(Bundle bundle) {
        mVodInfo = (VodInfo) bundle.getSerializable("VodInfo");
        sourceKey = bundle.getString("sourceKey");
        sourceBean = ApiConfig.get().getSource(sourceKey);
        initPlayerCfg();
        play(false);
    }

    private void initData() {
    }

    void initPlayerCfg() {
        try {
            mVodPlayerCfg = new JSONObject(mVodInfo.playerCfg);
        } catch (Throwable th) {
            mVodPlayerCfg = new JSONObject();
        }
        try {
            if (!mVodPlayerCfg.has("pl")) {
                // 聚映 0.1.80d：默认 Exo，失败自动回退 IJK
                int playType = Hawk.get(HawkConfig.PLAY_TYPE, 2);
                boolean configurationFile = HawkUtils.getVodPlayerPreferredConfigurationFile();
                int playerType = sourceBean.getPlayerType();
                if (configurationFile && playerType != -1) {
                    playType = playerType;
                }
                mVodPlayerCfg.put("pl", playType);
            } else {
//                boolean configurationFile = HawkUtils.getVodPlayerPreferredConfigurationFile();
//                if (!configurationFile) {
//                    int playType = Hawk.get(HawkConfig.PLAY_TYPE, 0);
//                    mVodPlayerCfg.put("pl", playType);
//                }
            }
            if (!mVodPlayerCfg.has("pr")) {
                mVodPlayerCfg.put("pr", Hawk.get(HawkConfig.PLAY_RENDER, 0));
            }
            if (!mVodPlayerCfg.has("ijk")) {
                mVodPlayerCfg.put("ijk", Hawk.get(HawkConfig.IJK_CODEC, ""));
            }
            if (!mVodPlayerCfg.has("sc")) {
                mVodPlayerCfg.put("sc", Hawk.get(HawkConfig.PLAY_SCALE, 0));
            }
            if (!mVodPlayerCfg.has("sp")) {
                mVodPlayerCfg.put("sp", 1.0f);
            }
            if (!mVodPlayerCfg.has("st")) {
                mVodPlayerCfg.put("st", 0);
            }
            if (!mVodPlayerCfg.has("et")) {
                mVodPlayerCfg.put("et", 0);
            }
        } catch (Throwable th) {

        }
        mController.setPlayerConfig(mVodPlayerCfg);
    }

    public boolean onBackPressed() {
        return mController.onBackPressed();
    }

    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event != null) {
            return mController.onKeyEvent(event);
        }
        return false;
    }

    // takagen99 : Picture-in-Picture support
    public boolean extPlay;
    
    @Override
    public void onPause() {
        super.onPause();
        if (mVideoView != null) {
            getVodController().mProgressTop.setAlpha(0);
            mVideoView.pause();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mVideoView != null) {
            getVodController().mProgressTop.setAlpha(1);
            mVideoView.resume();
        }
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        if (hidden) {
            if (mVideoView != null) {
                mVideoView.pause();
            }
        } else {
            if (mVideoView != null) {
                mVideoView.resume();
            }
        }
        super.onHiddenChanged(hidden);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        // 聚映 0.1.80c：退出播放页停掉预取线程
        JyHlsPrefetcher.cancelAll();
        jyNextWatchOn = false;
        if (mHandler != null) mHandler.removeCallbacksAndMessages(null);
        if(executorService!=null){
            executorService.shutdownNow();
            executorService = null;
        }
        //手动注销
        sourceViewModel.playResult.removeObserver(mObserverPlayResult);
        EventBus.getDefault().unregister(this);
        if (mVideoView != null) {
            mVideoView.release();
            mVideoView = null;
        }
        stopLoadWebView(true);
        stopParse();
        Thunder.stop(true); // 停止磁力下载
        Jianpian.finish();//停止p2p下载
        App.getInstance().setDashData(null);
    }
    
    public MyVideoView getPlayer() {
        return mVideoView;
    }

    private VodInfo mVodInfo;
    private JSONObject mVodPlayerCfg;
    private String sourceKey;
    private SourceBean sourceBean;

    public void playNext(boolean inProgress) {
        boolean hasNext = true;
        if (mVodInfo == null || mVodInfo.seriesMap.get(mVodInfo.playFlag) == null) {
            hasNext = false;
        } else {
            hasNext = mVodInfo.getplayIndex() + 1 < mVodInfo.seriesMap.get(mVodInfo.playFlag).size();
        }
        if (!hasNext) {
            if(mVodInfo.reverseSort){
                Toast.makeText(requireContext(), "已经是第一集了", Toast.LENGTH_SHORT).show();
            }else {
                Toast.makeText(requireContext(), "已经是最后一集了", Toast.LENGTH_SHORT).show();
            }
            // takagen99: To auto go back to Detail Page after last episode
            if (inProgress && ((DetailActivity) mActivity).fullWindows) {
                ((DetailActivity) mActivity).toggleFullPreview();
//                ((DetailActivity) mActivity).setScreenOff();
            }
            return;
        }
        mVodInfo.playIndex++;
        mVodInfo.playGroup += mVodInfo.playIndex / mVodInfo.playGroupCount;
        mVodInfo.playIndex = mVodInfo.playIndex %  mVodInfo.playGroupCount;
        play(false);
    }

    public void playPrevious() {
        boolean hasPre = true;
        if (mVodInfo == null || mVodInfo.seriesMap.get(mVodInfo.playFlag) == null) {
            hasPre = false;
        } else {
            hasPre = mVodInfo.getplayIndex() - 1 >= 0;
        }
        if (!hasPre) {
            if(mVodInfo.reverseSort){
                Toast.makeText(requireContext(), "已经是最后一集了", Toast.LENGTH_SHORT).show();
            }else {
                Toast.makeText(requireContext(), "已经是第一集了", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if(mVodInfo.playIndex == 0){
            mVodInfo.playGroup--;
            mVodInfo.playIndex = mVodInfo.playGroupCount - 1;
        }else{
            mVodInfo.playIndex--;
        }
        play(false);
    }

    private int autoRetryCount = 0;

    boolean autoRetry() {
        switchPlayer();
        if (loadFoundVideoUrls != null && loadFoundVideoUrls.size() > 0) {
            autoRetryFromLoadFoundVideoUrls();
            return true;
        }
        if (autoRetryCount < 1) {
            autoRetryCount++;
            play(false);
            return true;
        } else {
            autoRetryCount = 0;
            return false;
        }
    }

    void switchPlayer() {
        try {
            int playerType = mVodPlayerCfg.getInt("pl") == 1 ? 2 : 1;
            mVodPlayerCfg.put("pl", playerType);
            mController.setPlayerConfig(mVodPlayerCfg);
            mVodInfo.playerCfg = mVodPlayerCfg.toString();
            EventBus.getDefault().post(new RefreshEvent(RefreshEvent.TYPE_REFRESH, mVodPlayerCfg));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    void autoRetryFromLoadFoundVideoUrls() {
        String videoUrl = loadFoundVideoUrls.poll();
        HashMap<String, String> header = loadFoundVideoUrlsHeader.get(videoUrl);
        playUrl(videoUrl, header);
    }

    void initParseLoadFound() {
        loadFoundCount.set(0);
        loadFoundVideoUrls = new LinkedList<String>();
        loadFoundVideoUrlsHeader = new HashMap<String, HashMap<String, String>>();
    }
    public void setPlayTitle(boolean show)
    {
        if(show){
            String playTitleInfo= "";
            if(mVodInfo!=null){
                playTitleInfo = mVodInfo.name + " " + mVodInfo.seriesMap.get(mVodInfo.playFlag).get(mVodInfo.playIndex).name;
            }
            mController.setTitle(playTitleInfo);
        }else {
            mController.setTitle("");
        }
    }
    /** 聚映 0.1.71：刷新「下一集」按钮显隐（最后一集时隐藏） */
    public void refreshNextBtnVisible() {
        try {
            boolean hasNext = false;
            if (mVodInfo != null && mVodInfo.seriesMap.get(mVodInfo.playFlag) != null) {
                hasNext = mVodInfo.getplayIndex() + 1 < mVodInfo.seriesMap.get(mVodInfo.playFlag).size();
            }
            if (mController != null) mController.setNextVisible(hasNext);
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    /** 聚映 0.1.71：按当前横竖屏刷新控制条（竖屏不显示时间） */
    public void applyOrientationUi() {
        try {
            if (mController != null) {
                mController.setPortraitUi(getResources().getConfiguration().orientation
                        == android.content.res.Configuration.ORIENTATION_PORTRAIT);
            }
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    public void play(boolean reset) {
    	if (mVodInfo == null) return;
        // 聚映 0.1.80c：换集先停掉上一集的 HLS 预取，避免后台偷跑流量
        JyHlsPrefetcher.cancelAll();
        jyFallenBackUrl = null;
        refreshNextBtnVisible();
        applyOrientationUi();
        VodInfo.VodSeries vs = mVodInfo.seriesMap.get(mVodInfo.playFlag).get(mVodInfo.getplayIndex());
        EventBus.getDefault().post(new RefreshEvent(RefreshEvent.TYPE_REFRESH, mVodInfo.getplayIndex()));
        EventBus.getDefault().post(new RefreshEvent(RefreshEvent.TYPE_REFRESH_NOTIFY, mVodInfo.name + "&&" + vs.name));
        String playTitleInfo = mVodInfo.name + " : " + vs.name;
        setTip("正在获取播放信息", true, false);
        mController.setTitle(playTitleInfo);
        RemoteServer.vodName = mVodInfo.name;
        RemoteServer.artist = vs.name;

        stopParse();
        initParseLoadFound();
        if (mVideoView != null) mVideoView.release();
        subtitleCacheKey = mVodInfo.sourceKey + "-" + mVodInfo.id + "-" + mVodInfo.playFlag + "-" + mVodInfo.getplayIndex() + "-" + vs.name + "-subt";
        progressKey = mVodInfo.sourceKey + mVodInfo.id + mVodInfo.playFlag + mVodInfo.getplayIndex();
        //重新播放清除现有进度
        if (reset) {
            CacheManager.delete(MD5.string2MD5(progressKey), 0);
            CacheManager.delete(MD5.string2MD5(subtitleCacheKey), "");
        }
        if(Jianpian.isJpUrl(vs.url)){//荐片地址特殊判断
            String jp_url= vs.url;
            mController.showParse(false);
            if(vs.url.startsWith("tvbox-xg:")){
                playUrl(Jianpian.JPUrlDec(jp_url.substring(9)), null);
            }else {
                playUrl(Jianpian.JPUrlDec(jp_url), null);
            }
            return;
        }
        if (Thunder.play(vs.url, new Thunder.ThunderCallback() {
            @Override
            public void status(int code, String info) {
                if (code < 0) {
                    setTip(info, false, true);
                } else {
                    setTip(info, true, false);
                }
            }

            @Override
            public void list(Map<Integer, String> urlMap) {
            }

            @Override
            public void play(String url) {
                playUrl(url, null);
            }
        })) {
            mController.showParse(false);
            return;
        }
        sourceViewModel.getPlay(sourceKey, mVodInfo.playFlag, progressKey, vs.url, subtitleCacheKey);
    }

    private String playSubtitle;
    private String subtitleCacheKey;
    private String progressKey;
    private String parseFlag;
    private String webUrl;
    private String webUserAgent;
    private Map<String, String> webHeaderMap;

    private void initParse(String flag, boolean useParse, String playUrl, final String url) {
        parseFlag = flag;
        webUrl = url;
        ParseBean parseBean = null;
        mController.showParse(useParse);
        if (useParse) {
            parseBean = ApiConfig.get().getDefaultParse();
        } else {
            if (playUrl.startsWith("json:")) {
                parseBean = new ParseBean();
                parseBean.setType(1);
                parseBean.setUrl(playUrl.substring(5));
            } else if (playUrl.startsWith("parse:")) {
                String parseRedirect = playUrl.substring(6);
                for (ParseBean pb : ApiConfig.get().getParseBeanList()) {
                    if (pb.getName().equals(parseRedirect)) {
                        parseBean = pb;
                        break;
                    }
                }
            }
            if (parseBean == null) {
                parseBean = new ParseBean();
                parseBean.setType(0);
                parseBean.setUrl(playUrl);
            }
        }
        doParse(parseBean);
    }

    JSONObject jsonParse(String input, String json) throws JSONException {
        JSONObject jsonPlayData = new JSONObject(json);
        //小窗版解析方法改到这了  之前那个位置data解析无效
        String url;
        if (jsonPlayData.has("data")) {
            url = jsonPlayData.getJSONObject("data").getString("url");
        } else {
            url = jsonPlayData.getString("url");
        }
        if (url.startsWith("//")) {
            url = "http:" + url;
        }
        if (!url.startsWith("http")) {
            return null;
        }
        JSONObject headers = new JSONObject();
        String ua = jsonPlayData.optString("user-agent", "");
        if (ua.trim().length() > 0) {
            headers.put("User-Agent", " " + ua);
        }
        String referer = jsonPlayData.optString("referer", "");
        if (referer.trim().length() > 0) {
            headers.put("Referer", " " + referer);
        }
        JSONObject taskResult = new JSONObject();
        taskResult.put("header", headers);
        taskResult.put("url", url);
        return taskResult;
    }

    void stopParse() {
        mHandler.removeMessages(100);
        stopLoadWebView(false);
        OkGo.getInstance().cancelTag("json_jx");
        if (parseThreadPool != null) {
            try {
                parseThreadPool.shutdown();
                parseThreadPool = null;
            } catch (Throwable th) {
                th.printStackTrace();
            }
        }
    }

    ExecutorService parseThreadPool;

    private void doParse(ParseBean pb) {
        stopParse();
        initParseLoadFound();
        if (pb.getType() == 4) {
            parseMix(pb,true);
        }else if (pb.getType() == 0) {
            setTip("正在嗅探播放地址", true, false);
            mHandler.removeMessages(100);
            mHandler.sendEmptyMessageDelayed(100, 20 * 1000);
            if(pb.getExt()!=null){
                // 解析ext
                try {
                    HashMap<String, String> reqHeaders = new HashMap<>();
                    JSONObject jsonObject = new JSONObject(pb.getExt());
                    if (jsonObject.has("header")) {
                        JSONObject headerJson = jsonObject.optJSONObject("header");
                        Iterator<String> keys = headerJson.keys();
                        while (keys.hasNext()) {
                            String key = keys.next();
                            if (key.equalsIgnoreCase("user-agent")) {
                                webUserAgent = headerJson.getString(key).trim();
                            } else {
                                reqHeaders.put(key, headerJson.optString(key, ""));
                            }
                        }
                        if (reqHeaders.size() > 0) webHeaderMap = reqHeaders;
                    }
                } catch (Throwable e) {
                    e.printStackTrace();
                }
            }
            loadWebView(pb.getUrl() + webUrl);

        } else if (pb.getType() == 1) { // json 解析
            setTip("正在解析播放地址", true, false);
            // 解析ext
            HttpHeaders reqHeaders = new HttpHeaders();
            try {
                JSONObject jsonObject = new JSONObject(pb.getExt());
                if (jsonObject.has("header")) {
                    JSONObject headerJson = jsonObject.optJSONObject("header");
                    Iterator<String> keys = headerJson.keys();
                    while (keys.hasNext()) {
                        String key = keys.next();
                        reqHeaders.put(key, headerJson.optString(key, ""));
                    }
                }
            } catch (Throwable e) {
                e.printStackTrace();
            }
            OkGo.<String>get(pb.getUrl() + encodeUrl(webUrl))
                    .tag("json_jx")
                    .headers(reqHeaders)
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
                            try {
                                JSONObject rs = jsonParse(webUrl, json);
                                HashMap<String, String> headers = null;
                                if (rs.has("header")) {
                                    try {
                                        JSONObject hds = rs.getJSONObject("header");
                                        Iterator<String> keys = hds.keys();
                                        while (keys.hasNext()) {
                                            String key = keys.next();
                                            if (headers == null) {
                                                headers = new HashMap<>();
                                            }
                                            headers.put(key, hds.getString(key));
                                        }
                                    } catch (Throwable th) {

                                    }
                                }
                                playUrl(rs.getString("url"), headers);
                            } catch (Throwable e) {
                                e.printStackTrace();
                                errorWithRetry("解析错误", false);
//                                setTip("解析错误", false, true);
                            }
                        }

                        @Override
                        public void onError(Response<String> response) {
                            super.onError(response);
                            errorWithRetry("解析错误", false);
//                            setTip("解析错误", false, true);
                        }
                    });
        } else if (pb.getType() == 2) { // json 扩展
            setTip("正在解析播放地址", true, false);
            parseThreadPool = Executors.newSingleThreadExecutor();
            LinkedHashMap<String, String> jxs = new LinkedHashMap<>();
            for (ParseBean p : ApiConfig.get().getParseBeanList()) {
                if (p.getType() == 1) {
                    jxs.put(p.getName(), p.mixUrl());
                }
            }
            parseThreadPool.execute(new Runnable() {
                @Override
                public void run() {
                    JSONObject rs = ApiConfig.get().jsonExt(pb.getUrl(), jxs, webUrl);
                    if (rs == null || !rs.has("url") || rs.optString("url").isEmpty()) {
//                        errorWithRetry("解析错误", false);
                        setTip("解析错误", false, true);
                    } else {
                        HashMap<String, String> headers = null;
                        if (rs.has("header")) {
                            try {
                                JSONObject hds = rs.getJSONObject("header");
                                Iterator<String> keys = hds.keys();
                                while (keys.hasNext()) {
                                    String key = keys.next();
                                    if (headers == null) {
                                        headers = new HashMap<>();
                                    }
                                    headers.put(key, hds.getString(key));
                                }
                            } catch (Throwable th) {

                            }
                        }
                        if (rs.has("jxFrom")) {
                            if (!isAdded()) return;
                            requireActivity().runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    Toast.makeText(mContext, "解析来自:" + rs.optString("jxFrom"), Toast.LENGTH_SHORT).show();
                                }
                            });
                        }
                        boolean parseWV = rs.optInt("parse", 0) == 1;
                        if (parseWV) {
                            String wvUrl = DefaultConfig.checkReplaceProxy(rs.optString("url", ""));
                            loadUrl(wvUrl);
                        } else {
                            playUrl(rs.optString("url", ""), headers);
                        }
                    }
                }
            });
        } else if (pb.getType() == 3) { // json 聚合
             parseMix(pb,false);
        }
    }
    private void parseMix(ParseBean pb,boolean isSuper){
        setTip("正在解析播放地址", true, false);
        parseThreadPool = Executors.newSingleThreadExecutor();
        LinkedHashMap<String, HashMap<String, String>> jxs = new LinkedHashMap<>();
        LinkedHashMap<String, String> json_jxs = new LinkedHashMap<>();
        String extendName = "";
        for (ParseBean p : ApiConfig.get().getParseBeanList()) {
            HashMap<String, String> data = new HashMap<String, String>();
            data.put("url", p.getUrl());
            if (p.getUrl().equals(pb.getUrl())) {
                extendName = p.getName();
            }
            data.put("type", p.getType() + "");
            data.put("ext", p.getExt());
            jxs.put(p.getName(), data);

            if (p.getType() == 1) {
                json_jxs.put(p.getName(), p.mixUrl());
            }
        }
        String finalExtendName = extendName;
        parseThreadPool.execute(new Runnable() {
            @Override
            public void run() {
                if(isSuper){
                    //并发执行 嗅探和json
                    JSONObject rs = SuperParse.parse(jxs, parseFlag+"123", webUrl);
                    if (!rs.has("url") || rs.optString("url").isEmpty()) {
                        setTip("解析错误", false, true);
                    } else {
                        if (rs.has("parse") && rs.optInt("parse", 0) == 1) {
                            if (rs.has("ua")) {
                                webUserAgent = rs.optString("ua").trim();
                            }
                            setTip("超级解析中", true, false);

                            if(!isAdded())return;
                            requireActivity().runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    String mixParseUrl = DefaultConfig.checkReplaceProxy(rs.optString("url", ""));
                                    stopParse();
                                    mHandler.removeMessages(100);
                                    mHandler.sendEmptyMessageDelayed(100, 20 * 1000);
                                    loadWebView(mixParseUrl);
                                }
                            });
                            parseThreadPool.execute(new Runnable() {
                                @Override
                                public void run() {
                                    JSONObject res = SuperParse.doJsonJx(webUrl);
                                    rsJsonJX(res, true);
                                }
                            });
                        } else {
                            rsJsonJX(rs,false);
                        }
                    }
                }else {
                    JSONObject rs = ApiConfig.get().jsonExtMix(parseFlag + "111", pb.getUrl(), finalExtendName, jxs, webUrl);
                    if (rs == null || !rs.has("url") || rs.optString("url").isEmpty()) {
//                        errorWithRetry("解析错误", false);
                        setTip("解析错误", false, true);
                    } else {
                        if (rs.has("parse") && rs.optInt("parse", 0) == 1) {
                            if (rs.has("ua")) {
                                webUserAgent = rs.optString("ua").trim();
                            }
                            if(!isAdded())return;
                            requireActivity().runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    String mixParseUrl = DefaultConfig.checkReplaceProxy(rs.optString("url", ""));
                                    stopParse();
                                    setTip("正在嗅探播放地址", true, false);
                                    mHandler.removeMessages(100);
                                    mHandler.sendEmptyMessageDelayed(100, 20 * 1000);
                                    loadWebView(mixParseUrl);
                                }
                            });
                        } else {
                            rsJsonJX(rs,false);
                        }
                    }
                }
            }
        });
    }

    private void rsJsonJX(JSONObject rs,boolean isSuper){
        if(isSuper){
            if(rs==null || !rs.has("url"))return;
            stopLoadWebView(false);
        }
        HashMap<String, String> headers = null;
        if (rs.has("header")) {
            try {
                JSONObject hds = rs.getJSONObject("header");
                Iterator<String> keys = hds.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    if (headers == null) {
                        headers = new HashMap<>();
                    }
                    headers.put(key, hds.getString(key));
                }
            } catch (Throwable th) {
                th.printStackTrace();
            }
        }
        if (rs.has("jxFrom")) {
            if(!isAdded())return;
            requireActivity().runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    Toast.makeText(mContext, "解析来自:" + rs.optString("jxFrom"), Toast.LENGTH_SHORT).show();
                }
            });
        }
        playUrl(rs.optString("url", ""), headers);
    }


    private String encodeUrl(String url) {
        try {
            return URLEncoder.encode(url, "UTF-8");
        } catch (Exception e) {
            return url;
        }
    }

    // webview
    private XWalkView mXwalkWebView;
    private XWalkWebClient mX5WebClient;
    private WebView mSysWebView;
    private SysWebClient mSysWebClient;
    private final Map<String, Boolean> loadedUrls = new HashMap<>();
    private LinkedList<String> loadFoundVideoUrls = new LinkedList<>();
    private HashMap<String, HashMap<String, String>> loadFoundVideoUrlsHeader = new HashMap<>();
    private final AtomicInteger loadFoundCount = new AtomicInteger(0);

    void loadWebView(String url) {
        if (mSysWebView == null && mXwalkWebView == null) {
            boolean useSystemWebView = Hawk.get(HawkConfig.PARSE_WEBVIEW, true);
            if (!useSystemWebView) {
                XWalkUtils.tryUseXWalk(mContext, new XWalkUtils.XWalkState() {
                    @Override
                    public void success() {
                        initWebView(false);
                        loadUrl(url);
                    }

                    @Override
                    public void fail() {
                        Toast.makeText(mContext, "XWalkView不兼容，已替换为系统自带WebView", Toast.LENGTH_SHORT).show();
                        initWebView(true);
                        loadUrl(url);
                    }

                    @Override
                    public void ignore() {
                        Toast.makeText(mContext, "XWalkView运行组件未下载，已替换为系统自带WebView", Toast.LENGTH_SHORT).show();
                        initWebView(true);
                        loadUrl(url);
                    }
                });
            } else {
                initWebView(true);
                loadUrl(url);
            }
        } else {
            loadUrl(url);
        }
    }

    void initWebView(boolean useSystemWebView) {
        if (useSystemWebView) {
            mSysWebView = new MyWebView(mContext);
            configWebViewSys(mSysWebView);
        } else {
            mXwalkWebView = new MyXWalkView(mContext);
            configWebViewX5(mXwalkWebView);
        }
    }

    void loadUrl(String url) {
        if (!isAdded()) return;
        requireActivity().runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (mXwalkWebView != null) {
                    mXwalkWebView.stopLoading();
                    if (webUserAgent != null) {
                        mXwalkWebView.getSettings().setUserAgentString(webUserAgent);
                    }
                    //mXwalkWebView.clearCache(true);
                    if (webHeaderMap != null) {
                        mXwalkWebView.loadUrl(url, webHeaderMap);
                    } else {
                        mXwalkWebView.loadUrl(url);
                    }
                }
                if (mSysWebView != null) {
                    mSysWebView.stopLoading();
                    if (webUserAgent != null) {
                        mSysWebView.getSettings().setUserAgentString(webUserAgent);
                    }
                    //mSysWebView.clearCache(true);
                    if (webHeaderMap != null) {
                        mSysWebView.loadUrl(url, webHeaderMap);
                    } else {
                        mSysWebView.loadUrl(url);
                    }
                }
            }
        });
    }

    void stopLoadWebView(boolean destroy) {
        if (mActivity == null) return;
        if (!isAdded()) return;
        requireActivity().runOnUiThread(new Runnable() {
            @Override
            public void run() {

                if (mXwalkWebView != null) {
                    mXwalkWebView.stopLoading();
                    mXwalkWebView.loadUrl("about:blank");
                    if (destroy) {
//                        mXwalkWebView.clearCache(true);
                        mXwalkWebView.removeAllViews();
                        mXwalkWebView.onDestroy();
                        mXwalkWebView = null;
                    }
                }
                if (mSysWebView != null) {
                    mSysWebView.stopLoading();
                    mSysWebView.loadUrl("about:blank");
                    if (destroy) {
//                        mSysWebView.clearCache(true);
                        mSysWebView.removeAllViews();
                        mSysWebView.destroy();
                        mSysWebView = null;
                    }
                }
            }
        });
    }

    boolean checkVideoFormat(String url) {
        try {
            if (url.contains("url=http") || url.contains(".html")) {
                return false;
            }
            if (sourceBean.getType() == 3) {
                Spider sp = ApiConfig.get().getCSP(sourceBean);
                if (sp != null && sp.manualVideoCheck()) {
                    return sp.isVideoFormat(url);
                }
            }
            return VideoParseRuler.checkIsVideoForParse(webUrl, url);
        } catch (Exception e) {
            return false;
        }
    }

    class MyWebView extends WebView {
        public MyWebView(@NonNull Context context) {
            super(context);
        }

        @Override
        public void setOverScrollMode(int mode) {
            super.setOverScrollMode(mode);
            if (mContext instanceof Activity)
                AutoSize.autoConvertDensityOfCustomAdapt((Activity) mContext, PlayFragment.this);
        }

        @Override
        public boolean dispatchKeyEvent(KeyEvent event) {
            return false;
        }
    }

    class MyXWalkView extends XWalkView {
        public MyXWalkView(Context context) {
            super(context);
        }

        @Override
        public void setOverScrollMode(int mode) {
            super.setOverScrollMode(mode);
            if (mContext instanceof Activity)
                AutoSize.autoConvertDensityOfCustomAdapt((Activity) mContext, PlayFragment.this);
        }

        @Override
        public boolean dispatchKeyEvent(KeyEvent event) {
            return false;
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void configWebViewSys(WebView webView) {
        if (webView == null) {
            return;
        }
        ViewGroup.LayoutParams layoutParams = Hawk.get(HawkConfig.DEBUG_OPEN, false)
                ? new ViewGroup.LayoutParams(800, 400) :
                new ViewGroup.LayoutParams(1, 1);
        webView.setFocusable(false);
        webView.setFocusableInTouchMode(false);
        webView.clearFocus();
        webView.setOverScrollMode(View.OVER_SCROLL_ALWAYS);
        if (!isAdded()) return;
        requireActivity().addContentView(webView, layoutParams);
        /* 添加webView配置 */
        final WebSettings settings = webView.getSettings();
        settings.setNeedInitialFocus(false);
        settings.setAllowContentAccess(true);
        settings.setAllowFileAccess(true);
        settings.setAllowUniversalAccessFromFileURLs(true);
        settings.setAllowFileAccessFromFileURLs(true);
        settings.setDatabaseEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setJavaScriptEnabled(true);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1) {
            settings.setMediaPlaybackRequiresUserGesture(false);
        }
        settings.setBlockNetworkImage(!Hawk.get(HawkConfig.DEBUG_OPEN, false));
        settings.setUseWideViewPort(true);
        settings.setDomStorageEnabled(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setSupportMultipleWindows(false);
        settings.setLoadWithOverviewMode(true);
        settings.setBuiltInZoomControls(true);
        settings.setSupportZoom(false);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        }
//        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        /* 添加webView配置 */
        //设置编码
        settings.setDefaultTextEncodingName("utf-8");
        settings.setUserAgentString(webView.getSettings().getUserAgentString());
//         settings.setUserAgentString(ANDROID_UA);

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage consoleMessage) {
                return false;
            }

            @Override
            public boolean onJsAlert(WebView view, String url, String message, JsResult result) {
                return true;
            }

            @Override
            public boolean onJsConfirm(WebView view, String url, String message, JsResult result) {
                return true;
            }

            @Override
            public boolean onJsPrompt(WebView view, String url, String message, String defaultValue, JsPromptResult result) {
                return true;
            }
        });
        mSysWebClient = new SysWebClient();
        webView.setWebViewClient(mSysWebClient);
        webView.setBackgroundColor(Color.BLACK);
    }

    private class SysWebClient extends WebViewClient {

        @Override
        public void onReceivedSslError(WebView webView, SslErrorHandler sslErrorHandler, SslError sslError) {
            sslErrorHandler.proceed();
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            return false;
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, String url) {
            return false;
        }

        @Override
        public void onPageStarted(WebView view, String url, Bitmap favicon) {
            super.onPageStarted(view, url, favicon);
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            super.onPageFinished(view, url);
            LOG.i("echo-onPageFinished url:" + url);
            if(!url.equals("about:blank")){
                mController.evaluateScript(sourceBean,url,view,null);
            }
            mHandler.sendEmptyMessage(200);
        }

        WebResourceResponse checkIsVideo(String url, HashMap<String, String> headers) {
            if (url.endsWith("/favicon.ico")) {
                if (url.startsWith("http://127.0.0.1")) {
                    return new WebResourceResponse("image/x-icon", "UTF-8", null);
                }
                return null;
            }

            boolean isFilter = VideoParseRuler.isFilter(webUrl, url);
            if (isFilter) {
                LOG.i("shouldInterceptLoadRequest filter:" + url);
                return null;
            }

            boolean ad;
            if (!loadedUrls.containsKey(url)) {
                ad = AdBlocker.isAd(url);
                loadedUrls.put(url, ad);
            } else {
                ad = loadedUrls.get(url);
            }

            if (!ad) {
                if (yxdm(url, headers)) return null;
                if (checkVideoFormat(url)) {
                    loadFoundVideoUrls.add(url);
                    loadFoundVideoUrlsHeader.put(url, headers);
                    LOG.i("loadFoundVideoUrl:" + url);
                    if (loadFoundCount.incrementAndGet() == 1) {
                        url = loadFoundVideoUrls.poll();
                        mHandler.removeMessages(100);
                        String cookie = CookieManager.getInstance().getCookie(url);
                        if (!TextUtils.isEmpty(cookie))
                            headers.put("Cookie", " " + cookie);//携带cookie
                        playUrl(url, headers);
                        stopLoadWebView(false);
                        SuperParse.stopJsonJx();
                    }
                }
            }
            return ad || loadFoundCount.get() > 0 ?
                    AdBlocker.createEmptyResource() :
                    null;
        }

        @Nullable
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, String url) {
//            WebResourceResponse response = checkIsVideo(url, new HashMap<>());
            return null;
        }

        @Nullable
        @Override
        @TargetApi(Build.VERSION_CODES.LOLLIPOP)
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            String url = request.getUrl().toString();
            LOG.i("shouldInterceptRequest url:" + url);
            HashMap<String, String> webHeaders = new HashMap<>();
            Map<String, String> hds = request.getRequestHeaders();
            if (hds != null && hds.keySet().size() > 0) {
                for (String k : hds.keySet()) {
                    if (k.equalsIgnoreCase("user-agent")
                            || k.equalsIgnoreCase("referer")
                            || k.equalsIgnoreCase("origin")) {
                        webHeaders.put(k," " + hds.get(k));
                    }
                }
            }
            return checkIsVideo(url, webHeaders);
        }

        @Override
        public void onLoadResource(WebView webView, String url) {
            super.onLoadResource(webView, url);
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void configWebViewX5(XWalkView webView) {
        if (webView == null) {
            return;
        }
        ViewGroup.LayoutParams layoutParams = Hawk.get(HawkConfig.DEBUG_OPEN, false)
                ? new ViewGroup.LayoutParams(800, 400) :
                new ViewGroup.LayoutParams(1, 1);
        webView.setFocusable(false);
        webView.setFocusableInTouchMode(false);
        webView.clearFocus();
        webView.setOverScrollMode(View.OVER_SCROLL_ALWAYS);
        if (!isAdded()) return;
        requireActivity().addContentView(webView, layoutParams);
        /* 添加webView配置 */
        final XWalkSettings settings = webView.getSettings();
        settings.setAllowContentAccess(true);
        settings.setAllowFileAccess(true);
        settings.setAllowUniversalAccessFromFileURLs(true);
        settings.setAllowFileAccessFromFileURLs(true);
        settings.setDatabaseEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setJavaScriptEnabled(true);

        settings.setBlockNetworkImage(!Hawk.get(HawkConfig.DEBUG_OPEN, false));

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1) {
            settings.setMediaPlaybackRequiresUserGesture(false);
        }
        settings.setUseWideViewPort(true);
        settings.setDomStorageEnabled(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setSupportMultipleWindows(false);
        settings.setLoadWithOverviewMode(true);
        settings.setBuiltInZoomControls(true);
        settings.setSupportZoom(false);
//        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        // settings.setUserAgentString(ANDROID_UA);

        webView.setBackgroundColor(Color.BLACK);
        webView.setUIClient(new XWalkUIClient(webView) {
            @Override
            public boolean onConsoleMessage(XWalkView view, String message, int lineNumber, String sourceId, ConsoleMessageType messageType) {
                return false;
            }

            @Override
            public boolean onJsAlert(XWalkView view, String url, String message, XWalkJavascriptResult result) {
                return true;
            }

            @Override
            public boolean onJsConfirm(XWalkView view, String url, String message, XWalkJavascriptResult result) {
                return true;
            }

            @Override
            public boolean onJsPrompt(XWalkView view, String url, String message, String defaultValue, XWalkJavascriptResult result) {
                return true;
            }
        });
        mX5WebClient = new XWalkWebClient(webView);
        webView.setResourceClient(mX5WebClient);
    }

    private class XWalkWebClient extends XWalkResourceClient {
        public XWalkWebClient(XWalkView view) {
            super(view);
        }

        @Override
        public void onDocumentLoadedInFrame(XWalkView view, long frameId) {
            super.onDocumentLoadedInFrame(view, frameId);
        }

        @Override
        public void onLoadStarted(XWalkView view, String url) {
            super.onLoadStarted(view, url);
        }

        @Override
        public void onLoadFinished(XWalkView view, String url) {
            super.onLoadFinished(view, url);
            LOG.i("echo-onLoadFinished url:" + url);
            if(!url.equals("about:blank")){
                mController.evaluateScript(sourceBean,url,null,view);
            }
        }

        @Override
        public void onProgressChanged(XWalkView view, int progressInPercent) {
            super.onProgressChanged(view, progressInPercent);
        }

        @Override
        public XWalkWebResourceResponse shouldInterceptLoadRequest(XWalkView view, XWalkWebResourceRequest request) {
            String url = request.getUrl().toString();
            LOG.i("shouldInterceptLoadRequest url:" + url);
            // suppress favicon requests as we don't display them anywhere
            if (url.endsWith("/favicon.ico")) {
                if (url.startsWith("http://127.0.0.1")) {
                    return createXWalkWebResourceResponse("image/x-icon", "UTF-8", null);
                }
                return null;
            }

            boolean isFilter = VideoParseRuler.isFilter(webUrl, url);
            if (isFilter) {
                LOG.i("shouldInterceptLoadRequest filter:" + url);
                return null;
            }

            boolean ad;
            if (!loadedUrls.containsKey(url)) {
                ad = AdBlocker.isAd(url);
                loadedUrls.put(url, ad);
            } else {
                ad = loadedUrls.get(url);
            }
            if (!ad) {

                if (checkVideoFormat(url)) {
                    HashMap<String, String> webHeaders = new HashMap<>();
                    Map<String, String> hds = request.getRequestHeaders();
                    if (hds != null && hds.keySet().size() > 0) {
                        for (String k : hds.keySet()) {
                            if (k.equalsIgnoreCase("user-agent")
                                    || k.equalsIgnoreCase("referer")
                                    || k.equalsIgnoreCase("origin")) {
                                webHeaders.put(k, " " + hds.get(k));
                            }
                        }
                    }
                    loadFoundVideoUrls.add(url);
                    loadFoundVideoUrlsHeader.put(url, webHeaders);
                    LOG.i("loadFoundVideoUrl:" + url);
                    if (loadFoundCount.incrementAndGet() == 1) {
                        mHandler.removeMessages(100);
                        url = loadFoundVideoUrls.poll();
                        String cookie = CookieManager.getInstance().getCookie(url);
                        if (!TextUtils.isEmpty(cookie))
                            webHeaders.put("Cookie", " " + cookie);//携带cookie
                        playUrl(url, webHeaders);
                        stopLoadWebView(false);
                        SuperParse.stopJsonJx();
                    }
                }
            }
            return ad || loadFoundCount.get() > 0 ?
                    createXWalkWebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream("".getBytes())) :
                    null;
        }

        @Override
        public boolean shouldOverrideUrlLoading(XWalkView view, String s) {
            return false;
        }

        @Override
        public void onReceivedSslError(XWalkView view, ValueCallback<Boolean> callback, SslError error) {
            callback.onReceiveValue(true);
        }
    }
}
