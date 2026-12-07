import { useRef, useEffect, useMemo } from 'react';
import { useNewsCorrelations } from '@/hooks/useNewsData';
import { useMapStore } from '@/stores/mapStore';
import { echarts } from '@/hooks/useECharts';
import { useThemeStore, chartTheme } from '@/stores/themeStore';
import { useT, type I18nKey } from '@/i18n';
import styles from './CorrelationTab.module.css';

const CONT_COLORS: Record<string, string> = {
  asia: '#f2cc00',
  europe: '#ffa657',
  africa: '#56d364',
  northamerica: '#d29922',
  southamerica: '#f85149',
  oceania: '#58a6ff',
};

const CONT_LEGEND_KEYS: { key: string; i18nKey: I18nKey }[] = [
  { key: 'asia', i18nKey: 'regionAsia' },
  { key: 'europe', i18nKey: 'regionEurope' },
  { key: 'africa', i18nKey: 'regionAfrica' },
  { key: 'northamerica', i18nKey: 'regionNorthamerica' },
  { key: 'southamerica', i18nKey: 'regionSouthamerica' },
  { key: 'oceania', i18nKey: 'regionOceania' },
];

export function CorrelationTab() {
  const chartRef = useRef<HTMLDivElement>(null);
  const { data: correlations, isLoading } = useNewsCorrelations();
  const countryToContinentMap = useMapStore((s) => s.countryToContinentMap);
  const theme = useThemeStore((s) => s.theme);
  const t = useT();
  // 大洲图例随界面语言（复用区域视角 region* 键）
  const contLegend = useMemo(
    () => CONT_LEGEND_KEYS.map((c) => ({ key: c.key, label: t(c.i18nKey) })),
    [t]
  );
  // chartTheme 每次调用返回新对象，必须 memo 稳定引用，否则 effect 每次渲染都重建图表
  const ct = useMemo(() => chartTheme(theme), [theme]);

  useEffect(() => {
    if (!correlations || !chartRef.current) return;

    const chart = echarts.getInstanceByDom(chartRef.current) ?? echarts.init(chartRef.current);

    // 构建节点：code → 中文名
    const nameMap: Record<string, string> = {};
    correlations.forEach((link) => {
      nameMap[link.sourceCode] = link.sourceNameCn;
      nameMap[link.targetCode] = link.targetNameCn;
    });

    // 连接度 → 节点大小（枢纽国更大）
    const degree: Record<string, number> = {};
    correlations.forEach((link) => {
      degree[link.sourceCode] = (degree[link.sourceCode] || 0) + 1;
      degree[link.targetCode] = (degree[link.targetCode] || 0) + 1;
    });

    const nodes = Object.keys(nameMap).map((code) => {
      const cont = countryToContinentMap[code] || 'asia';
      const color = CONT_COLORS[cont] || '#f2cc00';
      const deg = degree[code] || 1;
      return {
        name: code,
        label: code,
        itemStyle: {
          color,
          borderColor: 'rgba(0,0,0,0.45)',
          borderWidth: 1,
          shadowBlur: 14,
          shadowColor: color + '66',
        },
        symbolSize: Math.min(14 + deg * 4.5, 44),
        // 自定义字段：tooltip 用
        zhName: nameMap[code],
        deg,
      };
    });

    const links = correlations.map((link) => {
      const srcColor = CONT_COLORS[countryToContinentMap[link.sourceCode] || 'asia'] || '#f2cc00';
      return {
        source: link.sourceCode,
        target: link.targetCode,
        value: link.count,
        lineStyle: {
          width: Math.min(1.2 + link.count * 0.9, 7),
          color: srcColor + '55',
          curveness: 0.22,
        },
      };
    });

    chart.setOption(
      {
        backgroundColor: 'transparent',
        tooltip: {
          backgroundColor: ct.tooltipBg,
          borderColor: ct.tooltipBorder,
          textStyle: { color: ct.textSecondary, fontFamily: 'monospace', fontSize: 11 },
          formatter: (params: unknown) => {
            const p = params as {
              dataType?: string;
              data?: { source?: string; target?: string; value?: number; name?: string; zhName?: string; deg?: number };
            };
            if (p.dataType === 'edge') {
              return `<b>${p.data?.source} ↔ ${p.data?.target}</b><br/>${t('corrTooltipEdge', { n: p.data?.value ?? 0 })}`;
            }
            return `<b>${p.data?.zhName ?? p.data?.name}</b> (${p.data?.name})<br/>${t('corrTooltipNodes', { n: p.data?.deg ?? 0 })}`;
          },
        },
        series: [
          {
            type: 'graph',
            layout: 'force',
            data: nodes,
            links,
            roam: true,
            draggable: true,
            label: {
              show: true,
              position: 'bottom',
              fontSize: 10,
              color: ct.textPrimary,
              fontFamily: 'monospace',
              textBorderColor: 'rgba(0,0,0,0.75)',
              textBorderWidth: 2,
            },
            force: {
              repulsion: 300,
              edgeLength: [100, 210],
              gravity: 0.16,
              friction: 0.12,
              layoutAnimation: true,
            },
            emphasis: {
              focus: 'adjacency',
              label: { show: true, fontWeight: 'bold' },
              lineStyle: { width: 5, color: '#f2cc00cc' },
            },
            scaleLimit: { min: 0.5, max: 3 },
          },
        ],
      },
      { notMerge: true }
    );

    const handleResize = () => chart.resize();
    window.addEventListener('resize', handleResize);
    return () => {
      window.removeEventListener('resize', handleResize);
      // 用 effect 内捕获的实例（避免 cleanup 时读到已变化的 ref）
      chart.dispose();
    };
  }, [correlations, countryToContinentMap, ct, t]);

  if (isLoading) {
    return <div className={styles.loading}>Loading correlations...</div>;
  }

  if (!correlations || correlations.length === 0) {
    return (
      <div className={styles.empty}>
        <div className={styles.emptyIcon}>⊕</div>
        <div className={styles.emptyTitle}>{t('corrEmptyTitle')}</div>
        <div className={styles.emptyHint}>
          {t('corrEmptyHint')}
          <br />
          {t('corrEmptyHint2')}
        </div>
      </div>
    );
  }

  // 统计：国家数 / 关联条数 / 共现总量
  const countryCount = new Set<string>();
  let coTotal = 0;
  correlations.forEach((l) => {
    countryCount.add(l.sourceCode);
    countryCount.add(l.targetCode);
    coTotal += l.count;
  });

  return (
    <div className={styles.container}>
      <div className={styles.statsBar}>
        <span className={styles.statItem}>{t('corrStatCountries')} <b>{countryCount.size}</b></span>
        <span className={styles.statItem}>{t('corrStatLinks')} <b>{correlations.length}</b></span>
        <span className={styles.statItem}>{t('corrStatCoocPrefix')} <b>{coTotal}</b>{t('corrStatCoocSuffix')}</span>
        <span className={styles.legend}>
          {contLegend.map((c) => (
            <span key={c.key} className={styles.legendItem}>
              <i style={{ background: CONT_COLORS[c.key] }} />
              {c.label}
            </span>
          ))}
        </span>
      </div>
      <div className={styles.chartBox} ref={chartRef} />
    </div>
  );
}
