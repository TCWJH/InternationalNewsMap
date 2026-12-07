import { useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import { useUiStore } from '@/stores/uiStore';
import { useAllNews, NEWS_WINDOW_DAYS } from '@/hooks/useNewsData';
import { continents } from '@/data/continents';
import { useT, type I18nKey } from '@/i18n';
import {
  IconGlobe, IconCpu, IconChart, IconBolt, IconBank, IconHealth,
  IconShield, IconAlert, IconScale, IconTrophy, IconTv, IconHex,
  IconCompass, IconPhone, IconNewspaper, IconPen,
  IconDoc, IconCalendar, IconStar, IconTrend, IconBranch, IconChevron,
} from './sidebarIcons';
import styles from './Sidebar.module.css';

/* ---- 侧边栏链接（fz.wiki sidebar-link 结构：marker + icon + 双行标签 + 计数） ---- */
function NavLink({
  icon, label, sub, count, active, tone, dim, title, onClick,
}: {
  icon: ReactNode;
  label: string;
  sub: string;
  count?: number;
  active?: boolean;
  tone?: string;
  dim?: boolean;
  title?: string;
  onClick: () => void;
}) {
  return (
    <button
      className={`${styles.link} ${active ? styles.linkActive : ''} ${dim ? styles.linkDim : ''}`}
      onClick={onClick}
      title={title}
    >
      <span className={styles.linkIcon}>{icon}</span>
      <span className={styles.labelCol}>
        <span className={styles.labelMain}>{label}</span>
        <span className={styles.labelSub}>{sub}</span>
      </span>
      {typeof count === 'number' && count > 0 && (
        <span className={styles.linkCount}>{count}</span>
      )}
      {tone && <span className={styles.toneDot} style={{ background: tone }} />}
    </button>
  );
}

/* ---- 分组（fz.wiki sidebar-section：菱形点 + 标题 + 旋转箭头 + grid-rows 折叠动画；
   Rail 模式下标题换为分组图标，保持三个分组可辨识） ---- */
function Section({
  label, sub, icon, collapsed, onToggle, children,
}: {
  label: string;
  sub: string;
  icon: ReactNode;
  collapsed: boolean;
  onToggle: () => void;
  children: ReactNode;
}) {
  return (
    <div className={styles.section}>
      <button
        type="button"
        className={styles.sectionHeader}
        onClick={onToggle}
        aria-expanded={!collapsed}
        title={`${label} ${sub}`}
      >
        <span className={styles.diamond} />
        <span className={styles.sectionRailIcon}>{icon}</span>
        <span className={styles.sectionLabel}>
          {label}
          <span className={styles.sectionSub}>{sub}</span>
        </span>
        <span className={`${styles.chevron} ${collapsed ? styles.chevronCollapsed : ''}`}>
          <IconChevron />
        </span>
      </button>
      <div className={styles.sectionItems} data-collapsed={collapsed}>
        <div className={styles.sectionItemsInner}>{children}</div>
      </div>
    </div>
  );
}

export function Sidebar() {
  // 区域视角高亮：由 uiStore.overview 驱动（不再联动地图视口，地图始终保持完整世界地图）
  const overview = useUiStore((s) => s.overview);
  const { data: newsMap } = useAllNews();
  const isAnalyticsOpen = useUiStore((s) => s.isAnalyticsOpen);
  const toggleAnalytics = useUiStore((s) => s.toggleAnalytics);
  const isEventPanelOpen = useUiStore((s) => s.isEventPanelOpen);
  const toggleEventPanel = useUiStore((s) => s.toggleEventPanel);
  const isBriefingOpen = useUiStore((s) => s.isBriefingOpen);
  const toggleBriefing = useUiStore((s) => s.toggleBriefing);
  const isLibraryOpen = useUiStore((s) => s.isLibraryOpen);
  const libraryTab = useUiStore((s) => s.libraryTab);
  const openLibrary = useUiStore((s) => s.openLibrary);
  const isWeeklyOpen = useUiStore((s) => s.isWeeklyOpen);
  const toggleWeekly = useUiStore((s) => s.toggleWeekly);
  const isNotesOpen = useUiStore((s) => s.isNotesOpen);
  const toggleNotes = useUiStore((s) => s.toggleNotes);
  const openOverview = useUiStore((s) => s.openOverview);
  const t = useT();

  // 分组折叠状态：新闻分类默认展开，其余三组默认收起（分层次浏览）
  const [collapsed, setCollapsed] = useState<Record<string, boolean>>({
    feed: false,
    viewport: true,
    terminal: true,
  });
  const toggleSection = (key: string) =>
    setCollapsed((s) => ({ ...s, [key]: !s[key] }));

  // Rail 模式（fz.wiki data-sidebar=rail：214px ↔ 80px 图标轨切换）
  const [isRail, setIsRail] = useState(false);
  useEffect(() => {
    document.documentElement.dataset.sidebar = isRail ? 'rail' : 'full';
    return () => {
      delete document.documentElement.dataset.sidebar;
    };
  }, [isRail]);

  // 计算各标签计数
  const counts: Record<string, number> = { ALL: 0, TECH: 0, ECONOMY: 0, ENERGY: 0, POLITICS: 0, HEALTH: 0, DEFENSE: 0, DISASTER: 0, JUSTICE: 0, SPORTS: 0, ENTERTAINMENT: 0, GENERAL: 0 };
  if (newsMap) {
    Object.values(newsMap).forEach((items) => {
      items.forEach((item) => {
        counts.ALL++;
        if (counts[item.tag as keyof typeof counts] !== undefined) {
          counts[item.tag as keyof typeof counts]++;
        }
      });
    });
  }

  // 分类元数据：全部固定第一、其他固定最后，中间按计数降序（高频分类排前）
  const categoryMeta = [
    { key: 'TECH', label: t('fnTechLabel'), sub: t('subTECH'), icon: <IconCpu /> },
    { key: 'ECONOMY', label: t('fnEconomyLabel'), sub: t('subECONOMY'), icon: <IconChart /> },
    { key: 'ENERGY', label: t('fnEnergyLabel'), sub: t('subENERGY'), icon: <IconBolt /> },
    { key: 'POLITICS', label: t('fnPoliticsLabel'), sub: t('subPOLITICS'), icon: <IconBank /> },
    { key: 'HEALTH', label: t('fnHealthLabel'), sub: t('subHEALTH'), icon: <IconHealth /> },
    { key: 'DEFENSE', label: t('fnDefenseLabel'), sub: t('subDEFENSE'), icon: <IconShield /> },
    { key: 'DISASTER', label: t('fnDisasterLabel'), sub: t('subDISASTER'), icon: <IconAlert /> },
    { key: 'JUSTICE', label: t('fnJusticeLabel'), sub: t('subJUSTICE'), icon: <IconScale /> },
    { key: 'SPORTS', label: t('fnSportsLabel'), sub: t('subSPORTS'), icon: <IconTrophy /> },
    { key: 'ENTERTAINMENT', label: t('fnEntLabel'), sub: t('subENTERTAINMENT'), icon: <IconTv /> },
    { key: 'GENERAL', label: t('fnGeneralLabel'), sub: t('subGENERAL'), icon: <IconHex /> },
  ];
  const categories = useMemo(() => {
    const middle = categoryMeta
      .filter((c) => c.key !== 'GENERAL')
      .sort((a, b) => counts[b.key] - counts[a.key]);
    return [
      { key: 'ALL', label: t('tagALL'), sub: 'ALL', icon: <IconGlobe />, dim: false },
      ...middle.map((c) => ({ ...c, label: t(('tag' + c.key) as I18nKey), dim: false })),
      { ...categoryMeta.find((c) => c.key === 'GENERAL')!, label: t('tagGENERAL'), dim: true },
    ];
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [counts.ALL, counts.TECH, counts.ECONOMY, counts.ENERGY, counts.POLITICS, counts.HEALTH, counts.DEFENSE, counts.DISASTER, counts.JUSTICE, counts.SPORTS, counts.ENTERTAINMENT, counts.GENERAL, t]);

  // 区域视角大洲代表字（罗盘图标 → 名字代表字，与"缩放栏图表改代表字"反馈一致）
  const CONTINENT_GLYPHS: Record<string, string> = {
    asia: '亚',
    europe: '欧',
    africa: '非',
    northamerica: '北美',
    southamerica: '南美',
    oceania: '洋',
    antarctica: '南极',
  };
  const viewportItems = [
    { key: 'GLOBAL', label: t('regionGLOBAL'), sub: t('subGlobal'), icon: <IconCompass /> },
    ...Object.entries(continents).map(([key, conf]) => ({
      key,
      label: t(('region' + key[0].toUpperCase() + key.slice(1)) as I18nKey) || conf.name,
      sub: t(('sub' + key[0].toUpperCase() + key.slice(1)) as I18nKey),
      icon: <span className={styles.continentGlyph}>{CONTINENT_GLYPHS[key] ?? conf.name.slice(0, 1)}</span>,
    })),
  ];

  const terminalItems = [
    { key: 'brief', label: t('fnBrief'), sub: t('subBrief'), icon: <IconDoc />, active: isBriefingOpen, onClick: toggleBriefing },
    { key: 'weekly', label: t('fnWeekly'), sub: t('subWeekly'), icon: <IconCalendar />, active: isWeeklyOpen, onClick: toggleWeekly },
    { key: 'follows', label: t('fnFollows'), sub: t('subFollow'), icon: <IconStar />, active: isLibraryOpen && libraryTab === 'follows', onClick: () => openLibrary('follows') },
    { key: 'analytics', label: t('fnAnalytics'), sub: t('subAnalytics'), icon: <IconTrend />, active: isAnalyticsOpen, onClick: toggleAnalytics },
    { key: 'events', label: t('fnEvents'), sub: t('subEvents'), icon: <IconBranch />, active: isEventPanelOpen, onClick: toggleEventPanel },
    { key: 'notes', label: t('fnNotes'), sub: t('subNotes'), icon: <IconPen />, active: isNotesOpen, onClick: toggleNotes },
  ];

  return (
    <aside className={`${styles.sidebar} ${isRail ? styles.sidebarRail : ''}`}>
      <nav className={styles.nav}>
        {/* 新闻分类 —— 点击弹出总览覆盖层（显示该分类全部新闻）；主图标 = 报纸（新闻档案的具象标识） */}
        <Section label={t('groupCategories')} sub={`${t('subCategories')} · ${NEWS_WINDOW_DAYS}D`} icon={<IconNewspaper />} collapsed={collapsed.feed} onToggle={() => toggleSection('feed')}>
          {categories.map(({ key, label, sub, icon, dim }) => (
            <NavLink
              key={key}
              icon={icon}
              label={label}
              sub={sub}
              count={counts[key]}
              dim={dim}
              /* 高亮由覆盖层驱动（与区域视角一致）：覆盖层关闭即熄灭。
                 不调 setTag——侧边栏与右侧 NewsPanel 的分类过滤完全独立 */
              active={overview?.mode === 'tag' && overview.key === key}
              onClick={() => openOverview({ mode: 'tag', key })}
            />
          ))}
        </Section>

        {/* 态势等级已并入总览覆盖层（级别筛选条），侧边栏不再单独分组 */}

        {/* 区域视角 —— 只弹总览覆盖层，不切换地图视口（地图保持完整世界地图，国家点击仍走右侧面板） */}
        <Section label={t('groupViewport')} sub={t('subViewport')} icon={<IconCompass />} collapsed={collapsed.viewport} onToggle={() => toggleSection('viewport')}>
          {viewportItems.map(({ key, label, sub, icon }) => (
            <NavLink
              key={key}
              icon={icon}
              label={label}
              sub={sub}
              active={overview?.mode === 'region' && overview.key === key}
              onClick={() => openOverview({ mode: 'region', key })}
            />
          ))}
        </Section>

        {/* 终端功能（主图标 = 手机：终端的具象标识） */}
        <Section label={t('groupTerminal')} sub={t('subTerminal')} icon={<IconPhone />} collapsed={collapsed.terminal} onToggle={() => toggleSection('terminal')}>
          {terminalItems.map(({ key, label, sub, icon, active, onClick }) => (
            <NavLink key={key} icon={icon} label={label} sub={sub} active={active} onClick={onClick} />
          ))}
        </Section>
      </nav>

      {/* Rail 切换（收起为 80px 图标轨） */}
      <button
        className={styles.railToggle}
        onClick={() => setIsRail((v) => !v)}
        title={isRail ? t('expandSidebar') : t('collapseSidebar')}
      >
        <span className={styles.railToggleIcon} style={{ transform: isRail ? 'rotate(180deg)' : 'none' }}>
          <IconChevron />
        </span>
        {!isRail && <span className={styles.railToggleLabel}>COLLAPSE</span>}
      </button>

      {/* 底部等高线装饰（fz.wiki sidebar-shell:before 同款遮罩手法） */}
      <div className={styles.shellDeco} aria-hidden="true" />
    </aside>
  );
}
