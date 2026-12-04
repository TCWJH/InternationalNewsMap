package com.mohong.newsmap.service;

import com.mohong.newsmap.entity.Country;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * 事件内部分节（纯读侧，不写库）：把一个事件的时间线按子主题分成几节。
 *
 * <p>为什么需要它：聚类阈值 0.30 判的是「同一话题」。像美国中期选举那样的 32 条报道里，
 * 约 19 条确实是同一件事（结果直播），但也会混进选区选情、国际反应、下届展望等小主题。
 * 调高阈值只会把主事件炸成碎片（实测 0.55 → 14 个事件、10 个单条），正确的解法是
 * 在**读侧**把混排的时间线分节：卡片仍是 1 个事件，展开后按主题各归各节。
 *
 * <p>算法：对成员做一次增量贪心聚类（判定与 {@link EventClusterService} 一致：
 * 词面 + 向量 fuse + 同标签加分），但阈值更高（0.50，实测取 0.42 仍会把
 * 「民主党回应」与「外交影响」吸进同一组）。只有 ≥2 个成员的组才出节；
 * 单成员组并入「其他进展」收容节（label=null），避免列表被碎片填满。
 *
 * <p>节名从组内词元里选「本组覆盖率高、组外覆盖低」的区分词（至多 2 个，大写）。
 * 全部成员只聚成 1 组、或成员不足 4 条时返回空——不分节，前端维持现状。
 */
public final class EventSectionizer {

    /** 分节阈值：比聚类的 0.30 严，防止「同话题不同事件」在节级别仍混排 */
    static final double SECTION_THRESHOLD = 0.50;
    /** 成员少于这个数不分节（2+1 的划分没有信息量） */
    private static final int MIN_MEMBERS = 4;
    /** 组内至少这么多成员才单独成节，否则进收容节 */
    private static final int MIN_GROUP_SIZE = 2;

    /** 分节结果：label 为 null 表示「其他进展」收容节 */
    public record Section(String label, List<Long> newsIds) {}

    /** 分节输入：与 NewsItem 解耦，便于单测构造 */
    public record Item(long id, String title, String summary, String tag,
                       LocalDateTime publishedAt, float[] vec) {}

    private EventSectionizer() { }

    public static List<Section> sectionize(List<Item> items, Country country) {
        if (items == null || items.size() < MIN_MEMBERS) return List.of();

        List<Item> sorted = new ArrayList<>(items);
        sorted.sort(Comparator.comparing(Item::publishedAt,
                Comparator.nullsLast(Comparator.naturalOrder())));

        // ---- 增量贪心聚类（判定与 EventClusterService.attachToEvent 同源）----
        List<Group> groups = new ArrayList<>();
        List<Item> noVec = new ArrayList<>();
        for (Item m : sorted) {
            if (m.vec() == null) { noVec.add(m); continue; }
            Map<String, Double> tokens = EventClusterService.extractTokens(m.title(), m.summary(), country);
            Group best = null;
            double bestScore = 0;
            for (Group g : groups) {
                if (m.tag() != null && g.tag != null
                        && !com.mohong.newsmap.util.TagCompatibility.compatible(m.tag(), g.tag)) continue;
                double lex = EventClusterService.similarity(tokens, g.tokens());
                float cos = EmbeddingService.cosine(m.vec(), EmbeddingService.fromBytes(g.center));
                double score = EventClusterService.fuse(lex, cos);
                if (m.tag() != null && m.tag().equalsIgnoreCase(g.tag)) score += 0.04;
                if (score > bestScore) { bestScore = score; best = g; }
            }
            if (best != null && bestScore >= SECTION_THRESHOLD) best.extend(m, tokens);
            else groups.add(new Group(m, tokens));
        }

        List<Group> named = groups.stream().filter(g -> g.members.size() >= MIN_GROUP_SIZE).toList();
        List<Item> misc = new ArrayList<>(noVec);
        for (Group g : groups) {
            if (g.members.size() < MIN_GROUP_SIZE) misc.addAll(g.members);
        }
        // 不分节的两种情况：只聚出主簇；或干脆没有多成员组
        if (named.isEmpty() || (named.size() == 1 && misc.isEmpty())) return List.of();

        // ---- 排序：最大组（主时间线）在最前，其余按最早报道时间 ----
        List<Group> ordered = new ArrayList<>(named);
        ordered.sort(Comparator
                .<Group>comparingInt(g -> -g.members.size())
                .thenComparing(g -> g.members.get(0).publishedAt,
                        Comparator.nullsLast(Comparator.naturalOrder())));

        List<Section> sections = new ArrayList<>();
        for (Group g : ordered) {
            sections.add(new Section(labelOf(g, named, country), ids(g.members)));
        }

        if (!misc.isEmpty()) {
            misc.sort(Comparator.comparing(Item::publishedAt,
                    Comparator.nullsLast(Comparator.naturalOrder())));
            sections.add(new Section(null, ids(misc)));
        }
        return sections;
    }

