package com.github.tvbox.osc.util;

import com.github.tvbox.osc.bean.SubSource;
import com.orhanobut.hawk.Hawk;

import java.util.ArrayList;

/**
 * 聚映：订阅源列表（多地址，只有一条启用）
 */
public class SubSourceStore {

    public static ArrayList<SubSource> load() {
        ArrayList<String> raw = Hawk.get(HawkConfig.SUB_SOURCE_LIST, new ArrayList<String>());
        ArrayList<SubSource> out = new ArrayList<>();
        for (String s : raw) {
            SubSource ss = SubSource.fromJson(s);
            if (ss != null) out.add(ss);
        }
        if (out.isEmpty()) {
            // 首次升级：把当前配置地址迁移成第一条
            String api = Hawk.get(HawkConfig.API_URL, "");
            if (api != null && !api.trim().isEmpty()) {
                SubSource ss = new SubSource();
                ss.api = api.trim();
                ss.live = Hawk.get(HawkConfig.LIVE_URL, "");
                ss.epg = Hawk.get(HawkConfig.EPG_URL, "");
                ss.proxy = Hawk.get(HawkConfig.PROXY_SERVER, "");
                ss.last = System.currentTimeMillis();
                out.add(ss);
                save(out);
            }
        }
        return out;
    }

    public static void save(ArrayList<SubSource> list) {
        ArrayList<String> raw = new ArrayList<>();
        if (list != null) {
            for (SubSource ss : list) {
                if (ss != null) raw.add(ss.toJson());
            }
        }
        Hawk.put(HawkConfig.SUB_SOURCE_LIST, raw);
    }

    public static String currentApi() {
        String api = Hawk.get(HawkConfig.API_URL, "");
        return api == null ? "" : api.trim();
    }

    /** 启用某一条：点播源 / 直播源 / EPG / 代理 一起生效 */
    public static void activate(SubSource ss) {
        if (ss == null) return;
        Hawk.put(HawkConfig.API_URL, ss.api == null ? "" : ss.api.trim());
        Hawk.put(HawkConfig.LIVE_URL, ss.live == null ? "" : ss.live.trim());
        Hawk.put(HawkConfig.EPG_URL, ss.epg == null ? "" : ss.epg.trim());
        Hawk.put(HawkConfig.PROXY_SERVER, ss.proxy == null ? "" : ss.proxy.trim());
    }

    /** 把某条同步成“刚用过” */
    public static void touch(ArrayList<SubSource> list, SubSource ss) {
        if (list == null || ss == null) return;
        ss.last = System.currentTimeMillis();
        save(list);
    }
}
