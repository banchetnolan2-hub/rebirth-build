"""REBIRTH TECH v2 : modeles 3D, textures, sons, recettes, langues (s'execute apres gen_assets.py)."""
import json, os, math, random, subprocess
from PIL import Image

R = '/home/claude/rebirth-tech/src/main/resources'
A = R + '/assets/rebirthtech'
D = R + '/data/rebirthtech'
for p in ['models/block/part', 'textures/models/armor', 'sounds']:
    os.makedirs(f'{A}/{p}', exist_ok=True)


def W(path, obj):
    open(path, 'w', encoding='utf-8').write(json.dumps(obj, indent=1, ensure_ascii=False))


def rgba(c, a=255): return ((c >> 16) & 255, (c >> 8) & 255, c & 255, a)


def mix(a, b, t): return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(4))


def img(fn, size=16):
    im = Image.new('RGBA', (size, size), (0, 0, 0, 0)); p = im.load()
    for x in range(size):
        for y in range(size):
            c = fn(x, y)
            if c: p[x, y] = c
    return im


def tex(name, fn, folder='block'):
    img(fn).save(f'{A}/textures/{folder}/{name}.png')


rnd = random.Random(11)

# ------------------------------------------------------------------ toutes les machines (v1 + v2)
M = [  # id, fr, en, couleur, motif, style
    ('combustion_generator', 'Générateur à combustion', 'Combustion Generator', 0xFF8A2B, 'fire', 'chimney'),
    ('solar_panel', 'Panneau solaire', 'Solar Panel', 0x3B82F6, 'solar', 'solar'),
    ('solar_panel_advanced', 'Panneau solaire avancé', 'Advanced Solar Panel', 0xA855F7, 'solar', 'solar'),
    ('geothermal_generator', 'Générateur géothermique', 'Geothermal Generator', 0xFF5A1F, 'lava', 'vents'),
    ('fusion_controller', 'Contrôleur du réacteur à fusion', 'Fusion Reactor Controller', 0xC14DFF, 'ring', 'controller'),
    ('battery', 'Batterie', 'Battery', 0x34D399, 'bars', 'battery'),
    ('crusher', 'Broyeur', 'Crusher', 0xF59E0B, 'teeth', 'hopper'),
    ('washer', 'Laveur', 'Ore Washer', 0x38BDF8, 'water', 'tank'),
    ('foundry', 'Fonderie électrique', 'Electric Foundry', 0xFB923C, 'slot', 'tallchimney'),
    ('assembler_controller', "Contrôleur de l'assembleur", 'Assembler Controller', 0x22D3EE, 'grid', 'controller'),
    ('research_station', 'Station de recherche', 'Research Station', 0xA78BFA, 'screen', 'antenna'),
    ('quarry', 'Foreuse automatique', 'Automatic Quarry', 0xF59E0B, 'drill', 'derrick'),
    ('farm', 'Ferme automatique', 'Automatic Farm', 0x4ADE80, 'leaf', 'sprinkler'),
    ('trade_terminal', 'Terminal de commerce', 'Trade Terminal', 0xFFD34D, 'coin', 'kiosk'),
    ('magma_generator', 'Générateur à magma', 'Magma Generator', 0xE2531F, 'lava', 'chimney'),
    ('tesla_tower', 'Tour Tesla', 'Tesla Tower', 0x7DD3FC, 'bars', 'tesla'),
    ('antimatter_controller', 'Contrôleur du réacteur à antimatière', 'Antimatter Reactor Controller', 0xFF2E88, 'ring', 'controller'),
    ('teleporter', 'Téléporteur', 'Teleporter', 0x60A5FA, 'ring', 'pad'),
    ('charger', 'Station de recharge', 'Charging Station', 0x34D399, 'bars', 'charger'),
    ('storage_terminal', 'Terminal de stockage', 'Storage Terminal', 0x22D3EE, 'grid', 'terminal'),
    ('replicator', 'Réplicateur de matière', 'Matter Replicator', 0xE879F9, 'ring', 'dome'),
    ('recycler', 'Recycleur', 'Recycler', 0x84CC16, 'teeth', 'hopper'),
    ('mob_farm', 'Ferme à monstres', 'Mob Farm', 0xDC2626, 'leaf', 'dome'),
    # v3 (bloc 6)
    ('wind_turbine', 'Éolienne', 'Wind Turbine', 0xBAE6FD, 'ring', 'tesla'),
    ('hydro_turbine', 'Turbine hydraulique', 'Hydro Turbine', 0x0EA5E9, 'water', 'tank'),
    ('giant_battery', 'Batterie géante', 'Giant Battery', 0x10B981, 'bars', 'controller'),
    ('floating_solar', 'Panneau solaire flottant', 'Floating Solar Panel', 0x14B8A6, 'solar', 'solar'),
    ('plate_press', 'Presse à plaques', 'Plate Press', 0x94A3B8, 'slot', 'hopper'),
    ('sawmill', 'Scierie électrique', 'Electric Sawmill', 0xB45309, 'teeth', 'hopper'),
    ('centrifuge', 'Centrifugeuse', 'Centrifuge', 0xF472B6, 'ring', 'dome'),
    ('printer_3d', 'Imprimante 3D de déco', '3D Deco Printer', 0xFB7185, 'grid', 'dome'),
    ('sorter', 'Trieur', 'Sorter', 0x60A5FA, 'grid', 'terminal'),
    ('item_vacuum', "Aspirateur d'objets", 'Item Vacuum', 0x818CF8, 'ring', 'dome'),
    ('elevator', 'Ascenseur', 'Elevator', 0x22D3EE, 'bars', 'pad'),
    ('drone_pad', 'Drone de livraison', 'Delivery Drone', 0xFACC15, 'ring', 'pad'),
]
TIPS = {
    'magma_generator': ('Brûle netherrack, magma, blaze : 120 RF/t', 'Burns netherrack, magma, blaze: 120 RF/t'),
    'tesla_tower': ("Envoie l'énergie sans fil à tes machines (32 blocs)", 'Wireless power to your machines (32 blocks)'),
    'antimatter_controller': ('Cube 7×7×7 : 20 000 RF/t avec des cellules d\'antimatière', '7×7×7 cube: 20,000 RF/t with antimatter cells'),
    'teleporter': ('Relie deux pads avec une carte de liaison', 'Link two pads with a link card'),
    'charger': ('Recharge les outils et l\'armure électriques', 'Charges electric tools and armour'),
    'storage_terminal': ('Voit tous les coffres reliés par des tuyaux', 'Sees every chest linked with pipes'),
    'replicator': ("Copie un objet contre beaucoup d'énergie", 'Copies an item for a lot of energy'),
    'recycler': ('Rend 75 % des ingrédients d\'un objet', 'Returns 75% of an item\'s ingredients'),
    'mob_farm': ('Génère le butin d\'une âme capturée', 'Generates the loot of a captured soul'),
}

