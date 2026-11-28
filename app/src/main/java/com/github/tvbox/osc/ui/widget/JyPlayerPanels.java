package com.github.tvbox.osc.ui.widget;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.github.tvbox.osc.event.RefreshEvent;
import com.github.tvbox.osc.player.TrackInfoBean;
import com.github.tvbox.osc.util.HawkUtils;
import com.github.tvbox.osc.util.SubtitleHelper;

import master.flame.danmaku.ui.widget.DanmakuView;

import org.greenrobot.eventbus.EventBus;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 聚映 0.1.79q：右侧抽屉里的控件库 + 弹幕 / 字幕 / 音轨三个面板。
 *
 * 视觉规范（照参考图实测）：
 * 卡片 42dp 高、8dp 间距、10dp 圆角，未选中 #28282A；
 * 选中 = 近白底 #FFF8F2 + 3dp 橙条 + 橙字加粗 + 橙「在播/当前」胶囊；
 * 分段胶囊 28dp（未选中 #2A2A2C）；步进 34dp；说明 9.5sp 灰。
 */
public class JyPlayerPanels {

    public static final int C_ORANGE = 0xFFFF5A2C;
    public static final int C_WHITE = 0xFFFFFFFF;
    public static final int C_CARD = 0xFF28282A;
    public static final int C_CARD_ON = 0xFFFFF8F2;
    public static final int C_TXT_ON = 0xFF1B1613;
    public static final int C_TEXT = 0xFFEDE9E4;
    public static final int C_TEXT_2 = 0xFF9E9893;
    public static final int C_LABEL = 0xFFDDD8D3;
    public static final int C_DIM = 0xFF7F7A75;
    public static final int C_TRACK = 0xFF2A2A2C;
    public static final int C_TRACK_ON = 0xFF3A3A3D;

    public static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    public static GradientDrawable round(int color, int radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        return g;
    }

    // ---------------------------------------------------------------- 控件库

