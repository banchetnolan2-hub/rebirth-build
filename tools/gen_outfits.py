"""v4 : textures des tenues teignables (64x32, calques 1 et 2 + overlay non teint) et icones 16x16."""
from PIL import Image, ImageDraw
import os, random, json
R = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'rebirthplus')
ARM = os.path.join(R, 'textures', 'models', 'armor'); ITEM = os.path.join(R, 'textures', 'item'); MOD = os.path.join(R, 'models', 'item')
OUT = os.path.join(os.path.dirname(__file__), 'out', 'tenues')
for d in (ARM, ITEM, MOD, OUT): os.makedirs(d, exist_ok=True)

def box(img, x, y, w, h, d, fill, noise=8, seed=0):
    """remplit les 6 faces d'une boite UV vanilla (x,y = coin, w,h,d)"""
    rnd = random.Random(seed); px = img.load()
    regions = [(x+d, y, w, d), (x+d+w, y, w, d), (x, y+d, d, h), (x+d, y+d, w, h), (x+d+w, y+d, d, h), (x+d+w+d, y+d, w, h)]
    for (rx, ry, rw, rh) in regions:
        for i in range(rw):
            for j in range(rh):
                v = fill(i, j, rw, rh) + rnd.randint(-noise, noise)
                v = max(0, min(255, v)); px[rx+i, ry+j] = (v, v, v, 255)
    return regions

def shade(base):
    return lambda i, j, w, h: base - int(18 * j / max(1, h - 1)) + (6 if i in (0,) else 0) - (10 if i == w - 1 else 0)

def make(style):
    l1 = Image.new('RGBA', (64, 32)); l1o = Image.new('RGBA', (64, 32)); l2 = Image.new('RGBA', (64, 32)); l2o = Image.new('RGBA', (64, 32))
    base = {'casual': 215, 'chic': 200, 'sport': 225}[style]
    # veste : buste (16,16 8x12x4) + bras (40,16 4x12x4)
    box(l1, 16, 16, 8, 12, 4, shade(base), seed=1)
    box(l1, 40, 16, 4, 12, 4, shade(base - 8), seed=2)
    # chaussures : jambes (0,16 4x12x4), seulement le bas
    box(l1, 0, 16, 4, 12, 4, shade(base - 30), seed=3)
    px = l1.load()
    for x in range(0, 16):
        for y in range(20, 27): px[x, y] = (0, 0, 0, 0)
    for x in range(4, 12):
        for y in range(16, 20): px[x, y] = (0, 0, 0, 0)  # dessus de la jambe
    # pantalon : calque 2 buste bas + jambes
    box(l2, 16, 16, 8, 12, 4, shade(base - 15), seed=4)
    box(l2, 0, 16, 4, 12, 4, shade(base - 15), seed=5)
    q = l2.load()
    for x in range(16, 40):
        for y in range(20, 27): q[x, y] = (0, 0, 0, 0)  # ceinture seulement en bas du buste
    d1 = ImageDraw.Draw(l1o); d2 = ImageDraw.Draw(l2o)
    # face avant du buste = (20,20)-(27,31)
    if style == 'casual':
        d1.line([(23, 20), (23, 31)], fill=(235, 235, 240, 255)); d1.line([(24, 20), (24, 31)], fill=(70, 70, 80, 255))
        for y in (22, 25, 28): d1.point((24, y), fill=(200, 170, 80, 255))
        d1.line([(21, 20), (26, 20)], fill=(245, 245, 245, 255))  # col
        d1.rectangle([(21, 26), (22, 28)], outline=(60, 60, 70, 255))  # poche
    elif style == 'chic':
        d1.polygon([(22, 20), (25, 20), (24, 25), (23, 25)], fill=(245, 245, 250, 255))  # chemise
        d1.line([(23, 21), (23, 24)], fill=(160, 20, 40, 255)); d1.line([(24, 21), (24, 24)], fill=(160, 20, 40, 255))  # cravate
        d1.line([(21, 20), (23, 26)], fill=(40, 40, 45, 255)); d1.line([(26, 20), (24, 26)], fill=(40, 40, 45, 255))  # revers
        for y in (27, 29): d1.point((24, y), fill=(220, 200, 120, 255))
    else:
        d1.line([(20, 24), (27, 24)], fill=(250, 250, 250, 255)); d1.line([(20, 25), (27, 25)], fill=(250, 250, 250, 255))
        d1.line([(44, 20), (44, 31)], fill=(250, 250, 250, 255)); d1.line([(48, 20), (48, 31)], fill=(250, 250, 250, 255))
        d1.line([(23, 20), (24, 20)], fill=(30, 30, 30, 255))
    # semelles (bas de jambe : y 30-31) + lacets
    for x in range(0, 16): d1.point((x, 31), fill=(40, 34, 30, 255))
    for x in range(4, 8): d1.point((x, 28), fill=(240, 240, 240, 255))
    # ceinture du pantalon
    for x in range(16, 40): d2.point((x, 27), fill=(50, 40, 35, 255))
    d2.point((23, 27), fill=(210, 190, 110, 255)); d2.point((24, 27), fill=(210, 190, 110, 255))
    if style == 'sport':
        for x in (4, 7): d2.line([(x, 20), (x, 31)], fill=(250, 250, 250, 255))
    n = 'tenue_' + style
    for im, f in ((l1, n + '_layer_1'), (l1o, n + '_layer_1_overlay'), (l2, n + '_layer_2'), (l2o, n + '_layer_2_overlay')):
        im.save(os.path.join(ARM, f + '.png')); im.save(os.path.join(OUT, f + '.png'))

