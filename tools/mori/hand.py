"""Cuts the open hand out of a photograph of the same face and writes mori_b4/hand.webp.

  python3 tools/mori/hand.py <folder with wave.png>

The photograph shows the square x 40..990, y 0..950 of neutral.png; the tile is its x 690..990, y 400..950.
Needs numpy, opencv, pillow.
"""
import sys, pathlib
import numpy as np, cv2
from PIL import Image

N = 950
art = pathlib.Path(__file__).resolve().parents[2] / "app/src/main/assets/mori_b4"
base = np.array(Image.open(art / "neutral.png").convert("RGB"))[0:N, 40:990].astype(np.float32)
sheet = np.zeros((550, 300, 4), np.uint8)
# Roughly where the hand is, in the 1254 px photograph: everything outside is certainly not hand.
AREA = {"wave": [(890, 750), (970, 800), (985, 560), (1060, 560), (1070, 530), (1145, 530), (1150, 570), (1200, 570), (1205, 660), (1245, 665), (1205, 1010), (1175, 1100), (1254, 1254), (1040, 1254), (985, 1100), (895, 950)]}
BOX = {"wave": (650, 400, 0, 0, 300, 550)}
for name, area in AREA.items():
    big = np.array(Image.open(pathlib.Path(sys.argv[1]) / f"{name}.png").convert("RGB"))
    n = big.shape[0]
    poly = np.zeros((n, n), np.uint8); cv2.fillPoly(poly, [np.int32(area)], 1)
    old = cv2.resize(base, (n, n), interpolation=cv2.INTER_CUBIC)
    new = np.linalg.norm(cv2.GaussianBlur(big.astype(np.float32), (0, 0), 2) - cv2.GaussianBlur(old, (0, 0), 2), axis=2)
    b = big.astype(int); skin = (b[..., 0] > 120) & (b[..., 0] > b[..., 2] + 18)
    m = np.full((n, n), cv2.GC_BGD, np.uint8)
    m[poly > 0] = cv2.GC_PR_BGD
    m[(poly > 0) & (skin | (new > 60))] = cv2.GC_PR_FGD
    core = cv2.erode(((poly > 0) & skin & (new > 25)).astype(np.uint8), np.ones((13, 13)))
    m[core > 0] = cv2.GC_FGD
    cv2.grabCut(big, m, None, np.zeros((1, 65)), np.zeros((1, 65)), 6, cv2.GC_INIT_WITH_MASK)
    a = ((m == 1) | (m == 3)).astype(np.uint8)
    _, lab, st, _ = cv2.connectedComponentsWithStats(a)
    a = (lab == 1 + st[1:, 4].argmax()).astype(np.uint8)
    hole = cv2.connectedComponentsWithStats(1 - a)
    for i in range(1, hole[0]):
        if hole[2][i, 4] < 150: a[hole[1] == i] = 1
    a = cv2.medianBlur(a * 255, 7)
    a = np.clip((cv2.GaussianBlur(a.astype(np.float32), (0, 0), 1.6) - 105) * 1.9, 0, 255)
    # Edge pixels borrow the colour just inside, so no dark hair clings to the outline.
    inside = (a > 250).astype(np.float32)
    w = cv2.GaussianBlur(inside, (0, 0), 3)[..., None]
    fill = cv2.GaussianBlur(big * inside[..., None], (0, 0), 3) / (w + 1e-4)
    rgb = np.where(inside[..., None] > 0, big, fill)
    rgb, a = (cv2.resize(i.astype(np.float32), (N, N), interpolation=cv2.INTER_AREA) for i in (rgb, a))
    x, y, u, v, W, H = BOX[name]
    sheet[v:v + H, u:u + W, :3] = np.clip(rgb[y:y + H, x:x + W] - 3, 0, 255)
    sheet[v:v + H, u:u + W, 3] = a[y:y + H, x:x + W]
    print(name, "covers", int((a[y:y + H, x:x + W] > 128).sum()), "of", int((a > 128).sum()))
Image.fromarray(sheet).save(art / "hand.webp", quality=90, method=6, exact=False)
