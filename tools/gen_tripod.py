"""v4.1 : trepied photo (modeles Blockbench + texture 32x32)."""
from PIL import Image
import json, os, random
R = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'rebirthplus')
OUT = os.path.join(os.path.dirname(__file__), 'out', 'trepied'); os.makedirs(OUT, exist_ok=True)
for d in ('models/block', 'models/item', 'blockstates', 'textures/block'): os.makedirs(os.path.join(R, d), exist_ok=True)
rnd = random.Random(3)
im = Image.new('RGBA', (32, 32))
px = im.load()
for x in range(32):
    for y in range(32):
        if y < 16:   # metal sombre (pieds, rotule)
            v = 52 + rnd.randint(-5, 5) + (10 if x % 4 == 0 else 0); px[x, y] = (v, v, v + 6, 255)
        elif x < 16:  # coque du telephone
            v = 30 + rnd.randint(-3, 3); px[x, y] = (v, v - 2, v + 10, 255)
        else:         # ecran (lumineux) avec objectif
            px[x, y] = (40 + (y - 16) * 3, 90 + (x - 16) * 4, 170, 255)
for x in range(2, 6):
    for y in range(18, 22): px[x, y] = (12, 12, 16, 255)
px[3, 19] = (90, 160, 255, 255); px[4, 20] = (200, 230, 255, 255)
im.save(os.path.join(R, 'textures/block/phone_tripod.png')); im.resize((256, 256), Image.NEAREST).save(os.path.join(OUT, 'phone_tripod_x8.png'))
im.save(os.path.join(OUT, 'phone_tripod.png'))
T = 'rebirthplus:block/phone_tripod'
def el(f, t, uv, rot=None):
    e = {"from": f, "to": t, "faces": {k: {"uv": uv, "texture": "#t"} for k in ("north", "south", "east", "west", "up", "down")}}
    if rot: e["rotation"] = rot
    return e
legs = [
    el([7.25, -1, 7.25], [8.75, 13, 8.75], [0, 0, 2, 13], {"angle": 22.5, "axis": "x", "origin": [8, 13, 8]}),
    el([7.25, -1, 7.25], [8.75, 13, 8.75], [2, 0, 4, 13], {"angle": -22.5, "axis": "x", "origin": [8, 13, 8]}),
    el([7.25, -1, 7.25], [8.75, 13, 8.75], [4, 0, 6, 13], {"angle": 22.5, "axis": "z", "origin": [8, 13, 8]}),
    el([7, 11, 7], [9, 14, 9], [8, 0, 10, 3]),            # colonne
    el([6, 13.5, 6.5], [10, 14.5, 9.5], [10, 0, 14, 1]),  # plateau
]
base = {"parent": "block/block", "texture_size": [32, 32], "textures": {"t": T, "particle": T}, "elements": legs}
json.dump(base, open(os.path.join(R, 'models/block/phone_tripod.json'), 'w'), indent=1)
phone = dict(base); phone = json.loads(json.dumps(base))
ph = el([5, 14.5, 7.5], [11, 18.5, 8.5], [8, 8, 14, 12])
ph["faces"]["north"] = {"uv": [0, 8, 6, 12], "texture": "#t"}      # dos + objectif (cote de la scene)
ph["faces"]["south"] = {"uv": [8, 8, 14, 12], "texture": "#t"}     # ecran (cote du joueur)
phone["elements"].append(ph)
json.dump(phone, open(os.path.join(R, 'models/block/phone_tripod_phone.json'), 'w'), indent=1)
variants = {}
for f, r in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
    for p in ("false", "true"):
        v = {"model": "rebirthplus:block/phone_tripod" + ("_phone" if p == "true" else "")}
        if r: v["y"] = r
        variants[f"facing={f},phone={p}"] = v
json.dump({"variants": variants}, open(os.path.join(R, 'blockstates/phone_tripod.json'), 'w'), indent=1)
json.dump({"parent": "rebirthplus:block/phone_tripod_phone"}, open(os.path.join(R, 'models/item/phone_tripod.json'), 'w'), indent=1)
for f in ('models/block/phone_tripod.json', 'models/block/phone_tripod_phone.json', 'blockstates/phone_tripod.json'):
    import shutil; shutil.copy(os.path.join(R, f), os.path.join(OUT, os.path.basename(f)))
print('trepied ok')
