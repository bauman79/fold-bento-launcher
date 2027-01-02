"""Builds the places: python places.py <output folder> [name ...]   (needs numpy, trimesh, embreex)"""
import math, sys
import numpy as np
from kit import *

ROAD, LINE, PAVE = "#5b6069", "#eceae2", "#c9c5bb"


def road_cross(s, x=None, z=None, w=1.3):
    """Roads along z (at x) and along x (at z), with pavements, a dashed middle and crossings."""
    if x is not None: s.put(rbox(w + .5, .05, 9.9, .02, .4), PAVE, (x, -.01, 0))
    if z is not None: s.put(rbox(9.9, .05, w + .5, .02, .4), PAVE, (0, -.01, z))
    if x is not None: s.put(rbox(w, .03, 9.9, .01, .4), ROAD, (x, .03, 0))
    if z is not None: s.put(rbox(9.9, .03, w, .01, .4), ROAD, (0, .03, z))
    for t in np.arange(-4.6, 4.8, .62):
        if x is not None and (z is None or abs(t - z) > w * .95): s.put(pbox(.06, .012, .3), "#f0c65a", (x, .058, t))
        if z is not None and (x is None or abs(t - x) > w * .95): s.put(pbox(.3, .012, .06), "#f0c65a", (t, .058, z))
    if x is not None and z is not None:
        for k in np.linspace(-w / 2 + .12, w / 2 - .12, 6):
            s.put(pbox(.11, .012, .46), LINE, (x + k, .058, z + w * .5 + .32)); s.put(pbox(.46, .012, .11), LINE, (x + w * .5 + .32, .058, z + k))


def drive(s, at, along, seconds, phase, c, bus=False):
    s.moving(DRIVE, (at[0], .06, at[1]), along[0], along[1], seconds, phase); old = s.at; s.at = (at[0], .06, at[1], 0, 1); s.car(c, bus); s.at = old; s.done()


def clouds(s, *spots):
    for i, (x, y, z, r) in enumerate(spots): s.cloud(x, y, z, r, i + 1)


def birds(s, x, y, z, n=3, r=1.6, c="#ffffff"):
    for i in range(n):
        s.moving(FLY, (x, y + i * .22, z), r + i * .3, .35, i * .5)
        for e in (-1, 1): s.put(extrude([(0, 0), (.2, .07), (.02, .07)] if e > 0 else [(0, 0), (-.02, .07), (-.2, .07)], .07), c, (x, y + i * .22, z), 90)
        s.put(blob(.04, 1, 0, .8), c, (x, y + i * .22, z)); s.done()


def sign(s, x, y, z, w, h, c, yaw=0, glow=True, d=.07):
    s.put(rbox(w + .05, h + .05, d, .02, 9), "#2c3038", (x, y - .025, z), yaw)
    old = s.at; q = math.radians(yaw); s.put(rbox(w, h, .03, .01, 9), c, (x + math.sin(q) * d * .5, y, z + math.cos(q) * d * .5), yaw, NEON if glow else MATTE)


