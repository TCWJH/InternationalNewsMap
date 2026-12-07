// 论文配图渲染器（素色版式：白底、黑细线、直角框、宋体）
// 用法: node render_plain.mjs <input.mmd> <output.png> [scale]
import fs from 'node:fs';
import path from 'node:path';
import puppeteer from 'puppeteer';

const dir = path.dirname(new URL(import.meta.url).pathname.replace(/^\/([A-Z]:)/, '$1'));
const src = process.argv[2];
const out = process.argv[3];
const scale = Number(process.argv[4] || 3);
const code = fs.readFileSync(src, 'utf8');
const mermaidJs = fs.readFileSync(path.join(dir, 'node_modules/mermaid/dist/mermaid.min.js'), 'utf8');

const themeCSS = `
  .node rect, .node polygon, .node circle, .basic.label-container,
  .cluster rect, .actor { rx: 0 !important; ry: 0 !important; }
  .node rect, .node polygon { fill: #ffffff !important; stroke: #333333 !important; stroke-width: 1.3px !important; }
  .cluster rect { fill: #ffffff !important; stroke: #777777 !important; stroke-width: 1px !important; }
  .edgePath path, .flowchart-link { stroke: #333333 !important; stroke-width: 1.2px !important; fill: none !important; }
  marker path { fill: #333333 !important; stroke: #333333 !important; }
  .nodeLabel, .edgeLabel span, .cluster-label span, text, tspan, .messageText, .loopText, .noteText {
    font-family: "SimSun", "宋体", serif !important; color: #111111 !important; fill: #111111 !important;
  }
  .nodeLabel { font-size: 15px !important; }
  .edgeLabel, .edgeLabel span { background: #ffffff !important; font-size: 13px !important; }
  .cluster-label span { font-weight: 600 !important; font-size: 14px !important; }
  .actor { fill: #ffffff !important; stroke: #333333 !important; }
  .activation0, .activation1, .activation2 { fill: #ffffff !important; stroke: #333333 !important; }
  .note { fill: #f7f7f7 !important; stroke: #333333 !important; }
`;

const browser = await puppeteer.launch({
  headless: 'new',
  executablePath: 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
  args: ['--no-sandbox'],
});

try {
  const page = await browser.newPage();
  await page.setViewport({ width: 1900, height: 1500, deviceScaleFactor: scale });
  const esc = code.replace(/&/g, '&amp;').replace(/</g, '&lt;');
  await page.setContent(`<html><head><meta charset="utf-8"><style>
    body{margin:0;background:#fff;}
    #box{display:inline-block;width:max-content;padding:18px;background:#fff;}
    #box pre.mermaid{margin:0;display:inline-block;background:transparent;border:0;}
    #box svg{max-width:none!important;height:auto!important;display:block;}
  </style></head><body><div id="box"><pre class="mermaid">${esc}</pre></div></body></html>`);
  await page.addScriptTag({ content: mermaidJs });
  await page.evaluate(async (css) => {
    mermaid.initialize({
      startOnLoad: false,
      theme: 'base',
      themeCSS: css,
      fontFamily: '"SimSun","宋体",serif',
      flowchart: { htmlLabels: true, curve: 'linear', nodeSpacing: 34, rankSpacing: 40, padding: 10, useMaxWidth: false },
      sequence: { mirrorActors: false, actorMargin: 60, messageMargin: 34, boxMargin: 8, useMaxWidth: false },
      er: { useMaxWidth: false, layoutDirection: 'LR', minEntityWidth: 110, minEntityHeight: 40 },
      themeVariables: {
        primaryColor: '#ffffff', primaryTextColor: '#111111', primaryBorderColor: '#333333',
        secondaryColor: '#ffffff', tertiaryColor: '#ffffff',
        lineColor: '#333333', textColor: '#111111', mainBkg: '#ffffff',
        nodeBorder: '#333333', clusterBkg: '#ffffff', clusterBorder: '#777777',
        edgeLabelBackground: '#ffffff', titleColor: '#111111',
        actorBkg: '#ffffff', actorBorder: '#333333', actorTextColor: '#111111',
        actorLineColor: '#777777', signalColor: '#333333', signalTextColor: '#111111',
        labelBoxBkgColor: '#ffffff', labelBoxBorderColor: '#333333', labelTextColor: '#111111',
        loopTextColor: '#111111', noteBkgColor: '#f7f7f7', noteBorderColor: '#333333',
        noteTextColor: '#111111', sequenceNumberColor: '#111111',
        attributeBackgroundColorOdd: '#ffffff', attributeBackgroundColorEven: '#ffffff',
      },
    });
    await mermaid.run({ nodes: document.querySelectorAll('.mermaid') });
  }, themeCSS);
  const box = await page.$('#box');
  const bbox = await box.boundingBox();
  await page.setViewport({
    width: Math.ceil(bbox.width) + 8,
    height: Math.ceil(bbox.height) + 8,
    deviceScaleFactor: scale,
  });
  await box.screenshot({ path: out });
  console.log('rendered', out, Math.ceil(bbox.width), Math.ceil(bbox.height));
} finally {
  await browser.close();
}


