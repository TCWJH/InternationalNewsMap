/* 管理端界面示意图 2 张：图6-14 新闻与用户管理、图6-15 采集健康度监控 */
import { chromium } from 'playwright-core';
import path from 'node:path';
const OUT = 'D:/PROGRAM/InternationalNewsMap/docs/figures';

const CSS = `
*{margin:0;padding:0;box-sizing:border-box}
body{width:1400px;height:820px;background:#0c1218;color:#d7e2ea;font-family:"Microsoft YaHei",sans-serif;
 display:flex;overflow:hidden}
.side{width:210px;background:#0e161e;border-right:1px solid #22313e;padding:18px 14px;flex-shrink:0}
.brand{font-size:15px;font-weight:700;color:#eef4f8;letter-spacing:1px;margin-bottom:4px}
.brand small{display:block;color:#5d7a8c;font-size:9px;letter-spacing:2px;font-weight:400;margin-top:3px}
.nav{margin-top:26px}
.nav .g{color:#4d6676;font-size:10px;letter-spacing:2px;margin:16px 0 8px}
.nav a{display:block;padding:9px 11px;color:#9fb3c0;font-size:12.5px;border-radius:4px;margin-bottom:3px;text-decoration:none}
.nav a.on{background:#1a2733;color:#e1b12c;border-left:3px solid #e1b12c;padding-left:8px}
.main{flex:1;display:flex;flex-direction:column;padding:20px 26px;overflow:hidden}
.top{display:flex;justify-content:space-between;align-items:center;border-bottom:1px solid #22313e;padding-bottom:14px;margin-bottom:18px}
.top h1{font-size:20px;color:#eef4f8}
.top h1 small{font-size:11px;color:#5d7a8c;letter-spacing:2px;margin-left:10px}
.top .who{font-size:11px;color:#7f97a6;background:#16222e;border:1px solid #2a3a48;padding:6px 12px;border-radius:4px}
.tabs{display:flex;gap:6px;margin-bottom:16px}
.tabs span{padding:7px 16px;font-size:12px;color:#7f97a6;border:1px solid #2a3a48;border-radius:4px;cursor:pointer}
.tabs span.on{background:#e1b12c;color:#0c1218;font-weight:700;border-color:#e1b12c}
.kpis{display:flex;gap:14px;margin-bottom:18px}
.kpi{flex:1;background:#121b24;border:1px solid #2a3a48;border-radius:6px;padding:14px 18px}
.kpi .v{font-size:25px;color:#e1b12c;font-weight:700}
.kpi .l{font-size:11px;color:#7f97a6;margin-top:4px}
.panel{background:#121b24;border:1px solid #2a3a48;border-radius:6px;padding:16px;margin-bottom:16px;flex:1}
.panel h2{font-size:13px;color:#35c2c2;margin-bottom:14px;letter-spacing:.5px}
table{width:100%;border-collapse:collapse;font-size:11.5px}
th{text-align:left;color:#5d7a8c;font-weight:400;padding:8px 10px;border-bottom:1px solid #2a3a48}
td{padding:9px 10px;color:#bcd0dc;border-bottom:1px solid #1a2733}
.tag{display:inline-block;padding:2px 8px;border-radius:3px;font-size:10px;border:1px solid #2a3a48}
.tag.r{border-color:#7a3535;color:#e08a8a}.tag.g{border-color:#2f5e42;color:#7fd39a}.tag.y{border-color:#7a6a2c;color:#e8d78a}
.btn{background:#e1b12c;color:#0c1218;font-size:10px;padding:3px 9px;border-radius:3px;font-weight:700}
.bar{height:9px;background:#1a2733;border-radius:5px;overflow:hidden;margin-top:6px}
.bar i{display:block;height:100%;background:linear-gradient(90deg,#e1b12c,#e05a5a)}
.chart{display:flex;align-items:flex-end;gap:9px;height:180px;padding:10px 0;border-bottom:1px solid #2a3a48}
.chart .b{flex:1;background:linear-gradient(180deg,#35c2c2,#1a5c6e);border-radius:3px 3px 0 0;position:relative}
.chart .b span{position:absolute;bottom:-18px;left:0;right:0;text-align:center;font-size:9px;color:#5d7a8c}
.legend{font-size:10px;color:#5d7a8c;margin-top:24px}
.foot{margin-top:auto;font-size:10px;color:#4d6676;letter-spacing:2px;border-top:1px solid #22313e;padding-top:10px;display:flex;justify-content:space-between}
`;

const sideNav = (on) => `<div class="side">
<div class="brand">NEWSMAP<small>ADMIN CONSOLE</small></div>
<div class="nav">
<div class="g">运维管理</div>
<a class="${on==='news'?'on':''}">◈ 新闻管理</a>
<a class="${on==='user'?'on':''}">◈ 用户管理</a>
<a class="${on==='cluster'?'on':''}">◈ 聚类质检</a>
<a class="${on==='align'?'on':''}">◈ 对齐审查</a>
<a class="${on==='health'?'on':''}">◈ 采集监控</a>
<div class="g">系统</div><a>◈ 返回前台</a>
</div></div>`;