def seoul():
    s = Scene(); s.base("#7da857")
    # Namsan with the tower
    hill = lambda x, z: 1.75 * math.exp(-(((x + 2.9) / 1.7) ** 2 + ((z + 2.7) / 1.75) ** 2)) * (1 + .05 * math.sin(x * 4 + z * 3)) - .02
    s.put(sheet(hill, -4.9, -.3, -4.9, -.2, 30, 30), lambda x, y, z: rgb("#6c9f4c") * (.92 + .12 * math.sin(x * 3) * math.sin(z * 4)))
    g = np.random.default_rng(4)
    for _ in range(40):
        x, z = g.uniform(-4.6, -1.0), g.uniform(-4.5, -.9); y = hill(x, z)
        if .12 < y < 1.62 and math.hypot(x + 2.9, z + 2.7) > .5:
            (s.pine if g.random() < .45 else s.tree)(x, z, g.uniform(.5, .74), y - .04, *([] if g.random() < .5 else []))
    x, z, y = -2.9, -2.7, 1.7
    s.put(cyl(.42, .16, 20), "#d8d3c8", (x, y - .04, z)); s.put(cyl(.3, .22, 16), "#eef0f2", (x, y + .1, z)); s.put(cyl(.3, .07, 16), "#8db4c9", (x, y + .17, z), 0, WINDOW)
    s.put(cyl(.13, 1.5, 14, .1), "#eceae6", (x, y + .3, z))
    s.put(lathe([(0, 0), (.11, 0), (.31, .2), (.33, .26), (.33, .42), (.27, .5), (0, .5)], 20), "#f2f2f0", (x, y + 1.72, z)); s.put(lathe([(.335, .25), (.345, .27), (.345, .39), (.335, .41)], 20), "#5f92b5", (x, y + 1.72, z), 0, WINDOW)
    s.put(cyl(.17, .2, 14), "#dfe3e6", (x, y + 2.2, z)); s.put(cyl(.06, .55, 8, .045), "#e8573f", (x, y + 2.4, z)); s.put(cyl(.04, .5, 8, .025), "#f4f4f2", (x, y + 2.95, z)); s.put(cyl(.022, .4, 6, .008), "#e8573f", (x, y + 3.45, z))
    s.put(blob(.05, 1, 0), "#ff4a3a", (x, y + 3.88, z), 0, NEON); s.light((x, y + 3.88, z), "#ff3a2a", 0, .4, 1); s.light((x, y + 2.05, z), "#6fd0ff", 1.9, .85)
    # palace gate
    s.put(rbox(3.0, .05, 2.5, .02, .4), "#d8cdb8", (-2.95, 0, 2.55))
    old = s.at; s.at = (-2.95, .05, 2.35, 0, 1)
    s.put(rbox(2.5, .62, 1.05, .05), "#cfc8ba")
    for i in range(4): s.put(rbox(2.52, .012, 1.07, .004, 9), "#a9a294", (0, .12 + i * .13, 0))
    for dx, h in ((-.72, .34), (0, .42), (.72, .34)): s.put(rbox(.34, h, 1.08, .1), "#4a3a34", (dx, 0, 0))
    s.at = old
    for y, w, d, h in ((.67, 2.1, .78, .34), (1.3, 1.5, .5, .28)):
        s.hanok(-2.95, 2.35, w, d, 0, y, h, "#4a5560", .2, stone=.03)
        for dx in np.linspace(-w / 2, w / 2, 7): s.put(rbox(.14, .09, d + .22, .02), "#3f8a78", (-2.95 + dx, y + h - .05, 2.35))
    for dx in (-1.25, 1.25): s.put(rbox(.24, .5, .2, .05), "#a9a294", (-2.95 + dx, .05, 3.35)); s.put(blob(.15, 1, .12), "#bdb6a8", (-2.95 + dx, .66, 3.38))
    for dx in (-1.35, 1.35): s.put(rbox(.5, .5, .24, .03), "#d3cabb", (-2.95 + dx * 1.12, .05, 2.35)); s.put(rbox(.6, .09, .36, .03), "#4a5560", (-2.95 + dx * 1.12, .55, 2.35))
    s.light((-2.95, .55, 3.25), "#ffb25c", 2.3, .5)
    road_cross(s, .55, .55)
    # towers
    s.block(3.4, -3.6, 1.35, 1.35, 2.2, "#cfd8de", 4, 4, 7, band=True, lit=.7)
    old = s.at; s.at = (3.4, 2.2, -3.6, 0, 1)
    s.put(lathe([(0, 0), (.62, 0), (.58, 1.0), (.44, 2.0), (.26, 2.65), (.16, 2.6), (0, 2.5)], 4), "#a9cfe0", (0, 0, 0), 45, BARE)
    for i in range(9):
        r = (.62 - .012 * i * i * .5) * .98; s.put(lathe([(r + .012, .12 + i * .25), (r - .0, .24 + i * .25)], 4), "#d8eef8", (0, 0, 0), 45, WINDOW if i % 3 != 1 else BARE)
    s.at = old; s.light((3.4, 4.8, -3.6), "#ff4a3a", 0, .3, 1)
    s.block(1.95, -3.9, 1.0, 1.1, 1.9, "#e8ddcc", 3, 3, 5); s.block(1.95, -2.45, 1.05, 1.05, 1.35, "#c76b4f", 3, 3, 4, win="#a9c8d6")
    s.block(3.55, -1.55, 1.5, 1.2, 1.05, "#f0eee8", 4, 3, 2, win="#8fbad0"); s.put(rbox(.42, .22, .34, .03), "#b8bfc4", (3.2, 1.05, -1.6)); s.put(rbox(.26, .16, .26, .03), "#c9cfd3", (3.85, 1.05, -1.35))
    sign(s, 2.0, 1.45, -1.88, .5, .2, "#ff5c6c"); sign(s, 3.55, .62, -.92, .9, .2, "#3fb6ff")
    # corner shops
    for i, (x, c, a) in enumerate(((2.15, "#f2e6cf", "#e5533f"), (3.15, "#dfe8e4", "#2f8f7c"), (4.15, "#f3d9c0", "#e7a33a"))):
        s.block(x, 3.1, .92, 1.3, .95 + .28 * (i % 2), c, 2, 3, 2, lit=.8); s.put(rbox(.7, .34, .05, .02), "#ffe0a0", (x, .07, 3.76), 0, WINDOW)
        for k in range(6): s.put(rbox(.145, .03, .36, .01, 9), a if k % 2 == 0 else "#fbf6ea", (x - .365 + k * .146, .5, 3.9), 0, pitch=22)
    s.put(rbox(3.2, .05, .9, .02, .5), PAVE, (3.15, 0, 4.2)); s.light((2.6, .6, 4.1), "#ffb45a", 2.0, .5); s.light((3.9, .6, 4.1), "#ffb45a", 1.9, .45)
    for x, z in ((1.75, 1.85), (3.0, 1.85), (4.2, 1.85), (-.62, 2.2), (-.62, 3.4), (-.62, 4.4)): s.tree(x, z, .95, 0, "#f0b8c6" if z > 2 else "#e9c24f")
    s.lamp(-.45, 1.65, lit=True); s.lamp(1.55, -.65, lit=True); s.lamp(4.4, 1.55, lit=False); s.lamp(-.45, -4.2, lit=False)
    drive(s, (.24, 0), (0, 9.6), 9, .1, "#f4b32f"); drive(s, (.86, 0), (0, -9.6), 11, .55, "#e6e8ea"); drive(s, (0, .86), (9.6, 0), 12, .3, "#2f6fc4", True); drive(s, (0, .24), (-9.6, 0), 8.5, .75, "#db4a3d")
    clouds(s, (-4.2, 5.0, 2.6, .75), (2.8, 5.9, -3.2, .8), (4.6, 4.4, 1.2, .55), (-1.0, 5.6, -4.6, .7), (-5.4, 3.6, 4.4, .6)); birds(s, -1.5, 4.0, -.5)
    return s


