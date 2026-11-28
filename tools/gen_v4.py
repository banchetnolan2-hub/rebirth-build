"""REBIRTH TECH v3 (bloc 1) : console de jeux, TV, cartouches, icone du Store de jeux, sons retro.
A lancer APRES gen_assets.py, gen_v2.py et gen_v3.py. Copie aussi tout dans tools/out_v4 (pour Blockbench)."""
import json, os, math, shutil, subprocess, sys
sys.path.insert(0, os.path.dirname(__file__))
from pixel import *

for p in ['textures/gui/os', 'textures/item', 'textures/block', 'models/block', 'models/item', 'blockstates', 'sounds']:
    os.makedirs(f'{A}/{p}', exist_ok=True)

CYAN, PINK, LIME, AMBER, VIOLET = hexc(0x22D3EE), hexc(0xFF2E88), hexc(0x84F06A), hexc(0xFFB020), hexc(0xA78BFA)
WHITE = (255, 255, 255, 255)
INK = hexc(0x090B11)

# ================================================================== CONSOLE
# dessus : plaque noire mate, fente de cartouche, anneau lumineux, logo losange
c = Canvas()
c.vgrad(0, 0, 31, 31, hexc(0x1C2130), hexc(0x10131C))
c.rect(0, 0, 31, 0, hexc(0x3A4258)); c.rect(0, 31, 31, 31, hexc(0x07080C)); c.rect(0, 0, 0, 31, hexc(0x2C3346)); c.rect(31, 0, 31, 31, hexc(0x0B0D14))
c.rect(9, 6, 22, 9, hexc(0x05060A)); c.rect(9, 6, 22, 6, hexc(0x2C3346))   # fente de cartouche
c.rect(10, 7, 21, 7, hexc(0x22D3EE, 120))
c.circle(15.5, 19.5, 7, hexc(0x22D3EE, 70), fill=False)
c.circle(15.5, 19.5, 6, CYAN, fill=False)
c.circle(15.5, 19.5, 5, hexc(0x0B0E15))
for (dx, dy) in [(0, -2), (-1, -1), (0, -1), (1, -1), (-2, 0), (-1, 0), (0, 0), (1, 0), (2, 0), (-1, 1), (0, 1), (1, 1), (0, 2)]:
    c.px(15 + dx, 19 + dy, PINK if (dx, dy) == (0, 0) else hexc(0xE8ECF6))
for i in range(5): c.rect(4 + i * 5, 27, 6 + i * 5, 27, hexc(0x2A3142))  # aerations
c.noise(1, 1, 30, 30, 2, 9)
c.save('block/console_top')

# cotes et face avant : boitier avec ligne lumineuse, ports, voyant
c = Canvas()
c.vgrad(0, 0, 31, 31, hexc(0x232838), hexc(0x12151F))
c.rect(0, 0, 31, 1, hexc(0x3A4258)); c.rect(0, 30, 31, 31, hexc(0x07080C))
c.rect(2, 13, 29, 14, hexc(0x0B0E15))
c.rect(4, 20, 7, 22, hexc(0x05060A)); c.rect(9, 20, 12, 22, hexc(0x05060A))     # ports manettes
c.rect(5, 21, 6, 21, hexc(0x3A4258)); c.rect(10, 21, 11, 21, hexc(0x3A4258))
c.rect(25, 20, 27, 21, LIME)                                                    # voyant
c.noise(0, 2, 31, 29, 2, 10)
c.save('block/console_side')

# bande lumineuse (emissive)
c = Canvas()
for y in range(32):
    for x in range(32):
        t = x / 31
        col = mix(CYAN, PINK, t)
        k = 1 - abs(y - 15.5) / 16
        c.px(x, y, mix(col, WHITE, 0.35 * k))
c.save('block/console_glow')

# ================================================================== TV
# face avant hors ecran (bord) : noir brillant avec reflet
c = Canvas()
c.vgrad(0, 0, 31, 31, hexc(0x15192A), hexc(0x07080D))
c.rect(0, 0, 31, 0, hexc(0x343C52)); c.rect(0, 31, 31, 31, hexc(0x05060A))
c.rect(0, 0, 0, 31, hexc(0x262C3D)); c.rect(31, 0, 31, 31, hexc(0x05060A))
for k in range(6): c.line(4 + k, 31, 20 + k, 0, (255, 255, 255, 6))
c.save('block/tv_front')
# dos : plastique avec grilles
c = Canvas()
c.vgrad(0, 0, 31, 31, hexc(0x262B3A), hexc(0x181C27))
for y in range(4, 28, 3):
    c.rect(5, y, 26, y, hexc(0x0E1119)); c.rect(5, y + 1, 26, y + 1, hexc(0x323A50))
for (vx, vy) in [(2, 2), (29, 2), (2, 29), (29, 29)]: c.px(vx, vy, hexc(0x8A93AB))
c.noise(0, 0, 31, 31, 2, 11)
c.save('block/tv_back')

