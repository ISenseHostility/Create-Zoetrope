#!/usr/bin/env python3
"""Generates the zoetrope OBJ models. Run from the project root: python3 tools/make_model.py

All sizes are in pixels (16 to a block), with the turntable's centre at x=8, z=8. The shape has
12-fold symmetry, which matters: the strobe turns the drum 30 degrees at a time, so the drum has to
look identical after each step or it would appear to jitter.
"""
import math
from pathlib import Path

OUT = Path("common/src/main/resources/assets/createzoetrope/models/block/zoetrope")
SIDES = 12
STEP = 360 / SIDES


def at(radius, degrees, y):
    """A point at an angle around the centre. 0 degrees is south (+Z), matching the game code."""
    a = math.radians(degrees)
    return (8 + radius * math.sin(a), y, 8 + radius * math.cos(a))


class Obj:
    def __init__(self):
        self.lines, self.nv, self.nt, self.nn, self.mat = [], 0, 0, 0, None

    def quad(self, mat, pts, uvs):
        """Adds a quad. Points run counter-clockwise seen from outside; UVs are in texture pixels."""
        a, b, d = pts[0], pts[1], pts[3]
        u = [b[i] - a[i] for i in range(3)]
        v = [d[i] - a[i] for i in range(3)]
        n = [u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0]]
        size = math.sqrt(sum(c * c for c in n))
        for p in pts:
            self.lines.append("v %.5f %.5f %.5f" % tuple(c / 16 for c in p))
        for s, t in uvs:
            assert -1e-6 <= s <= 16 + 1e-6 and -1e-6 <= t <= 16 + 1e-6, (mat, s, t)
            self.lines.append("vt %.5f %.5f" % (s / 16, t / 16))
        self.lines.append("vn %.5f %.5f %.5f" % tuple(c / size for c in n))
        if mat != self.mat:
            self.lines.append(f"usemtl {mat}")
            self.mat = mat
        self.nn += 1
        self.lines.append("f " + " ".join(f"{self.nv + i}/{self.nt + i}/{self.nn}" for i in range(1, 5)))
        self.nv += 4
        self.nt += 4

    def wall(self, mat, radius, y0, y1, v0=0.0, inward=False):
        """The upright faces of a 12-sided prism."""
        half = radius * math.sin(math.radians(STEP / 2))
        for k in range(SIDES):
            left, right = k * STEP - STEP / 2, k * STEP + STEP / 2
            if inward:
                left, right = right, left
            h = y1 - y0
            self.quad(mat, [at(radius, left, y1), at(radius, left, y0), at(radius, right, y0), at(radius, right, y1)],
                      [(8 - half, v0), (8 - half, v0 + h), (8 + half, v0 + h), (8 + half, v0)])

    def ring(self, mat, r0, r1, y, up=True, v0=0.0):
        """A flat 12-sided ring, or a full disc when r0 is 0. Split so UVs stay inside one texture."""
        bands = max(1, math.ceil((r1 - r0) / 16))
        s = math.sin(math.radians(STEP / 2))
        for b in range(bands):
            a, c = r0 + (r1 - r0) * b / bands, r0 + (r1 - r0) * (b + 1) / bands
            for k in range(SIDES):
                left, right = k * STEP - STEP / 2, k * STEP + STEP / 2
                if a == 0:  # a wedge down to the middle: nudge the inner edge so it stays a quad
                    a = 0.01
                pts = [at(a, left, y), at(c, left, y), at(c, right, y), at(a, right, y)]
                uvs = [(8 - a * s, v0), (8 - c * s, v0 + c - a), (8 + c * s, v0 + c - a), (8 + a * s, v0)]
                if not up:
                    pts, uvs = pts[::-1], uvs[::-1]
                self.quad(mat, pts, uvs)

    def post(self, mat, radius, degrees, width, depth, y0, y1, u=4.0, v=4.0):
        """A small upright block sitting at an angle around the rim."""
        a = math.radians(degrees)
        out, side = (math.sin(a), math.cos(a)), (math.cos(a), -math.sin(a))

        def p(s, d, y):
            return (8 + out[0] * (radius + d) + side[0] * s, y, 8 + out[1] * (radius + d) + side[1] * s)

        w, d, h = width / 2, depth / 2, y1 - y0
        corners = [(-w, d), (w, d), (w, -d), (-w, -d)]
        for i in range(4):
            (s0, d0), (s1, d1) = corners[i], corners[(i + 1) % 4]
            length = width if i % 2 == 0 else depth
            self.quad(mat, [p(s0, d0, y1), p(s0, d0, y0), p(s1, d1, y0), p(s1, d1, y1)],
                      [(u, v), (u, v + h), (u + length, v + h), (u + length, v)])
        self.quad(mat, [p(-w, -d, y1), p(-w, d, y1), p(w, d, y1), p(w, -d, y1)],
                  [(u, v), (u, v + depth), (u + width, v + depth), (u + width, v)])

    def save(self, name):
        (OUT / name).write_text("mtllib zoetrope.mtl\no zoetrope\n" + "\n".join(self.lines) + "\n")
        print(name, self.nn, "quads")


def drum(o):
    # hub under the deck, where the shaft goes in
    o.wall("metal", 6, 1, 3, v0=6)
    o.ring("metal", 0, 6, 1, up=False, v0=5)
    # deck
    o.ring("deck", 7, 21, 5)
    o.ring("deck_under", 5, 22, 3, up=False)
    # brass rim: slightly proud of the deck
    o.wall("brass", 22.5, 2.5, 6, v0=4)
    o.wall("brass", 21, 5, 6, v0=4, inward=True)
    o.ring("brass", 21, 22.5, 6, v0=5)
    o.ring("brass", 21, 22.5, 2.5, up=False, v0=5)
    o.wall("brass", 21, 2.5, 3, v0=4, inward=True)
    # one post between each pair of frames
    for k in range(SIDES):
        o.post("brass", 20.9, k * STEP + STEP / 2, 1.5, 1.8, 5, 8.5)
    # centre pillar: a dark backdrop, so the far frames do not distract from the near ones
    o.wall("pillar", 7, 5, 12, v0=2)
    o.ring("brass", 7, 7.75, 12, up=False, v0=5)
    o.wall("brass", 7.75, 12, 12.75, v0=4)
    o.ring("brass", 7, 7.75, 12.75, v0=5)
    o.wall("brass", 7.75, 14.75, 16, v0=4)
    o.ring("brass", 7, 7.75, 14.75, up=False, v0=5)
    o.ring("brass", 0, 7.75, 16, v0=3)


def lamp(o):
    o.wall("lamp", 7.25, 12.75, 14.75, v0=7)


def shaft(o):
    for k in range(4):
        a = k * 90 + 45
        r = 2 * math.sqrt(2)
        o.quad("axis", [at(r, a - 90, 1), at(r, a - 90, 0), at(r, a, 0), at(r, a, 1)],
               [(6, 0), (6, 1), (10, 1), (10, 0)])


OUT.mkdir(parents=True, exist_ok=True)
(OUT / "zoetrope.mtl").write_text("".join(
    f"newmtl {m}\nmap_Kd #{m}\n\n" for m in ("metal", "deck", "deck_under", "brass", "pillar", "lamp", "axis")))
body = Obj(); drum(body); body.save("drum.obj")
glow = Obj(); lamp(glow); glow.save("lamp.obj")
item = Obj(); drum(item); lamp(item); shaft(item); item.save("item.obj")