def busan():
    s = Scene(); s.sea(-.3, c="#2f8fae")
    # land at the back
    s.put(rbox(9.9, .45, 4.6, .1, .35), "#e9d3a2", (0, -.42, -2.68)); s.put(rbox(9.9, .3, 3.5, .1, .35), "#88ab62", (0, -.2, -3.2)); s.put(rbox(9.86, .5, 4.4, .1, 1), "#b98a5a", (0, -.85, -2.78))
    hill = lambda x, z: .08 + 2.1 * math.exp(-(((x + 3.2) / 1.9) ** 2 + ((z + 4.3) / 1.6) ** 2))
    s.put(sheet(hill, -4.9, .2, -4.9, -1.75, 26, 18), "#76a052")
    cols = ["#f2b8a0", "#9fd3d6", "#f6e0a0", "#b9c9ee", "#f4f1e8", "#e88f7a", "#a9d8b0", "#f3c6d8"]; g = np.random.default_rng(2); k = 0
    for row, z in enumerate((-4.25, -3.62, -3.0, -2.4)):
        for x in np.arange(-4.5 + .12 * (row % 2), -.5, .66):
            y = hill(x, z)
            if y < .2 and row < 2: continue
            w = .54; h = .42 + .12 * g.random(); s.block(x, z, w, .5, h + .25, cols[k % 8], 2, 1, 1, y - .25, lit=.75, roof=["#e2734f", "#5b9ec9", "#dfe3e0", "#c95f55"][k % 4]); k += 1
    for x, z, h, c in ((3.9, -4.1, 4.1, "#c5d8e2"), (2.85, -4.2, 3.4, "#d8e2e6"), (3.5, -3.0, 2.7, "#b9d0dc")):
        s.block(x, z, .82, .82, h, c, 3, 3, int(h / .3), band=True, lit=.65, win="#7fb0cb")
    s.light((3.9, 4.2, -4.1), "#ff4a3a", 0, .3, 1); s.block(1.5, -3.9, 1.1, .9, 1.3, "#f4efe4", 3, 2, 3); s.block(1.9, -2.6, 1.3, .75, .75, "#e9a15a", 4, 2, 1)
    s.put(rbox(9.8, .04, .55, .015, .4), ROAD, (0, .1, -1.72))
    for x in np.arange(-4.5, 4.8, .9): s.put(pbox(.26, .01, .04), "#f0e6c8", (x, .142, -1.72))
    for x, lit in ((-3.4, True), (-.6, True), (2.3, False), (4.4, False)): s.lamp(x, -1.33, .05, .8, lit=lit)
    for i, (x, z) in enumerate(((-2.6, -.75), (-1.5, -.6), (.3, -.72), (1.5, -.62), (2.9, -.75))):
        s.put(cyl(.015, .36, 5), "#f5f1e6", (x, .02, z)); s.put(lathe([(.26, 0), (.0, .13)], 8), ["#ef6351", "#4aa3d8", "#f5c14b"][i % 3], (x, .32, z)); s.put(rbox(.16, .03, .34, .01), "#fbf8ef", (x + .25, .03, z + .08))
    # Gwangan bridge
    z = 2.15; deck = 1.05; cable = lambda x: deck + .2 + 1.55 * min((abs(abs(x) - 2.35) / 2.35) ** 0 * 1, 1) * ((1 - abs(abs(x) - 2.35) / (2.35 if abs(x) < 2.35 else 2.6)) ** 2)
    s.put(rbox(9.9, .1, .62, .03, .5), "#e6e9ec", (0, deck, z)); s.put(rbox(9.9, .12, .5, .03, .9), "#aeb6bd", (0, deck - .12, z)); s.put(rbox(9.9, .015, .44, .004, .6), "#646a72", (0, deck + .1, z))
    for x in (-2.35, 2.35):
        s.put(rbox(.62, .5, 1.0, .1), "#c8c9c6", (x, -.42, z))
        for dz in (-.33, .33): s.put(rbox(.15, 2.85, .13, .03), "#f1f3f4", (x, .05, z + dz))
        for y in (1.75, 2.72): s.put(rbox(.12, .11, .6, .02), "#f1f3f4", (x, y, z))
        s.light((x, 2.95, z), "#7ad0ff", 1.9, .55)
    for x in (-4.5, 4.5): s.put(rbox(.3, 1.4, .5, .05), "#c8c9c6", (x, -.42, z))
    for dz in (-.3, .3):
        s.put(tube([(x, cable(x), z + dz) for x in np.linspace(-4.95, 4.95, 67)], .028, 5), "#fdfdfd")
        for x in np.arange(-4.6, 4.7, .31):
            if abs(abs(x) - 2.35) > .1: s.put(tube([(x, deck + .08, z + dz), (x, cable(x), z + dz)], .009, 4), "#eef2f5")
    for i, x in enumerate(np.linspace(-4.7, 4.7, 19)): s.put(blob(.035, 1, 0), ["#7ad0ff", "#b58cff", "#ff8fc0"][i % 3], (x, deck + .14, z + .34), 0, NEON)
    for zz, sgn, c, ph in ((z - .12, 1, "#e4573d", .2), (z + .12, -1, "#f4f4f2", .6)):
        s.moving(DRIVE, (0, deck + .11, zz), 9.7 * sgn, 0, 12, ph); old = s.at; s.at = (0, deck + .11, zz, 0, .55); s.car(c); s.at = old; s.done()
    # breakwater with the lighthouse
    for x in np.arange(2.3, 4.9, .36): s.rock(x, 4.25 + .1 * math.sin(x * 9), .26, -.36, "#a7a39b")
    s.put(rbox(2.5, .24, .5, .05), "#d4d0c6", (3.55, -.24, 4.25)); s.put(lathe([(0, 0), (.25, 0), (.17, .95), (.24, 1.0), (.24, 1.06), (0, 1.06)], 14), "#e5432f", (4.3, 0, 4.25)); s.put(cyl(.12, .2, 10), "#ffe9b0", (4.3, 1.06, 4.25), 0, NEON); s.put(cone(.18, .16, 12), "#e5432f", (4.3, 1.26, 4.25)); s.light((4.3, 1.2, 4.25), "#ffd27a", 2.0, .8)
    for x, zz, yaw, c, r, ph in ((-2.9, 3.9, 20, "#3a78c2", .55, 0), (.4, 4.2, -25, "#e8573f", .46, 2), (-.3, .6, 160, "#f2c04a", .42, 4)):
        s.moving(BOB, (x, -.28, zz), .035, .22, ph, 0); old = s.at; s.at = (x, -.28, zz, yaw, 1); s.boat(c, r); s.at = old; s.done()
    clouds(s, (-4.4, 5.0, 2.2, .75), (1.2, 5.7, -3.9, .8), (4.9, 4.2, 1.6, .55), (-2.4, 5.5, -4.4, .7), (-5.3, 3.5, 4.6, .6)); birds(s, .5, 3.6, 3.2, 4, 1.5)
    return s


