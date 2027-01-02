"""Cuts the swordsman out of his grey studio backdrop and packs the poses for the launcher.

usage: python cut.py <folder with NN_pose.png> <out folder>      needs numpy, scipy, pillow
Prints one line per pose: name, width, height, anchor x, anchor y (pixels in the packed picture).
"""
import os, sys
from concurrent.futures import ProcessPoolExecutor
import numpy as np
from PIL import Image
from scipy import ndimage as nd

SCALE = .28          # a standing pose comes out about 400 pixels tall
AIR = {'jump', 'climb_1', 'climb_2', 'hang', 'peek', 'sit_on_edge'}
STRAW = {'straw_whole', 'straw_top', 'straw_base'}


def backdrop(a):
    """The backdrop is smooth: fit a cubic surface to it, dropping what does not belong, a few times over."""
    h, w, _ = a.shape
    yy, xx = np.mgrid[0:h:12, 0:w:12]
    s = a[yy, xx].reshape(-1, 3)
    def basis(y, x):
        y = y / h * 2 - 1; x = x / w * 2 - 1
        return np.stack([y**i * x**j for i in range(5) for j in range(4 - min(i, 3) + (i == 0))], -1)
    b = basis(yy.ravel().astype(float), xx.ravel().astype(float))
    chroma = s.max(1) - s.min(1)
    edge = (xx.ravel() < w * .06) | (xx.ravel() > w * .94) | (yy.ravel() < h * .04)
    use = (chroma < 30) & (s.mean(1) > 70) & (s.mean(1) < 190) & edge
    for cut in (14, 10, 8, 7, 7):
        k = np.linalg.lstsq(b[use], s[use], rcond=None)[0]
        use = np.abs(s - b @ k).max(1) < cut
    y, x = np.mgrid[0:h, 0:w]
    return (basis(y.ravel().astype(float), x.ravel().astype(float)) @ k).reshape(h, w, 3)


def cut(job):
    path, out = job
    name = os.path.splitext(os.path.basename(path))[0].split('_', 1)[1]
    a = np.asarray(Image.open(path).convert('RGB')).astype(np.float32)
    bg = backdrop(a)
    # noise in the backdrop is small and local
    d = np.abs(nd.gaussian_filter(a, (1, 1, 0)) - bg).max(2)
    like = d < 13
    lab, n = nd.label(like)
    size = nd.sum(like, lab, np.arange(n + 1))
    rim = np.unique(np.concatenate([lab[0], lab[:, 0], lab[:, -1], lab[-1]]))
    out_of = np.isin(lab, rim[rim > 0])
    # holes between arm and body: as even as the backdrop, and large enough not to be a fold of cloth
    flat = nd.sum(d, lab, np.arange(n + 1)) / np.maximum(size, 1)
    out_of |= np.isin(lab, [i for i in range(1, n + 1) if size[i] > 700 and flat[i] < 4.2])
    # the thin shadow on the floor: the same grey, only darker
    ratio = (a + 1) / (bg + 1); even = ratio.max(2) - ratio.min(2)
    bottom = np.where(~out_of)[0].max()
    yy = np.arange(a.shape[0])[:, None]
    shade = (even < .07) & (ratio.mean(2) > .30) & (ratio.mean(2) < 1.0) & (yy > bottom - 60) & ~out_of
    grow = nd.binary_dilation(out_of, iterations=2)
    lab2, n2 = nd.label(shade | out_of)
    touch = np.unique(lab2[out_of]); near = np.isin(lab2, touch[touch > 0]) & shade
    near &= nd.binary_opening(near, np.ones((1, 9)))
    if name not in AIR: out_of |= near
    body = ~out_of
    lab3, n3 = nd.label(body)
    sz = nd.sum(body, lab3, np.arange(n3 + 1))
    body = np.isin(lab3, [int(sz.argmax())] if name in AIR | STRAW else [i for i in range(1, n3 + 1) if sz[i] > 400])
    # soft edge: how far a rim pixel is from backdrop towards the colour just inside
    inner = nd.binary_erosion(body, iterations=3)
    idx = nd.distance_transform_edt(~inner, return_distances=False, return_indices=True)
    ink = a[idx[0], idx[1]]
    v = ink - bg; t = ((a - bg) * v).sum(2) / np.maximum((v * v).sum(2), 60)
    ring = nd.binary_dilation(body, iterations=1) & ~inner
    alpha = np.where(inner, 1, np.where(ring, np.clip(t, 0, 1), 0)).astype(np.float32)
    alpha = np.minimum(alpha, nd.gaussian_filter(nd.binary_dilation(body).astype(np.float32), .8))
    col = np.where((alpha < .98)[..., None], np.clip((a - bg * (1 - alpha[..., None])) / np.maximum(alpha[..., None], .25), 0, 255), a)
    # shrink with colours weighted by alpha
    H, W = alpha.shape; w2, h2 = round(W * SCALE), round(H * SCALE)
    small = lambda c: np.asarray(Image.fromarray(c.astype(np.float32)).resize((w2, h2), Image.LANCZOS))
    al = np.clip(small(alpha), 0, 1)
    rgb = np.stack([small(col[..., i] * alpha) for i in range(3)], -1) / np.maximum(al, 1e-3)[..., None]
    al[al < .03] = 0
    # a thin dark line all round: the white robe has to stand out from a white card too
    pad = 3; al = np.pad(al, pad); rgb = np.pad(np.clip(rgb, 0, 255), ((pad, pad), (pad, pad), (0, 0)))
    yy, xx = np.mgrid[-2:3, -2:3]; disc = np.clip(2.1 - np.hypot(yy, xx), 0, 1)
    wide = np.max([np.roll(al, (i - 2, j - 2), (0, 1)) * disc[i, j] for i in range(5) for j in range(5)], 0) * .8
    full = al + wide * (1 - al)
    rgb = (rgb * al[..., None] + np.array([34, 32, 40]) * (wide * (1 - al))[..., None]) / np.maximum(full, 1e-3)[..., None]
    al = full; al[al < .03] = 0
    img = np.dstack([rgb, al * 255]).round().astype(np.uint8)
    ys, xs = np.where(al > .1); x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
    img[al == 0] = 0
    Image.fromarray(img[y0:y1, x0:x1]).save(f'{out}/{name}.webp', quality=86, method=6, alpha_quality=92, exact=False)
    return name, x1 - x0, y1 - y0


if __name__ == '__main__':
    src, out = sys.argv[1:3]; os.makedirs(out, exist_ok=True)
    files = sorted(os.path.join(r, f) for r, _, fs in os.walk(src) for f in fs if f.endswith('.png') and f[:2].isdigit())
    with ProcessPoolExecutor() as ex:
        for r in ex.map(cut, [(f, out) for f in files]): print(*r)
