package com.mohong.newsmap.service;

import com.mohong.newsmap.entity.Country;
import com.mohong.newsmap.entity.NewsEvent;
import com.mohong.newsmap.entity.NewsItem;

import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * 一次性探针（不参与构建）：把某个事件的成员在**不同阈值**下重新做增量聚类，
 * 看它会被切成几组、每组是什么。
 *
 * <p>用途：回答「事件粒度」这个产品问题——同一批 32 条报道，
 * 阈值 0.30 是 1 张卡片，0.55 可能是 5 张卡片，每张卡片的内容完全不同。
 * 判定逻辑与 {@link EventClusterService#attachToEvent} 一致（词面 + 向量 fuse + 同标签加分）。
 */
public class ClusterSplitProbe {

    private static final int MAX_KEYWORDS = 40;
    private static final double[] THRESHOLDS = {0.30, 0.36, 0.42, 0.50, 0.55, 0.65, 0.75};

    private record Mem(long id, String title, String summary, String tag, String at, float[] vec) {}

    /** 可变的聚类簇，字段与生产事件语义一致 */
    private static class Cluster {
        final String seed;
        final String tag;
        final List<Mem> members = new ArrayList<>();
        final LinkedHashSet<String> kw = new LinkedHashSet<>();
        byte[] center;

        Cluster(Mem seed, Map<String, Double> tokens) {
            this.seed = seed.title();
            this.tag = seed.tag();
            this.members.add(seed);
            for (String t : tokens.keySet()) {
                if (kw.size() >= MAX_KEYWORDS) break;
                kw.add(t);
            }
            this.center = seed.vec() == null ? null : EmbeddingService.toBytes(seed.vec());
        }

        Map<String, Double> tokens() {
            Map<String, Double> m = new LinkedHashMap<>();
            for (String t : kw) m.put(t, EventClusterService.weightOf(t));
            return m;
        }

        void extend(Mem m, Map<String, Double> tokens) {
            members.add(m);
            for (String t : tokens.keySet()) {
                if (kw.size() >= MAX_KEYWORDS) break;
                kw.add(t);
            }
            NewsEvent fe = new NewsEvent();
            fe.setEmbedding(center);
            NewsItem ni = new NewsItem();
            ni.setEmbedding(m.vec() == null ? null : EmbeddingService.toBytes(m.vec()));
            center = EventClusterService.updateEventEmbedding(fe, ni, members.size());
        }
    }

    public static void main(String[] args) throws Exception {
        String match = args.length > 0 ? args[0] : "Midterm results could shape 2028";
        String out = args.length > 1 ? args[1] : "/tmp/cluster_split.txt";
        PrintStream o = new PrintStream(new FileOutputStream(out), true, StandardCharsets.UTF_8);

        String url = "jdbc:mysql://localhost:3306/international_news_map"
                + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai&characterEncoding=utf8";
        String user = System.getenv().getOrDefault("DB_USER", "root");
        String pass = System.getenv().getOrDefault("DB_PASSWORD", "123456");
        Class.forName("com.mysql.cj.jdbc.Driver");

        List<Mem> mems = new ArrayList<>();
        String evTitle = "";
        String code = "";
        String cn = "";
        String en = "";
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(
                     "SELECT e.id, e.title, co.code, co.name_cn, co.name_en FROM news_event e "
                             + "JOIN country co ON co.id = e.country_id "
                             + "WHERE e.title LIKE ? OR e.latest_title LIKE ? LIMIT 1")) {
            ps.setString(1, "%" + match + "%");
            ps.setString(2, "%" + match + "%");
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) { o.println("未找到事件: " + match); o.flush(); return; }
                evTitle = rs.getString(2);
                code = rs.getString(3);
                cn = rs.getString(4);
                en = rs.getString(5);
                long id = rs.getLong(1);
                try (PreparedStatement m = c.prepareStatement(
                        "SELECT id, title, summary, tag, published_at, embedding FROM news_item "
                                + "WHERE event_id = ? AND is_active = 1 ORDER BY published_at ASC, id ASC")) {
                    m.setLong(1, id);
                    try (ResultSet r2 = m.executeQuery()) {
                        while (r2.next()) {
                            byte[] blob = r2.getBytes(6);
                            mems.add(new Mem(r2.getLong(1), r2.getString(2), r2.getString(3), r2.getString(4),
                                    r2.getTimestamp(5) == null ? "" : r2.getTimestamp(5).toLocalDateTime().toString(),
                                    blob == null ? null : EmbeddingService.fromBytes(blob)));
                        }
                    }
                }
                o.printf("事件 #%d [%s] %s%n成员 %d 条%n%n", id, code, evTitle, mems.size());
            }
        }

        Country country = new Country();
        country.setCode(code);
        country.setNameCn(cn);
        country.setNameEn(en);

        Map<Long, Map<String, Double>> tokensById = new LinkedHashMap<>();
        for (Mem m : mems) {
            tokensById.put(m.id(), EventClusterService.extractTokens(m.title(), m.summary(), country));
        }

        for (double th : THRESHOLDS) {
            List<Cluster> clusters = new ArrayList<>();
            for (Mem m : mems) {
                Map<String, Double> tokens = tokensById.get(m.id());
                Cluster best = null;
                double bestScore = 0;
                for (Cluster cl : clusters) {
                    if (!com.mohong.newsmap.util.TagCompatibility.compatible(m.tag(), cl.tag)) continue;
                    double lex = EventClusterService.similarity(tokens, cl.tokens());
                    float cos = (m.vec() == null || cl.center == null) ? Float.NaN
                            : EmbeddingService.cosine(m.vec(), EmbeddingService.fromBytes(cl.center));
                    double score = EventClusterService.fuse(lex, cos);
                    if (m.tag() != null && m.tag().equalsIgnoreCase(cl.tag)) score += 0.04;
                    if (score > bestScore) { bestScore = score; best = cl; }
                }
                if (best != null && bestScore >= th) best.extend(m, tokens);
                else clusters.add(new Cluster(m, tokens));
            }

            clusters.sort((a, b) -> Integer.compare(b.members.size(), a.members.size()));
            o.printf("========== 阈值 %.2f → %d 个事件 ==========%n", th, clusters.size());
            int i = 0;
            for (Cluster cl : clusters) {
                i++;
                o.printf("  [%d] %d 条：%s%n", i, cl.members.size(), cl.seed);
                if (cl.members.size() > 1 && th <= 0.55) {
                    for (Mem m : cl.members) {
                        if (m.id() == cl.members.get(0).id()) continue;
                        o.printf("       └ %s%n", cut(m.title()));
                    }
                }
            }
            o.println();
        }
        o.flush();
        System.out.println("WROTE " + out);
    }

    private static String cut(String s) {
        if (s == null) return "";
        return s.length() > 100 ? s.substring(0, 100) + "…" : s;
    }
}
