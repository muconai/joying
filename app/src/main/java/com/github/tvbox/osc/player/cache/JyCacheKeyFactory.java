package com.github.tvbox.osc.player.cache;

import android.net.Uri;

import androidx.annotation.Nullable;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.cache.CacheKeyFactory;

import java.util.Locale;

/**
 * 按集命名空间 + 分片稳定尾段生成缓存键。
 *
 * 为什么不能直接用 URL：很多 CDN 的 HLS 分片地址里带着「每次拉列表都会变」的签名/时间戳路径段
 * （例：/b3f485d1.../20261128172738/.../jcwO-00000.ts、/V20261004185141517231405661/index0.ts），
 * 只去 ?query 是没用的，下一次进同一集算出来的键完全不同 → 缓存白写、拖动必回源。
 *
 * 现在的键 = 集命名空间（剧id + 线路 + 集号）+ 分片尾段短哈希 + 文件名。
 * 同一集无论 CDN 前缀怎么变，键都稳定；不同集/不同清晰度靠命名空间和尾段哈希区分。
 */
public class JyCacheKeyFactory implements CacheKeyFactory {

    public static final JyCacheKeyFactory INSTANCE = new JyCacheKeyFactory();

    /** 当前播放集的命名空间；由 PlayFragment 在起播前设置，null/空 = 退回纯 URL 归一化 */
    private static volatile String sNamespace = null;

    public static void setNamespace(@Nullable String ns) {
        sNamespace = (ns == null || ns.isEmpty()) ? null : ns;
    }

    public static void clearNamespace() {
        sNamespace = null;
    }

    @Nullable
    public static String currentNamespace() {
        return sNamespace;
    }

    @Override
    public String buildCacheKey(DataSpec dataSpec) {
        // 预取端会显式塞好键，别二次加工
        if (dataSpec.key != null) return dataSpec.key;
        return buildKeyFor(dataSpec.uri.toString(), sNamespace);
    }

    /** uri + 指定命名空间 的键；ns 为空则退回旧的归一化行为 */
    public static String buildKeyFor(@Nullable String uri, @Nullable String ns) {
        if (uri == null || uri.isEmpty()) return "";
        if (ns != null && !ns.isEmpty()) {
            String tail = tailKey(uri);
            if (tail != null) return safe(ns) + "-" + tail;
        }
        return normalize(uri);
    }

    /**
     * 分片尾段：丢掉易变的签名段，取最后 4 段做短哈希，再拼上文件名。
     * 播放列表固定成 index。
     */
    @Nullable
    static String tailKey(String uri) {
        try {
            Uri u = Uri.parse(uri);
            String path = u.getPath();
            if (path == null || path.isEmpty()) return null;
            String name = path;
            int slash = path.lastIndexOf('/');
            if (slash >= 0) name = path.substring(slash + 1);
            if (name.isEmpty()) return null;
            String lower = name.toLowerCase(Locale.ROOT);
            if (lower.endsWith(".m3u8") || lower.endsWith(".m3u") || lower.endsWith(".mpd")) {
                return "index";
            }
            if (!isMediaSegment(lower)) return null;   // 其他类型不套命名空间，保持原行为

            String[] parts = path.split("/");
            java.util.List<String> kept = new java.util.ArrayList<>();
            for (String p : parts) {
                if (p == null || p.isEmpty()) continue;
                if (isVolatile(p)) continue;
                kept.add(p);
            }
            if (kept.isEmpty()) kept.add(name);
            int from = Math.max(0, kept.size() - 4);
            StringBuilder sb = new StringBuilder();
            for (int i = from; i < kept.size(); i++) {
                if (sb.length() > 0) sb.append('/');
                sb.append(kept.get(i));
            }
            int h = sb.toString().hashCode();
            return String.format(Locale.ROOT, "%08x", h) + "-" + safe(trim(name, 28));
        } catch (Throwable th) {
            return null;
        }
    }

    private static boolean isMediaSegment(String lowerName) {
        return lowerName.endsWith(".ts") || lowerName.endsWith(".m4s") || lowerName.endsWith(".mp4")
                || lowerName.endsWith(".m4a") || lowerName.endsWith(".aac")
                || lowerName.endsWith(".cmfv") || lowerName.endsWith(".cmfa")
                || lowerName.endsWith(".flv") || lowerName.endsWith(".cmft");
    }

    /** 很长、没有点、含数字的段，基本就是 CDN 签名/时间戳 token */
    private static boolean isVolatile(String p) {
        if (p.length() < 16) return false;
        if (p.indexOf('.') >= 0) return false;
        int digits = 0;
        for (int i = 0; i < p.length(); i++) {
            char c = p.charAt(i);
            if (c >= '0' && c <= '9') digits++;
        }
        return digits >= 4;
    }

    private static String trim(String s, int n) {
        if (s == null) return "";
        return s.length() <= n ? s : s.substring(0, n);
    }

    /** 键要能当文件名用：只留字母数字和 . _ - */
    static String safe(@Nullable String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                    || c == '.' || c == '_' || c == '-') {
                sb.append(c);
            } else {
                sb.append('_');
            }
        }
        return sb.toString();
    }

    static String normalize(@Nullable String url) {
        if (url == null) return "";
        int cut = url.length();
        int q = url.indexOf('?');
        int h = url.indexOf('#');
        if (q >= 0 && q < cut) cut = q;
        if (h >= 0 && h < cut) cut = h;
        if (cut == url.length()) return url;
        String path = url.substring(0, cut).toLowerCase(Locale.ROOT);
        if (path.endsWith(".ts") || path.endsWith(".m4s") || path.endsWith(".mp4")
                || path.endsWith(".m4a") || path.endsWith(".aac") || path.endsWith(".cmfv")
                || path.endsWith(".cmfa") || path.endsWith(".flv")
                || path.endsWith(".m3u8") || path.endsWith(".m3u") || path.endsWith(".mpd")) {
            return url.substring(0, cut);
        }
        return url;
    }
}
