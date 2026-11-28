"""REBIRTH+ v4 : reseau (telephone 5G, antenne, repeteur Wi-Fi) et autres assets v4.
A lancer APRES gen_plus.py. Copie aussi dans tools/out (Blockbench)."""
import json, os
from PIL import Image
exec(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'gen_plus_lib.py')).read())

# ------------------------------------------------------------------ telephone 5G (recolorie le 4G en violet + "5")
src = Image.open(A + '/textures/item/phone.png').convert('RGBA')
c = C(); c.im = src.copy(); c.p = c.im.load()
for y in range(16):
    for x in range(16):
        r, g, b, a = c.p[x, y]
        if a and b > 150 and r < 170:  # ecran violet -> rose/magenta pour le 5G
            c.p[x, y] = (min(255, b), g // 2, min(255, r + 60), a)
for (x, y) in [(10, 2), (11, 2), (10, 3), (10, 4), (11, 4), (11, 5), (10, 6), (11, 6)]: c.px(x, y, hexc(0xF0ABFC))
c.save('item/phone_5g')
item_model('phone_5g')
lang('item.rebirthplus.phone', 'Téléphone 4G')

# coques teintables : calque 1 (gris clair) colorie par la couleur de la coque achetee
SHELL = {(40, 34, 52): 205, (60, 52, 76): 235, (70, 62, 86): 250}
def shell_layer(src_name, out_name):
    im = Image.open(A + f'/textures/item/{src_name}.png').convert('RGBA'); p = im.load()
    sh = C()
    for y in range(16):
        for x in range(16):
            v = SHELL.get(p[x, y][:3])
            if v and p[x, y][3]: sh.px(x, y, (v, v, v, 255))
    sh.save(f'item/{out_name}')
shell_layer('phone', 'phone_shell')
for base in (A, OUT):
    for n in ('phone', 'phone_5g'):
        pth = f'{base}/models/item/{n}.json'
        json.dump({"parent": "item/generated", "textures": {"layer0": f"rebirthplus:item/{n}", "layer1": "rebirthplus:item/phone_shell"}}, open(pth, 'w'), indent=2)
lang('item.rebirthplus.phone_5g', 'Téléphone 5G')

# ------------------------------------------------------------------ antenne (pylone rouge et blanc)
steel = C()
for y in range(16):
    for x in range(16):
        band = (y // 4) % 2
        base = hexc(0xE5E7EB) if band == 0 else hexc(0xDC2626)
        edge = x in (0, 15) or y in (0, 15)
        diag = (x == y) or (x == 15 - y)
        if edge or diag: steel.px(x, y, mix(base, hexc(0x111827), 0.25 if edge else 0.1))
steel.save('block/antenna_steel')
conc = C()
for y in range(16):
    for x in range(16):
        n = ((x * 7 + y * 13) % 5) * 4
        conc.px(x, y, (150 + n, 150 + n, 155 + n, 255))
conc.rect(0, 0, 15, 0, hexc(0x6B7280)); conc.rect(0, 15, 15, 15, hexc(0x6B7280))
conc.save('block/antenna_base')
light = C()
light.rect(0, 0, 15, 15, hexc(0xFF2D2D))
light.rect(4, 4, 11, 11, hexc(0xFFB4B4))
light.save('block/antenna_light')
dish = C()
for y in range(16):
    for x in range(16):
        d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
        if d < 8: dish.px(x, y, mix(hexc(0xF3F4F6), hexc(0x9CA3AF), d / 8))
dish.save('block/antenna_dish')

S, B, L, D = "#s", "#b", "#l", "#d"
tex = {"s": "rebirthplus:block/antenna_steel", "b": "rebirthplus:block/antenna_base", "l": "rebirthplus:block/antenna_light", "d": "rebirthplus:block/antenna_dish", "particle": "rebirthplus:block/antenna_base"}
# bloc pose : socle en beton + debut du pylone
block_model('antenna', [cube([1, 0, 1], [15, 4, 15], B), cube([3, 4, 3], [5, 16, 5], S), cube([11, 4, 3], [13, 16, 5], S),
                        cube([3, 4, 11], [5, 16, 13], S), cube([11, 4, 11], [13, 16, 13], S), cube([5, 9, 3.5], [11, 10, 4.5], S), cube([5, 9, 11.5], [11, 10, 12.5], S)], tex)
blockstate_simple('antenna')
block_item('antenna')
# troncon (dessine par le BER, de plus en plus fin)
block_model('antenna_mast', [cube([3, 0, 3], [5, 16, 5], S), cube([11, 0, 3], [13, 16, 5], S), cube([3, 0, 11], [5, 16, 13], S), cube([11, 0, 11], [13, 16, 13], S),
                             cube([5, 7, 3.5], [11, 8, 4.5], S), cube([5, 7, 11.5], [11, 8, 12.5], S), cube([3.5, 7, 5], [4.5, 8, 11], S), cube([11.5, 7, 5], [12.5, 8, 11], S)], tex)
# sommet : antennes paraboliques + mat
block_model('antenna_top', [cube([7, 0, 7], [9, 14, 9], S), cube([2, 4, 6], [3, 10, 10], D, ("west", "east")), cube([13, 4, 6], [14, 10, 10], D, ("west", "east")),
                            cube([6, 6, 2], [10, 10, 3], D, ("north", "south")), cube([3, 6.5, 7.5], [7, 7.5, 8.5], S), cube([9, 6.5, 7.5], [13, 7.5, 8.5], S)], tex)
block_model('antenna_lamp', [cube([6.5, 14, 6.5], [9.5, 17, 9.5], L)], tex)
lang('block.rebirthplus.antenna', 'Antenne relais')
lang('item.rebirthplus.antenna', 'Antenne relais')

# ------------------------------------------------------------------ repeteur Wi-Fi
case = C()
case.rect(0, 0, 15, 15, hexc(0xF8FAFC))
case.rect(0, 0, 15, 1, hexc(0xCBD5E1)); case.rect(0, 14, 15, 15, hexc(0x94A3B8))
for x in (4, 7, 10): case.px(x, 8, hexc(0x22D3EE))
case.save('block/wifi_case')
ant = C(); ant.rect(0, 0, 15, 15, hexc(0x1F2937)); ant.rect(6, 0, 9, 15, hexc(0x374151)); ant.save('block/wifi_antenna')
led = C(); led.rect(0, 0, 15, 15, hexc(0x22D3EE)); led.rect(5, 5, 10, 10, hexc(0xCFFAFE)); led.save('block/wifi_led')
wt = {"c": "rebirthplus:block/wifi_case", "a": "rebirthplus:block/wifi_antenna", "l": "rebirthplus:block/wifi_led", "particle": "rebirthplus:block/wifi_case"}
block_model('wifi_repeater', [cube([4, 0, 4], [12, 3, 12], "#c"), cube([5, 0.5, 3.8], [11, 1.5, 4], "#l", ("north",)),
                              cube([5, 3, 9], [6, 12, 10], "#a"), cube([10, 3, 9], [11, 12, 10], "#a"), cube([7.5, 3, 6], [8.5, 4, 7], "#l")], wt)
blockstate_simple('wifi_repeater')
block_item('wifi_repeater')
lang('block.rebirthplus.wifi_repeater', 'Répéteur Wi-Fi')
lang('item.rebirthplus.wifi_repeater', 'Répéteur Wi-Fi')

write_lang()
print('gen_plus_v4 OK :', len(LANG), 'traductions')

# ------------------------------------------------------------------ 20 plantes rares : textures, modeles, generation dans le monde
import random as _r
PLANTS = json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'plants.json'), encoding='utf-8'))
D = R + '/data/rebirthplus'
def wjson(rel, obj):
    p = f'{D}/{rel}.json'; os.makedirs(os.path.dirname(p), exist_ok=True); json.dump(obj, open(p, 'w'), indent=2)
