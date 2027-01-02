"""Parts for the little 3D places shown by the scenery widget. Units: the island is 10 x 10, its top at y=0.

The camera looks from (+x, +y, +z), so tall things belong at the back (-x, -z).
"""
import math, struct
import numpy as np

MATTE, WINDOW, WATER, NEON, LEAF, BARE = range(6)   # BARE: snow does not stay on it
SPIN, BOB, DRIVE, BEAM, SMOKE, FLY = 1, 2, 3, 4, 5, 6
rng = np.random.default_rng(7)


def rgb(c):
    return np.array([int(c[i:i + 2], 16) / 255 for i in (1, 3, 5)]) if isinstance(c, str) else np.asarray(c, float)


def rbox(w, h, d, b=.05, seg=.7):
    """Box with rounded edges, standing on y=0."""
    b = min(b, w / 2.01, h / 2.01, d / 2.01)
    half = np.array([w, h, d]) / 2
    def line(s):
        inner = s - b
        n = max(1, int(math.ceil(2 * inner / seg)))
        return np.concatenate([[-s], np.linspace(-inner, inner, n + 1), [s]])
    V, F = [], []
    for ax in range(3):
        u, v = (ax + 1) % 3, (ax + 2) % 3
        lu, lv = line(half[u]), line(half[v])
        for sg in (-1, 1):
            base = len(V)
            for a in lu:
                for c in lv:
                    p = np.zeros(3); p[ax] = sg * half[ax]; p[u] = a; p[v] = c; V.append(p)
            m = len(lv)
            for i in range(len(lu) - 1):
                for j in range(m - 1):
                    q = [base + i * m + j, base + (i + 1) * m + j, base + (i + 1) * m + j + 1, base + i * m + j + 1]
                    if sg < 0: q = q[::-1]
                    F += [[q[0], q[1], q[2]], [q[0], q[2], q[3]]]
    V = np.array(V); core = np.clip(V, -(half - b), half - b)
    N = V - core; N /= np.linalg.norm(N, axis=1)[:, None]
    return core + N * b + [0, h / 2, 0], N, np.array(F)


def pbox(w, h, d):
    """Plain thin box for windows and lines; its back and bottom are never seen."""
    x, z = w / 2, d / 2; V, N, F = [], [], []
    for n, q in (((0, 0, 1), ((-x, 0, z), (x, 0, z), (x, h, z), (-x, h, z))), ((1, 0, 0), ((x, 0, z), (x, 0, -z), (x, h, -z), (x, h, z))), ((-1, 0, 0), ((-x, 0, -z), (-x, 0, z), (-x, h, z), (-x, h, -z))), ((0, 1, 0), ((-x, h, z), (x, h, z), (x, h, -z), (-x, h, -z)))):
        b = len(V); V += q; N += [n] * 4; F += [[b, b + 1, b + 2], [b, b + 2, b + 3]]
    return np.array(V, float), np.array(N, float), np.array(F)


def lathe(profile, n=12, flat=False):
    """Turns (radius, y) points, listed from the bottom up, around the y axis."""
    V, N, F = [], [], []
    for (r0, y0), (r1, y1) in zip(profile, profile[1:]):
        nr, ny = (y1 - y0), -(r1 - r0); l = math.hypot(nr, ny) or 1; nr, ny = nr / l, ny / l
        for k in range(n):
            a0, a1 = 2 * math.pi * k / n, 2 * math.pi * (k + 1) / n
            m = (a0 + a1) / 2
            na = (m, m) if flat else (a0, a1)
            b = len(V)
            for r, y, a, q in ((r0, y0, a0, na[0]), (r0, y0, a1, na[1]), (r1, y1, a1, na[1]), (r1, y1, a0, na[0])):
                V.append([r * math.cos(a), y, -r * math.sin(a)]); N.append([nr * math.cos(q), ny, -nr * math.sin(q)])
            if r0 > 1e-6: F.append([b, b + 1, b + 2])
            if r1 > 1e-6: F.append([b, b + 2, b + 3])
    return np.array(V, float), np.array(N, float), np.array(F)


