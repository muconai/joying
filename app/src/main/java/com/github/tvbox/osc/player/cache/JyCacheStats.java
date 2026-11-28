package com.github.tvbox.osc.player.cache;

import java.util.concurrent.atomic.AtomicLong;

/**
 * 0.1.80r：播放侧「到底有没有吃到缓存」的计数器。
 * <p>
 * CacheDataSource 每次读完一个请求会回调 onCachedBytesRead(cacheSizeBytes, cachedBytesRead)：
 * cachedBytesRead <= 0 说明这次读**一个字节都没从缓存里拿到**，即整段回源。
 * 这是判断「灰条显示已缓存、其实还在回源」最直接的证据，不再靠猜。
 */
public final class JyCacheStats {

    private static final AtomicLong sHitBytes = new AtomicLong();
    private static final AtomicLong sRequests = new AtomicLong();
    private static final AtomicLong sMissRequests = new AtomicLong();
    private static final AtomicLong sIgnored = new AtomicLong();
    private static final AtomicLong sSeekMissBase = new AtomicLong();

    private JyCacheStats() {
    }

    public static void onRead(long cachedBytesRead) {
        sRequests.incrementAndGet();
        if (cachedBytesRead <= 0L) {
            sMissRequests.incrementAndGet();
        } else {
            sHitBytes.addAndGet(cachedBytesRead);
        }
    }

    public static void onIgnored() {
        sIgnored.incrementAndGet();
    }

    /** seek 开始时打个基准，之后的「回源」计数就是这次 seek 造成的 */
    public static void markSeek() {
        sSeekMissBase.set(sMissRequests.get());
    }

    public static long missesSinceSeek() {
        return Math.max(0L, sMissRequests.get() - sSeekMissBase.get());
    }

    public static long missRequests() {
        return sMissRequests.get();
    }

    public static long hitMegabytes() {
        return sHitBytes.get() / (1024L * 1024L);
    }

    /** 一条可以直接进日志的摘要 */
    public static String line() {
        return "缓存读 命中=" + hitMegabytes() + "MB 请求=" + sRequests.get()
                + " 回源=" + sMissRequests.get()
                + (sIgnored.get() > 0 ? " 忽略缓存=" + sIgnored.get() : "");
    }
}
