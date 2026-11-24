package com.github.tvbox.osc.util;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;

/**
 * 聚映：把未捕获异常写到 files/crash_last.txt，下次启动由首页提示，便于定位闪退。
 */
public class CrashHandler {

    private static final String FILE_NAME = "crash_last.txt";

    public static void install(final Context ctx) {
        final Context app = ctx.getApplicationContext();
        final Thread.UncaughtExceptionHandler old = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread t, Throwable e) {
                try {
                    save(app, e);
                } catch (Throwable ignored) {
                }
                try {
                    JoyingLog.error("崩溃", "未捕获异常", e);
                } catch (Throwable ignored) {
                }
                if (old != null) old.uncaughtException(t, e);
            }
        });
    }

    private static void save(Context ctx, Throwable e) {
        try {
            StringWriter sw = new StringWriter();
            PrintWriter pw = new PrintWriter(sw);
            pw.println(e.getClass().getName() + ": " + e.getMessage());
            e.printStackTrace(pw);
            pw.flush();
            String full = sw.toString();
            String head = full.length() > 1400 ? full.substring(0, 1400) : full;
            File f = new File(ctx.getFilesDir(), FILE_NAME);
            FileOutputStream fos = new FileOutputStream(f);
            fos.write(head.getBytes("UTF-8"));
            fos.flush();
            fos.close();
        } catch (Throwable ignored) {
        }
    }

    public static String readLast(Context ctx) {
        try {
            File f = new File(ctx.getFilesDir(), FILE_NAME);
            if (!f.exists() || f.length() == 0) return null;
            java.util.Scanner sc = new java.util.Scanner(f, "UTF-8");
            StringBuilder sb = new StringBuilder();
            while (sc.hasNextLine()) sb.append(sc.nextLine()).append('\n');
            sc.close();
            return sb.toString();
        } catch (Throwable th) {
            return null;
        }
    }

    public static void clear(Context ctx) {
        try {
            File f = new File(ctx.getFilesDir(), FILE_NAME);
            if (f.exists()) f.delete();
        } catch (Throwable ignored) {
        }
    }
}
