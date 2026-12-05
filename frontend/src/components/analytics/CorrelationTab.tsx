import { useRef, useEffect } from 'react';
import { useNewsCorrelations } from '@/hooks/useNewsData';
import { useMapStore } from '@/stores/mapStore';
import { echarts } from '@/hooks/useECharts';
import { useThemeStore, chartTheme } from '@/stores/themeStore';
import styles from './CorrelationTab.module.css';

export function CorrelationTab() {
  const chartRef = useRef<HTMLDivElement>(null);
  const { data: correlations, isLoading } = useNewsCorrelations();
  const countryToContinentMap = useMapStore((s) => s.countryToContinentMap);
  const theme = useThemeStore((s) => s.theme);
  const ct = chartTheme(theme);

  useEffect(() => {
    if (!correlations || !chartRef.current) return;

    const chart = echarts.getInstanceByDom(chartRef.current) ?? echarts.init(chartRef.current);

    // 构建节点
    const nodeSet: Record<string, string> = {};
    correlations.forEach((link) => {
      nodeSet[link.sourceCode] = link.sourceNameCn;
      nodeSet[link.targetCode] = link.targetNameCn;
    });

    const contColors: Record<string, string> = {
      asia: '#f2cc00',
      europe: '#ffa657',
      africa: '#56d364',
      northamerica: '#d29922',
      southamerica: '#f85149',
      oceania: '#8b949e',
    };

    const nodes = Object.entries(nodeSet).map(([code]) => ({
      name: code,
      label: code,
      itemStyle: { color: contColors[countryToContinentMap[code] || 'asia'] || '#f2cc00' },
      symbolSize: 18,
    }));

    const links = correlations.map((link) => ({
      source: link.sourceCode,
      target: link.targetCode,
      value: link.count,
      lineStyle: {
        width: Math.min(link.count * 1.2, 6),
        color: 'rgba(242, 204, 0, 0.25)',
        curveness: 0.2,
      },
    }));

    chart.setOption({
      backgroundColor: 'transparent',
      tooltip: {
        formatter: (params: unknown) => {
          const p = params as { dataType?: string; data?: { source?: string; target?: string; value?: number; name?: string } };
          if (p.dataType === 'edge') {
            return `${p.data?.source} ↔ ${p.data?.target}<br/>共现: ${p.data?.value}`;
          }
          return p.data?.name || '';
        },
        backgroundColor: ct.tooltipBg,
        borderColor: ct.tooltipBorder,
        textStyle: { color: ct.textSecondary },
      },
      series: [{
        type: 'graph',
        layout: 'force',
        data: nodes,
        links,
        roam: true,
        draggable: true,
        label: { show: true, fontSize: 9, color: ct.textPrimary, fontFamily: 'monospace' },
        force: { repulsion: 100, edgeLength: [50, 120], gravity: 0.1 },
        emphasis: { focus: 'adjacency', lineStyle: { width: 4, color: '#f2cc00' } },
      }],
    });

    const handleResize = () => chart.resize();
    window.addEventListener('resize', handleResize);
    return () => {
      window.removeEventListener('resize', handleResize);
      if (chartRef.current) echarts.getInstanceByDom(chartRef.current)?.dispose();
    };
  }, [correlations, countryToContinentMap, ct]);

  if (isLoading) {
    return <div className={styles.loading}>Loading correlations...</div>;
  }

  if (!correlations || correlations.length === 0) {
    return (
      <div className={styles.empty}>
        <div className={styles.emptyIcon}>⊕</div>
        <div className={styles.emptyTitle}>暂无关联数据</div>
        <div className={styles.emptyHint}>
          关联图需要至少 2 个国家在同一天出现 2 次以上的新闻
          <br />
          请等待数据采集（每 30 分钟一次）或添加更多新闻
        </div>
      </div>
    );
  }

  return <div className={styles.container} ref={chartRef} />;
}