// 图6-14 新闻与用户管理
const f614 = `<!doctype html><html><head><meta charset="utf-8"><style>${CSS}</style></head><body>
${sideNav('news')}
<div class="main">
<div class="top"><h1>新闻管理<small>/ NEWS & USER MANAGEMENT</small></h1><div class="who">◉ ROLE_ADMIN · 系统管理员</div></div>
<div class="tabs"><span class="on">新闻条目</span><span>用户账号</span></div>
<div class="kpis">
 <div class="kpi"><div class="v">6,431</div><div class="l">新闻条目总数</div></div>
 <div class="kpi"><div class="v">662</div><div class="l">活跃事件</div></div>
 <div class="kpi"><div class="v">128</div><div class="l">注册用户</div></div>
 <div class="kpi"><div class="v">7</div><div class="l">覆盖国家</div></div>
</div>
<div class="panel"><h2>▤ 条目列表（分页查询 · 编辑 · 下架）</h2>
<table><thead><tr><th>编号</th><th>标题</th><th>国家</th><th>标签</th><th>严重度</th><th>操作</th></tr></thead><tbody>
<tr><td>#5627</td><td>Russia calls on French, UK envoys to confirm Macron-Burnham phone call</td><td>FRANCE</td><td><span class="tag">政治</span></td><td><span class="tag r">危急</span></td><td><span class="btn">编辑</span> <span class="btn">下架</span></td></tr>
<tr><td>#5626</td><td>Gambia's Barrow seeks third term as voters weigh blackouts and prices</td><td>GAMBIA</td><td><span class="tag">政治</span></td><td><span class="tag y">警告</span></td><td><span class="btn">编辑</span> <span class="btn">下架</span></td></tr>
<tr><td>#5625</td><td>TSMC to invest additional $100 billion in US</td><td>USA</td><td><span class="tag">科技</span></td><td><span class="tag g">稳定</span></td><td><span class="btn">编辑</span> <span class="btn">下架</span></td></tr>
<tr><td>#5624</td><td>Middle East live: Riyadh landmark Faisaliah Tower struck by drone</td><td>SAUDI</td><td><span class="tag">防务</span></td><td><span class="tag r">危急</span></td><td><span class="btn">编辑</span> <span class="btn">下架</span></td></tr>
</tbody></table></div>
<div class="foot"><span>PRTS 全球情报终端 · ADMIN CONSOLE</span><span>6-14</span></div>
</div></body></html>`;

// 图6-15 采集健康度监控
const f615 = `<!doctype html><html><head><meta charset="utf-8"><style>${CSS}</style></head><body>
${sideNav('health')}
<div class="main">
<div class="top"><h1>采集健康度监控<small>/ FETCH HEALTH MONITOR</small></h1><div class="who">◉ ROLE_ADMIN · 系统管理员</div></div>
<div class="tabs"><span class="on">今日健康</span><span>历史趋势</span></div>
<div class="kpis">
 <div class="kpi"><div class="v">3</div><div class="l">采集通道数</div></div>
 <div class="kpi"><div class="v">1,204</div><div class="l">今日抓取总数</div></div>
 <div class="kpi"><div class="v" style="color:#5fbf7a">98.6%</div><div class="l">成功入库率</div></div>
 <div class="kpi"><div class="v" style="color:#e05a5a">1</div><div class="l">熔断中通道</div></div>
</div>
<div class="panel"><h2>▤ 各通道状态</h2>
<table><thead><tr><th>通道</th><th>标识</th><th>抓取</th><th>成功</th><th>失败</th><th>状态</th></tr></thead><tbody>
<tr><td>媒体源直连 RSS</td><td>RSS_DIRECT</td><td>682</td><td>681</td><td>1</td><td><span class="tag g">正常</span></td></tr>
<tr><td>GDELT 全球事件库</td><td>GDELT</td><td>392</td><td>392</td><td>0</td><td><span class="tag y">熔断中(30min)</span></td></tr>
<tr><td>Google News 按国检索</td><td>GOOGLE_NEWS</td><td>130</td><td>129</td><td>1</td><td><span class="tag g">正常</span></td></tr>
</tbody></table></div>
<div class="panel" style="flex:0.7"><h2>▤ 近 7 日新增趋势</h2>
<div class="chart">
 ${[55,70,48,88,95,62,78].map((h,i)=>`<div class="b" style="height:${h}%"><span>12/${String(i+1).padStart(2,'0')}</span></div>`).join('')}
</div>
<div class="legend">横轴：近 7 日 · 纵轴：新增条目数（单位：条） · 数据源：fetch_round 轮次快照表</div>
</div>
<div class="foot"><span>PRTS 全球情报终端 · ADMIN CONSOLE</span><span>6-15</span></div>
</div></body></html>`;

const b = await chromium.launch({ channel: 'msedge', headless: true });
for (const [name, html] of [['run_6_14', f614], ['run_6_15', f615]]) {
  const p = await b.newPage({ viewport: { width: 1400, height: 820 }, deviceScaleFactor: 1 });
  await p.setContent(html);
  await p.waitForTimeout(150);
  await p.screenshot({ path: path.join(OUT, name + '.png') });
  await p.close();
  console.log('generated', name);
}
await b.close();
console.log('DONE');