for k, (pid, name, tag, col, glow) in enumerate(PLANTS):
    rnd = _r.Random(k * 7919)
    c = C()
    stem = hexc(0x3F8F3A); dark = hexc(0x2D6A2A); pc = hexc(col); pd = mix(pc, hexc(0x000000), 0.35); pl = mix(pc, hexc(0xFFFFFF), 0.4)
    kind = k % 5
    # tige + feuilles
    for y in range(7, 16): c.px(7 + (1 if y < 10 and kind == 3 else 0), y, stem)
    for (x, y) in [(5, 12), (6, 11), (9, 13), (10, 12), (6, 14), (9, 10)]:
        if rnd.random() < 0.8: c.px(x, y, dark if y > 12 else stem)
    cx, cy = 7, 5
    if kind == 0:   # marguerite / etoile
        for dx, dy in [(-2, 0), (2, 0), (0, -2), (0, 2), (-1, -1), (1, 1), (-1, 1), (1, -1), (-3, 0), (3, 0), (0, -3)]: c.px(cx + dx, cy + dy, pc if abs(dx) + abs(dy) < 3 else pd)
        c.px(cx, cy, hexc(0xFACC15))
    elif kind == 1:  # tulipe / clochette
        c.rect(cx - 2, cy - 1, cx + 2, cy + 3, pc); c.rect(cx - 1, cy - 3, cx + 1, cy - 2, pl); c.px(cx - 2, cy - 2, pc); c.px(cx + 2, cy - 2, pc); c.rect(cx - 2, cy + 3, cx + 2, cy + 3, pd)
    elif kind == 2:  # grappe (lavande, glycine)
        for y in range(1, 9): c.px(cx + (y % 2), y, pc if y % 3 else pl); c.px(cx - 1 + (y % 2), y + 1, pd)
    elif kind == 3:  # champignon / lys
        c.rect(cx - 3, cy, cx + 3, cy + 2, pc); c.rect(cx - 2, cy - 1, cx + 2, cy - 1, pl); c.px(cx - 1, cy + 1, pl); c.px(cx + 2, cy, pl)
    else:            # rose / pivoine
        for dx in range(-2, 3):
            for dy in range(-2, 3):
                if dx * dx + dy * dy <= 5: c.px(cx + dx, cy + dy, pc if (dx + dy) % 2 else pd)
        c.px(cx, cy, pl); c.px(cx - 1, cy - 1, pl)
    if glow:
        for (x, y) in [(3, 3), (12, 4), (4, 8), (11, 1)]: c.px(x, y, mix(pl, hexc(0xFFFFFF), 0.5))
    c.save(f'block/rare_{pid}')
    bid = f'rare_{pid}'
    for base in (A, OUT):
        json.dump({"parent": "minecraft:block/cross", "render_type": "minecraft:cutout", "textures": {"cross": f"rebirthplus:block/{bid}"}}, open(f'{base}/models/block/{bid}.json' if os.path.isdir(f'{base}/models/block') else os.makedirs(f'{base}/models/block', exist_ok=True) or f'{base}/models/block/{bid}.json', 'w'), indent=2)
        os.makedirs(f'{base}/models/item', exist_ok=True)
        json.dump({"parent": "item/generated", "textures": {"layer0": f"rebirthplus:block/{bid}"}}, open(f'{base}/models/item/{bid}.json', 'w'), indent=2)
    blockstate_simple(bid)
    lang(f'block.rebirthplus.{bid}', name + ' (rare)')
    # generation : rares parches dans les biomes du bon type
    wjson(f'worldgen/configured_feature/{bid}', {"type": "minecraft:random_patch", "config": {"tries": 6, "xz_spread": 5, "y_spread": 2, "feature": {"feature": {"type": "minecraft:simple_block", "config": {"to_place": {"type": "minecraft:simple_state_provider", "state": {"Name": f"rebirthplus:{bid}"}}}}, "placement": [{"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:all_of", "predicates": [{"type": "minecraft:matching_blocks", "blocks": "minecraft:air"}, {"type": "minecraft:would_survive", "state": {"Name": f"rebirthplus:{bid}"}}]}}]}}})
    nether = tag == '#minecraft:is_nether'
    placement = [{"type": "minecraft:rarity_filter", "chance": 90 if not glow else 120}, {"type": "minecraft:in_square"}]
    placement += ([{"type": "minecraft:count_on_every_layer", "count": 1}] if nether else [{"type": "minecraft:heightmap", "heightmap": "MOTION_BLOCKING"}])
    placement += [{"type": "minecraft:biome"}]
    wjson(f'worldgen/placed_feature/{bid}', {"feature": f"rebirthplus:{bid}", "placement": placement})
    wjson(f'forge/biome_modifier/{bid}', {"type": "forge:add_features", "biomes": tag, "features": f"rebirthplus:{bid}", "step": "vegetal_decoration"})
