/* 生成论文示意图 12 张：图1-1~1-4、图2-1~2-4、图4-1~4-4
   风格：暗色情报终端风，与系统界面呼应；浅色文字、青/黄/红强调色。
   用 Playwright 截图 HTML → PNG。 */
import { chromium } from 'playwright-core';
import fs from 'node:fs';
import path from 'node:path';

const OUT = path.dirname(new URL(import.meta.url).pathname.replace(/^\/([A-Z]:)/, '$1'));

const CSS = `
* { margin:0; padding:0; box-sizing:border-box; }
body { width:1000px; height:620px; background:#0b1016; color:#d7e2ea;
  font-family:"Microsoft YaHei","微软雅黑",sans-serif; padding:34px 42px; position:relative; }
body::before { content:""; position:absolute; inset:0;
  background:repeating-linear-gradient(0deg,rgba(255,255,255,.018) 0,rgba(255,255,255,.018) 1px,transparent 1px,transparent 4px);
  pointer-events:none; }
.hd { border-left:4px solid #e1b12c; padding-left:14px; margin-bottom:8px; }
.hd .kicker { font-size:12px; letter-spacing:3px; color:#5d7a8c; }
.hd h1 { font-size:27px; color:#eef4f8; font-weight:700; letter-spacing:1px; margin-top:2px; }
.sub { font-size:13px; color:#7f97a6; margin:6px 0 24px 18px; letter-spacing:.5px; }
.foot { position:absolute; bottom:16px; left:42px; right:42px; display:flex; justify-content:space-between;
  font-size:11px; color:#4d6676; letter-spacing:2px; border-top:1px solid #22303c; padding-top:8px; }
.card { background:#121b24; border:1px solid #2a3a48; border-radius:6px; padding:14px 16px; }
.card .t { color:#e1b12c; font-size:14px; font-weight:700; margin-bottom:8px; letter-spacing:.5px; }
.card .d { color:#9fb3c0; font-size:12.5px; line-height:1.7; }
.accent-c { color:#35c2c2; } .accent-y { color:#e1b12c; } .accent-r { color:#e05a5a; }
.accent-g { color:#5fbf7a; } .accent-b { color:#5aa9e6; }
.row { display:flex; gap:14px; align-items:stretch; }
.col { flex:1; }
.arrow { color:#4d6676; font-size:22px; display:flex; align-items:center; justify-content:center; }
.varrow { color:#4d6676; font-size:20px; text-align:center; line-height:1; margin:6px 0; }
.tag { display:inline-block; border:1px solid #2a3a48; border-radius:4px; padding:3px 9px; font-size:12px;
  color:#bcd0dc; margin:3px; background:#0e1620; }
.tag.hot { border-color:#7a3535; color:#e08a8a; }
.tag.ok { border-color:#2f5e42; color:#7fd39a; }
.box { background:#121b24; border:1px solid #2a3a48; border-radius:5px; padding:11px 13px; text-align:center; }
.box .n { font-size:13.5px; color:#dce7ee; font-weight:600; }
.box .s { font-size:11px; color:#6b8494; margin-top:4px; }
.node { background:#16222e; border:1px solid #35506a; border-radius:5px; padding:10px 14px; text-align:center;
  font-size:13px; color:#dce7ee; }
.node.k { border-color:#e1b12c; color:#f0d98a; }
.node.g { border-color:#2f7d5e; color:#8fe0b0; }
.node.r { border-color:#8a4040; color:#f0a0a0; }
.node.b { border-color:#2f6a9c; color:#9fd0f5; }
.grid2 { display:grid; grid-template-columns:1fr 1fr; gap:12px; }
.grid3 { display:grid; grid-template-columns:repeat(3,1fr); gap:12px; }
.grid4 { display:grid; grid-template-columns:repeat(4,1fr); gap:10px; }
.flowline { display:flex; align-items:center; justify-content:center; gap:8px; margin:10px 0; flex-wrap:wrap; }
.lane { border-left:2px solid #2a3a48; padding-left:12px; }
.legend { font-size:11px; color:#5d7a8c; }
hr.sep { border:none; border-top:1px dashed #23303b; margin:14px 0; }
`;

