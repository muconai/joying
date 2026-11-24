package com.github.tvbox.osc.util;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 聚映：片名匹配工具。
 * 源站返回的片名常带装饰前缀（如「❤️快影｜4K❤️ 现在就出发第四季」），
 * 而用户输入是「现在就出发第四季」这种整串，直接整串 contains 几乎命中不了。
 * 这里把关键词拆成「主标题」+「季/期号」两个维度做加权打分，供搜索页与换源弹窗共用。
 */
public class JyNameMatch {

    private static final Pattern EP_PATTERN = Pattern.compile("第([一二三四五六七八九十百0-9]+)(季|期|集|部|话|辑)");

    public static String norm(String s) {
        if (s == null) return "";
        return s.replaceAll("[^\\p{IsHan}a-zA-Z0-9]", "").toLowerCase();
    }

    /** 返回 [主标题, 季期号]，季期号可能是空串 */
    public static String[] tokens(String query) {
        String q = norm(query);
        String main = q;
        String ep = "";
        Matcher m = EP_PATTERN.matcher(q);
        if (m.find()) {
            main = q.substring(0, m.start()) + q.substring(m.end());
            ep = m.group(1);
        }
        if (main.length() < 2) {
            main = q;
        }
        return new String[]{main, ep};
    }

    /** 精确片名打分：主标题越长权重越高，季/期号命中额外加分 */
    public static int score(String name, String[] tk) {
        if (name == null) return 0;
        String n = norm(name);
        if (n.isEmpty()) return 0;
        int sc = 0;
        String main = tk[0];
        if (main != null && !main.isEmpty() && n.contains(main)) {
            sc += Math.min(main.length(), 20) * 2;
        } else if (main != null && main.length() >= 4) {
            // 主标题只命中一部分（如少了“第X季”之外的差异字），按最长公共子串折算
            sc += lcs(n, main);
        }
        String ep = tk[1];
        if (ep != null && !ep.isEmpty()) {
            if (n.contains("第" + ep + "季") || n.contains("第" + ep + "期") || n.contains("第" + ep + "集")) {
                sc += 8;
            } else if (n.contains("第" + ep)) {
                sc += 3;
            }
        }
        return sc;
    }

    private static int lcs(String a, String b) {
        int best = 0;
        for (int i = 0; i < b.length(); i++) {
            for (int j = i + 1; j <= b.length(); j++) {
                String sub = b.substring(i, j);
                if (a.contains(sub)) {
                    if (sub.length() > best) best = sub.length();
                } else {
                    break;
                }
            }
        }
        return best >= 3 ? best : 0;
    }

    /** 展示用片名：剥掉 emoji/符号装饰，压成可读的一行 */
    public static String pretty(String name) {
        if (name == null) return "";
        String s = name.replaceAll("[\\p{So}\\p{Sk}\\p{Cn}]", " ");
        s = s.replaceAll("[｜|]+", " ");
        s = s.replaceAll("\\s+", " ").trim();
        return s.isEmpty() ? name : s;
    }

    /** 按打分从高到低排序并去重（同名同源只留一条） */
    public static List<com.github.tvbox.osc.bean.Movie.Video> rank(List<com.github.tvbox.osc.bean.Movie.Video> raw, String query, int limit) {
        List<com.github.tvbox.osc.bean.Movie.Video> pool = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (com.github.tvbox.osc.bean.Movie.Video v : raw) {
            if (v == null || v.name == null) continue;
            String key = norm(v.name) + "|" + v.sourceKey;
            if (seen.add(key)) pool.add(v);
        }
        if (pool.isEmpty()) return pool;
        final String[] tk = tokens(query);
        final List<Integer> sc = new ArrayList<>();
        int best = 0;
        for (com.github.tvbox.osc.bean.Movie.Video v : pool) {
            int s = score(v.name, tk);
            sc.add(s);
            if (s > best) best = s;
        }
        final List<com.github.tvbox.osc.bean.Movie.Video> sorted = new ArrayList<>();
        for (int i = 0; i < pool.size(); i++) sorted.add(pool.get(i));
        final List<com.github.tvbox.osc.bean.Movie.Video> src = pool;
        java.util.Collections.sort(sorted, new java.util.Comparator<com.github.tvbox.osc.bean.Movie.Video>() {
            @Override
            public int compare(com.github.tvbox.osc.bean.Movie.Video a, com.github.tvbox.osc.bean.Movie.Video b) {
                return Integer.compare(score(b.name, tk), score(a.name, tk));
            }
        });
        List<com.github.tvbox.osc.bean.Movie.Video> out = new ArrayList<>();
        for (com.github.tvbox.osc.bean.Movie.Video v : sorted) {
            int s = score(v.name, tk);
            if (best > 0 && s <= 0) continue;
            out.add(v);
            if (out.size() >= limit) break;
        }
        if (out.isEmpty()) out.add(sorted.get(0));
        return out;
    }
}
