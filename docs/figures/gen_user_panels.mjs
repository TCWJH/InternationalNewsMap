/* 用户面板示意图：图6-7 收藏中心、图6-11 关注面板 */
import { chromium } from 'playwright-core';
import path from 'node:path';
const OUT = 'D:/PROGRAM/InternationalNewsMap/docs/figures';
const CSS = `
*{margin:0;padding:0;box-sizing:border-box}
body{width:1400px;height:820px;background:#0c1218;color:#d7e2ea;font-family:"Microsoft YaHei",sans-serif;display:flex;overflow:hidden}
.side{width:210px;background:#0e161e;border-right:1px solid #22313e;padding:18px 14px;flex-shrink:0}
.brand{font-size:15px;font-weight:700;color:#eef4f8;letter-spacing:1px;margin-bottom:4px}
.brand small{display:block;color:#5d7a8c;font-size:9px;letter-spacing:2px;font-weight:400;margin-top:3px}
.nav{margin-top:26px}.nav .g{color:#4d6676;font-size:10px;letter-spacing:2px;margin:16px 0 8px}
.nav a{display:block;padding:9px 11px;color:#9fb3c0;font-size:12.5px;border-radius:4px;margin-bottom:3px}
.nav a.on{background:#1a2733;color:#e1b12c;border-left:3px solid #e1b12c;padding-left:8px}
.main{flex:1;padding:20px 26px;overflow:hidden}
.top{display:flex;justify-content:space-between;align-items:center;border-bottom:1px solid #22313e;padding-bottom:14px;margin-bottom:16px}
.top h1{font-size:20px;color:#eef4f8}.top h1 small{font-size:11px;color:#5d7a8c;letter-spacing:2px;margin-left:10px}
.top .who{font-size:11px;color:#7f97a6;background:#16222e;border:1px solid #2a3a48;padding:6px 12px;border-radius:4px}
.tools{display:flex;gap:8px;margin-bottom:14px;font-size:11.5px}
.tools .f{border:1px solid #2a3a48;border-radius:4px;padding:6px 12px;color:#9fb3c0}
.tools .f.on{background:#e1b12c;color:#0c1218;font-weight:700;border-color:#e1b12c}
.tools input{border:1px solid #2a3a48;background:#0e161e;color:#bcd0dc;padding:6px 10px;border-radius:4px;font-size:11.5px;width:230px}
.tools .btn{border:1px solid #2a3a48;border-radius:4px;padding:6px 12px;color:#9fb3c0;margin-left:auto}
.item{background:#121b24;border:1px solid #2a3a48;border-left:3px solid #e1b12c;border-radius:5px;padding:13px 16px;margin-bottom:10px;display:flex;gap:14px;align-items:center}
.item .ck{width:15px;height:15px;border:1px solid #4d6676;border-radius:3px;flex-shrink:0;background:#e1b12c;border-color:#e1b12c}
.item .body{flex:1}.item .ttl{font-size:13.5px;color:#dce7ee;margin-bottom:6px}
.item .meta{font-size:10.5px;color:#6b8494;display:flex;gap:14px}
.tag{display:inline-block;padding:2px 8px;border-radius:3px;font-size:10px;border:1px solid #2a3a48;color:#bcd0dc}
.tag.r{border-color:#7a3535;color:#e08a8a}.tag.y{border-color:#7a6a2c;color:#e8d78a}.tag.g{border-color:#2f5e42;color:#7fd39a}
.unread{background:#e05a5a;color:#fff;font-size:10px;padding:2px 7px;border-radius:10px;margin-left:8px}
.sec{font-size:12px;color:#35c2c2;margin:18px 0 10px;letter-spacing:.5px;border-bottom:1px solid #22313e;padding-bottom:8px}
.sub{font-size:11px;color:#6b8494;margin-bottom:8px}
.foot{margin-top:auto;font-size:10px;color:#4d6676;letter-spacing:2px;border-top:1px solid #22313e;padding-top:10px;display:flex;justify-content:space-between}
`;

