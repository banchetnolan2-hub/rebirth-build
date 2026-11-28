"""Genere les textures, modeles et langues de REBIRTH TRADE (lancer depuis la racine du depot)."""
import json, os, random
from PIL import Image, ImageDraw

R = "src/main/resources/assets/rebirthtrade"
def w(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f: json.dump(obj, f, ensure_ascii=False, indent=2)

# ---------------------------------------------------------------- billets (32x32)
COLORS = {10: ((96, 165, 250), (30, 64, 175)), 50: ((74, 222, 128), (21, 128, 61)), 100: ((250, 204, 21), (161, 98, 7)),
          500: ((244, 114, 182), (157, 23, 77)), 1000: ((192, 132, 252), (88, 28, 135))}
DIG = {"0": ["111", "101", "101", "101", "111"], "1": ["010", "110", "010", "010", "111"], "5": ["111", "100", "111", "001", "111"]}
for v, (light, dark) in COLORS.items():
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.rectangle([1, 8, 30, 24], fill=light + (255,), outline=dark + (255,))
    d.rectangle([3, 10, 28, 22], outline=tuple(min(255, c + 40) for c in light) + (255,))
    d.ellipse([12, 11, 19, 20], fill=dark + (255,)); d.line([15, 12, 15, 19], fill=light + (255,)); d.line([16, 12, 16, 19], fill=light + (255,))
    s = str(v); x = 30 - 4 * len(s) - 1
    for ch in s:
        for yy, row in enumerate(DIG[ch]):
            for xx, b in enumerate(row):
                if b == "1": im.putpixel((x + xx, 17 + yy - 6), dark + (255,))
        x += 4
    os.makedirs(f"{R}/textures/item", exist_ok=True); im.save(f"{R}/textures/item/billet_{v}.png")
    w(f"{R}/models/item/billet_{v}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"rebirthtrade:item/billet_{v}"}})

# ---------------------------------------------------------------- station de trading (16x16)
random.seed(4)
def metal(seed):
    im = Image.new("RGBA", (16, 16)); r = random.Random(seed)
    for y in range(16):
        for x in range(16):
            v = 34 + r.randint(-4, 4); im.putpixel((x, y), (v, v + 2, v + 8, 255))
    d = ImageDraw.Draw(im); d.rectangle([0, 0, 15, 15], outline=(20, 22, 30, 255)); return im
os.makedirs(f"{R}/textures/block", exist_ok=True)
metal(1).save(f"{R}/textures/block/station_side.png")
top = metal(2); d = ImageDraw.Draw(top); d.rectangle([3, 3, 12, 12], outline=(250, 204, 21, 255)); top.save(f"{R}/textures/block/station_top.png")
front = metal(3); d = ImageDraw.Draw(front)
d.rectangle([1, 1, 14, 10], fill=(8, 12, 22, 255), outline=(59, 130, 246, 255))
pts = [(2, 8), (4, 6), (6, 7), (8, 4), (10, 5), (13, 2)]
for (a, b), (c, e) in zip(pts, pts[1:]): d.line([a, b, c, e], fill=(34, 197, 94, 255))
for x in range(2, 14, 2): d.point((x, 12), fill=(156, 163, 175, 255)); d.point((x, 14), fill=(156, 163, 175, 255))
front.save(f"{R}/textures/block/station_front.png")
w(f"{R}/models/block/trading_station.json", {"parent": "minecraft:block/orientable", "textures": {
    "top": "rebirthtrade:block/station_top", "front": "rebirthtrade:block/station_front", "side": "rebirthtrade:block/station_side"}})
w(f"{R}/models/item/trading_station.json", {"parent": "rebirthtrade:block/trading_station"})
w(f"{R}/blockstates/trading_station.json", {"variants": {f"facing={f}": {"model": "rebirthtrade:block/trading_station", **({"y": r} if r else {})}
    for f, r in [("north", 0), ("east", 90), ("south", 180), ("west", 270)]}})

# ---------------------------------------------------------------- langues
fr = {"block.rebirthtrade.trading_station": "Station de trading", "item.rebirthtrade.trading_station": "Station de trading",
      "itemGroup.rebirthtrade.main": "REBIRTH TRADE"}
for v in COLORS: fr[f"item.rebirthtrade.billet_{v}"] = f"Billet de {v} RD"
w(f"{R}/lang/fr_fr.json", fr); w(f"{R}/lang/en_us.json", fr)
print("assets OK")
