#!/usr/bin/env node
/*
 * Renders every branding image from the HTML sources in ./src.
 *
 *   node render.js            render everything
 *   node render.js header     render only outputs whose path contains "header"
 *
 * Needs Playwright with Chromium: npm install && npx playwright install chromium
 */
const path = require('path');
const fs = require('fs');
const { chromium } = require('playwright');

const ROOT = __dirname;
const REPO = path.resolve(ROOT, '..');

const headers = [
  ['about', 'About', 'ball'],
  ['features', 'Features', 'star'],
  ['how-it-works', 'How it works', 'gear'],
  ['projection', 'On the big screen', 'lens'],
  ['recipes', 'Recipes', 'table'],
  ['installation', 'Installation', 'arrow'],
  ['supported-versions', 'Supported versions', 'shield'],
  ['compatibility', 'Compatibility', 'puzzle'],
  ['faq', 'FAQ', 'question'],
  ['building', 'Building from source', 'hammer'],
  ['support', 'Support', 'bubble'],
];

const badges = [
  ['curseforge', 'platform', { platform: 'curseforge' }],
  ['github', 'platform', { platform: 'github' }],
  ['fabric', 'loader', { loader: 'fabric' }],
  ['forge', 'loader', { loader: 'forge' }],
  ['neoforge', 'loader', { loader: 'neoforge' }],
  ['requires-create', 'requires', { name: 'Create' }],
  ['requires-create-fabric', 'requires', { name: 'Create Fabric' }],
  ['requires-create-fly', 'requires', { name: 'Create Fly' }],
  ['requires-fabric-api', 'requires', { name: 'Fabric API' }],
  ['lts-1.20.1', 'lts', { versions: '1.20.1' }],
  ['lts-1.21.1', 'lts', { versions: '1.21.1' }],
  ['lts-26.x', 'lts', { versions: '26.1.2 - 26.3' }],
];

const jobs = [
  { page: 'icon.html', query: { scale: 16 }, out: 'icon.png' },
  { page: 'icon.html', query: { scale: 16 }, out: 'icon.gif', frames: 24, delay: 80 },
  { page: 'icon.html', query: { scale: 8 }, out: '../src/main/resources/createzoetrope.png' },
  { page: 'logo.html', out: 'logo.png' },
  { page: 'banner.html', out: 'banner.png' },
  { page: 'banner.html', out: 'banner.gif', frames: 12, delay: 90 },
  { page: 'how-it-works.html', out: 'how-it-works.png' },
  { page: 'speed.html', out: 'speed.png' },
  { page: 'recipes.html', out: 'recipes.png' },
  { page: 'footer.html', out: 'footer.png' },
  ...headers.map(([file, title, icon]) => ({ page: 'header.html', query: { title, icon }, out: `headers/${file}.png` })),
  ...badges.map(([file, kind, q]) => ({ page: 'badge.html', query: { kind, ...q }, out: `badges/${file}.png` })),
];

/** Puts PNG frames into one looping GIF. Only what changed since the last frame is stored. */
function gif(frames, delay) {
  const { GIFEncoder, quantize, applyPalette } = require('gifenc');
  const { PNG } = require('pngjs');
  const pngs = frames.map((f) => PNG.sync.read(f));
  const { width, height } = pngs[0];
  const CLEAR = 255;
  // One palette for the whole loop, so that colours don't flicker. The last entry means "see-through".
  const all = new Uint8Array(pngs.reduce((n, p) => n + p.data.length, 0));
  pngs.reduce((at, p) => { all.set(p.data, at); return at + p.data.length; }, 0);
  // Pixel art keeps its exact colours when they fit; anything more gets the nearest 254.
  const colors = [...new Set(new Uint32Array(all.buffer).filter((c) => c >>> 24 >= 128))];
  const exact = colors.length <= 254 && new Map(colors.map((c, i) => [c, i]));
  const palette = exact ? colors.map((c) => [c & 255, (c >> 8) & 255, (c >> 16) & 255]) : quantize(all, 254);
  while (palette.length < 256) palette.push([0, 0, 0]);
  const enc = GIFEncoder();
  let last = null;
  pngs.forEach((p, k) => {
    const index = exact
      ? Uint8Array.from({ length: width * height }, (_, i) => exact.get(p.data.readUInt32LE(i * 4)) ?? CLEAR)
      : applyPalette(p.data, palette.slice(0, 255));
    const out = new Uint8Array(index);
    for (let i = 0; i < index.length; i++) if (p.data[i * 4 + 3] < 128 || (last && last[i] === index[i])) out[i] = CLEAR;
    enc.writeFrame(out, width, height, { palette: k === 0 ? palette : undefined, delay, transparent: true, transparentIndex: CLEAR, dispose: 1, repeat: 0 });
    last = index;
  });
  enc.finish();
  return Buffer.from(enc.bytes());
}

(async () => {
  const filter = process.argv[2];
  const todo = jobs.filter((j) => !filter || j.out.includes(filter));
  const browser = await chromium.launch();
  const page = await browser.newPage({ viewport: { width: 2000, height: 1200 }, deviceScaleFactor: 1 });
  let failed = false;
  page.on('pageerror', (e) => { failed = true; console.error('page error:', e.message); });
  page.on('console', (m) => { if (m.type() === 'error') { failed = true; console.error('console:', m.text()); } });

  const shoot = async (job, query) => {
    const url = new URL('file://' + path.join(ROOT, 'src', job.page));
    for (const [k, v] of Object.entries(query)) url.searchParams.set(k, v);
    await page.goto(url.href);
    await page.waitForSelector('body[data-ready="1"]', { timeout: 15000 });
    return page.locator('#art').screenshot({ omitBackground: true });
  };

  for (const job of todo) {
    let data;
    if (job.frames) {
      const shots = [];
      for (let frame = 0; frame < job.frames; frame++) shots.push(await shoot(job, { ...job.query, frame }));
      data = gif(shots, job.delay);
    } else {
      data = await shoot(job, job.query || {});
    }
    const out = path.resolve(ROOT, job.out);
    fs.mkdirSync(path.dirname(out), { recursive: true });
    fs.writeFileSync(out, data);
    console.log('rendered', path.relative(REPO, out));
  }
  await browser.close();
  if (failed) process.exit(1);
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
