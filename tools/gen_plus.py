"""REBIRTH+ : textures, modeles et traductions des objets ajoutes en v3 (Photo/Paint, Bourse, exploration, nature...).
Les fichiers sont aussi copies dans tools/out (pour Blockbench)."""
import json, os, math, random, shutil
from PIL import Image

R = '/home/claude/rebirth-plus/src/main/resources'
A = R + '/assets/rebirthplus'
OUT = '/home/claude/rebirth-plus/tools/out'

def hexc(h, a=255): return ((h >> 16) & 255, (h >> 8) & 255, h & 255, a)
def mix(a, b, t): return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(4))

class C:
    def __init__(self, w=16, h=16): self.w, self.h = w, h; self.im = Image.new('RGBA', (w, h), (0, 0, 0, 0)); self.p = self.im.load()
    def px(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            if len(c) == 4 and c[3] < 255 and self.p[x, y][3] > 0:
                b = self.p[x, y]; t = c[3] / 255; c = (int(b[0] + (c[0] - b[0]) * t), int(b[1] + (c[1] - b[1]) * t), int(b[2] + (c[2] - b[2]) * t), 255)
            self.p[x, y] = c
    def rect(self, x1, y1, x2, y2, c):
        for y in range(y1, y2 + 1):
            for x in range(x1, x2 + 1): self.px(x, y, c)
    def save(self, rel):
        for base in (A + '/textures', OUT + '/textures'):
            path = f'{base}/{rel}.png'; os.makedirs(os.path.dirname(path), exist_ok=True); self.im.save(path)

def item_model(name, tex=None):
    m = {"parent": "item/generated", "textures": {"layer0": f"rebirthplus:item/{tex or name}"}}
    for base in (A, OUT):
        p = f'{base}/models/item/{name}.json'; os.makedirs(os.path.dirname(p), exist_ok=True)
        json.dump(m, open(p, 'w'), indent=2)

LANG = {}
def lang(k, v): LANG[k] = v

INK = hexc(0x16110C)

# ------------------------------------------------------------------ bloc 3 : tableau photo
c = C(32, 32)
rng = random.Random(3)
for y in range(32):
    for x in range(32):
        g = 0.5 + 0.5 * math.sin(x * 0.7 + math.sin(y * 0.35) * 2)
        base = mix(hexc(0x3B2414), hexc(0x5A3A22), g)
        c.px(x, y, mix(base, hexc(0x24160C), rng.random() * 0.25))
c.rect(0, 0, 31, 0, hexc(0x7A5233)); c.rect(0, 31, 31, 31, hexc(0x1A0F07)); c.rect(0, 0, 0, 31, hexc(0x6B4529)); c.rect(31, 0, 31, 31, hexc(0x1F130A))
c.save('entity/photo_frame')

c = C()
c.rect(1, 2, 14, 13, INK)
c.rect(2, 3, 13, 12, hexc(0x8B5A2B))
c.rect(3, 4, 12, 11, hexc(0x7DD3FC))
c.rect(3, 9, 12, 11, hexc(0x4ADE80))
for x in range(3, 13):
    h = int(2.5 + 2 * math.sin(x * 0.9))
    c.rect(x, 11 - h, x, 10, hexc(0x15803D))
c.rect(9, 5, 10, 6, hexc(0xFDE047))
c.rect(2, 3, 13, 3, hexc(0xB07A45))
c.save('item/photo_painting')
item_model('photo_painting')
lang('item.rebirthplus.photo_painting', 'Tableau photo')
lang('entity.rebirthplus.photo_painting', 'Tableau photo')

# ------------------------------------------------------------------ bloc 4 : telephone admin (dore)
c = C()
c.rect(4, 1, 11, 14, INK)
for y in range(2, 14):
    c.rect(5, y, 10, y, mix(hexc(0xFDE68A), hexc(0xB45309), (y - 2) / 11))
c.rect(6, 3, 9, 11, hexc(0x1C1408))
c.rect(6, 3, 9, 3, hexc(0x3A2A10))
for (x, y) in [(7, 6), (8, 6), (7, 7), (8, 7)]: c.px(x, y, hexc(0xFACC15))
c.px(7, 9, hexc(0xFDE68A)); c.px(8, 9, hexc(0xFDE68A))
c.rect(7, 12, 8, 12, hexc(0x78350F))
c.px(5, 2, (255, 255, 255, 180)); c.px(5, 3, (255, 255, 255, 120))
c.save('item/admin_phone')
item_model('admin_phone')
lang('item.rebirthplus.admin_phone', 'Téléphone ADMIN')

# ------------------------------------------------------------------ bloc 5 : exploration et nature
def block_model(name, elements, textures, parent=None, render=None):
    m = {"textures": textures, "elements": elements}
    if render: m["render_type"] = render
    if parent: m = {"parent": parent, "textures": textures}
    for base in (A, OUT):
        p = f'{base}/models/block/{name}.json'; os.makedirs(os.path.dirname(p), exist_ok=True)
        json.dump(m, open(p, 'w'), indent=2)

def blockstate_facing(name):
    bs = {"variants": {f"facing={d}": {"model": f"rebirthplus:block/{name}", "y": r} for d, r in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}}
    for base in (A, OUT):
        p = f'{base}/blockstates/{name}.json'; os.makedirs(os.path.dirname(p), exist_ok=True)
        json.dump(bs, open(p, 'w'), indent=2)

def blockstate_simple(name, model=None):
    bs = {"variants": {"": {"model": model or f"rebirthplus:block/{name}"}}}
    for base in (A, OUT):
        p = f'{base}/blockstates/{name}.json'; os.makedirs(os.path.dirname(p), exist_ok=True)
        json.dump(bs, open(p, 'w'), indent=2)

def block_item(name):
    for base in (A, OUT):
        p = f'{base}/models/item/{name}.json'; os.makedirs(os.path.dirname(p), exist_ok=True)
        json.dump({"parent": f"rebirthplus:block/{name}"}, open(p, 'w'), indent=2)

def cube(f, t, tex, faces=("north", "south", "east", "west", "up", "down"), uv=None):
    e = {"from": f, "to": t, "faces": {}}
    for fc in faces:
        e["faces"][fc] = {"texture": tex}
        if uv: e["faces"][fc]["uv"] = uv
    return e

def wood_tex(name, base, dark, plank=True, seed=1):
    c = C()
    r = random.Random(seed)
    for y in range(16):
        for x in range(16):
            col = mix(hexc(base), hexc(dark), 0.15 + 0.25 * r.random())
            if plank and y % 4 == 3: col = hexc(dark)
            c.px(x, y, col)
    c.save(name)

# bois clair et sombre, tissu, metal
wood_tex('block/wild_wood', 0xB98A57, 0x6E4B2A, True, 1)
wood_tex('block/wild_wood_dark', 0x6E4B2A, 0x3B2414, True, 2)
c = C()
for y in range(16):
    for x in range(16): c.px(x, y, mix(hexc(0xC2410C), hexc(0xEA580C), ((x // 2 + y // 2) % 2) * 0.5))
c.save('block/wild_cloth')
c = C()
for y in range(16):
    for x in range(16): c.px(x, y, mix(hexc(0x4A3020), hexc(0x2E1E12), random.Random(x * 31 + y).random() * 0.5))
for x in range(16): c.px(x, 0, hexc(0x5A3A24))
c.save('block/wild_soil')
c = C()
for y in range(16):
    for x in range(16): c.px(x, y, hexc(0x9FD8F0, 70))
for i in range(16): c.px(i, 0, hexc(0xE0F7FF, 200)); c.px(i, 15, hexc(0xE0F7FF, 200)); c.px(0, i, hexc(0xE0F7FF, 200)); c.px(15, i, hexc(0xE0F7FF, 200))
c.px(2, 2, (255, 255, 255, 200)); c.px(3, 2, (255, 255, 255, 160)); c.px(2, 3, (255, 255, 255, 160))
c.save('block/aquarium_glass')
c = C()
for y in range(16):
    for x in range(16): c.px(x, y, mix(hexc(0x0EA5E9, 140), hexc(0x075985, 160), y / 15))
c.save('block/aquarium_water')
c = C()
for y in range(16):
    for x in range(16): c.px(x, y, mix(hexc(0xE8D9A8), hexc(0xC8B078), random.Random(x + y * 16).random()))
c.save('block/aquarium_sand')
# osier pour la bourriche
c = C()
for y in range(16):
    for x in range(16):
        c.px(x, y, hexc(0xA16207) if ((x + (y // 2) * 2) % 4 < 2) == (y % 2 == 0) else hexc(0x713F12))
c.rect(0, 0, 15, 0, hexc(0x422006)); c.rect(0, 15, 15, 15, hexc(0x422006))
c.save('block/fish_basket')
c = C()
for y in range(16):
    for x in range(16): c.px(x, y, hexc(0x854D0E) if (x + y) % 3 else hexc(0x713F12))
c.rect(3, 3, 12, 12, hexc(0x1C1917)); c.rect(4, 4, 11, 11, hexc(0x0EA5E9))
c.save('block/fish_basket_top')

W_, D_, CL, SO = 'rebirthplus:block/wild_wood', 'rebirthplus:block/wild_wood_dark', 'rebirthplus:block/wild_cloth', 'rebirthplus:block/wild_soil'
# jardiniere : bac + terre + fleurs (croix de fleurs vanilla)
block_model('planter', [cube([1, 0, 4], [15, 7, 12], "#w"), cube([2, 7, 5], [14, 7.5, 11], "#s", ("up",)),
    {"from": [3, 7.5, 8], "to": [7, 13.5, 8], "faces": {"north": {"texture": "#f1"}, "south": {"texture": "#f1"}}},
    {"from": [9, 7.5, 8], "to": [13, 13.5, 8], "faces": {"north": {"texture": "#f2"}, "south": {"texture": "#f2"}}}],
    {"w": W_, "s": SO, "f1": "minecraft:block/poppy", "f2": "minecraft:block/cornflower", "particle": W_}, render="minecraft:cutout")
# nichoir : boite + toit + trou + piquet
block_model('birdhouse', [cube([7, 0, 7], [9, 6, 9], "#d"), cube([4, 6, 4], [12, 13, 12], "#w"), cube([3, 13, 3], [13, 14, 13], "#d"),
    cube([4, 14, 5], [12, 15, 11], "#d"), cube([7, 9, 3.9], [9, 11, 4], "#h", ("north",))],
    {"w": W_, "d": D_, "h": "minecraft:block/black_concrete", "particle": W_})
# mangeoire : plateau + toit sur 4 piliers
block_model('feeder', [cube([7, 0, 7], [9, 5, 9], "#d"), cube([3, 5, 3], [13, 6, 13], "#w"), cube([4, 6, 4], [12, 7, 12], "#g", ("up",)),
    cube([3, 6, 3], [4, 11, 4], "#d"), cube([12, 6, 3], [13, 11, 4], "#d"), cube([3, 6, 12], [4, 11, 13], "#d"), cube([12, 6, 12], [13, 11, 13], "#d"),
    cube([2, 11, 2], [14, 12, 14], "#d")], {"w": W_, "d": D_, "g": "minecraft:block/hay_block_top", "particle": W_})
# niche : maison + toit en 2 pans + entree
block_model('doghouse', [cube([1, 0, 1], [15, 10, 15], "#w"), cube([0, 10, 0], [16, 12, 16], "#d"), cube([2, 12, 2], [14, 14, 14], "#d"), cube([4, 14, 4], [12, 16, 12], "#d"),
    cube([5, 0, 0.9], [11, 7, 1], "#h", ("north",))], {"w": W_, "d": D_, "h": "minecraft:block/black_concrete", "particle": W_})
# panier : bord + coussin
block_model('pet_basket', [cube([1, 0, 1], [15, 2, 15], "#w"), cube([1, 2, 1], [15, 5, 2], "#w"), cube([1, 2, 14], [15, 5, 15], "#w"), cube([1, 2, 2], [2, 5, 14], "#w"),
    cube([14, 2, 2], [15, 5, 14], "#w"), cube([2, 2, 2], [14, 3.5, 14], "#c")], {"w": 'rebirthplus:block/fish_basket', "c": CL, "particle": W_})
for b in ('planter', 'birdhouse', 'feeder', 'doghouse', 'pet_basket'):
    blockstate_facing(b); block_item(b)
# aquarium : sable + eau + verre (rendu translucide)
block_model('aquarium', [cube([0.5, 0, 0.5], [15.5, 2, 15.5], "#s"), cube([1, 2, 1], [15, 14, 15], "#e"), cube([0, 0, 0], [16, 16, 16], "#g"),
    cube([0, 15, 0], [16, 16, 16], "#f", ("up", "down", "north", "south", "east", "west"))],
    {"s": "rebirthplus:block/aquarium_sand", "e": "rebirthplus:block/aquarium_water", "g": "rebirthplus:block/aquarium_glass", "f": D_, "particle": "rebirthplus:block/aquarium_glass"}, render="minecraft:translucent")
blockstate_simple('aquarium'); block_item('aquarium')
block_model('fish_basket', None, {"top": "rebirthplus:block/fish_basket_top", "bottom": "rebirthplus:block/fish_basket", "side": "rebirthplus:block/fish_basket"}, parent="minecraft:block/cube_bottom_top")
blockstate_simple('fish_basket'); block_item('fish_basket')
# lanterne d'aventurier : modeles de la lanterne vanilla avec une texture doree
c = C()
c.rect(5, 1, 10, 1, hexc(0x3F3F46)); c.rect(4, 2, 11, 10, hexc(0x27272A))
c.rect(5, 3, 10, 9, hexc(0xFDE047)); c.rect(6, 4, 9, 8, hexc(0xFEF9C3)); c.rect(4, 10, 11, 11, hexc(0xB45309))
c.save('block/adventure_lantern')
for nm, par in (("adventure_lantern", "minecraft:block/template_lantern"), ("adventure_lantern_hanging", "minecraft:block/template_hanging_lantern")):
    block_model(nm, None, {"lantern": "rebirthplus:block/adventure_lantern"}, parent=par)
bs = {"variants": {"hanging=false": {"model": "rebirthplus:block/adventure_lantern"}, "hanging=true": {"model": "rebirthplus:block/adventure_lantern_hanging"}}}
for base in (A, OUT):
    pth = f'{base}/blockstates/adventure_lantern.json'; os.makedirs(os.path.dirname(pth), exist_ok=True); json.dump(bs, open(pth, 'w'), indent=2)
item_model('adventure_lantern', None)
json.dump({"parent": "item/generated", "textures": {"layer0": "rebirthplus:block/adventure_lantern"}}, open(f'{A}/models/item/adventure_lantern.json', 'w'), indent=2)

# objets
def icon(name, draw):
    c = C(); draw(c); c.save('item/' + name); item_model(name)

def binoc(c):
    for ox in (2, 9):
        c.rect(ox, 4, ox + 4, 12, INK); c.rect(ox + 1, 5, ox + 3, 11, hexc(0x374151)); c.rect(ox + 1, 10, ox + 3, 11, hexc(0x60A5FA)); c.rect(ox + 1, 5, ox + 3, 5, hexc(0x6B7280))
    c.rect(7, 6, 8, 8, hexc(0x1F2937))
icon('binoculars', binoc)

def compass(c):
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if d < 7: c.px(x, y, INK if d > 6 else hexc(0xFEF3C7))
    c.rect(7, 3, 8, 7, hexc(0xDC2626)); c.rect(7, 8, 8, 12, hexc(0x1F2937)); c.rect(5, 5, 6, 6, hexc(0x92400E)); c.px(7, 7, hexc(0xFBBF24))
icon('home_compass', compass)

def bmap(c):
    c.rect(1, 2, 14, 13, INK); c.rect(2, 3, 13, 12, hexc(0xFDE68A))
    c.rect(3, 4, 7, 7, hexc(0x86EFAC)); c.rect(8, 8, 12, 11, hexc(0x7DD3FC)); c.rect(9, 4, 11, 6, hexc(0xA3E635))
    for (x, y) in [(5, 10), (10, 5), (6, 6)]: c.px(x, y, hexc(0x0284C7)); c.px(x + 1, y, hexc(0x38BDF8))
icon('better_map', bmap)

def notebook(c):
    c.rect(3, 1, 13, 14, INK); c.rect(4, 2, 12, 13, hexc(0x15803D)); c.rect(4, 2, 5, 13, hexc(0x14532D))
    c.rect(7, 5, 10, 8, hexc(0xFDE047)); c.px(8, 9, hexc(0x4ADE80)); c.px(8, 10, hexc(0x4ADE80)); c.px(9, 10, hexc(0x4ADE80))
icon('naturalist_notebook', notebook)

def bait(gold):
    def d(c):
        pts = [(4, 10), (5, 9), (6, 9), (7, 10), (8, 10), (9, 9), (10, 8), (11, 7), (12, 7)]
        col = hexc(0xFBBF24) if gold else hexc(0xF472B6)
        for (x, y) in pts: c.px(x, y + 1, INK); c.px(x, y, col); c.px(x, y - 1, mix(col, (255, 255, 255, 255), 0.3))
        if gold: c.px(12, 5, (255, 255, 255, 255)); c.px(3, 7, (255, 255, 255, 200))
    return d
icon('bait', bait(False)); icon('golden_bait', bait(True))

def rod(col, cast):
    def d(c):
        for i in range(12):
            c.px(2 + i, 13 - i, hexc(col)); c.px(3 + i, 13 - i, mix(hexc(col), INK, 0.4))
        c.rect(2, 11, 4, 13, hexc(0x1F2937))
        if not cast:
            for y in range(2, 10): c.px(14, y, (230, 230, 230, 255))
            c.px(14, 10, hexc(0xEF4444))
        else:
            for y in range(2, 6): c.px(14, y, (230, 230, 230, 255))
    return d
for nm, col in (("iron_rod", 0xD1D5DB), ("carbon_rod", 0x1F2937)):
    c = C(); rod(col, False)(c); c.save('item/' + nm)
    c = C(); rod(col, True)(c); c.save('item/' + nm + '_cast')
    m = {"parent": "item/handheld_rod", "textures": {"layer0": f"rebirthplus:item/{nm}"}, "overrides": [{"predicate": {"cast": 1}, "model": f"rebirthplus:item/{nm}_cast"}]}
    for base in (A, OUT):
        json.dump(m, open(f'{base}/models/item/{nm}.json', 'w'), indent=2)
        json.dump({"parent": "item/fishing_rod", "textures": {"layer0": f"rebirthplus:item/{nm}_cast"}}, open(f'{base}/models/item/{nm}_cast.json', 'w'), indent=2)

def whistle(c):
    c.rect(2, 6, 11, 10, INK); c.rect(3, 7, 10, 9, hexc(0xD1D5DB)); c.rect(8, 7, 10, 9, hexc(0x9CA3AF)); c.rect(11, 7, 13, 8, hexc(0x6B7280)); c.px(5, 7, (255, 255, 255, 255))
    c.rect(1, 9, 2, 12, hexc(0xEF4444))
icon('whistle', whistle)

def collar(c):
    for a in range(0, 360, 8):
        r = math.radians(a); x, y = 7.5 + math.cos(r) * 5, 8 + math.sin(r) * 4
        c.px(int(x), int(y), hexc(0xDC2626)); c.px(int(x), int(y) + 1, hexc(0x7F1D1D))
    c.rect(7, 11, 8, 13, hexc(0xFBBF24))
icon('collar', collar)

# poissons (vue de cote, couleurs du catalogue)
FISH = [("gardon", 0xB8C4CC, 0xD9564A, "std"), ("perche", 0x8FA94A, 0x3B4A1E, "stripe"), ("carpe", 0xB08A3E, 0x6B5020, "fat"), ("sardine", 0x9CB8D0, 0x3E5E80, "slim"),
        ("maquereau", 0x5E8FB0, 0x1F3A4E, "stripe"), ("truite", 0x9FB4A0, 0xE879A6, "band"), ("brochet", 0x7C8F4A, 0xD8E0A8, "long"), ("anguille", 0x4A4A2E, 0x8A8A5A, "eel"),
        ("bar", 0xA8B4BE, 0x5A6672, "std"), ("poulpe", 0xD9734A, 0x8A3A20, "octo"), ("clown", 0xF97316, 0xFFFFFF, "clown"), ("silure", 0x4A5040, 0x2A2E24, "long"),
        ("thon", 0x2E4A6E, 0xB8C8D8, "fat"), ("raie", 0x8A7A64, 0x4A4030, "ray"), ("omble", 0x6E7E8E, 0xF47A5A, "band"), ("espadon", 0x3A5E8E, 0xC8D8E8, "sword"),
        ("lune", 0xC8C0B0, 0x8A8070, "moon"), ("lanterne", 0x1E1E3A, 0x7DF9FF, "lantern"), ("koi", 0xFFB020, 0xFFFFFF, "koi"), ("coelacanthe", 0x3A4E6E, 0xD8E0F0, "spots")]
LANG_FISH = {"gardon": "Gardon", "perche": "Perche", "carpe": "Carpe", "sardine": "Sardine", "maquereau": "Maquereau", "truite": "Truite arc-en-ciel", "brochet": "Brochet",
             "anguille": "Anguille", "bar": "Bar", "poulpe": "Poulpe", "clown": "Poisson-clown", "silure": "Silure", "thon": "Thon rouge", "raie": "Raie", "omble": "Omble arctique",
             "espadon": "Espadon", "lune": "Poisson-lune", "lanterne": "Poisson-lanterne", "koi": "Carpe koï dorée", "coelacanthe": "Cœlacanthe"}

def fish(fid, c1, c2, shape):
    c = C()
    b, s2 = hexc(c1), hexc(c2)
    belly = mix(b, (255, 255, 255, 255), 0.45)
    if shape == "octo":
        for y in range(16):
            for x in range(16):
                d = math.hypot(x - 7.5, (y - 5) * 1.1)
                if d < 4.8: c.px(x, y, b if y < 6 else mix(b, s2, 0.3))
        for k in range(5):
            for i in range(6):
                x = 3 + k * 2 + int(math.sin(i * 0.9 + k) * 1.2); y = 9 + i
                c.px(x, y, mix(b, s2, i / 6))
        c.px(6, 5, INK); c.px(9, 5, INK)
        c.save('item/fish_' + fid); return
    if shape == "ray":
        for y in range(16):
            for x in range(16):
                if abs(x - 7.5) + abs(y - 6.5) * 1.3 < 7: c.px(x, y, mix(b, s2, (abs(x - 7.5) / 8)))
        for y in range(10, 16): c.px(7, y, s2)
        c.px(5, 5, INK); c.px(10, 5, INK)
        c.save('item/fish_' + fid); return
    if shape == "moon":
        for y in range(16):
            for x in range(16):
                if math.hypot(x - 7, y - 8) < 6.3: c.px(x, y, mix(b, s2, (y - 2) / 14))
        c.rect(13, 6, 14, 10, s2); c.rect(6, 0, 8, 2, s2); c.rect(6, 14, 8, 15, s2); c.px(3, 6, INK)
        c.save('item/fish_' + fid); return
    long_ = shape in ("long", "eel", "sword", "slim")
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
    # queue
    for k in range(4):
        c.rect(x1 + 1 + (k // 2), 8 - 1 - k, x1 + 2, 8 - 1 - k, s2)
        c.rect(x1 + 1 + (k // 2), 8 + 1 + k, x1 + 2, 8 + 1 + k, s2)
    c.px(x1 + 1, 8, s2)
    # nageoire dorsale + oeil
    c.rect(5, int(8 - hh) - 1, 7, int(8 - hh) - 1, s2)
    c.px(x0 + 2, 7, INK); c.px(x0 + 2, 6, (255, 255, 255, 255))
    if shape == "sword":
        for x in range(0, 3): c.px(x, 8, hexc(0x9CA3AF))
    if shape == "lantern":
        c.px(2, 3, hexc(0x7DF9FF)); c.px(3, 4, hexc(0x334155)); c.px(3, 5, hexc(0x334155))
    c.save('item/fish_' + fid)

for fid, c1, c2, shp in FISH:
    fish(fid, c1, c2, shp); item_model('fish_' + fid)
    lang('item.rebirthplus.fish_' + fid, LANG_FISH[fid])

for k, v in {"binoculars": "Jumelles", "home_compass": "Boussole de la maison", "better_map": "Carte améliorée", "naturalist_notebook": "Carnet de naturaliste",
             "bait": "Appât", "golden_bait": "Appât doré", "iron_rod": "Canne à pêche en fer", "carbon_rod": "Canne à pêche en carbone", "whistle": "Sifflet",
             "collar": "Collier coloré"}.items():
    lang('item.rebirthplus.' + k, v)
for k, v in {"planter": "Jardinière", "birdhouse": "Nichoir", "feeder": "Mangeoire", "doghouse": "Niche", "pet_basket": "Panier pour animal",
             "adventure_lantern": "Lanterne d'aventurier", "aquarium": "Aquarium", "fish_basket": "Bourriche"}.items():
    lang('block.rebirthplus.' + k, v)

# recettes (les cannes et le carnet se fabriquent aussi)
def shaped(name, pattern, key, result, count=1):
    r = {"type": "minecraft:crafting_shaped", "pattern": pattern, "key": {k: {"item": v} for k, v in key.items()}, "result": {"item": result, "count": count}}
    p = f'{R}/data/rebirthplus/recipes/{name}.json'; os.makedirs(os.path.dirname(p), exist_ok=True)
    json.dump(r, open(p, 'w'), indent=2)
shaped('naturalist_notebook', [" S ", "PBP", " S "], {"S": "minecraft:wheat_seeds", "P": "minecraft:poppy", "B": "minecraft:book"}, "rebirthplus:naturalist_notebook")
shaped('iron_rod', ["  I", " IS", "I S"], {"I": "minecraft:iron_ingot", "S": "minecraft:string"}, "rebirthplus:iron_rod")
shaped('carbon_rod', ["  C", " CS", "C S"], {"C": "minecraft:coal_block", "S": "minecraft:string"}, "rebirthplus:carbon_rod")
shaped('bait', ["DS"], {"D": "minecraft:dirt", "S": "minecraft:wheat_seeds"}, "rebirthplus:bait", 4)

# ------------------------------------------------------------------ bloc 7 : chapeaux 3D et compagnons (modeles Blockbench)
# 1 unite = 1 pixel du joueur. Chapeaux : la tete occupe x 4..12, y 0..8, z 4..12 (dessus de la tete a y = 8, face avant cote z = 4).
def el(f, t, tex, faces=("north", "south", "east", "west", "up", "down")):
    return {"from": f, "to": t, "faces": {fc: {"texture": tex} for fc in faces}}

def cos_model(kind, name, textures, elements):
    m = {"textures": dict(textures, particle=list(textures.values())[0]), "elements": elements}
    for base in (A, OUT):
        p = f'{base}/models/{kind}/{name}.json'; os.makedirs(os.path.dirname(p), exist_ok=True)
        json.dump(m, open(p, 'w'), indent=2)

G, Y, K, Wt, R_ = "minecraft:block/gold_block", "minecraft:block/yellow_concrete", "minecraft:block/black_concrete", "minecraft:block/white_concrete", "minecraft:block/red_concrete"
# couronne : anneau d'or + pointes + pierres
crown = [el([3.5, 8, 3.5], [12.5, 10, 4.5], "#g"), el([3.5, 8, 11.5], [12.5, 10, 12.5], "#g"), el([3.5, 8, 4.5], [4.5, 10, 11.5], "#g"), el([11.5, 8, 4.5], [12.5, 10, 11.5], "#g")]
for (x, z) in [(3.5, 3.5), (7.5, 3.5), (11.5, 3.5), (3.5, 11.5), (7.5, 11.5), (11.5, 11.5), (3.5, 7.5), (11.5, 7.5)]:
    crown.append(el([x, 10, z], [x + 1, 12, z + 1], "#g"))
crown += [el([7.3, 8.5, 3.2], [8.7, 9.5, 3.5], "#r"), el([7.3, 8.5, 12.5], [8.7, 9.5, 12.8], "#e")]
cos_model("hat", "hat_couronne", {"g": G, "r": "minecraft:block/redstone_block", "e": "minecraft:block/emerald_block"}, crown)
halo = [el([4, 11, 3], [12, 11.6, 4], "#h"), el([4, 11, 12], [12, 11.6, 13], "#h"), el([3, 11, 4], [4, 11.6, 12], "#h"), el([12, 11, 4], [13, 11.6, 12], "#h")]
cos_model("hat", "hat_aureole", {"h": "minecraft:block/glowstone"}, halo)
cos_model("hat", "hat_cornes", {"b": "minecraft:block/bone_block_side"}, [el([4, 7, 6], [5.5, 10, 7.5], "#b"), el([3, 9.5, 6], [4.5, 12, 7.5], "#b"), el([2.5, 11.5, 6.2], [3.5, 13.5, 7.2], "#b"),
    el([10.5, 7, 6], [12, 10, 7.5], "#b"), el([11.5, 9.5, 6], [13, 12, 7.5], "#b"), el([12.5, 11.5, 6.2], [13.5, 13.5, 7.2], "#b")])
cos_model("hat", "hat_chantier", {"y": Y, "w": Wt}, [el([3.5, 8, 3.5], [12.5, 11, 12.5], "#y"), el([4.5, 11, 4.5], [11.5, 12, 11.5], "#y"), el([7.5, 11, 3.5], [8.5, 12.5, 12.5], "#w"),
    el([2.5, 8, 2.5], [13.5, 8.6, 13.5], "#y")])
cos_model("hat", "hat_casquette", {"p": "minecraft:block/purple_concrete", "k": K, "w": Wt}, [el([3.6, 8, 3.6], [12.4, 10.5, 12.4], "#p"), el([4.5, 10.5, 4.5], [11.5, 11, 11.5], "#p"),
    el([4, 8, 0], [12, 8.6, 3.6], "#k"), el([6.5, 8.6, 3.4], [9.5, 10, 3.6], "#w")])
cos_model("hat", "hat_explorateur", {"k": "minecraft:block/stripped_birch_log", "b": "minecraft:block/brown_concrete"}, [el([1, 8, 1], [15, 8.7, 15], "#k"), el([3.5, 8.7, 3.5], [12.5, 12, 12.5], "#k"),
    el([3.4, 8.7, 3.4], [12.6, 9.7, 12.6], "#b"), el([4.5, 12, 4.5], [11.5, 12.6, 11.5], "#k")])
cos_model("hat", "hat_bob", {"g": "minecraft:block/green_concrete_powder", "l": "minecraft:block/lime_concrete"}, [el([2, 7.6, 2], [14, 8.3, 14], "#g"), el([3.6, 8.3, 3.6], [12.4, 11, 12.4], "#g"),
    el([4.5, 11, 4.5], [11.5, 11.5, 11.5], "#g"), el([3.5, 8.3, 3.5], [12.5, 9, 12.5], "#l")])
cos_model("hat", "hat_oreilles", {"p": "minecraft:block/pink_concrete", "w": "minecraft:block/pink_wool"}, [el([4, 8, 5.5], [6.5, 10, 7], "#p"), el([4.5, 10, 5.7], [6, 11.5, 6.8], "#p"),
    el([9.5, 8, 5.5], [12, 10, 7], "#p"), el([10, 10, 5.7], [11.5, 11.5, 6.8], "#p"), el([4.6, 8.2, 5.3], [5.9, 9.8, 5.5], "#w", ("north",)), el([10.1, 8.2, 5.3], [11.4, 9.8, 5.5], "#w", ("north",))])
cos_model("hat", "hat_citrouille", {"s": "minecraft:block/pumpkin_side", "f": "minecraft:block/carved_pumpkin", "t": "minecraft:block/pumpkin_top"},
    [{"from": [3.5, -0.5, 3.5], "to": [12.5, 8.5, 12.5], "faces": {"north": {"texture": "#f"}, "south": {"texture": "#s"}, "east": {"texture": "#s"}, "west": {"texture": "#s"}, "up": {"texture": "#t"}, "down": {"texture": "#t"}}},
     el([7.5, 8.5, 7.5], [8.5, 10, 8.5], "minecraft:block/oak_log" if False else "#t")])
party = [el([4.5 + i * 0.6, 8 + i * 1.2, 4.5 + i * 0.6], [11.5 - i * 0.6, 9.2 + i * 1.2, 11.5 - i * 0.6], "#a" if i % 2 == 0 else "#b") for i in range(5)]
party.append(el([7.3, 14, 7.3], [8.7, 15.2, 8.7], "#c"))
cos_model("hat", "hat_fete", {"a": "minecraft:block/cyan_concrete", "b": "minecraft:block/magenta_concrete", "c": "minecraft:block/yellow_concrete"}, party)

# compagnons : centres dans un cube 0..16
cos_model("pet", "pet_fantome", {"w": Wt, "k": K}, [el([4, 4, 4], [12, 13, 12], "#w"), el([4, 2, 4], [6, 4, 6], "#w"), el([7, 2, 6], [9, 4, 8], "#w"), el([10, 2, 10], [12, 4, 12], "#w"),
    el([5.5, 9, 3.8], [7, 11, 4], "#k", ("north",)), el([9, 9, 3.8], [10.5, 11, 4], "#k", ("north",))])
cos_model("pet", "pet_cube", {"c": "minecraft:block/light_blue_stained_glass", "i": "minecraft:block/sea_lantern"}, [el([4, 4, 4], [12, 12, 12], "#c"), el([6, 6, 6], [10, 10, 10], "#i")])
cos_model("pet", "pet_drone", {"m": "minecraft:block/gray_concrete", "k": K, "r": "minecraft:block/redstone_lamp_on"}, [el([5, 6, 5], [11, 9, 11], "#m"), el([7, 6.5, 4.8], [9, 8, 5], "#r", ("north",)),
    el([1, 9, 1], [5, 9.5, 5], "#k"), el([11, 9, 1], [15, 9.5, 5], "#k"), el([1, 9, 11], [5, 9.5, 15], "#k"), el([11, 9, 11], [15, 9.5, 15], "#k"),
    el([4.5, 8, 4.5], [5.5, 9.5, 5.5], "#m"), el([10.5, 8, 4.5], [11.5, 9.5, 5.5], "#m"), el([4.5, 8, 10.5], [5.5, 9.5, 11.5], "#m"), el([10.5, 8, 10.5], [11.5, 9.5, 11.5], "#m")])
cos_model("pet", "pet_abeille", {"y": Y, "k": K, "w": "minecraft:block/white_stained_glass"}, [el([4, 5, 3], [12, 11, 13], "#y"), el([4, 5, 6], [12, 11, 7.5], "#k"), el([4, 5, 9.5], [12, 11, 11], "#k"),
    el([5, 11, 6], [8, 11.5, 11], "#w"), el([8, 11, 6], [11, 11.5, 11], "#w"), el([7.5, 7, 13], [8.5, 8, 14.5], "#k")])
cos_model("pet", "pet_hibou", {"b": "minecraft:block/brown_wool", "c": "minecraft:block/white_wool", "o": "minecraft:block/orange_concrete", "k": K},
    [el([4, 3, 5], [12, 13, 11], "#b"), el([5, 7, 4.8], [11, 11, 5], "#c", ("north",)), el([6, 8.5, 4.6], [7.5, 10, 4.8], "#k", ("north",)), el([8.5, 8.5, 4.6], [10, 10, 4.8], "#k", ("north",)),
     el([7.5, 7, 4.5], [8.5, 8, 5], "#o"), el([4, 13, 6], [5.5, 14.5, 8], "#b"), el([10.5, 13, 6], [12, 14.5, 8], "#b")])
cos_model("pet", "pet_slime", {"s": "minecraft:block/slime_block", "k": K}, [el([4, 2, 4], [12, 10, 12], "#s"), el([5.5, 6, 3.8], [7, 7.5, 4], "#k", ("north",)), el([9, 6, 3.8], [10.5, 7.5, 4], "#k", ("north",))])
star = [el([6, 6, 6], [10, 10, 10], "#g"), el([7, 10, 7], [9, 13, 9], "#g"), el([7, 3, 7], [9, 6, 9], "#g"), el([10, 7, 7], [13, 9, 9], "#g"), el([3, 7, 7], [6, 9, 9], "#g")]
cos_model("pet", "pet_etoile", {"g": "minecraft:block/glowstone"}, star)
cos_model("pet", "pet_dragon", {"p": "minecraft:block/purple_concrete", "m": "minecraft:block/magenta_concrete", "k": K, "y": Y},
    [el([5, 5, 4], [11, 10, 12], "#p"), el([6, 8, 1], [10, 11, 4], "#p"), el([6.5, 9.5, 0.8], [7.5, 10.5, 1], "#y", ("north",)), el([8.5, 9.5, 0.8], [9.5, 10.5, 1], "#y", ("north",)),
     el([1, 9, 6], [5, 9.6, 10], "#m"), el([11, 9, 6], [15, 9.6, 10], "#m"), el([7, 6, 12], [9, 8, 15], "#p"), el([7, 11, 2], [8, 12.5, 3], "#k"), el([8, 11, 2], [9, 12.5, 3], "#k")])

# ------------------------------------------------------------------ ecriture des traductions
for f in ('fr_fr', 'en_us'):
    p = f'{A}/lang/{f}.json'
    d = json.load(open(p, encoding='utf-8'))
    d.update(LANG)
    json.dump(d, open(p, 'w', encoding='utf-8'), ensure_ascii=False, indent=2)
print('gen_plus OK :', len(LANG), 'traductions')