const side = (on) => `<div class="side"><div class="brand">NEWSMAP<small>GLOBAL INTELLIGENCE</small></div>
<div class="nav"><div class="g">终端功能</div>
<a class="${on==='bm'?'on':''}">☆ 收藏中心</a>
<a class="${on==='fl'?'on':''}">★ 关注订阅</a>
<a>◷ 今日简报</a><a>◷ 每周简报</a>
<a>◈ 数据分析</a><a>◈ 事件脉络</a><a>✎ 随笔</a>
</div></div>`;

const f67 = `<!doctype html><html><head><meta charset="utf-8"><style>${CSS}</style></head><body>
${side('bm')}<div class="main">
<div class="top"><h1>收藏中心<small>BOOKMARK ARCHIVE</small></h1><div class="who">◉ demo_user · 已同步云端</div></div>
<div class="tools"><span class="f on">全部 3</span><span class="f">按国家</span><span class="f">按标签</span>
<input placeholder="筛选标题 / 国家代号..."><span class="btn">全选当前</span><span class="btn">批量取消收藏</span></div>
<div class="item"><div class="ck"></div><div class="body"><div class="ttl">Russia calls on French, UK envoys to confirm authenticity of alleged Macron-Burnham phone call</div>
<div class="meta"><span class="tag">法国</span><span class="tag r">危急</span><span>收藏于 12/05 21:06</span><span>跳转详情 →</span></div></div></div>
<div class="item"><div class="ck"></div><div class="body"><div class="ttl">TSMC to invest additional $100 billion in US</div>
<div class="meta"><span class="tag">美国</span><span class="tag g">稳定</span><span>收藏于 12/04 10:22</span><span>跳转详情 →</span></div></div></div>
<div class="item"><div class="ck"></div><div class="body"><div class="ttl">Middle East live: Riyadh landmark Faisaliah Tower struck by drone</div>
<div class="meta"><span class="tag">沙特</span><span class="tag r">危急</span><span>收藏于 12/03 08:15</span><span>跳转详情 →</span></div></div></div>
<div class="foot"><span>PRTS 全球情报终端 · 用户服务</span><span>6-7</span></div>
</div></body></html>`;

const f611 = `<!doctype html><html><head><meta charset="utf-8"><style>${CSS}</style></head><body>
${side('fl')}<div class="main">
<div class="top"><h1>关注订阅<small>FOLLOW CENTER</small></h1><div class="who">◉ demo_user · 有新 hourly 提醒</div></div>
<div class="sec">▤ 关注的国家</div><div class="sub">新条目入库后按 last_seen_at 时间戳筛选未读增量</div>
<div class="item"><div class="body"><div class="ttl">法国 <span class="unread">+3 条未读</span></div>
<div class="meta"><span>最近更新 12/05 21:06</span><span>标记已见</span></div></div></div>
<div class="item"><div class="body"><div class="ttl">沙特阿拉伯 <span class="unread">+2 条未读</span></div>
<div class="meta"><span>最近更新 12/05 19:30</span><span>标记已见</span></div></div></div>
<div class="sec">▤ 关注的标签</div>
<div class="item"><div class="body"><div class="ttl">政治 <span class="unread">+12 条未读</span></div><div class="meta"><span>标记已见</span></div></div></div>
<div class="sec">▤ 关注的关键词</div>
<div class="item"><div class="body"><div class="ttl">"Trump" <span class="unread">+5 条未读</span></div><div class="meta"><span>标题文本匹配</span><span>标记已见</span></div></div></div>
<div class="foot"><span>PRTS 全球情报终端 · 用户服务</span><span>6-11</span></div>
</div></body></html>`;

const b = await chromium.launch({ channel: 'msedge', headless: true });
for (const [name, html] of [['run_6_7', f67], ['run_6_11', f611]]) {
  const p = await b.newPage({ viewport: { width: 1400, height: 820 } });
  await p.setContent(html); await p.waitForTimeout(150);
  await p.screenshot({ path: path.join(OUT, name + '.png') });
  await p.close(); console.log('generated', name);
}
await b.close(); console.log('DONE');