def cyl(r, h, n=12, top=None, b=.02, flat=False):
    t = r if top is None else top
    b = min(b, t * .4, h * .4)
    return lathe([(0, 0), (r, 0), (t, h - b), (t - b, h), (0, h)], n, flat)


def cone(r, h, n=10, flat=False):
    return lathe([(0, 0), (r, 0), (r * .98, h * .03), (.0, h)], n, flat)


def smooth(V, F):
    N = np.zeros_like(V); fn = np.cross(V[F[:, 1]] - V[F[:, 0]], V[F[:, 2]] - V[F[:, 0]])
    for k in range(3): np.add.at(N, F[:, k], fn)
    return N / np.maximum(np.linalg.norm(N, axis=1), 1e-9)[:, None]


def facet(V, F):
    W = V[F].reshape(-1, 3); fn = np.cross(W[1::3] - W[::3], W[2::3] - W[::3]); fn /= np.maximum(np.linalg.norm(fn, axis=1), 1e-9)[:, None]
    return W, np.repeat(fn, 3, 0), np.arange(len(W)).reshape(-1, 3)


def blob(r=1., sub=2, rough=.12, squash=1., flat=False, seed=None):
    import trimesh
    g = np.random.default_rng(seed if seed is not None else rng.integers(1 << 30))
    m = trimesh.creation.icosphere(subdivisions=sub); V = np.array(m.vertices); F = np.array(m.faces)
    d = np.zeros(len(V))
    for _ in range(5):
        k = g.normal(size=3) * 2.2; d += np.sin(V @ k + g.uniform(0, 6)) / 5
    V = V * (1 + rough * 2 * d)[:, None] * r; V[:, 1] *= squash
    return facet(V, F) if flat else (V, smooth(V, F), F)


def sheet(fn, x0, x1, z0, z1, nx, nz, skirt=None):
    """Height field y = fn(x, z); skirt closes its sides down to that height."""
    xs, zs = np.linspace(x0, x1, nx + 1), np.linspace(z0, z1, nz + 1)
    X, Z = np.meshgrid(xs, zs, indexing="ij"); Y = np.vectorize(fn)(X, Z).astype(float)
    V = np.stack([X, Y, Z], -1).reshape(-1, 3); m = nz + 1
    F = []
    for i in range(nx):
        for j in range(nz):
            a = i * m + j; F += [[a, a + 1, a + m + 1], [a, a + m + 1, a + m]]
    F = np.array(F); N = smooth(V, F)
    if skirt is not None:
        ring = [i * m for i in range(nx, -1, -1)] + list(range(1, m)) + [i * m + nz for i in range(1, nx + 1)] + [nx * m + j for j in range(nz - 1, -1, -1)]
        W, M, G = [], [], []
        for a, b in zip(ring, ring[1:]):
            p, q = V[a], V[b]; n = np.cross(q - p, [0, 1., 0]); l = np.linalg.norm(n)
            if l < 1e-9: continue
            n = -n / l; n = n if n @ ((p + q) / 2 * [1, 0, 1] - [(x0 + x1) / 2, 0, (z0 + z1) / 2]) > 0 else -n
            k = len(W); lo = lambda s: np.array([s[0], min(skirt, s[1]), s[2]])
            turf = lambda s, o: np.array([s[0], max(min(skirt, s[1]), s[1] - o), s[2]])   # a green rim, then soil
            for quad in ((p, q, turf(q, .12), turf(p, .12)), (turf(p, .121), turf(q, .121), lo(q), lo(p))):
                k = len(W); W += quad; M += [n] * 4; t = [[k, k + 1, k + 2], [k, k + 2, k + 3]]
                if np.cross(W[k + 1] - W[k], W[k + 2] - W[k]) @ n < 0: t = [x[::-1] for x in t]
                G += t
        F = np.concatenate([F, np.array(G) + len(V)]); V = np.concatenate([V, W]); N = np.concatenate([N, M])
    return V, N, F


