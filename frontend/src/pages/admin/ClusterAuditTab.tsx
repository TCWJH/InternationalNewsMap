import { useState } from 'react';
import { TAG_LABELS_SHORT as TAG_LABELS } from '@/data/tagLabels';
import { useQuery } from '@tanstack/react-query';
import { adminApi } from '@/api/admin';
import type { ClusterAuditEvent } from '@/api/admin';
import styles from './AdminPage.module.css';

const AUDIT_THRESHOLD = 0.28;

function scoreClass(score: number): string {
  if (score >= AUDIT_THRESHOLD + 0.15) return styles.scoreHigh;
  if (score >= AUDIT_THRESHOLD) return styles.scoreMid;
  return styles.scoreLow;
}

/** 聚类质检：随机抽活跃事件，人工评估归并质量 */
export function ClusterAuditTab() {
  const [seed, setSeed] = useState(0);
  const { data, isLoading } = useQuery({
    queryKey: ['admin', 'clusterAudit', seed],
    queryFn: async () => (await adminApi.getClusterAudit(8)).data,
  });

  if (isLoading) return <div className={styles.loading}>加载中...</div>;

  return (
    <div>
      <div className={styles.auditToolbar}>
        <span className={styles.auditHint}>
          每个事件列出成员标题与归并得分（阈值 {AUDIT_THRESHOLD}）。得分压着阈值 → 关键词稀释或疑似误归；
          全部远超阈值 → 凝聚良好。判断依据：同一事件内的标题应描述同一件事。
        </span>
        <button className={styles.actionBtn} onClick={() => setSeed((s) => s + 1)}>换一批</button>
      </div>
      {(data || []).map((ev: ClusterAuditEvent) => (
        <div key={ev.eventId} className={styles.auditCard}>
          <div className={styles.auditHeader}>
            <span className={styles.auditTitle}>{ev.title}</span>
            <span className={styles.auditMeta}>
              #{ev.eventId} · {TAG_LABELS[ev.tag] || ev.tag} · {ev.newsCount} 条报道 · {ev.keywordCount} 个关键词
            </span>
          </div>
          <div className={styles.auditMembers}>
            {ev.members.map((m, i) => (
              <div key={i} className={styles.memberRow}>
                <span className={`${styles.memberScore} ${scoreClass(m.score)}`}>{m.score.toFixed(2)}</span>
                <span className={styles.memberTitle}>{m.title}</span>
              </div>
            ))}
          </div>
        </div>
      ))}
      {data && data.length === 0 && <div className={styles.loading}>没有符合条件的活跃事件</div>}
    </div>
  );
}
