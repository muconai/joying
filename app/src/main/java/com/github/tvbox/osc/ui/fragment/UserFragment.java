package com.github.tvbox.osc.ui.fragment;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.github.tvbox.osc.R;
import com.github.tvbox.osc.api.ApiConfig;
import com.github.tvbox.osc.base.BaseLazyFragment;
import com.github.tvbox.osc.cache.RoomDataManger;
import com.github.tvbox.osc.ui.activity.CollectActivity;
import com.github.tvbox.osc.ui.activity.HistoryActivity;
import com.github.tvbox.osc.ui.activity.LivePlayActivity;
import com.github.tvbox.osc.ui.activity.PushActivity;
import com.github.tvbox.osc.ui.activity.SettingActivity;
import com.github.tvbox.osc.util.AvatarUtil;
import com.github.tvbox.osc.util.FastClickCheckUtil;

import com.orhanobut.hawk.Hawk;

/**
 * 聚映：我的页（本地用户，无登录入口，头像可自定义）
 */
public class UserFragment extends BaseLazyFragment implements View.OnClickListener {

    // 保留字段：HomeActivity 仍会引用（本版首页不再展示热播列表，值为 null）
    public static com.github.tvbox.osc.ui.adapter.HomeHotVodAdapter homeHotVodAdapter = null;
    public static com.owen.tvrecyclerview.widget.TvRecyclerView tvHotListForGrid = null;
    public static com.owen.tvrecyclerview.widget.TvRecyclerView tvHotListForLine = null;

    private static final int REQ_PICK_AVATAR = 1024;

    private ImageView ivUserAvatar;
    private android.widget.FrameLayout llUserAvatar;
    private LinearLayout llFav, llHis, llSrc, llSettings, llLive, llPush, llAbout, llClearCache, llCacheSettings;
    private TextView tvFavCount, tvHisCount, tvSrcCount, tvVersion, tvUserNick, tvUserSub;

    public static UserFragment newInstance() {
        return new UserFragment();
    }

    public static UserFragment newInstance(java.util.List<com.github.tvbox.osc.bean.Movie.Video> recVod) {
        return new UserFragment();
    }

    @Override
    protected int getLayoutResID() {
        return R.layout.fragment_user_jy;
    }

    @Override
    protected void init() {
        android.view.View jyMeBack = findViewById(R.id.jyMeBack);
        if (jyMeBack != null) {
            jyMeBack.setOnClickListener(v -> {
                if (getActivity() instanceof com.github.tvbox.osc.ui.activity.HomeActivity) {
                    ((com.github.tvbox.osc.ui.activity.HomeActivity) getActivity()).backToHome();
                }
            });
        }
        ivUserAvatar = findViewById(R.id.ivUserAvatar);
        llUserAvatar = findViewById(R.id.llUserAvatar);
        llFav = findViewById(R.id.llFav);
        llHis = findViewById(R.id.llHis);
        llSrc = findViewById(R.id.llSrc);
        llSettings = findViewById(R.id.llSettings);
        llLive = findViewById(R.id.llLive);
        android.view.View llRunLog = findViewById(R.id.llRunLog);
        if (llRunLog != null) llRunLog.setOnClickListener(this);
        llPush = findViewById(R.id.llPush);
        llAbout = findViewById(R.id.llAbout);
        llClearCache = findViewById(R.id.llClearCache);
        llCacheSettings = findViewById(R.id.llCacheSettings);
        if (llCacheSettings != null) llCacheSettings.setOnClickListener(this);
        tvFavCount = findViewById(R.id.tvFavCount);
        tvHisCount = findViewById(R.id.tvHisCount);
        tvSrcCount = findViewById(R.id.tvSrcCount);
        tvVersion = findViewById(R.id.tvVersion);
        tvUserNick = findViewById(R.id.tvUserNick);
        tvUserSub = findViewById(R.id.tvUserSub);

        llUserAvatar.setOnClickListener(this);
        llFav.setOnClickListener(this);
        llHis.setOnClickListener(this);
        llSrc.setOnClickListener(this);
        if (llSettings != null) llSettings.setOnClickListener(this);
        llLive.setOnClickListener(this);
        llPush.setOnClickListener(this);
        llAbout.setOnClickListener(this);
        if (llClearCache != null) llClearCache.setOnClickListener(this);

        try {
            tvVersion.setText(getActivity().getPackageManager()
                    .getPackageInfo(getActivity().getPackageName(), 0).versionName);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onFragmentResume() {
        super.onFragmentResume();
        refreshProfile();
        refreshAvatar();
        refreshCount();
    }

    private void refreshProfile() {
        if (tvUserNick == null) return;
        // 聚映 0.1.30：昵称已设置就不再显示下面的提示，只在没设置时给出「换头像/仅存本机」说明
        String nick = Hawk.get(com.github.tvbox.osc.util.HawkConfig.USER_NICK, "");
        boolean hasNick = nick != null && nick.trim().length() > 0;
        if (hasNick) {
            tvUserNick.setText(nick.trim());
            tvUserNick.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 20);
            tvUserNick.setTextColor(0xFF2E2119);
            tvUserNick.setTypeface(null, android.graphics.Typeface.BOLD);
        } else {
            tvUserNick.setText("本地用户");
            tvUserNick.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 17);
            tvUserNick.setTextColor(0xFFB9A897);
            tvUserNick.setTypeface(null, android.graphics.Typeface.BOLD);
        }
        if (tvUserSub != null) {
            tvUserSub.setVisibility(hasNick ? android.view.View.GONE : android.view.View.VISIBLE);
        }
    }

