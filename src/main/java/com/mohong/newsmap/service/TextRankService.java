package com.mohong.newsmap.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * TextRank 抽取式摘要（纯 Java，零依赖，CPU 毫秒级）。
 *
 * 用途：事件级摘要——同一事件有多条报道各带真实摘要时，从全部摘要句子里
 * 抽出最能代表事件全貌的 1~2 句，比「最新一条的首段」信息更全。
 *
 * 算法（Mihalcea & Tarau 2004 经典版）：
 *  1. 分句（中英文标点）
 *  2. 句子相似度 = 词重叠数 / (log|A| + log|B|)——长度归一，长句不吃亏
 *  3. 以句子为节点、相似度为边跑 PageRank（阻尼 0.85，迭代 30 次收敛）
 *  4. 得分最高的 N 句按原文顺序拼接
 *
 * 词重叠用去重的词集合（英文小写按非字母切，中文按字 bigram），
 * 不用向量——抽取式只关心字面重叠，且要保持零依赖快速。
 */
@Service
public class TextRankService {

    /** 最多参与排序的句子数：超出截断（摘要堆 30 句 PageRank 无意义） */
    private static final int MAX_SENTENCES = 30;
    /** PageRank 阻尼系数 */
    private static final double DAMPING = 0.85;
    /** 迭代次数（收敛判据从简：固定轮数足够） */
    private static final int ITERATIONS = 30;
    /** 单句最短词元数：更短的句子（"He said."）不参与候选 */
    private static final int MIN_SENTENCE_TERMS = 3;

    /**
     * 从多条摘要中抽取最多 maxSentences 句。
     * 候选不足（总共 <2 句）时返回拼接好的原文首句——与"单条摘要直接用"等价。
     */
    public String summarize(List<String> summaries, int maxSentences) {
        if (summaries == null || summaries.isEmpty()) return null;
        int want = Math.max(1, maxSentences);

        List<String> sentences = new ArrayList<>();
        for (String s : summaries) {
            if (s == null || s.isBlank()) continue;
            sentences.addAll(splitSentences(s.trim()));
            if (sentences.size() >= MAX_SENTENCES) break;
        }
        if (sentences.isEmpty()) return null;
        if (sentences.size() <= want) return join(sentences);

        List<List<String>> terms = new ArrayList<>();
        for (String sentence : sentences) {
            List<String> t = tokenize(sentence);
            terms.add(t.size() >= MIN_SENTENCE_TERMS ? t : List.of());
        }

        double[] ranks = pageRank(terms);
        // 取 top-N 句子的下标，再按原位顺序输出保证叙事通顺
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < terms.size(); i++) {
            if (!terms.get(i).isEmpty()) order.add(i);
        }
        order.sort((x, y) -> Double.compare(ranks[y], ranks[x]));
        List<Integer> picked = new ArrayList<>(order.subList(0, Math.min(want, order.size())));
        picked.sort(Integer::compareTo);

        List<String> result = new ArrayList<>();
        for (int idx : picked) result.add(sentences.get(idx));
        return join(result);
    }

    /** 分句：中英文终结标点切分，过滤空句与超长句（>200 字符多为格式残留） */
    static List<String> splitSentences(String text) {
        List<String> out = new ArrayList<>();
        for (String s : text.split("(?<=[.!?。！？])\\s+|(?<=[。！？])")) {
            String t = s.trim();
            if (t.length() >= 15 && t.length() <= 200) out.add(t);
        }
        return out;
    }

    /** 词元化：英文小写词 / 中文单字 bigram */
    static List<String> tokenize(String sentence) {
        List<String> terms = new ArrayList<>();
        StringBuilder cjkBuffer = new StringBuilder();
        for (String raw : sentence.toLowerCase().split("[^a-z\\u4e00-\\u9fa5]+")) {
            if (raw.isEmpty()) continue;
            if (raw.chars().allMatch(c -> c >= 0x4e00 && c <= 0x9fa5)) {
                cjkBuffer.append(raw);
            } else if (raw.length() >= 2) {
                terms.add(raw);
            }
        }
        String cjk = cjkBuffer.toString();
        for (int i = 0; i + 2 <= cjk.length(); i++) {
            terms.add(cjk.substring(i, i + 2));
        }
        return terms;
    }

    /** PageRank 主循环；无边的孤立句得分为基础值 */
    static double[] pageRank(List<List<String>> termSets) {
        int n = termSets.size();
        double[] rank = new double[n];
        if (n == 0) return rank;
        java.util.Arrays.fill(rank, 1.0 / n);

        // 稀疏边表：weight[i][j] = 相似度；只建一次
        double[][] weight = new double[n][n];
        double[] outSum = new double[n];
        for (int i = 0; i < n; i++) {
            if (termSets.get(i).isEmpty()) continue;
            for (int j = i + 1; j < n; j++) {
                if (termSets.get(j).isEmpty()) continue;
                double w = sentenceSimilarity(termSets.get(i), termSets.get(j));
                if (w > 0) {
                    weight[i][j] = w;
                    weight[j][i] = w;
                    outSum[i] += w;
                    outSum[j] += w;
                }
            }
        }

        for (int iter = 0; iter < ITERATIONS; iter++) {
            double[] next = new double[n];
            for (int i = 0; i < n; i++) {
                double inbound = 0;
                for (int j = 0; j < n; j++) {
                    if (weight[j][i] > 0 && outSum[j] > 0) {
                        inbound += (weight[j][i] / outSum[j]) * rank[j];
                    }
                }
                next[i] = (1 - DAMPING) / n + DAMPING * inbound;
            }
            rank = next;
        }
        return rank;
    }

    /** 词重叠 / (log|A| + log|B|)：经典 TextRank 句相似度 */
    static double sentenceSimilarity(List<String> a, List<String> b) {
        if (a.isEmpty() || b.isEmpty()) return 0;
        Map<String, Boolean> setA = new LinkedHashMap<>();
        a.forEach(t -> setA.put(t, Boolean.TRUE));
        int overlap = 0;
        for (String t : new java.util.LinkedHashSet<>(b)) {
            if (setA.containsKey(t)) overlap++;
        }
        if (overlap == 0) return 0;
        return overlap / (Math.log(a.size()) + Math.log(b.size()));
    }

    private static String join(List<String> sentences) {
        StringBuilder sb = new StringBuilder();
        for (String s : sentences) {
            if (sb.length() > 0) sb.append(" ");
            sb.append(s);
        }
        String text = sb.toString();
        return text.length() > 260 ? text.substring(0, 258) + "…" : text;
    }
}