# ================================================================== CARTOUCHE (objet, 2 calques : boitier + etiquette coloree)
c = Canvas()
c.rrect(7, 3, 24, 28, hexc(0x3A4258), 2)
c.rrect(8, 4, 23, 27, hexc(0x262C3D), 2)
c.rect(8, 4, 23, 4, hexc(0x4A5470))
for i in range(5): c.rect(10 + i * 3, 24, 11 + i * 3, 27, hexc(0xD4A72C))           # contacts dores
c.rect(10, 6, 21, 7, hexc(0x1A1F2C))                                                 # rainures
c.outline_alpha(INK)
c.save('item/cartridge')
c = Canvas()
c.rect(10, 9, 21, 21, (235, 235, 235, 255))
c.rect(10, 9, 21, 9, WHITE); c.rect(10, 21, 21, 21, (190, 190, 190, 255))
c.rect(12, 12, 19, 13, (255, 255, 255, 255)); c.rect(12, 15, 17, 15, (210, 210, 210, 255)); c.rect(12, 17, 18, 17, (210, 210, 210, 255))
c.save('item/cartridge_label')

# ================================================================== ICONE DU STORE DE JEUX
c = Canvas()
c.rrect(0, 0, 31, 31, INK, 7)
for y in range(1, 31):
    col = mix(hexc(0xFF2E88), hexc(0x831843), (y - 1) / 29)
    for x in range(1, 31):
        dx = max(8 - x, 0, x - 23); dy = max(8 - y, 0, y - 23)
        if dx * dx + dy * dy <= 52: c.px(x, y, col)
for x in range(6, 26): c.px(x, 2, (255, 255, 255, 70))
SH = (0, 0, 0, 90)
c.rrect(6, 11, 26, 22, SH, 4); c.rrect(5, 10, 25, 21, WHITE, 4)                       # manette
c.rect(9, 15, 13, 15, hexc(0x831843)); c.rect(11, 13, 11, 17, hexc(0x831843))        # croix
c.circle(19.5, 14.5, 1.3, hexc(0x22D3EE)); c.circle(22.5, 16.5, 1.3, hexc(0xFACC15))
c.circle(19.5, 18.5, 1.3, hexc(0x84F06A)); c.circle(16.5, 16.5, 1.3, hexc(0xFF4D5E))
c.save('gui/os/app_jeux')


# ================================================================== MODELES
def el(frm, to, faces, glow=False):
    e = {"from": frm, "to": to, "faces": faces}
    if glow:
        e["forge_data"] = {"block_light": 15, "sky_light": 15}
        e["shade"] = False
    return e


def f(tex, uv=None, cull=None):
    d = {"texture": tex}
    if uv: d["uv"] = uv
    if cull: d["cullface"] = cull
    return d


