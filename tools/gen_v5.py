"""REBIRTH v3 (blocs 2 a 8) : icones des nouvelles applis, objets, blocs.
A lancer APRES gen_assets.py, gen_v2.py, gen_v3.py et gen_v4.py. Copie aussi tout dans tools/out_v5 (pour Blockbench)."""
import json, os, math, sys
sys.path.insert(0, os.path.dirname(__file__))
import pixel
pixel.OUT = '/home/claude/rebirth-tech/tools/out_v5'
from pixel import *
os.makedirs(pixel.OUT, exist_ok=True)

WHITE = (255, 255, 255, 255); WS = (255, 255, 255, 150); SH = (0, 0, 0, 90)

def app_icon(name, top, bottom, glyph):
    c = Canvas()
    c.rrect(0, 0, 31, 31, INK, 7)
    for y in range(1, 31):
        col = mix(hexc(top), hexc(bottom), (y - 1) / 29)
        for x in range(1, 31):
            dx = max(8 - x, 0, x - 23); dy = max(8 - y, 0, y - 23)
            if dx * dx + dy * dy <= 49 + 3: c.px(x, y, col)
    for x in range(6, 26): c.px(x, 2, (255, 255, 255, 70))
    for x in range(4, 28): c.px(x, 3, (255, 255, 255, 30))
    glyph(c)
    c.save(f'gui/os/{name}')

def g_guide(c):  # livre ouvert
    for x in range(5, 27):
        lift = int(2 * abs(x - 15.5) / 10.5)
        c.rect(x + 1, 10 - lift + 1, x + 1, 24 - lift + 1, SH)
        c.rect(x, 10 - lift, x, 24 - lift, WHITE if x != 15 and x != 16 else hexc(0xBAE6FD))
    for yy in (13, 16, 19):
        c.rect(7, yy, 13, yy, hexc(0x7DD3FC)); c.rect(18, yy, 24, yy, hexc(0x7DD3FC))
    c.rect(15, 8, 16, 25, hexc(0x0369A1))

def g_style(c):  # palette de peintre
    for y in range(32):
        for x in range(32):
            d = math.hypot(x + 0.5 - 16, (y + 0.5 - 16) * 1.15)
            if d <= 11 and math.hypot(x - 20.5, y - 20.5) > 3.2:
                c.px(x + 1, y + 1, SH)
    for y in range(32):
        for x in range(32):
            d = math.hypot(x + 0.5 - 16, (y + 0.5 - 16) * 1.15)
            if d <= 11 and math.hypot(x - 20.5, y - 20.5) > 3.2:
                c.px(x, y, WHITE)
    for (px_, py_, col) in [(11, 11, 0xF43F5E), (16, 9, 0xF59E0B), (21, 12, 0x22C55E), (10, 17, 0x3B82F6), (13, 22, 0xA855F7)]:
        c.circle(px_, py_, 1.8, hexc(col))

app_icon('app_guide', 0x38BDF8, 0x075985, g_guide)
app_icon('app_style', 0x818CF8, 0x3730A3, g_style)
print('gen_v5 : bloc 2 OK')

