"""REBIRTH TECH v6 (REBIRTH v6) : textures HD 32x32 des pieces communes des machines
(chassis, grilles, piliers, panneaux, dessus). A lancer apres gen_v6.py. Copie dans tools/out_v7."""
import os, random
from PIL import Image

R = '/home/claude/rebirth-tech/src/main/resources/assets/rebirthtech/textures/block'
OUT = '/home/claude/rebirth-tech/tools/out_v7/textures/block'
os.makedirs(OUT, exist_ok=True)
N = 32
rnd = random.Random(7)

BASE = (46, 46, 60)      # metal sombre (meme famille que l'ancien)
DARK = (24, 24, 32)
LIGHT = (92, 92, 116)
EDGE = (120, 120, 148)


def c(rgb, k=0, a=255):
    return tuple(max(0, min(255, int(v + k))) for v in rgb) + (a,)


def noise():
    return [[rnd.randint(-4, 4) for _ in range(N)] for _ in range(N)]


def save(im, name):
    im.save(f'{R}/{name}.png')
    im.save(f'{OUT}/{name}.png')


def plate(im, x1, y1, x2, y2, base, nz, bevel=True, grad=10):
    p = im.load()
    for y in range(y1, y2 + 1):
        for x in range(x1, x2 + 1):
            t = (y - y1) / max(1, y2 - y1)
            k = nz[y][x] + int(grad * (0.5 - t))  # leger degrade : plus clair en haut
            p[x, y] = c(base, k)
    if bevel:
        for x in range(x1, x2 + 1):
            p[x, y1] = c(LIGHT, nz[y1][x] // 2)
            p[x, y2] = c(DARK)
        for y in range(y1, y2 + 1):
            p[x1, y] = c(LIGHT, -10 + nz[y][x1] // 2)
            p[x2, y] = c(DARK, 4)


def screw(im, x, y):
    p = im.load()
    p[x, y] = c(EDGE, 20); p[x + 1, y] = c(LIGHT); p[x, y + 1] = c(LIGHT, -10); p[x + 1, y + 1] = c(DARK)


def frame():
    im = Image.new('RGBA', (N, N)); nz = noise()
    plate(im, 0, 0, N - 1, N - 1, BASE, nz)
    # panneau interieur en creux
    p = im.load()
    for y in range(4, N - 4):
        for x in range(4, N - 4):
            p[x, y] = c(BASE, -6 + nz[y][x])
    for x in range(4, N - 4):
        p[x, 4] = c(DARK); p[x, N - 5] = c(LIGHT, -14)
    for y in range(4, N - 4):
        p[4, y] = c(DARK); p[N - 5, y] = c(LIGHT, -14)
    # coins chanfreines + vis
    for (x, y) in [(1, 1), (N - 3, 1), (1, N - 3), (N - 3, N - 3)]:
        screw(im, x, y)
    # fine ligne de soudure au milieu
    for x in range(8, N - 8):
        if x % 3: p[x, N // 2] = c(BASE, -12)
    return im


def vent():
    im = Image.new('RGBA', (N, N)); nz = noise()
    plate(im, 0, 0, N - 1, N - 1, BASE, nz)
    p = im.load()
    for i in range(6):
        y0 = 4 + i * 4
        for x in range(3, N - 3):
            p[x, y0] = c(LIGHT, -6)          # arete de la lame
            p[x, y0 + 1] = c(DARK, -6)       # fente profonde
            p[x, y0 + 2] = c(DARK, -12)
            p[x, y0 + 3] = c(BASE, -14)
        p[2, y0 + 1] = c(DARK); p[N - 3, y0 + 1] = c(DARK)
    return im


def pillar():
    im = Image.new('RGBA', (N, N)); nz = noise()
    p = im.load()
    for y in range(N):
        for x in range(N):
            # profil cylindrique : clair au centre-gauche, sombre sur les bords
            d = abs(x - 12) / 16
            k = int(26 * (1 - d * d)) - 12 + nz[y][x] // 2
            p[x, y] = c((70, 70, 90), k)
    for y in range(0, N, 8):  # bagues
        for x in range(N):
            p[x, y] = c(DARK); p[x, y + 1] = c(EDGE, -10)
    return im


def side_panel():
    im = Image.new('RGBA', (N, N)); nz = noise()
    plate(im, 0, 0, N - 1, N - 1, BASE, nz)
    p = im.load()
    for (y1, y2) in [(5, 13), (18, 26)]:
        plate(im, 4, y1, N - 5, y2, (54, 54, 70), nz, grad=6)
        for x in range(8, N - 8, 4):  # petites lumieres
            p[x, (y1 + y2) // 2] = c((70, 200, 220)) if (x // 4) % 3 == 0 else c(DARK, 6)
    for (x, y) in [(1, 1), (N - 3, 1), (1, N - 3), (N - 3, N - 3)]:
        screw(im, x, y)
    return im


def machine_top():
    im = Image.new('RGBA', (N, N)); nz = noise()
    plate(im, 0, 0, N - 1, N - 1, BASE, nz)
    p = im.load()
    cx = cy = (N - 1) / 2
    for y in range(N):
        for x in range(N):
            r = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            if r < 11.5:
                p[x, y] = c(DARK, 2)
                if r < 10.5 and (x + y) % 2 == 0: p[x, y] = c(BASE, -14)
                if abs(r - 11) < 0.6: p[x, y] = c(EDGE, -6)
            if r < 2.2: p[x, y] = c(LIGHT, 6)
    # pales du ventilateur
    import math
    for k in range(4):
        a = k * math.pi / 2 + 0.4
        for s in range(3, 10):
            x = int(round(cx + s * math.cos(a))); y = int(round(cy + s * math.sin(a)))
            p[x, y] = c(LIGHT, -4); p[min(N - 1, x + 1), y] = c(BASE, 4)
    for (x, y) in [(1, 1), (N - 3, 1), (1, N - 3), (N - 3, N - 3)]:
        screw(im, x, y)
    return im


save(frame(), 'frame')
save(vent(), 'vent')
save(pillar(), 'pillar')
save(side_panel(), 'side_panel')
save(machine_top(), 'machine_top2')
print('gen_v7 OK : frame, vent, pillar, side_panel, machine_top2 en 32x32')
