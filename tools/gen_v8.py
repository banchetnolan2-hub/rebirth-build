"""REBIRTH TECH v7 : 3 nouvelles machines (compacteur, four a arc, malaxeur).
Copie le modele de la presse a plaques, dessine les ecrans (16x16) et la lueur,
ajoute blockstates, modeles, loot, recettes, langues et tag pioche. Copie dans tools/out_v8."""
import json, os, shutil
from PIL import Image

RES = '/home/claude/rebirth-tech/src/main/resources'
A = RES + '/assets/rebirthtech'
D = RES + '/data/rebirthtech'
OUT = '/home/claude/rebirth-tech/tools/out_v8'
os.makedirs(OUT + '/textures', exist_ok=True)

M = {
    'compactor': ('Compacteur', 'Compactor', (100, 116, 139), (226, 232, 240)),
    'arc_furnace': ('Four à arc', 'Arc Furnace', (56, 189, 248), (186, 230, 253)),
    'mixer': ('Malaxeur', 'Mixer', (163, 230, 53), (217, 249, 157)),
}

GLYPH = {
    # 12x12 : X = trait plein, o = trait doux
    'compactor': [
        "....XXXX....",
        "....XXXX....",
        "..XXXXXXXX..",
        "...XXXXXX...",
        "....XXXX....",
        ".....XX.....",
        "............",
        "..oooooooo..",
        "..oXXXXXXo..",
        "..oXXXXXXo..",
        "..oXXXXXXo..",
        "..oooooooo..",
    ],
    'arc_furnace': [
        "......XXX...",
        ".....XXX....",
        "....XXX.....",
        "...XXX......",
        "..XXXXXXX...",
        "......XXX...",
        ".....XXX....",
        "....XXX.....",
        "...XX.......",
        "..X.........",
        "oooooooooooo",
        ".o.o.o.o.o.o",
    ],
    'mixer': [
        "....XXXX....",
        "..XX....XX..",
        ".X...oo...X.",
        ".X..o..o..X.",
        "X..o.XX.o..X",
        "X..o.XX.o..X",
        "X...o..o...X",
        ".X...oo...X.",
        ".X........X.",
        "..XX....XX..",
        "....XXXX....",
        "............",
    ],
}


def W(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(obj, f, indent=1, ensure_ascii=False)


def screen(mid, on):
    _, _, col, light = M[mid]
    im = Image.new('RGBA', (16, 16), (10, 12, 18, 255))
    p = im.load()
    # cadre fin + leger degrade
    for y in range(16):
        for x in range(16):
            k = 8 - y // 2
            p[x, y] = (10 + k, 12 + k, 20 + k, 255)
            if x in (0, 15) or y in (0, 15):
                p[x, y] = (34, 38, 50, 255)
    g = GLYPH[mid]
    for y, row in enumerate(g):
        for x, ch in enumerate(row):
            if ch == '.':
                continue
            if on:
                c = light if ch == 'X' else col
            else:
                c = tuple(int(v * 0.45) for v in (col if ch == 'X' else (60, 66, 80)))
            p[x + 2, y + 2] = c + (255,)
    if on:  # lignes de balayage
        for y in range(1, 15, 3):
            for x in range(1, 15):
                r, gg, b, a = p[x, y]
                p[x, y] = (min(255, r + 10), min(255, gg + 10), min(255, b + 14), a)
    return im


def glow(mid):
    _, _, col, light = M[mid]
    im = Image.new('RGBA', (16, 16))
    p = im.load()
    for y in range(16):
        for x in range(16):
            d = abs(x - 7.5) + abs(y - 7.5)
            t = max(0.0, 1 - d / 15)
            p[x, y] = tuple(int(col[i] + (light[i] - col[i]) * t) for i in range(3)) + (255,)
    return im


src_model = json.load(open(A + '/models/block/plate_press.json', encoding='utf-8'))
src_on = json.load(open(A + '/models/block/plate_press_on.json', encoding='utf-8'))
src_bs = json.load(open(A + '/blockstates/plate_press.json', encoding='utf-8'))

for mid in M:
    for suf, on in (('_screen', False), ('_screen_on', True)):
        im = screen(mid, on)
        im.save(f'{A}/textures/block/{mid}{suf}.png'); im.save(f'{OUT}/textures/{mid}{suf}.png')
    g = glow(mid)
    g.save(f'{A}/textures/block/{mid}_glow.png'); g.save(f'{OUT}/textures/{mid}_glow.png')
    for name, src in ((mid, src_model), (mid + '_on', src_on)):
        m = json.loads(json.dumps(src).replace('plate_press', mid))
        W(f'{A}/models/block/{name}.json', m)
        W(f'{OUT}/models/{name}.json', m)
    W(f'{A}/blockstates/{mid}.json', json.loads(json.dumps(src_bs).replace('plate_press', mid)))
    W(f'{A}/models/item/{mid}.json', {"parent": f"rebirthtech:block/{mid}_on"})
    W(f'{D}/loot_tables/blocks/{mid}.json', {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
        {"type": "minecraft:item", "name": f"rebirthtech:{mid}"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})

T_, M_ = 'rebirthtech:', 'minecraft:'


def shaped(name, pat, key):
    W(f'{D}/recipes/{name}.json', {"type": "minecraft:crafting_shaped", "pattern": pat,
                                   "key": {k: {"item": v} for k, v in key.items()}, "result": {"item": T_ + name, "count": 1}})


shaped('compactor', ["PAP", "OMO", "PCP"], {'P': T_ + 'iron_plate', 'A': M_ + 'anvil', 'O': T_ + 'motor', 'M': T_ + 'machine_frame', 'C': T_ + 'circuit'})
shaped('arc_furnace', ["PBP", "RMR", "PCP"], {'P': T_ + 'copper_plate', 'B': M_ + 'blast_furnace', 'R': M_ + 'redstone_block', 'M': T_ + 'machine_frame', 'C': T_ + 'circuit'})
shaped('mixer', ["PWP", "OMO", "PCP"], {'P': T_ + 'iron_plate', 'W': M_ + 'water_bucket', 'O': T_ + 'motor', 'M': T_ + 'machine_frame', 'C': T_ + 'circuit'})

for lang, idx in (('fr_fr', 0), ('en_us', 1)):
    f = f'{A}/lang/{lang}.json'
    L = json.load(open(f, encoding='utf-8'))
    for mid, v in M.items():
        L[f'block.rebirthtech.{mid}'] = v[idx]
    W(f, L)

tagf = RES + '/data/minecraft/tags/blocks/mineable/pickaxe.json'
tg = json.load(open(tagf))
tg["values"] = sorted(set(tg["values"] + [f"rebirthtech:{b}" for b in M]))
W(tagf, tg)
print('ok v8')