function page(title, sub, bodyHtml, idx) {
  return `<!doctype html><html><head><meta charset="utf-8"><style>${CSS}</style></head><body>
  <div class="hd"><div class="kicker">INTERNATIONAL NEWS MAP · 图 ${idx}</div><h1>${title}</h1></div>
  <div class="sub">${sub}</div>
  ${bodyHtml}
  <div class="foot"><span>PRTS 全球情报终端 · 课程设计示意</span><span>${idx}</span></div>
  </body></html>`;
}

const figs = [];

// 图1-1 传统新闻获取途径局限性
figs.push({ name:'图1-1', html: page('传统新闻获取途径的局限性','用户需在多个新闻源之间反复切换，信息分散、时效滞后、缺乏空间维度',
`<div class="row" style="margin-top:6px">
  ${['门户新闻网站','社交媒体','电视/广播','通讯社客户端'].map(x=>`<div class="box"><div class="n">${x}</div><div class="s">独立入口</div></div>`).join('<div class="arrow">→</div>')}
</div>
<div class="varrow">▼　信息割裂 · 需人工汇总　▼</div>
<div class="grid4">
  <div class="card"><div class="t"><span class="accent-r">01</span> 来源分散</div><div class="d">热点散落于数十个站点，用户疲于来回切换，难以形成全局认知。</div></div>
  <div class="card"><div class="t"><span class="accent-r">02</span> 时效滞后</div><div class="d">依赖人工编辑与推送，突发事件往往在发生后数小时才被感知。</div></div>
  <div class="card"><div class="t"><span class="accent-r">03</span> 缺失空间</div><div class="d">列表式呈现剥离了地理上下文，无法回答"事件发生在哪里"。</div></div>
  <div class="card"><div class="t"><span class="accent-r">04</span> 缺乏聚合</div><div class="d">同一事件的多家报道彼此孤立，读者难以一窥事件全貌与演化。</div></div>
</div>
<div class="flowline" style="margin-top:20px">
  <span class="tag hot">人工汇总成本高</span><span class="tag hot">信息过载与遗漏并存</span><span class="tag hot">地缘关联不可见</span>
</div>`, '1-1') });

// 图1-2 地图可视化优势
figs.push({ name:'图1-2', html: page('地图可视化的优势','以地理空间为组织主线，一屏总览全球热点，实现由宏观到微观的自然探索',
`<div class="row" style="margin-top:6px">
  <div class="col">
    <div class="card" style="height:300px">
      <div class="t"><span class="accent-r">传统列表</span></div>
      <div class="d" style="line-height:2.4">
      01 俄罗斯与乌克兰紧张局势升级<br>
      02 欧洲多国遭遇炸弹威胁<br>
      03 加拿大就冰球事件表态<br>
      04 日本要求归还海外资产<br>
      05 亚洲股市因AI概念波动<br>
      06 中东地区局势持续发酵<br>
      <span class="accent-r">……条目平铺，无空间概念</span></div>
    </div>
  </div>
  <div class="arrow">⇒</div>
  <div class="col" style="flex:1.5">
    <div class="card" style="height:300px;position:relative;overflow:hidden">
      <div class="t"><span class="accent-c">地图可视化</span></div>
      <div style="position:absolute;inset:52px 16px 16px 16px;border:1px solid #2a3a48;border-radius:4px;background:#0d141b">
        <div style="position:absolute;left:18%;top:30%;width:70px;height:40px;border:1px solid #3a5162;border-radius:40% 50% 45% 55%"></div>
        <div style="position:absolute;left:44%;top:22%;width:56px;height:44px;border:1px solid #3a5162;border-radius:45%"></div>
        <div style="position:absolute;left:50%;top:48%;width:52px;height:58px;border:1px solid #3a5162;border-radius:50% 50% 45% 45%"></div>
        <div style="position:absolute;left:66%;top:28%;width:90px;height:52px;border:1px solid #3a5162;border-radius:40%"></div>
        <div style="position:absolute;left:76%;top:62%;width:44px;height:32px;border:1px solid #3a5162;border-radius:45%"></div>
        <div class="tag hot" style="position:absolute;left:20%;top:24%">● 热点</div>
        <div class="tag hot" style="position:absolute;left:46%;top:16%">● 热点</div>
        <div class="tag ok" style="position:absolute;left:70%;top:20%">● 缓和</div>
      </div>
    </div>
  </div>
</div>
<div class="grid3" style="margin-top:16px">
  <div class="tag ok">空间定位：事件落在哪里一目了然</div>
  <div class="tag ok">强度编码：筹码条高度与颜色映射热度</div>
  <div class="tag ok">渐进探索：全球 → 大洲 → 国家</div>
</div>`, '1-2') });

