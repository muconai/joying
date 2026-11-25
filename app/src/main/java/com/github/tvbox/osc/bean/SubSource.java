package com.github.tvbox.osc.bean;

import com.google.gson.Gson;

/**
 * 聚映：一条订阅源（点播源 / 直播源 / EPG / socks 代理 整组保存）
 */
public class SubSource {

    private static final Gson GSON = new Gson();

    public String name = "";
    public String api = "";
    public String live = "";
    public String epg = "";
    public String proxy = "";
    public long last = 0L;

    public String displayName() {
        if (name != null && !name.trim().isEmpty()) return name.trim();
        return api == null ? "" : api;
    }

    public String toJson() {
        return GSON.toJson(this);
    }

    public static SubSource fromJson(String json) {
        try {
            SubSource s = GSON.fromJson(json, SubSource.class);
            if (s != null && s.api != null && !s.api.trim().isEmpty()) return s;
        } catch (Throwable ignored) {
        }
        return null;
    }
}
