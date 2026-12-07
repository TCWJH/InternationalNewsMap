// 两列流程/结构图生成器（素色版式）
// 用法: node gen_flow.mjs <name>    name ∈ f41 | f42 | f43
import puppeteer from 'puppeteer';

const W = 1180;
const PAD = 20;
const FS = 18;      // 正文 18px
const LH = 24;      // 行高
const BH = 44;      // 单行框高
const CW = 520;     // 列宽

const M = { '：': 1, ':': 0.55 };

function textWidth(s) {
  let w = 0;
  for (const ch of s) w += /[\u4e00-\u9fff]/.test(ch) ? FS : FS * 0.55;
  return w;
}

function box(id, x, y, text, opt = {}) {
  const lines = text.split('\n');
  const w = Math.max(opt.w || 0, Math.max(...lines.map(textWidth)) + 34);
  const h = opt.h || (lines.length > 1 ? BH + (lines.length - 1) * LH : BH);
  return { id, x, y, w, h, lines, cx: x + w / 2, cy: y + h / 2, right: x + w, bottom: y + h };
}

function svgBody(nodes, edges) {
  let s = '';
  for (const n of nodes) {
    s += `<rect x="${n.x}" y="${n.y}" width="${n.w}" height="${n.h}" fill="#fff" stroke="#333" stroke-width="1.3"/>`;
    const top = n.y + n.h / 2 - ((n.lines.length - 1) * LH) / 2;
    n.lines.forEach((ln, i) => {
      s += `<text x="${n.cx}" y="${top + i * LH}" font-family="SimSun,serif" font-size="${FS}" fill="#111" text-anchor="middle" dominant-baseline="middle">${ln}</text>`;
    });
  }
  for (const e of edges) {
    const pts = e.pts.map((p) => `${p[0]},${p[1]}`).join(' ');
    s += `<polyline points="${pts}" fill="none" stroke="#333" stroke-width="1.3" marker-end="url(#ar)"/>`;
    if (e.label) {
      const mid = e.pts[Math.floor(e.pts.length / 2)];
      const prev = e.pts[Math.floor(e.pts.length / 2) - 1] || mid;
      const lx = e.lx !== undefined ? e.lx : (mid[0] + prev[0]) / 2 + (e.dx || 0);
      const ly = e.ly !== undefined ? e.ly : (mid[1] + prev[1]) / 2 + (e.dy || 0);
      s += `<text x="${lx}" y="${ly}" font-family="SimSun,serif" font-size="15" fill="#333" text-anchor="middle" dominant-baseline="middle" style="paint-order:stroke" stroke="#fff" stroke-width="4">${e.label}</text>`;
    }
  }
  return s;
}

const DOWN = (a, b, label, dx, dy) => ({
  pts: [[a.cx, a.bottom], [a.cx, b.y]], label, dx, dy,
});
const WRAP = (a, b, label) => {
  const gx = (a.right + b.x) / 2;
  return { pts: [[a.right, a.cy], [gx, a.cy], [gx, b.cy], [b.x, b.cy]], label, dx: 0, dy: -12 };
};

// ---------------- 图4-1 认证与授权 ----------------
function f41() {
  const c1 = PAD, c2 = 660;
  const nodes = [];
  const A = box('A', c1, 24, '输入账号、口令与图形验证码');
  const B = box('B', c1, 112, '验证码校验');
  const R = box('R', c1 + 330, 112, '拒绝登录\n并提示');
  const C = box('C', c1, 200, '查库比对 BCrypt 散列');
  const D = box('D', c1, 288, '口令正确');
  const F = box('F', c2, 24, '按 role 装配权限\nROLE_USER 或 ROLE_ADMIN', { w: 470 });
  const G = box('G', c2, 112, '写入会话，可选记住我 7 天', { w: 470 });
  const H = box('H', c2, 200, '访问受保护资源', { w: 470 });
  const K = box('K', c2, 288, '角色校验', { w: 470 });
  const I = box('I', c2, 380, '/api/admin/** 放行', { w: 220 });
  const J = box('J', c2 + 250, 380, '普通接口放行', { w: 220 });
  const L = box('L', c2 + 125, 470, '越权 403 拒绝', { w: 220 });
  nodes.push(A, B, R, C, D, F, G, H, K, I, J, L);

  const edges = [
    DOWN(A, B),
    { pts: [[B.right, B.cy], [R.x, R.cy]], label: '失败', dy: -12 },
    DOWN(B, C, '通过', 22),
    DOWN(C, D),
    { pts: [[D.right, D.cy - 11], [R.cx, D.cy - 11], [R.cx, R.bottom]], label: '否', lx: R.cx + 26, ly: 236 },
    { pts: [[D.cx, D.bottom], [D.cx, 356], [586, 356], [586, 46], [F.x, 46]], label: '是', lx: D.cx + 24, ly: 352 },
    DOWN(F, G), DOWN(G, H), DOWN(H, K),
    { pts: [[K.cx - 150, K.bottom], [K.cx - 150, 356], [I.cx, 356], [I.cx, I.y]], label: 'ADMIN', lx: K.cx - 132, ly: 372 },
    { pts: [[K.cx + 150, K.bottom], [K.cx + 150, 356], [J.cx, 356], [J.cx, J.y]], label: 'USER', lx: K.cx + 132, ly: 372 },
    { pts: [[K.right, K.cy], [1150, K.cy], [1150, 446], [L.right, 446], [L.right, L.y]], label: '越权', lx: 1136, ly: 410 },
  ];
  return { nodes, edges, h: 540 };
}

