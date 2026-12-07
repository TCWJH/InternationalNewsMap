import fs from 'node:fs';
import path from 'node:path';
import puppeteer from 'puppeteer';

const dir = path.dirname(new URL(import.meta.url).pathname.replace(/^\/([A-Z]:)/, '$1'));
const src = process.argv[2];
const out = process.argv[3];
const code = fs.readFileSync(src, 'utf8');
const mermaidJs = fs.readFileSync(path.join(dir, 'node_modules/mermaid/dist/mermaid.min.js'), 'utf8');

const browser = await puppeteer.launch({
  headless: 'new',
  executablePath: 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
  args: ['--no-sandbox'],
});
const page = await browser.newPage();
await page.setViewport({ width: 1800, height: 1400, deviceScaleFactor: 2 });
const esc = code.replace(/&/g, '&amp;').replace(/</g, '&lt;');
await page.setContent(`<html><head><meta charset="utf-8"><style>
body{margin:0;background:#fff;}
#box{display:inline-block;padding:30px;background:#fff;font-family:"Microsoft YaHei","Segoe UI",sans-serif;}
</style></head><body><div id="box"><pre class="mermaid">${esc}</pre></div></body></html>`);
await page.addScriptTag({ content: mermaidJs });
await page.evaluate(async () => {
  mermaid.initialize({
    startOnLoad: false,
    theme: 'neutral',
    fontFamily: '"Microsoft YaHei","Segoe UI",sans-serif',
    flowchart: { htmlLabels: true, curve: 'basis', nodeSpacing: 40, rankSpacing: 50 },
    er: { useMaxWidth: false, layoutDirection: 'TB' },
  });
  await mermaid.run({ nodes: document.querySelectorAll('.mermaid') });
});
const box = await page.$('#box');
const bbox = await box.boundingBox();
await page.setViewport({ width: Math.ceil(bbox.width) + 20, height: Math.ceil(bbox.height) + 20, deviceScaleFactor: 2 });
await box.screenshot({ path: out });
await browser.close();
console.log('rendered', out, Math.ceil(bbox.width), Math.ceil(bbox.height));
