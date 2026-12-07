import { useEffect, useRef, useCallback } from 'react';
import { useQueryClient } from '@tanstack/react-query';

const SSE_URL = '/InternationalNewsMap/api/news/stream';
const MAX_RETRIES = 3;
/** 仅当 SSE 彻底降级后才启用的后备轮询（正常时一次都不该触发） */
const POLL_INTERVAL = 5 * 60 * 1000;
/** 一轮推送内可能连发多条 batch，合并成一次缓存失效 */
const BATCH_DEBOUNCE = 300;

/**
 * 解析后端汇总载荷：`batch:CHINA=3,USA=5` → ['CHINA', 'USA']。
 * 解析不出国家代码时返回空数组，调用方退化为整组失效。
 */
function parseBatchCodes(payload: string): string[] {
  return payload
    .replace(/^batch:/, '')
    .split(',')
    .map((pair) => pair.split('=')[0]?.trim() ?? '')
    .filter((code) => code.length > 0);
}

/**
 * SSE 实时推送 hook。
 *
 * 后端一轮采集只在轮末广播一条 `batch:CODE=n,...`（而不是每条新闻各推一次）。
 * 前端据此只失效「首页全量」+「受影响国家」+「统计」三类查询，
 * 不再像旧版那样一条消息就把 `['news']` 下所有缓存全部打掉。
 * 后备轮询只在 SSE 重试耗尽后启动，连接恢复即停止。
 */
export function useSSE() {
  const queryClient = useQueryClient();
  const eventSourceRef = useRef<EventSource | null>(null);
  const retryCountRef = useRef(0);
  const retryTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const pollTimerRef = useRef<ReturnType<typeof setInterval> | null>(null);
  const batchTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const pendingCodesRef = useRef<Set<string>>(new Set());

  const flushBatch = useCallback(() => {
    batchTimerRef.current = null;
    const codes = pendingCodesRef.current;
    pendingCodesRef.current = new Set();

    queryClient.invalidateQueries({ queryKey: ['news', 'all'] });
    queryClient.invalidateQueries({ queryKey: ['news', 'statistics'] });
    codes.forEach((code) =>
      queryClient.invalidateQueries({ queryKey: ['news', 'country', code] })
    );
  }, [queryClient]);

  const stopPolling = useCallback(() => {
    if (pollTimerRef.current !== null) {
      clearInterval(pollTimerRef.current);
      pollTimerRef.current = null;
    }
  }, []);

  const startPolling = useCallback(() => {
    if (pollTimerRef.current !== null) return;
    pollTimerRef.current = setInterval(() => {
      queryClient.invalidateQueries({ queryKey: ['news', 'all'] });
    }, POLL_INTERVAL);
  }, [queryClient]);

  const connectRef = useRef<() => void>(() => {});

  const connect = useCallback(() => {
    if (eventSourceRef.current) {
      eventSourceRef.current.close();
    }

    const es = new EventSource(SSE_URL);
    eventSourceRef.current = es;

    es.addEventListener('news-update', (event) => {
      retryCountRef.current = 0;
      const payload = (event as MessageEvent<string>).data ?? '';

      if (payload.startsWith('batch:')) {
        const codes = parseBatchCodes(payload);
        if (codes.length === 0) {
          queryClient.invalidateQueries({ queryKey: ['news', 'all'] });
          return;
        }
        codes.forEach((code) => pendingCodesRef.current.add(code));
        if (batchTimerRef.current === null) {
          batchTimerRef.current = setTimeout(flushBatch, BATCH_DEBOUNCE);
        }
        return;
      }

      // 兼容旧载荷（created:id / updated:id / deleted:id）：单条变更，整组失效即可
      queryClient.invalidateQueries({ queryKey: ['news'] });
    });

    es.onerror = () => {
      es.close();
      eventSourceRef.current = null;

      if (retryCountRef.current < MAX_RETRIES) {
        const delay = Math.pow(2, retryCountRef.current) * 1000; // 1s, 2s, 4s
        retryCountRef.current++;
        retryTimerRef.current = setTimeout(() => connectRef.current(), delay);
      } else {
        // 重试耗尽才降级为轮询；在此之前一次多余请求都不发
        startPolling();
      }
    };

    es.onopen = () => {
      retryCountRef.current = 0;
      stopPolling();
    };
  }, [flushBatch, queryClient, startPolling, stopPolling]);

  useEffect(() => {
    connectRef.current = connect; // ref 赋值放在 effect 内（渲染期禁止写 ref）
    connect();

    // 页面重新可见时重连（后台标签页的 SSE 常被浏览器挂起）
    const handleVisibility = () => {
      if (!document.hidden) {
        connect();
      }
    };
    document.addEventListener('visibilitychange', handleVisibility);

    return () => {
      document.removeEventListener('visibilitychange', handleVisibility);
      stopPolling();
      if (retryTimerRef.current !== null) {
        clearTimeout(retryTimerRef.current);
      }
      if (batchTimerRef.current !== null) {
        clearTimeout(batchTimerRef.current);
      }
      eventSourceRef.current?.close();
      eventSourceRef.current = null;
    };
  }, [connect, stopPolling]);
}
