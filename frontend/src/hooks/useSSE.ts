import { useEffect, useRef, useCallback } from 'react';
import { useQueryClient } from '@tanstack/react-query';

const SSE_URL = '/InternationalNewsMap/api/news/stream';
const MAX_RETRIES = 3;
const POLL_INTERVAL = 5 * 60 * 1000; // 5 分钟轮询后备

/**
 * SSE 实时推送 hook
 * 连接 /api/news/stream，收到 news-update 事件时 invalidate 所有 news 查询
 */
export function useSSE() {
  const queryClient = useQueryClient();
  const eventSourceRef = useRef<EventSource | null>(null);
  const retryCountRef = useRef(0);
  const retryTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  const invalidateNews = useCallback(() => {
    queryClient.invalidateQueries({ queryKey: ['news'] });
  }, [queryClient]);

  const connectRef = useRef<() => void>(() => {});

  const connect = useCallback(() => {
    if (eventSourceRef.current) {
      eventSourceRef.current.close();
    }

    const es = new EventSource(SSE_URL);
    eventSourceRef.current = es;

    es.addEventListener('news-update', () => {
      retryCountRef.current = 0; // 成功收到消息，重置重试计数
      invalidateNews();
    });

    es.onerror = () => {
      es.close();
      eventSourceRef.current = null;

      if (retryCountRef.current < MAX_RETRIES) {
        const delay = Math.pow(2, retryCountRef.current) * 1000; // 1s, 2s, 4s
        retryCountRef.current++;
        retryTimerRef.current = setTimeout(() => connectRef.current(), delay);
      }
      // 超过最大重试次数后静默降级，依赖 TanStack Query 的 staleTime 自动刷新
    };

    es.onopen = () => {
      retryCountRef.current = 0;
    };
  }, [invalidateNews]);

  useEffect(() => {
    connectRef.current = connect; // ref 赋值放在 effect 内（渲染期禁止写 ref）
    connect();

    // 页面可见性变化时重连
    const handleVisibility = () => {
      if (!document.hidden) {
        connect();
      }
    };
    document.addEventListener('visibilitychange', handleVisibility);

    // 后备轮询
    const pollTimer = setInterval(invalidateNews, POLL_INTERVAL);

    return () => {
      document.removeEventListener('visibilitychange', handleVisibility);
      clearInterval(pollTimer);
      if (retryTimerRef.current !== null) {
        clearTimeout(retryTimerRef.current);
      }
      eventSourceRef.current?.close();
      eventSourceRef.current = null;
    };
  }, [connect, invalidateNews]);
}
