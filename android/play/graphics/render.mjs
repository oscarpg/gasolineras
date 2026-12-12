// Renders the Google Play graphics with Playwright (Chromium):
//   icon-512.png                      store icon (512×512)
//   feature-graphic-<lang>.png        feature graphic (1024×500)
//   screenshots/<lang>/NN-name.png    phone screenshots framed with a caption (1080×1920)
//
// Usage: node android/play/graphics/render.mjs [raw-screenshots-dir]
// raw-screenshots-dir holds <lang>/NN-name.png (01-map, 02-detail, 03-route, 04-list, 05-settings),
// from android/scripts/store-screenshots.sh or taken by hand on a phone; without it only the icon and
// the feature graphics are rendered. Taller phone screenshots are cropped at the bottom.
// Uses the Inter font when installed, else the system sans-serif.

import { createRequire } from 'node:module';
import { mkdirSync, readFileSync, readdirSync, existsSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

// CommonJS require so a globally installed Playwright (NODE_PATH) is found too.
const { chromium } = createRequire(import.meta.url)('playwright');
const here = dirname(fileURLToPath(import.meta.url));
const pump = readFileSync(join(here, 'pump.svg'), 'utf8');
const rawDir = process.argv[2] ? resolve(process.argv[2]) : null;

const GREEN = '#0B6E4F';
const FONT = `'Inter', 'Roboto', 'Helvetica Neue', Arial, sans-serif`;

const TEXT = {
  es: {
    tagline: 'La gasolinera más barata, cerca de ti y en tu ruta',
    captions: {
      '01-map': 'Las más baratas cerca de ti, de un vistazo',
      '02-detail': 'Precio, horario y evolución de 7 días',
      '03-route': 'Reposta en tu ruta sin desviarte',
      '04-list': 'El coste real con tu coche',
      '05-settings': 'Tus coches, descuentos e idioma',
    },
  },
  en: {
    tagline: 'The cheapest petrol station, near you and on your route',
    captions: {
      '01-map': 'The cheapest stations near you, at a glance',
      '02-detail': 'Price, opening hours and 7-day trend',
      '03-route': 'Fill up on your route without a detour',
      '04-list': 'The real cost with your car',
      '05-settings': 'Your cars, discounts and language',
    },
  },
};

/** Price bubbles like the app's map markers (green = cheapest → red), without brand logos. */
const BUBBLES = [
  { price: '1,429', hue: 120, x: 600, y: 55, s: 1.1 },
  { price: '1,459', hue: 95, x: 740, y: 165, s: 0.95 },
  { price: '1,489', hue: 60, x: 575, y: 250, s: 0.92 },
  { price: '1,519', hue: 30, x: 755, y: 330, s: 0.86 },
  { price: '1,549', hue: 5, x: 590, y: 400, s: 0.8 },
];

const page = (body, w, h, extraCss = '') => `<!doctype html><html><head><meta charset="utf-8"><style>
  html, body { margin: 0; width: ${w}px; height: ${h}px; overflow: hidden; font-family: ${FONT}; }
  ${extraCss}
</style></head><body>${body}</body></html>`;

const iconHtml = () =>
  page(
    `<div style="width:512px;height:512px;background:${GREEN};display:flex;align-items:center;justify-content:center">
       <div style="width:512px;height:512px">${pump.replace('viewBox="18 18 72 72"', 'viewBox="12 12 84 84"').replace('<svg ', '<svg width="512" height="512" ')}</div>
     </div>`,
    512,
    512,
  );

const bubble = ({ price, hue, x, y, s }) => `
  <div style="position:absolute;left:${x}px;top:${y}px;transform:scale(${s});transform-origin:left top">
    <div style="background:#fff;border-radius:999px;padding:10px 22px 10px 12px;display:flex;align-items:center;gap:12px;
                white-space:nowrap;box-shadow:0 10px 24px rgba(0,0,0,.25);border:4px solid hsl(${hue},82%,40%)">
      <span style="width:34px;height:34px;border-radius:50%;background:hsl(${hue},82%,40%);display:inline-block"></span>
      <span style="font-size:34px;font-weight:800;color:hsl(${hue},82%,26%);letter-spacing:-.5px">${price} €</span>
    </div>
    <div style="width:0;height:0;margin-left:44px;border-left:14px solid transparent;border-right:14px solid transparent;
                border-top:18px solid hsl(${hue},82%,40%)"></div>
  </div>`;

const featureHtml = (lang) =>
  page(
    `<div style="position:relative;width:1024px;height:500px;color:#fff;
                 background:radial-gradient(circle at 78% 45%, #15936b 0%, ${GREEN} 55%, #064a35 100%)">
       <svg width="1024" height="500" style="position:absolute;inset:0;opacity:.13">
         <path d="M520 520 C 600 380, 700 330, 760 250 S 900 90, 1060 40" stroke="#fff" stroke-width="18" fill="none" stroke-linecap="round"/>
         <path d="M480 120 L 1100 260 M 560 -20 L 700 540 M 900 -20 L 820 540" stroke="#fff" stroke-width="8" fill="none"/>
       </svg>
       ${BUBBLES.map(bubble).join('')}
       <div style="position:absolute;left:64px;top:0;bottom:0;width:470px;display:flex;flex-direction:column;justify-content:center;gap:26px">
         <div style="display:flex;align-items:center;gap:22px">
           <div style="width:104px;height:104px;border-radius:26px;background:${GREEN};box-shadow:0 8px 20px rgba(0,0,0,.3);
                       border:2px solid rgba(255,255,255,.35);overflow:hidden">${pump.replace('<svg ', '<svg width="104" height="104" ')}</div>
           <div style="font-size:58px;font-weight:800;letter-spacing:-1.5px">Gasolineras</div>
         </div>
         <div style="font-size:38px;font-weight:600;line-height:1.18;letter-spacing:-.5px">${TEXT[lang].tagline}</div>
       </div>
     </div>`,
    1024,
    500,
  );

const frameHtml = (caption, imagePath) => {
  const data = readFileSync(imagePath).toString('base64');
  return page(
    `<div style="width:1080px;height:1920px;display:flex;flex-direction:column;align-items:center;
                 background:linear-gradient(180deg, ${GREEN} 0%, #0d8a63 100%)">
       <div style="height:330px;width:920px;display:flex;align-items:center;justify-content:center;text-align:center;
                   color:#fff;font-size:76px;font-weight:800;line-height:1.1;letter-spacing:-1.5px">${caption}</div>
       <div style="width:894px;height:1590px;border-radius:56px 56px 0 0;overflow:hidden;background:#000;
                   border:14px solid #10221b;border-bottom:0;box-shadow:0 30px 60px rgba(0,0,0,.35)">
         <img src="data:image/png;base64,${data}" style="width:100%;display:block">
       </div>
     </div>`,
    1080,
    1920,
  );
};

async function render(browser, html, w, h, out) {
  const p = await browser.newPage({ viewport: { width: w, height: h }, deviceScaleFactor: 1 });
  await p.setContent(html, { waitUntil: 'load' });
  await p.evaluate('document.fonts.ready'); // runs in the page
  mkdirSync(dirname(out), { recursive: true });
  await p.screenshot({ path: out, omitBackground: false });
  await p.close();
  console.log(out);
}

const browser = await chromium.launch();
await render(browser, iconHtml(), 512, 512, join(here, 'icon-512.png'));
for (const lang of Object.keys(TEXT)) {
  await render(browser, featureHtml(lang), 1024, 500, join(here, `feature-graphic-${lang}.png`));
  const dir = rawDir && join(rawDir, lang);
  if (!dir || !existsSync(dir)) continue;
  for (const file of readdirSync(dir)
    .filter((f) => f.endsWith('.png'))
    .sort()) {
    const name = file.replace(/\.png$/, '');
    const caption = TEXT[lang].captions[name] ?? '';
    await render(
      browser,
      frameHtml(caption, join(dir, file)),
      1080,
      1920,
      join(here, 'screenshots', lang, file),
    );
  }
}
await browser.close();
