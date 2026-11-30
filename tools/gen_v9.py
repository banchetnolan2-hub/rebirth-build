"""REBIRTH TECH v9 (la grande toile) : textures, modeles, blockstates, loots, recettes, langues, tags.
Tout est dessine ici (Pillow). Copie aussi tout dans tools/out_v9 pour le cahier des charges / Blockbench."""
import json, os, random, colorsys, shutil
from PIL import Image

RES = '/home/claude/rebirth-tech/src/main/resources'
A = RES + '/assets/rebirthtech'
D = RES + '/data/rebirthtech'
OUT = '/home/claude/rebirth-tech/tools/out_v9'
for sub in ('textures/block', 'textures/item', 'models/block', 'models/item', 'blockstates'):
    os.makedirs(f'{OUT}/{sub}', exist_ok=True)
T_, M_ = 'rebirthtech:', 'minecraft:'
random.seed(9)


def W(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(obj, f, indent=1, ensure_ascii=False)
    rel = path.replace(A + '/', '')
    if rel != path and (rel.startswith('models') or rel.startswith('blockstates')):
        dst = f'{OUT}/{rel}'
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        shutil.copy(path, dst)


def save(im, kind, name):
    p = f'{A}/textures/{kind}/{name}.png'
    im.save(p)
    im.save(f'{OUT}/textures/{kind}/{name}.png')


def clamp(v): return max(0, min(255, int(v)))


def shade(c, k): return tuple(clamp(v * k) for v in c[:3]) + ((c[3],) if len(c) > 3 else (255,))


def lerp(a, b, t): return tuple(clamp(a[i] + (b[i] - a[i]) * t) for i in range(3)) + (255,)


def new(sz=32, c=(0, 0, 0, 0)): return Image.new('RGBA', (sz, sz), c)


# ====================================================================== textures de blocs (32x32)
def metal(base=(70, 74, 86), sz=32, noise=6, border=True, bevel=True):
    im = new(sz)
    p = im.load()
    for y in range(sz):
        for x in range(sz):
            k = 1 + (random.random() - 0.5) * noise / 60 - y / sz * 0.08
            p[x, y] = shade(base + (255,), k)
    if bevel:
        for i in range(sz):
            p[i, 1] = shade(p[i, 1], 1.18); p[1, i] = shade(p[1, i], 1.12)
            p[i, sz - 2] = shade(p[i, sz - 2], 0.8); p[sz - 2, i] = shade(p[sz - 2, i], 0.82)
    if border:
        for i in range(sz):
            for q in ((i, 0), (0, i), (i, sz - 1), (sz - 1, i)):
                p[q] = shade(base + (255,), 0.55)
    return im


def rivet(p, x, y, base):
    p[x, y] = shade(base + (255,), 1.45); p[x + 1, y] = shade(base + (255,), 1.15)
    p[x, y + 1] = shade(base + (255,), 1.1); p[x + 1, y + 1] = shade(base + (255,), 0.7)


def tex_steel_block():
    b = (150, 156, 168)
    im = metal(b, noise=4)
    p = im.load()
    for x in range(2, 30):
        if x % 3 == 0:
            for y in range(2, 30):
                p[x, y] = shade(p[x, y], 1.05)
    for (x, y) in ((3, 3), (27, 3), (3, 27), (27, 27)): rivet(p, x, y, b)
    return im


def tex_steel_sheet():
    b = (128, 134, 146)
    im = metal(b, noise=3)
    p = im.load()
    for y in range(2, 30):
        for x in range(2, 30):
            if (x * 7 + y * 3) % 11 == 0: p[x, y] = shade(p[x, y], 1.08)
    for x in range(1, 31): p[x, 15] = shade(b + (255,), 0.72); p[x, 16] = shade(b + (255,), 1.2)
    return im


def tex_rusty():
    im = tex_steel_sheet()
    p = im.load()
    rust = [(140, 70, 30), (170, 90, 40), (110, 55, 25), (190, 110, 50)]
    for _ in range(9):
        cx, cy, r = random.randint(2, 29), random.randint(2, 29), random.randint(2, 6)
        for y in range(max(1, cy - r), min(31, cy + r)):
            for x in range(max(1, cx - r), min(31, cx + r)):
                if (x - cx) ** 2 + (y - cy) ** 2 < r * r * random.uniform(0.4, 1.0):
                    c = random.choice(rust)
                    p[x, y] = lerp(p[x, y], c, 0.75)
    # coulures
    for _ in range(4):
        x = random.randint(3, 28)
        for y in range(random.randint(4, 14), random.randint(18, 30)):
            p[x, y] = lerp(p[x, y], (130, 65, 28), 0.6)
    return im


def tex_riveted():
    b = (58, 62, 74)
    im = metal(b, noise=6)
    p = im.load()
    for y in (4, 12, 20, 27):
        for x in (4, 12, 20, 27): rivet(p, x, y, b)
    for i in range(1, 31): p[i, 8] = shade(b + (255,), 0.75); p[8, i] = shade(b + (255,), 0.75); p[i, 24] = shade(b + (255,), 0.75); p[24, i] = shade(b + (255,), 0.75)
    return im


def tex_hazard():
    im = new()
    p = im.load()
    for y in range(32):
        for x in range(32):
            band = ((x + y) // 6) % 2
            c = (250, 204, 21) if band == 0 else (24, 24, 28)
            p[x, y] = shade(c + (255,), 1 + (random.random() - 0.5) * 0.08)
    for i in range(32):
        for q in ((i, 0), (0, i), (i, 31), (31, i), (i, 1), (1, i), (i, 30), (30, i)):
            p[q] = (40, 42, 50, 255)
    return im


def tex_vent():
    b = (52, 56, 68)
    im = metal(b)
    p = im.load()
    for y in range(4, 28, 4):
        for x in range(4, 28):
            p[x, y] = (18, 19, 24, 255); p[x, y + 1] = (30, 32, 40, 255); p[x, y + 2] = shade(b + (255,), 1.25)
    return im


def tex_grate(transparent=True):
    im = new()
    p = im.load()
    b = (96, 102, 116)
    for y in range(32):
        for x in range(32):
            edge = x < 2 or y < 2 or x > 29 or y > 29
            bar = (x % 6 in (0, 1)) or (y % 6 in (0, 1))
            if edge: p[x, y] = shade(b + (255,), 0.8 if (x in (0, 31) or y in (0, 31)) else 1.1)
            elif bar: p[x, y] = shade(b + (255,), 1.15 if (x % 6 == 0 or y % 6 == 0) else 0.85)
            elif not transparent: p[x, y] = (20, 22, 28, 255)
    return im


def tex_scaffold():
    im = new()
    p = im.load()
    b = (120, 113, 108)
    for i in range(32):
        for t in range(3):
            for q in ((i, t), (t, i), (i, 31 - t), (31 - t, i)):
                p[q] = shade(b + (255,), 1.2 if t == 1 else 0.85)
        for t in (-1, 0, 1):
            if 0 <= i + t < 32: p[i, i + t] = shade(b + (255,), 1.1 if t == 0 else 0.8)
            if 0 <= 31 - i + t < 32: p[i, 31 - i + t] = shade(b + (255,), 1.0 if t == 0 else 0.8)
    for (x, y) in ((3, 3), (27, 3), (3, 27), (27, 27)): rivet(p, x, y, b)
    return im


def tex_beam_side():
    b = (71, 85, 105)
    im = metal(b, border=False)
    p = im.load()
    for y in range(32):
        for x in (0, 1, 30, 31): p[x, y] = shade(b + (255,), 0.6)
        for x in (5, 26): p[x, y] = shade(b + (255,), 1.3)
        for x in (6, 25): p[x, y] = shade(b + (255,), 0.75)
    for y in (2, 29):
        for x in range(2, 30): p[x, y] = shade(b + (255,), 1.2)
    for y in range(4, 30, 8): rivet(p, 15, y, b)
    return im


def tex_beam_end():
    im = new(32, (30, 32, 40, 255))
    p = im.load()
    b = (71, 85, 105)
    for y in range(32):
        for x in range(32):
            if y < 6 or y > 25 or 13 <= x <= 18: p[x, y] = shade(b + (255,), 1.0 + (random.random() - 0.5) * 0.1)
    return im


def tex_pipe():
    b = (100, 116, 139)
    im = new()
    p = im.load()
    for y in range(32):
        for x in range(32):
            t = abs(x - 15.5) / 16
            p[x, y] = shade(b + (255,), 1.25 - t * 0.7)
    for y in (3, 4, 27, 28):
        for x in range(32): p[x, y] = shade(p[x, y], 0.7 if y in (4, 28) else 1.3)
    return im


def tex_led():
    im = new()
    p = im.load()
    for y in range(32):
        for x in range(32):
            cell = (x % 8 in (0, 7)) or (y % 8 in (0, 7))
            p[x, y] = (236, 244, 255, 255) if not cell else (190, 205, 225, 255)
    for i in range(32):
        for q in ((i, 0), (0, i), (i, 31), (31, i)): p[q] = (90, 96, 110, 255)
    return im


def tex_cage_core():
    im = new()
    p = im.load()
    for y in range(32):
        for x in range(32):
            d = ((x - 15.5) ** 2 + (y - 15.5) ** 2) ** 0.5 / 22
            p[x, y] = lerp((255, 250, 210), (250, 190, 60), min(1, d))
    return im


def tex_cage_metal():
    b = (40, 42, 50)
    im = new()
    p = im.load()
    for y in range(32):
        for x in range(32):
            if x % 8 in (0, 1) or y < 3 or y > 28: p[x, y] = shade(b + (255,), 1.3 if x % 8 == 0 else 1.0)
    return im


def tex_reinforced_glass():
    im = new()
    p = im.load()
    b = (110, 120, 138)
    for y in range(32):
        for x in range(32):
            p[x, y] = (180, 220, 240, 50)
    for i in range(32):
        for t in range(2):
            for q in ((i, t), (t, i), (i, 31 - t), (31 - t, i)): p[q] = shade(b + (255,), 1.15 if t == 0 else 0.8)
    for i in range(6, 14): p[i, 20 - i] = (255, 255, 255, 130); p[i + 1, 20 - i] = (255, 255, 255, 80)
    for i in range(14, 22): p[i, 40 - i] = (255, 255, 255, 110)
    for (x, y) in ((3, 3), (27, 3), (3, 27), (27, 27)): rivet(p, x, y, b)
    return im


def tex_asphalt():
    im = new()
    p = im.load()
    for y in range(32):
        for x in range(32):
            v = 38 + random.randint(-7, 7)
            if random.random() < 0.06: v += random.randint(10, 25)
            p[x, y] = (v, v, v + 3, 255)
    return im


def tex_asphalt_line(color, double=False):
    im = tex_asphalt()
    p = im.load()
    xs = (12, 13, 18, 19) if double else (14, 15, 16, 17)
    for y in range(32):
        if not double and (y // 6) % 2 == 1: continue
        for x in xs: p[x, y] = shade(color + (255,), 1 + (random.random() - 0.5) * 0.12)
    return im


def tex_plastic(c):
    im = new()
    p = im.load()
    for y in range(32):
        for x in range(32):
            p[x, y] = shade(c + (255,), 1.04 - y / 32 * 0.1)
    for i in range(32):
        p[i, 0] = shade(c + (255,), 1.25); p[0, i] = shade(c + (255,), 1.18)
        p[i, 31] = shade(c + (255,), 0.75); p[31, i] = shade(c + (255,), 0.8)
    for i in range(3, 12): p[i, 3] = shade(c + (255,), 1.3)
    return im


def recolor_neon(target):
    src = Image.open(f'{A}/textures/block/neon_cyan.png').convert('RGBA')
    p = src.load()
    th, ts, tv = colorsys.rgb_to_hsv(*[v / 255 for v in target])
    im = new(src.size[0])
    q = im.load()
    for y in range(src.size[1]):
        for x in range(src.size[0]):
            r, g, b, a = p[x, y]
            h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
            nr, ng, nb = colorsys.hsv_to_rgb(th, s * (ts if ts > 0.05 else 0) if s > 0 else 0, v)
            if ts < 0.05:  # blanc : on desature
                nr = ng = nb = v
            q[x, y] = (clamp(nr * 255), clamp(ng * 255), clamp(nb * 255), a)
    return im


# ====================================================================== icones d'objets (16x16)
OL = (20, 18, 28, 255)


def outline(im):
    p = im.load()
    w, h = im.size
    o = new(w)
    q = o.load()
    for y in range(h):
        for x in range(w):
            if p[x, y][3] > 0: continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < w and 0 <= ny < h and p[nx, ny][3] > 0:
                    q[x, y] = OL
                    break
    o.alpha_composite(im)
    return o


def ico_rod(c):
    im = new(16)
    p = im.load()
    for i in range(3, 13):
        x, y = i, 15 - i
        p[x, y] = shade(c + (255,), 1.35); p[x + 1, y] = shade(c + (255,), 1.0); p[x, y - 1] = shade(c + (255,), 1.0); p[x + 1, y - 1] = shade(c + (255,), 0.7)
    return outline(im)


def ico_wire(c):
    im = new(16)
    p = im.load()
    for y in range(4, 12):
        for x in range(3, 13):
            ring = (x + y) % 3 == 0
            p[x, y] = shade(c + (255,), 1.3 if ring else 0.85)
    for y in range(5, 11):
        for x in range(6, 10): p[x, y] = (60, 50, 40, 255)
    for i in range(3):
        p[12 + i if 12 + i < 16 else 15, 11 + i if 11 + i < 16 else 15] = shade(c + (255,), 1.1)
    return outline(im)


def ico_board():
    im = new(16)
    p = im.load()
    for y in range(3, 13):
        for x in range(2, 14): p[x, y] = (22, 120, 60, 255) if (x + y) % 5 else (30, 150, 75, 255)
    for x in range(3, 13, 3):
        for y in range(4, 12): p[x, y] = (210, 170, 60, 255)
    for y in (5, 9):
        for x in range(3, 13): p[x, y] = (210, 170, 60, 255)
    return outline(im)


def ico_processor():
    im = new(16)
    p = im.load()
    for y in range(4, 12):
        for x in range(4, 12): p[x, y] = (150, 156, 170, 255) if not (5 <= x <= 10 and 5 <= y <= 10) else (190, 196, 210, 255)
    for i in range(5, 11, 2):
        p[i, 2] = p[i, 3] = (220, 180, 60, 255); p[i, 12] = p[i, 13] = (220, 180, 60, 255)
        p[2, i] = p[3, i] = (220, 180, 60, 255); p[12, i] = p[13, i] = (220, 180, 60, 255)
    p[6, 6] = (255, 255, 255, 255)
    return outline(im)


def ico_chip():
    im = new(16)
    p = im.load()
    for y in range(4, 12):
        for x in range(3, 13): p[x, y] = (26, 26, 34, 255)
    for x in range(4, 12, 2): p[x, 2] = p[x, 3] = p[x, 12] = p[x, 13] = (230, 190, 70, 255)
    for y in range(6, 10):
        for x in range(6, 10): p[x, y] = (34, 211, 238, 255) if (x + y) % 2 else (125, 235, 255, 255)
    return outline(im)


def ico_tar():
    im = new(16)
    p = im.load()
    for y in range(5, 14):
        for x in range(3, 13):
            d = ((x - 7.5) / 5) ** 2 + ((y - 9.5) / 4.5) ** 2
            if d < 1: p[x, y] = (24, 22, 26, 255) if d > 0.3 else (45, 42, 50, 255)
    p[5, 7] = p[6, 7] = (120, 118, 130, 255)
    for y in range(2, 6): p[8, y] = (24, 22, 26, 255)
    return outline(im)


def ico_plastic():
    im = new(16)
    p = im.load()
    for (cx, cy) in ((5, 6), (10, 5), (7, 10), (11, 11), (4, 12)):
        for y in range(cy - 2, cy + 2):
            for x in range(cx - 2, cx + 2):
                if 0 <= x < 16 and 0 <= y < 16: p[x, y] = (236, 240, 246, 255) if (x - cx + y - cy) < 0 else (196, 204, 216, 255)
    return outline(im)


def ico_rubber():
    im = new(16)
    p = im.load()
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 8) ** 2) ** 0.5
            if d < 5.6: p[x, y] = (40, 40, 46, 255) if d > 3.5 else (60, 60, 68, 255)
    p[5, 5] = p[6, 5] = (110, 110, 120, 255)
    return outline(im)


def ico_robot_arm():
    im = new(16)
    p = im.load()
    o = (249, 115, 22, 255); g = (90, 96, 110, 255)
    for x in range(3, 13): p[x, 13] = g; p[x, 14] = g
    for y in range(7, 13): p[5, y] = o; p[6, y] = o
    for i in range(6):
        p[6 + i, 7 - i] = o; p[7 + i, 7 - i] = o
    p[12, 2] = p[13, 2] = p[13, 3] = g; p[11, 1] = g
    p[5, 7] = p[6, 7] = (200, 200, 210, 255)
    return outline(im)


def ico_kit(c):
    im = new(16)
    p = im.load()
    for y in range(4, 15):
        for x in range(3, 13):
            p[x, y] = (170, 176, 190, 255) if x in (3, 12) else (200, 206, 218, 255)
    for y in range(7, 12):
        for x in range(4, 12): p[x, y] = c + (255,)
    for x in range(4, 12): p[x, 3] = (120, 126, 140, 255)
    for x in range(5, 11): p[x, 1] = (90, 96, 110, 255)
    p[5, 2] = p[10, 2] = (90, 96, 110, 255)
    for y in range(4, 8): p[6, y] = c + (255,)
    return outline(im)


# ====================================================================== ecrans des machines (16x16, comme v8)
GLYPH = {
    'rolling_mill': ["............", "..XXXX......", ".XoooX......", ".XoooX......", "..XXXX......", "oooooooooooo", "......XXXX..", ".....XoooX..",
                     ".....XoooX..", "......XXXX..", "............", "XXXXXXXXXXXX"],
    'wire_drawer': ["....XXXX....", "...X....X...", "..X.oooo.X..", "..X.o..o.X..", "..X.oooo.X..", "...X....X...", "....XXXX....", ".......X....",
                    "........X...", ".........X..", "..........X.", "...........X"],
    'circuit_factory': ["..X.X.X.X...", ".XXXXXXXXX..", "XX.......XX.", ".X.ooooo.X..", "XX.o...o.XX.", ".X.o.X.o.X..", "XX.o...o.XX.", ".X.ooooo.X..",
                        "XX.......XX.", ".XXXXXXXXX..", "..X.X.X.X...", "............"],
    'refinery': ["...XX.......", "...XX...o...", "..XXXX..o...", "..XooX.ooo..", "..XooX.ooo..", "..XXXX..o...", "..XooX......", "..XooX..X...",
                 ".XXXXXX.X...", ".XooooX.X...", ".XXXXXXXXX..", "oooooooooooo"],
    'chemical_plant': ["....XXX.....", "....XoX.....", "....XoX.....", "...XoooX....", "..XoooooX...", ".XoooXoooX..", ".XooXXXooX..", ".XoooXoooX..",
                       ".XoooooooX..", "..XXXXXXX...", "............", "...o..o..o.."],
    'assembly_line': ["....XXX.....", "...X...X....", "...X.X.X....", "....XXX.....", ".....X......", ".....X......", "..oo.X.oo...", ".oXXoXoXXo..",
                      "oooooooooooo", "XXXXXXXXXXXX", "X.X.X.X.X.X.", "XXXXXXXXXXXX"],
    'greenhouse': [".....X......", "....XXX.....", "...XXoXX....", "..XXooXXX...", "...XXoXX....", ".....X......", ".....X..X...", "..X..X.XX...",
                   "..XX.XXX....", "...XXX......", ".....X......", "oooooooooooo"],
    'firework_launcher': ["X.....X....X", "..X..X..X...", "....XXX.....", "...XXXXX....", "....XXX.....", ".....X......", ".....o......", ".....o......",
                          "....ooo.....", "...ooooo....", "..XXXXXXX...", "..XXXXXXX..."],
    'sound_system': ["......XXXX..", "......X..X..", "......X..X..", "......X..X..", "......X..X..", "......X..X..", "..XXXXX..X..", ".XXXXXX..X..",
                     ".XXXXX..XX..", "..XXX..XXX..", "......XXX...", "............"],
    'vending_machine': ["..XXXXXXX...", "..X.....X...", "..X.ooo.X...", "..X.....X...", "..X.ooo.X...", "..X.....X...", "..X.ooo.X...", "..XXXXXXX...",
                        "..X..XX.X...", "..XXXXXXX...", "............", "............"],
}

M9 = {
    'rolling_mill': ((148, 163, 184), (226, 232, 240)),
    'wire_drawer': ((245, 158, 11), (253, 230, 138)),
    'circuit_factory': ((34, 197, 94), (187, 247, 208)),
    'refinery': ((120, 113, 108), (231, 229, 228)),
    'chemical_plant': ((168, 85, 247), (233, 213, 255)),
    'assembly_line': ((249, 115, 22), (254, 215, 170)),
    'greenhouse': ((74, 222, 128), (220, 252, 231)),
    'firework_launcher': ((244, 63, 94), (254, 205, 211)),
    'sound_system': ((232, 121, 249), (250, 232, 255)),
    'vending_machine': ((239, 68, 68), (254, 202, 202)),
}


def screen(mid, on):
    col, light = M9[mid]
    im = Image.new('RGBA', (16, 16), (10, 12, 18, 255))
    p = im.load()
    for y in range(16):
        for x in range(16):
            k = 8 - y // 2
            p[x, y] = (10 + k, 12 + k, 20 + k, 255)
            if x in (0, 15) or y in (0, 15): p[x, y] = (34, 38, 50, 255)
    for y, row in enumerate(GLYPH[mid]):
        for x, ch in enumerate(row):
            if ch == '.': continue
            c = (light if ch == 'X' else col) if on else tuple(int(v * 0.45) for v in (col if ch == 'X' else (60, 66, 80)))
            p[x + 2, y + 2] = c + (255,)
    if on:
        for y in range(1, 15, 3):
            for x in range(1, 15):
                r, g, b, a = p[x, y]
                p[x, y] = (min(255, r + 10), min(255, g + 10), min(255, b + 14), a)
    return im


def glow(mid):
    col, light = M9[mid]
    im = Image.new('RGBA', (16, 16))
    p = im.load()
    for y in range(16):
        for x in range(16):
            t = max(0.0, 1 - (abs(x - 7.5) + abs(y - 7.5)) / 15)
            p[x, y] = tuple(int(col[i] + (light[i] - col[i]) * t) for i in range(3)) + (255,)
    return im


def cube(t, cull=True):
    f = {}
    for d in ('north', 'south', 'east', 'west', 'up', 'down'):
        f[d] = {"texture": t, **({"cullface": d} if cull else {})}
    return f


def el(fr, to, faces, **kw):
    e = {"from": fr, "to": to, "faces": faces}
    e.update(kw)
    return e


def faces(tex, uv=None, tint=False, cull=None):
    f = {}
    for d, t in tex.items():
        f[d] = {"texture": t}
        if uv and d in uv: f[d]["uv"] = uv[d]
        if tint: f[d]["tintindex"] = 0
        if cull and d in cull: f[d]["cullface"] = d
    return f


BODY = {'#frame', '#pillar', '#panel', '#top', '#vent', '#dark', '#grill', '#solar', '#coil'}


def add_tint(model):
    for e in model.get('elements', []):
        for d, f in e.get('faces', {}).items():
            if f.get('texture') in BODY: f['tintindex'] = 0
    return model


# ---------------------------------------------------------------------- modeles speciaux
def model_greenhouse(on):
    tx = {"frame": "rebirthtech:block/frame", "glass": "minecraft:block/glass", "top": "rebirthtech:block/machine_top2",
          "scr": f"rebirthtech:block/greenhouse_screen{'_on' if on else ''}", "soil": "minecraft:block/farmland_moist", "particle": "rebirthtech:block/frame"}
    els = [el([0, 0, 0], [16, 3, 16], faces({d: '#frame' for d in ('north', 'south', 'east', 'west', 'down')} | {'up': '#soil'}, tint=False)),
           el([0, 15, 0], [16, 16, 16], faces({d: '#frame' for d in ('north', 'south', 'east', 'west', 'up', 'down')})),
           el([1, 3, 1], [15, 15, 15], faces({d: '#glass' for d in ('north', 'south', 'east', 'west', 'up')})),
           el([5, 1, -0.01], [11, 2.5, 0], faces({'north': '#scr'}), shade=False)]
    for (x, z) in ((0, 0), (14, 0), (0, 14), (14, 14)):
        els.append(el([x, 3, z], [x + 2, 15, z + 2], faces({d: '#frame' for d in ('north', 'south', 'east', 'west')})))
    m = {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "textures": tx, "elements": els}
    for e in m['elements']:
        for f in e['faces'].values():
            if f['texture'] == '#frame': f['tintindex'] = 0
    return m


def model_vending(on):
    tx = {"panel": "rebirthtech:block/vending_side", "glass": "rebirthtech:block/glass_tech", "front": "rebirthtech:block/vending_front",
          "scr": f"rebirthtech:block/vending_machine_screen{'_on' if on else ''}", "top": "rebirthtech:block/machine_top2", "particle": "rebirthtech:block/vending_side"}
    els = [el([0, 0, 2], [16, 16, 16], faces({'south': '#panel', 'east': '#panel', 'west': '#panel', 'up': '#top', 'down': '#top', 'north': '#front'}, tint=True)),
           el([1, 6, 0.5], [11, 15, 2], faces({'north': '#glass', 'east': '#glass', 'west': '#glass', 'up': '#glass'})),
           el([11.5, 9, 1], [15, 13, 2], faces({'north': '#scr'}), shade=False),
           el([0, 0, 0], [16, 1, 2], faces({'north': '#panel', 'up': '#panel', 'east': '#panel', 'west': '#panel', 'down': '#panel'}, tint=True)),
           el([0, 15, 0], [16, 16, 2], faces({'north': '#panel', 'up': '#panel', 'east': '#panel', 'west': '#panel', 'down': '#panel'}, tint=True)),
           el([2, 2, 0.5], [10, 4.5, 2], faces({'north': '#front', 'up': '#front'}))]
    return {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "textures": tx, "elements": els}


def model_sound(on):
    tx = {"panel": "rebirthtech:block/speaker_side", "cone": "rebirthtech:block/speaker_front", "top": "rebirthtech:block/machine_top2",
          "scr": f"rebirthtech:block/sound_system_screen{'_on' if on else ''}", "particle": "rebirthtech:block/speaker_side"}
    els = [el([1, 0, 1], [15, 16, 15], faces({'north': '#cone', 'south': '#panel', 'east': '#panel', 'west': '#panel', 'up': '#top', 'down': '#top'}, tint=True)),
           el([5, 14, 0.5], [11, 15.5, 1], faces({'north': '#scr'}), shade=False)]
    return {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "textures": tx, "elements": els}


def model_launcher(on):
    tx = {"frame": "rebirthtech:block/frame", "tube": "rebirthtech:block/launcher_tube", "hole": "rebirthtech:block/vent",
          "scr": f"rebirthtech:block/firework_launcher_screen{'_on' if on else ''}", "particle": "rebirthtech:block/frame"}
    els = [el([0, 0, 0], [16, 6, 16], faces({d: '#frame' for d in ('north', 'south', 'east', 'west', 'up', 'down')}, tint=True)),
           el([4, 6, 4], [12, 16, 12], faces({'north': '#tube', 'south': '#tube', 'east': '#tube', 'west': '#tube', 'up': '#hole'}, tint=True)),
           el([5, 1, -0.01], [11, 5, 0], faces({'north': '#scr'}), shade=False)]
    return {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "textures": tx, "elements": els}


def model_arcade():
    tx = {"side": "rebirthtech:block/arcade_side", "front": "rebirthtech:block/arcade_front", "top": "rebirthtech:block/arcade_top", "particle": "rebirthtech:block/arcade_side"}
    els = [el([1, 0, 3], [15, 16, 15], faces({'north': '#front', 'south': '#side', 'east': '#side', 'west': '#side', 'up': '#top', 'down': '#top'}),),
           el([1, 6, 0], [15, 8, 3], faces({'north': '#top', 'up': '#top', 'east': '#side', 'west': '#side', 'down': '#side'}))]
    return {"parent": "minecraft:block/block", "textures": tx, "elements": els,
            "display": {"gui": {"rotation": [30, 225, 0], "scale": [0.6, 0.6, 0.6]}}}


def tex_vending_side():
    b = (185, 28, 28)
    im = metal(b, noise=5)
    p = im.load()
    for y in range(6, 26):
        for x in (4, 5): p[x, y] = (255, 255, 255, 255) if y % 4 else (240, 200, 200, 255)
    return im


def tex_vending_front():
    b = (153, 27, 27)
    im = metal(b, noise=4)
    p = im.load()
    for y in range(4, 10):
        for x in range(4, 20): p[x, y] = (15, 15, 20, 255)
    for x in range(6, 18): p[x, 7] = (60, 60, 70, 255)
    return im


def tex_speaker_side():
    b = (40, 40, 48)
    im = metal(b, noise=8)
    p = im.load()
    for y in range(3, 29):
        for x in range(3, 29):
            if (x + y) % 4 == 0: p[x, y] = shade(p[x, y], 1.15)
    return im


def tex_speaker_front():
    im = tex_speaker_side()
    p = im.load()
    for (cx, cy, r) in ((15.5, 20, 9), (15.5, 7, 4)):
        for y in range(32):
            for x in range(32):
                d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
                if d < r:
                    t = d / r
                    p[x, y] = (30, 30, 36, 255) if t > 0.85 else lerp((70, 70, 82), (20, 20, 26), t) if t > 0.25 else (232, 121, 249, 255) if t < 0.12 else (60, 60, 70, 255)
    return im


def tex_launcher_tube():
    b = (244, 63, 94)
    im = new()
    p = im.load()
    for y in range(32):
        for x in range(32):
            p[x, y] = shade(b + (255,), 1.15 - abs(x - 15.5) / 40)
            if y % 10 in (0, 1): p[x, y] = (40, 42, 50, 255) if y % 10 == 0 else (250, 250, 250, 255)
    return im


def tex_arcade_side():
    im = metal((28, 25, 40), noise=8)
    p = im.load()
    for y in range(32):
        for x in range(32):
            if 18 < x + y * 0.6 < 22: p[x, y] = (255, 46, 136, 255)
            if 23 < x + y * 0.6 < 26: p[x, y] = (34, 211, 238, 255)
    return im


def tex_arcade_front():
    im = metal((28, 25, 40), noise=6)
    p = im.load()
    for y in range(3, 17):
        for x in range(3, 29):
            p[x, y] = (8, 8, 20, 255) if 4 <= y <= 15 and 4 <= x <= 27 else (255, 46, 136, 255)
    # mini ecran de jeu : blocs qui tombent
    for (x, y, c) in ((8, 6, (34, 211, 238)), (9, 6, (34, 211, 238)), (14, 9, (250, 204, 21)), (15, 9, (250, 204, 21)), (15, 10, (250, 204, 21)),
                      (20, 12, (132, 240, 106)), (21, 12, (132, 240, 106)), (6, 14, (167, 139, 250)), (7, 14, (167, 139, 250)), (8, 14, (167, 139, 250))):
        p[x, y] = c + (255,)
    for x in range(4, 28): p[x, 15] = (60, 60, 80, 255)
    # boutons
    for (cx, c) in ((9, (255, 46, 136)), (16, (34, 211, 238)), (23, (250, 204, 21))):
        for y in range(22, 26):
            for x in range(cx - 2, cx + 2): p[x, y] = c + (255,)
    for y in range(26, 32):
        for x in range(10, 22): p[x, y] = (18, 16, 26, 255)
    return im


def tex_arcade_top():
    im = metal((28, 25, 40), noise=6)
    p = im.load()
    for (cx, cy, c) in ((8, 16, (40, 40, 48)), (20, 14, (255, 46, 136)), (25, 18, (34, 211, 238))):
        for y in range(cy - 2, cy + 2):
            for x in range(cx - 2, cx + 2): p[x, y] = c + (255,)
    for y in range(10, 16): p[8, y] = (200, 200, 210, 255)
    return im


# ====================================================================== generation
blocks_simple = {}  # id -> texture name (cube_all)


def cube_all(bid, tex, render=None, light=False):
    m = {"parent": "minecraft:block/cube_all", "textures": {"all": f"rebirthtech:block/{tex}"}}
    if render: m["render_type"] = render
    if light:
        m = {"parent": "minecraft:block/block", "textures": {"all": f"rebirthtech:block/{tex}", "particle": f"rebirthtech:block/{tex}"},
             "elements": [el([0, 0, 0], [16, 16, 16], cube('#all'), forge_data={"block_light": 15, "sky_light": 15}, shade=False)]}
    W(f'{A}/models/block/{bid}.json', m)
    W(f'{A}/blockstates/{bid}.json', {"variants": {"": {"model": f"rebirthtech:block/{bid}"}}})
    W(f'{A}/models/item/{bid}.json', {"parent": f"rebirthtech:block/{bid}"})


def pillar(bid, side, end, render=None):
    m = {"parent": "minecraft:block/cube_column", "textures": {"side": f"rebirthtech:block/{side}", "end": f"rebirthtech:block/{end}"}}
    if render: m["render_type"] = render
    W(f'{A}/models/block/{bid}.json', m)
    m2 = {"parent": "minecraft:block/cube_column_horizontal", "textures": m["textures"]}
    if render: m2["render_type"] = render
    W(f'{A}/models/block/{bid}_horizontal.json', m2)
    W(f'{A}/blockstates/{bid}.json', {"variants": {
        "axis=y": {"model": f"rebirthtech:block/{bid}"},
        "axis=z": {"model": f"rebirthtech:block/{bid}_horizontal", "x": 90},
        "axis=x": {"model": f"rebirthtech:block/{bid}_horizontal", "x": 90, "y": 90}}})
    W(f'{A}/models/item/{bid}.json', {"parent": f"rebirthtech:block/{bid}"})


def rod(bid, tex, r, glow=False, render="minecraft:cutout"):
    a, b = 8 - r, 8 + r
    e = el([a, 0, a], [b, 16, b], {
        "north": {"texture": "#t", "uv": [a, 0, b, 16]}, "south": {"texture": "#t", "uv": [a, 0, b, 16]},
        "east": {"texture": "#t", "uv": [a, 0, b, 16]}, "west": {"texture": "#t", "uv": [a, 0, b, 16]},
        "up": {"texture": "#t", "uv": [a, a, b, b], "cullface": "up"}, "down": {"texture": "#t", "uv": [a, a, b, b], "cullface": "down"}})
    if glow:
        e["forge_data"] = {"block_light": 15, "sky_light": 15}
        e["shade"] = False
    m = {"parent": "minecraft:block/block", "render_type": render, "textures": {"t": f"rebirthtech:block/{tex}", "particle": f"rebirthtech:block/{tex}"}, "elements": [e]}
    W(f'{A}/models/block/{bid}.json', m)
    W(f'{A}/blockstates/{bid}.json', {"variants": {
        "axis=y": {"model": f"rebirthtech:block/{bid}"},
        "axis=z": {"model": f"rebirthtech:block/{bid}", "x": 90},
        "axis=x": {"model": f"rebirthtech:block/{bid}", "x": 90, "y": 90}}})
    W(f'{A}/models/item/{bid}.json', {"parent": f"rebirthtech:block/{bid}"})


LANG = {}
TOOL = {}
LOOT = []
RECIPES = []


def name(bid, fr, en, kind='block'):
    LANG[f'{kind}.rebirthtech.{bid}'] = (fr, en)


def shaped(out, pat, key, n=1):
    RECIPES.append((out, pat, key, n))


# ---------------------------------------------------------------------- neons
NEON = {"white": ((245, 245, 255), "Néon blanc", "White Neon"), "red": ((239, 68, 68), "Néon rouge", "Red Neon"),
        "orange": ((249, 115, 22), "Néon orange", "Orange Neon"), "yellow": ((250, 204, 21), "Néon jaune", "Yellow Neon"),
        "green": ((34, 197, 94), "Néon vert", "Green Neon"), "blue": ((59, 130, 246), "Néon bleu", "Blue Neon"),
        "sky": ((56, 189, 248), "Néon ciel", "Sky Neon"), "teal": ((20, 184, 166), "Néon turquoise", "Teal Neon"),
        "purple": ((147, 51, 234), "Néon pourpre", "Purple Neon"), "magenta": ((217, 70, 239), "Néon magenta", "Magenta Neon"),
        "rose": ((251, 113, 133), "Néon rose", "Rose Neon"), "violet": ((139, 92, 246), "Néon violet", "Violet Neon")}
OLDN = {"cyan": ("Néon cyan", "Cyan Neon"), "pink": ("Néon rose fluo", "Pink Neon"), "lime": ("Néon citron", "Lime Neon"), "amber": ("Néon ambre", "Amber Neon")}
DYE = {"white": "white_dye", "red": "red_dye", "orange": "orange_dye", "yellow": "yellow_dye", "green": "green_dye", "blue": "blue_dye", "sky": "light_blue_dye",
       "teal": "cyan_dye", "purple": "purple_dye", "magenta": "magenta_dye", "rose": "pink_dye", "violet": "purple_dye",
       "cyan": "cyan_dye", "pink": "pink_dye", "lime": "lime_dye", "amber": "orange_dye"}
for c, (rgb, fr, en) in NEON.items():
    save(recolor_neon(rgb), 'block', f'neon_{c}')
    cube_all(f'neon_{c}', f'neon_{c}', light=True)
    name(f'neon_{c}', fr, en)
    LOOT.append(f'neon_{c}')
    shaped(f'neon_{c}', ["GDG", "DSD", "GDG"], {'G': M_ + 'glass', 'D': M_ + 'glowstone_dust', 'S': M_ + DYE[c]}, 4)
OLDRGB = {"cyan": (34, 211, 238), "pink": (255, 46, 136), "lime": (132, 240, 106), "amber": (255, 176, 32)}


def tex_tube(rgb):
    """tube neon : coeur presque blanc, bords de la couleur (16x16, lu en bande verticale)"""
    im = new(16)
    p = im.load()
    for y in range(16):
        for x in range(16):
            d = min(1.0, abs(x - 7.5) / 2.0)
            core = lerp((255, 255, 255), rgb, min(1.0, 0.25 + d * 0.9))
            if y in (0, 15): core = shade(core, 0.8)
            p[x, y] = core
    return im


for c in list(OLDN) + list(NEON):
    save(tex_tube(OLDRGB[c] if c in OLDRGB else NEON[c][0]), 'block', f'neon_tube_{c}')
    rod(f'neon_tube_{c}', f'neon_tube_{c}', 2, glow=True)
    fr = OLDN[c][0] if c in OLDN else NEON[c][1]
    en = OLDN[c][1] if c in OLDN else NEON[c][2]
    name(f'neon_tube_{c}', 'Tube ' + fr[0].lower() + fr[1:], en + ' Tube')
    LOOT.append(f'neon_tube_{c}')
    shaped(f'neon_tube_{c}', ["N", "N", "N"], {'N': T_ + f'neon_{c}'}, 8)

# ---------------------------------------------------------------------- deco industrielle
save(tex_grate(), 'block', 'metal_grate'); cube_all('metal_grate', 'metal_grate', render='minecraft:cutout')
name('metal_grate', 'Grille métallique', 'Metal Grate')
shaped('metal_grate', ["B B", " P ", "B B"], {'B': M_ + 'iron_bars', 'P': T_ + 'iron_plate'}, 4)
# passerelle = dalle ajouree
W(f'{A}/models/block/catwalk.json', {"parent": "minecraft:block/slab", "render_type": "minecraft:cutout", "textures": {"bottom": T_ + "block/metal_grate", "top": T_ + "block/metal_grate", "side": T_ + "block/metal_grate"}})
W(f'{A}/models/block/catwalk_top.json', {"parent": "minecraft:block/slab_top", "render_type": "minecraft:cutout", "textures": {"bottom": T_ + "block/metal_grate", "top": T_ + "block/metal_grate", "side": T_ + "block/metal_grate"}})
W(f'{A}/blockstates/catwalk.json', {"variants": {"type=bottom": {"model": T_ + "block/catwalk"}, "type=top": {"model": T_ + "block/catwalk_top"}, "type=double": {"model": T_ + "block/metal_grate"}}})
W(f'{A}/models/item/catwalk.json', {"parent": T_ + "block/catwalk"})
name('catwalk', 'Passerelle', 'Catwalk')
shaped('catwalk', ["GGG"], {'G': T_ + 'metal_grate'}, 6)
for bid, fn, fr, en, rec in (('steel_sheet', tex_steel_sheet, "Tôle d'acier", 'Steel Sheet', (["PP", "PP"], {'P': T_ + 'iron_plate'}, 4)),
                             ('rusty_sheet', tex_rusty, 'Tôle rouillée', 'Rusty Sheet', (["SW"], {'S': T_ + 'steel_sheet', 'W': M_ + 'water_bucket'}, 1)),
                             ('riveted_plate', tex_riveted, 'Plaque rivetée', 'Riveted Plate', (["NPN", "P P", "NPN"], {'N': M_ + 'iron_nugget', 'P': T_ + 'iron_plate'}, 4)),
                             ('hazard_block', tex_hazard, 'Bloc danger', 'Hazard Block', (["YB", "BY"], {'Y': M_ + 'yellow_dye', 'B': T_ + 'steel_sheet'}, 2)),
                             ('vent_block', tex_vent, "Bloc d'aération", 'Vent Block', (["B", "P", "B"], {'B': M_ + 'iron_bars', 'P': T_ + 'iron_plate'}, 2)),
                             ('led_panel', tex_led, 'Panneau LED', 'LED Panel', (["GGG", "DCD"], {'G': M_ + 'glass_pane', 'D': M_ + 'glowstone_dust', 'C': T_ + 'circuit'}, 4)),
                             ('steel_block', tex_steel_block, "Bloc d'acier", 'Steel Block', (["RRR", "RRR", "RRR"], {'R': T_ + 'iron_rod'}, 2)),
                             ('scaffold_frame', tex_scaffold, "Cadre d'échafaudage", 'Scaffold Frame', (["R R", " R ", "R R"], {'R': T_ + 'iron_rod'}, 4)),
                             ('reinforced_glass', tex_reinforced_glass, 'Verre renforcé', 'Reinforced Glass', ([" R ", "RGR", " R "], {'R': T_ + 'iron_rod', 'G': M_ + 'glass'}, 2)),
                             ('asphalt', tex_asphalt, 'Asphalte', 'Asphalt', None)):
    save(fn(), 'block', bid)
    cube_all(bid, bid, render='minecraft:cutout' if bid in ('scaffold_frame', 'reinforced_glass') else None, light=bid == 'led_panel')
    name(bid, fr, en)
    if rec: shaped(bid, rec[0], rec[1], rec[2])
# poutre + tuyau
save(tex_beam_side(), 'block', 'industrial_beam'); save(tex_beam_end(), 'block', 'industrial_beam_end')
pillar('industrial_beam', 'industrial_beam', 'industrial_beam_end')
name('industrial_beam', 'Poutre industrielle', 'Industrial Beam')
shaped('industrial_beam', ["R", "R", "R"], {'R': T_ + 'iron_rod'}, 3)
save(tex_pipe(), 'block', 'deco_pipe')
rod('deco_pipe', 'deco_pipe', 4)
name('deco_pipe', 'Tuyau de déco', 'Decorative Pipe')
shaped('deco_pipe', ["P", "P"], {'P': T_ + 'iron_plate'}, 6)
# lampe cage
save(tex_cage_core(), 'block', 'cage_lamp_core'); save(tex_cage_metal(), 'block', 'cage_lamp_cage')
W(f'{A}/models/block/cage_lamp.json', {"parent": "minecraft:block/block", "render_type": "minecraft:cutout",
    "textures": {"core": T_ + "block/cage_lamp_core", "cage": T_ + "block/cage_lamp_cage", "base": T_ + "block/frame", "particle": T_ + "block/cage_lamp_cage"},
    "elements": [el([5, 1, 5], [11, 9, 11], faces({d: '#core' for d in ('north', 'south', 'east', 'west', 'up')}), forge_data={"block_light": 15, "sky_light": 15}, shade=False),
                 el([4, 0, 4], [12, 10, 12], faces({d: '#cage' for d in ('north', 'south', 'east', 'west')})),
                 el([4, 0, 4], [12, 1, 12], faces({d: '#base' for d in ('north', 'south', 'east', 'west', 'up', 'down')})),
                 el([4, 9, 4], [12, 10, 12], faces({d: '#base' for d in ('north', 'south', 'east', 'west', 'up', 'down')}))]})
W(f'{A}/blockstates/cage_lamp.json', {"variants": {"": {"model": T_ + "block/cage_lamp"}}})
W(f'{A}/models/item/cage_lamp.json', {"parent": T_ + "block/cage_lamp"})
name('cage_lamp', 'Lampe cage', 'Cage Lamp')
shaped('cage_lamp', [" R ", "BGB", " P "], {'R': T_ + 'iron_rod', 'B': M_ + 'iron_bars', 'G': M_ + 'glowstone', 'P': T_ + 'iron_plate'}, 2)
# escaliers, dalle, barriere en acier
st = T_ + "block/steel_block"
for suf, parent in (('', 'stairs'), ('_inner', 'inner_stairs'), ('_outer', 'outer_stairs')):
    W(f'{A}/models/block/steel_stairs{suf}.json', {"parent": f"minecraft:block/{parent}", "textures": {"bottom": st, "top": st, "side": st}})
variants = {}
for facing, y0 in (('east', 0), ('south', 90), ('west', 180), ('north', 270)):
    for half in ('bottom', 'top'):
        for shape in ('straight', 'inner_left', 'inner_right', 'outer_left', 'outer_right'):
            mdl = T_ + 'block/steel_stairs' + ('' if shape == 'straight' else '_inner' if shape.startswith('inner') else '_outer')
            y = y0
            if shape in ('inner_left', 'outer_left'): y = (y - 90) % 360
            v = {"model": mdl}
            if half == 'top':
                v["x"] = 180
                if shape in ('inner_left', 'outer_left'): y = (y + 90) % 360
                elif shape in ('inner_right', 'outer_right'): y = (y + 90) % 360
            if y: v["y"] = y
            v["uvlock"] = True
            variants[f"facing={facing},half={half},shape={shape}"] = v
W(f'{A}/blockstates/steel_stairs.json', {"variants": variants})
W(f'{A}/models/item/steel_stairs.json', {"parent": T_ + "block/steel_stairs"})
name('steel_stairs', "Escalier en acier", 'Steel Stairs')
shaped('steel_stairs', ["S  ", "SS ", "SSS"], {'S': T_ + 'steel_block'}, 4)
W(f'{A}/models/block/steel_slab.json', {"parent": "minecraft:block/slab", "textures": {"bottom": st, "top": st, "side": st}})
W(f'{A}/models/block/steel_slab_top.json', {"parent": "minecraft:block/slab_top", "textures": {"bottom": st, "top": st, "side": st}})
W(f'{A}/blockstates/steel_slab.json', {"variants": {"type=bottom": {"model": T_ + "block/steel_slab"}, "type=top": {"model": T_ + "block/steel_slab_top"}, "type=double": {"model": T_ + "block/steel_block"}}})
W(f'{A}/models/item/steel_slab.json', {"parent": T_ + "block/steel_slab"})
name('steel_slab', "Dalle en acier", 'Steel Slab')
shaped('steel_slab', ["SSS"], {'S': T_ + 'steel_block'}, 6)
W(f'{A}/models/block/metal_fence_post.json', {"parent": "minecraft:block/fence_post", "textures": {"texture": st}})
W(f'{A}/models/block/metal_fence_side.json', {"parent": "minecraft:block/fence_side", "textures": {"texture": st}})
W(f'{A}/models/block/metal_fence_inventory.json', {"parent": "minecraft:block/fence_inventory", "textures": {"texture": st}})
W(f'{A}/blockstates/metal_fence.json', {"multipart": [
    {"apply": {"model": T_ + "block/metal_fence_post"}},
    {"when": {"north": "true"}, "apply": {"model": T_ + "block/metal_fence_side", "uvlock": True}},
    {"when": {"east": "true"}, "apply": {"model": T_ + "block/metal_fence_side", "y": 90, "uvlock": True}},
    {"when": {"south": "true"}, "apply": {"model": T_ + "block/metal_fence_side", "y": 180, "uvlock": True}},
    {"when": {"west": "true"}, "apply": {"model": T_ + "block/metal_fence_side", "y": 270, "uvlock": True}}]})
W(f'{A}/models/item/metal_fence.json', {"parent": T_ + "block/metal_fence_inventory"})
name('metal_fence', 'Barrière en acier', 'Steel Fence')
shaped('metal_fence', ["RSR", "RSR"], {'R': T_ + 'iron_rod', 'S': T_ + 'steel_block'}, 6)
# marquage routier (oriente)
for bid, col, dbl, fr, en in (('asphalt_line', (240, 240, 240), False, 'Asphalte (ligne blanche)', 'Asphalt (white line)'),
                              ('asphalt_line_yellow', (250, 204, 21), True, 'Asphalte (ligne jaune)', 'Asphalt (yellow line)')):
    save(tex_asphalt_line(col, dbl), 'block', bid)
    W(f'{A}/models/block/{bid}.json', {"parent": "minecraft:block/cube_bottom_top",
                                       "textures": {"top": f"{T_}block/{bid}", "bottom": T_ + "block/asphalt", "side": T_ + "block/asphalt"}})
    W(f'{A}/blockstates/{bid}.json', {"variants": {f"facing={f}": ({"model": f"{T_}block/{bid}"} | ({"y": y} if y else {}))
                                                   for f, y in (('north', 0), ('east', 90), ('south', 0), ('west', 90))}})
    W(f'{A}/models/item/{bid}.json', {"parent": f"{T_}block/{bid}"})
    name(bid, fr, en)
name('asphalt', 'Asphalte', 'Asphalt')
for c, rgb, fr, en in (('white', (236, 240, 246), 'Plastique blanc', 'White Plastic'), ('black', (32, 32, 40), 'Plastique noir', 'Black Plastic'),
                       ('red', (220, 38, 38), 'Plastique rouge', 'Red Plastic'), ('blue', (37, 99, 235), 'Plastique bleu', 'Blue Plastic')):
    save(tex_plastic(rgb), 'block', f'plastic_{c}')
    cube_all(f'plastic_{c}', f'plastic_{c}')
    name(f'plastic_{c}', 'Bloc de ' + fr.lower(), en + ' Block')

DECO = ['metal_grate', 'catwalk', 'steel_sheet', 'rusty_sheet', 'riveted_plate', 'hazard_block', 'vent_block', 'industrial_beam', 'deco_pipe', 'cage_lamp',
        'led_panel', 'reinforced_glass', 'steel_block', 'steel_stairs', 'steel_slab', 'metal_fence', 'scaffold_frame', 'asphalt', 'asphalt_line', 'asphalt_line_yellow',
        'plastic_white', 'plastic_black', 'plastic_red', 'plastic_blue']
LOOT += DECO

# ---------------------------------------------------------------------- machines
src_model = json.load(open(A + '/models/block/plate_press.json', encoding='utf-8'))
src_on = json.load(open(A + '/models/block/plate_press_on.json', encoding='utf-8'))
src_bs = json.load(open(A + '/blockstates/plate_press.json', encoding='utf-8'))
MNAMES = {'rolling_mill': ('Laminoir', 'Rolling Mill', 'Lingots → tiges'), 'wire_drawer': ('Tréfilerie', 'Wire Drawer', 'Tiges → fils'),
          'circuit_factory': ('Usine de circuits', 'Circuit Factory', 'Plaques, processeurs, puces'), 'refinery': ('Raffinerie', 'Refinery', 'Charbon, pétrole → goudron'),
          'chemical_plant': ('Usine chimique', 'Chemical Plant', 'Goudron → plastique, caoutchouc'), 'assembly_line': ('Chaîne de montage', 'Assembly Line', '3 tapis roulants derrière elle'),
          'greenhouse': ('Serre automatique', 'Greenhouse', 'Une graine dedans, elle pousse seule'), 'firework_launcher': ("Lance-feux d'artifice", 'Firework Launcher', 'Confettis, fusées, grand final'),
          'sound_system': ('Sono', 'Sound System', 'Musique par lien (WaterMedia)'), 'vending_machine': ('Distributeur', 'Vending Machine', 'Snacks et boissons contre des pièces')}
SPECIAL = {'greenhouse': model_greenhouse, 'vending_machine': model_vending, 'sound_system': model_sound, 'firework_launcher': model_launcher}
for mid in M9:
    for suf, on in (('_screen', False), ('_screen_on', True)):
        save(screen(mid, on), 'block', mid + suf)
    save(glow(mid), 'block', mid + '_glow')
    if mid in SPECIAL:
        W(f'{A}/models/block/{mid}.json', SPECIAL[mid](False))
        W(f'{A}/models/block/{mid}_on.json', SPECIAL[mid](True))
    else:
        for nm, src in ((mid, src_model), (mid + '_on', src_on)):
            W(f'{A}/models/block/{nm}.json', json.loads(json.dumps(src).replace('plate_press', mid)))
    W(f'{A}/blockstates/{mid}.json', json.loads(json.dumps(src_bs).replace('plate_press', mid)))
    W(f'{A}/models/item/{mid}.json', {"parent": f"rebirthtech:block/{mid}_on"})
    name(mid, MNAMES[mid][0], MNAMES[mid][1])
    TOOL[mid] = MNAMES[mid][2]
    LOOT.append(mid)
save(tex_vending_side(), 'block', 'vending_side'); save(tex_vending_front(), 'block', 'vending_front')
save(tex_speaker_side(), 'block', 'speaker_side'); save(tex_speaker_front(), 'block', 'speaker_front')
save(tex_launcher_tube(), 'block', 'launcher_tube')

shaped('rolling_mill', ["PGP", "GMG", "PCP"], {'P': T_ + 'iron_plate', 'G': M_ + 'piston', 'M': T_ + 'machine_frame', 'C': T_ + 'circuit'})
shaped('wire_drawer', ["PRP", "OMO", "PCP"], {'P': T_ + 'iron_plate', 'R': T_ + 'iron_rod', 'O': T_ + 'motor', 'M': T_ + 'machine_frame', 'C': T_ + 'circuit'})
shaped('circuit_factory', ["WCW", "OMO", "PAP"], {'W': T_ + 'copper_wire', 'C': T_ + 'circuit', 'O': T_ + 'motor', 'M': T_ + 'machine_frame', 'P': T_ + 'copper_plate', 'A': T_ + 'advanced_circuit'})
shaped('refinery', ["PBP", "RMR", "PCP"], {'P': T_ + 'iron_plate', 'B': M_ + 'blast_furnace', 'R': T_ + 'iron_rod', 'M': T_ + 'machine_frame', 'C': T_ + 'circuit'})
shaped('chemical_plant', ["GWG", "OMO", "PCP"], {'G': M_ + 'glass', 'W': M_ + 'water_bucket', 'O': T_ + 'motor', 'M': T_ + 'machine_frame', 'P': T_ + 'iron_plate', 'C': T_ + 'circuit'})
shaped('assembly_line', ["RAR", "OMO", "PXP"], {'R': T_ + 'iron_rod', 'A': M_ + 'piston', 'O': T_ + 'motor', 'M': T_ + 'machine_frame', 'P': T_ + 'iron_plate', 'X': T_ + 'processor'})
shaped('greenhouse', ["GGG", "GMG", "DCD"], {'G': M_ + 'glass', 'M': T_ + 'machine_frame', 'D': M_ + 'dirt', 'C': T_ + 'circuit'})
shaped('firework_launcher', [" T ", "PMP", "PCP"], {'T': M_ + 'dispenser', 'P': T_ + 'iron_plate', 'M': T_ + 'machine_frame', 'C': T_ + 'circuit'})
shaped('sound_system', ["NJN", "NMN", "PCP"], {'N': M_ + 'note_block', 'J': M_ + 'jukebox', 'M': T_ + 'machine_frame', 'P': T_ + 'iron_plate', 'C': T_ + 'circuit'})
shaped('vending_machine', ["PGP", "PMP", "PCP"], {'P': T_ + 'iron_plate', 'G': M_ + 'glass_pane', 'M': T_ + 'machine_frame', 'C': T_ + 'circuit'})

# ---------------------------------------------------------------------- borne d'arcade
save(tex_arcade_side(), 'block', 'arcade_side'); save(tex_arcade_front(), 'block', 'arcade_front'); save(tex_arcade_top(), 'block', 'arcade_top')
W(f'{A}/models/block/arcade_cabinet.json', model_arcade())
W(f'{A}/blockstates/arcade_cabinet.json', {"variants": {f"facing={f}": ({"model": T_ + "block/arcade_cabinet"} | ({"y": y} if y else {}))
                                                        for f, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}})
W(f'{A}/models/item/arcade_cabinet.json', {"parent": T_ + "block/arcade_cabinet"})
name('arcade_cabinet', "Borne d'arcade", 'Arcade Cabinet')
LOOT.append('arcade_cabinet')
shaped('arcade_cabinet', ["PGP", "PCP", "PBP"], {'P': T_ + 'iron_plate', 'G': M_ + 'glass_pane', 'C': T_ + 'circuit', 'B': M_ + 'stone_button'})

# ---------------------------------------------------------------------- objets
ITEMS = {'iron_rod': (ico_rod((190, 196, 208)), 'Tige de fer', 'Iron Rod'), 'copper_rod': (ico_rod((214, 120, 70)), 'Tige de cuivre', 'Copper Rod'),
         'gold_rod': (ico_rod((250, 204, 21)), "Tige d'or", 'Gold Rod'), 'copper_wire': (ico_wire((214, 120, 70)), 'Fil de cuivre', 'Copper Wire'),
         'gold_wire': (ico_wire((250, 204, 21)), "Fil d'or", 'Gold Wire'), 'circuit_board': (ico_board(), 'Plaque de circuit', 'Circuit Board'),
         'processor': (ico_processor(), 'Processeur', 'Processor'), 'chip': (ico_chip(), 'Puce', 'Chip'), 'tar': (ico_tar(), 'Goudron', 'Tar'),
         'plastic': (ico_plastic(), 'Plastique', 'Plastic'), 'rubber': (ico_rubber(), 'Caoutchouc', 'Rubber'), 'robot_arm': (ico_robot_arm(), 'Bras robotique', 'Robot Arm')}
KITS = {'gold': ((255, 211, 107), 'Doré', 'Gold'), 'carbon': ((90, 95, 110), 'Carbone', 'Carbon'), 'retro': ((216, 180, 138), 'Rétro', 'Retro'),
        'ice': ((168, 230, 255), 'Glace', 'Ice'), 'rose': ((255, 158, 200), 'Rose bonbon', 'Candy Pink'), 'reset': ((245, 245, 245), "d'origine", 'Default')}
for k, (rgb, fr, en) in KITS.items():
    ITEMS[f'skin_kit_{k}'] = (ico_kit(rgb), f'Kit de peinture ({fr})', f'Paint Kit ({en})')
KITDYE = {'gold': 'gold_ingot', 'carbon': 'coal', 'retro': 'brown_dye', 'ice': 'packed_ice', 'rose': 'pink_dye', 'reset': 'white_dye'}
for k, d in KITDYE.items():
    shaped(f'skin_kit_{k}', [" P ", "PDP", " B "], {'P': T_ + 'iron_plate', 'D': M_ + d, 'B': M_ + 'bucket'}, 4)
for iid, (im, fr, en) in ITEMS.items():
    save(im.resize((16, 16), Image.NEAREST), 'item', iid)
    W(f'{A}/models/item/{iid}.json', {"parent": "minecraft:item/generated", "textures": {"layer0": f"rebirthtech:item/{iid}"}})
    name(iid, fr, en, 'item')

# ---------------------------------------------------------------------- teinte (kits de peinture) sur TOUTES les machines
mt = open('/home/claude/rebirth-tech/src/main/java/rebirth/tech/MachineType.java', encoding='utf-8').read()
import re
mids = re.findall(r'^\s+[A-Z_0-9]+\("([a-z_0-9]+)"', mt, re.M)
tinted = 0
for mid in mids:
    bsf = f'{A}/blockstates/{mid}.json'
    if not os.path.exists(bsf): continue
    models = set()
    for v in json.load(open(bsf)).get('variants', {}).values():
        models.add(v['model'].split(':')[1])
    for m in models:
        mf = f'{A}/models/{m}.json'
        if not os.path.exists(mf): continue
        mm = json.load(open(mf, encoding='utf-8'))
        if 'elements' not in mm: continue
        before = json.dumps(mm)
        add_tint(mm)
        if json.dumps(mm) != before:
            json.dump(mm, open(mf, 'w', encoding='utf-8'), indent=1, ensure_ascii=False)
            tinted += 1

# ---------------------------------------------------------------------- donnees : loots, recettes, langues, tags
for b in LOOT:
    if b in ('catwalk', 'steel_slab'):
        W(f'{D}/loot_tables/blocks/{b}.json', {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": T_ + b, "functions": [
            {"function": "minecraft:set_count", "count": 2, "conditions": [{"condition": "minecraft:block_state_property", "block": T_ + b, "properties": {"type": "double"}}]},
            {"function": "minecraft:explosion_decay"}]}]}]})
    else:
        W(f'{D}/loot_tables/blocks/{b}.json', {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": T_ + b}],
                                                                                    "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
for (out, pat, key, n) in RECIPES:
    W(f'{D}/recipes/{out}.json', {"type": "minecraft:crafting_shaped", "pattern": pat, "key": {k: {"item": v} for k, v in key.items()},
                                  "result": {"item": T_ + out, "count": n}})
for lang, idx in (('fr_fr', 0), ('en_us', 1)):
    f = f'{A}/lang/{lang}.json'
    L = json.load(open(f, encoding='utf-8'))
    for k, v in LANG.items(): L[k] = v[idx]
    for mid, tip in TOOL.items(): L[f'tooltip.rebirthtech.{mid}'] = tip
    W(f, L)
tagf = RES + '/data/minecraft/tags/blocks/mineable/pickaxe.json'
tg = json.load(open(tagf))
tg["values"] = sorted(set(tg["values"] + [T_ + b for b in LOOT if not b.startswith('plastic_')]))
W(tagf, tg)
for tname, vals in (('slabs', ['steel_slab', 'catwalk']), ('stairs', ['steel_stairs']), ('fences', ['metal_fence'])):
    for reg in ('blocks', 'items'):
        tf = f'{RES}/data/minecraft/tags/{reg}/{tname}.json'
        old = json.load(open(tf)) if os.path.exists(tf) else {"replace": False, "values": []}
        old["values"] = sorted(set(old["values"] + [T_ + v for v in vals]))
        W(tf, old)
print('ok v9 :', len(LOOT), 'blocs,', len(ITEMS), 'objets,', len(RECIPES), 'recettes,', tinted, 'modeles teintables')
