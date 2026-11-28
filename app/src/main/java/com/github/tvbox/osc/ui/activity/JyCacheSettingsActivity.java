package com.github.tvbox.osc.ui.activity;

import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.github.tvbox.osc.R;
import com.github.tvbox.osc.base.BaseActivity;
import com.github.tvbox.osc.player.cache.JyVideoCache;
import com.github.tvbox.osc.util.HawkConfig;
import com.orhanobut.hawk.Hawk;

/**
 * 聚映：缓存与下载设置页（0.1.80k）
 * 预取并发 = 自动 / 4 / 6 / 8 / 12 / 16；缓存上限 = 2 / 4 / 8 GB
 */
public class JyCacheSettingsActivity extends BaseActivity {

    private static final int WORKER_AUTO = -1;
    private static final int[] WORKERS = {WORKER_AUTO, 4, 6, 8, 12, 16};
    private static final int[] LIMITS = {2, 4, 8};

    private Switch swEnabled, swNext, swPause, swWifi;
    private TextView tvWorkersHint, tvUsed, tvLimitHint, tvDownThreads, tvDownDir;
    private LinearLayout llWorkerChips, llLimitChips;
    private ProgressBar pbUsed;

    @Override
    protected int getLayoutResID() {
        return R.layout.activity_jy_cache_settings;
    }

    @Override
    protected void init() {
        findViewById(R.id.jyCacheBack).setOnClickListener(v -> finish());
        swEnabled = findViewById(R.id.swCacheEnabled);
        swNext = findViewById(R.id.swNextPrefetch);
        swPause = findViewById(R.id.swPauseFull);
        swWifi = findViewById(R.id.swWifiOnly);
        tvWorkersHint = findViewById(R.id.tvWorkersHint);
        tvUsed = findViewById(R.id.tvUsed);
        tvLimitHint = findViewById(R.id.tvLimitHint);
        tvDownThreads = findViewById(R.id.tvDownThreads);
        tvDownDir = findViewById(R.id.tvDownDir);
        llWorkerChips = findViewById(R.id.llWorkerChips);
        llLimitChips = findViewById(R.id.llLimitChips);
        pbUsed = findViewById(R.id.pbUsed);

        swEnabled.setChecked(Hawk.get(HawkConfig.JY_CACHE_ENABLED, false));
        swNext.setChecked(Hawk.get(HawkConfig.JY_NEXT_PREFETCH, true));
        swPause.setChecked(Hawk.get(HawkConfig.JY_PAUSE_FULL, true));
        swWifi.setChecked(Hawk.get(HawkConfig.JY_DL_WIFI_ONLY, true));
        tvDownThreads.setText(String.valueOf(Hawk.get(HawkConfig.JY_DL_THREADS, 2)));
        tvDownDir.setText("内部存储 / Download / 聚映");

        buildWorkerChips();
        buildLimitChips();
        refreshUsed();
        applyDependencyState(swEnabled.isChecked());

        findViewById(R.id.rowCacheEnabled).setOnClickListener(v -> {
            boolean on = !swEnabled.isChecked();
            swEnabled.setChecked(on);
            Hawk.put(HawkConfig.JY_CACHE_ENABLED, on);
            applyDependencyState(on);
        });
        applyDependencyState(swEnabled.isChecked());
        findViewById(R.id.rowNextPrefetch).setOnClickListener(v -> {
            boolean on = !swNext.isChecked();
            swNext.setChecked(on);
            Hawk.put(HawkConfig.JY_NEXT_PREFETCH, on);
        });
        findViewById(R.id.rowPauseFull).setOnClickListener(v -> {
            boolean on = !swPause.isChecked();
            swPause.setChecked(on);
            Hawk.put(HawkConfig.JY_PAUSE_FULL, on);
        });
        findViewById(R.id.rowWifiOnly).setOnClickListener(v -> {
            boolean on = !swWifi.isChecked();
            swWifi.setChecked(on);
            Hawk.put(HawkConfig.JY_DL_WIFI_ONLY, on);
        });
        findViewById(R.id.rowDownThreads).setOnClickListener(v -> {
            int cur = Hawk.get(HawkConfig.JY_DL_THREADS, 2);
            int next = cur >= 4 ? 1 : cur + 1;
            Hawk.put(HawkConfig.JY_DL_THREADS, next);
            tvDownThreads.setText(String.valueOf(next));
        });
        findViewById(R.id.rowClean).setOnClickListener(v -> {
            JyVideoCache.clear();
            refreshUsed();
            Toast.makeText(this, "播放缓存已清理", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.rowDownDir).setOnClickListener(v ->
                Toast.makeText(this, "保存目录暂固定在本机应用目录", Toast.LENGTH_SHORT).show());
    }

    /**
     * 0.1.80-final：边看边缓存是总开关，关掉时「下一集预取」「暂停时全速缓存」
     * 一起变灰、不可点，只显示为关；打开后恢复用户原来的选择（Hawk 里的值不动）。
     */
    private void applyDependencyState(boolean masterOn) {
        setRowEnabled(findViewById(R.id.rowNextPrefetch), swNext, masterOn);
        setRowEnabled(findViewById(R.id.rowPauseFull), swPause, masterOn);
        if (masterOn) {
            swNext.setChecked(Hawk.get(HawkConfig.JY_NEXT_PREFETCH, true));
            swPause.setChecked(Hawk.get(HawkConfig.JY_PAUSE_FULL, true));
        } else {
            swNext.setChecked(false);
            swPause.setChecked(false);
        }
    }

    private void setRowEnabled(View row, Switch sw, boolean enabled) {
        if (row != null) {
            row.setEnabled(enabled);
            row.setClickable(enabled);
            row.setAlpha(enabled ? 1f : 0.42f);
        }
        if (sw != null) sw.setEnabled(enabled);
    }

    private void buildWorkerChips() {
        llWorkerChips.removeAllViews();
        int cur = workersSetting();
        for (int v : WORKERS) {
            String label = v == WORKER_AUTO ? "自动" : String.valueOf(v);
            TextView chip = makeChip(label, v == cur);
            chip.setOnClickListener(x -> {
                Hawk.put(HawkConfig.JY_CACHE_WORKERS, v);
                buildWorkerChips();
                if (v == WORKER_AUTO) {
                    tvWorkersHint.setText("自动测速，最多 16 路");
                    Toast.makeText(this, "自动：按实测速度增减路数，下一集生效", Toast.LENGTH_SHORT).show();
                } else {
                    tvWorkersHint.setText("固定 " + v + " 路");
                    Toast.makeText(this, "固定 " + v + " 路，下一集生效", Toast.LENGTH_SHORT).show();
                }
            });
            llWorkerChips.addView(chip, chipParams());
        }
        tvWorkersHint.setText(cur == WORKER_AUTO ? "自动测速，最多 16 路" : "固定 " + cur + " 路");
    }

    private void buildLimitChips() {
        llLimitChips.removeAllViews();
        int cur = limitGb();
        for (int gb : LIMITS) {
            TextView chip = makeChip(gb + " GB", gb == cur);
            chip.setOnClickListener(x -> {
                boolean now = JyVideoCache.setLimitGb(gb);
                buildLimitChips();
                refreshUsed();
                Toast.makeText(this, now ? "上限已切到 " + gb + " GB"
                        : "上限 " + gb + " GB，下次启动生效", Toast.LENGTH_SHORT).show();
            });
            llLimitChips.addView(chip, chipParams());
        }
    }

    private TextView makeChip(String text, boolean on) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(10);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(10), 0, dp(10), 0);
        tv.setBackgroundResource(on ? R.drawable.jy_chip_on : R.drawable.jy_chip_off);
        tv.setTextColor(on ? getResources().getColor(R.color.jy_brand) : getResources().getColor(R.color.jy_text_sub));
        tv.setClickable(true);
        tv.setFocusable(true);
        return tv;
    }