// ---------------- 图4-2 采集与处理 ----------------
function f42() {
  const c1 = PAD, c2 = 660;
  const nodes = [];
  const S1 = box('S1', c1, 24, '媒体源直连 RSS', { w: 180 });
  const S2 = box('S2', c1 + 190, 24, 'GDELT（FIPS 10-4）', { w: 180 });
  const S3 = box('S3', c1 + 380, 24, 'Google News 按国', { w: 180 });
  const C = box('C', c1, 112, '节流与熔断：8 秒间隔，429 递增冷却', { w: 560 });
  const D = box('D', c1, 200, '文本清洗：去标签、反转义、截断', { w: 560 });
  const E = box('E', c1, 288, '国家归属推断：标题优先，摘要兜底', { w: 560 });
  const F = box('F', c1, 376, '按标题去重 existsByTitle', { w: 560 });
  const G = box('G', c2, 24, '三层分类', { w: 500 });
  const H = box('H', c2, 112, '关键词正则', { w: 500 });
  const I = box('I', c2, 200, '向量 kNN：5 邻居取 3 票', { w: 500 });
  const J = box('J', c2, 288, 'LLM 模型兜底', { w: 500 });
  const K = box('K', c2, 376, '写入 news_item', { w: 500 });
  const L = box('L', c2, 464, '事件聚类', { w: 500 });
  const Mx = box('M', c2, 552, '轮末 SSE 广播', { w: 500 });
  nodes.push(S1, S2, S3, C, D, E, F, G, H, I, J, K, L, Mx);

  const edges = [
    { pts: [[S1.cx, S1.bottom], [S1.cx, C.y]], label: '' },
    { pts: [[S2.cx, S2.bottom], [S2.cx, C.y]] },
    { pts: [[S3.cx, S3.bottom], [S3.cx, C.y]] },
    DOWN(C, D), DOWN(D, E), DOWN(E, F),
    WRAP(F, G),
    DOWN(G, H), DOWN(H, I), DOWN(I, J), DOWN(J, K), DOWN(K, L), DOWN(L, Mx),
  ];
  return { nodes, edges, h: 620 };
}

// ---------------- 图4-3 聚类 ----------------
function f43() {
  const c1 = PAD;
  const nodes = [];
  const S = box('S', c1, 24, '新报道入库', { w: 720 });
  const E = box('E', c1, 112, '提取标题词元与 384 维向量', { w: 720 });
  const P = box('P', c1, 200, '词面通道\n加权重合度 0.30');
  const V = box('V', 440, 200, '向量通道\n0.82 并入，0.72 起需佐证');
  const F = box('F', c1, 300, '双通道融合判定', { w: 720 });
  const M = box('M', c1, 400, '并入既有事件\n更新标题与中心向量');
  const N = box('N', 440, 400, '新建事件\n不并入');
  const C = box('C', c1, 500, '主题分节 0.50', { w: 720 });
  const A = box('A', c1, 588, '跨事件对齐 0.78', { w: 720 });
  const T = box('T', c1, 676, '事件树与时间线', { w: 720 });
  nodes.push(S, E, P, V, F, M, N, C, A, T);

  const edges = [
    DOWN(S, E),
    { pts: [[E.cx, E.bottom], [E.cx, 180], [P.cx, 180], [P.cx, P.y]] },
    { pts: [[E.cx, 180], [V.cx, 180], [V.cx, V.y]] },
    { pts: [[P.cx, P.bottom], [P.cx, 280], [F.cx - 60, 280], [F.cx - 60, F.y]] },
    { pts: [[V.cx, V.bottom], [V.cx, 280], [F.cx + 60, 280], [F.cx + 60, F.y]] },
    { pts: [[F.cx - 60, F.bottom], [F.cx - 60, 380], [M.cx, 380], [M.cx, M.y]], label: '相似', dx: -40, dy: 0 },
    { pts: [[F.cx + 60, F.bottom], [F.cx + 60, 380], [N.cx, 380], [N.cx, N.y]], label: '不相似', dx: 44, dy: 0 },
    { pts: [[M.cx, M.bottom], [M.cx, 480], [C.cx - 100, 480], [C.cx - 100, C.y]] },
    { pts: [[N.cx, N.bottom], [N.cx, 480], [C.cx + 100, 480], [C.cx + 100, C.y]] },
    DOWN(C, A), DOWN(A, T),
  ];
  return { nodes, edges, h: 730, w: 780 };
}

const which = process.argv[2] || 'f41';
const map = { f41, f42, f43 };
const file = { f41: '图4_1_new.png', f42: '图4_2_new.png', f43: '图4_3_new.png' };
const { nodes, edges, h, w } = map[which]();
const width = w || W;

const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${h}" viewBox="0 0 ${width} ${h}">
<defs><marker id="ar" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse">
<path d="M 0 0 L 10 5 L 0 10 z" fill="#333"/></marker></defs>
${svgBody(nodes, edges)}</svg>`;

const browser = await puppeteer.launch({
  headless: 'new',
  executablePath: 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
  args: ['--no-sandbox'],
});
try {
  const page = await browser.newPage();
  await page.setViewport({ width, height: h, deviceScaleFactor: 3 });
  await page.setContent(`<html><head><meta charset="utf-8"><style>body{margin:0;background:#fff}svg{display:block}</style></head><body>${svg}</body></html>`);
  await page.screenshot({ path: file[which], clip: { x: 0, y: 0, width, height: h } });
  console.log('rendered', file[which], width, h);
} finally {
  await browser.close();
}
