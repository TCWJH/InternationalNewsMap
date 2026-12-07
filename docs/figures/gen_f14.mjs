import path from 'node:path';
import puppeteer from 'puppeteer';

const dir = path.dirname(new URL(import.meta.url).pathname.replace(/^\/([A-Z]:)/, '$1'));
const out = path.join(dir, '图1_4_new.png');

const W = 980;
const H = 470;
const BOX_W = 215;
const BOX_H = 64;
const XS = [30, 265, 500, 735];
const CX = XS.map((x) => x + BOX_W / 2);
const ROW1 = 200;
const ROW2 = 356;

const MODULES = [
  ['新闻采集', '三通道并行'],
  ['智能分类', '词面到向量到模型'],
  ['事件聚类', '词面与语义双通道'],
  ['地图可视化', '三级 LOD'],
  ['简报服务', '每日与每周'],
  ['数据分析', '概览趋势关联'],
  ['用户服务', '收藏关注已读'],
  ['管理与回放', '管理端与历史回看'],
];

const box = (x, y, title, sub, w = BOX_W, h = BOX_H, cls = 'mod') =>
  `<div class="${cls}" style="left:${x}px;top:${y}px;width:${w}px;height:${h}px">
     <div class="t">${title}</div><div class="s">${sub}</div></div>`;

const mods = MODULES.map(([t, s], i) => {
  const row = i < 4 ? ROW1 : ROW2;
  return box(XS[i % 4], row, t, s);
}).join('');

const drops = [
  ...CX.map((c) => `<line x1="${c}" y1="152" x2="${c}" y2="${ROW1}"/>`),
  ...CX.map((c) => `<line x1="${c}" y1="312" x2="${c}" y2="${ROW2}"/>`),
];

const html = `<!doctype html><html><head><meta charset="utf-8"><style>
*{margin:0;padding:0;box-sizing:border-box}
body{width:${W}px;height:${H}px;background:#fff;font-family:"SimSun","宋体",serif;color:#111;position:relative}
.sys{position:absolute;border:1.2px solid #333;background:#fff;text-align:center;
     display:flex;align-items:center;justify-content:center;font-size:15px;font-weight:700;letter-spacing:.5px}
.mod{position:absolute;border:1.2px solid #333;background:#fff;display:flex;flex-direction:column;
     align-items:center;justify-content:center;gap:3px}
.mod .t{font-size:14px;font-weight:700}
.mod .s{font-size:12px;color:#333}
</style></head><body>
${box(310, 20, 'InternationalNewsMap 全球新闻地图系统', '', 360, 46, 'sys')}
${mods}
<svg width="${W}" height="${H}" style="position:absolute;left:0;top:0">
  <defs><marker id="a" markerWidth="10" markerHeight="10" refX="8" refY="3.2" orient="auto">
    <path d="M0,0 L8,3.2 L0,6.4 z" fill="#333"/></marker></defs>
  <g stroke="#333" stroke-width="1.2" fill="none">
    <line x1="490" y1="66" x2="490" y2="140"/>
    <line x1="${CX[0]}" y1="140" x2="${CX[3]}" y2="140"/>
    <line x1="${CX[0]}" y1="300" x2="${CX[3]}" y2="300"/>
    <line x1="490" y1="152" x2="490" y2="300"/>
  </g>
  <g stroke="#333" stroke-width="1.2" fill="none" marker-end="url(#a)">
    <line x1="490" y1="140" x2="490" y2="152"/>
    ${drops.join('\n    ')}
  </g>
</svg>
</body></html>`;

const browser = await puppeteer.launch({
  headless: 'new',
  executablePath: 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
  args: ['--no-sandbox'],
});
const page = await browser.newPage();
await page.setViewport({ width: W, height: H, deviceScaleFactor: 3 });
await page.setContent(html, { waitUntil: 'networkidle0' });
await page.screenshot({ path: out });
await browser.close();
console.log('ok', out, W, H);
