import { useEffect, useRef } from 'react';
import { useAllNews } from '@/hooks/useNewsData';
import { useMapStore } from '@/stores/mapStore';
import { useUiStore } from '@/stores/uiStore';
import { normalizeCountryName } from '@/data/countryAliases';
import { continents } from '@/data/continents';
import styles from './BottomTicker.module.css';

export function BottomTicker() {
  const { data: newsMap } = useAllNews();
  const setViewport = useMapStore((s) => s.setViewport);
  const focusCountry = useMapStore((s) => s.focusCountry);
  const selectCountry = useMapStore((s) => s.selectCountry);
  const countryToContinentMap = useMapStore((s) => s.countryToContinentMap);
  const openNewsPanel = useUiStore((s) => s.openNewsPanel);
  // 组件卸载时清掉未执行的跳转，避免路由已切换后仍在后台打开面板
  const timerRef = useRef<ReturnType<typeof setTimeout>>(null);
  useEffect(() => () => clearTimeout(timerRef.current ?? undefined), []);

  if (!newsMap) return <div className={styles.ticker} />;

  // 性能关键：只取最近 50 条滚动展示。若全量渲染（当前库中 5500+ 条 × 2 份循环复制
  // = 1.1 万+ DOM 节点）会拖垮整站——巨型合成层持续合成 + 布局/样式计算爆炸
  const TICKER_MAX = 50;
  const items: { title: string; country: string; tag: string; publishedAt: string }[] = [];
  Object.entries(newsMap).forEach(([country, newsItems]) => {
    newsItems.forEach((item) => {
      items.push({ title: item.title, country, tag: item.tag || 'GENERAL', publishedAt: item.publishedAt ?? '' });
    });
  });
  items.sort((a, b) => new Date(b.publishedAt).getTime() - new Date(a.publishedAt).getTime());
  const recent = items.slice(0, TICKER_MAX);

  // 分类色点：每条新闻前显示所属分类的 tag 色
  const tagColor = (tag: string) => `var(--tag-${tag.toLowerCase()})`;

  // 根据新闻数量计算滚动时间（每条新闻停留5秒）
  const scrollDuration = Math.max(60, recent.length * 5);

  const handleClick = (country: string) => {
    const normalized = normalizeCountryName(country);
    // 优先国家级聚焦（按国家面积自适应缩放，直达该国中心）；
    // 国家无中心坐标时降级为大洲预设视角
    if (!focusCountry(normalized)) {
      const continentKey = countryToContinentMap[normalized];
      if (continentKey && continents[continentKey]) {
        setViewport(continents[continentKey]);
      }
    }
    timerRef.current = setTimeout(() => {
      selectCountry(normalized);
      openNewsPanel();
    }, 450);
  };

  const doubled = [...recent, ...recent];

  return (
    <div className={styles.ticker}>
      <span className={styles.tickerLabel}>
        <span className={styles.liveDot} />
        LIVE
      </span>
      <span className={styles.tickerDivider} />
      <div
        className={styles.tickerTrack}
        style={{ animationDuration: `${scrollDuration}s` }}
      >
        {doubled.map((item, i) => (
          <span
            key={i}
            className={styles.tickerItem}
            onClick={() => handleClick(item.country)}
          >
            <span
              className={styles.tickerDot}
              style={{ background: tagColor(item.tag) }}
            />
            {item.title}
            <span className={styles.tickerCountry}>[{item.country}]</span>
          </span>
        ))}
      </div>
    </div>
  );
}