    /** 分段标签（10.5sp 灰 + 右侧一条细线） */
    public static LinearLayout sectionLabel(Context c, String text, String rightText) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 16));
        rlp.topMargin = dp(c, 12);
        rlp.bottomMargin = dp(c, 7);
        r.setLayoutParams(rlp);

        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(10.5f);
        t.setTextColor(C_TEXT_2);
        t.setLetterSpacing(0.12f);
        t.setSingleLine(true);
        r.addView(t, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (TextUtils.isEmpty(rightText)) {
            View line = new View(c);
            line.setBackgroundColor(0x1FFFFFFF);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                    0, dp(c, 1), 1f);
            llp.setMarginStart(dp(c, 8));
            line.setLayoutParams(llp);
            r.addView(line);
        } else {
            TextView rt = new TextView(c);
            rt.setText(rightText);
            rt.setTextSize(10.5f);
            rt.setTextColor(C_TEXT_2);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT);
            llp.setMarginStart(dp(c, 8));
            r.addView(rt, llp);
        }
        return r;
    }

    /** 42dp 卡片行：标题 + 右侧「播放 ›」或「在播/当前」胶囊 */
    public static LinearLayout cardRow(Context c, String text, boolean on, String meta, String badge) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setBackground(round(on ? C_CARD_ON : C_CARD, dp(c, 10)));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 42));
        rlp.bottomMargin = dp(c, 8);
        r.setLayoutParams(rlp);

        if (on) {
            View bar = new View(c);
            bar.setBackground(round(C_ORANGE, dp(c, 2)));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(c, 3), dp(c, 20));
            r.addView(bar, blp);
        }

        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(13f);
        t.setTextColor(on ? C_TXT_ON : C_TEXT);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        if (on) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(on ? dp(c, 10) : dp(c, 13), 0, 0, 0);
        r.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (on && !TextUtils.isEmpty(badge)) {
            TextView bd = new TextView(c);
            bd.setText(badge);
            bd.setTextSize(10f);
            bd.setTextColor(C_WHITE);
            bd.setTypeface(Typeface.DEFAULT_BOLD);
            bd.setGravity(Gravity.CENTER);
            bd.setSingleLine(true);
            bd.setBackground(round(C_ORANGE, dp(c, 10)));
            bd.setPadding(dp(c, 9), 0, dp(c, 9), 0);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(c, 20));
            blp.setMarginEnd(dp(c, 13));
            r.addView(bd, blp);
        } else if (!TextUtils.isEmpty(meta)) {
            TextView m = new TextView(c);
            m.setText(meta);
            m.setTextSize(10.5f);
            m.setTextColor(0xFF8E8984);
            m.setSingleLine(true);
            m.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT);
            mlp.setMarginEnd(dp(c, 13));
            r.addView(m, mlp);
        }
        return r;
    }

    /** 左标签 + 一整行等分胶囊（28dp） */
    public static LinearLayout segRow(Context c, String labelText, String[] texts, int sel,
                                     final OnSegPick pick) {
        LinearLayout wrap = new LinearLayout(c);
        wrap.setOrientation(LinearLayout.VERTICAL);

        if (!TextUtils.isEmpty(labelText)) {
            TextView l = new TextView(c);
            l.setText(labelText);
            l.setTextSize(11.5f);
            l.setTextColor(C_LABEL);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            llp.topMargin = dp(c, 8);
            llp.bottomMargin = dp(c, 5);
            wrap.addView(l, llp);
        }

        LinearLayout seg = new LinearLayout(c);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        final List<TextView> pills = new ArrayList<>();
        for (int i = 0; i < texts.length; i++) {
            final int idx = i;
            TextView p = new TextView(c);
            p.setText(texts[i]);
            p.setTextSize(texts.length >= 4 ? 10.5f : 11.5f);
            p.setGravity(Gravity.CENTER);
            p.setSingleLine(true);
            applyPill(p, i == sel);
            p.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    for (int k = 0; k < pills.size(); k++) applyPill(pills.get(k), k == idx);
                    if (pick != null) pick.onPick(idx);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(c, 28), 1f);
            lp.setMarginStart(i == 0 ? 0 : dp(c, 6));
            seg.addView(p, lp);
            pills.add(p);
        }
        wrap.addView(seg);
        return wrap;
    }

    public interface OnSegPick {
        void onPick(int index);
    }

    static void applyPill(TextView p, boolean on) {
        p.setTextColor(on ? C_WHITE : 0xFFD9D4CF);
        p.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        p.setBackground(round(on ? C_ORANGE : C_TRACK, dp(p.getContext(), 8)));
    }

    /** 步进行：标签 + 「− 值 +」 */
    public static LinearLayout stepRow(Context c, String labelText, String value, final OnStep step) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 34));
        rlp.topMargin = dp(c, 6);
        r.setLayoutParams(rlp);

        TextView l = new TextView(c);
        l.setText(labelText);
        l.setTextSize(11.5f);
        l.setTextColor(C_LABEL);
        l.setSingleLine(true);
        r.addView(l, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView val = new TextView(c);
        val.setText(value);
        val.setTextSize(11.5f);
        val.setTextColor(C_ORANGE);
        val.setTypeface(Typeface.DEFAULT_BOLD);
        val.setGravity(Gravity.CENTER);
        val.setSingleLine(true);

        TextView minus = stepBtn(c, "−");
        TextView plus = stepBtn(c, "+");
        minus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (step != null) step.onStep(-1, val);
            }
        });
        plus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (step != null) step.onStep(1, val);
            }
        });

        LinearLayout ctrl = new LinearLayout(c);
        ctrl.setOrientation(LinearLayout.HORIZONTAL);
        ctrl.setGravity(Gravity.CENTER_VERTICAL);
        ctrl.addView(minus, new LinearLayout.LayoutParams(dp(c, 26), dp(c, 26)));
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(dp(c, 60), dp(c, 26));
        vlp.setMarginStart(dp(c, 8));
        vlp.setMarginEnd(dp(c, 8));
        ctrl.addView(val, vlp);
        ctrl.addView(plus, new LinearLayout.LayoutParams(dp(c, 26), dp(c, 26)));
        r.addView(ctrl, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return r;
    }

    public interface OnStep {
        void onStep(int delta, TextView valueView);
    }

    private static TextView stepBtn(Context c, String s) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(14);
        t.setTextColor(0xFFE4DFDA);
        t.setGravity(Gravity.CENTER);
        t.setBackground(round(C_TRACK, dp(c, 8)));
        return t;
    }

    /** 开关行（36×20 胶囊）；enabled=false 时置灰且不响应点击 */
    public static LinearLayout switchRow(Context c, String labelText, boolean on,
                                         final OnSwitch onSwitch) {
        return switchRow(c, labelText, on, true, onSwitch);
    }

    public static LinearLayout switchRow(Context c, String labelText, boolean on,
                                         boolean enabled, final OnSwitch onSwitch) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 34));
        r.setLayoutParams(rlp);
        r.setPadding(0, 0, 0, 0);

        TextView l = new TextView(c);
        l.setText(labelText);
        l.setTextSize(11.5f);
        l.setTextColor(C_LABEL);
        r.addView(l, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final View[] swHolder = new View[1];
        final boolean[] state = {on};
        FrameLayout sw = buildSwitch(c, on, state, swHolder, onSwitch, enabled);
        if (!enabled) {
            l.setTextColor(0xFF7F7A75);
            sw.setAlpha(0.55f);
        }
        swHolder[0] = sw;
        r.addView(sw, new LinearLayout.LayoutParams(dp(c, 36), dp(c, 20)));
        return r;
    }

    public interface OnSwitch {
        void onSwitch(boolean on);
    }

    private static FrameLayout buildSwitch(Context c, boolean on, final boolean[] state,
                                           final View[] holder, final OnSwitch cb) {
        return buildSwitch(c, on, state, holder, cb, true);
    }

    private static FrameLayout buildSwitch(Context c, boolean on, final boolean[] state,
                                           final View[] holder, final OnSwitch cb, boolean enabled) {
        FrameLayout f = new FrameLayout(c);
        final View track = new View(c);
        track.setBackground(round(on ? C_ORANGE : 0x38FFFFFF, dp(c, 10)));
        f.addView(track, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        final View thumb = new View(c);
        thumb.setBackground(round(0xFFFFFFFF, dp(c, 8)));
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(dp(c, 16), dp(c, 16));
        tlp.leftMargin = on ? dp(c, 18) : dp(c, 2);
        tlp.topMargin = dp(c, 2);
        f.addView(thumb, tlp);

        if (!enabled) return f;

        f.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean nv = !state[0];
                state[0] = nv;
                track.setBackground(round(nv ? C_ORANGE : 0x38FFFFFF, dp(c, 10)));
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) thumb.getLayoutParams();
                lp.leftMargin = nv ? dp(c, 18) : dp(c, 2);
                thumb.setLayoutParams(lp);
                if (cb != null) cb.onSwitch(nv);
            }
        });
        return f;
    }

    /** 9.5sp 灰说明 */
    public static TextView note(Context c, String text) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(9.5f);
        t.setTextColor(C_DIM);
        t.setLineSpacing(dp(c, 2), 1f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, 10);
        t.setLayoutParams(lp);
        return t;
    }

    /** 40dp 网格格：倍速档位 */
    public static TextView gridCell(Context c, String text, boolean on) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(12.5f);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        applyGrid(t, on);
        return t;
    }

    public static void applyGrid(TextView t, boolean on) {
        t.setTextColor(on ? C_WHITE : C_TEXT);
        t.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        t.setBackground(round(on ? C_ORANGE : C_CARD, dp(t.getContext(), 10)));
    }

    /** 「恢复默认」这类毛坯按钮 */
    public static TextView ghost(Context c, String text) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(11.5f);
        t.setTextColor(0xFFB7B2AD);
        t.setGravity(Gravity.CENTER);
        t.setBackground(round(C_TRACK, dp(c, 8)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 32));
        lp.topMargin = dp(c, 14);
        t.setLayoutParams(lp);
        return t;
    }

    /** 跳片这类「标签 + 橙红值 + 取当前」行 */
    public static LinearLayout valueRow(Context c, String labelText, TextView value,
                                        View.OnClickListener onTake) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 38));
        rlp.topMargin = dp(c, 9);
        r.setLayoutParams(rlp);

        TextView l = new TextView(c);
        l.setText(labelText);
        l.setTextSize(13f);
        l.setTextColor(C_TEXT);
        r.addView(l, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        value.setTextSize(11.5f);
        value.setTextColor(C_ORANGE);
        value.setTypeface(Typeface.DEFAULT_BOLD);
        value.setGravity(Gravity.CENTER);
        r.addView(value, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView take = new TextView(c);
        take.setText("取当前");
        take.setTextSize(9.5f);
        take.setTextColor(0xFFB7B2AD);
        take.setGravity(Gravity.CENTER);
        take.setBackground(round(0x00000000, dp(c, 11)));
        GradientDrawable g = round(0x00000000, dp(c, 11));
        g.setStroke(dp(c, 1), 0x2EFFFFFF);
        take.setBackground(g);
        take.setPadding(dp(c, 8), 0, dp(c, 8), 0);
        take.setOnClickListener(onTake);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(c, 22));
        tlp.setMarginStart(dp(c, 8));
        r.addView(take, tlp);
        return r;
    }

    public static TextView valueText(Context c) {
        TextView tv = new TextView(c);
        tv.setSingleLine(true);
        return tv;
    }

    /** 弹幕源状态行（0.1.79t）：有源＝橙点灰字，无源＝灰点红棕字 */
    public static LinearLayout statusRow(Context c, boolean has, String text) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(c, 10), 0, dp(c, 10), 0);
        r.setBackground(round(0x0EFFFFFF, dp(c, 8)));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 26));
        rlp.topMargin = dp(c, 8);
        r.setLayoutParams(rlp);

        View dot = new View(c);
        dot.setBackground(round(has ? C_ORANGE : 0xFF5B5651, dp(c, 3)));
        r.addView(dot, new LinearLayout.LayoutParams(dp(c, 6), dp(c, 6)));

        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(10.5f);
        t.setTextColor(has ? C_TEXT_2 : 0xFFD9A38F);
        t.setSingleLine(true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.setMarginStart(dp(c, 7));
        r.addView(t, tlp);
        return r;
    }

    /** 粗略统计弹幕条数：XML 数 <d ，JSON 数 "p" 键；URL 形式返回 -1（未知） */
    public static int countDanmu(String text) {
        if (TextUtils.isEmpty(text)) return 0;
        String t = text.trim();
        if (t.startsWith("http") || t.startsWith("file")) return -1;
        int n = 0;
        int idx = 0;
        while ((idx = t.indexOf("<d ", idx)) >= 0) {
            n++;
            idx += 3;
        }
        if (n > 0) return n;
        idx = 0;
        while ((idx = t.indexOf("\"p\"", idx)) >= 0) {
            n++;
            idx += 3;
        }
        return n;
    }

    // ---------------------------------------------------------------- 弹幕设置

    public interface DanmuSwitchCb {
        void onSwitch(boolean open);
    }

    /**
     * @param parsedCount 播放器解析出来的真实条数：-1 还没解析完，0 源里没有弹幕，>0 可用。
     *                    以前只用 danmuText 判「有没有源」，地址在、内容是空的时会谎报「已就绪」。
     */
    public static JyPopPanel danmu(final Activity a, final DanmakuView dv, final String danmuText,
                                   final int parsedCount, DanmuSwitchCb switchCb) {
        final List<Float> speeds = Arrays.asList(2.4f, 1.8f, 1.5f, 1.0f);
        int speedSel = speeds.indexOf(HawkUtils.getDanmuSpeed());
        if (speedSel < 0) speedSel = 3;
        final boolean hasUrl = !TextUtils.isEmpty(danmuText);
        final int staticCount = countDanmu(danmuText);
        final int total = parsedCount > 0 ? parsedCount : (parsedCount <= 0 && staticCount > 0 ? staticCount : parsedCount);
        // 可用 = 解析出内容，或者还在解析（给用户一次机会）；解析到 0 条就是真没有
        final boolean hasItems = total > 0 || total < 0;
        final boolean openNow = hasItems && HawkUtils.getDanmuOpen();
        final String base;
        if (!hasUrl) {
            base = "弹幕源 · 该片源未提供";
        } else if (total > 0) {
            base = "弹幕源 · " + total + " 条";
        } else if (total == 0) {
            base = "弹幕源 · 解析到 0 条（该片源没弹幕）";
        } else {
            base = "弹幕源 · 正在解析…";
        }
        // 0.1.79：状态行说真话——解析中 / 正在渲染 / 已关闭
        final String srcLabel = (!hasUrl || total == 0)
                ? base
                : base + (openNow ? " · 正在渲染" : " · 已关闭");

        final JyPopPanel panel = new JyPopPanel(a, JyPopPanel.WIDTH_DP);
        panel.setHeader("弹幕设置", hasItems
                ? (openNow ? "已开启 · 字幕后下方滚动" : "已关闭 · 画面不显示弹幕")
                : (total == 0 ? "该片源弹幕解析为 0 条，换线路或换片源再试" : "该片源未提供弹幕，换线路或换片源再试"));
        LinearLayout body = panel.getBody();

        body.addView(statusRow(a, hasItems, srcLabel));

        final LinearLayout dimGroup = new LinearLayout(a);
        dimGroup.setOrientation(LinearLayout.VERTICAL);

        // 开关（唯一入口）
        final boolean[] openState = {openNow};
        final JyPopPanel p0 = panel;
        body.addView(switchRow(a, "弹幕开关", openNow, hasItems, new OnSwitch() {
            @Override
            public void onSwitch(boolean on) {
                openState[0] = on;
                HawkUtils.setDanmuOpen(on);
                p0.setSubtitle(on ? "已开启 · 字幕后下方滚动" : "已关闭 · 画面不显示弹幕");
                dimGroup.setAlpha(on ? 1f : 0.45f);
                if (switchCb != null) switchCb.onSwitch(on);
            }
        }));

        // 颜色
        boolean random = HawkUtils.getDanmuColor();
        dimGroup.addView(segRow(a, "弹幕颜色", new String[]{"默认", "随机"}, random ? 1 : 0,
                new OnSegPick() {
                    @Override
                    public void onPick(int index) {
                        HawkUtils.setDanmuColor(index == 1);
                        EventBus.getDefault().post(new RefreshEvent(
                                RefreshEvent.TYPE_SET_DANMU_SETTINGS, true));
                    }
                }));

        // 速度
        dimGroup.addView(segRow(a, "弹幕速度", new String[]{"超慢", "慢", "适中", "快"}, speedSel,
                new OnSegPick() {
                    @Override
                    public void onPick(int index) {
                        HawkUtils.setDanmuSpeed(speeds.get(index));
                        EventBus.getDefault().post(new RefreshEvent(
                                RefreshEvent.TYPE_SET_DANMU_SETTINGS, false));
                    }
                }));

        // 大小
        final List<Float> sizes = Arrays.asList(0.6f, 0.7f, 0.8f, 0.9f, 1.0f, 1.1f, 1.2f,
                1.3f, 1.4f, 1.5f, 1.6f, 1.7f, 1.8f, 1.9f, 2.0f);
        final int[] sizeIdx = {sizes.indexOf(HawkUtils.getDanmuSizeScale()) + 1};
        if (sizeIdx[0] < 1) sizeIdx[0] = 1;
        dimGroup.addView(stepRow(a, "弹幕大小", sizeIdx[0] + "倍", new OnStep() {
            @Override
            public void onStep(int delta, TextView valueView) {
                int i = sizeIdx[0] + delta;
                if (i < 1 || i > sizes.size()) return;
                sizeIdx[0] = i;
                valueView.setText(i + "倍");
                HawkUtils.setDanmuSizeScale(sizes.get(i - 1));
                EventBus.getDefault().post(new RefreshEvent(
                        RefreshEvent.TYPE_SET_DANMU_SETTINGS, false));
            }
        }));

        // 行数
        final int[] line = {HawkUtils.getDanmuMaxLine()};
        dimGroup.addView(stepRow(a, "弹幕行数", line[0] + "行", new OnStep() {
            @Override
            public void onStep(int delta, TextView valueView) {
                int i = line[0] + delta;
                if (i < 1 || i > 15) return;
                line[0] = i;
                valueView.setText(i + "行");
                HawkUtils.setDanmuMaxLine(i);
                EventBus.getDefault().post(new RefreshEvent(
                        RefreshEvent.TYPE_SET_DANMU_SETTINGS, false));
            }
        }));

        // 透明度
        DecimalFormat df = new DecimalFormat("#.0");
        final int[] alpha = {(int) (Float.parseFloat(df.format(HawkUtils.getDanmuAlpha())) * 100)};
        dimGroup.addView(stepRow(a, "弹幕透明度", alpha[0] + "%", new OnStep() {
            @Override
            public void onStep(int delta, TextView valueView) {
                int i = alpha[0] + delta * 10;
                if (i < 10 || i > 100) return;
                alpha[0] = i;
                valueView.setText(i + "%");
                HawkUtils.setDanmuAlpha((float) i / 100);
                EventBus.getDefault().post(new RefreshEvent(
                        RefreshEvent.TYPE_SET_DANMU_SETTINGS, false));
            }
        }));

        body.addView(dimGroup, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dimGroup.setAlpha(openNow ? 1f : 0.45f);

        body.addView(note(a, !hasUrl ? "该线路没带弹幕地址；换一条线路或换片源后会重新显示"
                : (total == 0 ? "地址有、内容是空的：这个片源确实没弹幕，换线路再试"
                : (openNow ? "开关与选项都在这里，改完跟手生效、不打断播放"
                : "弹幕关闭时下方项目变暗但不重置，重新打开按原设置生效"))));
        return panel;
    }

    // ---------------------------------------------------------------- 字幕选项

    public interface SubtitleCb {
        void internal();

        void local();

        void search();

        void setSize(int size);

        void setDelay(int deltaMillis);

        void setStyle(int delta);
    }

    public static JyPopPanel subtitle(final Activity a, final int size, int delayMs,
                                      final SubtitleCb cb) {
        final JyPopPanel panel = new JyPopPanel(a, JyPopPanel.WIDTH_DP);
        panel.setHeader("字幕选项", "当前：内置 · 中文");
        LinearLayout body = panel.getBody();

        body.addView(segRow(a, "", new String[]{"内置", "外置", "搜索"}, 0, new OnSegPick() {
            @Override
            public void onPick(int index) {
                panel.dismiss();
                if (cb == null) return;
                if (index == 0) cb.internal();
                else if (index == 1) cb.local();
                else cb.search();
            }
        }));

        final int[] curSize = {size};
        body.addView(stepRow(a, "字幕大小", String.valueOf(size), new OnStep() {
            @Override
            public void onStep(int delta, TextView valueView) {
                int s = curSize[0] + delta * 2;
                if (s < 10) s = 10;
                if (s > 60) s = 60;
                if (s == curSize[0]) return;
                curSize[0] = s;
                valueView.setText(String.valueOf(s));
                if (cb != null) cb.setSize(s);
            }
        }));

        final int[] styleColor = {0xFFFFFFFF};
        try {
            int[][] colors = SubtitleHelper.getSubtitleTextColor();
            if (colors != null && colors[0] != null && colors[0].length > 0) {
                int st = SubtitleHelper.getTextStyle();
                if (st >= 0 && st < colors[0].length) styleColor[0] = colors[0][st];
            }
        } catch (Throwable ignored) {
        }
        LinearLayout styleRow = stepRow(a, "字幕样式", "字幕", new OnStep() {
            @Override
            public void onStep(int delta, TextView valueView) {
                if (cb != null) cb.setStyle(delta);
                try {
                    int[][] colors = SubtitleHelper.getSubtitleTextColor();
                    int st = SubtitleHelper.getTextStyle();
                    if (colors != null && colors[0] != null && st >= 0 && st < colors[0].length) {
                        valueView.setTextColor(colors[0][st]);
                    }
                } catch (Throwable ignored) {
                }
            }
        });
        body.addView(styleRow);

        final int[] delay = {delayMs};
        DecimalFormat df = new DecimalFormat("#.0");
        body.addView(stepRow(a, "字幕偏移", subtitleDelayText(delay[0], df) + " s", new OnStep() {
            @Override
            public void onStep(int delta, TextView valueView) {
                delay[0] += delta * 500;
                valueView.setText(subtitleDelayText(delay[0], df) + " s");
                if (cb != null) cb.setDelay(delta * 500);
            }
        }));

        body.addView(note(a, "样式循环切换字号描边 / 底色，偏移为整片提前或延后"));
        return panel;
    }

    private static String subtitleDelayText(int millis, DecimalFormat df) {
        if (millis == 0) return "0.0";
        return df.format(millis / 1000.0);
    }

    // ---------------------------------------------------------------- 音轨

    public interface AudioCb {
        void pick(TrackInfoBean bean);
    }

    public static JyPopPanel audio(final Activity a, List<TrackInfoBean> beans, int sel,
                                   final AudioCb cb) {
        final JyPopPanel panel = new JyPopPanel(a, JyPopPanel.WIDTH_DP);
        panel.setHeader("音轨", "共 " + (beans == null ? 0 : beans.size()) + " 条");
        LinearLayout body = panel.getBody();
        if (beans == null || beans.isEmpty()) {
            body.addView(note(a, "当前没有可切换的音轨"));
            return panel;
        }
        for (int i = 0; i < beans.size(); i++) {
            final TrackInfoBean bean = beans.get(i);
            boolean on = i == sel || (sel < 0 && bean.selected);
            String name = audioLabel(bean);
            LinearLayout r = cardRow(a, name, on, "播放 ›", "当前");
            r.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    panel.dismiss();
                    if (cb != null) cb.pick(bean);
                }
            });
            body.addView(r);
        }
        body.addView(note(a, "名称过长时单行滚动显示，可看到完整音轨名"));
        return panel;
    }

    public static String audioLabel(TrackInfoBean val) {
        String name = val.name == null ? "" : val.name;
        name = name.replace("AUDIO,", "").replace("N/A,", "").replace(" ", "");
        if (TextUtils.isEmpty(name)) name = "音轨 " + val.trackId;
        return name + (TextUtils.isEmpty(val.language) ? "" : " · " + val.language);
    }
}