# ================================================================== BLOC 6 : cables, connecteurs, machines
R = '/home/claude/rebirth-tech/src/main/resources'
D = R + '/data/rebirthtech'
def W(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump(obj, open(path, 'w', encoding='utf-8'), indent=1, ensure_ascii=False)
    o = path.replace(R, pixel.OUT + '/res')
    os.makedirs(os.path.dirname(o), exist_ok=True)
    json.dump(obj, open(o, 'w', encoding='utf-8'), indent=1, ensure_ascii=False)

# --- cables : gaine sombre + bande de couleur (tension) + flux lumineux anime (8 images)
CABLES = {'cable': (0xF97316, 0x7C2D12), 'reinforced_cable': (0x3B82F6, 0x1E3A8A), 'superconductor_cable': (0xA855F7, 0x4C1D95)}
for name, (col, dark) in CABLES.items():
    frames = 8
    from PIL import Image
    im = Image.new('RGBA', (16, 16 * frames))
    for f in range(frames):
        for y in range(16):
            for x in range(16):
                if y in (5, 10): c = (24, 24, 32, 255)                   # gaine (bord)
                elif 6 <= y <= 9:
                    pulse = math.exp(-(((x - f * 2) % 16) - 0) ** 2 / 6.0) + math.exp(-(((x - f * 2 + 8) % 16) - 0) ** 2 / 6.0)
                    c = mix(hexc(col), (255, 255, 255, 255), min(0.85, pulse * 0.8))
                    if y in (6, 9): c = mix(c, hexc(dark), 0.45)
                else: c = (38, 38, 48, 255) if (x + y) % 5 else (30, 30, 40, 255)
                im.putpixel((x, y + f * 16), c)
    path = f'{pixel.A}/textures/block/{name}.png'
    im.save(path); os.makedirs(f'{pixel.OUT}/textures/block', exist_ok=True); im.save(f'{pixel.OUT}/textures/block/{name}.png')
    W(path + '.mcmeta', {"animation": {"frametime": 2}})
    # connecteur (bague claire) au centre
    c = Canvas(16, 16)
    for y in range(16):
        for x in range(16): c.px(x, y, (90, 96, 112, 255) if (x + y) % 3 else (120, 128, 146, 255))
    c.rect(0, 7, 15, 8, hexc(col))
    c.save(f'block/{name}_collar')
    tex = f'rebirthtech:block/{name}'
    a, b = 5, 11
    W(f'{pixel.A}/models/block/{name}_core.json', {"textures": {"t": tex, "c": f"rebirthtech:block/{name}_collar", "particle": tex}, "elements": [
        {"from": [a, a, a], "to": [b, b, b], "faces": {f: {"texture": "#t"} for f in ['north', 'south', 'east', 'west', 'up', 'down']}},
        {"from": [a - 0.5, a - 0.5, a - 0.5], "to": [b + 0.5, b + 0.5, b + 0.5], "faces": {f: {"texture": "#c"} for f in ['north', 'south', 'east', 'west', 'up', 'down']}}]})
    W(f'{pixel.A}/models/block/{name}_arm.json', {"textures": {"t": tex, "particle": tex}, "elements": [{"from": [a, a, 0], "to": [b, b, a], "faces": {
        "north": {"texture": "#t"}, "east": {"texture": "#t", "uv": [0, a, a, b]}, "west": {"texture": "#t", "uv": [0, a, a, b]},
        "up": {"texture": "#t", "uv": [a, 0, b, a], "rotation": 90}, "down": {"texture": "#t", "uv": [a, 0, b, a], "rotation": 90}}}]})
    parts = [{"apply": {"model": f"rebirthtech:block/{name}_core"}}]
    rot = {'north': {}, 'east': {"y": 90}, 'south': {"y": 180}, 'west': {"y": 270}, 'up': {"x": 270}, 'down': {"x": 90}}
    for d_, r in rot.items(): parts.append({"when": {d_: "true"}, "apply": dict({"model": f"rebirthtech:block/{name}_arm"}, **r)})
    W(f'{pixel.A}/blockstates/{name}.json', {"multipart": parts})
    W(f'{pixel.A}/models/item/{name}.json', {"parent": "minecraft:block/block", "textures": {"t": tex, "c": f"rebirthtech:block/{name}_collar", "particle": tex},
        "elements": [{"from": [a, a, 0], "to": [b, b, 16], "faces": {f: {"texture": "#t"} for f in ['north', 'south', 'east', 'west', 'up', 'down']}},
                     {"from": [a - 0.5, a - 0.5, 7], "to": [b + 0.5, b + 0.5, 9], "faces": {f: {"texture": "#c"} for f in ['north', 'south', 'east', 'west', 'up', 'down']}}],
        "display": {"gui": {"rotation": [30, 225, 0], "scale": [0.625, 0.625, 0.625]}}})

# --- fil aerien (gaine noire + reflet)
c = Canvas(16, 16)
for y in range(16):
    for x in range(16): c.px(x, y, (20, 20, 26, 255) if 3 < y < 12 else (45, 45, 56, 255))
for x in range(16): c.px(x, 5, (90, 90, 110, 255))
c.save('block/aerial_wire')

# --- connecteur : socle + isolateurs en verre bleute
c = Canvas(16, 16)
for y in range(16):
    for x in range(16): c.px(x, y, mix(hexc(0x7DD3FC), hexc(0x0369A1), y / 15))
c.rect(0, 4, 15, 4, hexc(0xE0F2FE)); c.rect(0, 10, 15, 10, hexc(0xE0F2FE))
c.save('block/connector_insulator')
c = Canvas(16, 16)
for y in range(16):
    for x in range(16): c.px(x, y, (70, 76, 92, 255) if (x // 4 + y // 4) % 2 else (58, 62, 76, 255))
c.save('block/connector_base')
W(f'{pixel.A}/models/block/cable_connector.json', {"textures": {"b": "rebirthtech:block/connector_base", "i": "rebirthtech:block/connector_insulator", "particle": "rebirthtech:block/connector_base"},
    "elements": [{"from": [4, 0, 4], "to": [12, 2, 12], "faces": {f: {"texture": "#b"} for f in ['north', 'south', 'east', 'west', 'up', 'down']}},
                 {"from": [6, 2, 6], "to": [10, 4, 10], "faces": {f: {"texture": "#i"} for f in ['north', 'south', 'east', 'west', 'up', 'down']}},
                 {"from": [5, 4, 5], "to": [11, 5, 11], "faces": {f: {"texture": "#i"} for f in ['north', 'south', 'east', 'west', 'up', 'down']}},
                 {"from": [6, 5, 6], "to": [10, 7, 10], "faces": {f: {"texture": "#i"} for f in ['north', 'south', 'east', 'west', 'up', 'down']}},
                 {"from": [5, 7, 5], "to": [11, 8, 11], "faces": {f: {"texture": "#i"} for f in ['north', 'south', 'east', 'west', 'up', 'down']}},
                 {"from": [7, 8, 7], "to": [9, 10, 9], "faces": {f: {"texture": "#b"} for f in ['north', 'south', 'east', 'west', 'up', 'down']}}]})
v = {}
for face, r in {'up': {}, 'down': {"x": 180}, 'north': {"x": 90}, 'south': {"x": 90, "y": 180}, 'west': {"x": 90, "y": 270}, 'east': {"x": 90, "y": 90}}.items():
    v[f"facing={face}"] = dict({"model": "rebirthtech:block/cable_connector"}, **r)
W(f'{pixel.A}/blockstates/cable_connector.json', {"variants": v})
W(f'{pixel.A}/models/item/cable_connector.json', {"parent": "rebirthtech:block/cable_connector"})

# --- boitier de batterie geante
c = Canvas(16, 16)
for y in range(16):
    for x in range(16): c.px(x, y, (36, 44, 52, 255))
c.rect(0, 0, 15, 0, (70, 80, 92, 255)); c.rect(0, 15, 15, 15, (20, 24, 30, 255))
for i in range(3):
    c.rect(3 + i * 4, 3, 4 + i * 4, 12, hexc(0x065F46)); c.rect(3 + i * 4, 6, 4 + i * 4, 12, hexc(0x10B981))
c.save('block/battery_casing')
W(f'{pixel.A}/models/block/battery_casing.json', {"parent": "minecraft:block/cube_all", "textures": {"all": "rebirthtech:block/battery_casing"}})
W(f'{pixel.A}/blockstates/battery_casing.json', {"variants": {"": {"model": "rebirthtech:block/battery_casing"}}})
W(f'{pixel.A}/models/item/battery_casing.json', {"parent": "rebirthtech:block/battery_casing"})

# --- objets : plaques + bobine de cable
def item_tex(name, fn):
    c = Canvas(16, 16); fn(c); c.save(f'item/{name}')
    W(f'{pixel.A}/models/item/{name}.json', {"parent": "item/generated", "textures": {"layer0": f"rebirthtech:item/{name}"}})
for name, col in (('iron_plate', 0xD1D5DB), ('copper_plate', 0xEA8A4E), ('gold_plate', 0xFACC15)):
    def plate(c, col=col):
        c.rect(2, 4, 13, 11, INK); c.rect(3, 5, 12, 10, hexc(col)); c.rect(3, 5, 12, 5, mix(hexc(col), WHITE, 0.5)); c.rect(3, 10, 12, 10, mix(hexc(col), INK, 0.4))
        c.px(4, 6, WHITE); c.px(11, 9, mix(hexc(col), INK, 0.3))
    item_tex(name, plate)
def coil(c):
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if d < 7: c.px(x, y, INK if d > 6.2 else ((60, 60, 70, 255) if d > 2.5 else (120, 90, 60, 255)))
    for k in range(5): c.rect(2, 4 + k * 2, 13, 4 + k * 2, (25, 25, 30, 255))
    c.rect(6, 6, 9, 9, (150, 110, 70, 255))
item_tex('cable_coil', coil)

# --- butin, outils, langues, recettes
NEW = ['wind_turbine', 'hydro_turbine', 'giant_battery', 'floating_solar', 'plate_press', 'sawmill', 'centrifuge', 'printer_3d', 'sorter', 'item_vacuum', 'elevator',
       'drone_pad', 'superconductor_cable', 'cable_connector', 'battery_casing']
for b in NEW:
    W(f'{D}/loot_tables/blocks/{b}.json', {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"rebirthtech:{b}"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
tagf = R + '/data/minecraft/tags/blocks/mineable/pickaxe.json'
tg = json.load(open(tagf)); tg["values"] = sorted(set(tg["values"] + [f"rebirthtech:{b}" for b in NEW])); W(tagf, tg)
fr = json.load(open(f'{pixel.A}/lang/fr_fr.json', encoding='utf-8')); en = json.load(open(f'{pixel.A}/lang/en_us.json', encoding='utf-8'))
for k, f_, e_ in [('superconductor_cable', 'Câble supraconducteur', 'Superconductor Cable'), ('cable_connector', 'Connecteur de câble aérien', 'Aerial Cable Connector'),
                  ('battery_casing', 'Boîtier de batterie géante', 'Giant Battery Casing')]:
    fr[f'block.rebirthtech.{k}'] = f_; en[f'block.rebirthtech.{k}'] = e_
for k, f_, e_ in [('iron_plate', 'Plaque de fer', 'Iron Plate'), ('copper_plate', 'Plaque de cuivre', 'Copper Plate'), ('gold_plate', "Plaque d'or", 'Gold Plate'),
                  ('cable_coil', 'Bobine de câble', 'Cable Coil')]:
    fr[f'item.rebirthtech.{k}'] = f_; en[f'item.rebirthtech.{k}'] = e_
fr['tooltip.rebirthtech.superconductor_cable'] = 'Transporte une énergie quasi illimitée'; en['tooltip.rebirthtech.superconductor_cable'] = 'Carries almost unlimited energy'
fr['tooltip.rebirthtech.cable_connector'] = 'Pose-le sur une machine, puis relie-le avec une bobine'; en['tooltip.rebirthtech.cable_connector'] = 'Place it on a machine, then link with a coil'
W(f'{pixel.A}/lang/fr_fr.json', fr); W(f'{pixel.A}/lang/en_us.json', en)
M_, T_ = 'minecraft:', 'rebirthtech:'
def shaped(name, pat, key, res, n=1):
    W(f'{D}/recipes/{name}.json', {"type": "minecraft:crafting_shaped", "pattern": pat, "key": {k: {"item": v} for k, v in key.items()}, "result": {"item": res, "count": n}})
shaped('wind_turbine', [" P ", "PMP", " I "], {'P': T_ + 'iron_plate', 'M': T_ + 'motor', 'I': M_ + 'iron_block'}, T_ + 'wind_turbine')
shaped('hydro_turbine', ["PBP", "OMO", "PCP"], {'P': T_ + 'copper_plate', 'B': M_ + 'bucket', 'O': T_ + 'motor', 'M': T_ + 'machine_frame', 'C': T_ + 'circuit'}, T_ + 'hydro_turbine')
shaped('floating_solar', ["SSS", "PMP", "LLL"], {'S': T_ + 'solar_panel', 'P': T_ + 'copper_plate', 'M': T_ + 'machine_frame', 'L': M_ + 'lily_pad'}, T_ + 'floating_solar')
shaped('battery_casing', ["PRP", "RBR", "PRP"], {'P': T_ + 'iron_plate', 'R': M_ + 'redstone_block', 'B': T_ + 'battery'}, T_ + 'battery_casing', 4)
shaped('giant_battery', ["CAC", "BMB", "CAC"], {'C': T_ + 'battery_casing', 'A': T_ + 'advanced_circuit', 'B': T_ + 'battery', 'M': T_ + 'machine_frame'}, T_ + 'giant_battery')
shaped('plate_press', ["IPI", "OMO", "ICI"], {'I': M_ + 'iron_ingot', 'P': M_ + 'piston', 'O': T_ + 'motor', 'M': T_ + 'machine_frame', 'C': T_ + 'circuit'}, T_ + 'plate_press')
shaped('sawmill', ["ISI", "OMO", "ICI"], {'I': M_ + 'iron_ingot', 'S': M_ + 'stonecutter', 'O': T_ + 'motor', 'M': T_ + 'machine_frame', 'C': T_ + 'circuit'}, T_ + 'sawmill')
shaped('centrifuge', ["PGP", "OMO", "PCP"], {'P': T_ + 'iron_plate', 'G': M_ + 'glass', 'O': T_ + 'motor', 'M': T_ + 'machine_frame', 'C': T_ + 'advanced_circuit'}, T_ + 'centrifuge')
shaped('printer_3d', ["PGP", "CMC", "PDP"], {'P': T_ + 'iron_plate', 'G': M_ + 'glass_pane', 'C': T_ + 'advanced_circuit', 'M': T_ + 'machine_frame', 'D': M_ + 'dispenser'}, T_ + 'printer_3d')
shaped('sorter', ["PHP", "CMC", "PHP"], {'P': T_ + 'iron_plate', 'H': M_ + 'hopper', 'C': T_ + 'circuit', 'M': T_ + 'machine_frame'}, T_ + 'sorter')
shaped('item_vacuum', ["PEP", "OMO", "PHP"], {'P': T_ + 'iron_plate', 'E': M_ + 'ender_pearl', 'O': T_ + 'motor', 'M': T_ + 'machine_frame', 'H': M_ + 'hopper'}, T_ + 'item_vacuum')
shaped('elevator', ["PPP", "EME", "PPP"], {'P': T_ + 'iron_plate', 'E': M_ + 'ender_pearl', 'M': T_ + 'machine_frame'}, T_ + 'elevator', 2)
shaped('drone_pad', ["OCO", "PMP", "PEP"], {'O': T_ + 'motor', 'C': T_ + 'advanced_circuit', 'P': T_ + 'gold_plate', 'M': T_ + 'machine_frame', 'E': M_ + 'ender_eye'}, T_ + 'drone_pad')
shaped('superconductor_cable', ["GGG", "ERE", "GGG"], {'G': T_ + 'gold_plate', 'E': T_ + 'elite_circuit', 'R': T_ + 'reinforced_cable'}, T_ + 'superconductor_cable', 8)
shaped('cable_connector', [" G ", "PRP"], {'G': M_ + 'glass', 'P': T_ + 'copper_plate', 'R': T_ + 'reinforced_cable'}, T_ + 'cable_connector', 4)
shaped('cable_coil', [" C ", "CSC", " C "], {'C': T_ + 'reinforced_cable', 'S': M_ + 'stick'}, T_ + 'cable_coil')
print('gen_v5 : bloc 6 OK')
