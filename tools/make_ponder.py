#!/usr/bin/env python3
"""Generates the schematics for the Ponder scenes. Run from the project root: python3 tools/make_ponder.py

The scenes themselves are in ZoetropeScenes.java, which refers to blocks here by position.
"""
import gzip
import math
import struct
from pathlib import Path

OUT = Path("src/main/resources/assets/createzoetrope/ponder")
DATA_VERSION = 4790  # Minecraft 26.1.2


def encode(value):
    """A value as its NBT type number and payload."""
    if isinstance(value, bool):
        return 1, struct.pack(">b", value)
    if isinstance(value, int):
        return 3, struct.pack(">i", value)
    if isinstance(value, str):
        raw = value.encode()
        return 8, struct.pack(">H", len(raw)) + raw
    if isinstance(value, list):
        items = [encode(v) for v in value]
        return 9, struct.pack(">bi", items[0][0] if items else 0, len(items)) + b"".join(p for _, p in items)
    out = b""
    for key, v in value.items():
        kind, payload = encode(v)
        out += bytes([kind]) + encode(key)[1] + payload
    return 10, out + b"\0"


class Schematic:
    def __init__(self, width, height, depth, plate):
        self.size, self.palette, self.blocks = [width, height, depth], [], {}
        for x in range(plate):
            for z in range(plate):
                self.put(x, 0, z, "minecraft:snow_block" if (x + z) % 2 else "minecraft:white_concrete")

    def put(self, x, y, z, name, nbt=None, /, **properties):
        # Ponder reads schematics as they are, without Minecraft's usual conversion to the running version.
        # Minecraft 26.3 renamed these keys, so both spellings are written and each version finds its own.
        state = {"Name": name, "id": name}
        if properties:
            state["Properties"] = state["properties"] = {k: str(v) for k, v in properties.items()}
        if state not in self.palette:
            self.palette.append(state)
        block = {"pos": [x, y, z], "state": self.palette.index(state)}
        if nbt:
            block["nbt"] = nbt
        self.blocks[x, y, z] = block

    def zoetrope(self, x, y, z, frames=None):
        for dx in range(3):
            for dz in range(3):
                if (dx, dz) != (1, 1):
                    self.put(x + dx - 1, y, z + dz - 1, "createzoetrope:zoetrope_edge", x=dx, z=dz)
        nbt = {"id": "createzoetrope:zoetrope"}
        if frames:
            nbt["Items"] = [{"Slot": i, "id": item, "count": 1} for i, (item, _) in enumerate(frames)]
            nbt["Poses"] = [pose for _, pose in frames]
        self.put(x, y, z, "createzoetrope:zoetrope", nbt, powered="false")

    def save(self, name):
        root = {"DataVersion": DATA_VERSION, "size": self.size, "palette": self.palette,
                "blocks": list(self.blocks.values()), "entities": []}
        OUT.mkdir(parents=True, exist_ok=True)
        # mtime=0 keeps the file identical from one run to the next
        (OUT / name).write_bytes(gzip.compress(b"\x0a\0\0" + encode(root)[1], mtime=0))
        print(name, len(self.blocks), "blocks")


def bounce():
    return [("minecraft:slime_ball", {"height": round(14 * math.sin(math.pi * i / 12))}) for i in range(12)]


intro = Schematic(5, 4, 5, plate=5)
intro.put(2, 1, 2, "create:gearbox", axis="x")
for z in (3, 4):
    intro.put(2, 1, z, "create:shaft", axis="z")
intro.zoetrope(2, 2, 2)
intro.put(0, 1, 2, "create:andesite_casing")
intro.put(0, 2, 2, "minecraft:lever", face="floor", facing="west", powered="false")
intro.save("zoetrope.nbt")

projecting = Schematic(9, 7, 9, plate=9)
projecting.put(2, 1, 4, "create:gearbox", axis="x")
for z in (5, 6, 7, 8):
    projecting.put(2, 1, z, "create:shaft", axis="z")
projecting.zoetrope(2, 2, 4, bounce())
projecting.put(4, 1, 4, "create:andesite_casing")
projecting.put(4, 2, 4, "createzoetrope:projection_lens", {"id": "createzoetrope:projection_lens", "ScrollValue": 3},
               facing="east")
for y in range(1, 7):
    for z in range(1, 8):
        projecting.put(8, y, z, "minecraft:gray_concrete")
projecting.save("projection_lens.nbt")

# The scene starts with a smaller screen, and then makes it as big as this
screening = Schematic(9, 7, 9, plate=9)
screening.put(2, 1, 4, "create:gearbox", axis="x")
for z in (5, 6, 7, 8):
    screening.put(2, 1, z, "create:shaft", axis="z")
screening.zoetrope(2, 2, 4, bounce())
screening.put(4, 1, 4, "create:andesite_casing")
screening.put(4, 2, 4, "createzoetrope:projection_lens", {"id": "createzoetrope:projection_lens", "ScrollValue": 3},
              facing="east")
for z in range(2, 7):
    screening.put(7, 1, z, "minecraft:dark_oak_planks")
for y in range(2, 7):
    for z in range(2, 7):
        joined = {"down": y > 2, "up": y < 6, "north": z > 2, "south": z < 6, "east": False, "west": False}
        screening.put(7, y, z, "createzoetrope:projection_screen", axis="x",
                      **{side: "true" if joins else "false" for side, joins in joined.items()})
screening.save("projection_screen.nbt")
