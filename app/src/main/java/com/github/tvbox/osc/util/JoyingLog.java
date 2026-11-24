package com.github.tvbox.osc.util;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Build;
import android.os.Process;
import android.util.DisplayMetrics;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Locale;

/**
 * 聚映：调试期运行日志。
 * 三重兜底：① 应用私有 files/joying_run.log ② 外部专属目录 joying_run.log ③ 进程内存环形缓冲。
 * 任一路径写入失败都会记录错误，并在「运行日志」页直接展示，便于定位“为什么日志是空的”。
 */
public class JoyingLog {

    public static final String FILE_NAME = "joying_run.log";
    private static final long MAX_SIZE = 512 * 1024L;
    private static final int MEM_MAX = 300;
    private static final Object LOCK = new Object();
    private static final SimpleDateFormat TIME_FMT = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());
    private static final SimpleDateFormat FULL_FMT = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());

    private static final ArrayDeque<String> MEM = new ArrayDeque<>();
    private static File fileInner;
    private static File fileOuter;
    private static Context appCtx;
    private static volatile String lastError;
    private static volatile long writeOkCount = 0;
    private static volatile long writeFailCount = 0;
    private static boolean enabled = true;

    public static void setEnabled(boolean on) {
        enabled = on;
    }

    public static boolean isEnabled() {
        return enabled;
    }

    /** 在 Application.onCreate 最先调用 */
    public static void init(Context ctx) {
        try {
            appCtx = ctx.getApplicationContext();
            fileInner = new File(appCtx.getFilesDir(), FILE_NAME);
            try {
                File ext = appCtx.getExternalFilesDir(null);
                if (ext != null) fileOuter = new File(ext, FILE_NAME);
            } catch (Throwable ignored) {
            }
        } catch (Throwable th) {
            lastError = "初始化失败: " + th;
        }
    }

    /** 兼容旧调用 */
    public static void attach(Context ctx) {
        if (appCtx == null) init(ctx);
    }

    /** 启动时调用：写会话头（版本/设备/屏幕/网络） */
    public static void sessionStart(Context ctx) {
        if (!enabled) return;
        try {
            if (appCtx == null) init(ctx);
            StringBuilder sb = new StringBuilder();
            sb.append("===== 会话开始 ").append(FULL_FMT.format(new Date())).append(" =====\n");
            String ver = "";
            try {
                PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
                ver = pi.versionName;
            } catch (Throwable ignored) {
            }
            sb.append("版本 ").append(ver).append("\n");
            sb.append("设备 ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL)
                    .append(" / Android ").append(Build.VERSION.RELEASE)
                    .append(" / SDK ").append(Build.VERSION.SDK_INT).append("\n");
            DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
            sb.append("屏幕 ").append(dm.widthPixels).append("x").append(dm.heightPixels)
                    .append(" @").append(String.format(Locale.US, "%.1f", dm.density)).append("\n");
            sb.append("网络 ").append(networkType(ctx)).append("\n");
            writeAll(sb.toString());
        } catch (Throwable th) {
            lastError = "会话头失败: " + th;
        }
    }

    public static void log(String tag, String msg) {
        append("INFO ", tag, msg);
    }

    public static void warn(String tag, String msg) {
        append("WARN ", tag, msg);
    }

    public static void error(String tag, String msg) {
        append("ERROR", tag, msg);
    }

    public static void error(String tag, String msg, Throwable th) {
        StringBuilder sb = new StringBuilder(msg == null ? "" : msg);
        if (th != null) {
            sb.append("\n").append(android.util.Log.getStackTraceString(th));
        }
        append("ERROR", tag, sb.toString());
    }

    private static void append(String level, String tag, String msg) {
        if (!enabled) return;
        try {
            String line = "[" + TIME_FMT.format(new Date()) + "] " + level + " " + tag + " " + (msg == null ? "" : msg);
            writeAll(line + "\n");
        } catch (Throwable th) {
            lastError = "写入失败: " + th;
        }
    }

    private static void memAdd(String text) {
        synchronized (MEM) {
            for (String one : text.split("\n")) {
                if (one.isEmpty()) continue;
                if (MEM.size() >= MEM_MAX) MEM.pollFirst();
                MEM.addLast(one);
            }
        }
    }

    private static void writeAll(String text) {
        memAdd(text);
        synchronized (LOCK) {
            boolean ok = false;
            if (fileInner != null) {
                try {
                    rotateIfNeed(fileInner);
                    appendTo(fileInner, text);
                    writeOkCount++;
                    ok = true;
                } catch (Throwable th) {
                    writeFailCount++;
                    lastError = "内部存储写入失败(" + fileInner.getAbsolutePath() + "): " + th;
                }
            } else {
                lastError = "内部日志路径未初始化";
            }
            if (!ok && fileOuter != null) {
                try {
                    rotateIfNeed(fileOuter);
                    appendTo(fileOuter, text);
                } catch (Throwable th) {
                    writeFailCount++;
                    lastError = "外部存储写入失败(" + fileOuter.getAbsolutePath() + "): " + th;
                }
            }
            if (ok && fileOuter != null) {
                // 主路径成功时也补一份到外部，方便用户用文件管理器取
                try {
                    rotateIfNeed(fileOuter);
                    appendTo(fileOuter, text);
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static void appendTo(File f, String text) throws Exception {
        File parent = f.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        FileOutputStream fos = new FileOutputStream(f, true);
        try {
            fos.write(text.getBytes("UTF-8"));
            fos.flush();
        } finally {
            try {
                fos.close();
            } catch (Throwable ignored) {
            }
        }
    }

    private static void rotateIfNeed(File f) {
        if (f.exists() && f.length() > MAX_SIZE) {
            File old = new File(f.getParentFile(), f.getName() + ".1");
            if (old.exists()) old.delete();
            f.renameTo(old);
        }
    }

    /** 读取日志：优先文件，文件为空则给内存缓冲 */
    public static String read(Context ctx) {
        try {
            if (appCtx == null) init(ctx);
            String fromFile = readFile(fileInner);
            if (fromFile == null || fromFile.trim().isEmpty()) {
                fromFile = readFile(fileOuter);
            }
            if (fromFile != null && !fromFile.trim().isEmpty()) {
                if (fromFile.length() > 120000) {
                    return fromFile.substring(fromFile.length() - 120000);
                }
                return fromFile;
            }
            StringBuilder sb = new StringBuilder();
            sb.append("（日志文件为空，以下是本次进程内存缓冲，共 ").append(memSize()).append(" 行）\n");
            synchronized (MEM) {
                for (String line : MEM) sb.append(line).append("\n");
            }
            return sb.toString();
        } catch (Throwable th) {
            return "读取日志失败：" + th;
        }
    }

    private static String readFile(File f) {
        try {
            if (f == null || !f.exists() || f.length() <= 0) return null;
            StringBuilder sb = new StringBuilder();
            BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append("\n");
            br.close();
            return sb.toString();
        } catch (Throwable th) {
            lastError = "读取失败(" + (f == null ? "null" : f.getAbsolutePath()) + "): " + th;
            return null;
        }
    }

    public static int memSize() {
        synchronized (MEM) {
            return MEM.size();
        }
    }

    public static long size(Context ctx) {
        try {
            if (appCtx == null) init(ctx);
            long a = fileInner == null ? 0 : fileInner.length();
            long b = fileOuter == null ? 0 : fileOuter.length();
            return Math.max(a, b);
        } catch (Throwable th) {
            return 0;
        }
    }

    public static void clear(Context ctx) {
        synchronized (LOCK) {
            try {
                if (fileInner != null && fileInner.exists()) fileInner.delete();
                if (fileOuter != null && fileOuter.exists()) fileOuter.delete();
            } catch (Throwable ignored) {
            }
            synchronized (MEM) {
                MEM.clear();
            }
            lastError = null;
            writeOkCount = 0;
            writeFailCount = 0;
            append("INFO ", "诊断", "运行记录已清空，继续记录");
        }
    }

    public static File getFile(Context ctx) {
        if (appCtx == null) init(ctx);
        if (fileInner != null && fileInner.exists() && fileInner.length() > 0) return fileInner;
        if (fileOuter != null && fileOuter.exists() && fileOuter.length() > 0) return fileOuter;
        return fileInner;
    }

    /** 读取启动探针（boot_probe.txt 最后几行） */
    public static String readProbe(Context ctx) {
        try {
            if (appCtx == null) init(ctx);
            File pf = new File(appCtx.getFilesDir(), "boot_probe.txt");
            String content = readFile(pf);
            if (content == null) return "启动探针：未创建（Application.onCreate 可能没执行/文件不可写）";
            String[] lines = content.trim().split("\n");
            StringBuilder sb = new StringBuilder("启动探针：共 ").append(lines.length).append(" 次启动，最近 ");
            int start = Math.max(0, lines.length - 3);
            for (int i = start; i < lines.length; i++) {
                sb.append(lines[i]);
                if (i < lines.length - 1) sb.append(" | ");
            }
            return sb.toString();
        } catch (Throwable th) {
            return "启动探针读取失败: " + th;
        }
    }

    /** 日志页顶部自诊断信息 */
    public static String diagnostics(Context ctx, String versionName) {
        try {
            if (appCtx == null) init(ctx);
            StringBuilder sb = new StringBuilder();
            sb.append("版本 ").append(versionName).append(" · PID ").append(Process.myPid())
                    .append(" · 写入成功 ").append(writeOkCount).append(" 次 / 失败 ").append(writeFailCount).append(" 次\n");
            sb.append("内部: ").append(describe(fileInner)).append("\n");
            sb.append("外部: ").append(describe(fileOuter)).append("\n");
            sb.append("内存缓冲 ").append(memSize()).append(" 行\n");
            sb.append(readProbe(ctx));
            if (lastError != null) sb.append("\n最近错误: ").append(lastError);
            return sb.toString();
        } catch (Throwable th) {
            return "诊断信息生成失败: " + th;
        }
    }

    private static String describe(File f) {
        if (f == null) return "不可用";
        if (!f.exists()) return f.getAbsolutePath() + " (未创建)";
        long kb = f.length() / 1024;
        return f.getAbsolutePath() + " (存在, " + kb + "KB)";
    }

    private static String networkType(Context ctx) {
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo info = cm == null ? null : cm.getActiveNetworkInfo();
            if (info == null || !info.isConnected()) return "无网络";
            int type = info.getType();
            if (type == ConnectivityManager.TYPE_WIFI) return "WiFi";
            if (type == ConnectivityManager.TYPE_MOBILE) return "移动网络";
            return info.getTypeName();
        } catch (Throwable th) {
            return "未知";
        }
    }
}
