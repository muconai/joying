package com.github.tvbox.osc.player.cache;

import android.content.Context;
import android.net.Uri;

import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.cache.Cache;
import androidx.media3.datasource.cache.CacheDataSource;
import androidx.media3.datasource.cache.CacheKeyFactory;
import androidx.media3.datasource.cache.CacheSpan;
import androidx.media3.datasource.cache.CacheWriter;

import com.github.tvbox.osc.util.JoyingLog;
import com.google.androidx.media3.exoplayer.ext.okhttp.OkHttpDataSource;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import xyz.doikki.videoplayer.exo.ExoMediaSourceHelper;

/**
 * 聚映 0.1.80c：HLS 分片预取器。
 *
 * 参考聚映 0.6.29 的实现：3 路 CacheWriter 分片预取，任务顺序「当前 → 往后 → 回头补前面」，
 * 水位节流（缓冲中 / <10s → 0 路，10–30s → 1 路，>30s → 3 路），换集时靠 cancelAll 整体取消。
 *
 * 只做 VOD：播放列表不含 #EXT-X-ENDLIST 时视为直播，不预取（否则缓存无限增长）。
 */
public final class JyHlsPrefetcher {

    public interface PositionProvider {
        long positionMs();

        /** 播放器缓冲领先播放头的毫秒数；返回负数表示未知 */
        long bufferedAheadMs();

        boolean playing();

        /** 用户是否处于「想播」状态；暂停后为 false，可全速预取 */
        boolean playWhenReady();
    }

    /** 整集预取并发：默认 6 路，可在「缓存与下载」里改成 3/4/8 */
    private static final int PREFETCH_WORKERS = 6;

    /** 自动模式上限：不再卡 8 路 */
    private static final int AUTO_MAX = 10;
    private static final int AUTO_START = 4;

    /** 返回 -1 表示自动；否则固定路数（1–16） */
    private static int workersFromSetting() {
        try {
            int n = com.orhanobut.hawk.Hawk.get(
                    com.github.tvbox.osc.util.HawkConfig.JY_CACHE_WORKERS, -1);
            if (n <= 0) return -1;
            return Math.min(n, AUTO_MAX);
        } catch (Throwable th) {
            return -1;
        }
    }

    private static boolean pauseFullSpeed() {
        try {
            return com.orhanobut.hawk.Hawk.get(
                    com.github.tvbox.osc.util.HawkConfig.JY_PAUSE_FULL, true);
        } catch (Throwable th) {
            return true;
        }
    }
    /** 阶梯：<10s 停手并掐断在下的分片；10–20s 1 路；20–35s 3 路；>35s 6 路 */
    private static final long LEVEL_LOW_MS = 10_000L;
    private static final long LEVEL_MID_MS = 20_000L;
    private static final long LEVEL_HIGH_MS = 35_000L;
    private static final long CHECK_MS = 200L;
    /** 下一集前缀预取的默认时长：前 5 分钟 */
    public static final long PREFIX_MS = 300_000L;
    /** 0.1.80r：预取窗口。只排「播放头+已缓冲」之后 120 秒，跟着播放滚动，
     * 不再一次排 630 片把带宽全占死（FongMi 那边只排 10 秒，我们留足余量） */
    private static final long WINDOW_MS = 120_000L;

    private static final Object CURRENT_LOCK = new Object();
    private static final List<JyHlsPrefetcher> sInstances = new ArrayList<>();

    private final Context appCtx;
    private final String playlistUrl;
    /** 这一集（或下一集前缀）的缓存命名空间，用来和 PlayFragment 播放端对齐键 */
    private final String namespace;
    private final Map<String, String> headers;
    private final PositionProvider provider;
    private final OkHttpClient client;
    private final String userAgent;

    private final AtomicBoolean cancelled = new AtomicBoolean(false);
    private final Object gate = new Object();
    private final Deque<String> queue = new ArrayDeque<>();
    private final List<CacheWriter> writers = new ArrayList<>();
    private int active = 0;
    private volatile int lastAllowed = -1;
    private long startedAt = 0;
    private int totalSegments = 0;
    /** 整集全部分片地址（去重），用于算真实缓存进度 */
    private final List<String> allSegUris = new ArrayList<>();
    private final java.util.Set<String> cachedSegUris = new java.util.HashSet<>();
    private volatile int cachePercent = 0;
    /** 从播放头往后「完整且连续」到的下标（不含），灰条只画到这里 */
    private volatile int contiguousEnd = 0;
    /** 被掐断后重下的分片数，只用来看浪费比例 */
    private final java.util.concurrent.atomic.AtomicInteger redoSegments =
            new java.util.concurrent.atomic.AtomicInteger(0);
    /** 当前集全部分片（带时长），用于按播放位置定起点 */
    private volatile List<Seg> segList = new ArrayList<>();
    /** 起点分片下标：进度只统计从这里往后 */
    private volatile int baseIndex = 0;
    /** 上一次排队时因为「已在盘上」而跳过的片数，只用于日志 */
    private volatile int pendingSkipped = 0;
    /** 当前队列覆盖的分片区间（闭区间索引），用于滚动式补片 */
    private volatile int windowFromIdx = 0;
    private volatile int windowToIdx = 0;
    private final java.util.concurrent.atomic.AtomicBoolean finishLogged =
            new java.util.concurrent.atomic.AtomicBoolean(false);
    private final java.util.concurrent.atomic.AtomicInteger doneSegments =
            new java.util.concurrent.atomic.AtomicInteger(0);
    /** 0.1.80n：分片到底走了缓存还是网络，用来验证键是否对齐 */
    private final java.util.concurrent.atomic.AtomicInteger hitSegments =
            new java.util.concurrent.atomic.AtomicInteger(0);
    private final java.util.concurrent.atomic.AtomicInteger netSegments =
            new java.util.concurrent.atomic.AtomicInteger(0);
    private final java.util.concurrent.atomic.AtomicInteger failedSegments =
            new java.util.concurrent.atomic.AtomicInteger(0);
    private volatile long lastActivityMs = System.currentTimeMillis();
    /** 最近一次读到的缓冲领先量（快照值），给「真饿死才掐断」用 */
    private volatile long lastAheadMs = -1L;
    /** 拖动后给播放让路的截止时间，期间 0 路 */
    private volatile long suspendUntilMs = 0L;
    /** 自动并发：当前实际路数、样本窗口、上一轮平均单片耗时 */
    private final boolean autoMode;
    private volatile int autoWorkers = AUTO_START;
    private final java.util.ArrayDeque<Long> tuneSamples = new java.util.ArrayDeque<>();
    private long tuneBaselineMs = 0L;
    private int tuneFails = 0;
    private long tuneCooldownUntil = 0L;
    /** >0 表示只预取该时间点之前的分片（下一集前缀模式） */
    private final long prefixLimitMs;
    private final int maxWorkers;