SIDES = ['north', 'south', 'east', 'west']
console = {
    "parent": "minecraft:block/block", "render_type": "minecraft:cutout",
    "textures": {"top": "rebirthtech:block/console_top", "side": "rebirthtech:block/console_side", "glow": "rebirthtech:block/console_glow",
                 "particle": "rebirthtech:block/console_side"},
    "elements": [
        el([2, 0, 3], [14, 4, 13], {**{k: f("#side", [0, 16 - 4 * 2, 16, 16]) for k in SIDES}, "up": f("#top"), "down": f("#side", cull="down")}),
        el([2.5, 4, 3.5], [13.5, 4.6, 12.5], {**{k: f("#side", [0, 0, 16, 1]) for k in SIDES}, "up": f("#top")}),
        el([3, 1.6, 2.98], [13, 2.1, 3], {"north": f("#glow")}, glow=True),
        el([3, 1.6, 12.98], [13, 2.1, 13.02], {"south": f("#glow")}, glow=True),
        # deux pieds
        el([3, -0.01, 4], [5, 0.2, 12], {k: f("#side", [0, 0, 2, 1]) for k in SIDES}),
        el([11, -0.01, 4], [13, 0.2, 12], {k: f("#side", [0, 0, 2, 1]) for k in SIDES}),
    ],
    "display": {"gui": {"rotation": [30, 225, 0], "translation": [0, 2, 0], "scale": [0.8, 0.8, 0.8]},
                "ground": {"translation": [0, 3, 0], "scale": [0.4, 0.4, 0.4]},
                "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.4, 0.4, 0.4]},
                "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 3, 0], "scale": [0.45, 0.45, 0.45]}},
}
W(f'{A}/models/block/game_console.json', console)
tv = {
    "parent": "minecraft:block/block", "render_type": "minecraft:cutout",
    "textures": {"front": "rebirthtech:block/tv_front", "back": "rebirthtech:block/tv_back", "particle": "rebirthtech:block/tv_back"},
    "elements": [el([0, 0, 13], [16, 16, 16], {"north": f("#front"), "south": f("#back", cull="south"), "east": f("#back", [0, 0, 3, 16]),
                                                  "west": f("#back", [0, 0, 3, 16]), "up": f("#back", [0, 0, 16, 3]), "down": f("#back", [0, 0, 16, 3])})],
    "display": {"gui": {"rotation": [20, 200, 0], "scale": [0.6, 0.6, 0.6]}, "ground": {"translation": [0, 3, 0], "scale": [0.4, 0.4, 0.4]},
                "fixed": {"rotation": [0, 180, 0], "scale": [0.6, 0.6, 0.6]},
                "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
                "firstperson_righthand": {"rotation": [0, 225, 0], "scale": [0.4, 0.4, 0.4]}},
}
W(f'{A}/models/block/tv.json', tv)
for b in ['game_console', 'tv']:
    W(f'{A}/blockstates/{b}.json', {"variants": {f"facing={d}": {"model": f"rebirthtech:block/{b}", **({"y": y} if y else {})}
                                                for d, y in [("north", 0), ("east", 90), ("south", 180), ("west", 270)]}})
    W(f'{A}/models/item/{b}.json', {"parent": f"rebirthtech:block/{b}"})
    W(f'{D}/loot_tables/blocks/{b}.json', {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"rebirthtech:{b}"}],
                                                                                   "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
W(f'{A}/models/item/cartridge.json', {"parent": "minecraft:item/generated", "textures": {"layer0": "rebirthtech:item/cartridge", "layer1": "rebirthtech:item/cartridge_label"}})
for rel in ['models/block/game_console.json', 'models/block/tv.json', 'models/item/cartridge.json']:
    o = f'{OUT}/{rel}'; os.makedirs(os.path.dirname(o), exist_ok=True); shutil.copy(f'{A}/{rel}', o)

tagf = R + '/data/minecraft/tags/blocks/mineable/pickaxe.json'
tag = json.load(open(tagf))
for b in ['rebirthtech:game_console', 'rebirthtech:tv']:
    if b not in tag['values']: tag['values'].append(b)
W(tagf, tag)


# ================================================================== SONS RETRO (ondes carrees)
def snd(name, expr, dur):
    out = f'{A}/sounds/game_{name}.ogg'
    subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 'lavfi', '-i', f"aevalsrc='{expr}':s=44100", '-t', str(dur),
                    '-ac', '1', '-c:a', 'libvorbis', '-q:a', '4', out], check=True)


SQ = "0.22*(2*gt(sin(2*PI*{f}*t),0)-1)"
snd('blip', SQ.format(f=880) + "*exp(-25*t)", 0.08)
snd('point', SQ.format(f="(660+gt(t,0.06)*330)") + "*exp(-9*t)", 0.2)
snd('over', SQ.format(f="(440-600*t)") + "*exp(-2.5*t)", 0.6)
snd('win', SQ.format(f="(523+gt(t,0.1)*136+gt(t,0.2)*124+gt(t,0.3)*261)") + "*exp(-2*t)", 0.6)
snd('jump', SQ.format(f="(300+900*t)") + "*exp(-10*t)", 0.18)
snd('shoot', "0.25*(2*gt(sin(2*PI*(1400-5000*t)*t),0)-1)*exp(-30*t)", 0.12)
snd('boom', "0.5*(random(0)*2-1)*exp(-7*t)", 0.45)
snd('line', SQ.format(f="(784+gt(t,0.05)*262+gt(t,0.1)*262)") + "*exp(-6*t)", 0.25)
sj = json.load(open(f'{A}/sounds.json'))
for n in ['blip', 'point', 'over', 'win', 'jump', 'shoot', 'boom', 'line']:
    sj[f'game_{n}'] = {"sounds": [f"rebirthtech:game_{n}"], "subtitle": f"subtitles.rebirthtech.game_{n}"}
W(f'{A}/sounds.json', sj)

# ================================================================== langues
fr = json.load(open(f'{A}/lang/fr_fr.json')); en = json.load(open(f'{A}/lang/en_us.json'))
fr['block.rebirthtech.game_console'] = 'Console de jeux'; en['block.rebirthtech.game_console'] = 'Game Console'
fr['block.rebirthtech.tv'] = 'Bloc TV'; en['block.rebirthtech.tv'] = 'TV Block'
fr['item.rebirthtech.cartridge'] = 'Cartouche'; en['item.rebirthtech.cartridge'] = 'Cartridge'
for n in ['blip', 'point', 'over', 'win', 'jump', 'shoot', 'boom', 'line']:
    fr[f'subtitles.rebirthtech.game_{n}'] = 'Son de jeu vidéo'; en[f'subtitles.rebirthtech.game_{n}'] = 'Video game sound'
W(f'{A}/lang/fr_fr.json', fr); W(f'{A}/lang/en_us.json', en)
print('gen_v4 OK')
