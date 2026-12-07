import { useRef, useEffect, useMemo } from 'react';
import { useNewsStatistics } from '@/hooks/useNewsData';
import { echarts } from '@/hooks/useECharts';
import { useThemeStore, chartTheme } from '@/stores/themeStore';
import { useT, type I18nKey } from '@/i18n';
import styles from './OverviewTab.module.css';

/** 全站标签色板（与 theme.css --tag-* 暗色值一致） */
const TAG_COLORS: Record<string, string> = {
  TECH: '#79c0ff',
  ECONOMY: '#ffa657',
  ENERGY: '#56d364',
  POLITICS: '#d2a8ff',
  HEALTH: '#f778ba',
  DEFENSE: '#e3b341',
  DISASTER: '#fdba74',
  JUSTICE: '#7dd3fc',
  SPORTS: '#86efac',
  ENTERTAINMENT: '#f9a8d4',
  GENERAL: '#8b949e',
};

/** 大洲配色（与地图/关联图 contColors 一致） */
const CONT_COLORS: Record<string, string> = {
  ASIA: '#f2cc00',
  EUROPE: '#ffa657',
  AFRICA: '#56d364',
  NORTHAMERICA: '#d29922',
  SOUTHAMERICA: '#f85149',
  OCEANIA: '#7dd3fc',
  ANTARCTICA: '#8b949e',
};

const CONT_NAMES_KEYS: Record<string, I18nKey> = {
  ASIA: 'regionAsia', EUROPE: 'regionEurope', AFRICA: 'regionAfrica',
  NORTHAMERICA: 'regionNorthamerica', SOUTHAMERICA: 'regionSouthamerica',
  OCEANIA: 'regionOceania', ANTARCTICA: 'regionAntarctica',
};

/** 严重度配色（随主题对齐 theme.css --sev-*） */
const SEV_COLORS_DARK = { STBL: '#00c7bd', WARN: '#d29922', CRIT: '#f85149' };
const SEV_COLORS_LIGHT = { STBL: '#0d7a72', WARN: '#9a6700', CRIT: '#cf222e' };

