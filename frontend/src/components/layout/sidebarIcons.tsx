/**
 * 侧边栏线性图标集 —— 对齐 fz.wiki 图标规范：
 * 24 viewBox / stroke: currentColor / stroke-width 2 / round 端点
 */
import type { SVGProps } from 'react';

function Base({ children, ...props }: SVGProps<SVGSVGElement>) {
  return (
    <svg
      width="16"
      height="16"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      focusable="false"
      {...props}
    >
      {children}
    </svg>
  );
}

/* ---- 新闻分类 ---- */
export const IconGlobe = () => (
  <Base>
    <circle cx="12" cy="12" r="9" />
    <path d="M3 12h18" />
    <ellipse cx="12" cy="12" rx="9" ry="4.2" />
  </Base>
);
export const IconCpu = () => (
  <Base>
    <rect x="6" y="6" width="12" height="12" rx="1" />
    <rect x="9.8" y="9.8" width="4.4" height="4.4" />
    <path d="M9 3v3M15 3v3M9 18v3M15 18v3M3 9h3M3 15h3M18 9h3M18 15h3" />
  </Base>
);
export const IconChart = () => (
  <Base>
    <path d="M4 20h16" />
    <path d="M7 16v-5M11.5 16V7M16 16v-8" />
  </Base>
);
export const IconBolt = () => (
  <Base>
    <path d="M13 3 5.5 13H10.5L9 21l8.5-10.5h-5.5L13 3z" />
  </Base>
);
export const IconBank = () => (
  <Base>
    <path d="M12 3.5 21 9H3l9-5.5z" />
    <path d="M5.5 9.5V16M10 9.5V16M14 9.5V16M18.5 9.5V16M3 19.5h18M4.5 16h15" />
  </Base>
);
export const IconHealth = () => (
  <Base>
    <circle cx="12" cy="12" r="9" />
    <path d="M12 8v8M8 12h8" />
  </Base>
);
export const IconShield = () => (
  <Base>
    <path d="M12 3l7 3v6c0 4.5-3 7.6-7 9-4-1.4-7-4.5-7-9V6l7-3z" />
  </Base>
);
export const IconAlert = () => (
  <Base>
    <path d="M12 4 2.8 20h18.4L12 4z" />
    <path d="M12 10.5v4M12 17.2h.01" />
  </Base>
);
export const IconScale = () => (
  <Base>
    <path d="M12 4v15M9 19h6" />
    <path d="M12 6 6.5 8m5.5-2 5.5 2" />
    <path d="M6.5 8 4 13.5a2.8 2.8 0 0 0 5 0L6.5 8zM17.5 8 15 13.5a2.8 2.8 0 0 0 5 0L17.5 8z" />
  </Base>
);
export const IconTrophy = () => (
  <Base>
    <path d="M7 4h10v5a5 5 0 0 1-10 0V4z" />
    <path d="M7 6H4v1a4 4 0 0 0 4 4M17 6h3v1a4 4 0 0 1-4 4" />
    <path d="M12 14v3M8.5 20h7M10 17h4" />
  </Base>
);
export const IconTv = () => (
  <Base>
    <rect x="3" y="7.5" width="18" height="13" rx="1" />
    <path d="M8 3.5l4 4 4-4" />
  </Base>
);
export const IconHex = () => (
  <Base>
    <path d="M12 3l7.5 4.5v9L12 21l-7.5-4.5v-9L12 3z" />
  </Base>
);

/* ---- 态势等级 ---- */
export const IconOctagon = () => (
  <Base>
    <path d="M8 3h8l5 5v8l-5 5H8l-5-5V8l5-5z" />
    <path d="M12 8v5M12 16.5h.01" />
  </Base>
);
export const IconDiamond = () => (
  <Base>
    <path d="M12 3.5l8.5 8.5-8.5 8.5L3.5 12 12 3.5z" />
    <path d="M12 8v5M12 16h.01" />
  </Base>
);
export const IconCheck = () => (
  <Base>
    <circle cx="12" cy="12" r="9" />
    <path d="M8 12.5l3 3 5.5-6.5" />
  </Base>
);

/* ---- 区域视角 ---- */
export const IconCompass = () => (
  <Base>
    <circle cx="12" cy="12" r="9" />
    <path d="M15.5 8.5l-2 5-5 2 2-5 5-2z" />
  </Base>
);

/* ---- 终端功能 ---- */
export const IconPhone = () => (
  <Base>
    <rect x="7" y="2.5" width="10" height="19" rx="2" />
    <path d="M10.5 5.5h3M10.5 18.5h3" />
  </Base>
);
export const IconDoc = () => (
  <Base>
    <path d="M6.5 3h7.5l3.5 3.5V21h-11V3z" />
    <path d="M14 3v4h4M9.5 12.5h5M9.5 16h5" />
  </Base>
);
export const IconCalendar = () => (
  <Base>
    <rect x="4" y="5" width="16" height="16" rx="1" />
    <path d="M4 10h16M8 3v4M16 3v4" />
  </Base>
);
export const IconStar = () => (
  <Base>
    <path d="M12 3l2.7 5.6 6.1.8-4.5 4.3 1.1 6.1L12 16.9l-5.4 2.9 1.1-6.1L3.2 9.4l6.1-.8L12 3z" />
  </Base>
);
export const IconTrend = () => (
  <Base>
    <path d="M3.5 19.5 9 13l3.5 3 8-9" />
    <path d="M15.5 7H20.5v5" />
  </Base>
);
export const IconBranch = () => (
  <Base>
    <circle cx="6" cy="6" r="2.5" />
    <circle cx="6" cy="18" r="2.5" />
    <circle cx="18" cy="12" r="2.5" />
    <path d="M8.5 7.3c3.5 1.2 3.8 4 7 3.9M6 8.5v7" />
  </Base>
);
export const IconPen = () => (
  <Base>
    <path d="M4 20l1.2-4.2L16.4 4.6a2 2 0 0 1 2.8 0l.2.2a2 2 0 0 1 0 2.8L8.2 18.8 4 20z" />
    <path d="M14.5 6.5l3 3" />
  </Base>
);

/* ---- 折叠箭头 ---- */
export const IconChevron = (props: SVGProps<SVGSVGElement>) => (
  <Base width="14" height="14" {...props}>
    <path d="M6 9l6 6 6-6" />
  </Base>
);

/* ---- 分组主图标 ---- */
export const IconNewspaper = () => (
  <Base>
    <rect x="3.5" y="4.5" width="14" height="15" rx="1" />
    <path d="M17.5 8h2a1 1 0 0 1 1 1v8.5a2 2 0 0 1-2 2H5.5" />
    <path d="M7 8.5h7M7 11.5h7M7 14.5h4" />
  </Base>
);
