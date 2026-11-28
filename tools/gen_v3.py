"""REBIRTH TECH v2.1 : tablette, PC, neons, icones des applis (textures 32x).
A lancer APRES gen_assets.py et gen_v2.py. Supprime aussi les fichiers du Terminal de commerce et de l'armure.
Ecrit aussi une copie de tout ce qu'il dessine dans tools/out_v3/ (pour Blockbench)."""
import json, os, math, random, shutil, glob
from PIL import Image

R = '/home/claude/rebirth-tech/src/main/resources'
A = R + '/assets/rebirthtech'
D = R + '/data/rebirthtech'
OUT = '/home/claude/rebirth-tech/tools/out_v3'
for p in ['textures/gui/os', 'textures/item', 'textures/block', 'models/block', 'models/item', 'blockstates']:
    os.makedirs(f'{A}/{p}', exist_ok=True)
os.makedirs(OUT, exist_ok=True)
rnd = random.Random(2101)


def W(path, obj):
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

# ================================================================== TABLETTE (objet 32x32)
c = Canvas()
x1, y1, x2, y2 = 2, 7, 29, 25
c.rrect(x1, y1, x2, y2, hexc(0x3A4258), 3)                 # coque
c.rrect(x1 + 1, y1 + 1, x2 - 1, y2 - 1, hexc(0x1B2030), 2)  # bord
# lumiere du haut / ombre du bas
c.rect(x1 + 3, y1, x2 - 3, y1, hexc(0x5A6684))
c.rect(x1 + 3, y2, x2 - 3, y2, hexc(0x262C3C))
# ecran
sx1, sy1, sx2, sy2 = x1 + 3, y1 + 3, x2 - 3, y2 - 3
c.vgrad(sx1, sy1, sx2, sy2, hexc(0x14204A), hexc(0x2A0F3A))
# halo cyan en haut a gauche, rose en bas a droite
for y in range(sy1, sy2 + 1):
    for x in range(sx1, sx2 + 1):
        d1 = math.hypot(x - sx1 - 3, y - sy1 - 2); d2 = math.hypot(x - sx2 + 3, y - sy2 + 2)
        if d1 < 9: c.px(x, y, CYAN[:3] + (int(60 * (1 - d1 / 9)),))
        if d2 < 9: c.px(x, y, PINK[:3] + (int(55 * (1 - d2 / 9)),))
# barre d'etat + horloge
c.rect(sx1, sy1, sx2, sy1, hexc(0x0A0D18))
c.rect(sx1 + 1, sy1 + 2, sx1 + 5, sy1 + 3, WHITE)
c.rect(sx1 + 1, sy1 + 5, sx1 + 3, sy1 + 5, hexc(0x9AA3C0))
# quatre applis
for i, col in enumerate([CYAN, VIOLET, LIME, AMBER]):
    ax = sx1 + 2 + i * 5; ay = sy2 - 5
    c.rect(ax, ay, ax + 3, ay + 3, col)
    c.px(ax, ay, shade(col, 0.5)); c.px(ax + 3, ay + 3, shade(col, -0.35))
    c.px(ax + 1, ay + 1, shade(col, 0.6))
# widget a droite
c.rect(sx2 - 7, sy1 + 2, sx2 - 1, sy1 + 5, hexc(0x0E1428, 230))
c.rect(sx2 - 6, sy1 + 3, sx2 - 2, sy1 + 3, CYAN)
c.rect(sx2 - 6, sy1 + 4, sx2 - 4, sy1 + 4, hexc(0x5C6A90))
# reflet en diagonale sur le verre
for k in range(4):
    c.line(sx1 + 12 + k, sy1, sx1 + 6 + k, sy2, (255, 255, 255, 22))