export function OverviewTab() {
  const tagChartRef = useRef<HTMLDivElement>(null);
  const sevChartRef = useRef<HTMLDivElement>(null);
  const topChartRef = useRef<HTMLDivElement>(null);
  const contChartRef = useRef<HTMLDivElement>(null);

  const { data: stats, isLoading } = useNewsStatistics();
  // 订阅主题：切换亮暗时用对应色板重建图表文字/网格线
  const theme = useThemeStore((s) => s.theme);
  const ct = chartTheme(theme);
  const t = useT();
  // 分类短名随界面语言（复用新闻面板 f* 键）
  const tagNames: Record<string, string> = useMemo(
    () => ({
      TECH: t('fTech'), ECONOMY: t('fEconomy'), ENERGY: t('fEnergy'), POLITICS: t('fPolitics'),
      HEALTH: t('fHealth'), DEFENSE: t('fDefense'), DISASTER: t('fDisaster'), JUSTICE: t('fJustice'),
      SPORTS: t('fSports'), ENTERTAINMENT: t('fEntertainment'), GENERAL: t('fGeneral'),
    }),
    [t]
  );
  // 大洲名随界面语言（复用区域视角 region* 键）
  const contNames = useMemo(() => {
    const names: Record<string, string> = {};
    for (const [code, key] of Object.entries(CONT_NAMES_KEYS)) names[code] = t(key);
    return names;
  }, [t]);

  useEffect(() => {
    if (!stats) return;

    const total =
      stats.tagDistribution.TECH + stats.tagDistribution.ECONOMY + stats.tagDistribution.ENERGY +
      stats.tagDistribution.POLITICS + stats.tagDistribution.HEALTH + stats.tagDistribution.DEFENSE +
      stats.tagDistribution.DISASTER + stats.tagDistribution.JUSTICE + stats.tagDistribution.SPORTS +
      stats.tagDistribution.ENTERTAINMENT + stats.tagDistribution.GENERAL;

    // 标签分布环形图：中心 TOTAL 读数 + 标签色与全站一致
    if (tagChartRef.current) {
      const chart = echarts.getInstanceByDom(tagChartRef.current) ?? echarts.init(tagChartRef.current);
      const tagData = Object.entries(TAG_COLORS)
        .map(([key, color]) => ({
          value: (stats.tagDistribution as Record<string, number>)[key] || 0,
          name: tagNames[key],
          itemStyle: { color },
        }))
        .filter((d) => d.value > 0);
      chart.setOption({
        backgroundColor: 'transparent',
        title: {
          text: String(total),
          subtext: 'TOTAL',
          left: 'center',
          top: '38%',
          itemGap: 2,
          textStyle: { color: ct.textPrimary, fontSize: 22, fontWeight: 700, fontFamily: 'monospace' },
          subtextStyle: { color: ct.textMuted, fontSize: 8, fontFamily: 'monospace', letterSpacing: 2 },
        },
        series: [{
          type: 'pie',
          radius: ['52%', '78%'],
          center: ['50%', '50%'],
          label: { color: ct.textSecondary, fontSize: 9, fontFamily: 'monospace' },
          labelLine: { lineStyle: { color: ct.splitLine } },
          itemStyle: { borderColor: 'transparent', borderWidth: 1 },
          emphasis: { scaleSize: 4 },
          data: tagData,
        }],
      });
    }

    // 严重度横向条形：端点数值标注 + 严重度色（危急红/警告黄/稳定青，随主题）
    if (sevChartRef.current) {
      const chart = echarts.getInstanceByDom(sevChartRef.current) ?? echarts.init(sevChartRef.current);
      const sev = theme === 'light' ? SEV_COLORS_LIGHT : SEV_COLORS_DARK;
      chart.setOption({
        backgroundColor: 'transparent',
        grid: { left: 46, right: 44, top: 12, bottom: 12 },
        xAxis: { type: 'value', splitLine: { lineStyle: { color: ct.splitLine, type: 'dashed' } }, axisLabel: { show: false } },
        yAxis: { type: 'category', data: ['STBL', 'WARN', 'CRIT'], axisLabel: { color: ct.textSecondary, fontSize: 9, fontFamily: 'monospace' }, axisLine: { show: false }, axisTick: { show: false } },
        series: [{
          type: 'bar',
          barWidth: 10,
          label: { show: true, position: 'right', color: ct.textPrimary, fontSize: 10, fontFamily: 'monospace', fontWeight: 700 },
          data: [
            { value: stats.severityDistribution.STBL || 0, itemStyle: { color: sev.STBL } },
            { value: stats.severityDistribution.WARN || 0, itemStyle: { color: sev.WARN } },
            { value: stats.severityDistribution.CRIT || 0, itemStyle: { color: sev.CRIT } },
          ],
        }],
      });
    }

    // 热门国家条形：#rank 前缀 + 首位高亮黄 + 端点数值
    if (topChartRef.current) {
      const chart = echarts.getInstanceByDom(topChartRef.current) ?? echarts.init(topChartRef.current);
      const topCountries = (stats.topCountries || []).slice(0, 6);
      chart.setOption({
        backgroundColor: 'transparent',
        grid: { left: 64, right: 46, top: 8, bottom: 8 },
        xAxis: { type: 'value', show: false },
        yAxis: {
          type: 'category',
          data: topCountries.map((c) => c.nameCn).reverse(),
          axisLabel: { color: ct.textSecondary, fontSize: 10 },
          axisLine: { show: false },
          axisTick: { show: false },
        },
        series: [{
          type: 'bar',
          barWidth: 9,
          label: { show: true, position: 'right', color: ct.textPrimary, fontSize: 9, fontFamily: 'monospace' },
          data: topCountries
            .map((c, i) => ({
              value: c.count,
              // i===0 是榜单第一（topCountries 已按条数降序），高亮主题黄
              itemStyle: { color: i === 0 ? '#f2cc00' : 'rgba(242, 204, 0, 0.45)' },
            }))
            .reverse(),
        }],
      });
    }

    // 大洲分布环形：配色与地图大洲一致
    if (contChartRef.current) {
      const chart = echarts.getInstanceByDom(contChartRef.current) ?? echarts.init(contChartRef.current);
      const data = Object.entries(stats.continentDistribution)
        .filter(([, v]) => v > 0)
        .map(([key, value]) => ({
          value,
          name: contNames[key] || key,
          itemStyle: { color: CONT_COLORS[key] || '#8b949e' },
        }));
      chart.setOption({
        backgroundColor: 'transparent',
        series: [{
          type: 'pie',
          radius: ['46%', '72%'],
          center: ['50%', '50%'],
          label: { color: ct.textSecondary, fontSize: 9, fontFamily: 'monospace' },
          labelLine: { lineStyle: { color: ct.splitLine } },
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
  }, [stats, ct, theme, tagNames, contNames]);

  if (isLoading || !stats) {
    return <div className={styles.loading}>LOADING STATISTICS...</div>;
  }

  const crit = stats.severityDistribution.CRIT || 0;
  const warn = stats.severityDistribution.WARN || 0;
  const stbl = stats.severityDistribution.STBL || 0;
  const top = stats.topCountries?.[0];
  const coveredContinents = Object.values(stats.continentDistribution).filter((v) => v > 0).length;

  return (
    <div className={styles.grid}>
      {/* KPI 读数条：终端式关键指标 */}
      <div className={styles.kpiStrip}>
        <div className={`${styles.kpi} ${styles.kpiTotal}`}>
          <span className={styles.kpiValue}>{stats.activeNews}</span>
          <span className={styles.kpiLabel}>{t('anaKpiActive')}<em>ACTIVE</em></span>
        </div>
        <div className={`${styles.kpi} ${styles.kpiCrit}`}>
          <span className={styles.kpiValue}>{crit}</span>
          <span className={styles.kpiLabel}>{t('anaKpiCrit')}<em>CRITICAL</em></span>
        </div>
        <div className={`${styles.kpi} ${styles.kpiWarn}`}>
          <span className={styles.kpiValue}>{warn}</span>
          <span className={styles.kpiLabel}>{t('anaKpiWarn')}<em>WARNING</em></span>
        </div>
        <div className={`${styles.kpi} ${styles.kpiStbl}`}>
          <span className={styles.kpiValue}>{stbl}</span>
          <span className={styles.kpiLabel}>{t('anaKpiStable')}<em>STABLE</em></span>
        </div>
        <div className={styles.kpi}>
          <span className={styles.kpiValue}>{coveredContinents}<small>/7</small></span>
          <span className={styles.kpiLabel}>{t('anaKpiContinents')}<em>CONTINENTS</em></span>
        </div>
        <div className={styles.kpi}>
          <span className={styles.kpiValue}>{top ? top.count : 0}</span>
          <span className={styles.kpiLabel}>{top ? t('anaKpiTop', { name: top.nameCn }) : t('anaNoData')}<em>TOP COUNTRY</em></span>
        </div>
      </div>

      {/* 01 标签分布 */}
      <div className={styles.card}>
        <div className={styles.cardHead}>
          <span className={styles.cardIndex}>01</span>
          <span className={styles.cardTitle}>{t('anaCardTags')}</span>
          <span className={styles.cardStamp}>TAGS.DISTRIBUTION</span>
        </div>
        <div ref={tagChartRef} className={styles.chart} style={{ height: '190px' }} />
        <div className={styles.cardTexture} />
      </div>

      {/* 02 严重度 */}
      <div className={styles.card}>
        <div className={styles.cardHead}>
          <span className={styles.cardIndex}>02</span>
          <span className={styles.cardTitle}>{t('anaCardSeverity')}</span>
          <span className={styles.cardStamp}>SEVERITY.LEVELS</span>
        </div>
        <div ref={sevChartRef} className={styles.chart} style={{ height: '190px' }} />
        <div className={styles.cardTexture} />
      </div>

      {/* 03 热门国家 */}
      <div className={styles.card}>
        <div className={styles.cardHead}>
          <span className={styles.cardIndex}>03</span>
          <span className={styles.cardTitle}>{t('anaCardTopCountries')}</span>
          <span className={styles.cardStamp}>TOP.COUNTRIES</span>
        </div>
        <div ref={topChartRef} className={styles.chart} style={{ height: '190px' }} />
        <div className={styles.cardTexture} />
      </div>

      {/* 04 大洲分布 */}
      <div className={styles.card}>
        <div className={styles.cardHead}>
          <span className={styles.cardIndex}>04</span>
          <span className={styles.cardTitle}>{t('anaCardContinents')}</span>
          <span className={styles.cardStamp}>CONTINENTS</span>
        </div>
        <div ref={contChartRef} className={styles.chart} style={{ height: '190px' }} />
        <div className={styles.cardTexture} />
      </div>
    </div>
  );
}