def extrude(poly, d):
    """Flat shape (x, y), counter-clockwise, pulled along z and centred."""
    P = np.array(poly, float); n = len(P); V, F = [], []
    for z, o in ((d / 2, 1), (-d / 2, -1)):
        b = len(V); V += [[x, y, z] for x, y in P]
        F += [[b, b + i, b + i + 1][::o] for i in range(1, n - 1)]
    for i in range(n):
        (x0, y0), (x1, y1) = P[i], P[(i + 1) % n]; b = len(V)
        V += [[x0, y0, d / 2], [x0, y0, -d / 2], [x1, y1, -d / 2], [x1, y1, d / 2]]; F += [[b, b + 1, b + 2], [b, b + 2, b + 3]]
    return facet(np.array(V, float), np.array(F))


def tube(points, r, n=6):
    P = np.array(points, float); V, N, F = [], [], []
    for i, p in enumerate(P):
        t = P[min(i + 1, len(P) - 1)] - P[max(i - 1, 0)]; t /= np.linalg.norm(t)
        a = np.cross(t, [0, 1, 0] if abs(t[1]) < .9 else [1, 0, 0]); a /= np.linalg.norm(a); c = np.cross(t, a)
        for k in range(n):
            w = 2 * math.pi * k / n; d = a * math.cos(w) + c * math.sin(w); V.append(p + d * r); N.append(d)
    for i in range(len(P) - 1):
        for k in range(n):
            a, b = i * n + k, i * n + (k + 1) % n; F += [[a, b, b + n], [a, b + n, a + n]]
    return np.array(V), np.array(N), np.array(F)


