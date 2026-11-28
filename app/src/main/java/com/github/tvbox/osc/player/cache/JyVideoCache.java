package com.github.tvbox.osc.player.cache;

import androidx.media3.database.StandaloneDatabaseProvider;
import androidx.media3.datasource.cache.Cache;
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor;
import androidx.media3.datasource.cache.SimpleCache;

import com.github.tvbox.osc.base.App;
import com.github.tvbox.osc.util.JoyingLog;

import java.io.File;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 聚映 0.1.80c：Exo 播放缓存底座（进程内单例）。
 *
 * 设计要点：
 * 1. 同一目录只能有一个 SimpleCache 实例，否则会抛 "another SimpleCache instance uses the folder"，
 *    所以这里用双重检查 + 锁保证全局唯一。
 * 2. 目录放 getExternalFilesDir("video-cache")，不放 externalCacheDir：
 *    JoyingCache.clearRuntimeCache() 会整个删掉 externalCacheDir，缓存会被「清缓存」误伤。
 * 3. LRU 4GB 上限，写满自动淘汰最旧，自用版不做可视化，先保证命中。
 */
public final class JyVideoCache {

    /** 缓存上限：4GB（自用版口径） */
    public static final long MAX_BYTES = 4096L * 1024L * 1024L;

    /** 上限：进程内只读一次，改设置下次启动才生效 */
    private static volatile long sMaxBytes = 0L;

    public static long maxBytes() {
        long v = sMaxBytes;
        if (v > 0) return v;
        try {
            int gb = com.orhanobut.hawk.Hawk.get(
                    com.github.tvbox.osc.util.HawkConfig.JY_CACHE_LIMIT_GB, 4);
            if (gb != 2 && gb != 4 && gb != 8) gb = 4;
            v = (long) gb * 1024L * 1024L * 1024L;
        } catch (Throwable th) {
            v = MAX_BYTES;
        }
        sMaxBytes = v;
        return v;
    }

    private static final ReentrantLock LOCK = new ReentrantLock();
    private static volatile Cache sCache;
    private static volatile File sCacheDir;

    private JyVideoCache() {
    }

    public static Cache get() {
        if (sCache == null) {
            LOCK.lock();
            try {
                if (sCache == null) {
                    File base = App.getInstance().getExternalFilesDir(null);
                    if (base == null) base = App.getInstance().getFilesDir();
                    File dir = new File(base, "video-cache");
                    sCacheDir = dir;
                    if (!dir.exists() && !dir.mkdirs()) {
                        JoyingLog.log("缓存", "目录创建失败 " + dir.getAbsolutePath());
                    }
                    sCache = new SimpleCache(dir,
                            new LeastRecentlyUsedCacheEvictor(maxBytes()),
                            new StandaloneDatabaseProvider(App.getInstance()));
                    JoyingLog.log("缓存", "SimpleCache 就绪 上限=" + (maxBytes() / 1024 / 1024) + "MB 目录=" + dir.getAbsolutePath());
                }
            } catch (Throwable th) {
                JoyingLog.error("缓存", "SimpleCache 初始化失败", th);
                throw new RuntimeException(th);
            } finally {
                LOCK.unlock();
            }
        }
        return sCache;
    }

    /** 清空整个播放缓存；没有播放时调用最安全 */
    public static void clear() {
        LOCK.lock();
        try {
            Cache c = sCache;
            if (c instanceof SimpleCache) {
                if (c != null) c.release();
                if (sCacheDir != null) {
                    SimpleCache.delete(sCacheDir, new StandaloneDatabaseProvider(App.getInstance()));
                }
            }
            sCache = null;
        } catch (Throwable th) {
            JoyingLog.error("缓存", "清理播放缓存失败", th);
        } finally {
            LOCK.unlock();
        }
    }

    /**
     * 聚映 0.1.80l：改缓存上限。
     * 已用为 0 时立刻重建 SimpleCache，新上限当前生效；
     * 已有缓存时保留数据，返回 false 表示要等下次启动。
     */
    public static boolean setLimitGb(int gb) {
        if (gb != 2 && gb != 4 && gb != 8) return false;
        long cur = maxBytes();
        long used = 0;
        Cache c0 = sCache;
        if (c0 != null) {
            try {
                used = c0.getCacheSpace();
            } catch (Throwable ignored) {
            }
        }
        boolean now = used <= 0;
        try {
            com.orhanobut.hawk.Hawk.put(
                    com.github.tvbox.osc.util.HawkConfig.JY_CACHE_LIMIT_GB, gb);
        } catch (Throwable ignored) {
        }
        if (now) {
            LOCK.lock();
            try {
                if (sCache != null) {
                    try {
                        sCache.release();
                    } catch (Throwable ignored) {
                    }
                    sCache = null;
                }
                sMaxBytes = (long) gb * 1024L * 1024L * 1024L;
            } finally {
                LOCK.unlock();
            }
            try {
                get();
            } catch (Throwable th) {
                JoyingLog.error("缓存", "重建缓存失败", th);
            }
        }
        JoyingLog.log("缓存", "缓存上限 " + (cur / 1024 / 1024) + "MB→" + gb + "GB "
                + (now ? "立即生效" : "已有缓存，下次启动生效"));
        return now;
    }

    /** 已用字节；失败返回 0，不抛给调用方 */
    public static long usedBytes() {
        try {
            return get().getCacheSpace();
        } catch (Throwable th) {
            return 0;
        }
    }

    /** 剩余可用字节（按上限算，不是按磁盘） */
    public static long freeBytes() {
        return Math.max(0, maxBytes() - usedBytes());
    }

    public static String describe() {
        return (usedBytes() / 1024 / 1024) + "MB / " + (maxBytes() / 1024 / 1024) + "MB";
    }
}