    private JyHlsPrefetcher(Context ctx, String playlistUrl, Map<String, String> headers, PositionProvider provider,
                            long prefixLimitMs, int maxWorkers, String namespace) {
        this.namespace = namespace;
        this.prefixLimitMs = prefixLimitMs;
        this.autoMode = maxWorkers <= 0;
        this.maxWorkers = this.autoMode ? AUTO_MAX : maxWorkers;
        this.appCtx = ctx.getApplicationContext();
        this.playlistUrl = playlistUrl;
        this.headers = headers == null ? new HashMap<String, String>() : new HashMap<>(headers);
        this.provider = provider;
        OkHttpClient c = null;
        String ua = "okhttp/3.15";
        try {
            ExoMediaSourceHelper helper = ExoMediaSourceHelper.getInstance(ctx);
            c = helper.getOkClient();
            ua = helper.getUserAgent();
        } catch (Throwable ignored) {
        }
        // 预取用独立 Dispatcher，避免和播放请求抢 OkHttp 的 5 个并发槽
        OkHttpClient base = c == null ? new OkHttpClient() : c;
        okhttp3.Dispatcher dispatcher = new okhttp3.Dispatcher();
        // 自动模式最多 16 路并发，同域槽位必须跟上，否则 >8 会被 OkHttp 排队
        dispatcher.setMaxRequests(48);
        dispatcher.setMaxRequestsPerHost(8);
        this.client = base.newBuilder().dispatcher(dispatcher).build();
        this.userAgent = ua;
    }

    /** 当前播放集的真实缓存百分比（0–100）；没有预取实例时返回 0 */
    public static int currentCachePercent() {
        synchronized (CURRENT_LOCK) {
            for (JyHlsPrefetcher f : sInstances) {
                if (f != null && f.prefixLimitMs <= 0) return f.cachePercent;
            }
        }
        return 0;
    }

    /**
     * 诊断用：给定时间点，那一片在盘上还是得回源。
     * 只读，不触发下载。
     */
    public static String cachedStateAt(long posMs) {
        synchronized (CURRENT_LOCK) {
            for (JyHlsPrefetcher f : sInstances) {
                if (f == null || f.prefixLimitMs > 0) continue;
                try {
                    List<Seg> segs = f.segList;
                    if (segs.isEmpty()) return "未知";
                    int idx = indexForPosition(segs, Math.max(0, posMs));
                    String uri = segs.get(idx).uri;
                    String key = JyCacheKeyFactory.buildKeyFor(uri, f.namespace);
                    java.util.NavigableSet<CacheSpan> spans = JyVideoCache.get().getCachedSpans(key);
                    if (spans == null || spans.isEmpty()) return "缺失";
                    for (CacheSpan sp : spans) {
                        if (sp.isCached) return "完整";
                    }
                    return "半成品";
                } catch (Throwable th) {
                    return "未知";
                }
            }
        }
        return "未知";
    }

    /** 换集/退出时调用：立刻停掉全部预取（含下一集前缀） */
    public static void cancelAll() {
        List<JyHlsPrefetcher> list;
        synchronized (CURRENT_LOCK) {
            list = new ArrayList<>(sInstances);
            sInstances.clear();
        }
        for (JyHlsPrefetcher f : list) {
            if (f != null) f.cancel();
        }
    }

    /** 当前集：整集预取，3 路 */
    public static void start(Context ctx, String playlistUrl, Map<String, String> headers, PositionProvider provider) {
        start(ctx, playlistUrl, headers, provider, 0L, workersFromSetting(),
                JyCacheKeyFactory.currentNamespace());
    }

    /** 下一集：只预取前 prefixMs 毫秒，2 路（让出带宽给当前集） */
    public static void startPrefix(Context ctx, String playlistUrl, Map<String, String> headers,
                                   PositionProvider provider, long prefixMs) {
        startPrefix(ctx, playlistUrl, headers, provider, prefixMs, JyCacheKeyFactory.currentNamespace());
    }

    /** 下一集前缀：必须带上「下一集自己的」命名空间，否则和当前集的键撞车 */
    public static void startPrefix(Context ctx, String playlistUrl, Map<String, String> headers,
                                   PositionProvider provider, long prefixMs, String namespace) {
        start(ctx, playlistUrl, headers, provider, prefixMs, 2, namespace);
    }

