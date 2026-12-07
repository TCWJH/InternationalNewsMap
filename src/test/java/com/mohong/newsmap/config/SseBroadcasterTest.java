package com.mohong.newsmap.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * SseBroadcaster 测试：校验批量广播载荷格式、连接管理与发送失败剔除。
 *
 * <p>不依赖真实 HTTP 连接：载荷格式用覆写 broadcastNewsUpdate 的子类捕获，
 * 发送/剔除用反射注入 mock SseEmitter。
 */
class SseBroadcasterTest {

    @Test
    @DisplayName("broadcastBatch：多国载荷格式为 batch:CODE=count,...")
    void broadcastBatchFormatsMultiCountryPayload() {
        CapturingSseBroadcaster broadcaster = new CapturingSseBroadcaster();
        Map<String, Integer> newByCountry = new LinkedHashMap<>();
        newByCountry.put("CHINA", 3);
        newByCountry.put("USA", 5);

        broadcaster.broadcastBatch(newByCountry);

        assertEquals(List.of("batch:CHINA=3,USA=5"), broadcaster.messages);
    }

    @Test
    @DisplayName("broadcastBatch：单国载荷")
    void broadcastBatchFormatsSingleCountryPayload() {
        CapturingSseBroadcaster broadcaster = new CapturingSseBroadcaster();
        broadcaster.broadcastBatch(Map.of("JAPAN", 1));

        assertEquals(List.of("batch:JAPAN=1"), broadcaster.messages);
    }

    @Test
    @DisplayName("broadcastBatch：null / 空 map 不广播")
    void broadcastBatchIgnoresEmptyInput() {
        CapturingSseBroadcaster broadcaster = new CapturingSseBroadcaster();

        broadcaster.broadcastBatch(null);
        broadcaster.broadcastBatch(Map.of());

        assertTrue(broadcaster.messages.isEmpty());
    }

    @Test
    @DisplayName("createEmitter：注册连接并设置无超时")
    void createEmitterRegistersEmitter() throws Exception {
        SseBroadcaster broadcaster = new SseBroadcaster();

        SseEmitter emitter = broadcaster.createEmitter();

        assertNotNull(emitter);
        assertEquals(Long.valueOf(0L), emitter.getTimeout());
        assertEquals(1, emittersOf(broadcaster).size());
    }

    @Test
    @DisplayName("broadcastNewsUpdate：向已连接 emitter 发送事件")
    void broadcastSendsToConnectedEmitters() throws Exception {
        SseBroadcaster broadcaster = new SseBroadcaster();
        SseEmitter emitter = mock(SseEmitter.class);
        emittersOf(broadcaster).add(emitter);

        broadcaster.broadcastNewsUpdate("hello");

        verify(emitter, times(1)).send(any(SseEmitter.SseEventBuilder.class));
        assertEquals(1, emittersOf(broadcaster).size());
    }

    @Test
    @DisplayName("broadcastNewsUpdate：发送抛异常时剔除该 emitter，后续不再发送")
    void broadcastRemovesFailingEmitter() throws Exception {
        SseBroadcaster broadcaster = new SseBroadcaster();
        SseEmitter emitter = mock(SseEmitter.class);
        doThrow(new IOException("client gone"))
                .when(emitter).send(any(SseEmitter.SseEventBuilder.class));
        emittersOf(broadcaster).add(emitter);

        broadcaster.broadcastNewsUpdate("first");
        assertTrue(emittersOf(broadcaster).isEmpty());

        broadcaster.broadcastNewsUpdate("second");
        verify(emitter, times(1)).send(any(SseEmitter.SseEventBuilder.class));
    }

    @SuppressWarnings("unchecked")
    private static List<SseEmitter> emittersOf(SseBroadcaster broadcaster) throws Exception {
        Field field = SseBroadcaster.class.getDeclaredField("emitters");
        field.setAccessible(true);
        return (List<SseEmitter>) field.get(broadcaster);
    }

    /** 覆写 broadcastNewsUpdate 捕获 broadcastBatch 生成的载荷，避免真实发送。 */
    private static class CapturingSseBroadcaster extends SseBroadcaster {
        private final List<String> messages = new ArrayList<>();

        @Override
        public void broadcastNewsUpdate(String message) {
            messages.add(message);
        }
    }
}
