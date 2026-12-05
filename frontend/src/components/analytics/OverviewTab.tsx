import { useRef, useEffect } from 'react';
import { useNewsStatistics } from '@/hooks/useNewsData';
import { echarts } from '@/hooks/useECharts';
import { useThemeStore, chartTheme } from '@/stores/themeStore';
import styles from './OverviewTab.module.css';

export function OverviewTab() {
  const tagChartRef = useRef<HTMLDivElement>(null);
  const sevChartRef = useRef<HTMLDivElement>(null);
  const topChartRef = useRef<HTMLDivElement>(null);
  const contChartRef = useRef<HTMLDivElement>(null);

  const { data: stats, isLoading } = useNewsStatistics();
  // 订阅主题：切换亮暗时用对应色板重建图表文字/网格线
  const theme = useThemeStore((s) => s.theme);
  const ct = chartTheme(theme);

  useEffect(() => {
    if (!stats) return;

    // 标签分布饼图
    if (tagChartRef.current) {
      const chart = echarts.getInstanceByDom(tagChartRef.current) ?? echarts.init(tagChartRef.current);
      chart.setOption({
        backgroundColor: 'transparent',
        series: [{
          type: 'pie',
          radius: ['35%', '65%'],
          center: ['50%', '50%'],
          label: { color: ct.textSecondary, fontSize: 9 },
          data: [
            { value: stats.tagDistribution.TECH || 0, name: '科技', itemStyle: { color: '#79c0ff' } },
            { value: stats.tagDistribution.ECONOMY || 0, name: '经济', itemStyle: { color: '#ffa657' } },
            { value: stats.tagDistribution.ENERGY || 0, name: '能源', itemStyle: { color: '#56d364' } },
            { value: stats.tagDistribution.POLITICS || 0, name: '政治', itemStyle: { color: '#d2a8ff' } },
            { value: stats.tagDistribution.HEALTH || 0, name: '卫生', itemStyle: { color: '#f778ba' } },
            { value: stats.tagDistribution.DEFENSE || 0, name: '防务', itemStyle: { color: '#e3b341' } },
            { value: stats.tagDistribution.DISASTER || 0, name: '灾害', itemStyle: { color: '#fdba74' } },
            { value: stats.tagDistribution.JUSTICE || 0, name: '司法', itemStyle: { color: '#7dd3fc' } },
            { value: stats.tagDistribution.SPORTS || 0, name: '体育', itemStyle: { color: '#86efac' } },
            { value: stats.tagDistribution.ENTERTAINMENT || 0, name: '娱乐', itemStyle: { color: '#f9a8d4' } },
            { value: stats.tagDistribution.GENERAL || 0, name: '综合', itemStyle: { color: '#8b949e' } },
          ],
        }],
      });
    }

    // 严重度柱状图
    if (sevChartRef.current) {
      const chart = echarts.getInstanceByDom(sevChartRef.current) ?? echarts.init(sevChartRef.current);
      chart.setOption({
        backgroundColor: 'transparent',
        grid: { left: 50, right: 15, top: 15, bottom: 15 },
        xAxis: { type: 'value', splitLine: { lineStyle: { color: ct.splitLine } }, axisLabel: { color: ct.axisLabel, fontSize: 8 } },
        yAxis: { type: 'category', data: ['稳定', '警告', '危急'], axisLabel: { color: ct.textSecondary, fontSize: 9 } },
        series: [{
          type: 'bar',
          barWidth: 12,
          data: [
            { value: stats.severityDistribution.STBL || 0, itemStyle: { color: '#3fb950' } },
            { value: stats.severityDistribution.WARN || 0, itemStyle: { color: '#d29922' } },
            { value: stats.severityDistribution.CRIT || 0, itemStyle: { color: '#f85149' } },
          ],
        }],
      });
    }

    // Top 国家柱状图
    if (topChartRef.current) {
      const chart = echarts.getInstanceByDom(topChartRef.current) ?? echarts.init(topChartRef.current);
      const topCountries = (stats.topCountries || []).slice(0, 5);
      chart.setOption({
        backgroundColor: 'transparent',
        grid: { left: 60, right: 15, top: 15, bottom: 15 },
        xAxis: { type: 'value', splitLine: { lineStyle: { color: ct.splitLine } } },
        yAxis: { type: 'category', data: topCountries.map(c => c.nameCn).reverse(), axisLabel: { color: ct.textSecondary, fontSize: 9 } },
        series: [{
          type: 'bar',
          barWidth: 10,
          data: topCountries.map(c => c.count).reverse(),
          itemStyle: { color: '#f2cc00' },
        }],
      });
    }

    // 大洲分布饼图
    if (contChartRef.current) {
      const chart = echarts.getInstanceByDom(contChartRef.current) ?? echarts.init(contChartRef.current);
      const names: Record<string, string> = { ASIA: '亚洲', EUROPE: '欧洲', AFRICA: '非洲', NORTHAMERICA: '北美', SOUTHAMERICA: '南美', OCEANIA: '大洋洲' };
      const colors = ['#f2cc00', '#ffa657', '#56d364', '#d29922', '#f85149', '#8b949e'];
      const data = Object.entries(stats.continentDistribution).map(([key, value], i) => ({
        value,
        name: names[key] || key,
        itemStyle: { color: colors[i % colors.length] },
      }));
      chart.setOption({
        backgroundColor: 'transparent',
        series: [{
          type: 'pie',
          radius: ['30%', '55%'],
          center: ['50%', '50%'],
          label: { color: ct.textSecondary, fontSize: 9 },
          data,
        }],
      });
    }

    // Resize
    const handleResize = () => {
      if (tagChartRef.current) echarts.getInstanceByDom(tagChartRef.current)?.resize();
      if (sevChartRef.current) echarts.getInstanceByDom(sevChartRef.current)?.resize();
      if (topChartRef.current) echarts.getInstanceByDom(topChartRef.current)?.resize();
      if (contChartRef.current) echarts.getInstanceByDom(contChartRef.current)?.resize();
    };
    window.addEventListener('resize', handleResize);
    return () => {
      window.removeEventListener('resize', handleResize);
      // 组件卸载时释放实例，否则 ECharts 全局注册表会一直持有（切换 tab 反复泄漏）
      [tagChartRef, sevChartRef, topChartRef, contChartRef].forEach((ref) => {
        if (ref.current) echarts.getInstanceByDom(ref.current)?.dispose();
      });
    };
  }, [stats, ct]);

  if (isLoading) {
    return <div className={styles.loading}>Loading statistics...</div>;
  }

  return (
    <div className={styles.grid}>
      <div className={styles.chartBox}>
        <div className={styles.chartTitle}>标签分布</div>
        <div ref={tagChartRef} style={{ width: '100%', height: '130px' }} />
      </div>
      <div className={styles.chartBox}>
        <div className={styles.chartTitle}>严重度</div>
        <div ref={sevChartRef} style={{ width: '100%', height: '130px' }} />
      </div>
      <div className={styles.chartBox}>
        <div className={styles.chartTitle}>热门国家</div>
        <div ref={topChartRef} style={{ width: '100%', height: '130px' }} />
      </div>
      <div className={styles.chartBox}>
        <div className={styles.chartTitle}>大洲分布</div>
        <div ref={contChartRef} style={{ width: '100%', height: '130px' }} />
      </div>
    </div>
  );
}