# camera
c.px((x1 + x2) // 2, y1 + 1, hexc(0x0B0E15)); c.px((x1 + x2) // 2 + 1, y1 + 1, hexc(0x1C3A5A))
c.outline_alpha(INK)
c.save('item/tablet')

# ================================================================== PC (bloc)
# --- boitier (cotes, dos, pied) : metal brosse sombre avec liseres
c = Canvas()
c.vgrad(0, 0, 31, 31, hexc(0x2E3547), hexc(0x1B202D))
for y in range(32):
    for x in range(32):
        if (x * 7 + y * 3) % 11 == 0: c.px(x, y, (255, 255, 255, 10))
c.rect(0, 0, 31, 0, hexc(0x4A5470)); c.rect(0, 31, 31, 31, hexc(0x10131B))
c.rect(0, 0, 0, 31, hexc(0x3C4560)); c.rect(31, 0, 31, 31, hexc(0x141823))
# fentes d'aeration
for i in range(6):
    yy = 6 + i * 4
    c.rect(8, yy, 23, yy, hexc(0x0B0E15)); c.rect(8, yy + 1, 23, yy + 1, hexc(0x3A4258))
# vis
for (vx, vy) in [(3, 3), (28, 3), (3, 28), (28, 28)]:
    c.px(vx, vy, hexc(0x8A93AB)); c.px(vx + 1, vy + 1, hexc(0x151922))
c.noise(1, 1, 30, 30, 3, 5)
c.save('block/computer_case')

# --- cadre avant de l'ecran (bord + logo)
c = Canvas()
c.vgrad(0, 0, 31, 31, hexc(0x1E2332), hexc(0x12151F))
c.rect(0, 0, 31, 0, hexc(0x4A5470)); c.rect(0, 31, 31, 31, hexc(0x0A0C12))
c.rect(0, 0, 0, 31, hexc(0x343C52)); c.rect(31, 0, 31, 31, hexc(0x0E1119))
c.rect(14, 29, 17, 29, hexc(0x5B6684))      # logo
c.px(27, 29, LIME)                          # voyant
c.save('block/computer_bezel')

# --- ecran allume (bureau REBIRTH OS) : face emissive
c = Canvas()
c.vgrad(0, 0, 31, 31, hexc(0x0F1A3E), hexc(0x1A0A26))
for y in range(32):
    for x in range(32):
        d1 = math.hypot(x - 7, y - 9); d2 = math.hypot(x - 25, y - 22)
        if d1 < 13: c.px(x, y, CYAN[:3] + (int(70 * (1 - d1 / 13)),))
        if d2 < 13: c.px(x, y, PINK[:3] + (int(60 * (1 - d2 / 13)),))
        if x % 6 == 0 or y % 6 == 0: c.px(x, y, (120, 200, 255, 10))
# icones du bureau (colonne de gauche)
for i, col in enumerate([CYAN, VIOLET, LIME, AMBER]):
    yy = 3 + i * 6
    c.rrect(2, yy, 5, yy + 3, col, 1)
    c.px(3, yy + 1, shade(col, 0.6))
    c.rect(2, yy + 5, 5, yy + 5, (200, 210, 230, 120))
# fenetre de l'appli Usine
c.rect(9, 3, 29, 24, hexc(0x0B0E17, 235))
c.rect(9, 3, 29, 5, hexc(0x161C2B)); c.px(10, 4, CYAN); c.rect(12, 4, 17, 4, hexc(0xC8D0E4)); c.px(28, 4, hexc(0xE5484D))
c.rect(9, 6, 29, 6, hexc(0x22D3EE, 180))
for i, col in enumerate([AMBER, PINK, LIME, CYAN]):  # 4 cartes KPI
    xx = 10 + i * 5
    c.rect(xx, 8, xx + 3, 11, hexc(0x141A2A)); c.rect(xx, 8, xx + 3, 8, col); c.rect(xx, 10, xx + 2, 10, (230, 235, 245, 200))
for r in range(4):  # lignes du tableau
    yy = 13 + r * 3
    c.rect(10, yy, 28, yy + 1, hexc(0x121725) if r % 2 else hexc(0x0F131D))
    c.px(11, yy, [LIME, LIME, AMBER, hexc(0xFF5A6E)][r]); c.rect(13, yy, 18, yy, hexc(0x9AA3C0)); c.rect(23, yy, 23 + [5, 3, 2, 1][r], yy, [LIME, LIME, AMBER, hexc(0xFF5A6E)][r])
# barre des taches
c.rect(0, 28, 31, 31, hexc(0x0A0D16)); c.rect(0, 28, 31, 28, hexc(0x22D3EE, 120))
c.rect(1, 29, 5, 30, hexc(0x13202B)); c.px(2, 29, CYAN)
for i, col in enumerate([CYAN, VIOLET, LIME, AMBER]): c.px(8 + i * 3, 29, col); c.px(8 + i * 3, 30, shade(col, -0.4))
c.rect(26, 29, 30, 29, hexc(0xE8ECF6))
c.save('block/computer_screen')

# --- clavier (dessus)
c = Canvas()
c.rect(0, 0, 31, 31, hexc(0x161A24))
c.rect(0, 0, 31, 0, hexc(0x3A4258)); c.rect(0, 31, 31, 31, hexc(0x07080C))
for row in range(5):
    y0 = 2 + row * 6
    widths = [3] * 9 if row < 4 else [3, 3, 14, 3, 3]
    x0 = 2 + (row % 2)
    for w in widths:
        if x0 + w > 30: break
        c.rect(x0, y0, x0 + w - 1, y0 + 4, hexc(0x2A3142))
        c.rect(x0, y0, x0 + w - 1, y0, hexc(0x46506A))
        c.rect(x0, y0 + 4, x0 + w - 1, y0 + 4, hexc(0x0F1218))
        c.px(x0 + w // 2, y0 + 2, (34, 211, 238, 140))   # retro-eclairage
        x0 += w + 1
c.save('block/computer_keyboard')

# ================================================================== NEONS (blocs 32x32, entierement lumineux)
NEONS = {'cyan': (0x22D3EE, 'Néon cyan', 'Cyan Neon'), 'pink': (0xFF2E88, 'Néon rose', 'Pink Neon'),
         'lime': (0x84F06A, 'Néon vert', 'Lime Neon'), 'amber': (0xFFB020, 'Néon ambre', 'Amber Neon')}
for name, (h, fr_, en_) in NEONS.items():
    col = hexc(h)
    c = Canvas()
    c.rect(0, 0, 31, 31, hexc(0x0D0F16))
    c.rect(1, 1, 30, 30, mix(hexc(0x0D0F16), col, 0.18))
    # deux tubes horizontaux + un cadre lumineux
    def tube(x1, y1, x2, y2):
        c.rect(x1, y1, x2, y2, mix(col, WHITE, 0.15))
        cx_, cy_ = (x1 + x2) / 2, (y1 + y2) / 2
        for y in range(y1, y2 + 1):
            for x in range(x1, x2 + 1):
                core = 1 - min(1, abs(y - cy_) / max(1, (y2 - y1) / 2 + 0.5)) if (x2 - x1) > (y2 - y1) else 1 - min(1, abs(x - cx_) / max(1, (x2 - x1) / 2 + 0.5))
                c.px(x, y, mix(col, WHITE, 0.25 + 0.7 * core))
    tube(3, 3, 28, 4); tube(3, 27, 28, 28); tube(3, 5, 4, 26); tube(27, 5, 28, 26)
    tube(8, 11, 23, 12); tube(8, 19, 23, 20)
    # halo autour des tubes
    for y in range(32):
        for x in range(32):
            p = c.get(x, y)
            if p[0] + p[1] + p[2] < 300:
                near = sum(1 for dx in (-2, -1, 1, 2) for dy in (-2, -1, 1, 2) if 0 <= x + dx < 32 and 0 <= y + dy < 32 and sum(c.get(x + dx, y + dy)[:3]) > 500)
                if near: c.px(x, y, col[:3] + (min(90, near * 9),))
    c.rect(0, 0, 31, 0, hexc(0x2A2F40)); c.rect(0, 31, 31, 31, hexc(0x05060A)); c.rect(0, 0, 0, 31, hexc(0x20242F)); c.rect(31, 0, 31, 31, hexc(0x07080D))
    c.save(f'block/neon_{name}')

# ================================================================== ICONES DES APPLIS (gui 32x32)
def app_icon(name, top, bottom, glyph):
    c = Canvas()
    c.rrect(0, 0, 31, 31, INK, 7)
    for y in range(1, 31):
        col = mix(hexc(top), hexc(bottom), (y - 1) / 29)
        for x in range(1, 31):
            dx = max(8 - x, 0, x - 23); dy = max(8 - y, 0, y - 23)
            if dx * dx + dy * dy <= 49 + 3: c.px(x, y, col)
    # reflet du haut
    for x in range(6, 26): c.px(x, 2, (255, 255, 255, 70))
    for x in range(4, 28): c.px(x, 3, (255, 255, 255, 30))
    glyph(c)
    c.save(f'gui/os/{name}')


W_ = (255, 255, 255, 255); WS = (255, 255, 255, 150); SH = (0, 0, 0, 90)


def g_usine(c):  # usine + eclair
    for (x1, y1, x2, y2) in [(6, 16, 25, 25), (6, 11, 9, 16), (12, 13, 15, 16), (18, 13, 21, 16)]:
        c.rect(x1 + 1, y1 + 1, x2 + 1, y2 + 1, SH); c.rect(x1, y1, x2, y2, W_)
    c.rect(22, 7, 24, 16, W_); c.rect(23, 8, 25, 17, SH)
    for i in range(3): c.rect(8 + i * 6, 19, 10 + i * 6, 21, hexc(0x0E7490))
    c.px(23, 5, WS); c.px(24, 4, (255, 255, 255, 90))   # fumee


def g_recherche(c):  # atome
    cx_, cy_ = 15.5, 15.5
    for t in range(0, 360, 3):
        a = math.radians(t)
        for rot in (0, 60, 120):
            r = math.radians(rot)
            x = 10 * math.cos(a); y = 4 * math.sin(a)
            X = cx_ + x * math.cos(r) - y * math.sin(r); Y = cy_ + x * math.sin(r) + y * math.cos(r)
            c.px(int(X) + 1, int(Y) + 1, SH); c.px(int(X), int(Y), W_)
    c.circle(cx_, cy_, 3, W_)
    c.circle(cx_ - 1, cy_ - 1, 1.2, hexc(0xC4B5FD))


def g_contrats(c):  # presse-papiers + coche
    c.rect(9, 7, 23, 26, SH); c.rect(8, 6, 22, 25, W_)
    c.rect(12, 4, 18, 7, hexc(0x1F2A44)); c.rect(13, 5, 17, 6, hexc(0x9AA3C0))
    for i, yy in enumerate([11, 15, 19]):
        c.rect(11, yy, 19, yy + 1, hexc(0xCBD5E1))
    for (x, y) in [(12, 21), (13, 22), (14, 23), (15, 22), (16, 21), (17, 20), (18, 19), (19, 18)]:
        c.px(x, y, hexc(0x16A34A)); c.px(x, y + 1, hexc(0x16A34A))


def g_boutique(c):  # sac + etoile
    c.rect(8, 12, 24, 26, SH); c.rect(7, 11, 23, 25, W_)
    for t in range(0, 181, 6):
        a = math.radians(t)
        c.px(int(15 - 5 * math.cos(a)), int(11 - 5 * math.sin(a)), W_)
        c.px(int(15 - 5 * math.cos(a)), int(10 - 5 * math.sin(a)), W_)
    star = ["..#..", ".###.", "#####", ".###.", ".#.#."]
    for y, row in enumerate(star):
        for x, ch_ in enumerate(row):
            if ch_ == '#': c.px(13 + x, 15 + y, hexc(0xD97706))


app_icon('app_usine', 0x22D3EE, 0x0E5A78, g_usine)
app_icon('app_recherche', 0xA78BFA, 0x4C1D95, g_recherche)
app_icon('app_contrats', 0x84F06A, 0x166534, g_contrats)
app_icon('app_boutique', 0xFFB020, 0xB45309, g_boutique)

# --- piece "tech coin"
c = Canvas()
c.circle(15.5, 15.5, 14.5, INK)
for y in range(32):
    for x in range(32):
        d = math.hypot(x + 0.5 - 15.5, y + 0.5 - 15.5)
        if d <= 13.5:
            t = (y - 2) / 28
            col = mix(hexc(0x67E8F9), hexc(0x0E7490), t)
            if d > 11.5: col = mix(col, hexc(0x083344), 0.45)
            c.px(x, y, col)
# etoile a 4 branches
for i in range(-10, 11):
    w = max(0, 3 - abs(i) // 3)          # branches qui s'affinent
    c.rect(15 - w + 1, 15 + i, 15 + w, 15 + i, WHITE)
    c.rect(15 + i, 15 - w + 1, 15 + i, 15 + w, WHITE)
c.px(9, 7, (255, 255, 255, 160)); c.px(8, 8, (255, 255, 255, 120)); c.px(10, 6, (255, 255, 255, 90))
c.save('gui/os/coin')

# ================================================================== MODELES
def el(frm, to, faces, glow=False, shade_=True):
    e = {"from": frm, "to": to, "faces": faces}
    if glow:
        e["forge_data"] = {"block_light": 15, "sky_light": 15}
        e["shade"] = False
    return e


def f(tex, uv=None, cull=None):
    d = {"texture": tex}
    if uv: d["uv"] = uv
    if cull: d["cullface"] = cull
    return d


def box_faces(tex, front=None, top=None, uvs=None):
    uvs = uvs or {}
    return {k: f(front if (k == 'north' and front) else top if (k == 'up' and top) else tex, uvs.get(k)) for k in ['north', 'south', 'east', 'west', 'up', 'down']}


computer = {
    "parent": "minecraft:block/block",
    "render_type": "minecraft:cutout",
    "textures": {"case": "rebirthtech:block/computer_case", "bezel": "rebirthtech:block/computer_bezel",
                 "screen": "rebirthtech:block/computer_screen", "keys": "rebirthtech:block/computer_keyboard",
                 "particle": "rebirthtech:block/computer_case"},
    "elements": [
        # ecran (boitier)
        el([1, 3, 8], [15, 13.5, 10.5], {
            "north": f("#bezel"), "south": f("#case", [0, 0, 16, 11]), "east": f("#case", [0, 0, 2.5, 10.5]),
            "west": f("#case", [0, 0, 2.5, 10.5]), "up": f("#case", [0, 0, 14, 2.5]), "down": f("#case", [0, 0, 14, 2.5])}),
        # dos bombe
        el([3, 4.5, 10.5], [13, 12, 12], box_faces("#case", uvs={"south": [2, 2, 12, 9.5]})),
        # dalle allumee (un poil devant le cadre, lumineuse)
        el([2, 4.25, 7.98], [14, 13, 8], {"north": f("#screen", [0, 2, 16, 14])}, glow=True),
        # pied
        el([5, 0, 8], [11, 1, 11], box_faces("#case")),
        el([7, 1, 9], [9, 3.5, 10], box_faces("#case")),
        # clavier
        el([2, 0, 2], [12, 0.75, 6], {"up": f("#keys", [0, 0, 16, 7]), "north": f("#case", [0, 0, 10, 1]), "south": f("#case", [0, 0, 10, 1]),
                                       "east": f("#case", [0, 0, 4, 1]), "west": f("#case", [0, 0, 4, 1]), "down": f("#case", cull="down")}),
        # souris
        el([13, 0, 3], [14.5, 0.8, 5], box_faces("#case", top="#bezel")),
        el([13.5, 0.8, 3.2], [14, 0.85, 3.8], {"up": f("#screen", [0, 0, 1, 1])}, glow=True),
    ],
    "display": {
        "gui": {"rotation": [30, 225, 0], "translation": [0, 1, 0], "scale": [0.7, 0.7, 0.7]},
        "ground": {"translation": [0, 3, 0], "scale": [0.4, 0.4, 0.4]},
        "fixed": {"scale": [0.6, 0.6, 0.6]},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
        "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [0.4, 0.4, 0.4]},
        "firstperson_lefthand": {"rotation": [0, 225, 0], "scale": [0.4, 0.4, 0.4]},
    },
}
W(f'{A}/models/block/computer.json', computer)
W(f'{A}/blockstates/computer.json', {"variants": {f"facing={d}": {"model": "rebirthtech:block/computer", **({"y": y} if y else {})}
                                                    for d, y in [("north", 0), ("east", 90), ("south", 180), ("west", 270)]}})
W(f'{A}/models/item/computer.json', {"parent": "rebirthtech:block/computer"})
W(f'{A}/models/item/tablet.json', {"parent": "minecraft:item/generated", "textures": {"layer0": "rebirthtech:item/tablet"},
                                   "display": {"firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]}}})
for name in NEONS:
    W(f'{A}/models/block/neon_{name}.json', {"parent": "minecraft:block/block", "textures": {"all": f"rebirthtech:block/neon_{name}", "particle": f"rebirthtech:block/neon_{name}"},
                                             "elements": [el([0, 0, 0], [16, 16, 16], {k: f("#all", cull=k) for k in ['north', 'south', 'east', 'west', 'up', 'down']}, glow=True)]})
    W(f'{A}/blockstates/neon_{name}.json', {"variants": {"": {"model": f"rebirthtech:block/neon_{name}"}}})
    W(f'{A}/models/item/neon_{name}.json', {"parent": f"rebirthtech:block/neon_{name}"})
# copie des modeles pour Blockbench
for rel in ['models/block/computer.json', 'models/item/tablet.json'] + [f'models/block/neon_{n}.json' for n in NEONS]:
    o = f'{OUT}/{rel}'; os.makedirs(os.path.dirname(o), exist_ok=True); shutil.copy(f'{A}/{rel}', o)

# ================================================================== loot, tags, recettes
for b in ['computer'] + [f'neon_{n}' for n in NEONS]:
    W(f'{D}/loot_tables/blocks/{b}.json', {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"rebirthtech:{b}"}],
                                                                                   "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
tagf = R + '/data/minecraft/tags/blocks/mineable/pickaxe.json'
tag = json.load(open(tagf))
tag['values'] = [v for v in tag['values'] if v not in ('rebirthtech:trade_terminal',)]
for b in ['rebirthtech:computer']:
    if b not in tag['values']: tag['values'].append(b)
W(tagf, tag)
M, T = 'minecraft:', 'rebirthtech:'


def shaped(name, pat, key, res, n=1):
    W(f'{D}/recipes/{name}.json', {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": pat,
                                   "key": {k: {"item": v} for k, v in key.items()}, "result": {"item": res, "count": n}})


shaped('tablet', ["IGI", "ICI", "IRI"], {'I': M + 'iron_ingot', 'G': M + 'glass_pane', 'C': T + 'circuit', 'R': M + 'redstone'}, T + 'tablet')
shaped('computer', ["IGI", "ICI", "SRS"], {'I': M + 'iron_ingot', 'G': M + 'glass_pane', 'C': T + 'circuit', 'R': M + 'redstone', 'S': M + 'smooth_stone_slab'}, T + 'computer')

# ================================================================== langues
fr = json.load(open(f'{A}/lang/fr_fr.json')); en = json.load(open(f'{A}/lang/en_us.json'))
for d_ in (fr, en):
    for k in list(d_):
        if any(s in k for s in ('trade_terminal', 'research_tablet', 'exo_', 'jetpack', '.jet')): del d_[k]
fr['item.rebirthtech.tablet'] = 'Tablette REBIRTH'; en['item.rebirthtech.tablet'] = 'REBIRTH Tablet'
fr['block.rebirthtech.computer'] = 'PC REBIRTH'; en['block.rebirthtech.computer'] = 'REBIRTH Computer'
for n, (_, a, b) in NEONS.items():
    fr[f'block.rebirthtech.neon_{n}'] = a; en[f'block.rebirthtech.neon_{n}'] = b
W(f'{A}/lang/fr_fr.json', fr); W(f'{A}/lang/en_us.json', en)
snd = json.load(open(f'{A}/sounds.json')); snd.pop('jet', None); W(f'{A}/sounds.json', snd)

# ================================================================== nettoyage (commerce, armure, ancienne tablette)
dead = ['blockstates/trade_terminal.json', 'models/block/trade_terminal.json', 'models/block/trade_terminal_on.json', 'models/item/trade_terminal.json',
        'models/item/exo_helmet.json', 'models/item/exo_legs.json', 'models/item/exo_boots.json', 'models/item/jetpack.json', 'models/item/research_tablet.json',
        'textures/item/exo_helmet.png', 'textures/item/exo_legs.png', 'textures/item/exo_boots.png', 'textures/item/jetpack.png', 'textures/item/research_tablet.png',
        'textures/models/armor/exo_layer_1.png', 'textures/models/armor/exo_layer_2.png', 'sounds/jet.ogg']
for rel in dead:
    p = f'{A}/{rel}'
    if os.path.exists(p): os.remove(p)
for p in glob.glob(f'{A}/textures/block/trade_terminal*.png'): os.remove(p)
for rel in ['loot_tables/blocks/trade_terminal.json', 'recipes/trade_terminal.json', 'recipes/research_tablet.json']:
    p = f'{D}/{rel}'
    if os.path.exists(p): os.remove(p)
print('gen_v3 OK')
