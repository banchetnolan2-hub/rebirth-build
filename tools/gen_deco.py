"""Deco et accessoires de la Bourse : textures, modeles 3D (ouvrables dans Blockbench), blockstates, langues, butins.
Chaque objet est decrit pour un bloc tourne vers le NORD (le joueur le regarde depuis le nord, face avant en z=0)."""
import json, os, random
from PIL import Image, ImageDraw

R = "src/main/resources/assets/rebirthtrade"
D = "src/main/resources/data/rebirthtrade"
def w(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f: json.dump(obj, f, ensure_ascii=False, indent=1)

# ---------------------------------------------------------------- textures 16x16
def tex(name, base, noise=6, draw=None, seed=0):
    r = random.Random(hash(name) & 0xffff)
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            n = r.randint(-noise, noise)
            im.putpixel((x, y), tuple(max(0, min(255, c + n)) for c in base) + (255,))
    if draw: draw(ImageDraw.Draw(im), im)
    os.makedirs(f"{R}/textures/block/deco", exist_ok=True)
    im.save(f"{R}/textures/block/deco/{name}.png")

def grain(d, im):
    for y in range(0, 16, 3): d.line([0, y, 15, y], fill=tuple(max(0, c - 18) for c in im.getpixel((0, y))[:3]) + (255,))
def money(d, im):
    d.rectangle([1, 3, 14, 12], outline=(21, 128, 61, 255)); d.ellipse([6, 5, 9, 10], outline=(21, 128, 61, 255))
def screen(d, im):
    d.rectangle([0, 0, 15, 15], fill=(6, 10, 22, 255))
    pts = [(1, 12), (4, 9), (6, 10), (9, 5), (11, 7), (14, 2)]
    for (a, b), (c, e) in zip(pts, pts[1:]): d.line([a, b, c, e], fill=(34, 197, 94, 255))
    d.line([0, 14, 15, 14], fill=(59, 130, 246, 255))
def screen2(d, im):
    d.rectangle([0, 0, 15, 15], fill=(6, 10, 22, 255))
    for i, h in enumerate([4, 7, 5, 9, 11, 8, 12]):
        col = (34, 197, 94, 255) if i % 3 else (239, 68, 68, 255)
        d.line([1 + i * 2, 14, 1 + i * 2, 14 - h], fill=col)
def lcd(d, im):
    d.rectangle([2, 4, 13, 11], fill=(20, 40, 20, 255)); d.line([4, 7, 11, 7], fill=(120, 255, 120, 255)); d.line([4, 9, 9, 9], fill=(120, 255, 120, 255))
def keypad(d, im):
    for y in range(3, 14, 3):
        for x in range(3, 14, 4): d.rectangle([x, y, x + 1, y + 1], fill=(200, 200, 210, 255))
def clockface(d, im):
    for cx in (3, 8, 13):
        d.ellipse([cx - 2, 5, cx + 2, 10], fill=(240, 240, 240, 255), outline=(30, 30, 30, 255)); d.line([cx, 7, cx, 6], fill=(0, 0, 0, 255)); d.line([cx, 7, cx + 1, 8], fill=(0, 0, 0, 255))
def sign(d, im):
    d.rectangle([0, 0, 15, 15], fill=(10, 10, 20, 255))
    for x, col in [(1, 3), (4, 3), (7, 3), (10, 3), (13, 2)]: d.rectangle([x, 6, x + col - 2, 9], fill=(250, 204, 21, 255))
def board(d, im):
    d.rectangle([1, 1, 14, 14], fill=(245, 245, 245, 255), outline=(150, 150, 150, 255))
    d.line([2, 11, 5, 8, 8, 9, 13, 3], fill=(37, 99, 235, 255))
def globe(d, im):
    d.rectangle([0, 0, 15, 15], fill=(30, 90, 190, 255))
    for (x, y, ww, hh) in [(2, 3, 4, 3), (9, 2, 5, 4), (4, 9, 3, 4), (10, 9, 3, 3)]: d.rectangle([x, y, x + ww, y + hh], fill=(60, 160, 80, 255))
def atm(d, im):
    d.rectangle([2, 1, 13, 7], fill=(6, 10, 22, 255), outline=(59, 130, 246, 255)); d.line([4, 4, 11, 4], fill=(34, 197, 94, 255))
    for y in (9, 11):
        for x in (3, 6, 9, 12): d.point((x, y), fill=(210, 210, 220, 255))
    d.rectangle([4, 13, 11, 14], fill=(15, 15, 15, 255))
def safe(d, im):
    d.rectangle([1, 1, 14, 14], outline=(40, 40, 46, 255)); d.ellipse([5, 5, 10, 10], fill=(150, 150, 160, 255), outline=(60, 60, 66, 255)); d.line([7, 5, 7, 10], fill=(60, 60, 66, 255))
def cabinet(d, im):
    for y in (1, 6, 11): d.rectangle([1, y, 14, y + 4], outline=(70, 75, 85, 255)); d.line([6, y + 2, 9, y + 2], fill=(200, 200, 210, 255))

tex("dark_wood", (70, 45, 30), 5, grain); tex("light_wood", (170, 125, 80), 5, grain)
tex("metal", (150, 155, 165), 4); tex("dark_metal", (45, 48, 56), 4); tex("black", (18, 18, 22), 2)
tex("screen", (6, 10, 22), 0, screen); tex("screen2", (6, 10, 22), 0, screen2)
tex("gold", (240, 190, 40), 10); tex("bronze", (150, 95, 45), 10); tex("dark_bronze", (90, 60, 35), 8)
tex("money", (130, 200, 120), 6, money); tex("white", (235, 235, 238), 3); tex("red", (190, 40, 40), 6)
tex("leather", (110, 60, 30), 6); tex("leather_black", (30, 28, 30), 4); tex("paper", (225, 215, 180), 6)
tex("lcd", (40, 44, 50), 3, lcd); tex("keypad", (40, 44, 50), 3, keypad); tex("clocks", (25, 25, 30), 2, clockface)
tex("sign", (10, 10, 20), 0, sign); tex("whiteboard", (235, 235, 238), 2, board); tex("globe", (30, 90, 190), 6, globe)
tex("atm", (60, 64, 74), 3, atm); tex("safe", (95, 98, 108), 4, safe); tex("cabinet", (95, 100, 110), 4, cabinet)
tex("lamp", (255, 230, 150), 6); tex("green_glass", (20, 120, 60), 8); tex("chrome", (200, 205, 215), 6)

# ---------------------------------------------------------------- modeles
def box(a, b, t, front=None, top=None):
    faces = {}
    for f in ["north", "south", "east", "west", "up", "down"]:
        tt = t
        if f == "north" and front: tt = front
        if f == "up" and top: tt = top
        faces[f] = {"texture": "#" + tt}
    return {"from": a, "to": b, "faces": faces}

DECO = {
 # id : (nom, [boites], (forme collision), lumiere, action)
 "trader_desk": ("Bureau de trader", [box([0,13,0],[16,15,16],"dark_wood"), box([0,0,1],[2,13,15],"dark_wood"), box([14,0,1],[16,13,15],"dark_wood"), box([2,6,12],[14,13,15],"dark_wood")], (0,0,0,16,15,16), 0, ""),
 "trader_chair": ("Fauteuil de trader", [box([4,0,4],[12,1,12],"black"), box([7.5,1,7.5],[8.5,6,8.5],"chrome"), box([3,6,3],[13,8,13],"leather_black"), box([3,8,11],[13,18,13],"leather_black"), box([2,8,4],[3,11,12],"black"), box([13,8,4],[14,11,12],"black")], (3,0,3,13,16,13), 0, ""),
 "desk_monitors": ("Écrans de trading", [box([0,0,7],[16,1,11],"black"), box([7,1,9],[9,4,10],"dark_metal"), box([0,4,8],[6,11,9],"dark_metal","screen2"), box([5,4,7.5],[11,11,8.5],"dark_metal","screen"), box([10,4,8],[16,11,9],"dark_metal","screen2")], (0,0,6,16,11,12), 7, "station"),
 "desk_lamp": ("Lampe de bureau", [box([5,0,5],[11,1,11],"dark_metal"), box([7.5,1,7.5],[8.5,9,8.5],"chrome"), box([5,9,5],[11,12,11],"green_glass"), box([6,8.5,6],[10,9,10],"lamp")], (5,0,5,11,12,11), 13, ""),
 "desk_phone": ("Téléphone de bureau", [box([4,0,4],[12,3,12],"black","keypad"), box([3,3,6],[13,5,9],"black")], (3,0,4,13,5,12), 0, ""),
 "filing_cabinet": ("Classeur", [box([2,0,2],[14,16,14],"metal","cabinet")], (2,0,2,14,16,14), 0, ""),
 "whiteboard": ("Tableau blanc", [box([0,2,14],[16,15,15],"metal","whiteboard"), box([1,0,15],[2,2,16],"metal"), box([14,0,15],[15,2,16],"metal")], (0,0,13,16,15,16), 0, ""),
 "bull_statue": ("Statue du taureau", [box([2,0,2],[14,2,14],"dark_bronze"), box([3,6,4],[13,11,12],"bronze"), box([0,7,6],[3,11,10],"bronze"), box([-1,10,5],[1,13,6],"bronze"), box([-1,10,10],[1,13,11],"bronze"), box([4,2,5],[6,6,7],"bronze"), box([10,2,5],[12,6,7],"bronze"), box([4,2,9],[6,6,11],"bronze"), box([10,2,9],[12,6,11],"bronze")], (1,0,2,15,13,14), 0, ""),
 "bear_statue": ("Statue de l'ours", [box([2,0,2],[14,2,14],"dark_bronze"), box([3,4,4],[13,10,12],"bronze"), box([0,6,5],[4,11,11],"bronze"), box([1,11,5],[2,12,6],"bronze"), box([1,11,10],[2,12,11],"bronze"), box([4,2,5],[6,4,7],"bronze"), box([10,2,5],[12,4,7],"bronze"), box([4,2,9],[6,4,11],"bronze"), box([10,2,9],[12,4,11],"bronze")], (2,0,2,14,12,14), 0, ""),
 "opening_bell": ("Cloche d'ouverture", [box([3,0,3],[13,2,13],"dark_wood"), box([7,2,7],[9,5,9],"dark_metal"), box([5,5,5],[11,12,11],"gold"), box([6,12,6],[10,14,10],"gold")], (3,0,3,13,14,13), 0, "bell"),
 "trade_globe": ("Globe de la Bourse", [box([4,0,4],[12,1,12],"dark_wood"), box([7.5,1,7.5],[8.5,4,8.5],"gold"), box([3,4,3],[13,14,13],"globe")], (3,0,3,13,14,13), 0, ""),
 "market_clocks": ("Horloges des marchés", [box([0,5,15],[16,11,16],"black","clocks")], (0,5,15,16,11,16), 0, ""),
 "bourse_sign": ("Enseigne BOURSE", [box([0,5,14],[16,11,16],"black","sign")], (0,5,14,16,11,16), 15, ""),
 "cash_stack": ("Liasses de billets", [box([3,0,3],[9,3,8],"money"), box([8,0,7],[13,4,12],"money"), box([4,3,4],[8,5,7],"money")], (3,0,3,13,5,12), 0, ""),
 "gold_bars": ("Lingots empilés", [box([2,0,3],[7,2,13],"gold"), box([8,0,3],[13,2,13],"gold"), box([4,2,4],[11,4,12],"gold")], (2,0,3,13,4,13), 0, ""),
 "safe": ("Coffre-fort", [box([1,0,1],[15,16,15],"dark_metal","safe")], (1,0,1,15,16,15), 0, ""),
 "briefcase": ("Mallette de billets", [box([2,0,5],[14,9,11],"leather","money"), box([6,9,7],[10,10,9],"black")], (2,0,5,14,10,11), 0, ""),
 "cash_counter": ("Compteur de billets", [box([3,0,4],[13,5,12],"dark_metal","lcd"), box([5,5,6],[11,7,10],"money")], (3,0,4,13,7,12), 0, ""),
 "payment_terminal": ("Terminal de paiement", [box([5,0,4],[11,3,12],"black","keypad"), box([5.5,3,9],[10.5,6,11],"black","lcd")], (5,0,4,11,6,12), 0, "bank"),
 "atm": ("Distributeur de billets", [box([1,0,3],[15,16,16],"dark_metal","atm"), box([2,7,2],[14,8,3],"black")], (1,0,2,15,16,16), 8, "bank"),
 "price_alarm": ("Alarme de cours", [box([5,0,5],[11,2,11],"dark_metal"), box([6,2,6],[10,7,10],"red"), box([7,7,7],[9,8,9],"lamp")], (5,0,5,11,8,11), 6, "alarm"),
}

texs = {t: f"rebirthtrade:block/deco/{t}" for t in ["dark_wood","light_wood","metal","dark_metal","black","screen","screen2","gold","bronze","dark_bronze","money","white","red","leather","leather_black","paper","lcd","keypad","clocks","sign","whiteboard","globe","atm","safe","cabinet","lamp","green_glass","chrome"]}
lang = {}
for bid, (name, boxes, shape, light, action) in DECO.items():
    used = sorted({f["texture"][1:] for b in boxes for f in b["faces"].values()})
    tx = {t: texs[t] for t in used}; tx["particle"] = texs[used[0]]
    w(f"{R}/models/block/{bid}.json", {"textures": tx, "elements": boxes})
    w(f"{R}/models/item/{bid}.json", {"parent": f"rebirthtrade:block/{bid}"})
    w(f"{R}/blockstates/{bid}.json", {"variants": {f"facing={f}": {"model": f"rebirthtrade:block/{bid}", **({"y": r} if r else {})} for f, r in [("north", 0), ("east", 90), ("south", 180), ("west", 270)]}})
    w(f"{D}/loot_tables/blocks/{bid}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"rebirthtrade:{bid}"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    lang[f"block.rebirthtrade.{bid}"] = name

# ---------------------------------------------------------------- ecran geant + bandeau mural
tex("screen_frame", (20, 22, 28), 2)
tex("screen_face", (4, 6, 12), 1)
for bid, name, depth in [("market_screen", "Écran géant (à coller)", 2), ("ticker_wall", "Bandeau de cours mural", 2)]:
    w(f"{R}/models/block/{bid}.json", {"textures": {"frame": "rebirthtrade:block/deco/screen_frame", "face": "rebirthtrade:block/deco/screen_face", "particle": "rebirthtrade:block/deco/screen_frame"},
        "elements": [{"from": [0, 0, 16 - depth], "to": [16, 16, 16], "faces": {"north": {"texture": "#face"}, "south": {"texture": "#frame"}, "east": {"texture": "#frame"}, "west": {"texture": "#frame"}, "up": {"texture": "#frame"}, "down": {"texture": "#frame"}}}]})
    w(f"{R}/models/item/{bid}.json", {"parent": f"rebirthtrade:block/{bid}"})
    w(f"{R}/blockstates/{bid}.json", {"variants": {f"facing={f}": {"model": f"rebirthtrade:block/{bid}", **({"y": r} if r else {})} for f, r in [("north", 0), ("east", 90), ("south", 180), ("west", 270)]}})
    w(f"{D}/loot_tables/blocks/{bid}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"rebirthtrade:{bid}"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    lang[f"block.rebirthtrade.{bid}"] = name

# fusion dans les langues existantes
for lf in ("fr_fr", "en_us"):
    p = f"{R}/lang/{lf}.json"
    cur = json.load(open(p, encoding="utf-8")) if os.path.exists(p) else {}
    cur.update(lang); w(p, cur)

# recettes simples pour l'ecran et le bandeau
w(f"{D}/recipes/market_screen.json", {"type": "minecraft:crafting_shaped", "pattern": ["GGG", "GRG", "III"], "key": {"G": {"item": "minecraft:black_stained_glass_pane"}, "R": {"item": "minecraft:redstone"}, "I": {"item": "minecraft:iron_ingot"}}, "result": {"item": "rebirthtrade:market_screen", "count": 4}})
w(f"{D}/recipes/ticker_wall.json", {"type": "minecraft:crafting_shaped", "pattern": ["GGG", "RRR"], "key": {"G": {"item": "minecraft:black_stained_glass_pane"}, "R": {"item": "minecraft:redstone"}}, "result": {"item": "rebirthtrade:ticker_wall", "count": 3}})

# liste Java (pour l'enregistrement) : id, x0..z1, lumiere, action
with open("tools/deco_list.txt", "w", encoding="utf-8") as f:
    for bid, (name, boxes, s, light, action) in DECO.items(): f.write(f'{bid};{";".join(str(v) for v in s)};{light};{action}\n')
print("deco OK", len(DECO))