# ------------------------------------------------------------------ textures communes
def frame(x, y):
    n = rnd.randint(-4, 4)
    if x in (0, 15) or y in (0, 15): return (74 + n, 70 + n, 92 + n, 255)
    if x in (1, 14) or y in (1, 14): return (34 + n, 32 + n, 44 + n, 255)
    if (x, y) in [(3, 3), (12, 3), (3, 12), (12, 12)]: return (120, 114, 150, 255)
    return (48 + n, 46 + n, 62 + n, 255)


def pillar(x, y):
    if x in (0, 15): return (30, 28, 38, 255)
    if y % 5 == 0: return (36, 34, 46, 255)
    return (92 + (x % 3) * 6, 88 + (x % 3) * 6, 112 + (x % 3) * 6, 255)


def panel(x, y):
    n = rnd.randint(-3, 3)
    if y in (3, 4, 11, 12) and 2 <= x <= 13: return (24, 22, 32, 255) if y in (4, 12) else (66, 62, 84, 255)
    return (40 + n, 38 + n, 52 + n, 255)


def vent(x, y):
    if 2 <= x <= 13 and y % 3 == 1: return (14, 13, 18, 255)
    if 2 <= x <= 13 and y % 3 == 2: return (70, 66, 88, 255)
    return (44, 42, 56, 255)


