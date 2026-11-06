import { useEffect, useRef, useState } from 'react';
import { useUiStore } from '@/stores/uiStore';
import { useAuthStore } from '@/stores/authStore';
import { useFollows, useFollowMutations } from '@/hooks/useFollows';
import { eventApi } from '@/api/events';
import type { EventSummary } from '@/types';
import styles from './EventTreePanel.module.css';

const TAG_LABELS: Record<string, string> = {
  TECH: '科技',
  ECONOMY: '经济',
  ENERGY: '能源',
  POLITICS: '政治',
  HEALTH: '卫生',
  DEFENSE: '防务',
  DISASTER: '灾害',
  JUSTICE: '司法',
  SPORTS: '体育',
  ENTERTAINMENT: '娱乐',
  GENERAL: '综合',
};

const DAY_OPTIONS = [7, 14, 30];

function formatTime(iso?: string): string {
  if (!iso) return '--';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  const mm = String(d.getMonth() + 1).padStart(2, '0');
  const dd = String(d.getDate()).padStart(2, '0');
  const hh = String(d.getHours()).padStart(2, '0');
  const mi = String(d.getMinutes()).padStart(2, '0');
  return `${mm}-${dd} ${hh}:${mi}`;
}

function severityClass(severity: string): string {
  if (severity === 'CRIT') return styles.crit;
  if (severity === 'WARN') return styles.warn;
  return styles.stbl;
}

export function EventTreePanel() {
  const isOpen = useUiStore((s) => s.isEventPanelOpen);
  const closeEventPanel = useUiStore((s) => s.closeEventPanel);
  const openNewsDetail = useUiStore((s) => s.openNewsDetail);

  const isAuthenticated = useAuthStore((s) => s.isAuthenticated);
  const openLogin = useUiStore((s) => s.openLogin);
  const { data: follows } = useFollows();
  const { add: addFollow } = useFollowMutations();
  const followedEventIds = new Set((follows ?? []).filter((f) => f.type === 'EVENT').map((f) => f.targetValue));

  const toggleEventFollow = (eventId: number) => {
    if (!isAuthenticated) { openLogin(); return; }
    const value = String(eventId);
    if (!followedEventIds.has(value)) addFollow.mutate({ type: 'EVENT', targetValue: value });
  };

  const [days, setDays] = useState(14);
  const [events, setEvents] = useState<EventSummary[]>([]);
  const [loading, setLoading] = useState(false);
  const [expandedId, setExpandedId] = useState<number | null>(null);
  const [detail, setDetail] = useState<EventSummary | null>(null);

  useEffect(() => {
    if (!isOpen) return;
    let alive = true;
    setLoading(true);
    eventApi
      .list(days, 60)
      .then((res) => {
        if (alive) setEvents(Array.isArray(res.data) ? res.data : []);
      })
      .catch(() => {
        if (alive) setEvents([]);
      })
      .finally(() => {
        if (alive) setLoading(false);
      });
    setExpandedId(null);
    setDetail(null);
    return () => {
      alive = false;
    };
  }, [isOpen, days]);

  // 请求序号守卫：快速连点两个事件时，只有最后一次点击的响应才会渲染
  const detailReqRef = useRef(0);

  const handleExpand = async (id: number) => {
    if (expandedId === id) {
      setExpandedId(null);
      setDetail(null);
      return;
    }
    const req = ++detailReqRef.current;
    setExpandedId(id);
    setDetail(null);
    try {
      const res = await eventApi.detail(id);
      if (req === detailReqRef.current) setDetail(res.data);
    } catch {
      if (req === detailReqRef.current) setDetail(null);
    }
  };

  return (
    <div className={`${styles.panel} ${isOpen ? styles.open : ''}`}>
      <div className={styles.header}>
        <span className={styles.title}>事件脉络</span>
        <span className={styles.subtitle}>EVENT CHAIN</span>
        <span className={styles.closeBtn} onClick={closeEventPanel}>✕</span>
      </div>

      <div className={styles.filters}>
        {DAY_OPTIONS.map((d) => (
          <button
            key={d}
            className={`${styles.filterBtn} ${days === d ? styles.active : ''}`}
            onClick={() => setDays(d)}
          >
            近 {d} 天
          </button>
        ))}
        <span className={styles.count}>{events.length} 个事件</span>
      </div>

      <div className={styles.body}>
        {loading && <div className={styles.hint}>正在加载事件链...</div>}
        {!loading && events.length === 0 && (
          <div className={styles.hint}>
            暂无活跃事件
            <br />
            <span className={styles.hintSub}>新闻采集后会自动按事件归并</span>
          </div>
        )}

        {events.map((event) => {
          const expanded = expandedId === event.id;
          const chain = detail?.news ?? [];
          return (
            <div key={event.id} className={`${styles.event} ${expanded ? styles.eventOpen : ''}`}>
              <div className={styles.eventHead} onClick={() => handleExpand(event.id)}>
                <span className={`${styles.severityBar} ${severityClass(event.severity)}`} />
                <div className={styles.eventMain}>
                  <div className={styles.eventTitle}>{event.title}</div>
                  <div className={styles.eventMeta}>
                    <span>{event.countryName || event.countryCode}</span>
                    <span className={styles.sep}>·</span>
                    <span>{TAG_LABELS[event.tag] || event.tag}</span>
                    <span className={styles.sep}>·</span>
                    <span>{event.newsCount} 条报道</span>
                    <span className={styles.sep}>·</span>
                    <span>追踪 {event.trackedDays || 1} 天</span>
                  </div>
                </div>
                <button
                  className={`${styles.followBtn} ${followedEventIds.has(String(event.id)) ? styles.following : ''}`}
                  onClick={(e) => {
                    e.stopPropagation();
                    toggleEventFollow(event.id);
                  }}
                  title={followedEventIds.has(String(event.id)) ? '已关注该事件' : '关注该事件，有新进展时提示'}
                >
                  {followedEventIds.has(String(event.id)) ? '✦' : '☆'}
                </button>
                <span className={`${styles.chevron} ${expanded ? styles.chevronOpen : ''}`}>›</span>
              </div>

              {expanded && (
                <div className={styles.tree}>
                  {detail === null && <div className={styles.hintSub}>加载时间线...</div>}

                  {detail !== null && (
                    <ul className={styles.chain}>
                      {chain.map((n, idx) => (
                        <li key={n.id} className={styles.node}>
                          <span className={`${styles.nodeDot} ${severityClass(n.severity)}`} />
                          <div
                            className={styles.nodeBody}
                            onClick={(e) => {
                              e.stopPropagation();
                              openNewsDetail(n.id);
                            }}
                          >
                            <div className={styles.nodeTitle}>
                              {idx === 0 && <span className={styles.originTag}>起点</span>}
                              {n.title}
                            </div>
                            {n.summary && <div className={styles.nodeSummary}>{n.summary}</div>}
                            <div className={styles.nodeMeta}>
                              <span className={styles.nodeFlag}>{n.countryCode}</span>
                              {formatTime(n.publishedAt)} · {TAG_LABELS[n.tag] || n.tag}
                            </div>
                          </div>
                        </li>
                      ))}
                    </ul>
                  )}

                  {detail !== null && chain.length === 0 && (
                    <div className={styles.onlyOne}>该事件暂无有效报道</div>
                  )}
                </div>
              )}
            </div>
          );
        })}
      </div>
    </div>
  );
}
