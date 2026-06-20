package com.mohong.newsmap.config;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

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
