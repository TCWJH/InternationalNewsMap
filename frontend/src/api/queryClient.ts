import { QueryClient } from '@tanstack/react-query';

/**
 * 全局唯一的 QueryClient。
 * 单独成模块是为了让 authStore（logout 时清缓存）与 App.tsx 共享同一实例，
 * 避免循环 import。
 */
export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      refetchOnWindowFocus: false,
      retry: 1,
    },
  },
});