    private LinearLayout.LayoutParams chipParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(28));
        lp.rightMargin = dp(6);
        return lp;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void refreshUsed() {
        long used = JyVideoCache.usedBytes();
        long max = JyVideoCache.maxBytes();
        tvUsed.setText((used / 1024 / 1024) + " MB / " + (max / 1024 / 1024 / 1024) + " GB");
        int effGb = (int) (max / 1024 / 1024 / 1024);
        int wantGb = limitGb();
        if (wantGb != effGb) {
            tvLimitHint.setText("已生效 " + effGb + " GB，LRU 自动淘汰最旧；已选 "
                    + wantGb + " GB，重启后生效");
        } else {
            tvLimitHint.setText("上限 " + effGb + " GB，LRU 自动淘汰最旧");
        }
        int p = max <= 0 ? 0 : (int) (used * 1000 / max);
        pbUsed.setProgress(Math.min(1000, Math.max(0, p)));
    }

    private int workersSetting() {
        int n = Hawk.get(HawkConfig.JY_CACHE_WORKERS, WORKER_AUTO);
        if (n == WORKER_AUTO) return WORKER_AUTO;
        if (n < 1 || n > 16) return WORKER_AUTO;
        return n;
    }

    private int limitGb() {
        int gb = Hawk.get(HawkConfig.JY_CACHE_LIMIT_GB, 4);
        return gb == 2 || gb == 8 ? gb : 4;
    }
}