// 图1-3 用户群体分析
figs.push({ name:'图1-3', html: page('用户群体与需求分析','系统面向三类核心用户，各有侧重的功能诉求',
`<div class="grid3" style="margin-top:8px">
  <div class="card"><div class="t"><span class="accent-b">普通公众</span></div>
    <div class="d">· 快速了解今日世界大事<br>· 按国家/主题浏览新闻<br>· 收藏感兴趣条目<br>· 关注特定国家或话题</div>
    <div style="margin-top:12px"><span class="tag">地图浏览</span><span class="tag">详情阅读</span></div></div>
  <div class="card"><div class="t"><span class="accent-c">研究人员</span></div>
    <div class="d">· 追踪事件的演化脉络<br>· 分析国家间关联与趋势<br>· 回溯历史时间快照<br>· 获取结构化简报</div>
    <div style="margin-top:12px"><span class="tag">事件树</span><span class="tag">数据分析</span><span class="tag">历史回放</span></div></div>
  <div class="card"><div class="t"><span class="accent-y">运维管理员</span></div>
    <div class="d">· 监控三通道采集健康度<br>· 质检事件聚类结果<br>· 审查跨事件对齐建议<br>· 管理条目与账号</div>
    <div style="margin-top:12px"><span class="tag">管理端</span><span class="tag">质检</span></div></div>
</div>
<div class="varrow">▼</div>
<div class="box" style="max-width:560px;margin:0 auto"><div class="n">一套系统 · 三种视角 · 统一数据底座</div>
<div class="s">前端按角色呈现不同入口，后端以 RBAC 守住权限边界</div></div>`, '1-3') });

// 图1-4 系统核心功能结构
figs.push({ name:'图1-4', html: page('系统核心功能结构','七大功能模块协同，覆盖采集、处理、组织、呈现与管理全链路',
`<div class="flowline" style="margin-top:4px"><div class="node k" style="min-width:260px">InternationalNewsMap 全球新闻地图系统</div></div>
<div class="varrow">▼</div>
<div class="grid4" style="gap:10px">
  ${[
    ['新闻采集','三通道并行<br>RSS/GDELT/Google','b'],
    ['智能分类','三道漏斗<br>词面→向量→LLM','c'],
    ['事件聚类','词面+语义双通道<br>分节与跨事件对齐','g'],
    ['地图可视化','三级LOD<br>国家级聚焦','y'],
    ['简报服务','每日/每周<br>快照冻结','r'],
    ['数据分析','概览/趋势/关联<br>三视角','b'],
    ['用户服务','收藏/关注/已读<br>云同步','c'],
    ['管理与回放','管理端五页<br>历史回放','y']
  ].map(([t,d,c])=>`<div class="node ${c}" style="height:84px"><div style="font-size:13px;font-weight:600">${t}</div><div style="font-size:10.5px;color:#839aa9;margin-top:6px;line-height:1.5">${d}</div></div>`).join('')}
</div>
<div class="varrow">▼</div>
<div class="flowline"><span class="tag">React 19 前端</span><span class="arrow">⇄</span><span class="tag">Spring Boot 后端</span><span class="arrow">⇄</span><span class="tag">MySQL 8 存储</span></div>`, '1-4') });

