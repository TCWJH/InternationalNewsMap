package com.mohong.newsmap.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LLMService 离线单测：无 API key 场景下的降级行为 + 输出解析的纯函数。
 * 真实调用链路（硅基流动端点）不在单测覆盖范围——key 属于环境配置。
 */
class LLMServiceTest {

    @Test
    @DisplayName("无 API key 时 available() 为 false，所有落点安全降级")
    void disabledWithoutKey() {
        LLMService service = new LLMService();
        assertFalse(service.available());
        assertEquals(Optional.empty(), service.classifyTag("油价上涨", null));
        assertNull(service.eventSummary("测试事件", List.of("标题1", "标题2"), List.of()));
        assertNull(service.weeklyNarrative("2026-11-02 ~ 2026-11-08",
                java.util.Map.of("报道总数", 100), List.of("[美国/POLITICS] 中期选举")));
    }

    @Test
    @DisplayName("extractJsonField：裸 JSON 直接解析")
    void plainJson() {
        assertEquals("POLITICS", LLMService.extractJsonField("{\"tag\":\"POLITICS\"}", "tag"));
    }

    @Test
    @DisplayName("extractJsonField：容忍 think 思考块与 markdown 围栏")
    void jsonWithNoise() {
        String withThink = "<think>用户想让我分类…我觉得是 POLITICS</think>\n```json\n{\"tag\":\"POLITICS\"}\n```";
        assertEquals("POLITICS", LLMService.extractJsonField(withThink, "tag"));
    }

    @Test
    @DisplayName("extractJsonField：前后有说明文字也能定位 JSON")
    void jsonWithProse() {
        assertEquals("SPORTS",
                LLMService.extractJsonField("分类结果如下：{\"tag\": \"SPORTS\"} 希望有帮助", "tag"));
    }

    @Test
    @DisplayName("extractJsonField：垃圾输出返回 null 而不是抛异常")
    void garbageReturnsNull() {
        assertNull(LLMService.extractJsonField("我觉得这条新闻很难归类", "tag"));
        assertNull(LLMService.extractJsonField(null, "tag"));
        assertNull(LLMService.extractJsonField("{\"other\":1}", "tag"));
    }

    @Test
    @DisplayName("extractJsonField：值两侧空白被清理")
    void trimsValue() {
        assertEquals("ENERGY", LLMService.extractJsonField("{\"tag\": \"  ENERGY  \"}", "tag"));
    }

    @Test
    @DisplayName("未配置 key 时状态说明为「未配置」且无熔断")
    void statusNoteWithoutKey() {
        LLMService service = new LLMService();
        assertEquals(0, service.cooldownRemainingSeconds());
        assertTrue(service.statusNote().contains("未配置"));
    }

    @Test
    @DisplayName("连续 3 次余额类失败触发熔断，且退避时长远超常规档")
    void breakerOpensOnBillingFailure() throws Exception {
        LLMService service = new LLMService();
        setField(service, "apiKey", "sk-test");
        assertTrue(service.available());
        for (int i = 0; i < 3; i++) {
            invokeRecordFailure(service, "HTTP 402 {\"code\":30001,\"message\":\"balance is insufficient\"}");
        }
        assertFalse(service.available(), "熔断后不应再发请求");
        assertTrue(service.cooldownRemainingSeconds() > 5 * 3600, "余额类故障应按 6 小时档退避");
        assertTrue(service.statusNote().contains("熔断中"));
    }

    @Test
    @DisplayName("熔断中成功一次即恢复（reset 语义）")
    void breakerResetsOnSuccess() throws Exception {
        LLMService service = new LLMService();
        setField(service, "apiKey", "sk-test");
        for (int i = 0; i < 3; i++) {
            invokeRecordFailure(service, "HTTP 429 rate limited");
        }
        assertFalse(service.available());
        java.lang.reflect.Method reset = LLMService.class.getDeclaredMethod("recordSuccess");
        reset.setAccessible(true);
        reset.invoke(service);
        assertTrue(service.available());
        assertEquals(0, service.cooldownRemainingSeconds());
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        java.lang.reflect.Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static void invokeRecordFailure(Object target, String reason) throws Exception {
        java.lang.reflect.Method m = target.getClass().getDeclaredMethod("recordFailure", String.class);
        m.setAccessible(true);
        m.invoke(target, reason);
    }
}
