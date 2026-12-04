package com.mohong.newsmap.service;

import com.mohong.newsmap.entity.Country;
import com.mohong.newsmap.entity.NewsEvent;
import com.mohong.newsmap.entity.NewsItem;
import com.mohong.newsmap.util.SubjectCountryResolver;

import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * 一次性探针（不参与构建）：事件聚类质检。
 *
 * <p>解决的核心问题：直接拿事件的**最终**关键词去算成员得分会虚高——关键词是累积的
 * （mergeKeywords 把后续成员的词元也吸进来了），得分自然比归并当时高。
 * 所以这里按 publishedAt 升序**重放**：第 1 条建伪事件，后续每条都用「当时」的词元
 * 与「当时」的中心向量打分，再按生产规则 extendEvent，得到成员在归并当刻的真实得分。
 *
 * <p>输出到文件（UTF-8），避免 Windows 控制台 GBK 把中文打乱。
 */
public class ClusterQualityProbe {

    private static final int MAX_KEYWORDS = 40;
    private static final double THRESHOLD = 0.30;   // 与 EventClusterService.SIMILARITY_THRESHOLD 一致
    private static final double NEAR_BAND = 0.36;   // 「压线」上界
    private static final double COSINE_MIN = 0.72;  // 与 EventClusterService.COSINE_MIN 一致

    /** 事件一行（含所属国家） */
    private record Ev(long id, String title, String tag, String code,
                      String nameCn, String nameEn, long newsCount) {}

    /** 成员一行 */
    private record Mem(long id, String title, String summary, String tag, String publishedAt, float[] vec) {}

    /** 重放得到的一条归并记录 */
    private record Join(long newsId, String title, double lex, double cos, double score,
                        String subject, boolean vectorRescued) {}

