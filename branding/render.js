#!/usr/bin/env node
/*
 * Renders every branding image from the HTML sources in ./src. Pages that move give a GIF, and a PNG of its first frame.
 *
 *   node render.js            render everything
 *   node render.js header     render only outputs whose path contains "header"
 *   node render.js .gif       render only what moves
 *
 * Needs Playwright with Chromium: npm install && npx playwright install chromium
 */
const path = require('path');
const fs = require('fs');
const { chromium } = require('playwright');
const { GIFEncoder } = require('gifenc');
const { PNG } = require('pngjs');

const ROOT = __dirname;
const REPO = path.resolve(ROOT, '..');
const FRAME_MS = 80;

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

/** A page that moves: a GIF of the whole loop, and a PNG of its first frame. */
const moving = (page, name, query) => ['png', 'gif'].map((type) => ({ page, query, out: `${name}.${type}` }));

const jobs = [
  { page: 'icon.html', query: { scale: 16 }, out: 'icon.png' },
  { page: 'icon.html', query: { scale: 16 }, out: 'icon.gif', frames: 24, delay: 80 },
  { page: 'icon.html', query: { scale: 8 }, out: '../src/main/resources/createzoetrope.png' },
  ...moving('logo.html', 'logo'),
  { page: 'banner.html', out: 'banner.png' },
  { page: 'banner.html', out: 'banner.gif', frames: 12, delay: 90 },
  ...moving('how-it-works.html', 'how-it-works'),
  ...moving('speed.html', 'speed'),
  ...moving('recipes.html', 'recipes'),
  ...moving('footer.html', 'footer'),
  ...headers.flatMap(([file, title, icon]) => moving('header.html', `headers/${file}`, { title, icon })),
  ...badges.map(([file, kind, q]) => ({ page: 'badge.html', query: { kind, ...q }, out: `badges/${file}.png` })),
];

/** Puts PNG frames into one looping GIF. Pixels that stay the same are left out, which keeps the file small. */
function gif(shots, delay) {
  const frames = shots.map((shot) => PNG.sync.read(shot));
  const { width, height } = frames[0], size = width * height;
  const pixels = frames.map(({ data }) => new Uint32Array(data.buffer, data.byteOffset, size)); // each one is 0xAABBGGRR
  const split = (color) => [color & 255, (color >> 8) & 255, (color >> 16) & 255];
  const seen = new Map();
  for (const frame of pixels) {
    for (let p = 0, from = 0; p < size; from = p) {
      while (++p < size && frame[p] === frame[from]);
      seen.set(frame[from], (seen.get(frame[from]) || 0) + p - from);
    }
  }
  // One palette for the whole loop, or colours would flicker. It holds 255 colours, and entry 0 is see-through.
  // With more colours, those that look nearly the same share an entry, the most used ones first.
  const used = [...seen.keys()].filter((color) => color >>> 24 > 127).sort((a, b) => seen.get(b) - seen.get(a) || a - b);
  let palette, index;
  for (let apart = 0; !palette || palette.length > 256; apart += 2) {
    palette = [[0, 0, 0]];
    index = new Map();
    for (const color of used) {
      const [r, g, b] = split(color);
      let best = 0, distance = apart * apart;
      for (let i = 1; apart && i < palette.length; i++) {
        const d = (palette[i][0] - r) ** 2 + (palette[i][1] - g) ** 2 + (palette[i][2] - b) ** 2;
        if (d <= distance) { best = i; distance = d; }
      }
      if (!best && palette.push([r, g, b]) > 256) break;
      index.set(color, best || palette.length - 1);
    }
  }
  const encoder = GIFEncoder();
  let shown = null;
  for (const frame of pixels) {
    const full = new Uint8Array(size);
    for (let p = 0, from = 0; p < size; from = p) {
      while (++p < size && frame[p] === frame[from]);
      full.fill(index.get(frame[from]) || 0, from, p);
    }
    const changed = shown ? full.map((color, p) => (color === shown[p] ? 0 : color)) : full;
    encoder.writeFrame(changed, width, height, { palette: shown ? undefined : palette, delay, transparent: true, transparentIndex: 0, dispose: 1, repeat: 0 });
    shown = full;
  }
  encoder.finish();
  return Buffer.from(encoder.bytes());
}

(async () => {
  const filter = process.argv[2];
  const queue = jobs.filter((j) => !filter || j.out.includes(filter));
  const browser = await chromium.launch();
  let failed = false;
  // A few pages at a time, so a full render takes seconds.
  await Promise.all(Array.from({ length: Math.min(4, queue.length) }, async () => {
    const page = await browser.newPage({ viewport: { width: 2000, height: 1200 }, deviceScaleFactor: 1 });
    let error = null;
    page.on('pageerror', (e) => { error = e.message; });
    page.on('console', (m) => { if (m.type() === 'error') error = m.text(); });
    const open = async (job, query) => {
      const url = new URL('file://' + path.join(ROOT, 'src', job.page));
      for (const [k, v] of Object.entries({ ...job.query, ...query })) url.searchParams.set(k, v);
      await page.goto(url.href);
      await page.waitForSelector('body[data-ready="1"]', { timeout: 15000 });
    };
    for (let job; (job = queue.shift());) {
      error = null;
      const out = path.resolve(ROOT, job.out), shots = [];
      try {
        await open(job, job.frames && { frame: 0 });
        // The banner and the icon get their frame from the address. The other pages can paint every frame themselves.
        const frames = job.frames || (out.endsWith('.gif') ? await page.evaluate(() => window.FRAMES) : 1);
        for (let frame = 0; frame < frames; frame++) {
          if (frame && job.frames) await open(job, { frame });
          else if (frame) await page.evaluate((number) => window.renderFrame(number), frame);
          shots.push(await page.locator('#art').screenshot({ omitBackground: true }));
        }
        fs.mkdirSync(path.dirname(out), { recursive: true });
        fs.writeFileSync(out, out.endsWith('.gif') ? gif(shots, job.delay || FRAME_MS) : shots[0]);
      } catch (e) {
        error = error || e.message;
      }
      if (error) { failed = true; console.error('FAILED', path.relative(REPO, out), '-', error); } else console.log('rendered', path.relative(REPO, out));
    }
  }));
  await browser.close();
  if (failed) process.exit(1);
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
