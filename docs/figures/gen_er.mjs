// 生成图 2-2 的三张 E-R 分图（素色线框版式：白底、1px 细线、直角、宋体）
import path from 'node:path';
import puppeteer from 'puppeteer';

const dir = path.dirname(new URL(import.meta.url).pathname.replace(/^\/([A-Z]:)/, '$1'));

const FONT = '"SimSun","宋体",serif';
const LINE = '#333333';
const HEAD = 34;
const ROW = 27;

function makeBox(x, y, w, title, fields) {
  const h = HEAD + fields.length * ROW;
  const rows = fields
    .map((f, i) => {
      const [type, name, key] = f;
      return `<div class="row" style="top:${i * ROW}px">
        <span class="t">${type}</span><span class="n">${name}</span>${key ? `<span class="k">${key}</span>` : ''}</div>`;
    })
    .join('');
  const html = `<div class="ent" style="left:${x}px;top:${y}px;width:${w}px;height:${h}px">
      <div class="hd" style="height:${HEAD}px;line-height:${HEAD}px">${title}</div>
      <div class="rows" style="top:${HEAD}px">${rows}</div>
    </div>`;
  return { html, x, y, w, h, right: x + w, bottom: y + h, cx: x + w / 2, cy: y + h / 2 };
}

function poly(points, labels = []) {
  const d = points.map((p, i) => `${i === 0 ? 'M' : 'L'}${p[0]},${p[1]}`).join(' ');
  return `<path d="${d}" fill="none" stroke="${LINE}" stroke-width="1.2"/>` +
    labels.map((l) => `<text x="${l.x}" y="${l.y}" class="lab">${l.text}</text>`).join('');
}

const parts = [];

// ---------- (a) 新闻域 ----------
{
  const C = makeBox(430, 40, 320, 'COUNTRY', [
    ['bigint', 'id', 'PK'],
    ['varchar(50)', 'code', 'UK'],
    ['varchar(100)', 'name_cn', ''],
    ['varchar(100)', 'name_en', ''],
    ['double', 'center_lng', ''],
    ['double', 'center_lat', ''],
    ['int', 'sort_order', ''],
  ]);
  const E = makeBox(60, 380, 340, 'NEWS_EVENT', [
    ['bigint', 'id', 'PK'],
    ['bigint', 'country_id', 'FK'],
    ['varchar(500)', 'title', ''],
    ['varchar(500)', 'latest_title', ''],
    ['varchar(20)', 'tag', ''],
    ['varchar(10)', 'severity', ''],
    ['varchar(1000)', 'keywords', ''],
    ['blob', 'embedding', ''],
    ['int', 'news_count', ''],
    ['datetime', 'first_seen', ''],
    ['datetime', 'last_seen', ''],
  ]);
  const N = makeBox(780, 380, 340, 'NEWS_ITEM', [
    ['bigint', 'id', 'PK'],
    ['bigint', 'country_id', 'FK'],
    ['varchar(500)', 'title', ''],
    ['varchar(1000)', 'summary', ''],
    ['varchar(100)', 'time_desc', ''],
    ['varchar(20)', 'tag', ''],
    ['varchar(10)', 'severity', ''],
    ['varchar(1000)', 'source_url', ''],
    ['blob', 'embedding', ''],
    ['bigint', 'event_id', 'FK'],
    ['tinyint', 'is_active', ''],
    ['datetime', 'published_at', ''],
  ]);
  parts.push({
    out: '图2_2a_new.png', w: 1180, h: Math.max(C.bottom, E.bottom, N.bottom) + 36,
    boxes: [C, E, N],
    lines: [
      poly([[C.x + 120, C.bottom], [C.x + 120, C.bottom + 60], [E.cx, C.bottom + 60], [E.cx, E.y]], [
        { x: C.x + 126, y: C.bottom + 18, text: '1' },
        { x: E.cx + 8, y: E.y - 8, text: 'N' },
      ]),
      poly([[C.right - 120, C.bottom], [C.right - 120, C.bottom + 100], [N.cx, C.bottom + 100], [N.cx, N.y]], [
        { x: C.right - 114, y: C.bottom + 18, text: '1' },
        { x: N.cx + 8, y: N.y - 8, text: 'N' },
      ]),
      poly([[E.right, E.cy], [N.x, E.cy]], [
        { x: E.right + 6, y: E.cy - 6, text: '1' },
        { x: N.x - 16, y: E.cy - 6, text: 'N' },
      ]),
    ],
  });
}

