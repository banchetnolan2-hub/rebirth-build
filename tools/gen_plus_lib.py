"""(bibliotheque) REBIRTH+ : textures, modeles et traductions des objets ajoutes en v3 (Photo/Paint, Bourse, exploration, nature...).
Les fichiers sont aussi copies dans tools/out (pour Blockbench)."""
import json, os, math, random, shutil
from PIL import Image

R = '/home/claude/rebirth-plus/src/main/resources'
A = R + '/assets/rebirthplus'
OUT = '/home/claude/rebirth-plus/tools/out'

def hexc(h, a=255): return ((h >> 16) & 255, (h >> 8) & 255, h & 255, a)
def mix(a, b, t): return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(4))

class C:
    def __init__(self, w=16, h=16): self.w, self.h = w, h; self.im = Image.new('RGBA', (w, h), (0, 0, 0, 0)); self.p = self.im.load()
    def px(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            if len(c) == 4 and c[3] < 255 and self.p[x, y][3] > 0:
                b = self.p[x, y]; t = c[3] / 255; c = (int(b[0] + (c[0] - b[0]) * t), int(b[1] + (c[1] - b[1]) * t), int(b[2] + (c[2] - b[2]) * t), 255)
            self.p[x, y] = c
    def rect(self, x1, y1, x2, y2, c):
        for y in range(y1, y2 + 1):
            for x in range(x1, x2 + 1): self.px(x, y, c)
    def save(self, rel):
        for base in (A + '/textures', OUT + '/textures'):
            path = f'{base}/{rel}.png'; os.makedirs(os.path.dirname(path), exist_ok=True); self.im.save(path)

def item_model(name, tex=None):
    m = {"parent": "item/generated", "textures": {"layer0": f"rebirthplus:item/{tex or name}"}}
    for base in (A, OUT):
        p = f'{base}/models/item/{name}.json'; os.makedirs(os.path.dirname(p), exist_ok=True)
        json.dump(m, open(p, 'w'), indent=2)

LANG = {}
def lang(k, v): LANG[k] = v

def block_model(name, elements, textures, parent=None, render=None):
    m = {"textures": textures, "elements": elements}
    if render: m["render_type"] = render
    if parent: m = {"parent": parent, "textures": textures}
    for base in (A, OUT):
        p = f'{base}/models/block/{name}.json'; os.makedirs(os.path.dirname(p), exist_ok=True)
        json.dump(m, open(p, 'w'), indent=2)

def blockstate_facing(name):
    bs = {"variants": {f"facing={d}": {"model": f"rebirthplus:block/{name}", "y": r} for d, r in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}}
    for base in (A, OUT):
        p = f'{base}/blockstates/{name}.json'; os.makedirs(os.path.dirname(p), exist_ok=True)
        json.dump(bs, open(p, 'w'), indent=2)

def blockstate_simple(name, model=None):
    bs = {"variants": {"": {"model": model or f"rebirthplus:block/{name}"}}}
    for base in (A, OUT):
        p = f'{base}/blockstates/{name}.json'; os.makedirs(os.path.dirname(p), exist_ok=True)
        json.dump(bs, open(p, 'w'), indent=2)

def block_item(name):
    for base in (A, OUT):
        p = f'{base}/models/item/{name}.json'; os.makedirs(os.path.dirname(p), exist_ok=True)
        json.dump({"parent": f"rebirthplus:block/{name}"}, open(p, 'w'), indent=2)

def cube(f, t, tex, faces=("north", "south", "east", "west", "up", "down"), uv=None):
    e = {"from": f, "to": t, "faces": {}}
    for fc in faces:
        e["faces"][fc] = {"texture": tex}
        if uv: e["faces"][fc]["uv"] = uv
    return e


def write_lang():
    for f in ('fr_fr', 'en_us'):
        p = f'{A}/lang/{f}.json'
        d = json.load(open(p, encoding='utf-8'))
        d.update(LANG)
        json.dump(d, open(p, 'w', encoding='utf-8'), ensure_ascii=False, indent=2)
