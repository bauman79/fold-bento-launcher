"""Builds mori_b4/turns.webp and turns.f16 from four photographs of the same face: turned left, turned right, reading,
head tilted.

  python3 tools/mori/turns.py <folder with left.png right.png down.png tilt.png>

Each photograph shows the square x 40..990, y 0..950 of neutral.png. turns.f16 says where every point of that square
goes in the photograph; the shader moves the face along it while the photograph fades in. Needs numpy, opencv, pillow.
"""
import sys, pathlib
import numpy as np, cv2
from PIL import Image

N, CELLS, X0 = 950, 119, 40
art = pathlib.Path(__file__).resolve().parents[2] / "app/src/main/assets/mori_b4"
base = np.array(Image.open(art / "neutral.png").convert("RGB"))[0:N, X0:X0 + N]
Y, X = np.mgrid[0:N, 0:N].astype(np.float32)


def ease(a, b, x): x = np.clip((x - a) / (b - a), 0, 1); return x * x * (3 - 2 * x)


def outline(i):
    """Hair against the wall as a soft step: single strands differ from picture to picture, the outline must not."""
    dark = (cv2.cvtColor(i, cv2.COLOR_RGB2GRAY) < 120).astype(np.uint8)
    dark = cv2.morphologyEx(dark, cv2.MORPH_OPEN, np.ones((9, 9)))
    return cv2.GaussianBlur(dark * 255, (0, 0), 9)


def grey(i): return cv2.createCLAHE(2, (8, 8)).apply(cv2.cvtColor(i, cv2.COLOR_RGB2GRAY))


def turned(a, b):
    """The plain rotation and shift between two pictures; a tilted head moves too far for the fine search alone."""
    s = cv2.SIFT_create(4000)
    (pa, da), (pb, db) = (s.detectAndCompute(grey(i)[150:780, 250:760], None) for i in (a, b))
    good = [m for m, n in cv2.BFMatcher().knnMatch(da, db, k=2) if m.distance < .75 * n.distance]
    shift = np.float32([250, 150])
    m, _ = cv2.estimateAffinePartial2D(np.float32([pa[g.queryIdx].pt for g in good]) + shift, np.float32([pb[g.trainIdx].pt for g in good]) + shift, ransacReprojThreshold=6)
    return m


def flow(a, b):
    m = turned(a, b)
    if abs(m[1, 0]) < .05: return fine(a, b)
    go = np.stack([m[0, 0] * X + m[0, 1] * Y + m[0, 2], m[1, 0] * X + m[1, 1] * Y + m[1, 2]], -1).astype(np.float32)
    # The head turns about the neck; hair on the shoulders stays where it lies.
    low = (1 - ease(520, 930, Y))[..., None].astype(np.float32)
    go = go * low + np.stack([X, Y], -1) * (1 - low)
    rest = fine(a, cv2.remap(b, go[..., 0], go[..., 1], cv2.INTER_LINEAR, borderMode=cv2.BORDER_REPLICATE))
    return move(go, rest) - np.stack([X, Y], -1)


def fine(a, b):
    d = cv2.DISOpticalFlow_create(2)
    d.setFinestScale(1); d.setPatchSize(12); d.setVariationalRefinementAlpha(40)
    go, back = d.calc(grey(a), grey(b), None), d.calc(grey(b), grey(a), None)
    # Near the outline follow the outline, everywhere else the picture.
    shape = d.calc(outline(a), outline(b), None), d.calc(outline(b), outline(a), None)
    for f, s, i in zip((go, back), shape, (a, b)):
        o = outline(i).astype(np.float32) / 255
        light = cv2.GaussianBlur((cv2.cvtColor(i, cv2.COLOR_RGB2HSV)[..., 1] < 22).astype(np.float32), (0, 0), 14)
        w = np.clip(4 * o * (1 - o), 0, 1) * np.clip(light * 4, 0, 1)
        f += (s - f) * w[..., None]
    # The bare wall gives no hold, and neither does a strand that exists in one picture only: fill those from the neighbours.
    miss = np.linalg.norm(go + move(back, go), axis=2)
    there = cv2.GaussianBlur(np.abs(cv2.Laplacian(cv2.cvtColor(a, cv2.COLOR_RGB2GRAY), cv2.CV_32F)), (0, 0), 5)
    sure = np.exp(-(miss / 2.5) ** 2) * np.clip(there / 6, .002, 1)
    out, left = np.zeros_like(go), np.ones_like(sure)
    for wide in (7, 18, 45, 120):
        w = cv2.GaussianBlur(sure, (0, 0), wide)
        part = left * np.clip(w / .35, 0, 1) if wide < 120 else left
        out += (cv2.GaussianBlur(go * sure[..., None], (0, 0), wide) / (w[..., None] + 1e-6)) * part[..., None]
        left = left - part
    return cv2.GaussianBlur(out, (0, 0), 5)


def move(i, f): return cv2.remap(i, X + f[..., 0], Y + f[..., 1], cv2.INTER_LINEAR, borderMode=cv2.BORDER_REPLICATE)


def detail(i): return cv2.Laplacian(cv2.cvtColor(np.clip(i, 0, 255).astype(np.uint8), cv2.COLOR_RGB2GRAY), cv2.CV_64F)[300:700, 330:680].var()


atlas = np.zeros((2 * N, 2 * N, 3), np.uint8)
ways = np.zeros((2 * CELLS, 2 * CELLS, 2), np.float16)
# The square ends at the collarbone: nothing may move there, or the shoulders would tear.
hold = ease(0, 45, X) * ease(0, 45, N - 1 - X) * (1 - ease(800, 925, Y))
for k, name in enumerate(["left", "right", "down", "tilt"]):
    pic = np.array(Image.open(pathlib.Path(sys.argv[1]) / f"{name}.png").convert("RGB"))
    pic = cv2.resize(pic, (N, N), interpolation=cv2.INTER_AREA)
    there, back = flow(base, pic), flow(pic, base)
    # Light and skin tone follow the original; only what is broad is matched, never detail.
    off = cv2.GaussianBlur(np.clip(move(base, back).astype(np.float32) - pic, -14, 14), (0, 0), 40)
    pic = pic.astype(np.float32) + off
    soft, want, best = cv2.GaussianBlur(pic, (0, 0), 1.0), detail(base), pic
    for amount in np.arange(0, .9, .05):
        best = pic + amount * (pic - soft)
        if detail(best) >= want * .9: break
    r, c = divmod(k, 2)
    atlas[r * N:(r + 1) * N, c * N:(c + 1) * N] = np.clip(best, 0, 255)
    at = ((np.arange(CELLS) + .5) * N / CELLS).astype(int)
    ways[r * CELLS:(r + 1) * CELLS, c * CELLS:(c + 1) * CELLS] = (there * hold[..., None])[np.ix_(at, at)]
    print(name, "detail", round(detail(pic)), "->", round(detail(best)), "of", round(want), "misses by", round(float(np.abs(move(pic, there) - base.astype(np.float32))[150:900].mean()), 1), "eyes move", there[425, 490].round(1), "colour", off.mean((0, 1)).round(1))
Image.fromarray(atlas).save(art / "turns.webp", quality=88, method=6)
ways.astype("<f2").tofile(art / "turns.f16")
