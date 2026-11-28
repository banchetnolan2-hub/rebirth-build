"""v5 : sonnette + interphone (texture 16x16 + modeles)."""
from PIL import Image
import json, os
R = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'rebirthplus')
OUT = os.path.join(os.path.dirname(__file__), 'out', 'sonnette'); os.makedirs(OUT, exist_ok=True)
im = Image.new('RGBA', (16, 16), (58, 60, 70, 255)); px = im.load()
for x in range(16):
    for y in range(16):
        if x in (0, 15) or y in (0, 15): px[x, y] = (40, 42, 50, 255)
for x in range(4, 12):
    for y in range(2, 6): px[x, y] = (20, 24, 30, 255)          # haut-parleur
for x in range(4, 12, 2):
    for y in range(3, 5): px[x, y] = (90, 95, 110, 255)
for x in range(5, 11):
    for y in range(8, 14):
        d = (x - 7.5) ** 2 + (y - 10.5) ** 2
        if d < 9: px[x, y] = (255, 214, 10, 255) if d < 4 else (200, 160, 0, 255)  # bouton lumineux
im.save(os.path.join(R, 'textures/block/doorbell.png')); im.save(os.path.join(OUT, 'doorbell.png'))
T = 'rebirthplus:block/doorbell'
model = {"parent": "block/block", "textures": {"t": T, "particle": T}, "elements": [
    {"from": [5, 4, 14], "to": [11, 12, 16], "faces": {"north": {"uv": [0, 0, 16, 16], "texture": "#t"}, "south": {"uv": [0, 0, 16, 16], "texture": "#t"},
     "east": {"uv": [0, 0, 2, 16], "texture": "#t"}, "west": {"uv": [0, 0, 2, 16], "texture": "#t"}, "up": {"uv": [0, 0, 16, 2], "texture": "#t"}, "down": {"uv": [0, 0, 16, 2], "texture": "#t"}}}]}
json.dump(model, open(os.path.join(R, 'models/block/doorbell.json'), 'w'), indent=1)
v = {}
for f, r in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
    v["facing=" + f] = {"model": "rebirthplus:block/doorbell", **({"y": r} if r else {})}
json.dump({"variants": v}, open(os.path.join(R, 'blockstates/doorbell.json'), 'w'), indent=1)
json.dump({"parent": "rebirthplus:block/doorbell"}, open(os.path.join(R, 'models/item/doorbell.json'), 'w'), indent=1)
for f in ('models/block/doorbell.json', 'blockstates/doorbell.json'):
    import shutil; shutil.copy(os.path.join(R, f), os.path.join(OUT, os.path.basename(f)))
d = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'data', 'rebirthplus', 'loot_tables', 'blocks')
json.dump({"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "rebirthplus:doorbell"}]}]}, open(os.path.join(d, 'doorbell.json'), 'w'))
for f, n in (('fr_fr', 'Sonnette'), ('en_us', 'Doorbell')):
    p = os.path.join(R, 'lang', f + '.json'); j = json.load(open(p)); j['block.rebirthplus.doorbell'] = n
    json.dump(j, open(p, 'w'), ensure_ascii=False, indent=1)
print('sonnette ok')
