"""Boite a outils de pixel art partagee par gen_v3.py et gen_v4.py (Canvas, couleurs, sauvegarde)."""
import json, os, math, random
from PIL import Image

R = '/home/claude/rebirth-tech/src/main/resources'
A = R + '/assets/rebirthtech'
D = R + '/data/rebirthtech'
OUT = '/home/claude/rebirth-tech/tools/out_v4'


def W(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, 'w', encoding='utf-8').write(json.dumps(obj, indent=1, ensure_ascii=False))


# ------------------------------------------------------------------ petite boite a outils de pixel art
def hexc(h, a=255): return ((h >> 16) & 255, (h >> 8) & 255, h & 255, a)


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(4))


def shade(c, k):  # k>0 eclaircit, k<0 assombrit
    return mix(c, (255, 255, 255, c[3]) if k > 0 else (0, 0, 0, c[3]), abs(k))


class Canvas:
    def __init__(self, w=32, h=32):
        self.im = Image.new('RGBA', (w, h), (0, 0, 0, 0)); self.p = self.im.load(); self.w = w; self.h = h

    def px(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h and c is not None:
            if c[3] >= 255: self.p[x, y] = c
            elif c[3] > 0:
                b = self.p[x, y]; a = c[3] / 255
                self.p[x, y] = (int(b[0] * (1 - a) + c[0] * a), int(b[1] * (1 - a) + c[1] * a), int(b[2] * (1 - a) + c[2] * a), max(b[3], c[3]))

    def get(self, x, y): return self.p[x, y]

    def rect(self, x1, y1, x2, y2, c):  # bornes incluses
        for y in range(y1, y2 + 1):
            for x in range(x1, x2 + 1): self.px(x, y, c)

    def vgrad(self, x1, y1, x2, y2, top, bottom):
        for y in range(y1, y2 + 1):
            c = mix(top, bottom, (y - y1) / max(1, y2 - y1))
            for x in range(x1, x2 + 1): self.px(x, y, c)

    def rrect(self, x1, y1, x2, y2, c, r=1):
        for y in range(y1, y2 + 1):
            for x in range(x1, x2 + 1):
                dx = max(x1 + r - x, 0, x - (x2 - r)); dy = max(y1 + r - y, 0, y - (y2 - r))
                if dx * dx + dy * dy <= r * r + 0.5 * r: self.px(x, y, c)

    def outline_alpha(self, c):
        """contour 1 px autour des pixels opaques (style objet Minecraft)"""
        src = [[self.p[x, y][3] for y in range(self.h)] for x in range(self.w)]
        for x in range(self.w):
            for y in range(self.h):
                if src[x][y]: continue
                if any(0 <= x + dx < self.w and 0 <= y + dy < self.h and src[x + dx][y + dy] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                    self.p[x, y] = c

    def line(self, x1, y1, x2, y2, c):
        n = max(abs(x2 - x1), abs(y2 - y1), 1)
        for i in range(n + 1):
            self.px(round(x1 + (x2 - x1) * i / n), round(y1 + (y2 - y1) * i / n), c)

    def circle(self, cx, cy, r, c, fill=True):
        for y in range(int(cy - r - 1), int(cy + r + 2)):
            for x in range(int(cx - r - 1), int(cx + r + 2)):
                d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
                if (fill and d <= r) or (not fill and r - 1 < d <= r): self.px(x, y, c)

    def noise(self, x1, y1, x2, y2, amount=6, seed=0):
        rr = random.Random(seed)
        for y in range(y1, y2 + 1):
            for x in range(x1, x2 + 1):
                c = self.p[x, y]
                if c[3] == 0: continue
                n = rr.randint(-amount, amount)
                self.p[x, y] = (max(0, min(255, c[0] + n)), max(0, min(255, c[1] + n)), max(0, min(255, c[2] + n)), c[3])

    def save(self, rel):
        path = f'{A}/textures/{rel}.png'
        self.im.save(path)
        o = f'{OUT}/textures/{rel}.png'; os.makedirs(os.path.dirname(o), exist_ok=True); self.im.save(o)


CYAN, PINK, LIME, AMBER, VIOLET = hexc(0x22D3EE), hexc(0xFF2E88), hexc(0x84F06A), hexc(0xFFB020), hexc(0xA78BFA)
WHITE, BLACK = (255, 255, 255, 255), (0, 0, 0, 255)
GUN = hexc(0x2A3142)  # metal sombre
INK = hexc(0x090B11)  # contour

