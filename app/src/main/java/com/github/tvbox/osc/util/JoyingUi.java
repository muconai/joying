package com.github.tvbox.osc.util;

import android.app.Activity;
import android.content.Context;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;

/**
 * 聚映：手机端界面适配工具（状态栏避让、浅色状态栏图标）
 */
public class JoyingUi {

    public static int statusBarHeight(Context context) {
        if (context == null) return 0;
        int resId = context.getResources().getIdentifier("status_bar_height", "dimen", "android");
        if (resId > 0) {
            return context.getResources().getDimensionPixelSize(resId);
        }
        return (int) (26 * context.getResources().getDisplayMetrics().density);
    }

    /** 把某个视图整体下移到状态栏下方（替换布局里手写的 marginTop） */
    public static void topInset(View view) {
        if (view == null) return;
        ViewGroup.LayoutParams lp = view.getLayoutParams();
        if (lp instanceof ViewGroup.MarginLayoutParams) {
            ((ViewGroup.MarginLayoutParams) lp).topMargin = statusBarHeight(view.getContext());
            view.setLayoutParams(lp);
        }
    }

    /** 给视图顶部追加状态栏高度的内边距（保留原有 padding） */
    public static void paddingTopInset(View view) {
        if (view == null) return;
        view.setPadding(view.getPaddingLeft(), view.getPaddingTop() + statusBarHeight(view.getContext()),
                view.getPaddingRight(), view.getPaddingBottom());
    }

    /** 状态栏透明 + 深色图标（浅色页面用），并让内容延伸到状态栏下 */
    public static void lightStatusBar(Activity activity) {
        if (activity == null) return;
        try {
            Window window = activity.getWindow();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
                window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
                window.setStatusBarColor(0xFFFDF7EF);
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                int flags = window.getDecorView().getSystemUiVisibility();
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                flags &= ~View.SYSTEM_UI_FLAG_FULLSCREEN;
                flags &= ~View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
                flags &= ~View.SYSTEM_UI_FLAG_IMMERSIVE;
                flags &= ~View.SYSTEM_UI_FLAG_LOW_PROFILE;
                window.getDecorView().setSystemUiVisibility(flags);
            }
        } catch (Throwable ignored) {
        }
    }
}