// 图2-1 系统总体架构
figs.push({ name:'图2-1', html: page('系统总体架构','四层架构：展示层—服务层—数据层—采集层，前后端分离、分层解耦',
`<div style="margin-top:4px">
  <div class="node b" style="margin-bottom:6px"><b>展示层</b>　世界地图(ECharts) · 新闻面板 · 简报 · 数据分析 · 管理端　<span class="accent-b">[ React 19 + TS + Vite + zustand ]</span></div>
  <div class="varrow">▼ HTTP / SSE</div>
  <div class="node k" style="margin-bottom:6px"><b>服务层</b>　NewsController · EventController · BriefingController · AuthController · AdminController（共18个）　<span class="accent-y">[ Spring Boot 3.4.5 ]</span></div>
  <div class="varrow">▼</div>
  <div class="node g" style="margin-bottom:6px"><b>领域层</b>　采集调度 · 分类漏斗 · 聚类服务 · 向量服务 · LLM兜底 · 简报生成 · RBAC</div>
  <div class="varrow">▼ JPA</div>
  <div class="node"><b>数据层</b>　news · country · news_event · user · bookmark · follow · briefing · fetch_round　<span class="accent-c">[ MySQL 8 / InnoDB ]</span></div>
  <div class="varrow">▲ 入库</div>
  <div class="node r"><b>采集层</b>　媒体源直连RSS · GDELT(FIPS 10-4) · Google News按国检索　<span class="accent-r">[ 8秒节流 / 429递增熔断 ]</span></div>
</div>`, '2-1') });

// 图2-2 E-R图
figs.push({ name:'图2-2', html: page('数据库 E-R 模型','九张数据表构成的核心实体关系（省略属性列，仅示实体与联系）',
`<div style="margin-top:2px;display:flex;align-items:center;justify-content:center;gap:0">
  <div style="text-align:center"><div class="node k">COUNTRY 国家</div><div class="legend" style="margin-top:4px">code · name · continent</div></div>
  <div class="arrow">1—N</div>
  <div style="text-align:center"><div class="node b">NEWS 新闻</div><div class="legend" style="margin-top:4px">title(UQ) · tag · embedding</div></div>
  <div class="arrow">N—1</div>
  <div style="text-align:center"><div class="node g">NEWS_EVENT 事件</div><div class="legend" style="margin-top:4px">title · center · member_count</div></div>
</div>
<hr class="sep">
<div class="grid3" style="gap:12px">
  <div>
    <div class="node k">USER 用户</div><div class="varrow">1—N</div>
    <div class="node">USER_BOOKMARK 收藏</div><div class="varrow">N—1</div>
    <div class="node b" style="font-size:11px">→ NEWS</div>
  </div>
  <div>
    <div class="node k">USER 用户</div><div class="varrow">1—N</div>
    <div class="node">USER_FOLLOW 关注</div><div class="legend" style="margin-top:4px">COUNTRY / TAG / KEYWORD</div>
  </div>
  <div>
    <div class="node r">BRIEFING 简报</div><div class="varrow">1—N</div>
    <div class="node">DAILY / WEEKLY</div><div class="legend" style="margin-top:4px">按日期+国家快照冻结</div>
  </div>
</div>
<hr class="sep">
<div class="flowline"><div class="node r">FETCH_ROUND 采集轮次</div><span class="legend">· 独立记录每轮各通道新增与成败计数，供给管理端监控</span></div>`, '2-2') });

// 图2-3 登录功能时序图
figs.push({ name:'图2-3', html: page('登录功能时序图','用户、前端、认证接口与数据库之间的消息交互顺序',
`<div style="margin-top:4px;display:grid;grid-template-columns:1fr 1fr 1fr 1fr;gap:10px;text-align:center">
  <div class="node k">用户</div><div class="node b">前端</div><div class="node g">AuthController</div><div class="node c" style="border-color:#35506a">MySQL / Security</div>
</div>
<div style="margin-top:14px;font-size:12.5px;line-height:2.5;color:#aebfca">
  <div>① 用户　<span class="accent-y">输入用户名/口令/验证码</span>　→　前端</div>
  <div>② 前端　<span class="accent-b">POST /api/auth/login</span>　→　认证接口</div>
  <div>③ 认证接口　<span class="accent-g">BCrypt 校验口令散列</span>　→　数据库</div>
  <div>④ 数据库　<span class="accent-c">返回用户记录与角色</span>　→　认证接口</div>
  <div>⑤ 认证接口　<span class="accent-y">签发会话令牌(ROLE_USER/ADMIN)</span>　→　前端</div>
  <div>⑥ 前端　<span class="accent-r">令牌写入请求头，跳转主界面</span>　→　用户</div>
</div>
<div class="flowline" style="margin-top:16px"><span class="tag ok">失败路径：验证码错误 / 口令不符 → 拒绝并提示</span><span class="tag">口令仅存 BCrypt 散列，不可逆</span></div>`, '2-3') });