def jeju():
    s = Scene(); s.sea(-.34, c="#2795a6")
    edge = lambda x, z: x + z - 3.6 - .55 * math.sin((x - z) * .9) - .25 * math.sin((x - z) * 2.3)
    def land(x, z):
        m = 2.75 * math.exp(-(((x + 2.7) / 2.3) ** 2 + ((z + 2.7) / 2.3) ** 2) ** .8); r = math.hypot(x + 2.7, z + 2.7)
        if r < .55: m -= .42 * (1 - (r / .55) ** 2)
        e = -edge(x, z); return -.6 if e < -.35 else min(1, max(-.6, e * 1.5 - .1)) if e < .08 else .04 + m * min(1, e) + .02 * math.sin(x * 5) * math.sin(z * 4)
    def col(x, y, z):
        n = .06 * math.sin(x * 6 + z * 2) + .05 * math.sin(z * 9)
        if max(abs(x), abs(z)) > 4.93 and y < land(x, z) - .1: return rgb("#6b5a4c") * (1 + .15 * math.sin(y * 14 + x * 2))
        if y < .0: return rgb("#4b4a4f") * (1 + n * 3)
        if y > 2.05 + n * 3: return rgb("#f4f6f8")
        if y > 1.45 + n * 3: return rgb("#8b7a66") * (1 + n)
        if y > .75: return rgb("#4f8a4c") * (1 + n)
        return rgb("#7caa52") * (1 + n)
    s.put(sheet(land, -4.94, 4.94, -4.94, 4.94, 66, 66, -.95), col)
    gy = lambda x, z: land(x, z)
    # rape flowers
    for i in range(7):
        for j in range(9):
            x, z = 1.0 + i * .24, -4.3 + j * .24; s.put(blob(.15, 0, .12, .8), "#f7cf2e" if (i + j) % 4 else "#ffe061", (x, gy(x, z) + .05, z), 0, LEAF)
    def wall(x0, z0, x1, z1, h=.2):
        n = int(math.hypot(x1 - x0, z1 - z0) / .17)
        for i in range(n + 1):
            x, z = x0 + (x1 - x0) * i / n, z0 + (z1 - z0) * i / n
            for q in range(2): s.put(blob(.115, 0, .2, .85, True), rgb("#4b4a4d") * rng.uniform(.8, 1.25), (x + rng.uniform(-.02, .02), gy(x, z) + .06 + q * .13, z))
    wall(.72, -4.6, .72, -2.0); wall(.72, -2.0, 2.75, -2.0); wall(2.75, -2.0, 2.75, -4.6)
    s.hanok(-.55, 1.15, 1.9, 1.15, 8, .03, .5, thatch=True, stone=.1); s.hanok(-2.5, 2.35, 1.35, .95, 82, .03, .45, thatch=True, stone=.1)
    wall(-3.7, 3.5, -1.0, 3.5); wall(-3.7, 3.5, -3.7, 1.2); wall(.95, .2, .95, 1.6); s.light((-.5, .45, 2.0), "#ffb25c", 2.2, .5); s.light((-1.7, .45, 2.4), "#ffb25c", 1.9, .45)
    def harubang(x, z, yaw=40, k=1.):
        old = s.at; s.at = (x, gy(x, z) - .02, z, yaw, k); c = "#6a696c"
        s.put(blob(.25, 2, .03, 1.5), c, (0, .32, 0)); s.put(blob(.2, 2, .02, 1.1), c, (0, .76, 0)); s.put(lathe([(0, 0), (.27, 0), (.27, .05), (.19, .08), (.17, .2), (0, .25)], 14), c, (0, .86, 0))
        for e in (-1, 1): s.put(blob(.055, 1, 0), "#57565a", (e * .075, .8, .17)); s.put(blob(.075, 1, 0, .7), "#77767a", (e * .1, .34 + .1 * e, .24))
        s.put(blob(.05, 1, 0, 1.5), "#77767a", (0, .72, .2)); s.at = old
    harubang(1.7, .75, 45, 1.25); harubang(.35, 2.5, 45, 1.05)
    for i, (x, z) in enumerate(((-4.3, 1.9), (-4.35, 2.9), (-4.3, 3.9), (-3.4, 4.3), (-2.4, 4.35))):
        y = gy(x, z); s.tree(x, z, .8, y, "#3f7d3f")
        for q in range(9): a = rng.uniform(0, 6.28); s.put(blob(.055, 0, 0), "#ff8f1f", (x + .25 * math.cos(a), y + .48 + .28 * rng.random(), z + .25 * math.sin(a)))
    def palm(x, z, h=1.3):
        y = gy(x, z); p = [(x + .12 * t * t, y + h * t, z) for t in np.linspace(0, 1, 6)]; s.put(tube(p, .05, 7), "#8a6a4a"); t = p[-1]
        for k in range(8):
            a = k * .785 + .2; q = [(t[0] + math.cos(a) * r, t[1] + .1 * math.sin(r * 5) - .9 * r * r, t[2] + math.sin(a) * r) for r in np.linspace(0, .55, 6)]; g = tube(q, .045, 4); s.put(g, "#4b9a4c", mat=LEAF)
    palm(3.1, -.9); palm(3.85, -1.9, 1.5); palm(1.1, 2.0, 1.15)
    for x, z, h in ((-4.3, -.3, .8), (-3.6, .4, .7), (-.3, -4.3, .8), (.1, -3.2, .7), (-4.4, .7, .6), (-1.2, -.2, .6), (-.3, -1.2, .7)): s.pine(x, z, h, gy(x, z) - .03)
    for ph, (x, z) in enumerate(((3.95, -4.2), (3.9, -3.0))):   # wind turbines
        y = gy(x, z); H = 2.9 - ph * .5; s.put(cyl(.07, H, 10, .04), "#f4f6f7", (x, y, z), 0, BARE); s.put(rbox(.15, .15, .36, .05), "#f4f6f7", (x, y + H - .05, z + .05), 45, BARE)
        cx, cz = x + .17, z + .17
        s.moving(SPIN, (cx, y + H + .02, cz), 1.1, 2, ph * 1.1, 1)
        for k in range(3): s.put(rbox(.09, 1.0, .025, .012, 2), "#ffffff", (cx - math.sin(k * 2.0944) * .03, y + H + .02, cz), 0, BARE, roll=k * 120)
        s.put(blob(.08, 1, 0), "#e5e8ea", (cx, y + H + .02, cz), 0, BARE); s.done()
    for x, z, r in ((3.4, 1.1, .3), (2.5, 2.0, .26), (1.1, 3.55, .3), (4.4, .3, .22), (3.9, 2.4, .2), (-.2, 4.3, .24)): s.rock(x, z, r, -.45, "#46464b")
    s.moving(BOB, (3.5, -.32, 3.4), .035, .22, 0, 0); old = s.at; s.at = (3.5, -.32, 3.4, 35, 1); s.boat("#f4f1e8", .52); s.at = old; s.done()
    clouds(s, (-4.5, 4.9, 1.8, .75), (.6, 5.6, -4.0, .8), (4.9, 4.4, 1.2, .55), (-2.6, 4.4, -1.6, .55), (-5.3, 3.4, 4.5, .6)); birds(s, 3.0, 2.6, 2.6)
    return s