class Scene:
    def __init__(self):
        self.parts = [dict(kind=0, pivot=(0, 0, 0), p=(0, 0, 0, 0), g=[])]; self.cur = self.parts[0]
        self.lights = []; self.at = (0, 0, 0, 0, 1)

    def moving(self, kind, pivot, *p):
        """What is put until done() moves by itself, around its pivot."""
        self.cur = dict(kind=kind, pivot=pivot, p=(list(p) + [0] * 4)[:4], g=[]); self.parts.append(self.cur)

    def done(self): self.cur = self.parts[0]

    def put(self, g, color, pos=(0, 0, 0), yaw=0, mat=MATTE, scale=1, roll=0, pitch=0, vary=0):
        V, N, F = (np.array(a) for a in g); s = np.ones(3) * scale; V = V * s; N = N / s; N /= np.maximum(np.linalg.norm(N, axis=1), 1e-9)[:, None]
        def turn(A, ang, i, j):
            c, q = math.cos(math.radians(ang)), math.sin(math.radians(ang)); B = A.copy(); B[:, i] = A[:, i] * c - A[:, j] * q; B[:, j] = A[:, i] * q + A[:, j] * c; return B
        for ang, i, j in ((pitch, 1, 2), (roll, 0, 1), (yaw, 2, 0)):
            if ang: V, N = turn(V, ang, i, j), turn(N, ang, i, j)
        V = V + pos
        ox, oy, oz, oyaw, os = self.at
        if oyaw or os != 1 or ox or oy or oz: V = turn(V * os, oyaw, 2, 0) + [ox, oy, oz]; N = turn(N, oyaw, 2, 0)
        C = np.array([color(*v) if callable(color) else color for v in V]) if callable(color) else np.tile(rgb(color), (len(V), 1))
        if callable(color): C = np.array([rgb(c) for c in C]) if C.dtype.kind in "US" else C
        if vary: C = np.clip(C * (1 + rng.uniform(-vary, vary)), 0, 1)
        self.cur["g"].append((V, N, C, np.full(len(V), mat), F))

    def light(self, pos, color="#ffb060", reach=2.2, glow=.5, kind=0):
        ox, oy, oz, oyaw, os = self.at; c, q = math.cos(math.radians(oyaw)), math.sin(math.radians(oyaw)); x, y, z = (p * os for p in pos)
        z, x = z * c - x * q, z * q + x * c
        self.lights.append((x + ox, y + oy, z + oz, *rgb(color), reach, glow, kind))

    # ---- finished things
    def pine(s, x, z, h=1.4, y=0, c="#2f6b46"):
        s.put(cyl(.07 * h, .3 * h, 7), "#6b4a33", (x, y, z))
        for i, (r, a) in enumerate(((.36, .18), (.29, .42), (.2, .66))):
            s.put(lathe([(0, 0), (r * h, 0), (r * h * .94, .03 * h), (.02, .38 * h), (0, .38 * h)], 9), rgb(c) * (1 + .12 * i), (x, y + a * h, z), rng.uniform(0, 360), LEAF, vary=.06)

    def tree(s, x, z, h=1.1, y=0, c="#6fae4e"):
        s.put(cyl(.06 * h, .5 * h, 7, .045 * h), "#7a5840", (x, y, z))
        for dx, dy, dz, r in ((0, .78, 0, .33), (.2, .62, .08, .22), (-.16, .64, .14, .23), (.02, .66, -.18, .22)):
            s.put(blob(r * h, 2 if h > 1.02 and dy > .7 else 1, .07), c, (x + dx * h, y + dy * h, z + dz * h), 0, LEAF, vary=.07)

    def bush(s, x, z, r=.2, y=0, c="#5f9a48"): s.put(blob(r, 1, .1, .8), c, (x, y + r * .5, z), 0, LEAF, vary=.1)

    def rock(s, x, z, r=.3, y=0, c="#9a948c"): s.put(blob(r, 1, .22, .75, True), c, (x, y + r * .3, z), 0, vary=.08)

    def lamp(s, x, z, y=0, h=.95, yaw=0, lit=True):
        s.put(cyl(.03, h, 6), "#3b4048", (x, y, z)); s.put(blob(.085, 1, 0), "#ffe2a8", (x, y + h + .05, z), 0, NEON)
        if lit: s.light((x, y + h + .05, z), "#ffb765", 1.9, .55)

    def car(s, c="#e4573d", bus=False):
        w, l = (.42, 1.25) if bus else (.4, .78)
        s.put(rbox(l, .2 if not bus else .46, w, .06), c, (0, .07, 0), 0, BARE)
        s.put(rbox(l * .55, .17, w * .86, .05), "#2f3c4a", (-.03, .25, 0), 0, BARE) if not bus else s.put(rbox(l * .93, .17, w * 1.02, .03), "#2f3c4a", (0, .27, 0), 0, BARE)
        for dx in (-l * .3, l * .3):
            s.put(rbox(.15, .15, w * 1.06, .06), "#23262b", (dx, .0, 0), 0, BARE)
        for dz in (-w * .3, w * .3):
            s.put(rbox(.03, .05, .08, .01), "#fff0c0", (l / 2, .15, dz), 0, NEON); s.put(rbox(.03, .05, .08, .01), "#ff3a2a", (-l / 2, .15, dz), 0, NEON)

    def block(s, x, z, w, d, h, c, nx, nz, ny, y=0, win="#9fc4d8", lit=.6, roof=None, band=False, yaw=0):
        """Building with windows on all sides; a share of them is lit at night."""
        old = s.at; s.at = (x, y, z, yaw, 1)
        s.put(rbox(w, h, d, .05, .55), c)
        top = roof or rgb(c) * .86
        for sx, sz, a, b in ((0, d / 2 - .03, w, .07), (0, -d / 2 + .03, w, .07), (w / 2 - .03, 0, .07, d), (-w / 2 + .03, 0, .07, d)): s.put(rbox(a, .12, b, .02, 2), c, (sx, h - .02, sz))
        s.put(rbox(w - .12, .04, d - .12, .01, .6), top, (0, h, 0))
        fh = (h - .35) / ny
        for side in range(4):
            n, span, off = (nx, w, d / 2) if side % 2 == 0 else (nz, d, w / 2)
            step = (span - .16) / n
            for j in range(ny):
                if band:
                    s.put_side(side, off, 0, .3 + j * fh, span - .2, fh * .52, win, WINDOW if rng.random() < lit else BARE); continue
                for i in range(n): s.put_side(side, off, -span / 2 + .08 + step * (i + .5), .3 + j * fh, step * .62, fh * .58, win, WINDOW if rng.random() < lit else BARE)
        s.at = old

    def put_side(s, side, off, u, y, w, h, c, mat, out=.02):
        p = [(u, y, off), (off, y, -u), (-u, y, -off), (-off, y, u)][side]
        s.put(pbox(w, h, .05), c, (p[0], p[1], p[2]), side * 90, mat)

    def hanok(s, x, z, w=2., d=1.3, yaw=0, y=0, h=.62, roofc="#4b525c", lift=.16, thatch=False, lit=True, stone=.16):
        old = s.at; s.at = (x, y, z, yaw, 1)
        s.put(rbox(w + .3, stone, d + .3, .04), "#b9b1a4"); b = stone
        s.put(rbox(w, h, d, .02), "#efe6d4", (0, b, 0))
        n = max(3, int(round(w / .5)) + 1)
        for i in range(n):
            px = -w / 2 + w * i / (n - 1)
            for pz in (-d / 2 - .02, d / 2 + .02): s.put(cyl(.045, h, 7), "#7b3f2a" if not thatch else "#7a5c3f", (px, b, pz))
        for i in range(n - 1):
            px = -w / 2 + w * (i + .5) / (n - 1)
            for sd in (0, 2): s.put_side(sd, d / 2, px if sd == 0 else -px, b + .1, w / (n - 1) * .68, h * .68, "#d9c59a", WINDOW if lit else MATTE)
        for sd in (1, 3): s.put_side(sd, w / 2, 0, b + .16, d * .4, h * .5, "#d9c59a", WINDOW if lit else MATTE)
        ov = .34; W, D, H = w / 2 + ov, d / 2 + ov, .55 if not thatch else .5
        nx = 30
        def top(px, pz):
            u, v = abs(px) / W, abs(pz) / D
            if thatch: return H * (1 - v ** 2.2) * (1 - .55 * u ** 3.5)
            return H * (1 - v) ** 1.28 + lift * (u ** 3) * (.35 + .65 * v) + .05 * v + .022 * math.cos(px / W * nx * math.pi / 2)
        g = sheet(top, -W, W, -D, D, nx * 2 if not thatch else 18, 8, -.07)
        # the eaves follow the lifted corners
        V = g[0]; low = V[:, 1] <= -.0699; V[low, 1] = [top(a, c) - .09 for a, c in V[low][:, [0, 2]]]
        s.put(g, roofc if not thatch else "#c9a465", (0, b + h + .02, 0))
        under = sheet(lambda a, c: top(a, c) - .09, -W, W, -D, D, 12, 8); s.put((under[0], -under[1], under[2][:, ::-1]), "#6d5140" if not thatch else "#a98850", (0, b + h + .02, 0))
        if not thatch:
            s.put(tube([(t * W * .97, H + lift * abs(t) ** 3 * .35 + .06, 0) for t in np.linspace(-1, 1, 13)], .065, 7), "#3b4149", (0, b + h + .02, 0))
            for e in (-1, 1): s.put(extrude([(-D * .72, .04), (D * .72, .04), (0, H * .9)], .03), "#e9dfca", (e * (w / 2 + .06), b + h, 0), 90)
        s.at = old

    def boat(s, c="#d9533c", r=.5):
        pts = [(-1, .32), (-.9, 0), (.7, 0), (1.15, .38)]
        V = [];
        s.put(rbox(r * 1.7, r * .36, r * .72, .12), c, (0, -.05, 0), 0, BARE); s.put(rbox(r * 1.5, .05, r * .56, .02), "#f2e8d6", (0, r * .3, 0), 0, BARE)
        s.put(rbox(r * .5, r * .42, r * .42, .04), "#f6f3ec", (-r * .2, r * .32, 0), 0, BARE); s.put(rbox(r * .52, r * .14, r * .44, .02), "#35506a", (-r * .2, r * .5, 0), 0, WINDOW)
        s.put(cyl(.02, r * 1.1, 5), "#e9e2d4", (r * .15, r * .3, 0), 0, BARE)

    def cloud(s, x, y, z, r=.6, seed=0):
        s.moving(BOB, (x, y, z), .06, .25 + .1 * (seed % 3), seed * 1.7, 1)
        for i, (dx, dy, q) in enumerate(((0, .05, .62), (.62, -.08, .45), (-.6, -.06, .48), (.25, .3, .42), (-.25, .22, .4))): s.put(blob(q * r, 2, .05, .82, seed=seed * 9 + i), "#ffffff", (x + dx * r, y + dy * r, z - dx * r * .9), 0, BARE)
        s.done()

    def base(s, top="#8fbf5a", soil="#a9764b", size=10):
        s.put(rbox(size, .3, size, .1, .32), top, (0, -.3, 0)); s.put(rbox(size - .14, .62, size - .14, .1, .9), soil, (0, -.9, 0)); s.put(rbox(size - .4, .35, size - .4, .14, 2), rgb(soil) * .78, (0, -1.2, 0))
        for _ in range(26):
            side = rng.integers(4); u = rng.uniform(-4.6, 4.6); y = rng.uniform(-.85, -.4); q = size / 2 - .07; p = [(u, y, q), (q, y, u), (u, y, -q), (-q, y, u)][side]; s.put(blob(rng.uniform(.06, .15), 1, .15, .8), rgb(soil) * rng.uniform(.75, 1.25), p)

    def sea(s, level=-.28, size=10, c="#37a6b8"):
        s.put(rbox(size, .8, size, .1, .33), c, (0, level - .8, 0), 0, WATER); s.put(rbox(size - .2, .3, size - .2, .12, 2), rgb(c) * .6, (0, level - 1.0, 0))

    # ---- file
    def save(self, path, rays=96, reach=2.6):
        from embreex.mesh_construction import TriangleMesh
        from embreex.rtcore_scene import EmbreeScene
        solid = []
        for p in self.parts:
            if p["kind"] in (0, SPIN): solid += [V[F] for V, N, C, M, F in p["g"]]
        sc = EmbreeScene(); TriangleMesh(sc, np.concatenate(solid).astype(np.float32))
        g = np.random.default_rng(3); u1, u2 = (np.arange(rays) + .5) / rays, (np.arange(rays) * .6180339) % 1
        disc = np.stack([np.sqrt(u1) * np.cos(6.28318 * u2), np.sqrt(u1) * np.sin(6.28318 * u2), np.sqrt(1 - u1)], 1)
        vb, ib, table, start, nv = [], [], [], 0, 0
        for p in self.parts:
            count = 0
            for V, N, C, M, F in p["g"]:
                ao = np.ones(len(V))
                if p["kind"] in (0, SPIN, BOB) and not (p["kind"] == BOB and p["p"][3] == 1):
                    t = np.cross(N, np.where(np.abs(N[:, 1:2]) < .9, [[0, 1., 0]], [[1., 0, 0]])); t /= np.linalg.norm(t, axis=1)[:, None]; b = np.cross(N, t)
                    D = disc[:, 0, None, None] * t + disc[:, 1, None, None] * b + disc[:, 2, None, None] * N
                    O = np.broadcast_to(V + N * .02, D.shape)
                    dist = sc.run(O.reshape(-1, 3).astype(np.float32), D.reshape(-1, 3).astype(np.float32), query="DISTANCE").reshape(rays, -1)
                    ao = np.clip(dist / reach, 0, 1).__pow__(.6).mean(0)
                a = np.zeros(len(V), dtype=[("p", "<i2", 3), ("m", "<i2"), ("n", "i1", 4), ("c", "u1", 4)])
                a["p"] = np.round(V * 2048); a["m"] = M; a["n"][:, :3] = np.round(N * 127); a["c"][:, :3] = np.round(np.clip(C, 0, 1) * 255); a["c"][:, 3] = np.round(ao * 255)
                vb.append(a.tobytes()); ib.append((F + nv).astype("<u2")); assert nv + len(V) < 65536, "too many points"; nv += len(V); count += F.size
            table.append((p["kind"], start, count, *p["pivot"], *p["p"])); start += count
        with open(path, "wb") as f:
            f.write(b"FBD1" + struct.pack("<4i", nv, start, len(table), len(self.lights)))
            for t in table: f.write(struct.pack("<3i7f", *t))
            for l in self.lights: f.write(struct.pack("<9f", *l))
            f.write(b"".join(vb)); f.write(np.concatenate([i.reshape(-1) for i in ib]).tobytes())
        print(path.split("/")[-1], nv, "points", start // 3, "triangles", len(self.lights), "lights")