// 图2-4 可视化功能时序图
figs.push({ name:'图2-4', html: page('可视化功能时序图','地图渲染与新闻数据加载的交互流程',
`<div style="margin-top:4px;display:grid;grid-template-columns:1fr 1fr 1fr 1fr;gap:10px;text-align:center">
  <div class="node k">用户</div><div class="node b">WorldMap 组件</div><div class="node g">NewsController</div><div class="node" style="border-color:#35506a">MySQL</div>
</div>
<div style="margin-top:14px;font-size:12.5px;line-height:2.5;color:#aebfca">
  <div>① 用户　<span class="accent-y">打开首页</span>　→　前端</div>
  <div>② 前端　<span class="accent-b">GET /api/news（按国家分组）</span>　→　后端</div>
  <div>③ 后端　<span class="accent-g">查询 is_active 条目并按 country_id 聚合</span>　→　数据库</div>
  <div>④ 前端　<span class="accent-c">计算各国条目数与最高严重度，渲染筹码条</span></div>
  <div>⑤ 用户　<span class="accent-y">滚轮缩放 / WASD</span>　→　触发 roam 事件</div>
  <div>⑥ 前端　<span class="accent-b">按 zoomLevel 切换三级 LOD</span>（全球→大洲→国家）</div>
  <div>⑦ 用户　<span class="accent-r">点击国家/条目</span>　→　聚焦或弹出详情档案卡</div>
</div>`, '2-4') });

// 图4-1 用户认证流程
figs.push({ name:'图4-1', html: page('用户认证模块流程','注册与登录的处理流程，含 BCrypt 散列与角色签发',
`<div class="flowline" style="margin-top:6px">
  <div class="node k">开始</div><div class="arrow">→</div>
  <div class="node b">输入账号/口令</div><div class="arrow">→</div>
  <div class="node">验证码校验</div><div class="arrow">→</div>
  <div class="node g">查库比对 BCrypt</div>
</div>
<div class="varrow">▼</div>
<div class="row" style="gap:20px">
  <div class="col"><div class="node r" style="border-color:#8a4040">校验失败</div>
    <div class="varrow">▼</div><div class="card"><div class="d">拒绝登录<br>返回错误提示<br>失败计数+1</div></div></div>
  <div class="col"><div class="node ok" style="border-color:#2f7d5e;color:#8fe0b0">校验通过</div>
    <div class="varrow">▼</div><div class="card"><div class="d">按 role 字段签发令牌<br>ROLE_USER / ROLE_ADMIN<br>写入会话</div></div></div>
</div>
<div class="varrow">▼</div>
<div class="flowline"><div class="node k">访问受保护资源</div><span class="arrow">⇄</span><span class="tag">管理接口 /api/admin/** 需 ADMIN</span><span class="tag hot">越权 → 403</span></div>
<div class="legend" style="margin-top:14px;text-align:center">口令以 BCrypt 自适应散列存储，含随机盐，同一口令每次加密结果不同，无法反推明文</div>`, '4-1') });

// 图4-2 新闻采集与处理
figs.push({ name:'图4-2', html: page('新闻采集与处理流程','三通道并行拉取，经清洗、归属、去重、分类后入库并触发聚类',
`<div class="grid3" style="margin-top:4px">
  <div class="node b">媒体源直连 RSS</div><div class="node g">GDELT（FIPS 10-4）</div><div class="node y" style="border-color:#7a6a2c;color:#e8d78a">Google News 按国检索</div>
</div>
<div class="varrow">▼ 8秒节流 · 429递增熔断(30min→2h→6h) · 游标轮转 ▼</div>
<div class="flowline">
  <div class="node">文本清洗</div><div class="arrow">→</div>
  <div class="node">国家归属推断</div><div class="arrow">→</div>
  <div class="node">标题唯一去重</div><div class="arrow">→</div>
  <div class="node c" style="border-color:#35506a">三道漏斗分类</div>
</div>
<div class="varrow">▼</div>
<div class="flowline">
  <span class="tag">词面关键词(正则)</span><span class="arrow">→</span>
  <span class="tag">kNN 向量投票</span><span class="arrow">→</span>
  <span class="tag hot">LLM 兜底</span>
</div>
<div class="varrow">▼</div>
<div class="flowline">
  <div class="node g">写入 news 表</div><div class="arrow">→</div>
  <div class="node k">触发事件聚类</div><div class="arrow">→</div>
  <div class="node r">SSE 推送前端</div>
</div>`, '4-2') });