def hanok():
    s = Scene(); s.base("#89ab60")
    hill = lambda x, z: 1.35 * math.exp(-((z + 5.2) / 1.3) ** 2) * (1 + .3 * math.sin(x * 1.1 + 1)) + .9 * math.exp(-((x + 5.2) / 1.0) ** 2) * (1 + .25 * math.sin(z * 1.4)) - .05
    s.put(sheet(hill, -4.9, 4.9, -4.9, -2.9, 40, 12), "#6f9c4d"); s.put(sheet(hill, -4.9, -3.3, -2.95, 4.9, 10, 34), "#6f9c4d")
    g = np.random.default_rng(6)
    for _ in range(40):
        x, z = (g.uniform(-4.6, 4.6), g.uniform(-4.7, -3.9)) if g.random() < .65 else (g.uniform(-4.7, -4.1), g.uniform(-4.5, 4.5)); s.pine(x, z, g.uniform(.75, 1.25), hill(x, z) - .05, "#3c7549")
    s.put(rbox(1.0, .03, 9.9, .01, .4), "#dccaa4", (1.15, 0, 0)); s.put(rbox(4.0, .03, .8, .01, .4), "#dccaa4", (-1.1, 0, .35))
    s.hanok(-1.45, -2.0, 2.7, 1.3, 0); s.hanok(-3.0, -.9, 1.6, 1.0, 90, h=.52); s.hanok(3.3, -2.5, 2.1, 1.15, 0); s.hanok(-1.75, 2.0, 2.2, 1.2, 0, h=.58); s.hanok(3.75, -.2, 1.5, 1.0, 90, h=.52)
    def wall(x, z, l, yaw=0):
        s.put(rbox(l, .34, .14, .03), "#d9cbb0", (x, 0, z), yaw); s.put(rbox(l, .1, .15, .02), "#a89c8a", (x, .05, z), yaw); s.put(extrude([(-.17, 0), (.17, 0), (0, .14)], l + .06), "#4b525c", (x, .34, z), yaw + 90)
    wall(.5, -1.9, 2.6, 90); wall(-.5, -.42, 1.3); wall(-2.9, 3.35, 2.0); wall(.5, 2.4, 1.9, 90); wall(-.35, 3.35, 1.6); wall(1.85, -2.6, 2.2, 90)
    # pond with a pavilion
    s.put(lathe([(0, 0), (1.55, 0), (1.55, .05), (1.4, .09), (1.38, .03)], 28), "#a39a8b", (3.2, -.02, 3.0)); s.put(lathe([(0, .0), (1.4, .0), (1.4, .045), (0, .045)], 28), "#4aa0a8", (3.2, .0, 3.0), 0, WATER)
    s.put(rbox(1.0, .22, 1.0, .05), "#b9b1a4", (3.2, 0, 3.0))
    for dx in (-.36, .36):
        for dz in (-.36, .36): s.put(cyl(.045, .62, 7), "#8a3f2b", (3.2 + dx, .22, 3.0 + dz))
    s.put(rbox(.84, .08, .84, .02), "#3f8a78", (3.2, .8, 3.0)); R = .82
    roof = sheet(lambda a, b: .62 * (1 - max(abs(a), abs(b)) / R) ** 1.3 + .16 * (min(abs(a), abs(b)) / R) ** 3, -R, R, -R, R, 24, 24, -.05); s.put(roof, "#4b525c", (3.2, .88, 3.0)); s.put(blob(.08, 1, 0), "#c9b48a", (3.2, 1.52, 3.0))
    s.put(rbox(.3, .06, .9, .02), "#9a7350", (2.05, .12, 3.0), 90); s.light((3.2, .7, 3.0), "#ffb25c", 2.3, .6)
    for a, r in ((.4, 1.05), (2.0, 1.1), (3.9, 1.0), (4.6, 1.15)): s.put(cyl(.12, .02, 9), "#5fa35a", (3.2 + r * math.cos(a), .05, 3 + r * math.sin(a))); s.put(blob(.05, 1, 0), "#f5a8c4", (3.2 + r * math.cos(a), .1, 3 + r * math.sin(a)))
    for i in range(7): s.put(lathe([(0, 0), (.06, 0), (.1, .08), (.095, .17), (.06, .2), (.085, .22), (0, .25)], 10), "#7a4a35", (-3.1 + .24 * (i % 4), 0, 1.35 - .24 * (i // 4) + .9))
    for x, z, c, h in ((.0, .95, "#e8893a", 1.1), (-3.6, 1.0, "#e9b53f", 1.1), (4.4, 1.3, "#d9573a", 1.15), (1.9, 4.5, "#f0b8c6", 1.0), (-3.2, 4.3, "#6fae4e", 1.1), (-.2, 4.3, "#e9b53f", .9), (2.3, -4.0, "#d9573a", 1.0)): s.tree(x, z, h, 0, c)
    s.lamp(1.8, .9, h=.7); s.lamp(.45, 3.9, h=.7); s.light((-1.4, .5, -1.1), "#ffb25c", 2.0, .4); s.light((3.3, .5, -1.6), "#ffb25c", 1.9, .4); s.light((-1.7, .5, 2.9), "#ffb25c", 2.0, .4)
    for ph in (0, .33, .66): s.moving(SMOKE, (-2.3, 1.25, -2.5), 1.7, 7, ph); s.put(blob(.16, 1, .05), "#ffffff", (-2.3, 1.25, -2.5)); s.done()
    s.put(rbox(.2, .5, .2, .03), "#8a7a68", (-2.3, .75, -2.5))
    clouds(s, (-4.3, 4.3, 2.4, .75), (2.0, 5.0, -3.8, .8), (4.9, 3.8, 1.2, .55), (-1.8, 4.8, -4.4, .7), (-5.3, 3.2, 4.5, .6)); birds(s, .5, 3.1, 1.0)
    return s


def city():
    s = Scene(); s.base("#9fb58a"); s.put(rbox(9.9, .03, 9.9, .01, .5), "#c3bfb5", (0, -.005, 0)); road_cross(s, .9, .9, 1.5)
    s.block(-1.35, -1.35, 1.7, 1.7, 3.3, "#efe3cf", 4, 4, 8, lit=.7); s.put(rbox(.6, .3, .5, .03), "#b9bfc4", (-1.6, 3.3, -1.5)); s.put(cyl(.24, .34, 12), "#a06a4c", (-.95, 3.42, -1.0)); s.put(cone(.28, .16, 12), "#7d503a", (-.95, 3.76, -1.0))
    sign(s, -1.35, 3.52, -.62, 1.15, .42, "#ff6f8d"); [s.put(cyl(.02, .25, 5), "#333a42", (-1.35 + d, 3.3, -.66)) for d in (-.45, .45)]
    for i, c in enumerate(("#ffcf4a", "#4fd0ff", "#ff6b5a", "#8dff9a")): sign(s, -.44, 1.05 + i * .46, -.75, .3, .36, c, 90)
    s.put(rbox(1.5, .42, .05, .02), "#ffdf9c", (-1.35, .08, -.49), 0, WINDOW); s.put(rbox(.05, .42, 1.5, .02), "#ffdf9c", (-.49, .08, -1.35), 0, WINDOW)
    for k in range(9): s.put(rbox(.18, .03, .42, .01, 9), "#e5533f" if k % 2 == 0 else "#fbf6ea", (-2.07 + k * .18, .58, -.3), pitch=22); s.put(rbox(.42, .03, .18, .01, 9), "#e5533f" if k % 2 == 0 else "#fbf6ea", (-.3, .58, -2.07 + k * .18), roll=-22)
    s.light((-1.3, .55, -.05), "#ffb45a", 2.3, .6); s.light((-.05, .55, -1.5), "#ffb45a", 2.2, .5); s.light((-.3, 1.9, -.5), "#ff7fb0", 2.0, .5)
    s.block(-3.75, -1.5, 1.7, 1.5, 2.1, "#b9c7cf", 4, 3, 5, band=True); s.block(-1.5, -3.9, 1.6, 1.5, 4.1, "#9fb3c2", 4, 4, 10, band=True, win="#86b8d4"); s.block(-3.8, -3.8, 1.7, 1.7, 2.9, "#d98e6a", 4, 4, 7)
    s.light((-1.5, 4.25, -3.9), "#ff4a3a", 0, .32, 1)
    s.block(3.3, -1.4, 1.9, 1.5, 1.5, "#d9694c", 4, 3, 3); s.put(rbox(.5, .3, .4, .03), "#c9cfd3", (3.0, 1.5, -1.5)); s.block(3.6, -3.7, 1.8, 1.7, 2.5, "#f1eee6", 4, 4, 6); s.put(rbox(1.3, .36, .05, .02), "#ffdf9c", (3.3, .08, -.63), 0, WINDOW); sign(s, 3.3, .62, -.6, 1.2, .2, "#59c7ff")
    # park on the corner by the viewer
    s.put(rbox(2.9, .07, 2.9, .03, .35), "#86b95b", (3.35, 0, 3.35)); s.put(lathe([(0, 0), (.68, 0), (.68, .15), (.58, .17), (.56, .08)], 24), "#cfc9bd", (3.35, .07, 3.35)); s.put(lathe([(0, 0), (.57, 0), (.57, .1), (0, .1)], 24), "#49a7bd", (3.35, .07, 3.35), 0, WATER); s.put(cyl(.08, .4, 10, .05), "#cfc9bd", (3.35, .1, 3.35)); s.put(blob(.11, 1, 0, .6), "#bfe6ee", (3.35, .52, 3.35))
    for x, z, c in ((2.25, 2.25, "#f3b4c6"), (4.45, 2.25, "#f3b4c6"), (2.25, 4.45, "#f7c5d2"), (4.45, 4.4, "#8fc065")): s.tree(x, z, 1.05, .05, c)
    for x, z, y in ((3.35, 2.35, 0), (2.35, 3.35, 90)): s.put(rbox(.55, .05, .18, .015), "#a8754c", (x, .2, z), y); s.put(rbox(.5, .14, .12, .02), "#5a5f66", (x, .07, z), y)
    # low shops on the left
    for i, (z, c, h) in enumerate(((2.55, "#f4e2c4", 1.25), (3.55, "#9fc7bd", .95), (4.45, "#e9b08e", 1.4))):
        s.block(-1.15, z, 1.4, .88, h, c, 3, 2, 2, lit=.8); s.put(rbox(.05, .36, .6, .02), "#ffdf9c", (-.43, .07, z), 0, WINDOW); s.put(rbox(.34, .03, .76, .01), ["#3b8f7f", "#e7a33a", "#4a78c2"][i], (-.28, .5, z), roll=-20)
    s.block(-3.5, 3.4, 2.1, 2.6, 1.8, "#dfe5e6", 5, 6, 4, win="#8fbad0"); [s.bush(-3.9 + .5 * i, 2.6 + .7 * (i % 3), .2, 1.82) for i in range(4)]
    s.light((-.2, .55, 3.4), "#ffb45a", 2.2, .5); s.lamp(1.95, -.2); s.lamp(-.25, 1.98, lit=False); s.lamp(1.95, 4.6, lit=False)
    for x in (-2.6, -3.7, -4.6): s.tree(x, 1.95, .8, 0, "#7fb85a")
    for z in (-2.9, -4.2): s.tree(1.95, z, .8, 0, "#7fb85a")
    drive(s, (.54, 0), (0, 9.6), 8, .15, "#f4b32f"); drive(s, (1.26, 0), (0, -9.6), 10, .6, "#f2f2f0"); drive(s, (0, 1.26), (9.6, 0), 11, .35, "#3aa36f", True); drive(s, (0, .54), (-9.6, 0), 9, .8, "#3f74c9")
    clouds(s, (-4.2, 5.2, 2.6, .75), (2.8, 5.4, -3.2, .8), (4.7, 4.2, 1.2, .55), (-.6, 6.0, -4.6, .7), (-5.4, 3.7, 4.4, .6)); birds(s, 1.5, 3.9, 1.5)
    return s


def coast():
    s = Scene(); s.sea(-.34, c="#2a8fa8")
    edge = lambda x, z: 1.1 - x * .9 - z * .35 + .5 * math.sin(z * 1.3 + 1) + .25 * math.sin(z * 2.9)
    def land(x, z):
        e = edge(x, z); top = 1.05 + .16 * math.sin(x * 1.3) + .12 * math.sin(z * 1.1 + 2)
        return -.62 if e < -.45 else -.62 + (e + .45) * 1.1 if e < .05 else -.07 + (top + .07) * min(1, (e - .05) / .42) ** .7
    def col(x, y, z):
        n = .05 * math.sin(y * 16 + x) + .04 * math.sin(z * 7)
        if max(abs(x), abs(z)) > 4.93 and y < land(x, z) - .1: return rgb("#b0855c") * (1 + .1 * math.sin(y * 13 + x))
        return rgb("#e9d6a8") if y < .0 else rgb("#b98d62") * (1 + n) if y < .8 else rgb("#84b054") * (1 + n)
    s.put(sheet(land, -4.94, 4.94, -4.94, 4.94, 76, 76, -.98), col)
    gy = land
    # lighthouse
    x, z = -1.0, -1.6; y = gy(x, z) - .05
    s.put(cyl(.72, .16, 22), "#d9d3c6", (x, y, z)); y += .16; r = lambda t: .46 - .19 * t
    for i in range(5): s.put(lathe([(r(i / 5), i * .46), (r((i + 1) / 5), (i + 1) * .46)], 22), "#f6f3ec" if i % 2 else "#e2472f", (x, y, z))
    y += 2.3; s.put(lathe([(0, 0), (.28, 0), (.4, .06), (.4, .12), (0, .12)], 22), "#3a4048", (x, y, z))
    for k in range(12): s.put(cyl(.012, .17, 4), "#3a4048", (x + .37 * math.cos(k * .5236), y + .12, z + .37 * math.sin(k * .5236)))
    s.put(tube([(x + .37 * math.cos(a), y + .28, z + .37 * math.sin(a)) for a in np.linspace(0, 6.283, 25)], .014, 4), "#3a4048"); s.put(cyl(.2, .34, 14), "#ffe7a6", (x, y + .12, z), 0, NEON); s.put(lathe([(0, 0), (.29, 0), (.25, .08), (.05, .27), (0, .36)], 18), "#e2472f", (x, y + .46, z))
    s.light((x, y + .3, z), "#ffe2a0", 2.6, 1.0); s.moving(BEAM, (x, y + .3, z), .7)
    for e in (0, math.pi):
        V = [[0, 0, 0]]; F = []
        for k in range(9): a = k * .785398; V.append([4.9 * math.cos(e), .5 * math.sin(a), .5 * math.cos(a)])
        for k in range(1, 9): F.append([0, k, k + 1])
        V = np.array(V, float); s.put((V, np.tile([0, 1., 0], (len(V), 1)), np.array(F)), "#fff3c8", (x, y + .3, z))
    s.done()
    # the file keeps beam points relative to the pivot only through the model matrix
    def house(x, z, w, d, yaw, c="#f5f1e8", roof="#d9523b", k=1.):
        y = gy(x, z) - .03; old = s.at; s.at = (x, y, z, yaw, k); s.put(rbox(w, .62, d, .03), c); s.put(extrude([(-d / 2 - .1, 0), (d / 2 + .1, 0), (0, .52)], w + .16), roof, (0, .6, 0), 90)
        for u in (-w * .28, w * .28): s.put_side(0, d / 2, u, .2, .24, .26, "#9fc4d8", WINDOW); s.put_side(2, d / 2, u, .2, .24, .26, "#9fc4d8", WINDOW)
        s.put_side(0, d / 2, 0, .0, .22, .4, "#3f6f86", MATTE); s.put_side(1, w / 2, 0, .2, .26, .26, "#9fc4d8", WINDOW); s.put(rbox(.17, .42, .17, .02), "#c9755a", (w * .27, .8, -.12)); s.at = old
    house(-2.9, .6, 1.5, 1.0, 35); house(-3.6, -2.7, 1.2, .9, 60, "#e9eef0", "#4a7fa5"); house(-1.9, 3.3, 1.2, .9, 20, "#fbf3df", "#e08a3c")
    s.light((-2.4, 1.5, 1.3), "#ffb25c", 2.0, .45); s.light((-3.0, 1.5, -2.3), "#ffb25c", 1.9, .4); s.light((-1.6, 1.5, 4.0), "#ffb25c", 1.8, .4)
    g = np.random.default_rng(9)
    for x, z, h in ((-4.3, -4.3, 1.2), (-3.4, -4.4, 1.0), (-4.5, -3.4, 1.0), (-2.2, -4.2, 1.15), (-4.4, -1.1, 1.1), (-4.5, .0, .95), (-4.3, 2.0, 1.1), (-4.4, 3.2, 1.2), (-3.5, 4.3, 1.0), (-1.1, -4.4, 1.0), (-.2, -4.0, .9), (-2.6, -3.3, .9)): s.pine(x, z, h, gy(x, z) - .04)
    for _ in range(16): a, b = g.uniform(-4.5, 0), g.uniform(-4, 4.5); (gy(a, b) > .95) and s.bush(a, b, g.uniform(.1, .17), gy(a, b) - .03)
    for i in range(12):   # fence along the cliff
        b = -4.5 + i * .8; a = next((q for q in np.arange(4, -5, -.05) if gy(q, b) > 1.0), None)
        if a is not None: s.put(rbox(.05, .28, .05, .01), "#f3eee0", (a - .12, gy(a - .12, b) - .02, b))
    # pier
    for i in range(13): s.put(rbox(.2, .05, .7, .01), rgb("#a87a50") * rng.uniform(.88, 1.1), (1.15 + i * .22, .06, 2.1)) if 1.15 + i * .22 < 4.0 else None
    for i in range(5):
        for dz in (-.3, .3): s.put(cyl(.05, 1.0, 7), "#7d5a3d", (1.3 + i * .66, -.8, 2.1 + dz))
    s.put(rbox(.3, .26, .3, .03), "#d98a3a", (3.4, .11, 2.3)); s.put(rbox(.22, .2, .22, .03), "#4f8fb5", (3.1, .11, 1.9)); s.lamp(3.8, 1.85, .08, .8)
    for a, b, r in ((2.2, -3.6, .42), (2.8, -3.0, .28), (3.6, -4.2, .3), (2.0, -.6, .3), (2.6, -1.2, .22), (1.6, 4.3, .36), (2.3, 4.0, .22), (.9, 4.6, .3), (3.9, .2, .2)): s.rock(a, b, r, -.46, "#a58e78")
    for a, b, yaw, c, r, ph in ((3.3, 3.25, 15, "#e2472f", .5, 0), (3.9, -1.9, 120, "#f2c04a", .46, 2)):
        s.moving(BOB, (a, -.32, b), .04, .22, ph, 0); old = s.at; s.at = (a, -.32, b, yaw, 1); s.boat(c, r); s.at = old; s.done()
    clouds(s, (-4.3, 4.9, 2.4, .75), (1.6, 5.3, -3.8, .8), (4.9, 4.1, .8, .55), (-2.0, 5.9, -4.4, .7), (-5.3, 3.5, 4.5, .6)); birds(s, 2.0, 2.9, .8, 4)
    return s


def mountain():
    s = Scene(); s.base("#7ea953")
    peaks = ((-2.9, -3.1, 4.1, 1.75), (-.6, -3.9, 2.7, 1.35), (-4.2, -.9, 2.3, 1.3)); g = np.random.default_rng(12); table = g.uniform(-1, 1, (60, 60))
    def height(x, z):
        m = max(h * max(0, 1 - math.hypot(x - a, z - b) / r / 1.35) ** 1.05 for a, b, h, r in peaks); i, j = int((x + 5) * 3.5) % 60, int((z + 5) * 3.5) % 60
        return m + (.16 * table[i, j] * min(1, m) if m > .05 else 0) - .03
    V, N, F = sheet(height, -4.92, 1.9, -4.92, 1.6, 26, 26); W, M, G = facet(V, F)
    tri = W.reshape(-1, 3, 3).mean(1); C = np.array([rgb("#f5f8fb") if y > 2.0 + .3 * math.sin(x * 5 + z * 3) else rgb("#8d949e") * (1 + .1 * math.sin(x * 9 + z * 5)) if y > .55 else rgb("#7ea953") for x, y, z in tri])
    it = iter(np.repeat(C, 3, 0)); s.put((W, M, G), lambda *_: next(it))
    # cabin
    old = s.at; s.at = (.9, 0, .5, 0, 1.15)
    s.put(rbox(2.0, .2, 1.5, .04), "#a8a298"); 
    for i in range(6): s.put(rbox(1.84, .145, 1.34, .05), rgb("#9a6238") * (1 + .07 * (i % 2)), (0, .2 + i * .135, 0))
    s.put(extrude([(-.62, 0), (.62, 0), (0, .78)], 1.78), "#935c34", (0, 1.0, 0), 90)
    for e in (-1, 1):
        s.put(rbox(2.2, .1, 1.2, .03), "#6b3d28", (0, 1.3, e * .47), pitch=e * 50)
        for q in range(5): s.put(rbox(2.22, .03, .05, .01, 3), "#57301f", (0, 1.77 - q * .185, e * (.12 + q * .155)), pitch=e * 50)
    for u in (-.55, .55): s.put_side(0, .67, u, .48, .36, .34, "#9fc4d8", WINDOW); s.put_side(0, .69, u, .43, .44, .05, "#f5efe2", MATTE)
    s.put_side(0, .67, 0, .2, .32, .58, "#4b2f20", MATTE); s.put_side(1, .92, 0, .48, .4, .34, "#9fc4d8", WINDOW); s.put_side(1, .92, 0, 1.12, .28, .26, "#9fc4d8", WINDOW)
    s.put(rbox(2.1, .08, .55, .02), "#a87a50", (0, .14, .98)); [s.put(rbox(.05, .32, .05, .01), "#8a5a36", (-1.0 + i * .25, .2, 1.22)) for i in range(9) if i not in (4,)]; [s.put(rbox(.86, .05, .06, .01), "#8a5a36", (c, .5, 1.22)) for c in (-.57, .57)]
    s.put(rbox(.28, .95, .28, .03), "#8f8a84", (.55, 1.25, -.35)); s.at = old
    for ph in (0, .25, .5, .75): s.moving(SMOKE, (1.55, 2.6, .1), 1.7, 6, ph); s.put(blob(.19, 1, .05), "#ffffff", (1.55, 2.6, .1)); s.done()
    s.light((.3, .75, 1.75), "#ffab50", 2.3, .6); s.light((2.3, .8, .5), "#ffab50", 2.0, .5); s.light((1.5, .75, 1.75), "#ffab50", 1.9, .4)
    for x, z, h in ((3.4, -2.6, 1.9), (4.2, -1.9, 1.5), (2.6, -3.5, 1.7), (4.3, -3.6, 1.8), (3.5, -4.4, 1.5), (4.4, -.6, 1.3), (-2.6, 1.9, 1.7), (-3.6, 1.6, 1.5), (-3.3, 2.8, 1.9), (-4.4, 2.6, 1.5), (-4.3, 3.9, 1.7), (-2.3, 3.2, 1.2), (4.3, 3.3, 1.3), (3.6, 4.2, 1.6), (4.5, 4.4, 1.1), (1.5, -2.4, 1.3), (-1.6, .9, 1.1)): s.pine(x, z, h)
    # pond, fence, path, snowman
    s.put(lathe([(0, 0), (1.0, 0), (.98, .05), (.9, .03)], 26), "#a8a298", (-1.6, -.01, 3.1), scale=(1.15, 1, .85)); s.put(lathe([(0, 0), (.93, 0), (.93, .035), (0, .035)], 26), "#5fb0c9", (-1.6, .0, 3.1), 0, WATER, scale=(1.15, 1, .85))
    for i in range(8): s.put(cyl(.17, .05, 8), "#b9b1a4", (.9 + .25 * math.sin(i * .9), 0, 2.0 + i * .38), vary=.06)
    for i in range(11): s.put(rbox(.06, .34, .06, .01), "#f0ead9", (-.1 + i * .44, 0, 4.72)) if i != 2 else None
    for a, b in ((.0, .7), (2.7, 3.7)): s.put(rbox(b * 1.0, .05, .04, .01), "#f0ead9", (a + (.35 if a == 0 else .1), .2, 4.72))
    for a, b, r in ((3.1, 1.9, .24), (2.7, 2.2, .15), (-2.9, .5, .26), (.3, -2.0, .24)): s.rock(a, b, r)
    s.lamp(2.0, 3.2, h=.85)
    clouds(s, (-4.3, 5.2, 2.2, .75), (2.6, 5.0, -3.4, .8), (4.9, 4.2, .9, .55), (-1.2, 4.4, -1.6, .5), (-5.3, 3.6, 4.5, .6)); birds(s, 1.8, 3.9, 1.5)
    return s


ALL = dict(seoul=seoul, busan=busan, jeju=jeju, hanok=hanok, city=city, coast=coast, mountain=mountain)
if __name__ == "__main__":
    for n in sys.argv[2:] or ALL: ALL[n]().save(f"{sys.argv[1]}/{n}.bin")
