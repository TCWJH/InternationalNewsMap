// 追加图表生成器（素色版式）：用例图、部署图、数据流图、状态图、类图
// 用法: node gen_extra.mjs <name>   name ∈ uc | dep | dfd | st | cls
import puppeteer from 'puppeteer';

const FS = 17;
const LH = 22;

const W = {
  uc: 1280, dep: 1180, dfd: 1180, st: 1120, cls: 1180,
};
const H = {
  uc: 700, dep: 620, dfd: 620, st: 380, cls: 700,
};

const esc = (s) => s.replace(/&/g, '&amp;').replace(/</g, '&lt;');
const textW = (s) => {
  let w = 0;
  for (const ch of s) w += /[\u4e00-\u9fff\uff00-\uffef]/.test(ch) ? FS : FS * 0.56;
  return w;
};

function block(x, y, w, h, lines, opt = {}) {
  const rx = opt.rx === undefined ? 0 : opt.rx;
  const fs = opt.fs || FS;
  const lh = opt.lh || LH;
  let s = `<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="${rx}" ry="${rx}" fill="${opt.fill || '#fff'}" stroke="#333" stroke-width="1.3"${opt.dash ? ' stroke-dasharray="6 4"' : ''}/>`;
  const top = y + h / 2 - ((lines.length - 1) * lh) / 2;
  lines.forEach((ln, i) => {
    s += `<text x="${x + w / 2}" y="${top + i * lh}" font-family="SimSun,serif" font-size="${fs}" fill="#111" text-anchor="middle" dominant-baseline="middle">${esc(ln)}</text>`;
  });
  return s;
}

function label(x, y, s, fs = FS, anchor = 'middle') {
  return `<text x="${x}" y="${y}" font-family="SimSun,serif" font-size="${fs}" fill="#111" text-anchor="${anchor}" dominant-baseline="middle">${esc(s)}</text>`;
}

function line(pts, opt = {}) {
  const p = pts.map((q) => `${q[0]},${q[1]}`).join(' ');
  const arrow = opt.arrow === false ? '' : ' marker-end="url(#ar)"';
  return `<polyline points="${p}" fill="none" stroke="#333" stroke-width="1.3"${opt.dash ? ' stroke-dasharray="6 4"' : ''}${arrow}/>`;
}

function actor(x, y, name) {
  // 头 (x,y-52) r=13，躯干 y-39..y-8，臂 y-30，腿 y..y+22
  let s = `<circle cx="${x}" cy="${y - 52}" r="13" fill="#fff" stroke="#333" stroke-width="1.3"/>`;
  s += line([[x, y - 39], [x, y - 8]], { arrow: false });
  s += line([[x - 22, y - 30], [x + 22, y - 30]], { arrow: false });
  s += line([[x, y - 8], [x - 18, y + 16]], { arrow: false });
  s += line([[x, y - 8], [x + 18, y + 16]], { arrow: false });
  s += label(x, y + 54, name);
  return s;
}

function store(x, y, w, h, code, name) {
  // 数据存储：开口矩形（上下两条横线 + 左右两条竖线，右侧不封口）
  let s = `<rect x="${x}" y="${y}" width="${w}" height="${h}" fill="#fff" stroke="none"/>`;
  s += `<line x1="${x}" y1="${y}" x2="${x + w}" y2="${y}" stroke="#333" stroke-width="1.3"/>`;
  s += `<line x1="${x}" y1="${y + 12}" x2="${x + w}" y2="${y + 12}" stroke="#333" stroke-width="1.3"/>`;
  s += `<line x1="${x}" y1="${y + h}" x2="${x + w}" y2="${y + h}" stroke="#333" stroke-width="1.3"/>`;
  s += `<line x1="${x}" y1="${y}" x2="${x}" y2="${y + h}" stroke="#333" stroke-width="1.3"/>`;
  s += label(x + 12, y + 7, code, 12, 'start');
  s += label(x + w / 2, y + h / 2 + 8, name, 15);
  return s;
}

