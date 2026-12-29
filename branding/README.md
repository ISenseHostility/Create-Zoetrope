<img src="logo.gif" alt="Create: Zoetrope" width="520">

# Branding

The logo, banners, diagrams, section headers and badges for Create: Zoetrope. They are all drawn in code, from the HTML
pages in [`src/`](src), and rendered with Chromium, so they stay crisp and can be rendered again when something changes.

## Assets

| File | Size | Used for |
| --- | --- | --- |
| [`icon.png`](icon.png) | 512 × 512 | Project avatar on CurseForge |
| [`icon.gif`](icon.gif) | 512 × 512 | The same icon, animated. Its first frame is `icon.png` |
| [`logo.gif`](logo.gif) | 1289 × 300 | Icon and wordmark, transparent background |
| [`banner.gif`](banner.gif) | 1600 × 512 | Animated banner at the top of the README and the CurseForge page. Twelve frames, of course |
| [`banner.png`](banner.png) | 1600 × 512 | The same banner, standing still |
| [`how-it-works.gif`](how-it-works.gif) | 1600 × 464 | The four steps |
| [`speed.gif`](speed.gif) | 1600 × 336 | From RPM to frames per second |
| [`recipes.gif`](recipes.gif) | 1600 × 496 | Both crafting recipes |
| [`footer.gif`](footer.gif) | 1600 × 208 | Closing banner |
| [`headers/`](headers) | 1600 × 160 | Section headers |
| [`badges/`](badges) | 80 px high | Download, loader, LTS and dependency badges. Show them at `height="40"` |
| [`in-game/`](in-game) | 480 × 360 | Clips recorded in the game |
| [`../src/main/resources/createzoetrope.png`](../src/main/resources/createzoetrope.png) | 256 × 256 | The mod icon in the game. The `1.21.1` and `1.20.1` branches have a copy |

Every GIF has a PNG of the same name next to it, for places that don't show GIFs. It is the first frame, except for the
banner. Don't delete the PNGs, because older versions of the CurseForge page load them.

The badges are rendered at twice their display size, so they stay sharp on high-density screens.

## Where they're used

- [`README.md`](../README.md) uses relative paths.
- [`curseforge.html`](../curseforge.html), and the READMEs of the other branches, load the images from
  `https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/…`, so changes show up there once
  they are on the `latest` branch.

## Rendering

```bash
cd branding
npm install
npx playwright install chromium
npm run render              # everything
npm run render -- headers/  # only outputs whose path contains "headers/"
npm run render -- .gif      # only what moves
```

[`render.js`](render.js) lists every output. To add a section header or badge, add a line to its `headers` or `badges`
list and render again.

| Source | What it draws |
| --- | --- |
| [`src/lib/pixel.js`](src/lib/pixel.js) | Palette, sprites (slime ball, lens, Zoetrope, curtains, icons) and helpers for movement, dithering, glows, light beams and frames. The 32 × 32 mod icon is `PX.icon()` |
| [`src/lib/base.css`](src/lib/base.css) | Fonts, the wordmark style and chips |
| [`src/banner.html`](src/banner.html) | The banner (200 × 64 pixel scene at 8×), `?frame=0` to `11` |
| [`src/header.html`](src/header.html) | Section headers, `?title=…&icon=…` |
| [`src/badge.html`](src/badge.html) | Badges, `?kind=platform\|loader\|lts\|requires` |
| [`src/how-it-works.html`](src/how-it-works.html), [`src/speed.html`](src/speed.html), [`src/recipes.html`](src/recipes.html) | The diagrams |
| [`src/icon.html`](src/icon.html), [`src/logo.html`](src/logo.html), [`src/footer.html`](src/footer.html) | The rest |

## Movement

A page that moves hands its drawing to `show` in [`pixel.js`](src/lib/pixel.js), which draws one frame at a time. `clock`
holds the current frame, and everything that moves reads it, mostly through `loop` and `sway`. A frame takes 80 ms. The
banner and the icon are older, and get their frame from the address.

- The first frame has to be the picture without any movement, because it is also the PNG.
- At the end of the loop, everything has to be back in its place.
- To add movement to a page, list it with `moving` in [`render.js`](render.js).

## Palette

| Colour | Hex | Used for |
| --- | --- | --- |
| Ink | `#160a12` | Outlines |
| Plum | `#35172a` `#5b2844` `#8f4763` | Panels, walls, badges |
| Brass | `#dba13c` `#ffd978` | Wordmark, icons |
| Cream | `#f4e4c1` | Text, paper |
| Lamplight | `#ffc65c` `#ffe9a6` | Lamps, light beams |
| Slime | `#74c05a` | The ball |
| Curtain | `#a02938` | Curtains |

## Credits

- Fonts: Jersey 10, Silkscreen and Pixelify Sans, under the SIL Open Font License ([`src/fonts/OFL.txt`](src/fonts/OFL.txt)).
- CurseForge and GitHub glyphs: [Simple Icons](https://simpleicons.org) (CC0).
- Everything else is drawn for this mod, under its [MIT License](../LICENSE). No Minecraft or Create textures are used,
  apart from what is visible in the clips in `in-game/`.
