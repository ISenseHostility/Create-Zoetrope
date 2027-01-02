<div align="center">

<img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/banner.gif" alt="Create: Zoetrope. Twelve items on a spinning drum, one little movie on your wall!" width="100%">

[![Minecraft LTS: 1.20.1, 1.21.1, 26.1.2, 26.2, 26.3](https://img.shields.io/badge/Minecraft%20LTS-1.20.1%20%7C%201.21.1%20%7C%2026.1.2%20%7C%2026.2%20%7C%2026.3-dba13c?style=for-the-badge&labelColor=35172a)](#supported-versions)
[![Tests](https://img.shields.io/github/actions/workflow/status/ISenseHostility/Create-Zoetrope/build.yml?branch=latest&style=for-the-badge&label=Tests&labelColor=35172a)](https://github.com/ISenseHostility/Create-Zoetrope/actions/workflows/build.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-dba13c?style=for-the-badge&labelColor=35172a)](LICENSE)

<a href="https://www.curseforge.com/minecraft/mc-mods/create-zoetrope"><img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/badges/curseforge.png" alt="Download on CurseForge" height="40"></a>
<a href="https://www.curseforge.com/minecraft/mc-mods/create"><img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/badges/requires-create.png" alt="Requires Create" height="40"></a>
<br>
<a href="https://fabricmc.net/use/"><img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/badges/fabric.png" alt="Runs on Fabric" height="40"></a>
<a href="https://files.minecraftforge.net/"><img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/badges/forge.png" alt="Runs on Forge" height="40"></a>
<a href="https://neoforged.net/"><img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/badges/neoforge.png" alt="Runs on NeoForge" height="40"></a>
<br>
<a href="#supported-versions"><img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/badges/lts-1.20.1.png" alt="Minecraft 1.20.1, long-term support" height="40"></a>
<a href="#supported-versions"><img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/badges/lts-1.21.1.png" alt="Minecraft 1.21.1, long-term support" height="40"></a>
<a href="#supported-versions"><img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/badges/lts-26.x.png" alt="Minecraft 26.1.2 to 26.3, long-term support" height="40"></a>

[Features](#features) · [How it works](#how-it-works) · [On the big screen](#projection) · [Recipes](#recipes) · [Installation](#installation) · [Supported versions](#supported-versions) · [FAQ](#faq) · [Building](#building) · [Support](#support)

</div>

> [!NOTE]
> You are on the **`1.20.1`** branch, the long-term support (LTS) version for Minecraft 1.20.1 on Forge, NeoForge and Fabric. The newest version is on [`latest`](https://github.com/ISenseHostility/Create-Zoetrope/tree/latest).

<a name="about"></a>
<img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/headers/about.png" alt="About" width="100%">

**Create: Zoetrope** is a small addon for [Create](https://www.curseforge.com/minecraft/mc-mods/create) that lets you make your own animations out of items. The **Zoetrope** is a turntable with twelve slots. Put an item in each one, spin it with a shaft and switch on the strobe, and the blur turns into a single moving picture. Then snap a **Projection Lens** to its side and watch it on your wall.

<div align="center">
<img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/in-game/projection.gif" alt="In the game: a slime ball, a sword and a creeper head animated by a Zoetrope and projected onto a wall" width="640">
</div>

<a name="features"></a>
<img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/headers/features.png" alt="Features" width="100%">

- **🎞️ Twelve frames, any item:** items, blocks, mob heads and filled maps all work as frames. Draw twelve maps, and you have your own cartoon.
- **🔧 Pose every frame:** right-click a slot with a wrench to set its height, tilt and turn. You can do it while the drum is spinning, and see the animation change.
- **📋 Copy a whole animation's poses:** right-click a Zoetrope with Create's Clipboard, and left-click another one to give it the same poses.
- **📥 Fits in a factory:** hoppers and funnels fill the slots, and funnels take the frames out again.
- **⚙️ Runs on rotation:** the speed of the shaft is the frame rate. Turn it the other way, and the animation plays backwards.
- **💡 Redstone strobe:** without power you see a spinning blur. With it, the drum seems to stand still and the frames come to life.
- **📽️ Projection Lens:** plays the animation on any solid wall up to 24 blocks away, from 1x1 to 16x16 blocks. Up to four lenses fit around one Zoetrope.
- **🎬 Projection Screen:** a white cloth that catches the picture without a wall, and shows it on both sides. Make it as big as you like.
- **🔦 Walls, ceilings and floors:** right-click the side of a lens with a wrench to aim it up or down.
- **🌈 Colored light:** put stained glass right in front of a lens to color its light.
- **🎵 Frame signal:** a comparator next to a lens reads which frame is showing, so lamps and note blocks can play along.
- **📦 Keeps its frames:** break the Zoetrope, and the frames and their poses stay inside the item. Create's schematics keep the poses, too.
- **🥽 At home in Create:** three Ponder scenes, goggle readouts, value panels, stress and Create's own item tooltips.

<a name="how-it-works"></a>
<img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/headers/how-it-works.png" alt="How it works" width="100%">

<img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/how-it-works.png" alt="Fill it with twelve items, spin it with a shaft, strobe it with redstone, project it with a lens" width="100%">

1. **Place it** on top of a vertical shaft. It fills a 3x3 space, like the large water wheel.
2. **Add frames** by right-clicking the slots with any item. An empty hand takes a frame out. The drum has to stand still for this. Hoppers and funnels can fill the slots too, in order.
3. **Pose them** by right-clicking a slot with a wrench. For a bouncing ball, raise each frame a little more than the last, then bring them back down. To use the same poses again, copy them to another Zoetrope with a Clipboard.
4. **Spin it.** Goggles show the frame rate.
5. **Power it** with redstone anywhere along the edge to turn on the strobe.

<img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/speed.png" alt="16 RPM is 3.2 frames per second, 64 RPM is 12.8, 120 RPM is 24 and 256 RPM is 51.2" width="100%">

<div align="center">
<img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/in-game/strobe.gif" alt="In the game: the same drum with the strobe off, then on" width="560">
</div>

> [!TIP]
> Hold **W** while hovering over any of the blocks in your inventory to Ponder it.

<a name="projection"></a>
<img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/headers/projection.png" alt="On the big screen" width="100%">

Right-click a side of the Zoetrope with a **Projection Lens**. It snaps to the middle of that side, turns on the strobe without any redstone, and plays the animation on the first solid wall it faces. The light passes through glass, so you can hide the machine behind a window.

The value panel on top of the lens sets the size of the picture. The picture starts level with the lens and grows upwards. If nothing shows up, look at the lens with goggles on: they tell you what's missing.

To show the picture without a wall, hang up a **Projection Screen** in front of the lens, straight across its light. Right-click it with another one to place that one on the side you clicked, until the screen is big enough. Its bottom row goes level with the lens. The picture shows on both sides, and the right way round on each. Light that comes from the side, or from a lens aimed up or down, goes past it.

To show the picture on the ceiling or the floor instead, right-click a side of the lens with a wrench. Each click takes it from the wall to the ceiling, then the floor, and back to the wall. The middle of the picture is right above or below the lens.

Put stained glass, a block or a pane, right in front of the lens to color its light. If the lens aims up or down, the glass goes above or below it. The frames in the picture keep their own colors, and stained glass further away changes nothing.

Put a comparator next to the lens to make other things play along. Its signal is the number of the frame in the picture, from 1 to 12, the same as in the wrench screen. On a fast drum, frames can pass quicker than redstone can follow.

<a name="recipes"></a>
<img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/headers/recipes.png" alt="Recipes" width="100%">

<img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/recipes.png" alt="Zoetrope: a redstone lamp over three wooden slabs over andesite alloy, a shaft and andesite alloy. Projection Lens: glass between three copper ingots, with andesite alloy below. Six Projection Screens: three white wool between two rows of three sticks." width="100%">

- **Zoetrope:** a redstone lamp, three wooden slabs of any kind, two andesite alloy and a shaft.
- **Projection Lens:** three copper ingots, glass and an andesite alloy.
- **Projection Screen:** three white wool and six sticks make six screens.

<a name="installation"></a>
<img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/headers/installation.png" alt="Installation" width="100%">

Download the file for your Minecraft version and loader from [CurseForge](https://www.curseforge.com/minecraft/mc-mods/create-zoetrope) and put it in your `mods` folder, together with what it needs:

| Minecraft | Loader | Also needs |
| --- | --- | --- |
| 26.1.2, 26.2, 26.3 | [Fabric](https://fabricmc.net/use/) | [Create Fly](https://www.curseforge.com/minecraft/mc-mods/create-fly), [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) |
| 1.21.1 | [NeoForge](https://neoforged.net/) | [Create](https://www.curseforge.com/minecraft/mc-mods/create) 6.0.10 or newer |
| 1.20.1 | [Forge](https://files.minecraftforge.net/) or [NeoForge](https://neoforged.net/) | [Create](https://www.curseforge.com/minecraft/mc-mods/create) 6.0.8 or newer |
| 1.20.1 | [Fabric](https://fabricmc.net/use/) | [Create Fabric](https://www.curseforge.com/minecraft/mc-mods/create-fabric) 6.0.8.1 or newer, [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) |

In multiplayer, both the server and the players need it, just like Create.

<a name="supported-versions"></a>
<img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/headers/supported-versions.png" alt="Supported versions" width="100%">

Every version below is a long-term support (**LTS**) version: they all get new features and bug fixes.

| Minecraft | Branch | Fabric | Forge | NeoForge | Support |
| --- | --- | :---: | :---: | :---: | --- |
| 26.3 | [`latest`](https://github.com/ISenseHostility/Create-Zoetrope/tree/latest) | ✅ |  |  | Latest, LTS |
| 26.2 | [`latest`](https://github.com/ISenseHostility/Create-Zoetrope/tree/latest) | ✅ |  |  | LTS |
| 26.1.2 | [`latest`](https://github.com/ISenseHostility/Create-Zoetrope/tree/latest) | ✅ |  |  | LTS |
| 1.21.1 | [`1.21.1`](https://github.com/ISenseHostility/Create-Zoetrope/tree/1.21.1) |  |  | ✅ | LTS |
| 1.20.1 | [`1.20.1`](https://github.com/ISenseHostility/Create-Zoetrope/tree/1.20.1) | ✅ | ✅ | ✅ | LTS |

The gaps are versions that Create isn't out for. There is no official Create for Minecraft 26.x yet, so those files are for [Create Fly](https://www.curseforge.com/minecraft/mc-mods/create-fly), an unofficial port of Create to Fabric by ZurrTum.

<a name="faq"></a>
<img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/headers/faq.png" alt="FAQ" width="100%">

**All I see is a blur. Where's the animation?**<br>
Turn on the strobe: give any block along the edge of the Zoetrope a redstone signal, or snap a Projection Lens to its side.

**Can I show my own drawings?**<br>
Yes. Filled maps work as frames, so build or draw twelve pictures, map them, and put the maps in the slots.

**The lens is on, but there's no picture.**<br>
Look at it with goggles on. It needs a Zoetrope behind it and a solid wall or a Projection Screen within 24 blocks in front of it, or a ceiling or floor if it aims up or down. Glass and other see-through blocks let the light through.

**The picture hangs over the edge of my wall.**<br>
Pick a smaller size on the value panel on top of the lens, or build a bigger wall or screen.

**Can I copy an animation to another Zoetrope?**<br>
Its poses, yes. Right-click the first Zoetrope with Create's Clipboard, then left-click the second one. The items aren't copied, so put your own in the slots.

**Do schematics copy an animation?**<br>
Only its poses. The items are left out, so put those in yourself.

**Can a machine change the frames?**<br>
Yes, while the drum stands still. Hoppers and funnels put items in the first empty slot, one in each. Funnels at the sides or on top take them out again, and the poses stay. A hopper underneath takes nothing out. Hold Shift to place a hopper or funnel against the Zoetrope, or it goes in as a frame.

**Which items can't be frames?**<br>
Only containers with something in them, like a filled shulker box, bundle, package or toolbox. That way nobody can nest them without end. A Clipboard can't be put in by hand either, because it copies the poses instead.

**Can I move it with a contraption?**<br>
No. The Zoetrope stays where you build it.

**How much stress does it use?**<br>
2 SU for every RPM, so 32 SU at 16 RPM.

**How does the strobe work?**<br>
A real zoetrope needs a light that flashes in time with the drum. Copying that would depend on everyone's frame rate, so the mod turns the drum in whole steps of 30 degrees instead. The drum looks the same after every step, so it seems to stand still, while each place on the rim shows the next frame.

<a name="building"></a>
<img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/headers/building.png" alt="Building from source" width="100%">

You need Java 21 to run Gradle. The mod itself is built for Java 17, which Gradle downloads if you don't have it.

| Command | What it does |
| --- | --- |
| `./gradlew build` | Builds both loaders, into `forge/build/libs` and `fabric/build/libs` |
| `./gradlew :forge:runClient` or `:fabric:runClient` | Starts the game with Create and the mod |
| `./gradlew :forge:runGameTestServer` or `:fabric:runGameTestServer` | Runs the in-game tests |
| `./gradlew :forge:runGameTestServer -Pneoforge` | Runs them on NeoForge, which uses the Forge file on 1.20.1 |
| `python3 tools/make_model.py` | Builds the 3D models again after changing the script |
| `python3 tools/make_ponder.py` | Builds the Ponder schematics again after changing the script |

Most of the code is in [`common/`](common). [`forge/`](forge) and [`fabric/`](fabric) hold what differs between the loaders.

**Branches:** [`latest`](https://github.com/ISenseHostility/Create-Zoetrope/tree/latest) builds Minecraft 26.x for Fabric, [`1.21.1`](https://github.com/ISenseHostility/Create-Zoetrope/tree/1.21.1) builds NeoForge, and [`1.20.1`](https://github.com/ISenseHostility/Create-Zoetrope/tree/1.20.1) builds Forge and Fabric.

<a name="support"></a>
<img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/headers/support.png" alt="Support" width="100%">

Found a bug, or have an idea? Open an [issue](https://github.com/ISenseHostility/Create-Zoetrope/issues). For a bug, please include your Minecraft, loader and Create versions, and your `latest.log`.

Create: Zoetrope is a fan-made addon. It isn't made or endorsed by the Create team or Mojang.

<img src="https://raw.githubusercontent.com/ISenseHostility/Create-Zoetrope/latest/branding/footer.png" alt="Keep it spinning. Psst: every blank wall is a cinema." width="100%">

<div align="center">

© 2026 ISenseHostility, under the [MIT License](LICENSE)

</div>
