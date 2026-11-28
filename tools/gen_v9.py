"""REBIRTH+ v9 (rework Explo / Nature) : textures, modeles et traductions des nouveaux objets.
Ecrit dans src/main/resources/assets/rebirthplus ET dans tools/out_v9 (copie a part pour Blockbench / retouches).
Lancer depuis n'importe ou :  python tools/gen_v9.py"""
import json, os, math
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'rebirthplus')
OUT = os.path.join(HERE, 'out_v9')


def hexc(h, a=255): return ((h >> 16) & 255, (h >> 8) & 255, h & 255, a)
def mix(a, b, t): return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(4))


INK = hexc(0x16110C)
WHITE = (255, 255, 255, 255)


class C:
    def __init__(self, w=16, h=16):
        self.w, self.h = w, h
        self.im = Image.new('RGBA', (w, h), (0, 0, 0, 0))
        self.p = self.im.load()

    def px(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h: self.p[x, y] = c

    def rect(self, x1, y1, x2, y2, c):
        for y in range(y1, y2 + 1):
            for x in range(x1, x2 + 1): self.px(x, y, c)

    def line(self, x1, y1, x2, y2, c):
        n = max(abs(x2 - x1), abs(y2 - y1), 1)
        for i in range(n + 1):
            self.px(round(x1 + (x2 - x1) * i / n), round(y1 + (y2 - y1) * i / n), c)

    def save(self, rel):
        for base in (A + '/textures', OUT + '/textures'):
            path = f'{base}/{rel}.png'
            os.makedirs(os.path.dirname(path), exist_ok=True)
            self.im.save(path)


def wjson(rel, obj):
    for base in (A, OUT):
        p = f'{base}/{rel}.json'
        os.makedirs(os.path.dirname(p), exist_ok=True)
        with open(p, 'w', encoding='utf-8') as f: json.dump(obj, f, indent=2, ensure_ascii=False)


def item_model(name, parent='item/generated', tex=None, extra=None):
    m = {"parent": parent, "textures": {"layer0": f"rebirthplus:item/{tex or name}"}}
    if extra: m.update(extra)
    wjson(f'models/item/{name}', m)


LANG = {}
def lang(k, v): LANG[k] = v


# ====================================================================== equipement Explo
def grapple():
    c = C()
    steel, dark, rope = hexc(0xC7CED6), hexc(0x5B6470), hexc(0x9A6B3F)
    # crochet a 3 pointes en haut a droite
    c.line(10, 2, 10, 7, steel); c.line(11, 2, 11, 7, dark)
    for (x, y) in ((8, 3), (7, 4), (13, 3), (14, 4)): c.px(x, y, steel)
    c.line(8, 3, 10, 5, steel); c.line(13, 3, 11, 5, dark)
    c.px(10, 1, WHITE)
    # corde enroulee en bas a gauche
    for i in range(8):
        a = i * 0.8
        c.px(4 + round(math.cos(a) * 3), 11 + round(math.sin(a) * 3), rope)
    c.line(10, 8, 6, 11, rope)
    c.rect(3, 10, 5, 12, mix(rope, INK, 0.3))
    c.save('item/grapple')


def speed_boots():
    c = C()
    blue, light, sole = hexc(0x2563EB), hexc(0x93C5FD), hexc(0x1E293B)
    for (x0, y0) in ((2, 4), (9, 4)):
        c.rect(x0, y0, x0 + 3, y0 + 7, blue)
        c.rect(x0, y0 + 6, x0 + 5, y0 + 8, blue)
        c.rect(x0, y0 + 9, x0 + 5, y0 + 9, sole)
        c.px(x0 + 1, y0 + 1, light); c.px(x0 + 1, y0 + 2, light)
        # petite aile blanche
        c.line(x0 - 1 if x0 > 2 else x0, y0 + 2, x0 - 1 if x0 > 2 else x0, y0 + 4, WHITE)
        c.px(x0 + 4, y0 + 7, light)
    c.save('item/speed_boots')


def structure_compass():
    c = C()
    gold, dark, face, needle = hexc(0xE0A82E), hexc(0x8A5A12), hexc(0x2A2440), hexc(0xC084FC)
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if d < 7: c.px(x, y, gold if d > 5.3 else face)
            if 5.3 < d < 6 and (x + y) % 3 == 0: c.px(x, y, dark)
    # petite tour (structure) au centre + aiguille violette
    c.rect(6, 6, 9, 10, hexc(0x9CA3AF)); c.rect(6, 5, 6, 5, hexc(0x9CA3AF)); c.rect(9, 5, 9, 5, hexc(0x9CA3AF))
    c.rect(7, 8, 8, 10, INK)
    c.line(8, 2, 8, 4, needle); c.px(7, 3, needle); c.px(9, 3, needle)
    c.save('item/structure_compass')


def legendary_rod(cast):
    c = C()
    gold, dark, line = hexc(0xFBBF24), hexc(0xB45309), hexc(0xF5F5F4)
    c.line(2, 14, 12, 2, gold)
    c.line(3, 14, 13, 2, dark)
    c.rect(2, 12, 4, 14, hexc(0x7C2D12))
    c.px(13, 1, hexc(0xFDE68A)); c.px(12, 1, WHITE)
    if not cast:
        c.line(13, 2, 13, 9, line)
        c.px(13, 10, hexc(0xEF4444)); c.px(13, 11, WHITE)
    c.save('item/legendary_rod' + ('_cast' if cast else ''))


# ====================================================================== tisane
def tisane():
    c = C()
    glass, tea, cork = hexc(0xDDEFF7, 200), hexc(0x84CC16), hexc(0x9A6B3F)
    c.rect(6, 1, 9, 2, cork)
    c.rect(7, 3, 8, 5, glass)
    for y in range(6, 15):
        for x in range(3, 13):
            if math.hypot(x - 7.5, (y - 10) * 1.05) < 4.8:
                c.px(x, y, tea if y > 8 else glass)
    c.px(5, 9, WHITE); c.px(5, 10, WHITE)
    # petite feuille
    c.px(9, 10, hexc(0x15803D)); c.px(10, 9, hexc(0x15803D))
    c.save('item/tisane')


# ====================================================================== herbes rares (croix, comme les plantes rares)
HERBS = {
    "sauge_desert": ("Sauge du désert", 0x9CA36B, 0xD9A066),
    "menthe_glaces": ("Menthe des glaces", 0x5EEAD4, 0xE0F2FE),
    "mousse_grottes": ("Mousse des grottes", 0x65A30D, 0xA3E635),
    "lys_lune": ("Lys de lune", 0x6D7C63, 0xC4B5FD),
    "fleur_cimes": ("Fleur des cimes", 0x4D7C0F, 0xF9A8D4),
    "racine_braise": ("Racine de braise", 0x7F1D1D, 0xF97316),
}


def herb(hid, stem, flower):
    c = C()
    s, f = hexc(stem), hexc(flower)
    c.line(8, 15, 8, 6, s)
    c.line(8, 11, 5, 8, s); c.line(8, 12, 11, 9, s)
    c.px(4, 7, s); c.px(12, 8, s); c.px(5, 10, mix(s, INK, 0.2)); c.px(11, 11, mix(s, INK, 0.2))
    for (x, y) in ((8, 4), (7, 5), (9, 5), (8, 6), (8, 5)): c.px(x, y, f)
    c.px(8, 5, WHITE)
    for (x, y) in ((4, 6), (12, 7)): c.px(x, y, f)
    c.save('block/herb_' + hid)
    wjson('blockstates/herb_' + hid, {"variants": {"": {"model": f"rebirthplus:block/herb_{hid}"}}})
    wjson('models/block/herb_' + hid, {"parent": "minecraft:block/cross", "render_type": "minecraft:cutout", "textures": {"cross": f"rebirthplus:block/herb_{hid}"}})
    wjson('models/item/herb_' + hid, {"parent": "item/generated", "textures": {"layer0": f"rebirthplus:block/herb_{hid}"}})


# ====================================================================== chaudron d'herboriste
def cauldron():
    side, top, inner = C(), C(), C()
    iron, dark, moss = hexc(0x4B5563), hexc(0x1F2937), hexc(0x4D7C0F)
    for y in range(16):
        for x in range(16):
            side.px(x, y, mix(iron, dark, ((x * 7 + y * 13) % 5) / 10))
    side.rect(0, 0, 15, 1, mix(iron, WHITE, 0.15)); side.rect(0, 14, 15, 15, dark)
    for x in range(1, 15, 3): side.px(x, 3, moss); side.px(x + 1, 4, moss)
    side.rect(3, 15, 4, 15, (0, 0, 0, 0)); side.rect(11, 15, 12, 15, (0, 0, 0, 0))
    side.save('block/herbalist_cauldron_side')
    for y in range(16):
        for x in range(16):
            edge = x < 2 or y < 2 or x > 13 or y > 13
            top.px(x, y, mix(iron, WHITE, 0.1) if edge else hexc(0x166534) if (x + y) % 4 else hexc(0x22C55E))
    top.save('block/herbalist_cauldron_top')
    for y in range(16):
        for x in range(16): inner.px(x, y, mix(dark, iron, ((x + y) % 3) / 4))
    inner.save('block/herbalist_cauldron_bottom')
    wjson('blockstates/herbalist_cauldron', {"variants": {"": {"model": "rebirthplus:block/herbalist_cauldron"}}})
    wjson('models/block/herbalist_cauldron', {
        "parent": "minecraft:block/cube_bottom_top",
        "textures": {"side": "rebirthplus:block/herbalist_cauldron_side", "top": "rebirthplus:block/herbalist_cauldron_top",
                     "bottom": "rebirthplus:block/herbalist_cauldron_bottom", "particle": "rebirthplus:block/herbalist_cauldron_side"}})
    wjson('models/item/herbalist_cauldron', {"parent": "rebirthplus:block/herbalist_cauldron"})


# ====================================================================== 20 nouveaux poissons (meme style que v3)
FISH = [
    ("tanche", "Tanche", 0x6E7B3A, 0xC9A24A, "std"), ("hareng", "Hareng", 0xA9B8C6, 0x4E6478, "slim"),
    ("piranha", "Piranha", 0x7A8288, 0xE0452F, "round"), ("esturgeon", "Esturgeon", 0x5A5446, 0xB8AE96, "long"),
    ("requin", "Requin-bouledogue", 0x6C7A86, 0xDDE3E8, "long"), ("aveugle", "Poisson aveugle", 0xE8D6D0, 0xFFB6C1, "std"),
    ("anguille_grotte", "Anguille des grottes", 0x3E4A3A, 0x9FE870, "eel"), ("cristal", "Poisson de cristal", 0xB4F0FF, 0x7C5CFF, "spots"),
    ("sculk", "Poisson-sculk", 0x0F2A33, 0x2EE6D6, "lantern"), ("gueule", "Gueule abyssale", 0x0B1418, 0x29DFF2, "round"),
    ("champi", "Poisson-champignon", 0xB23A3A, 0xF2E6D8, "spots"), ("spore", "Truite à spores", 0x8A7A9A, 0xD9C8E8, "stripe"),
    ("sakura", "Carpe sakura", 0xFFB7D5, 0xFFFFFF, "koi"), ("petale", "Poisson-pétale", 0xF9A8D4, 0xFDE68A, "std"),
    ("ender", "Poisson de l'Ender", 0x1B0F2E, 0xC77DFF, "band"), ("chorus", "Poisson-chorus", 0x8E5A9E, 0xE6D3F0, "stripe"),
    ("neant", "Spectre du néant", 0x050008, 0xA855F7, "eel"), ("exotique", "Poisson exotique", 0x22C55E, 0xFDE047, "clown"),
    ("arcenciel", "Poisson arc-en-ciel", 0xF43F5E, 0x38BDF8, "band"), ("mystere", "Poisson mystère", 0x4C1D95, 0xF0ABFC, "moon"),
]


def fish(fid, c1, c2, shape):
    c = C()
    b, s2 = hexc(c1), hexc(c2)
    belly = mix(b, WHITE, 0.45)
    if shape == "moon":
        for y in range(16):
            for x in range(16):
                if math.hypot(x - 7, y - 8) < 6.3: c.px(x, y, mix(b, s2, (y - 2) / 14))
        c.rect(13, 6, 14, 10, s2); c.rect(6, 0, 8, 2, s2); c.rect(6, 14, 8, 15, s2); c.px(3, 6, INK)
        c.save('item/fish_' + fid); return
    long_ = shape in ("long", "eel", "slim")
    hh = 2.0 if shape == "eel" else 2.6 if long_ else 3.4 if shape in ("std", "stripe", "band", "clown", "spots", "lantern", "koi") else 4.2
    x0, x1 = (1, 12) if not long_ else (0, 13)
    for x in range(x0, x1 + 1):
        t = (x - x0) / (x1 - x0)
        half = hh * math.sin(math.pi * min(1, 0.15 + t * 0.95)) + 0.3
        for y in range(16):
            dy = y - 8
            if abs(dy) <= half:
                col = belly if dy > half * 0.25 else b
                if shape == "stripe" and x % 3 == 0 and dy < 0: col = s2
                if shape == "band" and abs(dy) < 1: col = s2
                if shape == "clown" and x in (4, 5, 9): col = s2
                if shape == "koi" and (x * 7 + y * 3) % 5 == 0: col = s2
                if shape == "spots" and (x * 5 + y * 11) % 7 == 0: col = s2
                c.px(x, y, col)
        c.px(x, int(8 - half) - 1 if half > 1.5 else 7, mix(b, INK, 0.5))
    for k in range(4):
        c.rect(x1 + 1 + (k // 2), 8 - 1 - k, x1 + 2, 8 - 1 - k, s2)
        c.rect(x1 + 1 + (k // 2), 8 + 1 + k, x1 + 2, 8 + 1 + k, s2)
    c.px(x1 + 1, 8, s2)
    c.rect(5, int(8 - hh) - 1, 7, int(8 - hh) - 1, s2)
    c.px(x0 + 2, 7, INK); c.px(x0 + 2, 6, WHITE)
    if shape == "lantern":
        c.px(2, 3, hexc(0x2EE6D6)); c.px(3, 4, hexc(0x334155)); c.px(3, 5, hexc(0x334155))
    c.save('item/fish_' + fid)


# ====================================================================== tout generer
grapple(); item_model('grapple')
speed_boots(); item_model('speed_boots')
structure_compass(); item_model('structure_compass')
legendary_rod(False); legendary_rod(True)
item_model('legendary_rod', 'item/handheld_rod', extra={"overrides": [{"predicate": {"cast": 1}, "model": "rebirthplus:item/legendary_rod_cast"}]})
item_model('legendary_rod_cast', 'item/fishing_rod')
tisane(); item_model('tisane')
for hid, (name, st, fl) in HERBS.items(): herb(hid, st, fl)
cauldron()
for fid, name, c1, c2, shp in FISH:
    fish(fid, c1, c2, shp); item_model('fish_' + fid)
    lang('item.rebirthplus.fish_' + fid, name)

# traductions : ajoutees aux fichiers existants (sans toucher au reste)
for f in ('fr_fr.json', 'en_us.json'):
    p = os.path.join(A, 'lang', f)
    with open(p, encoding='utf-8') as fh: d = json.load(fh)
    d.update(LANG)
    with open(p, 'w', encoding='utf-8') as fh: json.dump(d, fh, indent=1, ensure_ascii=False)
print('gen_v9 : OK (' + str(len(FISH)) + ' poissons, ' + str(len(HERBS)) + ' herbes)')
