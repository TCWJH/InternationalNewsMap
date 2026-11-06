package com.mohong.newsmap.config;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 在线用户监听器
 * 通过 HttpSession 生命周期事件跟踪在线用户数量和会话信息。
 * - sessionCreated: 新会话创建时在线数 +1
 * - sessionDestroyed: 会话销毁时在线数 -1
 * - 提供 getOnlineCount / getOnlineSessions 供其他组件查询
 *
 * 注意：只以 Spring @Component 注册，不要同时加 @WebListener——
 * @ServletComponentScan 与 bean 自动注册会各挂一份监听器，在线数翻倍。
 */
@Component
public class OnlineUserListener implements HttpSessionListener, ServletContextListener {

    private static final Logger log = LoggerFactory.getLogger(OnlineUserListener.class);

    /** 当前在线用户数（原子操作保证线程安全） */
    private static final AtomicInteger onlineCount = new AtomicInteger(0);

    /** 在线会话 ID 集合（线程安全） */
    private static final Set<String> onlineSessions =
            Collections.newSetFromMap(new ConcurrentHashMap<>());

    /** Servlet 上下文属性名 — 在线人数 */
    private static final String ATTR_ONLINE_COUNT = "onlineCount";

    // ==================== HttpSessionListener ====================

    @Override
    public void sessionCreated(HttpSessionEvent se) {
        String sessionId = se.getSession().getId();
        onlineSessions.add(sessionId);
        int count = onlineCount.incrementAndGet();

        // 同步到 ServletContext，JSP/模板等可直接读取
        se.getSession().getServletContext().setAttribute(ATTR_ONLINE_COUNT, count);

        log.debug("[OnlineUserListener] 会话创建: {}，当前在线人数: {}", sessionId, count);
    }

    @Override
    public void sessionDestroyed(HttpSessionEvent se) {
        String sessionId = se.getSession().getId();
        onlineSessions.remove(sessionId);
        int count = onlineCount.decrementAndGet();
        if (count < 0) {
            count = onlineCount.getAndSet(0);
        }

        se.getSession().getServletContext().setAttribute(ATTR_ONLINE_COUNT, count);

        log.debug("[OnlineUserListener] 会话销毁: {}，当前在线人数: {}", sessionId, count);
    }

    // ==================== ServletContextListener ====================

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        sce.getServletContext().setAttribute(ATTR_ONLINE_COUNT, 0);
        log.info("[OnlineUserListener] 上下文初始化，在线计数器已重置");
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        onlineSessions.clear();
        onlineCount.set(0);
        log.info("[OnlineUserListener] 上下文销毁，在线数据已清理");
    }

    // ==================== 静态查询方法 ====================

    /**
     * 获取当前在线用户数
     */
    public static int getOnlineCount() {
        return onlineCount.get();
    }

    /**
     * 获取当前在线会话 ID 集合（只读视图）
     */
    public static Set<String> getOnlineSessions() {
        return Collections.unmodifiableSet(onlineSessions);
    }
}