// 图4-3 事件聚类与语义组织
figs.push({ name:'图4-3', html: page('事件聚类与语义组织流程','词面重叠与语义向量双通道融合，经分节与跨事件对齐生成事件树',
`<div class="flowline" style="margin-top:4px"><div class="node k">新报道条目</div></div>
<div class="varrow">▼ 提取标题词面 + MiniLM 384维向量 ▼</div>
<div class="row" style="gap:16px">
  <div class="col"><div class="node b">词面通道</div>
    <div class="card" style="margin-top:8px"><div class="d">加权 overlap<br><span class="accent-c">overlap=Σw(t∈A∩B)/min(Σw(A),Σw(B))</span><br>下限阈值 0.30</div></div></div>
  <div class="col"><div class="node g">向量通道</div>
    <div class="card" style="margin-top:8px"><div class="d">余弦相似度<br><span class="accent-c">cos=(v·c)/(|v||c|)</span><br>强直并 0.82 / 中等 0.72</div></div></div>
</div>
<div class="varrow">▼ 双通道融合判定 ▼</div>
<div class="flowline">
  <div class="node ok" style="border-color:#2f7d5e;color:#8fe0b0">并入既有事件</div>
  <div class="arrow">/</div>
  <div class="node r">新建事件</div>
</div>
<div class="varrow">▼</div>
<div class="flowline">
  <div class="node y" style="border-color:#7a6a2c;color:#e8d78a">主题分节(0.50)</div><div class="arrow">→</div>
  <div class="node b">跨事件对齐(0.78)</div><div class="arrow">→</div>
  <div class="node k">事件树 + 时间线</div>
</div>
<div class="legend" style="margin-top:12px;text-align:center">锚点由硬门降级为排序加分(+0.02)；模糊带 0.75~0.78 交 LLM 裁决</div>`, '4-3') });

// 图4-4 世界地图可视化
figs.push({ name:'图4-4', html: page('世界地图可视化流程','GeoJSON 装配、LOD 切换、国家聚焦与情报框刷新的完整链路',
`<div class="flowline" style="margin-top:4px">
  <div class="node b">加载 GeoJSON</div><div class="arrow">→</div>
  <div class="node">装配大洲/国家多边形</div><div class="arrow">→</div>
  <div class="node g">绑定新闻数据</div>
</div>
<div class="varrow">▼ roam 事件读取 zoomLevel ▼</div>
<div class="grid3" style="gap:12px">
  <div class="node k"><b>WORLD</b><div class="legend" style="margin-top:6px">大洲标签 + 洲级汇总</div></div>
  <div class="node b"><b>CONTINENT</b><div class="legend" style="margin-top:6px">国家名 + 新闻筹码条</div></div>
  <div class="node g"><b>COUNTRY</b><div class="legend" style="margin-top:6px">国家级新闻标名</div></div>
</div>
<div class="varrow">▼</div>
<div class="row" style="gap:16px">
  <div class="col"><div class="card"><div class="t"><span class="accent-y">国家聚焦</span></div>
    <div class="d">按国土面积自适应缩放<br>小国 zoom≈5.6 / 大国≈3.6<br>重复聚焦序号 seq 递增</div></div></div>
  <div class="col"><div class="card"><div class="t"><span class="accent-c">情报框</span></div>
    <div class="d">悬停刷新该国概览<br>条目数/最高严重度/代表标题<br>点击条目弹出详情卡</div></div></div>
</div>
<div class="legend" style="margin-top:12px;text-align:center">筹码条高度编码报道数量、颜色编码最高严重度；概览→比较→聚焦渐进探索</div>`, '4-4') });

// 写文件
const browser = await chromium.launch({ channel:'msedge', headless:true });
for (const f of figs) {
  const p = await browser.newPage({ viewport:{ width:1000, height:620 }, deviceScaleFactor:2 });
  await p.setContent(f.html);
  await p.waitForTimeout(120);
  await p.screenshot({ path: path.join(OUT, f.name.replace('-','_') + '.png') });
  await p.close();
  console.log('generated', f.name);
}
await browser.close();
console.log('ALL DONE', figs.length);