    // ============ 节名 ============

    /**
     * 从组内词元中选区分词：本组覆盖率 ×（1 − 组外覆盖率），取至多 2 个。
     * 只用标题实词（跳过 n:/q: 前缀的数字与引语），覆盖率不足的组不硬起名。
     */
    static String labelOf(Group g, List<Group> allGroups, Country country) {
        Map<String, int[]> cover = new LinkedHashMap<>(); // word -> [组内覆盖数, 组外覆盖数]
        for (Item m : g.members) {
            for (String t : EventClusterService.extractTokens(m.title(), m.summary(), country).keySet()) {
                if (t.startsWith("n:") || t.startsWith("q:")) continue;
                cover.computeIfAbsent(t, k -> new int[2])[0]++;
            }
        }
        for (Group other : allGroups) {
            if (other == g) continue;
            for (Item m : other.members) {
                for (String t : EventClusterService.extractTokens(m.title(), m.summary(), country).keySet()) {
                    if (t.startsWith("n:") || t.startsWith("q:")) continue;
                    int[] c = cover.get(t);
                    if (c != null) c[1]++;
                }
            }
        }

        int n = g.members.size();
        int outTotal = allGroups.size() - 1;
        record Cand(String word, double score) {}
        List<Cand> cands = new ArrayList<>();
        for (Map.Entry<String, int[]> e : cover.entrySet()) {
            double in = e.getValue()[0] / (double) n;
            double out = outTotal == 0 ? 0 : Math.min(1, e.getValue()[1] / (double) outTotal);
            double score = in * (1 - out);
            if (in >= 0.4 && score >= 0.3) cands.add(new Cand(e.getKey(), score));
        }
        cands.sort(Comparator.comparingDouble(Cand::score).reversed()
                .thenComparing(Comparator.comparingInt((Cand c) -> c.word().length()).reversed()));

        List<String> words = cands.stream().limit(2).map(c -> displayForm(c.word(), g)).toList();
        if (words.isEmpty()) return null;
        return String.join(" · ", words).toUpperCase();
    }

    /**
     * 节名显示用原词形：词元是词干（defies→defie），直接展示会出现 DEFIE 这种截断词。
     * 从组内标题里找回以该词干开头的原词（大小写不敏感），找不到再用词干本身。
     */
    private static String displayForm(String token, Group g) {
        for (Item m : g.members) {
            for (String w : m.title().split("[^A-Za-z]+")) {
                if (w.length() >= 3 && w.toLowerCase().startsWith(token.toLowerCase())) return w;
            }
        }
        return token;
    }

    private static List<Long> ids(List<Item> members) {
        return members.stream().map(Item::id).toList();
    }

    // ============ 内部：一个候选节 ============

    private static final class Group {
        final List<Item> members = new ArrayList<>();
        final LinkedHashSet<String> kw = new LinkedHashSet<>();
        final String tag;
        byte[] center;

        Group(Item seed, Map<String, Double> tokens) {
            this.tag = seed.tag();
            this.members.add(seed);
            absorb(seed.vec());
            for (String t : tokens.keySet()) {
                if (kw.size() >= EventClusterService.MAX_KEYWORDS) break;
                kw.add(t);
            }
        }

        void extend(Item m, Map<String, Double> tokens) {
            members.add(m);
            absorb(m.vec());
            for (String t : tokens.keySet()) {
                if (kw.size() >= EventClusterService.MAX_KEYWORDS) break;
                kw.add(t);
            }
        }

        private void absorb(float[] vec) {
            if (vec == null) return;
            if (center == null) { center = EmbeddingService.toBytes(vec); return; }
            // 运行均值 + 归一化，与 EventClusterService.updateEventEmbedding 同语义
            float[] cur = EmbeddingService.fromBytes(center);
            int n = members.size();
            float[] merged = new float[cur.length];
            for (int i = 0; i < cur.length; i++) merged[i] = (cur[i] * (n - 1) + vec[i]) / n;
            double norm = 0;
            for (float x : merged) norm += x * x;
            if (norm > 0) {
                float inv = (float) (1.0 / Math.sqrt(norm));
                for (int i = 0; i < merged.length; i++) merged[i] *= inv;
            }
            center = EmbeddingService.toBytes(merged);
        }

        Map<String, Double> tokens() {
            Map<String, Double> m = new LinkedHashMap<>();
            for (String t : kw) m.put(t, EventClusterService.weightOf(t));
            return m;
        }
    }
}
