package com.github.tvbox.osc.ui.activity;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.github.tvbox.osc.R;
import com.github.tvbox.osc.base.BaseActivity;
import com.github.tvbox.osc.bean.SubSource;
import com.github.tvbox.osc.ui.dialog.JyConfirmDialog;
import com.github.tvbox.osc.ui.dialog.SubSourceDialog;
import com.github.tvbox.osc.util.SubSourceStore;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.Locale;

/**
 * 聚映：配置地址 —— 多订阅源管理（只有一条启用，点一下即切换）
 */
public class SubSourceActivity extends BaseActivity {

    private LinearLayout llActive, llOthers;
    private TextView tvActiveTitle, tvOtherTitle;

    @Override
    protected int getLayoutResID() {
        return R.layout.activity_sub_source;
    }

    @Override
    protected void init() {
        llActive = findViewById(R.id.llActive);
        llOthers = findViewById(R.id.llOthers);
        tvActiveTitle = findViewById(R.id.tvActiveTitle);
        tvOtherTitle = findViewById(R.id.tvOtherTitle);
        findViewById(R.id.llSubBack).setOnClickListener(v -> finish());
        findViewById(R.id.tvSubAdd).setOnClickListener(v -> openEditor(null));
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void refresh() {
        if (llActive == null) return;
        ArrayList<SubSource> list = SubSourceStore.load();
        String current = SubSourceStore.currentApi();
        SubSource active = null;
        ArrayList<SubSource> others = new ArrayList<>();
        for (SubSource ss : list) {
            if (ss.api != null && ss.api.equals(current)) active = ss;
            else others.add(ss);
        }
        Collections.sort(others, new Comparator<SubSource>() {
            @Override
            public int compare(SubSource a, SubSource b) {
                return Long.compare(b.last, a.last);
            }
        });

        llActive.removeAllViews();
        llOthers.removeAllViews();
        tvActiveTitle.setVisibility(active == null ? View.GONE : View.VISIBLE);

        if (active != null) {
            llActive.addView(buildRow(active, true, list));
        }
        for (SubSource ss : others) {
            llOthers.addView(buildRow(ss, false, list));
        }
        tvOtherTitle.setVisibility(others.isEmpty() ? View.GONE : View.VISIBLE);
        findViewById(R.id.tvEmpty).setVisibility(others.isEmpty() && active != null ? View.VISIBLE : View.GONE);
        if (active == null && others.isEmpty()) {
            findViewById(R.id.tvEmpty).setVisibility(View.VISIBLE);
        }
    }

    private String subLine(SubSource ss) {
        String url = ss.api == null ? "" : ss.api;
        String time = ss.last > 0L ? new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(new Date(ss.last)) : "";
        if (time.isEmpty()) return url;
        return url + " · " + time + " 使用";
    }

    private View buildRow(final SubSource ss, final boolean isActive, final ArrayList<SubSource> list) {
        View root = LayoutInflater.from(this).inflate(R.layout.item_sub_source, null, false);
        android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        root.setLayoutParams(lp);
        ImageView radio = root.findViewById(R.id.ivRadio);
        TextView tvName = root.findViewById(R.id.tvSubName);
        TextView tvUrl = root.findViewById(R.id.tvSubUrl);
        TextView tvBadge = root.findViewById(R.id.tvSubBadge);
        ImageView btnEdit = root.findViewById(R.id.btnSubEdit);
        ImageView btnTrash = root.findViewById(R.id.btnSubTrash);
        View llInfo = root.findViewById(R.id.llSubInfo);

        radio.setBackgroundResource(isActive ? R.drawable.jy_radio_on : R.drawable.jy_radio_off);
        tvBadge.setVisibility(isActive ? View.VISIBLE : View.GONE);
        tvName.setText(ss.displayName());
        tvUrl.setText(subLine(ss));
        btnTrash.setVisibility(isActive ? View.GONE : View.VISIBLE);
        if (isActive) {
            tvName.setTextColor(getResources().getColor(R.color.jy_text));
        }

        llInfo.setOnClickListener(v -> activate(ss, isActive, list));
        radio.setOnClickListener(v -> activate(ss, isActive, list));
        btnEdit.setOnClickListener(v -> openEditor(ss));
        btnTrash.setOnClickListener(v -> confirmDelete(ss, list));
        return root;
    }

    private void activate(SubSource ss, boolean isActive, ArrayList<SubSource> list) {
        if (isActive) return;
        if (TextUtils.isEmpty(ss.api)) return;
        SubSourceStore.activate(ss);
        SubSourceStore.touch(list, ss);
        Toast.makeText(this, "已切换到「" + ss.displayName() + "」，正在重新加载", Toast.LENGTH_SHORT).show();
        try {
            com.github.tvbox.osc.util.JoyingLog.log("切源", "切换订阅源 " + ss.displayName() + " -> " + ss.api);
        } catch (Throwable ignored) {
        }
        try {
            HomeActivity.reloadAfterSourceChanged(getApplicationContext());
        } catch (Throwable th) {
            th.printStackTrace();
        }
        finish();
    }

    private void openEditor(final SubSource target) {
        final String oldApi = target == null ? null : target.api;
        SubSourceDialog dialog = new SubSourceDialog(this, target, (source, isNew) -> {
            ArrayList<SubSource> list = SubSourceStore.load();
            if (isNew) {
                // 同地址已存在则不重复添加
                for (SubSource ss : list) {
                    if (ss.api != null && ss.api.equals(source.api)) {
                        Toast.makeText(this, "这个地址已经在列表里了", Toast.LENGTH_SHORT).show();
                        return;
                    }
                }
                list.add(source);
                SubSourceStore.save(list);
                Toast.makeText(this, "已保存，点一下即可启用", Toast.LENGTH_SHORT).show();
            } else {
                for (SubSource ss : list) {
                    if (oldApi != null && oldApi.equals(ss.api)) {
                        ss.name = source.name;
                        ss.api = source.api;
                        ss.live = source.live;
                        ss.epg = source.epg;
                        ss.proxy = source.proxy;
                        break;
                    }
                }
                SubSourceStore.save(list);
                // 改的是当前启用那条，Hawk 里的地址一并同步
                if (oldApi != null && oldApi.equals(SubSourceStore.currentApi())) {
                    SubSourceStore.activate(source);
                }
                Toast.makeText(this, "已保存", Toast.LENGTH_SHORT).show();
            }
            refresh();
        });
        dialog.show();
    }

    private void confirmDelete(final SubSource ss, final ArrayList<SubSource> list) {
        new JyConfirmDialog(this, "删除订阅源", "「" + ss.displayName() + "」\n删除后可以重新添加，历史记录不受影响。", "删除", () -> {
            list.remove(ss);
            SubSourceStore.save(list);
            refresh();
        }).show();
    }
}