// ---------------- 用例图 ----------------
function uc() {
  const SYS = { x: 100, y: 170, w: 1150, h: 500 };
  let s = block(SYS.x, SYS.y, SYS.w, SYS.h, []).replace('/>', ' fill="none"/>');
  s += label(SYS.x + 16, SYS.y + 24, '全球新闻地图系统', 16, 'start');
  const cols = [300, 740, 1120];
  [['匿名访客', 0], ['注册用户', 1], ['管理员', 2]].forEach(([n, i]) => {
    s += actor(cols[i], 90, n);
  });
  // 注册用户 泛化 匿名访客
  s += `<line x1="740" y1="60" x2="330" y2="60" stroke="#333" stroke-width="1.3" stroke-dasharray="6 4"/>`;
  s += `<polygon points="330,60 348,52 348,68" fill="#fff" stroke="#333" stroke-width="1.3"/>`;
  const rows = [250, 340, 430, 520];
  const cases = [
    ['浏览新闻地图', '搜索与筛选新闻', '查看事件树与简报', '历史回放'],
    ['注册与登录', '收藏新闻', '关注国家/标签/事件', '查看关注新进展'],
    ['管理新闻条目', '管理用户账号', '聚类质检与对齐审查', '采集健康度监控'],
  ];
  cases.forEach((list, ci) => {
    list.forEach((name, ri) => {
      const cy = rows[ri];
      s += `<ellipse cx="${cols[ci]}" cy="${cy}" rx="132" ry="30" fill="#fff" stroke="#333" stroke-width="1.3"/>`;
      s += label(cols[ci], cy, name);
      // 参与者到用例：左侧干线 + 横向短线
      const trunkX = cols[ci] - 196;
    });
  });
  cols.forEach((cx) => {
    const trunkX = cx - 185;
    s += line([[cx, 150], [trunkX, 150], [trunkX, 520]], { arrow: false });
    [250, 340, 430, 520].forEach((cy) => {
      s += line([[trunkX, cy], [cx - 112, cy]], { arrow: false });
    });
  });
  return { w: W.uc, h: H.uc, body: s };
}

// ---------------- 部署图 ----------------
function dep() {
  let s = '';
  const L = 40;
  const R = 640;
  const wL = 480;
  const wR = 500;
  // 左列：浏览器 → 应用服务器 → 数据库
  s += block(L, 30, wL, 96, ['浏览器（Chrome / Edge）', 'React 19 + ECharts 静态资源'], { rx: 6 });
  s += block(L, 190, wL, 210, ['应用服务器（内嵌 Tomcat，端口 8080）', 'Spring Security → Controller → Service', 'SseBroadcaster / JPA / 定时任务'], { rx: 6 });
  s += block(L, 464, wL, 96, ['MySQL 8.0 · InnoDB', '9 张数据表，JPA 自动建表'], { rx: 6 });
  // 右列：外部依赖
  s += block(R, 30, wR, 150, ['外部新闻来源', '媒体源 RSS × 8 · GDELT API', 'Google News RSS / rss2json 代理'], { rx: 6 });
  s += block(R, 250, wR, 96, ['大模型服务（OpenAI 兼容）', '智谱 GLM-4.5-Flash'], { rx: 6 });
  s += block(R, 420, wR, 96, ['本地语义模型', 'all-MiniLM-L6-v2 · ONNX 384 维'], { rx: 6 });
  // 连线
  s += line([[L + wL / 2, 126], [L + wL / 2, 190]], {});
  s += label(L + wL / 2 + 60, 158, 'HTTPS / SSE');
  s += line([[L + wL / 2, 400], [L + wL / 2, 464]], {});
  s += label(L + wL / 2 + 46, 432, 'JDBC');
  s += line([[R, 105], [600, 105], [600, 232], [L + wL, 232]], {});
  s += line([[R, 298], [L + wL, 298]], {});
  s += line([[R, 468], [600, 468], [600, 372], [L + wL, 372]], {});
  s += label(L + wL + 44, 358, '本地推理');
  return { w: W.dep, h: H.dep, body: s };
}

// ---------------- 数据流图 ----------------
function dfd() {
  let s = '';
  const w = 240;
  const h = 64;
  const y1 = 36;
  s += block(30, y1, w, h, ['外部新闻来源', 'RSS / GDELT / Google News'], { dash: true });
  s += block(300, y1, w, h, ['清洗与归属推断', '去标签、反转义、归国'], { rx: 8 });
  s += block(570, y1, w, h, ['去重与分类', 'existsByTitle · 10 类'], { rx: 8 });
  s += block(840, y1, w, h, ['事件聚类', '词面 0.30 / 向量 0.82'], { rx: 8 });
  s += line([[270, 68], [300, 68]], {});
  s += line([[540, 68], [570, 68]], {});
  s += line([[810, 68], [840, 68]], {});
  // D1 / D2
  s += store(585, 150, 220, 56, 'D1', 'news_item');
  s += store(855, 150, 220, 56, 'D2', 'news_event');
  s += line([[695, 100], [695, 150]], { dash: true });
  s += line([[965, 100], [965, 150]], { dash: true });
  // 简报链
  s += block(855, 250, w, h, ['简报生成', '日报 07:00 · 周报周一'], { rx: 8 });
  s += line([[1080, 68], [1120, 68], [1120, 282], [1095, 282]], {});
  s += store(855, 360, 220, 56, 'D3', 'daily / weekly');
  s += line([[965, 314], [965, 360]], { dash: true });
  // 查询与推送
  s += block(455, 460, 250, h, ['查询与推送接口', 'REST + SSE'], { rx: 8 });
  s += line([[695, 206], [695, 460]], {});
  s += line([[855, 178], [830, 178], [830, 430], [705, 430], [705, 478]], {});
  s += line([[965, 416], [965, 500], [705, 500]], {});
  // 外部实体
  s += block(30, 540, 220, 56, ['用户（浏览器）', ''], { dash: true });
  s += block(760, 540, 220, 56, ['管理员', ''], { dash: true });
  s += line([[470, 524], [470, 556], [250, 556], [250, 556]], {});
  s += line([[690, 524], [690, 556], [760, 556]], {});
  return { w: W.dfd, h: H.dfd, body: s };
}

