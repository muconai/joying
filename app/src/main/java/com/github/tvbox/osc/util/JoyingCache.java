package com.github.tvbox.osc.util;

import android.content.Context;

import java.io.File;

/**
 * 聚映：源相关缓存统一清理（配置下载缓存 / 图片缓存 / spider csp 解析器缓存）
 * 首次导入订阅源、或首页一直转圈时使用。
 */
public class JoyingCache {

    /** 只清运行期数据缓存（图片/接口响应），保留已下载的配置与 csp 内核，重载时可直接复用 */
    public static void clearRuntimeCache(Context ctx) {
        if (ctx == null) return;
        try {
            FileUtils.recursiveDelete(ctx.getCacheDir());
        } catch (Throwable ignored) {
        }
        try {
            File ext = ctx.getExternalCacheDir();
            if (ext != null) FileUtils.recursiveDelete(ext);
        } catch (Throwable ignored) {
        }
    }

    public static void clearSourceCache(Context ctx) {
        if (ctx == null) return;
        try {
            FileUtils.recursiveDelete(ctx.getCacheDir());
        } catch (Throwable ignored) {
        }
        try {
            File ext = ctx.getExternalCacheDir();
            if (ext != null) FileUtils.recursiveDelete(ext);
        } catch (Throwable ignored) {
        }
        try {
            File cspDir = new File(FileUtils.getFilePath() + "/csp/");
            if (cspDir.exists()) FileUtils.recursiveDelete(cspDir);
        } catch (Throwable ignored) {
        }
    }
}