    private static void start(Context ctx, String playlistUrl, Map<String, String> headers,
                              PositionProvider provider, long prefixMs, int maxWorkers, String namespace) {
        if (playlistUrl == null || !playlistUrl.startsWith("http")) return;
        // 同一地址只保留一个实例，避免重复下载
        synchronized (CURRENT_LOCK) {
            for (int i = sInstances.size() - 1; i >= 0; i--) {
                JyHlsPrefetcher f = sInstances.get(i);
                if (f != null && playlistUrl.equals(f.playlistUrl)) {
                    sInstances.remove(i);
                    f.cancel();
                }
            }
        }
        JyHlsPrefetcher f = new JyHlsPrefetcher(ctx, playlistUrl, headers, provider, prefixMs,
                maxWorkers, namespace);
        synchronized (CURRENT_LOCK) {
            sInstances.add(f);
        }
        f.run();
    }

    private void cancel() {
        cancelled.set(true);
        synchronized (writers) {
            for (CacheWriter w : writers) {
                try {
                    w.cancel();
                } catch (Throwable ignored) {
                }
            }
            writers.clear();
        }
        synchronized (gate) {
            gate.notifyAll();
        }
    }

    /** 0.1.80q：把播放列表本身也写进缓存，seek 后 Exo 重载列表就不用回源 */
    private void cachePlaylistQuietly() {
        try {
            if (namespace == null || namespace.isEmpty()) return;
            String key = JyCacheKeyFactory.buildKeyFor(playlistUrl, namespace);
            java.util.NavigableSet<CacheSpan> spans = JyVideoCache.get().getCachedSpans(key);
            boolean complete = false;
            if (spans != null) {
                for (CacheSpan sp : spans) {
                    if (sp.isCached) {
                        complete = true;
                        break;
                    }
                }
            }
            if (complete) return;
            DataSource.Factory upstream = new DefaultDataSource.Factory(appCtx,
                    new OkHttpDataSource.Factory(client)
                            .setUserAgent(userAgent)
                            .setDefaultRequestProperties(headers));
            CacheDataSource cds = new CacheDataSource.Factory()
                    .setCache(JyVideoCache.get())
                    .setUpstreamDataSourceFactory(upstream)
                    .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                    .setCacheKeyFactory(JyCacheKeyFactory.INSTANCE)
                    .createDataSource();
            DataSpec spec = new DataSpec.Builder().setUri(Uri.parse(playlistUrl)).setKey(key).build();
            new CacheWriter(cds, spec, new byte[32 * 1024], null).cache();
            JoyingLog.log("缓存", "播放列表已存进缓存 键=" + key);
        } catch (Throwable th) {
            JoyingLog.log("缓存", "播放列表缓存失败 " + th);
        }
    }

