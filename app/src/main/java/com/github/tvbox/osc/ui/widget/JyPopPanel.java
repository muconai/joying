package com.github.tvbox.osc.ui.widget;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 聚映 0.1.79q：横屏播放页右侧统一二级抽屉（按参考图重做）。
 *
 * 规格：宽 294dp（参考图 1050px/2736 ≈ 38% 屏宽）、高度铺满播放窗口（顶到底）、
 * 右缘直接贴屏幕右边、左侧 1px 分隔线、底色不透明 #131316（视频画面被完全压住）、
 * 无圆角无外边距。标题 17sp 加粗 + 副标题 10.5sp 灰 + 右上 ✕。
 */
public class JyPopPanel {

    public static final int WIDTH_DP = 294;

    public static final int C_BG = 0xFF131316;
    public static final int C_SUB = 0xFF9E9893;

    private final Context ctx;
    private final int widthPx;
    private final LinearLayout root;
    private final LinearLayout header;
    private final LinearLayout actions;
    private final TextView titleView;
    private final TextView subView;
    private final TextView backView;
    private final ScrollView scroll;
    private final LinearLayout body;
    private PopupWindow pw;
    private View lastPlayer;
    private Runnable onDismiss;
    private Runnable onBack;
    /** 播放窗口尺寸一变（转屏 / 退出横屏 / 进全屏）就跟着收，避免浮层停在旧坐标上 */
    private View.OnLayoutChangeListener layoutListener;
    private View listenerAnchor;
    private static JyPopPanel sShowing;

    private int dp(float v) {
        return (int) (v * ctx.getResources().getDisplayMetrics().density + 0.5f);
    }

    public JyPopPanel(Activity activity, int widthDp) {
        ctx = activity;
        widthPx = dp(WIDTH_DP);

        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(14), dp(16), dp(6));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(C_BG);
        // 左缘 1px 分隔线（其余三边在屏幕边缘，看不见）
        bg.setStroke(dp(1), 0x1FFFFFFF);
        root.setBackground(bg);