    public static void main(String[] args) throws Exception {
        int days = args.length > 0 ? Integer.parseInt(args[0]) : 14;
        String out = args.length > 1 ? args[1] : "/tmp/cluster_quality.txt";
        PrintStream o = new PrintStream(new FileOutputStream(out), true, StandardCharsets.UTF_8);

        String url = "jdbc:mysql://localhost:3306/international_news_map"
                + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai&characterEncoding=utf8";
        String user = System.getenv().getOrDefault("DB_USER", "root");
        String pass = System.getenv().getOrDefault("DB_PASSWORD", "123456");
        Class.forName("com.mysql.cj.jdbc.Driver");

        LocalDateTime since = LocalDateTime.now(ZoneId.of("Asia/Shanghai")).minusDays(days);

        // ---------- 1. 载入活跃事件 ----------
        List<Ev> events = new ArrayList<>();
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(
                     "SELECT e.id, e.title, e.latest_title, e.tag, co.code, co.name_cn, co.name_en, e.news_count "
                             + "FROM news_event e JOIN country co ON co.id = e.country_id "
                             + "WHERE e.status = 'ACTIVE' AND e.last_seen >= ?")) {
            ps.setObject(1, since);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String title = rs.getString(3) != null && !rs.getString(3).isBlank()
                            ? rs.getString(3) : rs.getString(2);
                    events.add(new Ev(rs.getLong(1), title, rs.getString(4), rs.getString(5),
                            rs.getString(6), rs.getString(7), rs.getLong(8)));
                }
            }
        }
        o.printf("== 事件聚类质检 · 近 %d 天 ACTIVE ==%n", days);
        o.printf("事件总数 %d，其中 GLOBAL 树 %d%n%n", events.size(),
                events.stream().filter(e -> "GLOBAL".equals(e.code())).count());

        // ---------- 2. 逐事件重放 ----------
        Map<Long, List<Join>> replayByEvent = new LinkedHashMap<>();
        Map<Long, List<Mem>> membersByEvent = new LinkedHashMap<>();
        try (Connection c = DriverManager.getConnection(url, user, pass)) {
            PreparedStatement mem = c.prepareStatement(
                    "SELECT id, title, summary, tag, published_at, embedding FROM news_item "
                            + "WHERE event_id = ? AND is_active = 1 ORDER BY published_at ASC, id ASC");
            for (Ev e : events) {
                mem.setLong(1, e.id());
                List<Mem> list = new ArrayList<>();
                try (ResultSet rs = mem.executeQuery()) {
                    while (rs.next()) {
                        byte[] blob = rs.getBytes(6);
                        list.add(new Mem(rs.getLong(1), rs.getString(2), rs.getString(3),
                                rs.getString(4),
                                rs.getTimestamp(5) == null ? "" : rs.getTimestamp(5).toLocalDateTime().toString(),
                                blob == null ? null : EmbeddingService.fromBytes(blob)));
                    }
                }
                membersByEvent.put(e.id(), list);
                replayByEvent.put(e.id(), replay(e, list));
            }
        }

        // ---------- 3. 分组统计 ----------
        statSection(o, "GLOBAL 树", events, replayByEvent, membersByEvent, true);
        statSection(o, "单国树（对照）", events, replayByEvent, membersByEvent, false);
        o.printf("%n阈值 THRESHOLD=%.2f，压线带 [%.2f, %.2f)，中等向量下限 COSINE_MIN=%.2f%n%n",
                THRESHOLD, THRESHOLD, NEAR_BAND, COSINE_MIN);

        // ---------- 4. GLOBAL 树明细（逐事件人工可核） ----------
        o.println("========== GLOBAL 树多成员事件明细（按最低成员分升序，最可疑的在前） ==========");
        List<Ev> globalMulti = events.stream()
                .filter(e -> "GLOBAL".equals(e.code()) && e.newsCount() >= 2)
                .sorted(Comparator.comparingDouble(e -> minScore(replayByEvent.get(e.id()))))
                .toList();
        if (globalMulti.isEmpty()) o.println("（无）");
        for (Ev e : globalMulti) detail(o, e, replayByEvent.get(e.id()), membersByEvent.get(e.id()));

        // ---------- 5. 单国树抽样 5 个，作对照 ----------
        o.println("\n========== 单国树抽样 5 个（对照） ==========");
        List<Ev> landMulti = events.stream()
                .filter(e -> !"GLOBAL".equals(e.code()) && e.newsCount() >= 2)
                .sorted(Comparator.comparingDouble(e -> minScore(replayByEvent.get(e.id()))))
                .limit(5).toList();
        for (Ev e : landMulti) detail(o, e, replayByEvent.get(e.id()), membersByEvent.get(e.id()));

        // ---------- 6. GLOBAL 全部事件的主体国推导：能推出来的其实是被漏判的 ----------
        o.println("\n========== GLOBAL 全部事件：主体国推导（能推出国家 = 采集时漏判） ==========");
        List<Ev> globalAll = events.stream().filter(e -> "GLOBAL".equals(e.code())).toList();
        Map<String, Integer> subDist = new TreeMap<>();
        List<String> attributable = new ArrayList<>();
        for (Ev e : globalAll) {
            SubjectCountryResolver.Result r = SubjectCountryResolver.resolve(e.title(), "GLOBAL");
            String key = r.code() == null ? "（推不出）" : r.code() + "/" + r.basis();
            subDist.merge(key, 1, Integer::sum);
            if (r.code() != null && !"GLOBAL".equals(r.code())) {
                attributable.add(String.format("  %-28s %s", r.code() + " · " + r.basis(), cut(e.title())));
            }
        }
        subDist.forEach((k, v) -> o.printf("  %-28s %d%n", k, v));
        o.printf("可推导出主体国 %d/%d = %.0f%%%n", attributable.size(), globalAll.size(),
                globalAll.isEmpty() ? 0 : 100.0 * attributable.size() / globalAll.size());
        attributable.forEach(o::println);

        // ---------- 7. GLOBAL 全部事件 vs 单国树事件：近重复（同一事件被拆两处） ----------
        o.println("\n========== GLOBAL 全部事件 vs 单国树事件：近重复（cos >= 0.78） ==========");
        List<Ev> landAll = events.stream().filter(e -> !"GLOBAL".equals(e.code())).toList();
        int dup = 0;
        for (Ev g : globalAll) {
            float[] gv = centerVec(membersByEvent.get(g.id()));
            if (gv == null) continue;
            for (Ev l : landAll) {
                if (!com.mohong.newsmap.util.TagCompatibility.compatible(g.tag(), l.tag())) continue;
                float[] lv = centerVec(membersByEvent.get(l.id()));
                if (lv == null) continue;
                float cos = EmbeddingService.cosine(gv, lv);
                if (cos >= 0.78f) {
                    dup++;
                    o.printf("  %.3f  GLOBAL#%d %s%n         %s#%d %s%n", cos, g.id(), cut(g.title()),
                            l.code(), l.id(), cut(l.title()));
                }
            }
        }
        o.printf("近重复对 %d%n", dup);

        // ---------- 8. 事件内成员两两余弦：区分「同一事件」与「同一主题」 ----------
        o.println("\n========== 事件内成员两两余弦中位数（<0.50 = 大概率只是同主题聚合） ==========");
        pairwiseSection(o, "GLOBAL 树", events, membersByEvent, true);
        pairwiseSection(o, "单国树", events, membersByEvent, false);

        o.println("\n完成。");
        o.flush();
        System.out.println("WROTE " + out);
    }

    // ============ 重放 ============

    private static List<Join> replay(Ev e, List<Mem> members) {
        List<Join> joins = new ArrayList<>();
        if (members.size() < 2) return joins;

        Country country = country(e.code(), e.nameCn(), e.nameEn());
        Mem seed = members.get(0);
        Map<String, Double> evTokens = EventClusterService.extractTokens(seed.title(), seed.summary(), country);
        LinkedHashSet<String> kw = new LinkedHashSet<>();
        for (String t : evTokens.keySet()) {
            if (kw.size() >= MAX_KEYWORDS) break;
            kw.add(t);
        }
        byte[] center = seed.vec() == null ? null : EmbeddingService.toBytes(seed.vec());
        int count = 1;

        for (int i = 1; i < members.size(); i++) {
            Mem m = members.get(i);
            Map<String, Double> tokens = EventClusterService.extractTokens(m.title(), m.summary(), country);
            double lex = EventClusterService.similarity(tokens, parse(kw));
            float[] cv = EmbeddingService.fromBytes(center);
            float cos = (cv == null || m.vec() == null) ? Float.NaN : EmbeddingService.cosine(m.vec(), cv);
            double fused = EventClusterService.fuse(lex, cos);
            if (m.tag() != null && m.tag().equalsIgnoreCase(seed.tag())) fused += 0.04;
            boolean rescued = lex < THRESHOLD - 1e-9 && fused >= THRESHOLD && cos >= COSINE_MIN;

            SubjectCountryResolver.Result sub = SubjectCountryResolver.resolve(m.title(), e.code());
            joins.add(new Join(m.id(), m.title(), lex, Float.isNaN(cos) ? -1 : cos,
                    fused, sub.code(), rescued));

            // extendEvent 的效果：并词元 + 中心运行均值
            count++;
            for (String t : tokens.keySet()) {
                if (kw.size() >= MAX_KEYWORDS) break;
                kw.add(t);
            }
            NewsEvent e1 = new NewsEvent();
            e1.setEmbedding(center);
            NewsItem n1 = new NewsItem();
            n1.setEmbedding(m.vec() == null ? null : EmbeddingService.toBytes(m.vec()));
            center = EventClusterService.updateEventEmbedding(e1, n1, count);
        }
        return joins;
    }

    private static Map<String, Double> parse(Set<String> kw) {
        Map<String, Double> m = new LinkedHashMap<>();
        for (String t : kw) m.put(t, EventClusterService.weightOf(t));
        return m;
    }

    private static Country country(String code, String cn, String en) {
        Country c = new Country();
        c.setCode(code);
        c.setNameCn(cn);
        c.setNameEn(en);
        return c;
    }

    // ============ 统计 ============

    private static void statSection(PrintStream o, String label, List<Ev> events,
                                    Map<Long, List<Join>> replay, Map<Long, List<Mem>> members,
                                    boolean global) {
        List<Ev> group = events.stream().filter(e -> "GLOBAL".equals(e.code()) == global).toList();
        List<Ev> multi = group.stream().filter(e -> e.newsCount() >= 2).toList();
        List<Join> all = new ArrayList<>();
        for (Ev e : multi) all.addAll(replay.get(e.id()));

        long totalMembers = group.stream().mapToLong(Ev::newsCount).sum();
        o.printf("【%s】事件 %d，多成员事件 %d（%.0f%%），成员总数 %d，多成员事件平均 %.2f 条%n",
                label, group.size(), multi.size(),
                group.isEmpty() ? 0 : 100.0 * multi.size() / group.size(),
                totalMembers, multi.isEmpty() ? 0 : (all.size() + multi.size()) / (double) multi.size());

        if (all.isEmpty()) { o.println(); return; }

        double[] scores = all.stream().mapToDouble(Join::score).sorted().toArray();
        double[] coss = all.stream().mapToDouble(Join::cos).filter(x -> x >= 0).sorted().toArray();
        long near = all.stream().filter(j -> j.score < NEAR_BAND).count();
        long rescued = all.stream().filter(Join::vectorRescued).count();
        long cosOnly = all.stream().filter(j -> j.lex() < 0.08 && j.score >= THRESHOLD).count();

        o.printf("  成员归并分：min %.2f / p10 %.2f / p50 %.2f / p90 %.2f%n",
                scores[0], pct(scores, 0.10), pct(scores, 0.50), pct(scores, 0.90));
        o.printf("  压线成员（<%.2f）：%d/%d = %.0f%%%n", NEAR_BAND, near, scores.length, 100.0 * near / scores.length);
        o.printf("  向量救回（词面不足但 cos>=%.2f 抬过阈值）：%d/%d = %.0f%%%n",
                COSINE_MIN, rescued, scores.length, 100.0 * rescued / scores.length);
        o.printf("  纯语义并入（词面<0.08 且过阈值）：%d%n", cosOnly);
        if (coss.length > 0) {
            o.printf("  成员余弦：min %.3f / p10 %.3f / p50 %.3f%n",
                    coss[0], pct(coss, 0.10), pct(coss, 0.50));
        }

        // 主体国一致性
        int mixedEvents = 0;
        for (Ev e : multi) {
            Set<String> subs = new LinkedHashSet<>();
            for (Join j : replay.get(e.id())) if (j.subject() != null) subs.add(j.subject());
            if (subs.size() > 1) mixedEvents++;
        }
        o.printf("  主体国混杂事件：%d/%d = %.0f%%%n%n", mixedEvents, multi.size(),
                multi.isEmpty() ? 0 : 100.0 * mixedEvents / multi.size());
    }

    private static void detail(PrintStream o, Ev e, List<Join> joins, List<Mem> members) {
        o.printf("%n#%d [%s] %s（%d 条）%n", e.id(), e.code(), cut(e.title()), e.newsCount());
        o.printf("   种子: %s%n", cut(members.isEmpty() ? "" : members.get(0).title()));
        for (Join j : joins) {
            o.printf("   %.2f (词面 %.2f / cos %.3f%s) %s%s%n",
                    j.score(), j.lex(), j.cos(),
                    j.vectorRescued() ? " 向量救回" : "",
                    "[" + (j.subject() == null ? "?" : j.subject()) + "] ",
                    cut(j.title()));
        }
    }

    private static void pairwiseSection(PrintStream o, String label, List<Ev> events,
                                        Map<Long, List<Mem>> members, boolean global) {
        List<Ev> multi = events.stream()
                .filter(e -> "GLOBAL".equals(e.code()) == global && e.newsCount() >= 2).toList();
        int loose = 0, mid = 0, tight = 0;
        List<String> looseList = new ArrayList<>();
        for (Ev e : multi) {
            double m = pairMedian(members.get(e.id()));
            if (Double.isNaN(m)) continue;
            if (m < 0.50) { loose++; looseList.add(String.format("  %.2f  #%d %s（%d 条）", m, e.id(), cut(e.title()), e.newsCount())); }
            else if (m < 0.65) mid++;
            else tight++;
        }
        int tot = loose + mid + tight;
        o.printf("%s：多成员事件 %d → 松(<0.50) %d / 中(0.50~0.65) %d / 紧(>=0.65) %d%n",
                label, tot, loose, mid, tight);
        looseList.stream().limit(12).forEach(o::println);
    }

    /** 事件内成员两两余弦的中位数；不足 2 条有向量的成员返回 NaN */
    private static double pairMedian(List<Mem> members) {
        if (members == null) return Double.NaN;
        List<Double> vals = new ArrayList<>();
        for (int i = 0; i < members.size(); i++) {
            for (int j = i + 1; j < members.size(); j++) {
                float[] a = members.get(i).vec(), b = members.get(j).vec();
                if (a == null || b == null) continue;
                float c = EmbeddingService.cosine(a, b);
                if (!Float.isNaN(c)) vals.add((double) c);
            }
        }
        if (vals.isEmpty()) return Double.NaN;
        vals.sort(Double::compare);
        return vals.get(vals.size() / 2);
    }

    private static float[] centerVec(List<Mem> members) {
        if (members == null || members.isEmpty()) return null;
        float[] acc = null;
        int n = 0;
        for (Mem m : members) {
            if (m.vec() == null) continue;
            if (acc == null) acc = m.vec().clone();
            else for (int i = 0; i < acc.length; i++) acc[i] += m.vec()[i];
            n++;
        }
        if (acc == null) return null;
        double norm = 0;
        for (float x : acc) norm += x * x;
        if (norm > 0) {
            float inv = (float) (1.0 / Math.sqrt(norm));
            for (int i = 0; i < acc.length; i++) acc[i] *= inv;
        }
        return acc;
    }

    private static double minScore(List<Join> joins) {
        return joins == null || joins.isEmpty() ? 9 : joins.stream().mapToDouble(Join::score).min().orElse(9);
    }

    private static double pct(double[] sorted, double p) {
        if (sorted.length == 0) return Double.NaN;
        int i = (int) Math.min(sorted.length - 1L, Math.round(p * (sorted.length - 1)));
        return sorted[Math.max(0, i)];
    }

    private static String cut(String s) {
        if (s == null) return "";
        return s.length() > 96 ? s.substring(0, 96) + "…" : s;
    }
}