ICON = {
 'veste': ["................", "....##....##....", "...####..####...", "..######.#####..", ".#######.######.", ".##.####.####.#.", ".##.####.####.#.", ".##.####.####.#.", ".##.####.####.#.", ".##.#########.#.", "....#########...", "....#########...", "....#########...", "....#########...", "................", "................"],
 'pantalon': ["................", "....########....", "....########....", "....########....", "....###..###....", "....###..###....", "....###..###....", "....###..###....", "....###..###....", "....###..###....", "....###..###....", "....###..###....", "....###..###....", "...####..####...", "................", "................"],
 'chaussures': ["................", "................", "................", "................", "................", "................", "...###....###...", "...###....###...", "...###....###...", "...####...####..", "..######.######.", "..######.######.", "..ssssss.ssssss.", "................", "................", "................"],
}
def icons(style):
    for part, rows in ICON.items():
        a = Image.new('RGBA', (16, 16)); b = Image.new('RGBA', (16, 16))
        for y, r in enumerate(rows):
            for x, c in enumerate(r):
                if c == '#':
                    v = 225 - y * 4 - (25 if x in (r.find('#'), r.rfind('#')) else 0)
                    a.putpixel((x, y), (v, v, v, 255))
                elif c == 's': b.putpixel((x, y), (45, 38, 34, 255))
        if part == 'veste':
            for y in range(4, 14): b.putpixel((8, y), (60, 60, 70, 255))
            if style == 'chic':
                for y in range(4, 8): b.putpixel((8, y), (170, 25, 45, 255))
            if style == 'sport':
                for x in range(1, 15):
                    if a.getpixel((x, 7))[3]: b.putpixel((x, 7), (250, 250, 250, 255))
        if part == 'pantalon':
            for x in range(4, 12): b.putpixel((x, 1), (50, 40, 35, 255))
        n = f'tenue_{style}_{part}'
        a.save(os.path.join(ITEM, n + '.png')); b.save(os.path.join(ITEM, n + '_overlay.png'))
        a.resize((128, 128), Image.NEAREST).save(os.path.join(OUT, n + '_icone_x8.png'))
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"rebirthplus:item/{n}", "layer1": f"rebirthplus:item/{n}_overlay"}}, open(os.path.join(MOD, n + '.json'), 'w'), indent=1)

for s in ('casual', 'chic', 'sport'): make(s); icons(s)
print('tenues ok')
