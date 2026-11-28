package com.github.tvbox.osc.player.cache;

import com.github.catvod.crawler.Spider;
import com.github.tvbox.osc.api.ApiConfig;
import com.github.tvbox.osc.bean.SourceBean;
import com.github.tvbox.osc.util.DefaultConfig;
import com.github.tvbox.osc.util.JoyingLog;

import org.json.JSONObject;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * 聚映 0.1.80d：静默解析「下一集」真实播放地址，只用于前缀预取。
 *
 * 只处理能直接拿到直链的源：
 *  - type 3（spider）：playerContent 返回 JSON，且 parse=0；
 *  - type 0/1：集地址本身就是视频直链。
 * 需要走解析接口（parse=1）或 WebView 嗅探的源一律放弃，避免后台弹出网页/广告。
 */
public final class JyNextEpResolver {

    public static final class Result {
        public final String url;
        public final Map<String, String> headers;

        Result(String url, Map<String, String> headers) {
            this.url = url;
            this.headers = headers;
        }
    }

    private JyNextEpResolver() {
    }

    /** 阻塞调用，必须在子线程执行；失败返回 null 并写日志 */
    public static Result resolve(String sourceKey, String playFlag, String epUrl) {
        try {
            if (sourceKey == null || epUrl == null) return null;
            SourceBean sb = ApiConfig.get().getSource(sourceKey);
            if (sb == null) {
                JoyingLog.log("缓存", "下一集解析跳过：源不存在 " + sourceKey);
                return null;
            }
            int type = sb.getType();
            if (type == 3) {
                Spider sp = ApiConfig.get().getCSP(sb);
                if (sp == null) {
                    JoyingLog.log("缓存", "下一集解析跳过：spider 未就绪");
                    return null;
                }
                String json = sp.playerContent(playFlag, epUrl, ApiConfig.get().getVipParseFlags());
                if (json == null || json.isEmpty()) {
                    JoyingLog.log("缓存", "下一集解析跳过：playerContent 为空");
                    return null;
                }
                JSONObject o = new JSONObject(json);
                int parse = o.optInt("parse", 0);
                if (parse != 0) {
                    JoyingLog.log("缓存", "下一集解析跳过：需要解析接口 parse=" + parse);
                    return null;
                }
                String url = o.optString("url", "");
                if (url.isEmpty() || !url.startsWith("http")) {
                    JoyingLog.log("缓存", "下一集解析跳过：地址无效");
                    return null;
                }
                Map<String, String> headers = readHeader(o);
                JoyingLog.log("缓存", "下一集解析成功(spider) " + shortUrl(url));
                return new Result(url, headers);
            }
            if (type == 0 || type == 1) {
                boolean direct = DefaultConfig.isVideoFormat(epUrl) && sb.getPlayerUrl().trim().isEmpty();
                if (!direct) {
                    JoyingLog.log("缓存", "下一集解析跳过：源需要外部播放/解析");
                    return null;
                }
                JoyingLog.log("缓存", "下一集解析成功(直链) " + shortUrl(epUrl));
                return new Result(epUrl, null);
            }
            JoyingLog.log("缓存", "下一集解析跳过：源类型 " + type + " 暂不支持");
            return null;
        } catch (Throwable th) {
            JoyingLog.error("缓存", "下一集解析失败", th);
            return null;
        }
    }

    private static Map<String, String> readHeader(JSONObject o) {
        try {
            Object h = o.opt("header");
            if (h == null) return null;
            JSONObject ho;
            if (h instanceof JSONObject) {
                ho = (JSONObject) h;
            } else if (h instanceof String && ((String) h).trim().startsWith("{")) {
                ho = new JSONObject((String) h);
            } else {
                return null;
            }
            if (ho.length() == 0) return null;
            Map<String, String> map = new HashMap<>();
            Iterator<String> it = ho.keys();
            while (it.hasNext()) {
                String k = it.next();
                map.put(k, ho.optString(k));
            }
            return map;
        } catch (Throwable th) {
            return null;
        }
    }

    private static String shortUrl(String url) {
        try {
            int q = url.indexOf('?');
            String base = q > 0 ? url.substring(0, q) : url;
            return base.length() > 80 ? base.substring(0, 80) + "..." : base;
        } catch (Throwable th) {
            return url;
        }
    }
}
