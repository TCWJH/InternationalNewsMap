package com.mohong.newsmap.config;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

/**
 * SSE 广播中心：管理所有已连接的客户端，当新闻数据变更时推送通知。
 */
@Component
public class SseBroadcaster {

    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();

    /**
     * 注册新的 SSE 连接。
     */
    public SseEmitter createEmitter() {
        SseEmitter emitter = new SseEmitter(0L); // 无超时
        emitters.add(emitter);

        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(e -> emitters.remove(emitter));

        return emitter;
    }

    /**
     * 一轮采集结束后广播「本轮各国新增条数」。
     *
     * 改造前是每条新闻各广播一次 created:id，一轮 26 条新闻 = 26 次推送 = 客户端 26 次
     * 全量重拉；改成一轮一条汇总后，客户端只需拉一次，且能按国家精准失效缓存。
     * 载荷格式：batch:CHINA=3,USA=5（国家代码=新增条数，逗号分隔）。
     */
    public void broadcastBatch(Map<String, Integer> newByCountry) {
        if (newByCountry == null || newByCountry.isEmpty()) {
            return;
        }
        String payload = newByCountry.entrySet().stream()
                .map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining(","));
        broadcastNewsUpdate("batch:" + payload);
    }

    /**
     * 向所有已连接客户端广播新闻更新事件。
     */
    public void broadcastNewsUpdate(String message) {
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event()
                        .name("news-update")
                        .data(message != null ? message : ""));
            } catch (Exception e) {
                emitters.remove(emitter);
            }
        }
    }
}
