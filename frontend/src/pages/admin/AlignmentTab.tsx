import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { adminApi } from '@/api/admin';
import type { AlignmentSuggestion, AlignmentReport } from '@/api/admin';
import styles from './AdminPage.module.css';

/** 跨事件对齐（P1）：只读扫描，人工评估合并建议的精度 */
export function AlignmentTab() {
  const [scanSeq, setScanSeq] = useState(0);
  const { data, isLoading, isFetching } = useQuery({
    queryKey: ['admin', 'alignment', scanSeq],
    // 首次走服务端缓存，点「重新扫描」才强制重算
    queryFn: async () =>
      (await adminApi.getAlignmentSuggestions({ days: 14, threshold: 0.75, refresh: scanSeq > 0 })).data,
  });

  if (isLoading) return <div className={styles.loading}>扫描中（首次约数秒）…</div>;

  const report = data as AlignmentReport | undefined;
  const list: AlignmentSuggestion[] = report?.suggestions || [];

  return (
    <div>
      <div className={styles.auditToolbar}>
        <span className={styles.auditHint}>
          P1 只读验证：按「主体国」而非国家字段划分候选，向量余弦 ≥ 0.78 → 高置信（共享锚点只在排序时加分，
          不再作为硬门）；{report?.threshold ?? 0.75}~0.78 → 模糊带。<b>本页不合并任何数据</b>，只用于评估误并率。
        </span>
        <button className={styles.actionBtn} disabled={isFetching} onClick={() => setScanSeq((n) => n + 1)}>
          {isFetching ? '扫描中…' : '重新扫描'}
        </button>
      </div>

      {report && (
        <div className={styles.alignStats}>
          <span className={styles.alignStat}>扫描事件 <strong>{report.scannedEvents}</strong></span>
          <span className={styles.alignStat}>跨主体国候选 <strong>{report.crossCountryPairs}</strong> 对</span>
          <span className={styles.alignStat}>向量通过 <strong>{report.passedVector}</strong> 对</span>
          <span className={styles.alignStat}>高置信 <strong>{report.highCount}</strong></span>
          <span className={styles.alignStat}>模糊带 <strong>{report.fuzzyCount}</strong></span>
          {report.skippedNoVector > 0 && (
            <span className={styles.alignStat}>无向量跳过 <strong>{report.skippedNoVector}</strong></span>
          )}
          <span className={styles.alignStat}>
            扫描于 {new Date(report.scannedAt).toLocaleTimeString('zh-CN', { hour12: false })}
          </span>
        </div>
      )}

      {report?.truncated && (
        <div className={styles.alignWarn}>
          事件数超过单次上限（5000），本次只扫描了最近的一部分。缩小回看天数可提高覆盖完整性。
        </div>
      )}

      {list.map((s) => (
        <div key={`${s.viewAId}-${s.viewBId}`} className={styles.auditCard}>
          <div className={styles.alignCardHeader}>
            <span className={`${styles.verdictChip} ${s.verdict === 'HIGH' ? styles.verdictHigh : styles.verdictFuzzy}`}>
              {s.verdict === 'HIGH'
                ? (s.sharedAnchors.length > 0 ? '高置信·锚点确认' : '高置信·纯向量')
                : '模糊带'}
            </span>
            <span className={styles.alignScore}>{s.score.toFixed(2)}</span>
            <span className={styles.anchorList}>
              {s.sharedAnchors.length > 0
                ? s.sharedAnchors.map((a) => <span key={a} className={styles.anchorChip}>{a}</span>)
                : <span className={styles.alignNoAnchor}>无共享锚点</span>}
            </span>
          </div>
          <div className={styles.alignPair}>
            <AlignmentSide viewId={s.viewAId} title={s.viewATitle} country={s.viewACountry}
                           subject={s.viewASubject} basis={s.viewASubjectBasis} tag="A" />
            <AlignmentSide viewId={s.viewBId} title={s.viewBTitle} country={s.viewBCountry}
                           subject={s.viewBSubject} basis={s.viewBSubjectBasis} tag="B" />
          </div>
        </div>
      ))}

      {report && list.length === 0 && (
        <div className={styles.loading}>
          近 {report.days} 天没有达到阈值的跨国家事件对。可能是数据量不足（当前多数新闻来自单一通道），
          也可能阈值偏高。
        </div>
      )}
    </div>
  );
}

function AlignmentSide({ viewId, title, country, subject, basis, tag }: {
  viewId: number; title: string; country: string | null;
  subject: string | null; basis: string; tag: string;
}) {
  const mismatch = country && subject && country !== subject;
  return (
    <div className={styles.alignSide}>
      <span className={styles.alignSideTag}>{tag}</span>
      <span className={styles.alignSideCountry}>
        #{viewId} · {country ?? '—'}
        {mismatch && <span className={styles.alignSubject}> → 主体 {subject}（{basis}）</span>}
        {!mismatch && subject && <span className={styles.alignSubject}>（{basis}）</span>}
      </span>
      <span className={styles.alignSideTitle}>{title}</span>
    </div>
  );
}