tex('frame', frame); tex('pillar', pillar); tex('side_panel', panel); tex('vent', vent)
tex('machine_top2', lambda x, y: (20, 19, 26, 255) if 4 <= x <= 11 and 4 <= y <= 11 and (x + y) % 2 == 0 else frame(x, y))
tex('glass_tech', lambda x, y: (150, 160, 190, 255) if x in (0, 15) or y in (0, 15) else ((220, 235, 255, 70) if (x - y) % 7 == 0 else (170, 200, 230, 28)))
tex('water_tech', lambda x, y: mix((90, 170, 255, 200), (30, 80, 200, 200), y / 15))
tex('coil', lambda x, y: (220, 120, 70, 255) if y % 2 == 0 else (120, 60, 35, 255))
tex('part_metal', lambda x, y: (170, 170, 185, 255) if (x + y) % 4 else (120, 120, 135, 255))
tex('part_drill', lambda x, y: (200, 205, 215, 255) if (x + y * 2) % 6 < 3 else (110, 115, 130, 255))
tex('part_cyan', lambda x, y: mix((200, 250, 255, 255), (34, 211, 238, 255), min(1, math.hypot(x - 7.5, y - 7.5) / 9)))
tex('part_pink', lambda x, y: mix((255, 220, 240, 255), (255, 46, 136, 255), min(1, math.hypot(x - 7.5, y - 7.5) / 9)))
tex('teleporter_top', lambda x, y: (96, 165, 250, 255) if 4.5 < math.hypot(x - 7.5, y - 7.5) < 6.5 or math.hypot(x - 7.5, y - 7.5) < 1.6 else ((30, 40, 70, 255) if math.hypot(x - 7.5, y - 7.5) < 7.5 else (60, 60, 80, 255)))
tex('charger_pad', lambda x, y: (52, 211, 153, 255) if (x in (2, 13) or y in (2, 13)) and 2 <= x <= 13 and 2 <= y <= 13 else ((20, 60, 45, 255) if 2 < x < 13 and 2 < y < 13 else (50, 48, 62, 255)))
tex('terminal_screen', lambda x, y: (10, 14, 20, 255) if x in (0, 15) or y in (0, 15) else (rgba([0x22D3EE, 0xF59E0B, 0x4ADE80, 0xE879F9, 0xFB923C][(x // 3 + y // 3) % 5]) if x % 3 and y % 3 else (10, 20, 30, 255)))
for name, col in [('antimatter_casing', 0xFF2E88)]:
    tex(name, lambda x, y, c=col: (110, 40, 80, 255) if x in (0, 15) or y in (0, 15) else (rgba(c) if (x in (4, 11) and 4 <= y <= 11) or (y in (4, 11) and 4 <= x <= 11) else (30, 18, 28, 255)))
tex('antimatter_glass', lambda x, y: (255, 46, 136, 255) if x in (0, 15) or y in (0, 15) else ((255, 160, 210, 90) if (x + y) % 5 == 0 else (120, 20, 70, 45)))
tex('antimatter_core', lambda x, y: mix((255, 255, 255, 255), (60, 0, 40, 255), min(1, math.hypot(x - 7.5, y - 7.5) / 8)))

# ecrans de facade (motif dans la zone 3..13)
def screen(color, motif, on):
    c = rgba(color)
    glow = mix(c, (255, 255, 255, 255), 0.35) if on else mix(c, (0, 0, 0, 255), 0.4)
    dark = (8, 8, 12, 255)
    r = random.Random(hash(motif) % 997)

    def f(x, y):
        if not (3 <= x <= 12 and 4 <= y <= 11): return (0, 0, 0, 255)
        X, Y = x - 3, y - 4
        if motif == 'fire':
            h = (r.randint(2, 7) if on else 1)
            return mix((255, 230, 120, 255), (230, 60, 20, 255), (11 - y) / 7) if y >= 12 - h - (x % 3) else dark
        if motif == 'lava':
            return mix((255, 150, 40, 255), (150, 30, 10, 255), ((x + y) % 4) / 4) if on else (60, 22, 14, 255)
        if motif == 'ring':
            d = math.hypot(x - 7.5, y - 7.5)
            return glow if 2 < d < 3.6 else ((255, 255, 255, 255) if d < 1.2 and on else dark)
        if motif == 'bars':
            return glow if X % 3 != 2 and (on or Y > 4) else dark
        if motif == 'teeth':
            return glow if (x + y) % 3 == 0 else dark
        if motif == 'water':
            return mix((110, 190, 255, 255), (20, 60, 160, 255), Y / 8) if on or Y > 3 else dark
        if motif == 'slot':
            return glow if Y in (3, 4) and 1 <= X <= 8 else dark
        if motif == 'grid':
            return glow if (X % 3 == 0 or Y % 3 == 0) and (on or (X + Y) % 2) else dark
        if motif == 'screen':
            return glow if Y in (1, 3, 5) and X < 2 + (Y * 3 + 4) % 8 else dark
        if motif == 'drill':
            d = math.hypot(x - 7.5, y - 7.5)
            return glow if d < 3.5 and int(math.atan2(y - 7.5, x - 7.5) * 3) % 2 == 0 else dark
        if motif == 'leaf':
            return glow if abs((x - 7.5) - (y - 7.5)) < 2.2 and math.hypot(x - 7.5, y - 7.5) < 3.8 else dark
        if motif == 'coin':
            d = math.hypot(x - 7.5, y - 7.5)
            return glow if 2 < d < 3.6 else (c if d <= 2 else dark)
        if motif == 'solar':
            return (30, 60, 140, 255)
        return dark
    return f


def glow_tex(color):
    c = rgba(color)
    return lambda x, y: mix(mix(c, (255, 255, 255, 255), 0.4), c, abs(y - 7.5) / 8)


for mid, fr, en, col, motif, style in M:
    tex(mid + '_screen', screen(col, motif, False))
    tex(mid + '_screen_on', screen(col, motif, True))
    tex(mid + '_glow', glow_tex(col))

# ------------------------------------------------------------------ constructeur de modeles 3D
FACES = ['north', 'south', 'east', 'west', 'up', 'down']
EMIS = {"block_light": 15, "sky_light": 15}


def box(fr, to, texs, rot=None, emissive=False, shade=True, uv=None):
    faces = {}
    for f in FACES:
        t = texs.get(f, texs.get('all'))
        if t is None: continue
        face = {"texture": '#' + t}
        if uv and f in uv: face["uv"] = uv[f]
        faces[f] = face
    e = {"from": fr, "to": to, "faces": faces}
    if rot: e["rotation"] = rot
    if emissive:
        e["forge_data"] = EMIS
        e["shade"] = False
    elif not shade:
        e["shade"] = False
    return e


def chassis(mid, on, screen_uv=True):
    s = 'scr_on' if on else 'scr'
    E = [
        box([0, 0, 0], [16, 2, 16], {'all': 'frame'}),
        box([0, 14, 0], [16, 16, 16], {'north': 'frame', 'south': 'frame', 'east': 'frame', 'west': 'frame', 'down': 'frame', 'up': 'top'}),
        box([1, 2, 1], [15, 14, 15], {'north': 'panel', 'south': 'vent', 'east': 'panel', 'west': 'panel'}),
    ]
    for x0, z0 in [(0, 0), (14, 0), (0, 14), (14, 14)]:
        E.append(box([x0, 2, z0], [x0 + 2, 14, z0 + 2], {'all': 'pillar'}))
    # ecran de facade (renfonce) + cadre
    E.append(box([3, 4, 0.6], [13, 12, 1], {'north': s}, emissive=on, uv={'north': [3, 4, 13, 12]}))
    E.append(box([2.5, 3.5, 0.4], [13.5, 4, 1], {'all': 'pillar'}))
    E.append(box([2.5, 12, 0.4], [13.5, 12.5, 1], {'all': 'pillar'}))
    # bandes lumineuses sur les cotes et a l'avant
    E.append(box([0.6, 3, 2.5], [1, 13, 3.5], {'west': 'glow', 'north': 'glow', 'south': 'glow'}, emissive=on))
    E.append(box([15, 3, 2.5], [15.4, 13, 3.5], {'east': 'glow', 'north': 'glow', 'south': 'glow'}, emissive=on))
    E.append(box([2, 2, 0.5], [14, 2.6, 1], {'north': 'glow', 'up': 'glow'}, emissive=on))
    return E


def extras(style, on):
    E = []
    if style == 'hopper':
        for fr, to in [([3, 16, 3], [13, 19, 4]), ([3, 16, 12], [13, 19, 13]), ([3, 16, 4], [4, 19, 12]), ([12, 16, 4], [13, 19, 12])]:
            E.append(box(fr, to, {'all': 'pillar'}))
        E.append(box([4, 16, 4], [12, 16.2, 12], {'up': 'dark'}))
    elif style == 'chimney':
        E.append(box([11.5, 16, 11.5], [15, 22, 15], {'all': 'pillar', 'up': 'dark'}))
        E.append(box([11, 21, 11], [15.5, 22, 15.5], {'all': 'frame'}))
        E.append(box([3, 16, 3], [13, 16.4, 13], {'up': 'grill', 'north': 'frame', 'south': 'frame', 'east': 'frame', 'west': 'frame'}))
    elif style == 'tallchimney':
        E.append(box([10, 16, 10], [14, 26, 14], {'all': 'pillar', 'up': 'dark'}))
        E.append(box([9.5, 24, 9.5], [14.5, 25, 14.5], {'all': 'glow'}, emissive=on))
    elif style == 'tank':
        E.append(box([3, 16, 3], [13, 23, 13], {'all': 'glass'}))
        E.append(box([3.5, 16, 3.5], [12.5, 20, 12.5], {'all': 'water'}))
        E.append(box([2.5, 23, 2.5], [13.5, 24, 13.5], {'all': 'frame'}))
    elif style == 'antenna':
        E.append(box([7.5, 16, 7.5], [8.5, 19, 8.5], {'all': 'pillar'}))
        E.append(box([4, 16, 4], [12, 16.5, 12], {'up': 'glow', 'north': 'frame', 'south': 'frame', 'east': 'frame', 'west': 'frame'}, emissive=on))
    elif style == 'derrick':
        for x0, z0 in [(2, 2), (12, 2), (2, 12), (12, 12)]:
            E.append(box([x0, 16, z0], [x0 + 2, 30, z0 + 2], {'all': 'pillar'}))
        E.append(box([1, 30, 1], [15, 32, 15], {'all': 'frame'}))
        E.append(box([2, 22, 2], [14, 23, 14], {'north': 'glow', 'south': 'glow', 'east': 'glow', 'west': 'glow'}, emissive=on))
    elif style == 'sprinkler':
        E.append(box([7, 16, 7], [9, 17, 9], {'all': 'pillar'}))
        E.append(box([2, 16, 2], [14, 16.3, 14], {'up': 'grill'}))
    elif style == 'kiosk':
        E.append(box([2, 16, 9], [14, 24, 11], {'north': 'scr_on' if on else 'scr', 'south': 'frame', 'east': 'frame', 'west': 'frame', 'up': 'frame'},
                     rot={"origin": [8, 16, 10], "axis": "x", "angle": 22.5}, emissive=on, uv={'north': [3, 4, 13, 12]}))
    elif style == 'controller':
        E.append(box([4, 16, 4], [12, 17, 12], {'all': 'frame', 'up': 'glow'}, emissive=on))
    elif style == 'battery':
        for i, x0 in enumerate([3, 7, 11]):
            E.append(box([x0, 16, 5], [x0 + 2, 19, 11], {'all': 'glow'}, emissive=on))
    elif style == 'charger':
        E.append(box([2, 16, 2], [14, 16.5, 14], {'up': 'pad', 'north': 'frame', 'south': 'frame', 'east': 'frame', 'west': 'frame'}, emissive=on))
    elif style == 'terminal':
        E.append(box([2, 16, 4], [14, 26, 5], {'north': 'tscreen', 'south': 'frame', 'east': 'frame', 'west': 'frame', 'up': 'frame'},
                     rot={"origin": [8, 16, 4.5], "axis": "x", "angle": -22.5}, emissive=True))
    elif style == 'dome':
        E.append(box([3, 16, 3], [13, 25, 13], {'all': 'glass'}))
        E.append(box([2.5, 25, 2.5], [13.5, 26, 13.5], {'all': 'frame', 'down': 'glow'}, emissive=on))
    elif style == 'vents':
        E.append(box([2, 16, 2], [14, 17, 14], {'up': 'grill', 'north': 'frame', 'south': 'frame', 'east': 'frame', 'west': 'frame'}))
    return E


def textures_for(mid, style, motif):
    t = {"frame": "rebirthtech:block/frame", "pillar": "rebirthtech:block/pillar", "panel": "rebirthtech:block/side_panel",
         "vent": "rebirthtech:block/vent", "top": "rebirthtech:block/machine_top2", "scr": f"rebirthtech:block/{mid}_screen",
         "scr_on": f"rebirthtech:block/{mid}_screen_on", "glow": f"rebirthtech:block/{mid}_glow", "dark": "rebirthtech:block/vent",
         "grill": "rebirthtech:block/vent", "glass": "rebirthtech:block/glass_tech", "water": "rebirthtech:block/water_tech",
         "pad": "rebirthtech:block/charger_pad", "tscreen": "rebirthtech:block/terminal_screen", "coil": "rebirthtech:block/coil",
         "solar": f"rebirthtech:block/{mid}_top" if motif == 'solar' else "rebirthtech:block/frame",
         "tele": "rebirthtech:block/teleporter_top", "particle": "rebirthtech:block/frame"}
    return t


def special(mid, style, on):
    if style == 'solar':
        return [box([0, 0, 0], [16, 2, 16], {'all': 'frame'}),
                box([6, 2, 6], [10, 5, 10], {'all': 'pillar'}),
                box([0.5, 5, 0.5], [15.5, 6, 15.5], {'up': 'solar', 'down': 'frame', 'north': 'glow', 'south': 'glow', 'east': 'glow', 'west': 'glow'},
                    rot={"origin": [8, 5.5, 8], "axis": "x", "angle": -22.5}),
                box([1, 6.2, 1], [15, 6.4, 15], {'up': 'glow'}, rot={"origin": [8, 5.5, 8], "axis": "x", "angle": -22.5}, emissive=on)]
    if style == 'pad':
        E = [box([0, 0, 0], [16, 3, 16], {'all': 'frame', 'up': 'tele'}, emissive=False),
             box([2, 3, 2], [14, 3.3, 14], {'up': 'tele'}, emissive=True)]
        for x0, z0 in [(0, 0), (14, 0), (0, 14), (14, 14)]:
            E.append(box([x0, 3, z0], [x0 + 2, 6, z0 + 2], {'all': 'pillar', 'up': 'glow'}, emissive=on))
        return E
    if style == 'tesla':
        E = [box([1, 0, 1], [15, 3, 15], {'all': 'frame'}),
             box([3, 3, 3], [13, 6, 13], {'all': 'pillar', 'up': 'frame'}),
             box([5, 6, 5], [11, 25, 11], {'all': 'coil'}),
             box([4, 9, 4], [12, 10, 12], {'all': 'glow'}, emissive=on),
             box([4, 15, 4], [12, 16, 12], {'all': 'glow'}, emissive=on),
             box([4, 21, 4], [12, 22, 12], {'all': 'glow'}, emissive=on),
             box([3, 25, 3], [13, 26.5, 13], {'all': 'frame'})]
        return E
    return None


blocks_v2 = []
for mid, fr, en, col, motif, style in M:
    for on in (False, True):
        els = special(mid, style, on)
        if els is None: els = chassis(mid, on) + extras(style, on)
        model = {"parent": "minecraft:block/block", "render_type": "minecraft:translucent" if style in ('tank', 'dome') else "minecraft:cutout",
                 "textures": textures_for(mid, style, motif), "elements": els,
                 "display": {"gui": {"rotation": [30, 225, 0], "translation": [0, -1 if style in ('derrick', 'tesla') else 0, 0],
                                     "scale": [0.5 if style in ('derrick', 'tesla') else 0.625] * 3}}}
        W(f'{A}/models/block/{mid}{"_on" if on else ""}.json', model)
    v = {}
    for face, y in [('north', 0), ('east', 90), ('south', 180), ('west', 270)]:
        for lit in ('false', 'true'):
            mm = {"model": f"rebirthtech:block/{mid}{'_on' if lit == 'true' else ''}"}
            if y: mm["y"] = y
            v[f"facing={face},lit={lit}"] = mm
    W(f'{A}/blockstates/{mid}.json', {"variants": v})
    W(f'{A}/models/item/{mid}.json', {"parent": f"rebirthtech:block/{mid}_on"})
    blocks_v2.append(mid)

# panneaux solaires : textures du dessus
def solar_top(c1, c2):
    return lambda x, y: (c1 if (x % 5 and y % 5) else (180, 185, 200, 255)) if not ((x + y) % 9 == 0 and x % 5 and y % 5) else c2
tex('solar_panel_top', solar_top((30, 60, 160, 255), (120, 170, 255, 255)))
tex('solar_panel_advanced_top', solar_top((70, 30, 140, 255), (200, 140, 255, 255)))
tex('floating_solar_top', solar_top((15, 90, 95, 255), (110, 235, 215, 255)))

# ------------------------------------------------------------------ pieces animees (rendu dynamique)
def part(name, els, texture):
    W(f'{A}/models/block/part/{name}.json', {"parent": "minecraft:block/block", "textures": {"t": texture, "particle": texture}, "elements": els})


T = {'all': 't'}
part('gear', [box([3, 7, 3], [13, 9, 13], T), box([7, 7, 0], [9, 9, 16], T), box([0, 7, 7], [16, 9, 9], T),
              box([7, 7, 0], [9, 9, 16], T, rot={"origin": [8, 8, 8], "axis": "y", "angle": 45}),
              box([0, 7, 7], [16, 9, 9], T, rot={"origin": [8, 8, 8], "axis": "y", "angle": 45}),
              box([6.5, 9, 6.5], [9.5, 10, 9.5], T)], 'rebirthtech:block/part_metal')
part('fan', [box([6.5, 7, 6.5], [9.5, 9.5, 9.5], T),
             box([1, 7.8, 6.8], [7, 8.2, 9.2], T, rot={"origin": [8, 8, 8], "axis": "x", "angle": 22.5}),
             box([9, 7.8, 6.8], [15, 8.2, 9.2], T, rot={"origin": [8, 8, 8], "axis": "x", "angle": -22.5}),
             box([6.8, 7.8, 1], [9.2, 8.2, 7], T, rot={"origin": [8, 8, 8], "axis": "z", "angle": -22.5}),
             box([6.8, 7.8, 9], [9.2, 8.2, 15], T, rot={"origin": [8, 8, 8], "axis": "z", "angle": 22.5})], 'rebirthtech:block/part_metal')
part('drill', [box([5, 9, 5], [11, 16, 11], T), box([6, 5, 6], [10, 9, 10], T), box([7, 1, 7], [9, 5, 9], T),
               box([5, 9, 5], [11, 16, 11], T, rot={"origin": [8, 8, 8], "axis": "y", "angle": 45})], 'rebirthtech:block/part_drill')
ring = [box([0, 7.5, 0], [16, 8.5, 1], T), box([0, 7.5, 15], [16, 8.5, 16], T), box([0, 7.5, 1], [1, 8.5, 15], T), box([15, 7.5, 1], [16, 8.5, 15], T)]
ring45 = [dict(b, rotation={"origin": [8, 8, 8], "axis": "y", "angle": 45}) for b in json.loads(json.dumps(ring))]
for b in ring + ring45: b["forge_data"] = EMIS; b["shade"] = False
part('ring', ring + ring45, 'rebirthtech:block/part_cyan')
part('ring_pink', json.loads(json.dumps(ring + ring45)), 'rebirthtech:block/part_pink')
orb = [box([4, 4, 4], [12, 12, 12], T), box([5, 3, 5], [11, 13, 11], T), box([3, 5, 5], [13, 11, 11], T), box([5, 5, 3], [11, 11, 13], T)]
for b in orb: b["forge_data"] = EMIS; b["shade"] = False
part('orb_blue', orb, 'rebirthtech:block/part_cyan')
part('orb', json.loads(json.dumps(orb)), 'rebirthtech:block/part_pink')

# ------------------------------------------------------------------ nouveaux blocs simples
for n, rt in [('antimatter_casing', None), ('antimatter_glass', 'translucent'), ('antimatter_core', None)]:
    m = {"parent": "minecraft:block/cube_all", "textures": {"all": f"rebirthtech:block/{n}"}}
    if rt: m["render_type"] = f"minecraft:{rt}"
    if n == 'antimatter_core':
        m = {"parent": "minecraft:block/block", "textures": {"all": "rebirthtech:block/antimatter_core", "particle": "rebirthtech:block/antimatter_core"},
             "elements": [dict(box([0, 0, 0], [16, 16, 16], {'all': 'all'}, emissive=True))]}
    W(f'{A}/models/block/{n}.json', m)
    W(f'{A}/blockstates/{n}.json', {"variants": {"": {"model": f"rebirthtech:block/{n}"}}})
    W(f'{A}/models/item/{n}.json', {"parent": f"rebirthtech:block/{n}"})
# noyau de fusion lumineux
W(f'{A}/models/block/fusion_core.json', {"parent": "minecraft:block/block", "textures": {"all": "rebirthtech:block/fusion_core", "particle": "rebirthtech:block/fusion_core"},
                                         "elements": [box([0, 0, 0], [16, 16, 16], {'all': 'all'}, emissive=True)]})

# ------------------------------------------------------------------ objets v2
def item(name, fn): img(fn).save(f'{A}/textures/item/{name}.png')


def module(c):
    col = rgba(c)
    def f(x, y):
        if 2 <= x <= 13 and 3 <= y <= 12:
            if x in (2, 13) or y in (3, 12): return (60, 58, 72, 255)
            if 5 <= x <= 10 and 5 <= y <= 10: return mix(col, (255, 255, 255, 255), 0.3) if (x + y) % 2 else col
            return (30, 28, 38, 255)
        if y in (13, 14) and x in (4, 6, 9, 11): return (220, 190, 90, 255)
    return f


item('speed_module', module(0x38BDF8)); item('efficiency_module', module(0x4ADE80)); item('yield_module', module(0xFACC15))
item('antimatter_cell', lambda x, y: ((255, 46, 136, 255) if 6 <= x <= 9 and 4 <= y <= 11 else (40, 30, 45, 255)) if 5 <= x <= 10 and 2 <= y <= 13 else None)
item('link_card', lambda x, y: ((96, 165, 250, 255) if (x + y) % 5 == 0 else (230, 230, 240, 255)) if 2 <= x <= 13 and 4 <= y <= 11 else None)
item('soul_trap', lambda x, y: ((80, 230, 230, 255) if math.hypot(x - 7.5, y - 7.5) < 2.5 else (90, 80, 70, 255)) if math.hypot(x - 7.5, y - 7.5) < 6 and (math.hypot(x - 7.5, y - 7.5) < 2.5 or (x + y) % 2) else None)
item('soul_crystal', lambda x, y: mix((200, 255, 255, 255), (30, 160, 200, 255), abs(x - 7.5) / 5) if abs(x - 7.5) + abs(y - 7.5) * 0.6 < 5.5 else None)
item('electric_drill', lambda x, y: ((200, 205, 215, 255) if x > y + 2 else ((52, 211, 153, 255) if x == y + 1 else (60, 58, 72, 255))) if 1 <= x <= 14 and 1 <= y <= 14 and abs(x - (15 - y)) < 4 else None)
item('chainsaw', lambda x, y: ((230, 120, 40, 255) if y < 8 else ((180, 180, 190, 255) if x > 6 else (60, 58, 72, 255))) if 1 <= x <= 14 and 3 <= y <= 12 else None)
item('jetpack', lambda x, y: ((96, 165, 250, 255) if y < 9 and x in (3, 4, 5, 10, 11, 12) else ((255, 160, 40, 255) if y >= 11 and x in (4, 11) else (60, 58, 72, 255))) if 2 <= x <= 13 and 2 <= y <= 13 and x not in (6, 9) else None)
item('exo_helmet', lambda x, y: ((34, 211, 238, 255) if y == 7 and 3 <= x <= 12 else (70, 68, 88, 255)) if 2 <= x <= 13 and 3 <= y <= 11 and not (y > 8 and 5 <= x <= 10) else None)
item('exo_legs', lambda x, y: ((34, 211, 238, 255) if x in (4, 11) else (70, 68, 88, 255)) if 2 <= y <= 14 and (3 <= x <= 6 or 9 <= x <= 12 or y < 5) and 3 <= x <= 12 else None)
item('exo_boots', lambda x, y: ((34, 211, 238, 255) if y == 9 else (70, 68, 88, 255)) if 6 <= y <= 13 and (2 <= x <= 6 or 9 <= x <= 13) else None)

# armure (64x32)
def armor(layer):
    im = Image.new('RGBA', (64, 32), (0, 0, 0, 0)); p = im.load()
    for x in range(64):
        for y in range(32):
            base = (62, 60, 80, 255) if (x // 2 + y // 2) % 2 else (52, 50, 68, 255)
            if y % 8 == 3: base = (34, 211, 238, 255)
            p[x, y] = base
    if layer == 1:  # reacteurs du jetpack dans le dos
        for x in range(32, 40):
            for y in range(20, 32): p[x, y] = (96, 165, 250, 255) if x % 4 < 2 else (255, 140, 40, 255)
    im.save(f'{A}/textures/models/armor/exo_layer_{layer}.png')


armor(1); armor(2)

# ------------------------------------------------------------------ sons (synthetiques)
def snd(name, filt, dur):
    out = f'{A}/sounds/{name}.ogg'
    subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 'lavfi', '-i', filt, '-t', str(dur), '-ac', '1', '-c:a', 'libvorbis', '-q:a', '3', out], check=True)


snd('hum', "aevalsrc='0.25*sin(2*PI*55*t)+0.15*sin(2*PI*110*t)*(0.6+0.4*sin(2*PI*3*t))':s=44100", 1.6)
snd('grind', "anoisesrc=color=brown:amplitude=0.5,highpass=f=300,lowpass=f=2500,volume='0.6+0.4*sin(2*PI*7*t)':eval=frame", 1.0)
snd('zap', "anoisesrc=color=white:amplitude=0.8,highpass=f=2000,afade=t=out:st=0.02:d=0.2", 0.25)
snd('teleport', "aevalsrc='0.4*sin(2*PI*(200+900*t*t)*t)*exp(-1.2*t)':s=44100", 1.4)
snd('jet', "anoisesrc=color=pink:amplitude=0.6,lowpass=f=900,afade=t=in:d=0.05,afade=t=out:st=0.3:d=0.2", 0.5)
W(f'{A}/sounds.json', {n: {"sounds": [f"rebirthtech:{n}"], "subtitle": f"subtitles.rebirthtech.{n}"} for n in ['hum', 'grind', 'zap', 'teleport', 'jet']})

# ------------------------------------------------------------------ loot, tags, recettes
new_blocks = ['magma_generator', 'tesla_tower', 'antimatter_controller', 'teleporter', 'charger', 'storage_terminal', 'replicator', 'recycler', 'mob_farm',
              'antimatter_casing', 'antimatter_glass', 'antimatter_core']
for b in new_blocks:
    W(f'{D}/loot_tables/blocks/{b}.json', {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"rebirthtech:{b}"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
tagf = R + '/data/minecraft/tags/blocks/mineable/pickaxe.json'
tg = json.load(open(tagf)); tg["values"] = sorted(set(tg["values"] + [f"rebirthtech:{b}" for b in new_blocks])); W(tagf, tg)


def shaped(name, pattern, key, res, count=1):
    W(f'{D}/recipes/{name}.json', {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": pattern,
                                   "key": {k: {"item": v} for k, v in key.items()}, "result": {"item": res, "count": count}})


T_, M_ = 'rebirthtech:', 'minecraft:'
shaped('magma_generator', ["NBN", "CMC", "NLN"], {'N': M_ + 'nether_bricks', 'B': M_ + 'blaze_rod', 'C': T_ + 'advanced_circuit', 'M': T_ + 'machine_frame', 'L': M_ + 'magma_block'}, T_ + 'magma_generator')
shaped('recycler', ["IPI", "OMO", "ICI"], {'I': M_ + 'iron_ingot', 'P': M_ + 'piston', 'O': T_ + 'motor', 'M': T_ + 'machine_frame', 'C': T_ + 'circuit'}, T_ + 'recycler')
shaped('storage_terminal', ["GGG", "CMC", "IEI"], {'G': M_ + 'glass_pane', 'C': T_ + 'advanced_circuit', 'M': T_ + 'machine_frame', 'I': M_ + 'iron_ingot', 'E': M_ + 'ender_chest'}, T_ + 'storage_terminal')
shaped('mob_farm', ["GSG", "CMC", "ODO"], {'G': M_ + 'glass', 'S': M_ + 'soul_sand', 'C': T_ + 'advanced_circuit', 'M': T_ + 'machine_frame', 'O': M_ + 'obsidian', 'D': M_ + 'diamond_sword'}, T_ + 'mob_farm')
shaped('charger', ["ICI", "RMR", "IBI"], {'I': M_ + 'iron_ingot', 'C': T_ + 'advanced_circuit', 'R': M_ + 'redstone_block', 'M': T_ + 'machine_frame', 'B': T_ + 'battery'}, T_ + 'charger')
shaped('antimatter_casing', ["NKN", "KCK", "NKN"], {'N': M_ + 'netherite_scrap', 'K': T_ + 'fusion_casing', 'C': T_ + 'elite_circuit'}, T_ + 'antimatter_casing', 8)
shaped('antimatter_glass', ["GKG", "KCK", "GKG"], {'G': T_ + 'fusion_glass', 'K': M_ + 'crying_obsidian', 'C': T_ + 'elite_circuit'}, T_ + 'antimatter_glass', 8)
shaped('antimatter_controller', ["EKE", "KFK", "ENE"], {'E': T_ + 'elite_circuit', 'K': T_ + 'antimatter_casing', 'F': T_ + 'fusion_controller', 'N': M_ + 'nether_star'}, T_ + 'antimatter_controller')
shaped('link_card', ["PEP"], {'P': M_ + 'paper', 'E': M_ + 'ender_pearl'}, T_ + 'link_card')
shaped('soul_trap', [" G ", "GDG", " G "], {'G': M_ + 'gold_ingot', 'D': M_ + 'diamond'}, T_ + 'soul_trap', 2)

# ------------------------------------------------------------------ langues
fr = json.load(open(f'{A}/lang/fr_fr.json')); en = json.load(open(f'{A}/lang/en_us.json'))
for mid, f, e, col, motif, style in M:
    fr[f'block.rebirthtech.{mid}'] = f; en[f'block.rebirthtech.{mid}'] = e
    if mid in TIPS: fr[f'tooltip.rebirthtech.{mid}'] = TIPS[mid][0]; en[f'tooltip.rebirthtech.{mid}'] = TIPS[mid][1]
for k, f, e in [('antimatter_casing', 'Boîtier d\'antimatière', 'Antimatter Casing'), ('antimatter_glass', 'Verre d\'antimatière', 'Antimatter Glass'),
                ('antimatter_core', 'Noyau d\'antimatière', 'Antimatter Core')]:
    fr[f'block.rebirthtech.{k}'] = f; en[f'block.rebirthtech.{k}'] = e
for k, f, e in [('speed_module', 'Module de vitesse', 'Speed Module'), ('efficiency_module', "Module d'efficacité", 'Efficiency Module'),
                ('yield_module', 'Module de rendement', 'Yield Module'), ('antimatter_cell', "Cellule d'antimatière", 'Antimatter Cell'),
                ('link_card', 'Carte de liaison', 'Link Card'), ('soul_trap', 'Piège à âme', 'Soul Trap'), ('soul_crystal', 'Âme capturée', 'Captured Soul'),
                ('electric_drill', 'Foreuse électrique', 'Electric Drill'), ('chainsaw', 'Tronçonneuse', 'Chainsaw'), ('jetpack', 'Jetpack', 'Jetpack'),
                ('exo_helmet', "Casque d'exosquelette", 'Exo Helmet'), ('exo_legs', "Jambières d'exosquelette", 'Exo Leggings'), ('exo_boots', "Bottes d'exosquelette", 'Exo Boots')]:
    fr[f'item.rebirthtech.{k}'] = f; en[f'item.rebirthtech.{k}'] = e
fr['item.rebirthtech.soul_of'] = 'Âme : %s'; en['item.rebirthtech.soul_of'] = 'Soul: %s'
for n, f, e in [('hum', 'Machine qui ronronne', 'Machine hums'), ('grind', 'Machine qui broie', 'Machine grinds'), ('zap', 'Arc électrique', 'Electric arc'),
                ('teleport', 'Téléportation', 'Teleport'), ('jet', 'Jetpack', 'Jetpack')]:
    fr[f'subtitles.rebirthtech.{n}'] = f; en[f'subtitles.rebirthtech.{n}'] = e
W(f'{A}/lang/fr_fr.json', fr); W(f'{A}/lang/en_us.json', en)
print('v2 ok :', len(M), 'machines')

# ------------------------------------------------------------------ modeles des objets v2
for n in ['speed_module', 'efficiency_module', 'yield_module', 'antimatter_cell', 'link_card', 'soul_trap', 'soul_crystal', 'jetpack', 'exo_helmet', 'exo_legs', 'exo_boots']:
    W(f'{A}/models/item/{n}.json', {"parent": "minecraft:item/generated", "textures": {"layer0": f"rebirthtech:item/{n}"}})
for n in ['electric_drill', 'chainsaw']:
    W(f'{A}/models/item/{n}.json', {"parent": "minecraft:item/handheld", "textures": {"layer0": f"rebirthtech:item/{n}"}})
print('modeles objets ok')
