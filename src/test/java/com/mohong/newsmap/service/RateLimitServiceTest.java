package com.mohong.newsmap.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * RateLimitService 单元测试。
 * 覆盖固定窗口限流、IP 维度隔离、未注册动作与异常输入的放行、窗口过期重置。
 */
class RateLimitServiceTest {

    private final RateLimitService service = new RateLimitService();

    @AfterEach
    void tearDown() {
        service.shutdown();
    }

    @Test
    @DisplayName("注册限流：窗口内第 6 次被拒")
    void registerAllowsFivePerWindow() {
        String ip = "10.0.0.1";
        for (int i = 0; i < 5; i++) {
            assertTrue(service.tryAcquire("register", ip), "第 " + (i + 1) + " 次应放行");
        }
        assertFalse(service.tryAcquire("register", ip), "第 6 次应被限流");
    }

    @Test
    @DisplayName("不同 IP 互不影响")
    void differentIpsAreIndependent() {
        for (int i = 0; i < 5; i++) {
            assertTrue(service.tryAcquire("register", "10.0.0.2"));
        }
        assertFalse(service.tryAcquire("register", "10.0.0.2"));
        assertTrue(service.tryAcquire("register", "10.0.0.3"), "另一 IP 应有独立配额");
    }

    @Test
    @DisplayName("同一 IP 不同动作各自计数")
    void actionsAreCountedSeparately() {
        String ip = "10.0.0.4";
        for (int i = 0; i < 3; i++) {
            assertTrue(service.tryAcquire("send-verify-code", ip));
        }
        assertFalse(service.tryAcquire("send-verify-code", ip), "验证码第 4 次应被限流");
        assertTrue(service.tryAcquire("register", ip), "另一动作配额不受影响");
    }

    @Test
    @DisplayName("未注册的动作不限制")
    void unknownActionIsAllowed() {
        assertTrue(service.tryAcquire("not-a-rule", "10.0.0.5"));
    }

    @Test
    @DisplayName("IP 为 null 或空白时放行")
    void nullOrBlankIpIsAllowed() {
        assertTrue(service.tryAcquire("register", null));
        assertTrue(service.tryAcquire("register", "  "));
    }

    @Test
    @DisplayName("窗口过期后配额重置")
    void windowExpiryResetsQuota() throws Exception {
        String ip = "10.0.0.6";
        for (int i = 0; i < 5; i++) {
            assertTrue(service.tryAcquire("register", ip));
        }
        assertFalse(service.tryAcquire("register", ip));

        // 通过反射把该 IP 的窗口起始时间改到 2 分钟前，模拟窗口过期
        Field countersField = RateLimitService.class.getDeclaredField("counters");
        countersField.setAccessible(true);
        @SuppressWarnings("unchecked")
        ConcurrentHashMap<String, long[]> counters =
                (ConcurrentHashMap<String, long[]>) countersField.get(service);
        long[] slot = counters.get("register:" + ip);
        slot[0] = System.currentTimeMillis() - 120_000;

        assertTrue(service.tryAcquire("register", ip), "窗口过期后应重新放行");
    }
}
