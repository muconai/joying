package com.github.tvbox.osc.util;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.WindowManager;

/**
 * 聚映 0.1.69：屏幕常亮控制（按真实播放状态决定是否阻止息屏）
 * <p>
 * 规则：
 * 1. 浏览页面（首页/搜索/设置/个人中心/详情页未起播）一律不常亮；
 * 2. 真正在播（含首帧渲染、缓冲恢复）才常亮；
 * 3. 暂停后保持 15 秒再释放常亮，15 秒内恢复播放则取消计时；
 * 4. 离开页面/切后台/出错/播完/缓冲超时立刻释放。
 */
public final class JyScreenKeeper {

    /** 暂停后继续常亮的宽限时长 */
    private static final long PAUSE_GRACE_MS = 15 * 1000L;

    private static final Handler HANDLER = new Handler(Looper.getMainLooper());

    /** 当前是否处于"真在播"状态 */
    private static boolean playing = false;
    private static boolean graceRunning = false;

    private static final Runnable RELEASE = new Runnable() {
        @Override
        public void run() {
            graceRunning = false;
            applyKeepOn(false);
        }
    };

    private JyScreenKeeper() {
    }

    /** 开始/恢复播放 */
    public static void onPlaying() {
        runOnMain(new Runnable() {
            @Override
            public void run() {
                playing = true;
                graceRunning = false;
                HANDLER.removeCallbacks(RELEASE);
                applyKeepOn(true);
            }
        });
    }

    /** 暂停：继续常亮 15 秒后释放 */
    public static void onPaused() {
        runOnMain(new Runnable() {
            @Override
            public void run() {
                playing = false;
                if (graceRunning) return;
                graceRunning = true;
                HANDLER.removeCallbacks(RELEASE);
                HANDLER.postDelayed(RELEASE, PAUSE_GRACE_MS);
            }
        });
    }

    /** 停止/出错/播完/离开页面：立即释放 */
    public static void stop() {
        runOnMain(new Runnable() {
            @Override
            public void run() {
                playing = false;
                graceRunning = false;
                HANDLER.removeCallbacks(RELEASE);
                applyKeepOn(false);
            }
        });
    }

    /** 离开某个页面：只清这个窗口的常亮，避免误清上层新页面的常亮 */
    public static void releaseNow(final Activity activity) {
        if (activity == null) return;
        runOnMain(new Runnable() {
            @Override
            public void run() {
                try {
                    activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                } catch (Throwable ignored) {
                }
            }
        });
    }

    /** 离开页面/切后台：立即放开当前窗口常亮，但保留播放状态，回前台可恢复 */
    public static void releaseNow() {
        runOnMain(new Runnable() {
            @Override
            public void run() {
                applyKeepOn(false);
            }
        });
    }

    /** 页面回到前台时把常亮状态同步给当前窗口 */
    public static void sync() {
        runOnMain(new Runnable() {
            @Override
            public void run() {
                // 播放中，或暂停宽限期内，都保持常亮
                applyKeepOn(playing || graceRunning);
            }
        });
    }

    public static boolean isPlaying() {
        return playing;
    }

    private static void runOnMain(Runnable r) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            r.run();
        } else {
            HANDLER.post(r);
        }
    }

    private static void applyKeepOn(boolean keepOn) {
        try {
            AppManager am = AppManager.getInstance();
            if (!am.isActivity()) return;
            Activity activity = am.currentActivity();
            if (activity == null || activity.isFinishing()) return;
            if (keepOn) {
                activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            } else {
                activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            }
        } catch (Throwable ignored) {
        }
    }
}
