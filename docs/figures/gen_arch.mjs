import path from 'node:path';
import puppeteer from 'puppeteer';

const dir = path.dirname(new URL(import.meta.url).pathname.replace(/^\/([A-Z]:)/, '$1'));
const out = path.join(dir, '图2_1_new.png');

const chips = (arr) => arr.map((c) => `<span class="chip">${c}</span>`).join('');

const html = `<!doctype html><html><head><meta charset="utf-8"><style>
*{margin:0;padding:0;box-sizing:border-box}
body{width:1180px;height:640px;background:#fff;font-family:"SimSun","宋体",serif;color:#111;position:relative}
.band{position:absolute;border:1.2px solid #333;background:#fff}
.bt{border-bottom:1.2px solid #333;font-size:16px;font-weight:700;color:#111;padding:7px 12px;letter-spacing:.4px}
.chips{display:flex;flex-wrap:wrap;gap:7px;padding:10px 12px}
.chip{background:#fff;border:1px solid #555;padding:6px 10px;font-size:14px;line-height:1.1;color:#111}
.lbl{position:absolute;font-size:13.5px;color:#111;background:#fff;padding:0 4px}
#b1{left:24px;top:16px;width:1132px;height:88px}
#b2{left:24px;top:142px;width:1132px;height:92px}
#b3{left:24px;top:272px;width:1132px;height:92px}
#b4{left:24px;top:412px;width:452px;height:150px}
#b5{left:560px;top:412px;width:596px;height:150px}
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
<svg width="1180" height="640" style="position:absolute;left:0;top:0">
  <defs><marker id="a" markerWidth="10" markerHeight="10" refX="8" refY="3.2" orient="auto">
    <path d="M0,0 L8,3.2 L0,6.4 z" fill="#333"/></marker></defs>
  <g stroke="#333" stroke-width="1.2" fill="none" marker-end="url(#a)">
    <line x1="590" y1="104" x2="590" y2="140"/>
    <line x1="590" y1="234" x2="590" y2="270"/>
    <line x1="278" y1="364" x2="278" y2="410"/>
    <line x1="700" y1="364" x2="700" y2="410"/>
    <line x1="476" y1="492" x2="556" y2="492"/>
  </g>
</svg>
<div class="lbl" style="left:596px;top:108px">HTTP / SSE</div>
<div class="lbl" style="left:596px;top:238px">方法调用</div>
<div class="lbl" style="left:284px;top:368px">触发</div>
<div class="lbl" style="left:706px;top:368px">Spring Data JPA</div>
<div class="lbl" style="left:492px;top:470px">入库</div>
</body></html>`;

const browser = await puppeteer.launch({
  headless: 'new',
  executablePath: 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
  args: ['--no-sandbox'],
});
const page = await browser.newPage();
await page.setViewport({ width: 1180, height: 640, deviceScaleFactor: 3 });
await page.setContent(html, { waitUntil: 'networkidle0' });
await page.screenshot({ path: out });
await browser.close();
console.log('ok', out);