// ---------- (b) 用户域 ----------
{
  const U = makeBox(420, 40, 340, 'ADMIN_USER', [
    ['bigint', 'id', 'PK'],
    ['varchar(50)', 'username', 'UK'],
    ['varchar(200)', 'password', ''],
    ['varchar(20)', 'role', ''],
    ['varchar(100)', 'email', 'UK'],
    ['varchar(20)', 'phone', 'UK'],
  ]);
  const B = makeBox(80, 360, 340, 'USER_BOOKMARK', [
    ['bigint', 'id', 'PK'],
    ['varchar(50)', 'username', ''],
    ['bigint', 'news_id', ''],
    ['datetime', 'created_at', ''],
  ]);
  const F = makeBox(760, 360, 340, 'USER_FOLLOW', [
    ['bigint', 'id', 'PK'],
    ['varchar(50)', 'username', ''],
    ['varchar(20)', 'follow_type', ''],
    ['varchar(100)', 'target_value', ''],
    ['datetime', 'created_at', ''],
    ['datetime', 'last_seen_at', ''],
  ]);
  parts.push({
    out: '图2_2b_new.png', w: 1180, h: Math.max(U.bottom, B.bottom, F.bottom) + 56,
    boxes: [U, B, F],
    lines: [
      poly([[U.x + 110, U.bottom], [U.x + 110, 300], [B.cx, 300], [B.cx, B.y]], [
        { x: U.x + 116, y: U.bottom + 18, text: '1' },
        { x: B.cx + 8, y: B.y - 8, text: 'N' },
      ]),
      poly([[U.right - 110, U.bottom], [U.right - 110, 300], [F.cx, 300], [F.cx, F.y]], [
        { x: U.right - 104, y: U.bottom + 18, text: '1' },
        { x: F.cx + 8, y: F.y - 8, text: 'N' },
      ]),
    ],
  });
}

// ---------- (c) 聚合与运维 ----------
{
  const D = makeBox(40, 80, 340, 'DAILY_BRIEFING', [
    ['bigint', 'id', 'PK'],
    ['date', 'brief_date', 'UK'],
    ['longtext', 'payload', ''],
    ['datetime', 'generated_at', ''],
    ['int', 'news_count', ''],
    ['int', 'event_count', ''],
  ]);
  const W = makeBox(420, 80, 340, 'WEEKLY_BRIEFING', [
    ['bigint', 'id', 'PK'],
    ['date', 'week_start', 'UK'],
    ['longtext', 'payload', ''],
    ['datetime', 'generated_at', ''],
  ]);
  const R = makeBox(800, 80, 340, 'FETCH_ROUND', [
    ['bigint', 'id', 'PK'],
    ['datetime', 'started_at', ''],
    ['int', 'duration_ms', ''],
    ['int', 'total_new', ''],
    ['int', 'country_ok', ''],
    ['int', 'country_failed', ''],
    ['tinyint', 'gdelt_blocked', ''],
    ['tinyint', 'proxy_cooldown', ''],
  ]);
  parts.push({
    out: '图2_2c_new.png', w: 1180, h: Math.max(D.bottom, W.bottom, R.bottom) + 96,
    boxes: [D, W, R],
    lines: [],
    note: '三张表之间没有外键关联：两张简报表由定时任务按周期写入，采集轮表由每轮采集结束时追加。',
  });
}

const browser = await puppeteer.launch({
  headless: 'new',
  executablePath: 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
  args: ['--no-sandbox'],
});

try {
  for (const p of parts) {
    const html = `<!doctype html><html><head><meta charset="utf-8"><style>
      *{margin:0;padding:0;box-sizing:border-box}
      body{width:${p.w}px;height:${p.h}px;background:#fff;font-family:${FONT};color:#111;position:relative}
      .ent{position:absolute;border:1.2px solid ${LINE};background:#fff}
      .hd{text-align:center;font-weight:700;font-size:16px;border-bottom:1.2px solid ${LINE};letter-spacing:.5px}
      .rows{position:absolute;left:0;right:0}
      .row{position:absolute;left:0;right:0;height:${ROW}px;line-height:${ROW}px;font-size:14px;
           border-bottom:1px solid #e4e4e4}
      .row .t{position:absolute;left:10px;color:#444}
      .row .n{position:absolute;left:128px;color:#111}
      .row .k{position:absolute;right:10px;color:#111;font-weight:700}
      .lab{font-size:13px;fill:#111;font-family:${FONT}}
      .note{position:absolute;left:40px;top:${p.h - 52}px;font-size:13.5px;color:#333}
    </style></head><body>
      ${p.boxes.map((b) => b.html).join('\n')}
      <svg width="${p.w}" height="${p.h}" style="position:absolute;left:0;top:0">${p.lines.join('\n')}</svg>
      ${p.note ? `<div class="note">${p.note}</div>` : ''}
    </body></html>`;
    const page = await browser.newPage();
    await page.setViewport({ width: p.w, height: p.h, deviceScaleFactor: 3 });
    await page.setContent(html, { waitUntil: 'networkidle0' });
    await page.screenshot({ path: path.join(dir, p.out) });
    await page.close();
    console.log('ok', p.out, p.w, p.h);
  }
} finally {
  await browser.close();
}

