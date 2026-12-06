/* 今日改动功能诊断：WASD 平移 / 大洲情报框+大洲新闻 / 设置快捷键分区 / 随笔全流程 / 中文侧栏 */
import { chromium } from 'playwright-core';
import fs from 'node:fs';

const BASE = 'http://localhost:5173/InternationalNewsMap/';
const results = [];
const log = (name, ok, extra = '') => {
  results.push(`${ok ? 'PASS' : 'FAIL'}  ${name}${extra ? '  (' + extra + ')' : ''}`);
  console.log(results[results.length - 1]);
};

async function main() {
  const browser = await chromium.launch({ channel: 'msedge', headless: true });
  const page = await browser.newPage({ viewport: { width: 1600, height: 900 } });
  const errors = [];
  page.on('pageerror', (e) => errors.push('pageerror: ' + e.message));
  page.on('console', (m) => {
    if (m.type() === 'error') errors.push('console: ' + m.text());
    if (m.text().includes('[WorldMap][debug]')) console.log('  [debug-console]', m.text());
  });
  page.on('response', (r) => { if (r.status() >= 400) errors.push(`http ${r.status()} ${r.url()}`); });

  await page.goto(BASE, { waitUntil: 'domcontentloaded', timeout: 30000 });
  await page.waitForSelector('canvas', { timeout: 15000 });
  await page.waitForTimeout(1200);

  // ---- 1. 中文侧栏副标签（i18n 生效：分类条目副文本应为中文，不是 TECH 等） ----
  const sideSub = await page.evaluate(() => {
    const els = Array.from(document.querySelectorAll('span,div'));
    const t = els.find((e) => e.textContent === '科技' && e.offsetParent);
    const techEn = els.find((e) => e.textContent === 'TECH' && e.offsetParent);
    return { hasZh: !!t, hasEn: !!techEn };
  });
  log('中文侧栏副标签（科技/无TECH残留）', sideSub.hasZh && !sideSub.hasEn);

  // ---- 2. WASD 平移：按住 W 1 秒，地图区域截图应变化 ----
  const canvas = await page.$('canvas');
  const box = await canvas.boundingBox();
  const cx = box.x + box.width / 2, cy = box.y + box.height / 2;
  await page.mouse.move(cx, cy);
  await page.waitForTimeout(300);
  const shot1 = await canvas.screenshot();
  await page.keyboard.down('KeyW');
  await page.waitForTimeout(1000);
  await page.keyboard.up('KeyW');
  await page.waitForTimeout(500);
  const shot2 = await canvas.screenshot();
  const moved = !shot1.equals(shot2);
  fs.writeFileSync('diag-wasd-a.png', shot1);
  fs.writeFileSync('diag-wasd-b.png', shot2);
  log('WASD 平移地图（W 1s 画面变化）', moved);

  // ---- 3. WORLD 层级悬浮 → 大洲情报框（popup 出现且含大洲信息） ----
  // WASD 测试移动了视角：先 RESET 复位，保证中心点落在陆地上
  const resetBtn = await page.$('button[title="复位到全球视角"]');
  if (resetBtn) { await resetBtn.click(); await page.waitForTimeout(800); }
  await page.mouse.move(cx - 200, cy - 120); // 移出再移回，刷新 hover 状态
  await page.waitForTimeout(200);
  await page.mouse.move(cx, cy);
  await page.waitForTimeout(500);
  const popupInfo = await page.evaluate(() => {
    const p = Array.from(document.querySelectorAll('div')).find(
      (d) => /popup/.test(String(d.className)) && /visible/.test(String(d.className)) && d.offsetParent
    );
    return p ? p.textContent.slice(0, 80) : null;
  });
  log('WORLD 悬浮大洲情报框', !!popupInfo, popupInfo || '未出现');

  // ---- 4. WORLD 层级点击 → 大洲新闻面板（标题为大洲名） ----
  if (popupInfo) {
    // 从 popup 提取大洲中文名（格式 "AFRICA非洲..."）
    const contZh = popupInfo.match(/^[A-Z ]+([\u4e00-\u9fa5]+)/)?.[1] || '';
    const before = await page.evaluate(() =>
      !!Array.from(document.querySelectorAll('div')).find((d) => /title/.test(String(d.className)) && d.offsetParent && d.textContent.trim() === '新闻')
    );
    // 点击可能被 zrender 吞掉：重试最多 3 次，直到面板真正打开（title left < 视口宽）
    for (let i = 0; i < 3; i++) {
      await page.mouse.click(cx, cy);
      await page.waitForTimeout(900);
      const opened = await page.evaluate(() => {
        const t = Array.from(document.querySelectorAll('div')).find((d) => /title/.test(String(d.className)) && d.offsetParent && d.textContent.trim() === '新闻');
        return t ? Math.round(t.getBoundingClientRect().left) : 9999;
      });
      console.log('  [debug] click#' + i + ' panelLeft=', opened);
      if (opened < 1600) break;
      await page.mouse.move(cx - 150, cy - 100);
      await page.waitForTimeout(200);
      await page.mouse.move(cx, cy);
      await page.waitForTimeout(400);
    }
    const afterLog = await page.evaluate(() =>
      Array.from(document.querySelectorAll('div'))
        .filter((d) => /title/.test(String(d.className)) && d.offsetParent && d.textContent.trim().length <= 16)
        .map((d) => d.textContent.trim() + '@' + Math.round(d.getBoundingClientRect().left))
    );
    console.log('  [debug] 点击前面板已开:', before, '点击后 titles:', JSON.stringify(afterLog));
    const panelTitle = await page.evaluate((name) => {
      const els = Array.from(document.querySelectorAll('div'));
      const t = els.find((d) => {
        if (!d.className || !d.offsetParent) return false;
        const r = d.getBoundingClientRect();
        return /title/.test(String(d.className)) && r.left > window.innerWidth * 0.55 && d.textContent.trim() === name;
      });
      return t ? t.textContent.trim() : null;
    }, contZh);
    if (panelTitle !== contZh) {
      const allTitles = await page.evaluate(() =>
        Array.from(document.querySelectorAll('div'))
          .filter((d) => /title/.test(String(d.className)) && d.offsetParent && d.textContent.trim().length <= 16)
          .map((d) => d.textContent.trim() + '@' + Math.round(d.getBoundingClientRect().left))
      );
      console.log('  [debug] 全部 title:', JSON.stringify(allTitles));
    }
    log('点击打开大洲新闻面板', panelTitle === contZh, `期望=${contZh} 实际=${panelTitle}`);
    // 关闭面板
    await page.keyboard.press('Escape');
    await page.waitForTimeout(400);
  } else {
    log('点击打开大洲新闻面板', false, '依赖情报框未通过');
  }

  // ---- 5. 设置面板：快捷键分区 + 切换 arrows 持久化 ----
  await page.click('button[title="偏好设置"]', { timeout: 5000 });
  await page.waitForTimeout(500);
  const shortcutsSection = await page.evaluate(() => {
    const els = Array.from(document.querySelectorAll('div'));
    return els.some((d) => /快捷键/.test(d.textContent) && /地图移动|地图缩放/.test(d.textContent) && d.className);
  });
  log('设置面板快捷键分区渲染', shortcutsSection);

  // 切到方向键 → localStorage 应持久化
  const arrowsBtn = await page.$('button:has-text("方向键")');
  if (arrowsBtn) { await arrowsBtn.click(); await page.waitForTimeout(300); }
  const persisted = await page.evaluate(() => {
    try { return JSON.parse(localStorage.getItem('newsmap_shortcuts') || '{}').panKeys; } catch { return null; }
  });
  log('切换方向键并持久化', persisted === 'arrows', `panKeys=${persisted}`);

  // ---- 6. 方向键平移生效 ----
  await page.keyboard.press('Escape');
  await page.waitForTimeout(500);
  const shot3 = await canvas.screenshot();
  await page.keyboard.down('ArrowUp');
  await page.waitForTimeout(800);
  await page.keyboard.up('ArrowUp');
  await page.waitForTimeout(500);
  const shot4 = await canvas.screenshot();
  log('方向键平移生效（切换后）', !shot3.equals(shot4));

  // 切回 WASD
  await page.click('button[title="偏好设置"]');
  await page.waitForTimeout(400);
  const wasdBtn = await page.$('text=WASD 键');
  if (wasdBtn) { await wasdBtn.click(); await page.waitForTimeout(300); }
  const back = await page.evaluate(() => {
    try { return JSON.parse(localStorage.getItem('newsmap_shortcuts') || '{}').panKeys; } catch { return null; }
  });
  log('切回 WASD 持久化', back === 'wasd', `panKeys=${back}`);
  await page.keyboard.press('Escape');
  await page.waitForTimeout(400);

  // ---- 7. 随笔全流程：打开面板 → 新建 → 编辑 → Ctrl+S 保存 → 列表出现 ----
  // 展开终端功能分组
  await page.click('text=终端功能');
  await page.waitForTimeout(500);
  await page.click('text=随笔');
  await page.waitForTimeout(700);
  // 随笔面板现为 ovl 覆面布局（全局类 .ovl.ovl-open），按新骨架检查
  const notesOpen = await page.evaluate(() => {
    const ovl = document.querySelector('.ovl.ovl-open');
    return !!ovl && /新建文档/.test(ovl.textContent ?? '');
  });
  log('随笔面板打开', notesOpen);

  if (notesOpen) {
    // 清空旧数据保证可重复运行
    await page.evaluate(() => localStorage.removeItem('newsmap_notes.v1'));
    await page.click('text=新建文档');
    await page.waitForTimeout(600);
    const editorOpen = await page.evaluate(() => !!document.querySelector('textarea'));
    log('写作弹窗打开', editorOpen);
    if (editorOpen) {
      await page.fill('input[class*="titleInput"]', '诊断测试文档');
      await page.fill('textarea', '这是一篇诊断测试随笔内容。');
      await page.keyboard.press('Control+s');
      await page.waitForTimeout(600);
      const saved = await page.evaluate(() => {
        try {
          const arr = JSON.parse(localStorage.getItem('newsmap_notes.v1') || '[]');
          return { n: arr.length, title: arr[0]?.title };
        } catch { return { n: 0, title: null }; }
      });
      log('Ctrl+S 保存到 localStorage', saved.n === 1 && saved.title === '诊断测试文档', JSON.stringify(saved));
      const inList = await page.evaluate(() =>
        Array.from(document.querySelectorAll('div')).some((d) => d.textContent.includes('诊断测试文档') && d.offsetParent)
      );
      log('文档出现在列表', inList);
    }
    await page.keyboard.press('Escape');
    await page.waitForTimeout(300);
    await page.keyboard.press('Escape');
    await page.waitForTimeout(400);

    // ---- 8. 设置面板随笔存储分区（文档数/清理按钮） ----
    await page.click('button[title="偏好设置"]');
    await page.waitForTimeout(500);
    const storageSection = await page.evaluate(() => {
      const els = Array.from(document.querySelectorAll('div,button'));
      return {
        shown: els.some((d) => d.className && /section/.test(String(d.className)) && /随笔存储/.test(d.textContent)),
        clean: els.some((d) => d.tagName === 'BUTTON' && /清理/.test(d.textContent)),
      };
    });
    if (!(storageSection.shown && storageSection.clean)) {
      const dbg = await page.evaluate(() =>
        Array.from(document.querySelectorAll('div,button'))
          .filter((d) => /随笔|清理/.test(d.textContent) && d.offsetParent)
          .slice(0, 8)
          .map((d) => d.tagName + '/' + String(d.className).slice(0, 24) + '/' + d.textContent.trim().slice(0, 30))
      );
      console.log('  [debug] 设置面板随笔区:', JSON.stringify(dbg));
    }
    log('设置-随笔存储分区（含清理）', storageSection.shown && storageSection.clean);
    await page.keyboard.press('Escape');
  } else {
    log('写作弹窗打开', false, '依赖面板未通过');
    log('Ctrl+S 保存到 localStorage', false, '依赖面板未通过');
    log('文档出现在列表', false, '依赖面板未通过');
    log('设置-随笔存储分区（含清理）', false, '依赖面板未通过');
  }

  // ---- 9. 英文模式抽查（反向残留：不应出现硬编码中文） ----
  await page.evaluate(() => localStorage.setItem('newsmap_lang', 'en'));
  await page.reload({ waitUntil: 'domcontentloaded' });
  await page.waitForSelector('canvas', { timeout: 20000 });
  await page.waitForTimeout(2500);
  const enSide = await page.evaluate(() => {
    const els = Array.from(document.querySelectorAll('span,div'));
    const vis = (e) => { const r = e.getBoundingClientRect(); return e.offsetParent && r.left >= 0 && r.left < window.innerWidth && r.top >= 0 && r.top < window.innerHeight && r.width > 0; };
    return { hasTech: els.some((e) => e.textContent === 'TECH' && vis(e)), hasZhTech: els.some((e) => e.textContent === '科技' && vis(e)) };
  });
  if (!(enSide.hasTech && !enSide.hasZhTech)) {
    const zhEls = await page.evaluate(() =>
      Array.from(document.querySelectorAll('span,div'))
        .filter((e) => e.textContent.trim() === '科技' && e.offsetParent)
        .slice(0, 5)
        .map((e) => e.tagName + '/' + String(e.className).slice(0, 40) + '/' + Math.round(e.getBoundingClientRect().left) + 'x' + Math.round(e.getBoundingClientRect().top))
    );
    console.log('  [debug] zh科技元素:', JSON.stringify(zhEls));
  }
  log('英文模式侧栏副标签（TECH/无科技）', enSide.hasTech && !enSide.hasZhTech);
  // 打开新闻面板：未读按钮 Unread、空列表 No matching news
  await page.click('text=Technology');
  await page.waitForTimeout(600);
  await page.keyboard.press('Escape');
  await page.waitForTimeout(300);
  const enPanel = await page.evaluate(() => {
    const els = Array.from(document.querySelectorAll('button,div'));
    return {
      unread: els.some((e) => e.tagName === 'BUTTON' && e.textContent.trim() === 'Unread' && e.offsetParent),
      zhUnread: els.some((e) => e.tagName === 'BUTTON' && e.textContent.trim() === '未读' && e.offsetParent),
    };
  });
  log('英文模式未读按钮（Unread/无未读）', enPanel.unread && !enPanel.zhUnread);

  // 恢复中文
  await page.evaluate(() => localStorage.removeItem('newsmap_lang'));

  console.log('\nJS errors:', errors.length ? errors.join('\n') : 'none');
  await browser.close();
  const fails = results.filter((r) => r.startsWith('FAIL'));
  console.log(`\n${results.length - fails.length}/${results.length} 项通过`);
  process.exit(fails.length || errors.length ? 1 : 0);
}

main().catch((e) => { console.error(e); process.exit(1); });
