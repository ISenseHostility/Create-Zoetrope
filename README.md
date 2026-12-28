# Create: Zoetrope

A [Create](https://modrinth.com/mod/create) addon for NeoForge 1.21.1. The Zoetrope is a turntable that holds twelve
items. Spin it, switch on the strobe, and they become one looping animation. Add a Projection Lens to play that animation
on a wall.

![Two animations being projected onto walls](docs/projection.gif)

## Playing with it

1. **Place it** on top of a vertical shaft. It fills a 3x3 space, like the large water wheel.
2. **Add frames** by right-clicking the slots with any item, block, mob head or filled map. An empty hand takes a frame
   out. The drum has to be standing still.
3. **Pose them** by right-clicking a slot with a wrench. Each frame has its own height, tilt and turn. This also works
   while the drum is spinning.
4. **Spin it.** The speed of the shaft sets the frame rate, and reversing it plays the animation backwards.
5. **Power it with redstone** anywhere along the edge to turn on the strobe, or put a Projection Lens next to it.

Hold W while hovering over either block in your inventory to Ponder it.

![The same drum with the strobe off, then on](docs/demo.gif)

| Speed   | Frames per second |
|---------|-------------------|
| 16 RPM  | 3.2               |
| 32 RPM  | 6.4               |
| 64 RPM  | 12.8              |
| 128 RPM | 25.6              |

Breaking the Zoetrope keeps its frames and poses inside the item. It uses 2 SU per RPM. Goggles show the frame rate.

## Projecting it

Right-click a side of the Zoetrope with a **Projection Lens**. The lens snaps to the middle of that side, turns on the
strobe without any redstone, and plays the animation on the first solid wall it faces, up to 24 blocks away. Light passes
through glass. Up to four lenses fit around one Zoetrope.

The value panel on top of the lens sets the size of the picture, from 1x1 to 16x16 blocks. The picture starts level with
the lens and grows upwards. Goggles tell you what is wrong if nothing shows up.

## Recipes

Zoetrope:

```
        Redstone Lamp
Wooden Slab    Wooden Slab    Wooden Slab
Andesite Alloy    Shaft    Andesite Alloy
```

Projection Lens:

```
        Copper Ingot
Copper Ingot    Glass    Copper Ingot
        Andesite Alloy
```

## Limits

- It can't be moved by contraptions.
- A picture that is bigger than its wall hangs over the edges.
- Containers with items inside, such as filled shulker boxes, can't be used as frames.

## Building

Needs Java 21.

| Command                       | What it does                                     |
|-------------------------------|--------------------------------------------------|
| `./gradlew build`             | Builds the mod into `build/libs`                 |
| `./gradlew runClient`         | Starts the game with Create and the mod          |
| `./gradlew runGameTestServer` | Runs the in-game tests                           |
| `python3 tools/make_model.py` | Regenerates the 3D models after changing the script |
| `python3 tools/make_ponder.py` | Regenerates the Ponder schematics after changing the script |

Versions and the mod's name are set in `gradle.properties`.

## How the strobe works

A real zoetrope needs light that flashes in time with the drum. Copying that literally would depend on each player's
frame rate, so the renderer rounds the drum's rotation down to whole 30-degree steps instead
(`FrameLayout.drumAngle`). The drum has twelve identical sides, so after each step it looks exactly the same and
seems to stand still, while every place on the rim shows the next frame.

## Licence

[MIT](LICENSE)
