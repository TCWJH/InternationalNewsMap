/**
 * WorldMap 及其拆分子模块共享的视图/弹层类型。
 * 只做类型声明，不产生运行时导入。
 */

/** 地图当前视角（zoom + 中心经纬度），与 store 的 countryFocus 载荷同构 */
export interface MapView {
  zoom: number;
  center: [number, number];
}

/** 悬浮情报框的像素位置与边缘翻转标记 */
export interface PopupPos {
  x: number;
  y: number;
  flipX: boolean;
  flipY: boolean;
}

/** 悬浮情报框内容：国家情报或 WORLD 层级的大洲情报 */
export interface PopupData {
  name: string;
  nameCn: string;
  count: number;
  modeLine: string;
  color?: string;
  isContinent?: boolean;
}

/** 国家筹码条条目：[标准化国家名, 新闻条数] */
export type ChipItem = [string, number];

/** ECharts 画布色板中地图用到的字段（chartTheme 返回值的结构子集） */
export interface MapPalette {
  mapArea: string;
  mapBorder: string;
  textPrimary: string;
  mapLabelBorder: string;
}