    private void refreshAvatar() {
        if (ivUserAvatar == null || getContext() == null) return;
        Bitmap bm = AvatarUtil.loadCircle(getContext(), 240);
        if (bm != null) ivUserAvatar.setImageBitmap(bm);
        else ivUserAvatar.setImageResource(R.drawable.jy_avatar_default);
    }

    private void refreshCount() {
        try {
            tvFavCount.setText(String.valueOf(RoomDataManger.getAllVodCollect().size()));
        } catch (Throwable th) {
            tvFavCount.setText("0");
        }
        try {
            tvHisCount.setText(String.valueOf(RoomDataManger.getAllVodRecord(1000).size()));
        } catch (Throwable th) {
            tvHisCount.setText("0");
        }
        try {
            tvSrcCount.setText(String.valueOf(ApiConfig.get().getSourceBeanList().size()));
        } catch (Throwable th) {
            tvSrcCount.setText("0");
        }
    }

    private void pickAvatar() {
        try {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("image/*");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(Intent.createChooser(intent, "选择头像"), REQ_PICK_AVATAR);
        } catch (Throwable th) {
            Toast.makeText(mContext, "无法打开相册", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_AVATAR && resultCode == Activity.RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri == null) return;
            if (AvatarUtil.save(mContext, uri)) {
                Toast.makeText(mContext, "头像已更新", Toast.LENGTH_SHORT).show();
                refreshAvatar();
                // 通知首页同步头像
                try {
                    android.content.Intent it = new android.content.Intent("com.joying.AVATAR_CHANGED");
                    it.setPackage(mContext.getPackageName());
                    mContext.sendBroadcast(it);
                } catch (Throwable ignored) {
                }
            } else {
                Toast.makeText(mContext, "头像保存失败", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void openHistoryFav(int tab) {
        try {
            android.content.Intent it = new android.content.Intent(getActivity(),
                    com.github.tvbox.osc.ui.activity.HistoryFavActivity.class);
            it.putExtra("tab", tab);
            startActivity(it);
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    @Override
    public void onClick(View v) {
        FastClickCheckUtil.check(v);
        int id = v.getId();
        if (id == R.id.llUserAvatar) {
            jumpActivity(com.github.tvbox.osc.ui.activity.EditProfileActivity.class);
        } else if (id == R.id.llFav) {
            openHistoryFav(com.github.tvbox.osc.ui.activity.HistoryFavActivity.TAB_FAV);
        } else if (id == R.id.llHis) {
            openHistoryFav(com.github.tvbox.osc.ui.activity.HistoryFavActivity.TAB_HISTORY);
        } else if (id == R.id.llSettings) {
            jumpActivity(SettingActivity.class);
        } else if (id == R.id.llRunLog) {
            jumpActivity(com.github.tvbox.osc.ui.activity.JoyingLogActivity.class);
        } else if (id == R.id.llLive) {
            jumpActivity(LivePlayActivity.class);
        } else if (id == R.id.llPush) {
            jumpActivity(PushActivity.class);
        } else if (id == R.id.llSrc) {
            jumpActivity(SettingActivity.class);
        } else if (id == R.id.llCacheSettings) {
            jumpActivity(com.github.tvbox.osc.ui.activity.JyCacheSettingsActivity.class);
        } else if (id == R.id.llClearCache) {
            com.github.tvbox.osc.util.JoyingCache.clearSourceCache(mContext);
            Toast.makeText(mContext, "缓存已清理，正在重新加载", Toast.LENGTH_SHORT).show();
            com.github.tvbox.osc.ui.activity.HomeActivity.reHome(mContext);
        } else if (id == R.id.llAbout) {
            Toast.makeText(mContext, "聚映 joying · 本地影视", Toast.LENGTH_SHORT).show();
        }
    }
}