    private void run() {
        startedAt = System.currentTimeMillis();
        startMonitor();
        startSeekWatch();
        Thread prepare = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    List<Seg> segs = fetchAndParse();
                    if (cancelled.get() || segs.isEmpty()) return;
                    if (prefixLimitMs <= 0) cachePlaylistQuietly();
                    buildQueue(segs);
                    JoyingLog.log("缓存", "预取启动 分片=" + segs.size() + " 首任务=" + queue.size()
                            + " 模式=" + (prefixLimitMs > 0 ? "前缀" : "整集")
                            + " 并发上限=" + (autoMode ? ("自动(起" + AUTO_START + ",封顶" + AUTO_MAX + ")") : String.valueOf(maxWorkers))
                            + " 起播位置=" + safePosition() + "ms");
                    for (int i = 0; i < maxWorkers; i++) {
                        Thread w = new Thread(new Worker(), "jy-hls-prefetch-" + i);
                        w.setDaemon(true);
                        w.start();
                    }
                } catch (Throwable th) {
                    JoyingLog.error("缓存", "预取准备失败", th);
                }
            }
        }, "jy-hls-prepare");
        prepare.setDaemon(true);
        prepare.start();
    }

    private long safePosition() {
        try {
            return provider == null ? 0 : provider.positionMs();
        } catch (Throwable th) {
            return 0;
        }
    }

    /**
     * 自动并发：按最近 16 片的平均耗时做增减。
     * 变快 → 加 1 路（封顶 16）；变慢或失败多 → 退 1 路并冷静 30 秒。
     */
    private void auditSegment(boolean ok, long costMs) {
        if (!autoMode || prefixLimitMs > 0) return;
        int cur = autoWorkers;
        try {
            synchronized (tuneSamples) {
                if (!ok) tuneFails++;
                tuneSamples.addLast(Math.max(1L, costMs));
                while (tuneSamples.size() > 16) tuneSamples.pollFirst();
                if (tuneSamples.size() < 8) return;
                long sum = 0;
                for (Long v : tuneSamples) sum += v;
                long avg = sum / tuneSamples.size();
                long now = System.currentTimeMillis();
                if (tuneFails >= 6) {
                    tuneFails = 0;
                    if (autoWorkers > 2) {
                        autoWorkers--;
                        tuneBaselineMs = avg;
                        JoyingLog.log("缓存", "自动并发 失败过多 " + cur + "→" + autoWorkers + " 路 平均单片=" + avg + "ms");
                    }
                    tuneCooldownUntil = now + 20_000L;
                    return;
                }
                if (tuneBaselineMs <= 0L) {
                    tuneBaselineMs = avg;
                    return;
                }
                // 冷静期：只缓慢修正基线，不做加减路
                if (now < tuneCooldownUntil) {
                    tuneBaselineMs = (tuneBaselineMs * 3 + avg) / 4;
                    return;
                }
                // 吞吐：用「片/秒」= 1000/avg，改善 ≥10% 才加分，恶化 ≥25% 才退分
                double speed = 1000.0 / avg;
                double base = 1000.0 / tuneBaselineMs;
                if (speed >= base * 1.10 && autoWorkers < AUTO_MAX) {
                    autoWorkers++;
                    tuneBaselineMs = avg;
                    tuneCooldownUntil = now + 10_000L;   // 加完先观察 10 秒，破棘轮
                    JoyingLog.log("缓存", "自动并发 提速 " + cur + "→" + autoWorkers + " 路 平均单片=" + avg + "ms");
                } else if (speed <= base * 0.75 && autoWorkers > 1) {
                    autoWorkers--;
                    tuneBaselineMs = avg;
                    tuneCooldownUntil = now + 20_000L;
                    JoyingLog.log("缓存", "自动并发 变慢 " + cur + "→" + autoWorkers + " 路 平均单片=" + avg + "ms");
                } else {
                    // 稳定区：基线缓慢跟随，避免旧基线把后面的正常波动误判成提速
                    tuneBaselineMs = (tuneBaselineMs * 2 + avg) / 3;
                }
                tuneFails = 0;
            }
        } catch (Throwable ignored) {
        }
    }

    private int effectiveCap() {
        return autoMode ? Math.max(1, Math.min(AUTO_MAX, autoWorkers)) : maxWorkers;
    }

    private int allowedWorkers() {
        int cap = effectiveCap();
        if (provider == null) return cap;
        if (System.currentTimeMillis() < suspendUntilMs) return 0;
        try {
            boolean wantPlay = provider.playWhenReady();
            // 用户暂停/切后台：播放不占带宽，直接全速
            if (!wantPlay) return maxWorkers;
            long ahead = provider.bufferedAheadMs();
            lastAheadMs = ahead;
            if (ahead < 0) return 1;
            // 0.1.80n：缓冲 5–10s 不再一刀切停手，给 1 路把队排起来，起播更快进入状态
            // 0.1.80p：缓冲见底时给 1 路。播放器在单连接顺序读当前片，
            // 这一路在后面几片并行拖，CDN 限速时能把缓冲爬坡速度拉起来（队列已跳过前 2 片，不重复下）。
            if (!provider.playing() || ahead < 5_000L) return Math.min(1, cap);
            if (ahead < LEVEL_LOW_MS) return Math.min(1, cap);
            if (ahead < LEVEL_MID_MS) return Math.min(2, cap);
            if (ahead < LEVEL_HIGH_MS) return Math.min(4, cap);
            return cap;
        } catch (Throwable th) {
            return 1;
        }
    }

    /** 紧急让路：把正在下载的分片直接掐断，把带宽立刻还给播放 */
    private void cancelActiveWriters() {
        synchronized (writers) {
            for (CacheWriter w : writers) {
                try {
                    w.cancel();
                } catch (Throwable ignored) {
                }
            }
            writers.clear();
        }
    }

    // ------------------------------------------------------------------ playlist

    private static final class Seg {
        final String uri;
        final long startMs;
        final long durMs;

        Seg(String uri, long startMs, long durMs) {
            this.uri = uri;
            this.startMs = startMs;
            this.durMs = durMs;
        }
    }

    private List<Seg> fetchAndParse() throws Exception {
        Request.Builder rb = new Request.Builder().url(playlistUrl);
        if (userAgent != null) rb.header("User-Agent", userAgent);
        for (Map.Entry<String, String> e : headers.entrySet()) {
            if (e.getKey() == null || e.getValue() == null) continue;
            if ("User-Agent".equalsIgnoreCase(e.getKey())) continue;
            rb.header(e.getKey(), e.getValue());
        }
        Response resp = client.newCall(rb.build()).execute();
        if (!resp.isSuccessful()) throw new IOExceptionCompat("playlist http " + resp.code());
        ResponseBody body = resp.body();
        if (body == null) throw new IOExceptionCompat("playlist empty body");
        StringBuilder sb = new StringBuilder();
        InputStream is = body.byteStream();
        BufferedReader br = new BufferedReader(new InputStreamReader(is, "UTF-8"));
        String line;
        while ((line = br.readLine()) != null) sb.append(line).append('\n');
        br.close();
        resp.close();
        return parse(sb.toString());
    }

    private static final class IOExceptionCompat extends Exception {
        IOExceptionCompat(String m) {
            super(m);
        }
    }

    private List<Seg> parse(String text) {
        List<Seg> segs = new ArrayList<>();
        boolean endList = false;
        String pendingMap = null;
        boolean encrypted = false;
        double pendingDur = 0;

        String[] lines = text.split("\n");
        for (String raw : lines) {
            String l = raw == null ? "" : raw.trim();
            if (l.isEmpty()) continue;
            if (l.startsWith("#EXT-X-ENDLIST")) {
                endList = true;
                continue;
            }
            if (l.startsWith("#EXT-X-MAP")) {
                String v = attr(l, "URI");
                if (v != null) pendingMap = resolve(v);
                continue;
            }
            if (l.startsWith("#EXT-X-KEY")) {
                String method = attr(l, "METHOD");
                if (method != null && !"NONE".equalsIgnoreCase(method)) encrypted = true;
                continue;
            }
            if (l.startsWith("#EXTINF")) {
                try {
                    String v = l.substring("#EXTINF:".length());
                    int comma = v.indexOf(',');
                    if (comma > 0) v = v.substring(0, comma);
                    pendingDur = Double.parseDouble(v.trim());
                } catch (Throwable th) {
                    pendingDur = 0;
                }
                continue;
            }
            if (l.startsWith("#")) continue;
            // 分片地址
            long startMs = segs.size() == 0 ? 0 : segs.get(segs.size() - 1).startMs + segs.get(segs.size() - 1).durMs;
            long durMs = (long) (pendingDur * 1000);
            segs.add(new Seg(resolve(l), startMs, durMs));
            pendingDur = 0;
        }

        if (!endList) {
            JoyingLog.log("缓存", "非点播列表（无 #EXT-X-ENDLIST），跳过预取");
            return new ArrayList<>();
        }
        if (pendingMap != null) {
            segs.add(0, new Seg(pendingMap, 0, 0));
        }
        JoyingLog.log("缓存", "播放列表解析 分片=" + segs.size() + " 加密=" + encrypted);
        return segs;
    }

    private static String attr(String line, String key) {
        int i = line.indexOf(key + "=\"");
        if (i < 0) return null;
        int s = i + key.length() + 2;
        int e = line.indexOf('"', s);
        if (e < 0) return null;
        return line.substring(s, e);
    }

    private String resolve(String segUri) {
        try {
            return new URI(playlistUrl).resolve(segUri).toString();
        } catch (Throwable th) {
            return segUri;
        }
    }

    private void buildQueue(List<Seg> segs) {
        segList = segs;
        allSegUris.clear();
        allSegUris.addAll(distinctUris(segs));
        if (prefixLimitMs > 0) {
            synchronized (queue) {
                queue.clear();
                for (Seg s : segs) {
                    if (s.startMs >= prefixLimitMs) break;
                    queue.addLast(s.uri);
                }
                totalSegments = queue.size();
                doneSegments.set(0);
                finishLogged.set(false);
                JoyingLog.log("缓存", "下一集前缀开始 前" + (prefixLimitMs / 1000) + "秒 共" + queue.size() + "片");
            }
            return;
        }
        long pos = safePosition();
        int playIdx = indexForPosition(segs, pos);
        long ahead = 0L;
        try {
            ahead = provider == null ? 0L : provider.bufferedAheadMs();
        } catch (Throwable ignored) {
        }
        baseIndex = playIdx;
        scanCachedSegments();
        // 0.1.80r：播放器自己会把「播放头 → 缓冲末尾」的分片下下来并写进缓存，
        // 预取从缓冲末尾接上去，避免同一片被下两遍（这是之前吞吐只有 2 倍速的主因）
        int queueFrom = Math.max(playIdx, indexForPosition(segs, pos + Math.max(0L, ahead)));
        enqueueFrom(queueFrom, playIdx);
        String first = "";
        try {
            String u = allSegUris.isEmpty() ? "" : allSegUris.get(0);
            int cut = u.indexOf('?');
            first = cut > 0 ? u.substring(0, cut) : u;
        } catch (Throwable ignored) {
        }
        int posPercent = allSegUris.isEmpty() ? 0 : baseIndex * 100 / allSegUris.size();
        JoyingLog.log("缓存", "队列起点 位置=" + (pos / 1000) + "s 起始分片=" + baseIndex
                + " 队列=" + windowFromIdx + ".." + windowToIdx
                + " 进度位置=" + posPercent + "% 已存=" + cachePercent + "% 待下=" + totalSegments
                + " 命名空间=" + (namespace == null ? "无" : namespace)
                + " 首片=" + first);
    }

    /** 从 from 起，往后数 WINDOW_MS 覆盖到第几片（返回 exclusive 上界） */
    private static int windowEndIndex(List<Seg> segs, int from) {
        if (segs.isEmpty()) return 0;
        int i = Math.max(0, Math.min(from, segs.size() - 1));
        long limit = segs.get(i).startMs + WINDOW_MS;
        int j = i;
        while (j < segs.size() && segs.get(j).startMs < limit) j++;
        return Math.max(i + 1, j);
    }

    /**
     * 0.1.80r：窗口跟着播放头滚。播放推进后，把窗口尾部新露出来的分片追加到队尾，
     * 不清队列、不动在途，避免又走回「每次拖动重来一遍」。
     */
    private void maybeExtendWindow() {
        try {
            if (prefixLimitMs > 0 || provider == null) return;
            List<Seg> segs = segList;
            if (segs.isEmpty()) return;
            long pos = provider.positionMs();
            long ahead = Math.max(0L, provider.bufferedAheadMs());
            int frontier = indexForPosition(segs, pos + ahead);
            int wantTo = Math.max(windowToIdx, windowEndIndex(segs, frontier) - 1);
            if (wantTo <= windowToIdx) return;
            int added = 0;
            int from = Math.max(windowToIdx + 1, frontier);
            synchronized (queue) {
                for (int i = from; i <= wantTo && i < segs.size(); i++) {
                    String u = segs.get(i).uri;
                    if (completeCached(u)) continue;
                    queue.addLast(u);
                    added++;
                }
                totalSegments += added;
                windowToIdx = wantTo;
            }
            if (added > 0) {
                JoyingLog.log("缓存", "窗口滚动 前沿=" + ((pos + ahead) / 1000) + "s"
                        + " 窗口=" + (segs.get(Math.min(windowFromIdx, segs.size() - 1)).startMs / 1000)
                        + "s.." + (segs.get(Math.min(windowToIdx, segs.size() - 1)).startMs / 1000) + "s"
                        + " 新增=" + added + "片 队列=" + queue.size()
                        + " 整集已存=" + cachePercent + "%");
            }
        } catch (Throwable ignored) {
        }
    }

    private static int indexForPosition(List<Seg> segs, long pos) {
        int cur = 0;
        for (int i = 0; i < segs.size(); i++) {
            Seg s = segs.get(i);
            if (s.durMs > 0 && s.startMs + s.durMs > pos) {
                cur = i;
                break;
            }
            cur = i;
        }
        return cur;
    }

    /** 只排 start 往后，且跳过已经在盘上的分片；barIndex 用来画灰条（从播放头算） */
    private void enqueueFrom(int from) {
        enqueueFrom(from, from);
    }

    private void enqueueFrom(int from, int barIndex) {
        if (from < 0) from = 0;
        List<Seg> segs = segList;
        if (segs.isEmpty()) return;
        if (from >= segs.size()) from = segs.size() - 1;
        int to = windowEndIndex(segs, from);
        int skipped = 0;
        synchronized (queue) {
            queue.clear();
            for (int i = from; i < to; i++) {
                String u = segs.get(i).uri;
                if (completeCached(u)) {
                    skipped++;
                    continue;
                }
                queue.addLast(u);
            }
            totalSegments = queue.size();
            doneSegments.set(0);
            finishLogged.set(false);
            windowFromIdx = from;
            windowToIdx = Math.max(from, to - 1);
        }
        baseIndex = Math.max(0, barIndex);
        pendingSkipped = skipped;
        advanceContiguous();
        refreshPercent();
    }

    /** 灰条 = 播放头之后「完整且连续」的分片；遇到第一个没写满的片就停 */
    private void refreshPercent() {
        try {
            List<Seg> segs = segList;
            if (segs.isEmpty()) {
                cachePercent = 0;
                return;
            }
            int end = contiguousEnd < baseIndex ? baseIndex : contiguousEnd;
            cachePercent = Math.min(100, end * 100 / segs.size());
        } catch (Throwable ignored) {
        }
    }

    /** 用户拖动进度条：掐断在下的分片，从新位置重排队列 */
    private void rebaseTo(long pos) {
        try {
            List<Seg> segs = segList;
            if (segs.isEmpty()) return;
            int idx = indexForPosition(segs, pos);
            // 0.1.80p：手指小幅抖动别反复清队列，差 3 片以内不动
            if (Math.abs(idx - baseIndex) <= 3) return;
            // 0.1.80r：不再 cancel 在途分片。每拖一次掐掉 10 个在途下载 →
            // 111 次 InterruptedIOException、全部重连，是之前预取慢又费流的真正原因。
            // 只是把队列换到新位置，在途那几个（≤2 片/线程）自然下完。
            long ahead = 0L;
            try {
                ahead = provider == null ? 0L : provider.bufferedAheadMs();
            } catch (Throwable ignored) {
            }
            int queueFrom = Math.max(idx, indexForPosition(segs, pos + Math.max(0L, ahead)));
            baseIndex = idx;
            enqueueFrom(queueFrom, idx);
            doneSegments.set(0);
            finishLogged.set(false);
            int posPercent = allSegUris.isEmpty() ? 0 : idx * 100 / allSegUris.size();
            JoyingLog.log("缓存", "拖动重排 位置=" + (pos / 1000) + "s 起始分片=" + idx
                    + " 缓冲前沿=" + ((pos + Math.max(0L, ahead)) / 1000) + "s"
                    + " 队列起=" + windowFromIdx + " 队列止=" + windowToIdx
                    + " 待下=" + totalSegments + " 已跳过=" + pendingSkipped
                    + " 整集已存=" + cachePercent + "%"
                    + " 位置进度=" + posPercent + "%");
        } catch (Throwable th) {
            JoyingLog.log("缓存", "拖动重排失败 " + th);
        }
    }

    private static List<String> distinctUris(List<Seg> segs) {
        List<String> list = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (Seg s : segs) {
            if (s != null && s.uri != null && seen.add(s.uri)) list.add(s.uri);
        }
        return list;
    }

    /** 启动时扫一遍 SimpleCache：只统计整片，半成品不算（0.1.80q） */
    private void scanCachedSegments() {
        try {
            cachedSegUris.clear();
            int complete = 0;
            int partialOnly = 0;
            for (String u : allSegUris) {
                try {
                    if (completeCached(u)) {
                        cachedSegUris.add(u);
                        complete++;
                    } else {
                        String key = JyCacheKeyFactory.buildKeyFor(u, namespace);
                        java.util.NavigableSet<CacheSpan> spans = JyVideoCache.get().getCachedSpans(key);
                        if (spans != null && !spans.isEmpty()) partialOnly++;
                    }
                } catch (Throwable ignored) {
                }
            }
            advanceContiguous();
            refreshPercent();
            JoyingLog.log("缓存", "缓存进度初始化 完整=" + complete + "/" + allSegUris.size()
                    + " 半成品=" + partialOnly + " 连续到=" + contiguousEnd
                    + "/" + allSegUris.size() + " 灰条=" + cachePercent + "%");
        } catch (Throwable th) {
            JoyingLog.log("缓存", "缓存进度初始化失败 " + th);
        }
    }

    /** 只有整片写满（CacheSpan.isCached）才算已缓存，半成品不算 */
    private boolean completeCached(String uri) {
        try {
            Cache cache = JyVideoCache.get();
            String key = JyCacheKeyFactory.buildKeyFor(uri, namespace);
            java.util.NavigableSet<CacheSpan> spans = cache.getCachedSpans(key);
            if (spans == null || spans.isEmpty()) return false;
            for (CacheSpan sp : spans) {
                if (sp.isCached) return true;
            }
            return false;
        } catch (Throwable th) {
            return false;
        }
    }

    /** 删掉半成品 span；返回 true 表示确实是「被掐断的半片」，需要重下 */
    private boolean removeIfPartial(String key) {
        try {
            Cache cache = JyVideoCache.get();
            java.util.NavigableSet<CacheSpan> spans = cache.getCachedSpans(key);
            if (spans == null || spans.isEmpty()) return false;
            CacheSpan partial = null;
            for (CacheSpan sp : spans) {
                if (sp.isCached) return false;      // 已经有整片，不动
                if (partial == null) partial = sp;
            }
            if (partial != null) cache.removeSpan(partial);
            return true;
        } catch (Throwable th) {
            return false;
        }
    }

    /** 从 baseIndex 往后推进「连续完整」边界 */
    private void advanceContiguous() {
        try {
            List<Seg> segs = segList;
            int i = Math.max(0, baseIndex);
            // baseIndex 之前的算时间轴位置，不需要校验
            while (i < segs.size() && completeCached(segs.get(i).uri)) i++;
            contiguousEnd = i;
        } catch (Throwable ignored) {
        }
    }

    private boolean queueEmpty() {
        synchronized (queue) {
            return queue.isEmpty();
        }
    }

    private void markCached(String uri) {
        try {
            boolean added;
            synchronized (cachedSegUris) {
                added = cachedSegUris.add(uri);
            }
            if (added) {
                List<Seg> segs = segList;
                if (contiguousEnd < segs.size() && uri.equals(segs.get(contiguousEnd).uri)) {
                    advanceContiguous();
                }
                refreshPercent();
            }
        } catch (Throwable ignored) {
        }
    }

    /** 每秒检查一次播放位置，发现拖动（跳变 >30s）就从新位置重排队列 */
    private void startSeekWatch() {
        if (prefixLimitMs > 0 || provider == null) return;
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                long last = provider.positionMs();
                while (!cancelled.get()) {
                    try {
                        Thread.sleep(1000L);
                    } catch (InterruptedException e) {
                        return;
                    }
                    if (cancelled.get()) return;
                    try {
                        long pos = provider.positionMs();
                        if (last > 0 && pos > 0 && Math.abs(pos - last) > 30_000L) {
                            rebaseTo(pos);
                        }
                        last = pos;
                    } catch (Throwable ignored) {
                    }
                }
            }
        }, "jy-prefetch-seekwatch");
        t.setDaemon(true);
        t.start();
    }

    /** 每 10 秒一条调度快照，用来区分「在让路」还是「源限速」 */
    private void startMonitor() {
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                // 整集 10 秒一条；下一集前缀 30 秒一条，避免两行日志互相干扰
                long interval = prefixLimitMs > 0 ? 30_000L : 10_000L;
                while (!cancelled.get()) {
                    try {
                        Thread.sleep(interval);
                    } catch (InterruptedException e) {
                        return;
                    }
                    if (cancelled.get()) return;
                    // 前缀实例做完就收工，避免每 30 秒一条「位置=0 想播=否」噪音
                    if (prefixLimitMs > 0 && active == 0 && queueEmpty()) return;
                    if (prefixLimitMs <= 0) {
                        // 播放器自己写进缓存的那几片不会回调 markCached，这里定期重算灰条
                        advanceContiguous();
                        refreshPercent();
                        maybeExtendWindow();
                    }
                    try {
                        long ahead = provider == null ? -1 : provider.bufferedAheadMs();
                        long pos = provider == null ? -1 : provider.positionMs();
                        boolean want = provider != null && provider.playWhenReady();
                        JoyingLog.log("缓存", "调度 允许=" + allowedWorkers()
                                + " 在跑=" + active
                                + " 缓冲=" + (ahead / 1000) + "s(原始" + ahead + "ms)"
                                + " 位置=" + (pos / 1000) + "s"
                                + " 想播=" + (want ? "是" : "否")
                                + " 进度=" + cachePercent + "%"
                                + " 完成=" + doneSegments.get() + "/" + totalSegments
                                + " 窗口=" + windowFromIdx + ".." + windowToIdx
                                + " " + com.github.tvbox.osc.player.cache.JyCacheStats.line()
                                + (prefixLimitMs > 0 ? " 模式=前缀" : "")
                                + (autoMode ? " 自动=" + autoWorkers + "路" : ""));
                    } catch (Throwable ignored) {
                    }
                }
            }
        }, "jy-prefetch-mon");
        t.setDaemon(true);
        t.start();
    }

    // ------------------------------------------------------------------ workers

    private final class Worker implements Runnable {
        @Override
        public void run() {
            CacheDataSource ds;
            try {
                DataSource.Factory upstream = new DefaultDataSource.Factory(appCtx,
                        new OkHttpDataSource.Factory(client)
                                .setUserAgent(userAgent)
                                .setDefaultRequestProperties(headers));
                ds = new CacheDataSource.Factory()
                        .setCache(JyVideoCache.get())
                        .setUpstreamDataSourceFactory(upstream)
                        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                        .createDataSource();
            } catch (Throwable th) {
                JoyingLog.error("缓存", "预取数据源创建失败", th);
                return;
            }
            try {
                while (!cancelled.get()) {
                    String task;
                    synchronized (gate) {
                        int allowed = allowedWorkers();
                        while (!cancelled.get() && active >= allowed) {
                            if (allowed == 0 && lastAheadMs >= 0 && lastAheadMs < 1500L) {
                                // 只有真饿死才掐断；其余情况让在途分片下完，别制造重连风暴
                                cancelActiveWriters();
                            }
                            if (allowed != lastAllowed) {
                                lastAllowed = allowed;
                                long ahead = -1;
                                try {
                                    ahead = provider == null ? -1 : provider.bufferedAheadMs();
                                } catch (Throwable ignored) {
                                }
                                JoyingLog.log("缓存", "预取让路 允许=" + allowed + " 在跑=" + active
                                        + " 缓冲=" + (ahead / 1000) + "s");
                            }
                            gate.wait(CHECK_MS);
                            allowed = allowedWorkers();
                        }
                        if (cancelled.get()) return;
                        synchronized (queue) {
                            task = queue.pollFirst();
                        }
                        if (task == null) {
                            if (finishLogged.compareAndSet(false, true)) {
                                if (prefixLimitMs > 0) {
                                    JoyingLog.log("缓存", "下一集前缀预取完成 共" + totalSegments + "片");
                                } else {
                                    JoyingLog.log("缓存", "窗口预取完成 片=" + totalSegments
                                            + " 用时=" + ((System.currentTimeMillis() - startedAt) / 1000) + "s"
                                            + " 重下=" + redoSegments.get() + " 失败=" + failedSegments.get()
                                            + " 整集已存=" + cachePercent + "%"
                                            + " 窗口=" + windowFromIdx + ".." + windowToIdx);
                                }
                            }
                            // 0.1.80o：队列空也不退出，挂在这里等拖动重排后再发任务
                            if (prefixLimitMs > 0) return;
                            if (cancelled.get()) return;
                            try {
                                // 0.1.80r：这里原来直接 continue，队列一空就 100% 抢 CPU（发热掉电）
                                gate.wait(400L);
                            } catch (InterruptedException ie) {
                                return;
                            }
                            continue;
                        }
                        active++;
                    }
                    // media3 1.3.1 的 CacheWriter 按「一个分片一个 writer」构造
                    long segStartMs = System.currentTimeMillis();
                    boolean segOk = false;
                    boolean requeue = false;
                    String keyForSeg = JyCacheKeyFactory.buildKeyFor(task, namespace);
                    // 和播放端同一个键；失败重试一次；被「让路/拖动」掐断的半片删掉重下
                    for (int attempt = 0; attempt < 2 && !segOk && !requeue && !cancelled.get(); attempt++) {
                        CacheWriter writer = null;
                        final long[] freshBytes = new long[]{0};
                        try {
                            DataSpec spec = new DataSpec.Builder().setUri(Uri.parse(task))
                                    .setKey(keyForSeg).build();
                            writer = new CacheWriter(ds, spec, new byte[128 * 1024],
                                    new CacheWriter.ProgressListener() {
                                        @Override
                                        public void onProgress(long requestLength, long bytesCached, long newBytesCached) {
                                            lastActivityMs = System.currentTimeMillis();
                                            freshBytes[0] += newBytesCached;
                                        }
                                    });
                            synchronized (writers) {
                                writers.add(writer);
                            }
                            writer.cache();
                            segOk = true;
                            if (freshBytes[0] <= 0) hitSegments.incrementAndGet();
                            else netSegments.incrementAndGet();
                        } catch (Throwable th) {
                            // 是不是被掐断留下的半片？是就删掉并排回队首，别让它冒充「已缓存」
                            if (removeIfPartial(keyForSeg) && !cancelled.get()) {
                                requeue = true;
                                redoSegments.incrementAndGet();
                                break;
                            }
                            int fails = failedSegments.incrementAndGet();
                            if (fails <= 3 || fails % 5 == 0) {
                                String why = th.getClass().getSimpleName() + ":"
                                        + (th.getMessage() == null ? "" : th.getMessage());
                                JoyingLog.log("缓存", "分片失败 第" + fails + "次 " + why
                                        + " 片=" + task.substring(Math.max(0, task.length() - 24)));
                            }
                            try {
                                Thread.sleep(300L);   // 轻微退避，别在 403/限速上打转
                            } catch (InterruptedException ie) {
                                return;
                            }
                        } finally {
                            if (writer != null) {
                                synchronized (writers) {
                                    writers.remove(writer);
                                }
                            }
                        }
                    }
                    if (segOk) {
                        markCached(task);
                    }
                    if (!requeue) {
                        auditSegment(segOk, System.currentTimeMillis() - segStartMs);
                        doneSegments.incrementAndGet();
                        int done;
                        synchronized (queue) {
                            done = Math.max(0, totalSegments - queue.size() - active + 1);
                        }
                        if (done % 10 == 0 || done >= totalSegments) {
                            JoyingLog.log("缓存", "预取进度 " + done + "/" + totalSegments
                                    + " 用时=" + ((System.currentTimeMillis() - startedAt) / 1000) + "s"
                                    + " 缓存命中=" + hitSegments.get() + " 新下载=" + netSegments.get()
                                    + (failedSegments.get() > 0 ? " 失败=" + failedSegments.get() : "")
                                    + (redoSegments.get() > 0 ? " 重下=" + redoSegments.get() : ""));
                        }
                    }
                    synchronized (gate) {
                        active--;
                        gate.notifyAll();
                    }
                    if (requeue && !cancelled.get()) {
                        synchronized (queue) {
                            queue.addFirst(task);
                        }
                    }
                }
            } catch (Throwable th) {
                JoyingLog.error("缓存", "预取线程退出", th);
            }
        }
    }
}