        header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(30)));

        backView = new TextView(ctx);
        backView.setText("‹");
        backView.setTextSize(19);
        backView.setTextColor(0xFFCFC9C3);
        backView.setGravity(Gravity.CENTER_VERTICAL);
        backView.setVisibility(View.GONE);
        backView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (onBack != null) {
                    onBack.run();
                } else {
                    dismiss();
                }
            }
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(22),
                ViewGroup.LayoutParams.MATCH_PARENT);
        header.addView(backView, blp);

        titleView = new TextView(ctx);
        titleView.setTextColor(Color.WHITE);
        titleView.setTextSize(17f);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setLetterSpacing(0.02f);
        header.addView(titleView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        actions = new LinearLayout(ctx);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(actions, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView close = new TextView(ctx);
        close.setText("✕");
        close.setTextColor(0xFFCFC9C3);
        close.setTextSize(16);
        close.setGravity(Gravity.CENTER);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
            }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(30), dp(30));
        clp.setMarginStart(dp(6));
        header.addView(close, clp);

        subView = new TextView(ctx);
        subView.setTextSize(10.5f);
        subView.setTextColor(C_SUB);
        subView.setVisibility(View.GONE);
        LinearLayout.LayoutParams slp0 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp0.topMargin = dp(6);
        root.addView(subView, slp0);

        scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setFillViewport(true);
        LinearLayout.LayoutParams scp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        scp.topMargin = dp(4);
        root.addView(scroll, scp);

        body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    public void setHeader(CharSequence title, CharSequence tip) {
        titleView.setText(title);
        setSubtitle(tip);
    }

    /** 副标题（10.5sp 灰），空则隐藏 */
    public void setSubtitle(CharSequence tip) {
        if (tip == null || tip.length() == 0) {
            subView.setVisibility(View.GONE);
        } else {
            subView.setVisibility(View.VISIBLE);
            subView.setText(tip);
        }
    }

    /** 标题左侧的「‹ 返回」，用于二级页（长按倍率之类） */
    public void setBackVisible(boolean visible, Runnable onBack) {
        this.onBack = onBack;
        backView.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    public LinearLayout getHeaderActions() {
        return actions;
    }

    public LinearLayout getBody() {
        return body;
    }

    /** 把 body 里某个子 view 滚到可视区正中（选集抽屉默认要落在正在播的那一集上） */
    public void scrollBodyToCenter(final View child) {
        if (child == null) return;
        final Runnable r = new Runnable() {
            @Override
            public void run() {
                if (child.getHeight() <= 0 || scroll.getHeight() <= 0) return;
                int top = 0;
                View c = child;
                while (c != null && c != body) {
                    top += c.getTop();
                    android.view.ViewParent p = c.getParent();
                    c = (p instanceof View) ? (View) p : null;
                }
                int target = top + child.getHeight() / 2 - scroll.getHeight() / 2;
                int max = Math.max(0, body.getHeight() - scroll.getHeight());
                if (target < 0) target = 0;
                if (target > max) target = max;
                scroll.smoothScrollTo(0, target);
            }
        };
        scroll.post(r);
        // 面板刚展开时高度还没量出来，再补一次
        scroll.postDelayed(r, 160);
    }

    public void setOnDismiss(Runnable cb) {
        onDismiss = cb;
    }

    public static void dismissShowing() {
        JyPopPanel p = sShowing;
        sShowing = null;
        if (p != null) p.dismiss();
    }

    public static boolean isShowingAny() {
        return sShowing != null;
    }

    private void detachLayoutListener() {
        if (layoutListener != null && listenerAnchor != null) {
            try {
                listenerAnchor.removeOnLayoutChangeListener(layoutListener);
            } catch (Throwable ignored) {
            }
        }
        layoutListener = null;
        listenerAnchor = null;
    }

    public void dismiss() {
        detachLayoutListener();
        if (pw != null && pw.isShowing()) {
            try {
                pw.dismiss();
            } catch (Throwable ignored) {
            }
        }
        pw = null;
        if (sShowing == this) sShowing = null;
        if (onDismiss != null) {
            Runnable cb = onDismiss;
            onDismiss = null;
            try {
                cb.run();
            } catch (Throwable ignored) {
            }
        }
    }

    /** 内容变高变矮后原地刷新（选集正倒序重排用），保持满高 */
    public void update() {
        if (pw == null || !pw.isShowing() || lastPlayer == null) return;
        int[] ploc = new int[2];
        lastPlayer.getLocationOnScreen(ploc);
        int playerW = lastPlayer.getWidth() > 0 ? lastPlayer.getWidth()
                : ctx.getResources().getDisplayMetrics().widthPixels;
        int playerH = lastPlayer.getHeight() > 0 ? lastPlayer.getHeight()
                : ctx.getResources().getDisplayMetrics().heightPixels;
        try {
            pw.update(ploc[0] + playerW - widthPx, ploc[1], widthPx, playerH);
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    /**
     * 贴右满高展开：x = 播放窗口右缘，y = 播放窗口顶，高度 = 播放窗口高。
     *
     * @param playerView 播放窗口（铺满时就是播放器根视图）
     * @param ignoredRow 兼容旧调用，新的抽屉不再考虑第二行控件的位置
     */
    public void showTopRight(View playerView, View ignoredRow) {
        if (playerView == null || ctx == null) return;
        if (sShowing != null && sShowing != this) {
            try {
                sShowing.dismiss();
            } catch (Throwable ignored) {
            }
        }
        dismiss();
        lastPlayer = playerView;

        int[] ploc = new int[2];
        playerView.getLocationOnScreen(ploc);
        int playerW = playerView.getWidth() > 0 ? playerView.getWidth()
                : ctx.getResources().getDisplayMetrics().widthPixels;
        int playerH = playerView.getHeight() > 0 ? playerView.getHeight()
                : ctx.getResources().getDisplayMetrics().heightPixels;

        PopupWindow pop = new PopupWindow(root, widthPx, playerH, false);
        pw = pop;
        pop.setBackgroundDrawable(new ColorDrawable(0x00000000));
        // 点浮层外不自动关：交给「控件栏隐藏」统一收（0.1.79q 倍速不自动收回的要求）
        pop.setOutsideTouchable(false);
        pop.setTouchable(true);
        pop.setClippingEnabled(true);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            pop.setElevation(dp(10));
        }
        // 0.1.79s：监听播放窗口尺寸变化，只要不是原来的宽高就立刻收掉
        detachLayoutListener();
        final int anchorW = playerW;
        final int anchorH = playerH;
        layoutListener = new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b,
                                       int ol, int ot, int or, int ob) {
                if ((r - l) != anchorW || (b - t) != anchorH) {
                    v.post(new Runnable() {
                        @Override
                        public void run() {
                            dismiss();
                        }
                    });
                }
            }
        };
        listenerAnchor = playerView;
        playerView.addOnLayoutChangeListener(layoutListener);

        try {
            pop.showAtLocation(playerView, Gravity.NO_GRAVITY,
                    ploc[0] + playerW - widthPx, ploc[1]);
            sShowing = this;
        } catch (Throwable th) {
            th.printStackTrace();
            detachLayoutListener();
        }
    }

    public void showRight(View anchor) {
        if (anchor == null) return;
        showTopRight(anchor.getRootView(), anchor);
    }

    /** 常用：1px 分隔线（浮层左缘） */
    static GradientDrawable divider(Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x1AFFFFFF);
        return g;
    }

    /** dp 工具，供外部面板复用 */
    public static int dpOf(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics());
    }
}
