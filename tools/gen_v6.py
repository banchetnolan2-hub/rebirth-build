"""REBIRTH TECH v4 : couleurs des appareils (PC teintable, coque de tablette teintable).
A lancer apres gen_v5.py. Copie Blockbench dans tools/out_v6."""
import json, os
from PIL import Image
R = '/home/claude/rebirth-tech/src/main/resources/assets/rebirthtech'
OUT = '/home/claude/rebirth-tech/tools/out_v6'
def save(im, rel):
    for b in (R + '/textures', OUT + '/textures'):
        p = f'{b}/{rel}.png'; os.makedirs(os.path.dirname(p), exist_ok=True); im.save(p)
def savejson(obj, rel):
    for b in (R, OUT):
        p = f'{b}/{rel}.json'; os.makedirs(os.path.dirname(p), exist_ok=True); json.dump(obj, open(p, 'w'), indent=1)

# ---------------- PC : boitier en niveaux de gris (la couleur vient de la teinte du bloc)
src = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'computer_case_src.png')
if not os.path.exists(src): Image.open(R + '/textures/block/computer_case.png').save(src)
im = Image.open(src).convert('RGBA'); p = im.load()
for y in range(im.height):
    for x in range(im.width):
        r, g, b, a = p[x, y]
        l = min(255, int((0.3 * r + 0.55 * g + 0.15 * b) * 2.6))
        p[x, y] = (l, l, l, a)
save(im, 'block/computer_case')
m = json.load(open(R + '/models/block/computer.json'))
for e in m['elements']:
    for f in e['faces'].values():
        if f['texture'] == '#case': f['tintindex'] = 0
savejson(m, 'models/block/computer')

# ---------------- tablette : calque de coque teintable
tab = Image.open(R + '/textures/item/tablet.png').convert('RGBA'); tp = tab.load()
SHELL = {(58, 66, 88): 200, (90, 102, 132): 245, (38, 44, 60): 160}
sh = Image.new('RGBA', tab.size, (0, 0, 0, 0)); sp = sh.load()
for y in range(tab.height):
    for x in range(tab.width):
        v = SHELL.get(tp[x, y][:3])
        if v and tp[x, y][3]: sp[x, y] = (v, v, v, 255)
save(sh, 'item/tablet_shell')
tm = json.load(open(R + '/models/item/tablet.json'))
tm['textures']['layer1'] = 'rebirthtech:item/tablet_shell'
savejson(tm, 'models/item/tablet')
print('gen_v6 OK')

# ---------------- manette (32x32)
pad = Image.new('RGBA', (32, 32), (0, 0, 0, 0)); pp = pad.load()
def prect(x1, y1, x2, y2, c):
    for y in range(y1, y2 + 1):
        for x in range(x1, x2 + 1): pp[x, y] = c
body, dark, light = (40, 46, 66, 255), (22, 26, 38, 255), (74, 84, 112, 255)
prect(5, 11, 26, 20, body); prect(3, 14, 8, 25, body); prect(23, 14, 28, 25, body)
prect(5, 11, 26, 11, light); prect(3, 25, 8, 25, dark); prect(23, 25, 28, 25, dark)
prect(7, 14, 7, 18, (200, 210, 230, 255)); prect(5, 16, 9, 16, (200, 210, 230, 255))
for (x, y, c) in [(23, 14, (34, 211, 238, 255)), (25, 16, (244, 63, 94, 255)), (21, 16, (132, 240, 106, 255)), (23, 18, (250, 204, 21, 255))]:
    prect(x, y, x + 1, y + 1, c)
prect(13, 17, 14, 17, light); prect(17, 17, 18, 17, light)
save(pad, 'item/gamepad')
savejson({"parent": "minecraft:item/generated", "textures": {"layer0": "rebirthtech:item/gamepad"}}, 'models/item/gamepad')
for lf in ('fr_fr', 'en_us'):
    lp = R + f'/lang/{lf}.json'
    d = json.load(open(lp, encoding='utf-8')); d['item.rebirthtech.gamepad'] = 'Manette' if lf == 'fr_fr' else 'Gamepad'
    json.dump(d, open(lp, 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
print('manette OK')
