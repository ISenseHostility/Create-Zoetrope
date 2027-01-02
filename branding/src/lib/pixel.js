/*
 * Create: Zoetrope: a tiny pixel-art engine shared by every branding page.
 *
 * Art is drawn on small canvases (1 canvas pixel = 1 art pixel) and scaled up
 * with nearest-neighbour sampling, so every output image stays crisp.
 * Everything is deterministic: random scenery uses a seeded generator.
 */
(function (global) {
  'use strict';

  // ---------------------------------------------------------------- palette
  const C = {
    ink: '#160a12',        // outlines

    // Plum: the picture house with its lights down.
    w0: '#1b0d17',
    w1: '#27111f',
    w2: '#35172a',
    w3: '#471f37',
    w4: '#5b2844',
    w5: '#733552',
    w6: '#8f4763',
    w7: '#b0627a',

    // Curtains.
    c0: '#4a1020',
    c1: '#741a2c',
    c2: '#a02938',
    c3: '#cc4346',
    c4: '#ec7560',

    brass: '#dba13c',
    brassLight: '#ffd978',
    brassPale: '#fff3c4',
    brassDark: '#a26a22',
    brassDeep: '#613b16',

    white: '#ffffff',
    cream: '#f4e4c1',
    creamLight: '#fffaea',
    creamDim: '#dcc499',
    creamDark: '#ae8f66',
    creamDeep: '#735839',

    // Lamplight.
    lamp: '#ffc65c',
    lampHot: '#ffe9a6',
    lampCore: '#fffbe6',
    lampDim: '#ef8d38',

    // Andesite.
    a0: '#2c2a30',
    a1: '#403e46',
    a2: '#595862',
    a3: '#75757e',
    a4: '#94969c',
    a5: '#b8bbbe',

    slime: '#74c05a',
    slimeLight: '#b6ec93',
    slimePale: '#ecffd8',
    slimeDark: '#47883d',
    slimeDeep: '#27522b',

    redstone: '#e0342b',
    redstoneLight: '#ff8a68',
    redstoneDark: '#8f1a1f',

    copper: '#d97a4a',
    copperLight: '#ffb183',
    copperDark: '#9a4a2c',

    wood: '#8a5a36',
    woodLight: '#b98450',
    woodDark: '#5f3a22',
    woodDeep: '#3a2115',
    birch: '#d3a667',
    birchLight: '#f0cf93',
    birchDark: '#9a6f3e',
  };

  // ----------------------------------------------------------------- random
  function rng(seed) {
    let a = seed >>> 0;
    return function () {
      a = (a + 0x6d2b79f5) >>> 0;
      let t = a;
      t = Math.imul(t ^ (t >>> 15), t | 1);
      t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
      return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
    };
  }

  // ---------------------------------------------------------------- canvas
  function canvas(w, h) {
    const c = document.createElement('canvas');
    c.width = w;
    c.height = h;
    const ctx = c.getContext('2d');
    ctx.imageSmoothingEnabled = false;
    return c;
  }

  function px(ctx, x, y, color) {
    if (!color) return;
    ctx.fillStyle = color;
    ctx.fillRect(x, y, 1, 1);
  }

  function rect(ctx, x, y, w, h, color) {
    ctx.fillStyle = color;
    ctx.fillRect(x, y, w, h);
  }

  /** Nearest-neighbour upscale of an art canvas into a new canvas. */
  function scaled(src, s) {
    const c = canvas(src.width * s, src.height * s);
    const ctx = c.getContext('2d');
    ctx.imageSmoothingEnabled = false;
    ctx.drawImage(src, 0, 0, c.width, c.height);
    return c;
  }

  /** Shades a hex colour by factor `f` (below 1 darkens, above 1 lightens). */
  function shade(hex, f) {
    return '#' + [0, 2, 4].map((i) => Math.max(0, Math.min(255,
      Math.round(parseInt(hex.slice(1 + i, 3 + i), 16) * f))).toString(16).padStart(2, '0')).join('');
  }

  // ------------------------------------------------------------- dithering
  const BAYER4 = [
    [0, 8, 2, 10],
    [12, 4, 14, 6],
    [3, 11, 1, 9],
    [15, 7, 13, 5],
  ];

  /** Picks between two colours using an ordered dither (t in 0..1). */
  function dither(x, y, t, a, b) {
    return (BAYER4[y & 3][x & 3] + 0.5) / 16 < t ? b : a;
  }

  /** Vertical gradient through `stops` (array of colours) with ordered dithering. */
  function vGradient(ctx, x0, y0, w, h, stops) {
    const n = stops.length - 1;
    for (let y = 0; y < h; y++) {
      const f = (y / Math.max(1, h - 1)) * n;
      const i = Math.min(n - 1, Math.floor(f));
      const t = f - i;
      for (let x = 0; x < w; x++) {
        px(ctx, x0 + x, y0 + y, dither(x0 + x, y0 + y, t, stops[i], stops[i + 1]));
      }
    }
  }

  /** Soft circular glow made of dithered rings, drawn only where `mask` allows. */
  function glow(ctx, cx, cy, radius, colors, mask, squash = 1) {
    const n = colors.length;
    for (let y = Math.floor(cy - radius); y <= cy + radius; y++) {
      for (let x = Math.floor(cx - radius); x <= cx + radius; x++) {
        if (mask && !mask(x, y)) continue;
        const d = Math.hypot(x + 0.5 - cx, (y + 0.5 - cy) / squash) / radius;
        if (d >= 1) continue;
        const f = (1 - d) * n; // 0 at the rim, n at the centre
        const i = Math.floor(f);
        const t = f - i;
        if (i === 0) {
          if ((BAYER4[y & 3][x & 3] + 0.5) / 16 < t) px(ctx, x, y, colors[0]);
        } else {
          px(ctx, x, y, dither(x, y, t, colors[i - 1], colors[Math.min(i, n - 1)]));
        }
      }
    }
  }

  // ---------------------------------------------------------------- sprites
  /**
   * A sprite from an ASCII map. `.` and space are transparent; every other
   * character is looked up in `pal`.
   */
  function sprite(rows, pal) {
    const w = rows[0].length;
    rows.forEach((r, i) => {
      if (r.length !== w) throw new Error(`sprite row ${i} is ${r.length} wide, expected ${w}`);
      [...r].forEach((ch) => {
        if (ch !== '.' && ch !== ' ' && !(ch in pal)) throw new Error(`no colour for '${ch}'`);
      });
    });
    const data = rows.map((r) => [...r].map((ch) => (ch === '.' || ch === ' ' ? null : pal[ch])));
    return { w, h: rows.length, data };
  }

  /**
   * A shaded sprite from an inside-test: pixels touching the outside on the top
   * or left get the light shade, on the bottom or right the dark shade, and a
   * one-pixel outline is added around the shape (so the sprite grows by 2).
   */
  function bevel(w, h, inside, col) {
    const ins = (x, y) => x >= 0 && y >= 0 && x < w && y < h && inside(x, y);
    const data = [];
    for (let y = -1; y <= h; y++) {
      const row = [];
      for (let x = -1; x <= w; x++) {
        let c = null;
        if (ins(x, y)) {
          if (!ins(x, y - 1) || !ins(x - 1, y)) c = col.light || col.fill;
          else if (!ins(x, y + 1) || !ins(x + 1, y)) c = col.dark || col.fill;
          else c = col.fill;
          if (col.paint) c = col.paint(x, y, c) || c;
        } else if (col.outline && (ins(x - 1, y) || ins(x + 1, y) || ins(x, y - 1) || ins(x, y + 1))) {
          c = col.outline;
        }
        row.push(c);
      }
      data.push(row);
    }
    return { w: w + 2, h: h + 2, data };
  }

  /** Shaded sprite from a mask drawn with `#` (inside) and `.` (outside). */
  function mask(rows, col) {
    const w = rows[0].length;
    return bevel(w, rows.length, (x, y) => rows[y][x] === '#', col);
  }

  function draw(ctx, spr, x, y, opts = {}) {
    for (let j = 0; j < spr.h; j++) {
      for (let i = 0; i < spr.w; i++) {
        const c = spr.data[j][opts.flip ? spr.w - 1 - i : i];
        if (c) px(ctx, x + i, y + j, opts.tint || c);
      }
    }
  }

  /** Stacks sprites into one: each part is [sprite, x, y]; later parts sit on top. */
  function compose(w, h, parts) {
    const data = Array.from({ length: h }, () => Array(w).fill(null));
    parts.forEach(([spr, ox, oy]) => spr.data.forEach((row, j) => row.forEach((c, i) => {
      const X = ox + i, Y = oy + j;
      if (c && X >= 0 && Y >= 0 && X < w && Y < h) data[Y][X] = c;
    })));
    return { w, h, data };
  }

  /** Adds a one-pixel outline around every opaque pixel (the sprite grows by 2). */
  function outline(spr, color = C.ink) {
    const at = (x, y) => (x >= 0 && y >= 0 && x < spr.w && y < spr.h ? spr.data[y][x] : null);
    const data = [];
    for (let y = -1; y <= spr.h; y++) {
      const row = [];
      for (let x = -1; x <= spr.w; x++) {
        const c = at(x, y);
        row.push(c || (at(x - 1, y) || at(x + 1, y) || at(x, y - 1) || at(x, y + 1) ? color : null));
      }
      data.push(row);
    }
    return { w: spr.w + 2, h: spr.h + 2, data };
  }

  /** Draws a sprite onto its own canvas, scaled by `s`. */
  function spriteCanvas(spr, s) {
    const c = canvas(spr.w, spr.h);
    draw(c.getContext('2d'), spr, 0, 0);
    return scaled(c, s);
  }

  /**
   * A sprite from an ASCII map of materials: each character names a material
   * ({ fill, light, dark }). Pixels on the top or left edge of the shape get the
   * light shade, on the bottom or right edge the dark shade, and the shape gets
   * a one-pixel outline (so the sprite grows by 2). `flat` lists characters that
   * keep their fill colour wherever they are (for hand-placed details).
   */
  function shaded(rows, mats, opts = {}) {
    const h = rows.length, w = rows[0].length;
    rows.forEach((r, i) => { if (r.length !== w) throw new Error(`row ${i} is ${r.length} wide, expected ${w}`); });
    const at = (x, y) => (x >= 0 && y >= 0 && x < w && y < h && rows[y][x] !== '.' ? rows[y][x] : null);
    const flat = opts.flat || '';
    const data = [];
    for (let y = -1; y <= h; y++) {
      const row = [];
      for (let x = -1; x <= w; x++) {
        const ch = at(x, y);
        let c = null;
        if (ch) {
          const m = mats[ch];
          if (!m) throw new Error(`no material for '${ch}'`);
          if (flat.includes(ch)) c = m.fill;
          else if (!at(x, y - 1) || !at(x - 1, y)) c = m.light || m.fill;
          else if (!at(x, y + 1) || !at(x + 1, y)) c = m.dark || m.fill;
          else c = m.fill;
        } else if (at(x - 1, y) || at(x + 1, y) || at(x, y - 1) || at(x, y + 1)) {
          c = opts.outline === undefined ? C.ink : opts.outline;
        }
        row.push(c);
      }
      data.push(row);
    }
    return { w: w + 2, h: h + 2, data };
  }
  // ------------------------------------------------------- lit 3D shapes
  /*
   * For the mod icon: each part is a rounded solid seen from above (spheres,
   * rods, bevelled plates). Where parts overlap, the one standing taller wins;
   * each pixel is lit from the top left and takes its colour from its
   * material's ramp.
   */

  /** Height and surface normal of a sphere at point (X, Y), or null outside it. */
  function dome(X, Y, cx, cy, r) {
    const dx = X - cx, dy = Y - cy, d2 = dx * dx + dy * dy;
    if (d2 > r * r) return null;
    const z = Math.sqrt(r * r - d2);
    return { z, nx: dx / r, ny: dy / r, nz: z / r };
  }

  /** The point of segment a-b nearest to (X, Y), and how far along it lies (0..1). */
  function nearest(X, Y, ax, ay, bx, by) {
    const dx = bx - ax, dy = by - ay;
    const t = Math.max(0, Math.min(1, ((X - ax) * dx + (Y - ay) * dy) / (dx * dx + dy * dy || 1)));
    return [ax + t * dx, ay + t * dy, t];
  }

  /** A rod from a to b; with `square`, its ends are cut off flat instead of rounded. */
  function rod(ax, ay, bx, by, r, square = false) {
    return (X, Y) => {
      const [cx, cy, t] = nearest(X, Y, ax, ay, bx, by);
      if (square && (t <= 0 || t >= 1)) return null;
      return dome(X, Y, cx, cy, r);
    };
  }

  /** A flat plate with bevelled edges, shaped by a signed distance (negative inside). */
  function plate(sdf, bevel, height) {
    return (X, Y) => {
      const d = -sdf(X, Y);
      if (d < 0) return null;
      const e = 0.05;
      const gx = (sdf(X + e, Y) - sdf(X - e, Y)) / (2 * e), gy = (sdf(X, Y + e) - sdf(X, Y - e)) / (2 * e);
      const k = Math.max(0, 1 - d / bevel); // 1 at the very edge, 0 once past the bevel
      const nx = gx * k, ny = gy * k, nz = 1 - k * 0.35, m = Math.hypot(nx, ny, nz);
      return { z: height * Math.min(1, d / bevel + 0.3), nx: nx / m, ny: ny / m, nz: nz / m };
    };
  }

  // Light from the top left, a little in front.
  const SUN = (() => { const v = [-0.62, -0.72, 0.78], m = Math.hypot(...v); return v.map((k) => k / m); })();
  /** Mixes two hex colours: 0 is all `a`, 1 is all `b`. */
  function mix(a, b, t) {
    return '#' + [1, 3, 5].map((i) => Math.round(parseInt(a.slice(i, i + 2), 16) * (1 - t) + parseInt(b.slice(i, i + 2), 16) * t)
      .toString(16).padStart(2, '0')).join('');
  }

  /** Reads back what is drawn: at(x, y) gives the colour there. */
  function reader(ctx, w, h) {
    const d = ctx.getImageData(0, 0, w, h).data;
    return (x, y) => '#' + [0, 1, 2].map((k) => d[(y * w + x) * 4 + k].toString(16).padStart(2, '0')).join('');
  }

  // Colour ramps, brightest first: [lowest brightness for this colour, colour].
  const RAMPS = {
    brass: [[0.95, C.brassPale], [0.72, C.brassLight], [0.3, C.brass], [-0.1, C.brassDark], [-9, C.brassDeep]],
    wood: [[0.85, C.woodLight], [0.5, C.wood], [0.05, C.woodDark], [-9, C.woodDeep]],
    andesite: [[0.9, C.a5], [0.62, C.a4], [0.25, C.a3], [-0.15, C.a2], [-9, C.a1]],
    slime: [[0.95, C.slimePale], [0.76, C.slimeLight], [0.3, C.slime], [-0.12, C.slimeDark], [-9, C.slimeDeep]],
  };

  /**
   * Renders parts ({ mat, z, group, at, paint? }) into a w×h sprite. `at(X, Y)`
   * gives a part's height and normal there; `z` raises the whole part; `paint`
   * can shift the ramp step (or return a colour) per pixel. A part tucked under
   * another is shaded where they meet. Returns the sprite, plus `cell` (what is
   * on top at each pixel) for touching up.
   */
  function solids(W, H, parts) {
    const cell = Array.from({ length: H }, () => Array(W).fill(null));
    for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
      let top = null;
      parts.forEach((p) => {
        const h = p.at(x + 0.5, y + 0.5);
        if (h && (!top || h.z + (p.z || 0) > top.z)) top = { ...h, z: h.z + (p.z || 0), p };
      });
      if (!top) continue;
      const ramp = RAMPS[top.p.mat];
      const b = top.nx * SUN[0] + top.ny * SUN[1] + top.nz * SUN[2];
      let k = ramp.findIndex(([min]) => b >= min);
      if (top.p.paint) k = top.p.paint(x, y, k, ramp) ?? k;
      cell[y][x] = { k, z: top.z, mat: top.p.mat, group: top.p.group };
    }
    const data = cell.map((row, y) => row.map((c, x) => {
      if (!c) return null;
      if (typeof c.k === 'string') return c.k;
      const over = (dx, dy) => { const n = cell[y + dy] && cell[y + dy][x + dx]; return n && n.group !== c.group && n.z > c.z + 0.3; };
      const ramp = RAMPS[c.mat];
      const k = c.k + (over(-1, 0) || over(0, -1) ? 2 : over(1, 0) || over(0, 1) ? 1 : 0);
      return ramp[Math.min(ramp.length - 1, k)][1];
    }));
    return { w: W, h: H, data, cell };
  }

  // -------------------------------------------------------- sprite library
  const S = {};

  S.star = () => mask([
    '....#....',
    '....#....',
    '...###...',
    '..#####..',
    '#########',
    '..#####..',
    '...###...',
    '....#....',
    '....#....',
  ], { fill: C.brass, light: C.brassLight, dark: C.brassDark, outline: C.ink });

  S.arrow = () => mask([
    '..#####..',
    '..#####..',
    '..#####..',
    '..#####..',
    '#########',
    '.#######.',
    '..#####..',
    '...###...',
    '....#....',
  ], { fill: C.brass, light: C.brassLight, dark: C.brassDark, outline: C.ink });

  S.tray = () => mask([
    '#.........#',
    '#.........#',
    '###########',
  ], { fill: C.cream, light: C.creamLight, dark: C.creamDark, outline: C.ink });

  S.next = () => mask([
    '....#...',
    '....##..',
    '#######.',
    '########',
    '#######.',
    '....##..',
    '....#...',
  ], { fill: C.cream, light: C.creamLight, dark: C.creamDark, outline: C.ink });

  S.question = () => mask([
    '.#####.',
    '###.###',
    '##...##',
    '....###',
    '...###.',
    '..###..',
    '..##...',
    '.......',
    '..##...',
    '..##...',
  ], { fill: C.cream, light: C.creamLight, dark: C.creamDark, outline: C.ink });

  S.gear = (d = 13, turned = 0) => {
    const c = d / 2;
    const inside = (x, y) => {
      const dx = x + 0.5 - c, dy = y + 0.5 - c;
      const r = Math.hypot(dx, dy);
      const a = Math.atan2(dy, dx) + Math.PI / 8 - turned;
      const tooth = ((a / (Math.PI / 4)) % 1 + 1) % 1 < 0.5;
      if (r < d * 0.16) return false;
      return r <= d * 0.36 || (r <= d * 0.5 && tooth);
    };
    return bevel(d, d, inside, { fill: C.brass, light: C.brassLight, dark: C.brassDark, outline: C.ink });
  };

  S.puzzle = () => mask([
    '....####........',
    '...######.......',
    '...######.......',
    '....####........',
    '############....',
    '############....',
    '############....',
    '############.##.',
    '..##############',
    '..##############',
    '..##############',
    '..##############',
    '############.##.',
    '############....',
    '############....',
    '############....',
  ], { fill: C.slime, light: C.slimeLight, dark: C.slimeDark, outline: C.ink });

  S.bubble = (typed = 3) => {
    const inside = (x, y) => {
      const X = x + 0.5, Y = y + 0.5;
      const inRect = (X >= 1 && X <= 14 && Y >= 0 && Y <= 9) && !(
        (X < 2 && Y < 1) || (X > 13 && Y < 1) || (X < 2 && Y > 8) || (X > 13 && Y > 8));
      const tail = Y > 9 && Y <= 12 && X >= 3 && X <= 3 + (12 - Y) * 1.4 + 0.5;
      return inRect || tail;
    };
    const dots = [[4, 4], [5, 4], [4, 5], [5, 5], [7, 4], [8, 4], [7, 5], [8, 5], [10, 4], [11, 4], [10, 5], [11, 5]].slice(0, typed * 4);
    return bevel(15, 12, inside, {
      fill: C.cream, light: C.creamLight, dark: C.creamDark, outline: C.ink,
      paint: (x, y) => (dots.some(([a, b]) => a === x && b === y) ? C.w3 : null),
    });
  };

  S.hammer = () => {
    const head = mask([
      '.##########.',
      '############',
      '############',
      '.##########.',
    ], { fill: C.a3, light: '#a1958a', dark: C.a1, outline: C.ink });
    const handle = mask(['##', '##', '##', '##', '##', '##', '##', '##'],
      { fill: C.wood, light: C.woodLight, dark: C.woodDark, outline: C.ink });
    return compose(head.w, head.h + handle.h - 1, [[handle, 5, head.h - 1], [head, 0, 0]]);
  };

  S.craftingTable = () => sprite([
    'oooooooooooooooo',
    'oTtTtTtTTtTtTtTo',
    'otDtttDttttDtttO',
    'oTDDDDDDDDDDDDTo',
    'otttDtttDtttDtto',
    'oDDDDDDDDDDDDDDo',
    'oWwwwwwwWwwwwwwo',
    'oWwsswwwWwwhhwwo',
    'oWwsSswwWwwhHwwo',
    'oWwwsSswWwwlhwwo',
    'oWwwwsSwWwwlwwwo',
    'oWwwwwswWwwlwwwo',
    'oWwwwwwwWwwlwwwo',
    'oWwwwwwwWwwwwwwo',
    'oWWWWWWWWWWWWWWo',
    'oooooooooooooooo',
  ], {
    o: C.ink, O: C.ink, T: '#d8a86a', t: '#c08550', D: C.woodDark,
    W: C.woodDark, w: C.wood, s: C.a3, S: '#b8aea2', h: C.a2, H: C.a3, l: C.woodLight,
  });
  /** A shield with a tick: versions that are looked after. */
  S.shield = () => mask([
    '.#########.',
    '###########',
    '#######..##',
    '##..##..###',
    '###....####',
    '####..#####',
    '###########',
    '.#########.',
    '..#######..',
    '...#####...',
    '....###....',
    '.....#.....',
  ], { fill: C.brass, light: C.brassLight, dark: C.brassDark, outline: C.ink });

  /** A slime ball, w×h so it can be squashed. */
  S.ball = (w = 9, h = w, cols = {}) => {
    const inside = (x, y) => Math.hypot((x + 0.5 - w / 2) / (w / 2), (y + 0.5 - h / 2) / (h / 2)) <= 1.02;
    return bevel(w, h, inside, {
      fill: C.slime, light: C.slimeLight, dark: C.slimeDark, outline: C.slimeDeep, ...cols,
      paint: (x, y, c) => {
        const s = w >= 8 ? 2 : 1, X = Math.round(w * 0.26), Y = Math.round(h * 0.24);
        if (x >= X && x < X + s && y >= Y && y < Y + (h >= 8 ? 2 : 1)) return C.slimePale;
        return (x + 0.5) / w + (y + 0.5) / h > 1.42 ? (cols.dark || C.slimeDark) : c;
      },
    });
  };

  /** Draws the ball bouncing on `ground`, `high` pixels up at most. */
  const leap = (ctx, t, d, cx, ground, high) => {
    const spr = S.bouncing(t, d);
    draw(ctx, spr, Math.round(cx - spr.w / 2), ground - spr.h - Math.round(bounce(t) * high));
  };

  /** The ball's shadow on the ground. */
  S.shadow = () => sprite(['.sssssss.', 'sssssssss'], { s: C.w1 });

  /** How high a bouncing ball is at a moment of its loop (0..1): 0 on the ground, 1 at the top. */
  const bounce = (t) => { const p = ((t % 1) + 1) % 1; return 4 * p * (1 - p); };

  /** The ball at a moment of its loop: squashed flat on the ground, round in the air. */
  S.bouncing = (t, d = 9) => {
    const h = bounce(t);
    if (h < 0.05) return S.ball(d + (d > 6 ? 2 : 1), d - (d > 6 ? 3 : 2));
    return S.ball(d, d);
  };

  /** The Projection Lens from its side, shining to the right: a wooden box in a birch frame on an andesite foot. */
  S.lens = () => shaded([
    'bbbbbbbbbbbbbb...',
    'bbbbbbbbbbbbbbg..',
    'bbwwwwwwwwwwbbggg',
    'bbwWwwWwwWwwbbgGG',
    'bbwwwwwwwwwwbbgGG',
    'bbwwWwwWwwWwbbggg',
    'bbbbbbbbbbbbbbg..',
    'bbbbbbbbbbbbbb...',
    '...aaaaaaaa......',
    '..aaaaaaaaaa.....',
  ], {
    b: { fill: C.birch, light: C.birchLight, dark: C.birchDark },
    w: { fill: C.woodDark }, W: { fill: C.woodDeep },
    g: { fill: C.brass, light: C.brassLight, dark: C.brassDark },
    G: { fill: C.lampCore },
    a: { fill: C.a3, light: C.a4, dark: C.a2 },
  }, { flat: 'wWG' });

  // Things in the recipes, 10 or so pixels across.
  const INGOT = ['...TTTTTTT', '..LLLLLLLR', '.LLLLLLLRR', 'FFFFFFFRRR', 'FFFFFFFRR.', 'DDDDDDDR..'];
  const ingot = (top, light, fill, base, side) => shaded(INGOT, { T: { fill: top }, L: { fill: light }, F: { fill }, D: { fill: base }, R: { fill: side } }, { flat: 'TLFDR' });
  S.copperIngot = () => ingot('#ffd9bd', C.copperLight, C.copper, '#bd6238', C.copperDark);
  S.andesiteAlloy = () => ingot('#d5d8d2', C.a5, '#9a9f9a', C.a3, C.a2);

  S.redstoneLamp = () => bevel(10, 10, () => true, {
    fill: '#7a4a2a', light: '#a06a3c', dark: '#4f2c18', outline: C.ink,
    paint: (x, y, c) => {
      if (x < 1 || y < 1 || x > 8 || y > 8) return c;
      if (x === 4 || x === 5 || y === 4 || y === 5) return (x + y) % 3 ? '#8a5230' : '#6b3d22';
      return (x === 1 || x === 6 || x === 2) && (y === 1 || y === 6) ? C.lampHot : C.lamp;
    },
  });

  S.slab = () => bevel(10, 5, () => true, {
    fill: C.birch, light: C.birchLight, dark: C.birchDark, outline: C.ink,
    paint: (x, y, c) => (y === 2 ? C.birchDark : (x === 4 && y > 2) || (x === 7 && y < 2) ? C.birchDark : c),
  });

  S.shaft = () => shaded([
    '.......##.',
    '......####',
    '.....####.',
    '....####..',
    '...####...',
    '..####....',
    '.####.....',
    '####......',
    '.##.......',
  ], { '#': { fill: C.a4, light: C.a5, dark: C.a2 } });

  S.glass = () => bevel(10, 10, () => true, {
    fill: '#a9d3dc', light: '#e6f7f8', dark: '#7fb0bd', outline: C.ink,
    paint: (x, y, c) => (x === 0 || y === 0 || x === 9 || y === 9 ? c : x + y === 6 || x + y === 7 || x + y === 12 ? '#e6f7f8' : '#5f7f92'),
  });

  S.stick = () => shaded([
    '.......ww.',
    '......www.',
    '.....www..',
    '....www...',
    '...www....',
    '..www.....',
    '.www......',
    '.ww.......',
  ], { w: { fill: C.wood, light: C.woodLight, dark: C.woodDark } });

  S.whiteWool = () => bevel(10, 10, () => true, {
    fill: '#e4e2da', light: '#ffffff', dark: '#b9b5ab', outline: C.ink,
    paint: (x, y, c) => (x > 0 && y > 0 && x < 9 && y < 9 && (x * 3 + y * 5) % 7 === 0 ? '#cfcbc0' : c),
  });

  /** The Projection Screen from the front: a white cloth in a dark wooden frame. */
  S.screen = () => bevel(20, 17, () => true, {
    fill: C.woodDark, light: C.wood, dark: C.woodDeep, outline: C.ink,
    paint: (x, y, c) => (x < 2 || y < 2 || x > 17 || y > 14 ? c : (x * 3 + y * 5) % 11 === 0 ? '#d8d4c9' : '#f4f2ea'),
  });

  /** The number on a stack of six. */
  S.six = () => mask(['###', '#..', '###', '#.#', '###'], { fill: C.cream, light: C.cream, dark: C.cream, outline: C.ink });

  /** A lever, switched on, with its spark of redstone. */
  S.lever = () => shaded([
    '....RR.',
    '....RR.',
    '...ww..',
    '...ww..',
    '..ww...',
    '..ww...',
    'aaaaaa.',
    'aaaaaaa',
  ], { R: { fill: C.redstone, light: C.redstoneLight, dark: C.redstoneDark }, w: { fill: C.wood, light: C.woodLight, dark: C.woodDark }, a: { fill: C.a3, light: C.a4, dark: C.a2 } });

  /** A cogwheel seen face on, drawn straight onto the canvas so it can turn. */
  function cog(ctx, cx, cy, r, teeth, angle, col, mask_) {
    for (let y = Math.floor(cy - r - 2); y <= cy + r + 2; y++) for (let x = Math.floor(cx - r - 2); x <= cx + r + 2; x++) {
      if (mask_ && !mask_(x, y)) continue;
      const dx = x + 0.5 - cx, dy = y + 0.5 - cy, d = Math.hypot(dx, dy);
      const a = Math.atan2(dy, dx) - angle;
      const tooth = ((a / (2 * Math.PI / teeth)) % 1 + 1) % 1 < 0.52;
      const spoke = [0, Math.PI / 2].some((o) => Math.abs(Math.sin(a - o)) * d < 1.6);
      let c = null;
      if (d <= r - 2.5 && d > r - 6) c = d > r - 3.6 ? col.light : col.fill;
      else if (d > r - 2.5 && d <= r && tooth) c = col.light;
      else if (d <= r - 6 && (spoke || d < 3.4)) c = col.fill;
      if (d < 1.4) c = col.dark;
      if (c) px(ctx, x, y, c);
    }
  }

  /**
   * The Zoetrope itself, seen from a little above: twelve balls standing around
   * the rim of a turntable with a lamp in the middle. `frame` (0..11) moves
   * every place on the rim on by one picture, just as the strobe does. `filled`
   * leaves places empty, and `blur` smears the balls the way they look without a strobe:
   * that smear is `spin` degrees further around. `turn` (0..1) turns the drum itself by a place.
   */
  function turntable(ctx, cx, cy, opts = {}) {
    const { rx = 27, ry = 8.5, frame = 0, high = 11, ball = 6, lit = true, lamp = [7, 11], wall = 5, filled = () => true, blur = false, spin = 0, turn = 0 } = opts;
    const el = (x, y, ax, ay, oy = 0) => Math.hypot((x + 0.5 - cx) / ax, (y + 0.5 - cy - oy) / ay);
    const spots = Array.from({ length: 12 }, (_, k) => {
      const a = (k + 0.5) / 12 * Math.PI * 2 - Math.PI / 2;
      return { k, x: cx + Math.cos(a) * rx * 0.78, y: cy + Math.sin(a) * ry * 0.72, deep: Math.sin(a), t: (k + frame) / 12 };
    }).filter((s) => filled(s.k));
    const put = ({ x, y, deep, t }) => {
      const spr = S.bouncing(t, Math.round(ball + deep * 0.9));
      // Its shadow stays on the deck.
      for (let i = -2; i <= 2; i++) px(ctx, Math.round(x) + i, Math.round(y), C.woodDeep);
      draw(ctx, spr, Math.round(x - spr.w / 2), Math.round(y + 1 - spr.h - bounce(t) * high));
    };

    // The rim, standing over the edge of the deck.
    for (let y = Math.floor(cy - ry - 1); y <= cy + ry + wall + 1; y++) for (let x = Math.floor(cx - rx - 1); x <= cx + rx + 1; x++) {
      const top = el(x, y, rx, ry), low = el(x, y, rx, ry, wall);
      const side = Math.abs(x + 0.5 - cx) <= rx && y > cy && !(top <= 1) && low <= 1;
      if (top > 1 && !side) continue;
      const u = (x + 0.5 - cx) / rx;
      if (side) {
        const seam = Math.abs(((Math.asin(Math.max(-1, Math.min(1, u))) / (Math.PI / 6) + turn) % 1 + 1.5) % 1 - 0.5) < 0.07;
        px(ctx, x, y, seam ? C.birchDark : u < -0.45 ? C.birchLight : u < 0.5 ? C.birch : C.birchDark);
        continue;
      }
      const e = el(x, y, rx - 2.2, ry - 1.1);
      if (e > 1) { px(ctx, x, y, y < cy ? C.birchDark : C.birchLight); continue; }
      // Rings of planks, lit up around the lamp.
      const ring = Math.floor(e * 5);
      const near = lit && e < 0.62 + (BAYER4[y & 3][x & 3] / 16) * 0.25;
      px(ctx, x, y, ring % 2 ? (near ? C.wood : C.woodDark) : (near ? '#a8703f' : '#6e4529'));
    }
    // Outline.
    const at = (x, y) => el(x, y, rx, ry) <= 1 || (Math.abs(x + 0.5 - cx) <= rx && y > cy && el(x, y, rx, ry, wall) <= 1);
    for (let y = Math.floor(cy - ry - 2); y <= cy + ry + wall + 2; y++) for (let x = Math.floor(cx - rx - 2); x <= cx + rx + 2; x++) {
      if (!at(x, y) && (at(x - 1, y) || at(x + 1, y) || at(x, y - 1) || at(x, y + 1))) px(ctx, x, y, C.ink);
    }

    // Without a strobe the balls run together into one green smear.
    const smear = (from, to) => {
      for (let deg = from; deg < to; deg += 1) {
        const a = deg / 180 * Math.PI, x = Math.round(cx + Math.cos(a) * rx * 0.78 - 0.5), y = Math.round(cy + Math.sin(a) * ry * 0.72 - high * 0.55);
        const streak = (deg + spin) % 40;
        [C.slimeDeep, C.slimeLight, C.slime, C.slimeDark, C.slimeDeep].forEach((col, j) => px(ctx, x, y - 4 + j, j === 1 && streak > 22 ? C.slime : j === 2 && streak > 30 ? C.slimeDark : col));
      }
    };
    if (blur) smear(180, 360); else spots.filter((s) => s.deep < 0).sort((a, b) => a.y - b.y).forEach(put);

    // The lamp: a dark foot, a glowing band and a birch cap.
    const [lw, lh] = lamp, band = Math.round(lh * 0.5), cap_ = lw * 0.34, by = cy + 1.5;
    for (let y = Math.floor(by - lh - 3); y <= by + 3; y++) for (let x = Math.floor(cx - lw - 1); x <= cx + lw; x++) {
      const u = (x + 0.5 - cx) / lw, cap = Math.hypot(u, (y + 0.5 - (by - lh)) / cap_) <= 1;
      const low = by + cap_ * Math.sqrt(Math.max(0, 1 - u * u));
      if (cap) { px(ctx, x, y, y + 0.5 < by - lh ? C.birchLight : C.birch); continue; }
      if (Math.abs(u) > 1) { if (Math.abs(u) < 1.15 && y > by - lh && y < by) px(ctx, x, y, C.ink); continue; }
      if (y < by - lh || y > low) continue;
      const down = y - (by - lh + cap_ * Math.sqrt(1 - u * u));
      const col = down < 1 ? C.birchDark : down < band ? (lit ? (Math.abs(u) < 0.45 ? C.lampCore : Math.abs(u) < 0.8 ? C.lampHot : C.lamp) : C.a2)
        : down < band + 1 ? C.birch : (u < -0.4 ? C.wood : u < 0.5 ? C.woodDark : C.woodDeep);
      px(ctx, x, y, col);
    }

    if (blur) smear(0, 181); else spots.filter((s) => s.deep >= 0).sort((a, b) => a.y - b.y).forEach(put);
    // Little posts between the places along the front of the rim.
    for (let k = 0; k < 12; k++) {
      const a = (k + turn) / 12 * Math.PI * 2, y = cy + Math.sin(a) * ry;
      if (Math.sin(a) < -0.1) continue;
      const x = Math.round(cx + Math.cos(a) * (rx - 1.2));
      for (let j = -2; j <= 1; j++) { px(ctx, x - 1, Math.round(y) + j, C.birchLight); px(ctx, x, Math.round(y) + j, C.birchDark); }
    }
  }

  /** A light beam from a short edge to a tall one: lightens whatever is already drawn. */
  function beam(ctx, w, h, from, to, strength, mask_) {
    const at = reader(ctx, w, h);
    for (let x = from.x; x < to.x; x++) {
      const t = (x + 0.5 - from.x) / (to.x - from.x);
      const top = from.y0 + (to.y0 - from.y0) * t, low = from.y1 + (to.y1 - from.y1) * t;
      for (let y = Math.floor(top); y <= low; y++) {
        if (y < 0 || y >= h || (mask_ && !mask_(x, y))) continue;
        const edge = Math.min(y + 0.5 - top, low - y - 0.5);
        const s = strength[0] + (strength[1] - strength[0]) * t;
        const q = dither(x, y, ((s * 25) % 1 + 1) % 1, Math.floor(s * 25), Math.floor(s * 25) + 1) / 25;
        if (edge < 1 && (x + y) % 2) continue;
        px(ctx, x, y, mix(at(x, y), C.lampHot, q));
      }
    }
  }

  /** Dust in a light beam between two edges, drifting in and out of sight. There is none on the first frame. */
  function dust(ctx, from, to, count, seed, mask_) {
    const rand = rng(seed);
    for (let k = 0; k < count; k++) {
      const t = 0.1 + rand() * 0.85, up = rand(), start = 1 + Math.floor(rand() * 17), age = clock.at % 24 - start;
      const x = Math.round(from.x + (to.x - from.x) * t) + Math.floor(age / 3);
      const y = Math.round(from.y0 + (to.y0 - from.y0) * t + (from.y1 - from.y0 + (to.y1 - from.y1 - to.y0 + from.y0) * t) * up);
      if (age >= 0 && age < 6 && x < to.x && (!mask_ || mask_(x, y))) px(ctx, x, y, C.lampHot);
    }
  }

  /** A curtain: folds of cloth from x to x + w. `foot(x)` gives its lower edge. */
  function curtain(ctx, x0, w, foot, mask_, seed = 1) {
    const rand = rng(seed), folds = [];
    while (folds.length < w) { const n = 3 + Math.floor(rand() * 3); for (let i = 0; i < n; i++) folds.push(i === 0 ? 0 : i === 1 ? 3 : i === n - 1 ? 1 : 2); }
    const cols = [C.c0, C.c1, C.c2, C.c3];
    for (let i = 0; i < w; i++) {
      const low = foot(x0 + i);
      for (let y = 0; y <= low; y++) {
        if (mask_ && !mask_(x0 + i, y)) continue;
        px(ctx, x0 + i, y, y === low ? C.ink : y === low - 1 ? C.brass : y === low - 2 ? C.brassDark : cols[Math.max(0, folds[i] - (y > low - 5 ? 1 : 0))]);
      }
    }
  }

  /** A strip of pictures, the way a real zoetrope holds them: cream paper with a slot between frames. */
  function strip(ctx, x0, y0, w, h, first, mask_, frameW = 13) {
    for (let x = x0; x < x0 + w; x++) for (let y = y0; y < y0 + h; y++) {
      if (mask_ && !mask_(x, y)) continue;
      const i = (x - x0) % frameW;
      let c = y === y0 || y === y0 + h - 1 ? C.creamDim : C.cream;
      if (i === 0) c = y > y0 + 1 && y < y0 + h - 2 ? C.w2 : C.creamDim;
      else if (y === y0 + h - 3) c = C.creamDark;
      px(ctx, x, y, c);
    }
    for (let k = 0; x0 + k * frameW < x0 + w; k++) {
      const t = (k + first) / 12, spr = S.bouncing(t, 5);
      const bx = Math.round(x0 + k * frameW + 1 + (frameW - 1) / 2 - spr.w / 2), by = Math.round(y0 + h - 2 - spr.h - bounce(t) * (h - 10));
      for (let j = 0; j < spr.h; j++) for (let i = 0; i < spr.w; i++) {
        const c = spr.data[j][i];
        if (c && bx + i < x0 + w && (!mask_ || mask_(bx + i, by + j))) px(ctx, bx + i, by + j, c);
      }
    }
  }

  /** The mod icon's picture on its 32×32 grid: a slime ball leaping out of a glowing zoetrope drum. */
  S.drum = (turn = 0) => {
    const cx = 16, ty = 16, rx = 11.6, ry = 3.6, by = 25;
    // The slots pass by in front, thirty degrees apart: one pixel wide at the sides, two in the middle.
    const slots = (r, angle) => {
      const at = Array.from({ length: 12 }, (_, i) => (i * 30 + angle) * Math.PI / 180).filter((a) => Math.cos(a) > 0.2).map((a) => r * Math.sin(a));
      return (x) => at.some((s) => (Math.abs(s) < 3 ? Math.abs(x + 0.5 - cx - s) < 1 : Math.floor(s) === x - cx));
    };
    const near = slots(10.9, turn), far = slots(7.3, -turn);
    const parts = [];
    const tube = (r, a, b, k) => (X, Y) => {
      const u = (X - cx) / r;
      if (Math.abs(u) > 1) return null;
      const nz = Math.sqrt(1 - u * u), sag = k * nz;
      if (Y < a + sag || Y > b + sag) return null;
      return { z: 5 + nz, nx: u, ny: -0.1, nz };
    };
    // The foot.
    parts.push({ mat: 'andesite', group: 'foot', at: tube(6.4, by + 0.5, by + 3.4, 1.6) });
    // The wall, with a slot every thirty degrees that lets the light out.
    parts.push({ mat: 'wood', z: 2, group: 'drum', at: tube(rx, ty, by, ry), paint: (x, y, k) => {
      const u = (x + 0.5 - cx) / rx;
      const sag = ry * Math.sqrt(1 - u * u), down = y + 0.5 - ty - sag;
      if (near(x) && down > 2 && down < 6.6) return down < 3 ? C.lamp : Math.abs(x + 0.5 - cx) < 7 ? C.lampCore : C.lampHot;
      return ['#6f4a5a', '#54303f', '#3d2130', '#2a1521'][k];
    } });
    parts.push({ mat: 'brass', z: 2.4, group: 'drum', at: tube(rx + 0.3, ty - 0.2, ty + 1.5, ry) });
    parts.push({ mat: 'brass', z: 2.4, group: 'drum', at: tube(rx + 0.3, by - 1.2, by + 0.3, ry) });
    // The opening: a brass lip around the lit inside.
    parts.push({ mat: 'brass', z: 3, group: 'lip', at: (X, Y) => (Math.hypot((X - cx) / (rx + 0.3), (Y - ty) / (ry + 0.2)) > 1 ? null : { z: 6, nx: 0, ny: 0, nz: 1 }),
      paint: (x, y) => {
        const e = Math.hypot((x + 0.5 - cx) / (rx - 1.3), (y + 0.5 - ty) / (ry - 1));
        if (e > 1) return y + 0.5 < ty ? C.brassLight : C.brass;
        // The far wall with its own slots, then the lamp burning at the bottom.
        const lamp = Math.hypot((x + 0.5 - cx) / 6.5, (y + 0.5 - ty - 1.4) / 1.6);
        if (lamp < 0.62) return C.lampCore;
        if (lamp < 1) return C.lampHot;
        if (y + 0.5 < ty + 0.2) return far(x) ? C.lamp : '#54303f';
        return C.lampDim;
      } });
    const spr = solids(32, 32, parts);
    return outline(spr);
  };

  /** Rounded-rectangle frame: clears the corners and draws a 1px outline. */
  function frame(ctx, w, h, r, outlineColor, inner) {
    const inside = (x, y) => {
      if (x < 0 || y < 0 || x >= w || y >= h) return false;
      const cx = x < r ? r : x >= w - r ? w - r : x + 0.5;
      const cy = y < r ? r : y >= h - r ? h - r : y + 0.5;
      return Math.hypot(x + 0.5 - cx, y + 0.5 - cy) <= r;
    };
    for (let y = 0; y < h; y++) {
      for (let x = 0; x < w; x++) {
        if (!inside(x, y)) ctx.clearRect(x, y, 1, 1);
        else if (!inside(x - 1, y) || !inside(x + 1, y) || !inside(x, y - 1) || !inside(x, y + 1)) px(ctx, x, y, outlineColor);
        else if (inner && (!inside(x, y - 2) || !inside(x - 2, y) || !inside(x + 2, y))) px(ctx, x, y, inner);
      }
    }
    return inside;
  }

  /** The icon moves in icon.gif: this many frames, then it starts over. The first frame is icon.png. */
  const ICON_FRAMES = 24;

  /** The 32×32 mod icon: a slime ball bouncing out of a glowing zoetrope drum, on a bevelled plum tile. */
  function icon(f = 0) {
    // How far a ball is below its highest point (0..1), for a head start in its leap.
    const drop = (start) => 1 - bounce(0.5 + start + f / ICON_FRAMES);
    const W = 32, H = 32;
    const sub = canvas(W, H);
    const c = sub.getContext('2d', { willReadFrequently: true });

    rect(c, 0, 0, W, H, C.w1);
    const inside = frame(c, W, H, 3, C.ink, null);
    const inner = (x, y) => inside(x, y) && x > 0 && y > 0 && x < W - 1 && y < H - 1;
    glow(c, 16, 15, 24, [C.w2, C.w3, C.w4, C.w5], inner);
    // Light spilling up out of the drum.
    for (let y = 1; y < 18; y++) for (let x = 1; x < W - 1; x++) {
      const half = 9.5 + (17 - y) * 0.28, d = Math.abs(x + 0.5 - 16) / half;
      if (d > 1 || !inner(x, y)) continue;
      const t = (y / 17) * (1.15 - d * 0.6);
      px(c, x, y, t > 0.95 ? '#e0985a' : dither(x, y, Math.max(0, Math.min(1, t * 1.5 - 0.3)), C.w6, '#bd6f5c'));
    }

    // Its shadow, the drum, and the ball at three moments of its leap.
    const art = S.drum(90 * f / ICON_FRAMES), at = reader(c, W, H);
    for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
      if (inner(x, y) && art.data[y] && art.data[y][x]) px(c, x, y, shade(at(x, y), 0.5));
    }
    draw(c, art, -1, -1);
    const ghost = (d, fill, light, dark, line) => S.ball(d, d, { fill, light, dark, outline: line });
    const small = (start) => 8 + Math.round(4 * (drop(start) - 0.25));
    draw(c, ghost(5, C.slimeDark, C.slime, C.slimeDeep, C.ink), 2, small(-0.25));
    draw(c, ghost(5, C.slimeDark, C.slime, C.slimeDeep, C.ink), 23, small(0.25));
    // The big ball falls six pixels and lands on the lamp, where it is squashed.
    const down = Math.round(6 * drop(0)), flat = f > 10 && f < 14;
    const ball = solids(32, 32, [{ mat: 'slime', group: 'ball', at: flat
      ? (X, Y) => dome(16 + (X - 16) * 0.86, 14.6 + (Y - 14.6) * 1.2, 16, 14.6, 4.9)
      : (X, Y) => dome(X, Y - down, 16, 7.6, 4.9) }]);
    draw(c, outline(ball), -1, -1);
    [[13, 5], [14, 5], [13, 6]].forEach(([x, y]) => px(c, flat ? x - 1 : x, y + down + (flat ? 1 : 0), C.white));

    // Bevelled edge: lit along the top and left, in shadow along the bottom and right.
    frame(c, W, H, 3, C.ink, null);
    for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
      if (!inner(x, y)) continue;
      const tl = !inner(x - 1, y) || !inner(x, y - 1), br = !inner(x + 1, y) || !inner(x, y + 1);
      if (tl && !br) px(c, x, y, C.w7);
      else if (br && !tl) px(c, x, y, C.w2);
    }
    return sub;
  }

  // --------------------------------------------------------------- movement
  /** Where the loop is: frame `at` of `frames`. `show` sets it and everything that moves reads it. A PNG is frame 0. */
  const clock = { at: 0, frames: 24 };

  /** How far (0..1) something is on its way that starts over `times` times per loop. It is `phase` on the first frame. */
  function loop(times = 1, phase = 0) {
    return ((clock.at * times / clock.frames + phase) % 1 + 1) % 1;
  }

  /** A sine wave from -1 to 1 with `times` periods per loop. It is 0 on the first frame. */
  function sway(times = 1) {
    return Math.sin(2 * Math.PI * loop(times));
  }

  /** A shine that sweeps over a sprite once per loop, from the top left. */
  function glint(spr, t = loop(), keep = C.ink) {
    const at = Math.round(t * 2.2 * (spr.w + spr.h)) - 3;
    return { w: spr.w, h: spr.h, data: spr.data.map((row, y) => row.map((c, x) => (
      c && c !== keep && at > 0 && x + y >= at && x + y < at + 3 ? mix(c, '#ffffff', x + y === at + 1 ? 0.6 : 0.3) : c))) };
  }

  /** 1 while it is the turn of ingredient `i` to hop, and 0 otherwise. They go one after another. */
  function hop(i) {
    const turn = clock.at - 3 - i * 4;
    return turn >= 0 && turn < 3 ? 1 : 0;
  }

  /** Paints the art `scale` times as big into the page, and lets the renderer ask for every other frame of the loop. */
  function show(w, h, scale, paint, frames = 24, into = document.getElementById('art')) {
    const big = canvas(w * scale, h * scale), out = big.getContext('2d');
    out.imageSmoothingEnabled = false;
    into.prepend(big);
    global.FRAMES = frames;
    global.renderFrame = (at) => {
      clock.at = at;
      clock.frames = frames;
      const art = canvas(w, h);
      paint(art.getContext('2d', { willReadFrequently: true }));
      out.clearRect(0, 0, big.width, big.height);
      out.drawImage(art, 0, 0, big.width, big.height);
    };
    global.renderFrame(0);
    ready();
  }

  /** Marks the page as finished once fonts are loaded (the renderer waits on this). */
  function ready() {
    document.fonts.ready.then(() => requestAnimationFrame(() => { document.body.dataset.ready = '1'; }));
  }

  function param(name, fallback) {
    const v = new URLSearchParams(location.search).get(name);
    return v === null ? fallback : v;
  }
  global.PX = {
    C, rng, canvas, px, rect, scaled, shade, mix, reader, dither, vGradient, glow, sprite, bevel, mask, draw, compose,
    outline, shaded, spriteCanvas, S, bounce, leap, cog, turntable, beam, dust, curtain, strip, frame, icon, clock, loop, sway, glint, hop, show, ready, param,
  };
})(window);