# plante du nether : doit pouvoir pousser sur le netherrack / le basalte
write_lang()
print('plantes rares OK :', len(PLANTS))

# ------------------------------------------------------------------ objets v4 : arrosoir, engrais, brosse, friandise, carte au tresor
def draw_item(name, fn, fr):
    c = C(); fn(c); c.save(f'item/{name}'); item_model(name); lang(f'item.rebirthplus.{name}', fr)
def can(c):
    g1, g2 = hexc(0x4ADE80), hexc(0x15803D)
    c.rect(4, 7, 10, 13, g1); c.rect(4, 13, 10, 13, g2); c.rect(10, 8, 10, 12, g2)
    for i in range(5): c.px(11 + i, 8 - i, g2)
    c.px(15, 3, hexc(0x60A5FA)); c.px(14, 2, hexc(0x93C5FD))
    c.rect(5, 4, 9, 4, g2); c.px(5, 5, g2); c.px(9, 5, g2); c.px(5, 6, g2); c.px(9, 6, g2)
    c.px(5, 8, hexc(0xBBF7D0))
def fert(c):
    b, d = hexc(0xA16207), hexc(0x713F12)
    c.rect(4, 4, 11, 14, b); c.rect(4, 14, 11, 14, d); c.rect(5, 3, 10, 3, d)
    c.rect(6, 7, 9, 10, hexc(0x84CC16)); c.px(7, 6, hexc(0x4D7C0F)); c.px(8, 11, hexc(0x4D7C0F))
