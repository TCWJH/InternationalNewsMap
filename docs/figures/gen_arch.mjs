import path from 'node:path';
import puppeteer from 'puppeteer';

const dir = path.dirname(new URL(import.meta.url).pathname.replace(/^\/([A-Z]:)/, '$1'));
const out = path.join(dir, '图2_1_new.png');

const chips = (arr) => arr.map((c) => `<span class="chip">${c}</span>`).join('');

const html = `<!doctype html><html><head><meta charset="utf-8"><style>
*{margin:0;padding:0;box-sizing:border-box}
body{width:1240px;height:660px;background:#fff;font-family:"Microsoft YaHei","Segoe UI",sans-serif;color:#243447;position:relative}
.band{position:absolute;border:1px solid #b9c8d6;border-radius:6px;background:#fbfcfe}
.bt{background:#e9eff5;border-bottom:1px solid #b9c8d6;border-radius:5px 5px 0 0;
    font-size:15px;font-weight:700;color:#1f3550;padding:8px 14px;letter-spacing:.3px}
.chips{display:flex;flex-wrap:wrap;gap:8px;padding:11px 14px}
.chip{background:#fff;border:1px solid #c3d0dc;border-radius:4px;padding:6px 11px;font-size:13px;line-height:1.1;color:#33475b}
.lbl{position:absolute;font-size:12.5px;color:#5c7186;background:#fff;padding:0 5px}
#b1{left:36px;top:20px;width:1168px;height:90px}
#b2{left:36px;top:152px;width:1168px;height:96px}
#b3{left:36px;top:288px;width:1168px;height:96px}
#b4{left:36px;top:448px;width:470px;height:168px}
#b5{left:640px;top:448px;width:564px;height:168px}
</style></head><body>
<div class="band" id="b1"><div class="bt">展示层 · React 19 + TypeScript + Vite + zustand</div>
  <div class="chips">${chips(['世界地图 ECharts', '新闻面板', '简报', '数据分析', '管理端'])}</div></div>
<div class="band" id="b2"><div class="bt">控制层 · Spring Boot 3.4.5 · 18 个 Controller</div>
  <div class="chips">${chips(['NewsController', 'EventController', 'BriefingController', 'AuthController', 'AdminUserController', '…共 18 个'])}</div></div>
<div class="band" id="b3"><div class="bt">业务服务层</div>
  <div class="chips">${chips(['采集调度', '分类漏斗', '聚类与对齐', '向量服务', 'LLM 兜底', '简报生成', 'RBAC 授权'])}</div></div>
<div class="band" id="b4"><div class="bt">采集层 · 三通道</div>
  <div class="chips">${chips(['媒体源直连 RSS', 'GDELT（FIPS 10-4）', 'Google News 按国检索'])}</div></div>
<div class="band" id="b5"><div class="bt">持久层 · MySQL 8 / InnoDB</div>
  <div class="chips">${chips(['news_item', 'news_event', 'country', 'daily_briefing', 'weekly_briefing', 'fetch_round', 'admin_user', 'user_bookmark', 'user_follow'])}</div></div>
<svg width="1240" height="660" style="position:absolute;left:0;top:0">
  <defs><marker id="a" markerWidth="9" markerHeight="9" refX="7" refY="3" orient="auto">
    <path d="M0,0 L7,3 L0,6 z" fill="#7d93a8"/></marker></defs>
  <g stroke="#7d93a8" stroke-width="1.6" fill="none" marker-end="url(#a)">
    <line x1="620" y1="110" x2="620" y2="150"/>
    <line x1="620" y1="248" x2="620" y2="286"/>
    <line x1="300" y1="384" x2="300" y2="446"/>
    <line x1="720" y1="384" x2="720" y2="446"/>
    <line x1="506" y1="532" x2="638" y2="532"/>
  </g>
</svg>
<div class="lbl" style="left:628px;top:114px">HTTP / SSE</div>
<div class="lbl" style="left:628px;top:252px">方法调用</div>
<div class="lbl" style="left:308px;top:396px">触发</div>
<div class="lbl" style="left:728px;top:396px">Spring Data JPA</div>
<div class="lbl" style="left:540px;top:508px">入库</div>
</body></html>`;

const browser = await puppeteer.launch({
  headless: 'new',
  executablePath: 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
  args: ['--no-sandbox'],
});
const page = await browser.newPage();
await page.setViewport({ width: 1240, height: 660, deviceScaleFactor: 3 });
await page.setContent(html, { waitUntil: 'networkidle0' });
await page.screenshot({ path: out });
await browser.close();
console.log('ok', out);