// ---------------- 状态图 ----------------
function st() {
  let s = '';
  s += `<circle cx="70" cy="110" r="9" fill="#333"/>`;
  s += block(130, 62, 250, 96, ['新建事件 ACTIVE', 'news_count = 1'], { rx: 12 });
  s += block(500, 62, 270, 96, ['活跃事件 ACTIVE', '更新 latest_title / last_seen'], { rx: 12 });
  s += block(890, 62, 200, 96, ['已关闭 CLOSED', '14 天无新报道'], { rx: 12 });
  s += line([[79, 110], [130, 110]], {});
  s += line([[380, 110], [500, 110]], {});
  s += label(440, 96, '再次命中');
  s += line([[770, 110], [890, 110]], {});
  s += label(830, 96, '3:30 定时');
  // 自环
  s += `<path d="M 600 62 C 600 10, 700 10, 700 62" fill="none" stroke="#333" stroke-width="1.3" marker-end="url(#ar)"/>`;
  s += label(650, 20, '并入新报道');
  // 重建
  s += line([[890, 150], [890, 260], [635, 260], [635, 158]], { dash: true });
  s += label(760, 276, '重建 rebuildAll（管理端触发）');
  s += label(60, 300, '注：事件关闭后仍保留全部成员报道，仅不再接收新报道。', 15, 'start');
  return { w: W.st, h: H.st, body: s };
}

// ---------------- 类图 ----------------
function cls() {
  let s = '';
  const w = 250;
  const gx = [20, 320, 620, 920];
  const rowY = [30, 200, 370, 540];
  const h = 110;
  const rows = [
    [['NewsController', 'GET /api/news', 'SSE /api/news/stream'],
     ['EventController', '事件树与对齐', ''],
     ['BriefingController', '日报 / 周报', ''],
     ['AdminUserController', '用户与权限', '']],
    [['NewsService', '查询 / 写入门面', 'createNews(notify)'],
     ['EventClusterService', '词面 + 向量聚类', 'attachToEvent()'],
     ['BriefingService', '日报 / 周报生成', ''],
     ['AuthServiceImpl', '登录 / 注册 / 资料', '']],
    [['NewsItemRepository', 'JPA 仓库', 'findActiveSince()'],
     ['NewsEventRepository', 'JPA 仓库', ''],
     ['CountryRepository', 'JPA 仓库', ''],
     ['AdminUserRepository', 'JPA 仓库', '']],
    [['NewsItem', 'news_item', ''],
     ['NewsEvent', 'news_event', ''],
     ['Country', 'country', ''],
     ['AdminUser', 'admin_user', '']],
  ];
  rows.forEach((row, ri) => {
    row.forEach((cell, ci) => {
      const lines = [cell[0], cell[1], cell[2]].filter((x) => x !== '');
      s += block(gx[ci], rowY[ri], w, h, lines, { fs: 15, lh: 22 });
    });
  });
  // 层间依赖
  [0, 1, 2].forEach((ri) => {
    for (let ci = 0; ci < 4; ci += 1) {
      s += line([[gx[ci] + w / 2, rowY[ri] + h], [gx[ci] + w / 2, rowY[ri + 1]]], { dash: ri === 2 });
    }
  });
  const lab = [['调用', rowY[0] + h + 12], ['持久化', rowY[1] + h + 12], ['ORM 映射', rowY[2] + h + 12]];
  lab.forEach(([t, y]) => {
    s += label(6, y, t, 13, 'start');
  });
  return { w: W.cls, h: H.cls, body: s };
}

const builders = { uc, dep, dfd, st, cls };
const files = {
  uc: '图2_1_uc.png', dep: '图3_1_dep.png', dfd: '图4_1_dfd.png', st: '图4_5_st.png', cls: '图2_3_cls.png',
};

const which = process.argv[2];
const b = builders[which]();
const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="${b.w}" height="${b.h}" viewBox="0 0 ${b.w} ${b.h}">
<defs><marker id="ar" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse">
<path d="M 0 0 L 10 5 L 0 10 z" fill="#333"/></marker></defs>
<rect x="0" y="0" width="${b.w}" height="${b.h}" fill="#fff"/>
${b.body}</svg>`;

const browser = await puppeteer.launch({
  headless: 'new',
  executablePath: 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
  args: ['--no-sandbox'],
});
try {
  const page = await browser.newPage();
  await page.setViewport({ width: b.w, height: b.h, deviceScaleFactor: 3 });
  await page.setContent(`<html><head><meta charset="utf-8"><style>body{margin:0;background:#fff}svg{display:block}</style></head><body>${svg}</body></html>`);
  await page.screenshot({ path: files[which], clip: { x: 0, y: 0, width: b.w, height: b.h } });
  console.log('rendered', files[which], b.w, b.h);
} finally {
  await browser.close();
}
