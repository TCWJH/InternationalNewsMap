import { useReadStore } from '@/stores/readStore';

/** 把订阅的未读报道批量标记为本地已读 */
export function openNewsDetailFromList(newsIds: number[]): void {
  if (!newsIds || newsIds.length === 0) return;
  useReadStore.getState().markManyRead(newsIds);
}
