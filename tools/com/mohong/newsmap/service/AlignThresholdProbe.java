package com.mohong.newsmap.service;

import com.mohong.newsmap.util.EntityAnchorExtractor;
import com.mohong.newsmap.util.SubjectCountryResolver;
import com.mohong.newsmap.util.TagCompatibility;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/**
 * 一次性探针（不入版本控制、不参与构建）：直连库复算跨事件对齐的分数分布，
 * 用来验证 STRONG_COSINE 降到 0.78 之后 HIGH 通道能产出多少对。
 *
 * <p>复用的是生产代码同一套纯函数（主体国推导 / 锚点抽取 / 标签兼容 / 余弦），
 * 只把「判定」换成「按阈值分桶统计」，避免走需要图形验证码的登录接口。
 */
public class AlignThresholdProbe {

    private static final double[] THRESHOLDS = {0.75, 0.76, 0.77, 0.78, 0.79, 0.80, 0.81, 0.82};

    private record Ev(long id, String title, String tag, String countryCode,
                      String subject, String basis, Set<String> anchors, float[] vec) {}

    public static void main(String[] args) throws Exception {
        String url = "jdbc:mysql://localhost:3306/international_news_map"
                + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai&characterEncoding=utf8";
        String user = System.getenv().getOrDefault("DB_USER", "root");
        String pass = System.getenv().getOrDefault("DB_PASSWORD", "123456");
        int days = args.length > 0 ? Integer.parseInt(args[0]) : 14;

        Class.forName("com.mysql.cj.jdbc.Driver");
        LocalDateTime since = LocalDateTime.now(ZoneId.of("Asia/Shanghai")).minusDays(days);

        List<Ev> events = new ArrayList<>();
        try (Connection c = DriverManager.getConnection(url, user, pass);
             PreparedStatement ps = c.prepareStatement(
                     "SELECT e.id, e.title, e.latest_title, e.tag, co.code, e.embedding "
                             + "FROM news_event e JOIN country co ON co.id = e.country_id "
                             + "WHERE e.status = 'ACTIVE' AND e.last_seen >= ?")) {
            ps.setObject(1, since);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    byte[] blob = rs.getBytes(6);
                    float[] vec = blob == null || blob.length == 0
                            ? null : EmbeddingService.fromBytes(blob);
                    if (vec == null || vec.length == 0) continue;
                    String title = rs.getString(3) != null && !rs.getString(3).isBlank()
                            ? rs.getString(3) : rs.getString(2);
                    String code = rs.getString(5);
                    SubjectCountryResolver.Result sub = SubjectCountryResolver.resolve(title, code);
                    events.add(new Ev(rs.getLong(1), title, rs.getString(4), code,
                            sub.code(), sub.basis(), EntityAnchorExtractor.extract(title), vec));
                }
            }
        }

        System.out.printf("事件 %d 个（近 %d 天，ACTIVE 且有向量）%n", events.size(), days);

        // 逐对计算一次余弦，按阈值累加通过数
        long crossPairs = 0;
        TreeMap<Double, Integer> passedByThreshold = new TreeMap<>();
        TreeMap<Double, Integer> passWithAnchor = new TreeMap<>();
        for (double t : THRESHOLDS) {
            passedByThreshold.put(t, 0);
            passWithAnchor.put(t, 0);
        }
        List<String> band = new ArrayList<>();
        double max = 0;
        int maxAnchorHit = 0;

        for (int i = 0; i < events.size(); i++) {
            Ev a = events.get(i);
            for (int j = i + 1; j < events.size(); j++) {
                Ev b = events.get(j);
                if (a.subject() == null || Objects.equals(a.subject(), b.subject())) continue;
                if (b.subject() == null) continue;
                if (!TagCompatibility.compatible(a.tag(), b.tag())) continue;
                crossPairs++;

                float cos = EmbeddingService.cosine(a.vec(), b.vec());
                if (Float.isNaN(cos)) continue;
                Set<String> shared = EntityAnchorExtractor.shared(a.anchors(), b.anchors());
                for (double t : THRESHOLDS) {
                    if (cos >= t) {
                        passedByThreshold.merge(t, 1, Integer::sum);
                        if (!shared.isEmpty()) passWithAnchor.merge(t, 1, Integer::sum);
                    }
                }
                if (cos >= 0.75) {
                    max = Math.max(max, cos);
                    if (!shared.isEmpty()) maxAnchorHit++;
                    band.add(String.format("%.3f  [%s|%s] %s%n            [%s|%s] %s%s",
                            cos, a.subject(), a.countryCode(), clip(a.title()),
                            b.subject(), b.countryCode(), clip(b.title()),
                            shared.isEmpty() ? "" : "   锚点=" + shared));
                }
            }
        }

        System.out.printf("跨主体国候选 %d 对，最高分 %.3f，其中带共享锚点 %d 对%n%n", crossPairs, max, maxAnchorHit);
        System.out.println("阈值   通过   其中带锚点   增量(该档新增)");
        Integer prev = null;
        for (double t : THRESHOLDS) {
            int n = passedByThreshold.get(t);
            int a = passWithAnchor.get(t);
            String delta = prev == null ? "—" : String.valueOf(prev - n);
            System.out.printf("%.2f   %4d   %4d          %s%n", t, n, a, delta);
            prev = n;
        }

        System.out.printf("%n—— 0.75 以上的全部候选对（%d 条，按分数降序）——%n", band.size());
        band.stream()
                .sorted((x, y) -> Double.compare(
                        Double.parseDouble(y.substring(0, 5)), Double.parseDouble(x.substring(0, 5))))
                .forEach(s -> System.out.println(s));
    }

    private static String clip(String s) {
        if (s == null) return "(null)";
        return s.length() <= 76 ? s : s.substring(0, 76) + "…";
    }
}