def brush(c):
    w, d = hexc(0xD97706), hexc(0x92400E)
    for i in range(7): c.px(3 + i, 12 - i, w); c.px(3 + i, 13 - i, d)
    c.rect(9, 3, 13, 7, hexc(0xF5F5F4)); c.rect(9, 7, 13, 7, hexc(0xD6D3D1))
    for x in range(9, 14, 2): c.px(x, 2, hexc(0xE7E5E4))
def treat(c):
    p = hexc(0xF472B6)
    c.rect(5, 6, 10, 10, hexc(0xFDE68A)); c.rect(3, 7, 4, 9, p); c.rect(11, 7, 12, 9, p); c.px(2, 6, p); c.px(2, 10, p); c.px(13, 6, p); c.px(13, 10, p)
    c.px(7, 8, hexc(0xB45309)); c.px(8, 7, hexc(0xB45309))
def tmap(c):
    paper, edge = hexc(0xF5E6C4), hexc(0xB08A5A)
    c.rect(2, 3, 13, 12, paper); c.rect(2, 3, 13, 3, edge); c.rect(2, 12, 13, 12, edge)
    for (x, y) in [(4, 6), (5, 7), (6, 6), (7, 7), (8, 8), (9, 9)]: c.px(x, y, hexc(0x8B5E34))
    c.px(10, 9, hexc(0xDC2626)); c.px(11, 10, hexc(0xDC2626)); c.px(11, 9, hexc(0xDC2626)); c.px(10, 10, hexc(0xDC2626))
    c.px(4, 10, hexc(0x60A5FA)); c.px(5, 10, hexc(0x60A5FA))
draw_item('watering_can', can, 'Arrosoir')
draw_item('fertilizer', fert, 'Engrais')
draw_item('pet_brush', brush, 'Brosse pour animaux')
draw_item('pet_treat', treat, 'Friandise pour animaux')
draw_item('treasure_map', tmap, 'Carte au trésor')
write_lang()
print('objets v4 OK')

# ------------------------------------------------------------------ enceinte
wood = C()
for y in range(16):
    for x in range(16):
        wood.px(x, y, mix(hexc(0x2A1F1A), hexc(0x3A2B22), ((x * 3 + y * 7) % 5) / 5))
wood.rect(0, 0, 15, 0, hexc(0x1A120E)); wood.rect(0, 15, 15, 15, hexc(0x1A120E))
wood.save('block/speaker_wood')
cone = C()
for y in range(16):
    for x in range(16):
        d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
        if d < 7.5: cone.px(x, y, hexc(0x111111) if d > 6.3 else mix(hexc(0x2B2B2B), hexc(0x050505), d / 7))
        else: cone.px(x, y, hexc(0x241A15))
cone.px(7, 7, hexc(0xFF375F)); cone.px(8, 8, hexc(0xFF375F)); cone.px(7, 8, hexc(0xFF375F)); cone.px(8, 7, hexc(0xFF375F))
cone.save('block/speaker_cone')
led = C(); led.rect(0, 0, 15, 15, hexc(0xFF375F)); led.rect(4, 4, 11, 11, hexc(0xFFB3C4)); led.save('block/speaker_led')
st = {"w": "rebirthplus:block/speaker_wood", "c": "rebirthplus:block/speaker_cone", "l": "rebirthplus:block/speaker_led", "particle": "rebirthplus:block/speaker_wood"}
els = [cube([3, 0, 4], [13, 15, 12], "#w"),
       {"from": [4, 1, 3.9], "to": [12, 9, 4], "faces": {"north": {"texture": "#c"}}},
       {"from": [5.5, 10, 3.9], "to": [10.5, 14, 4], "faces": {"north": {"texture": "#c"}}},
       cube([3, 15, 4], [13, 15.5, 12], "#l", ("up",))]
block_model('speaker', els, st)
blockstate_facing('speaker')
block_item('speaker')
lang('block.rebirthplus.speaker', 'Enceinte')
lang('item.rebirthplus.speaker', 'Enceinte')
write_lang()
print('enceinte OK')
