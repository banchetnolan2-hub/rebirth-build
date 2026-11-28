import json, os, math, random
from PIL import Image
R='/home/claude/rebirth-tech/src/main/resources'
A=R+'/assets/rebirthtech'; D=R+'/data/rebirthtech'
for p in ['blockstates','models/block','models/item','textures/block','textures/item','lang']: os.makedirs(f'{A}/{p}',exist_ok=True)
for p in ['loot_tables/blocks','recipes']: os.makedirs(f'{D}/{p}',exist_ok=True)
os.makedirs(R+'/data/minecraft/tags/blocks/mineable',exist_ok=True)
def W(path,obj): open(path,'w',encoding='utf-8').write(json.dumps(obj,indent=1,ensure_ascii=False))
def hexc(c,a=255): return ((c>>16)&255,(c>>8)&255,c&255,a)
def mix(a,b,t): return tuple(int(a[i]+(b[i]-a[i])*t) for i in range(4))
random.seed(7)

MACHINES=[ # id, fr, en, color, motif
 ('combustion_generator','Générateur à combustion','Combustion Generator',0xFF8A2B,'fire'),
 ('solar_panel','Panneau solaire','Solar Panel',0xFFD34D,'solar'),
 ('solar_panel_advanced','Panneau solaire avancé','Advanced Solar Panel',0xFFB020,'solar'),
 ('geothermal_generator','Générateur géothermique','Geothermal Generator',0xFF5A1F,'lava'),
 ('fusion_controller','Contrôleur du réacteur à fusion','Fusion Reactor Controller',0xC14DFF,'ring'),
 ('battery','Batterie','Battery',0x34D399,'bars'),
 ('crusher','Broyeur','Crusher',0x9CA3AF,'teeth'),
 ('washer','Laveur','Ore Washer',0x38BDF8,'water'),
 ('foundry','Fonderie électrique','Electric Foundry',0xFB923C,'slot'),
 ('assembler_controller',"Contrôleur de l'assembleur",'Assembler Controller',0x22D3EE,'grid'),
 ('research_station','Station de recherche','Research Station',0xA78BFA,'screen'),
 ('quarry','Foreuse automatique','Automatic Quarry',0xF59E0B,'drill'),
 ('farm','Ferme automatique','Automatic Farm',0x4ADE80,'leaf'),
 ('trade_terminal','Terminal de commerce','Trade Terminal',0xFFD34D,'coin'),
]
TIPS={
 'combustion_generator':('Brûle du combustible : 40 RF/t','Burns fuel: 40 RF/t'),
 'solar_panel':('15 RF/t le jour, ciel dégagé','15 RF/t in daylight'),
 'solar_panel_advanced':('90 RF/t le jour, ciel dégagé','90 RF/t in daylight'),
 'geothermal_generator':('30 RF/t par source de lave collée','30 RF/t per adjacent lava source'),
 'fusion_controller':('Cube 5×5×5 : 2 500 RF/t avec des cellules de fusion','5×5×5 cube: 2,500 RF/t with fusion cells'),
 'battery':('Stocke 1 000 000 RF. Sortie par la face avant','Stores 1,000,000 RF. Outputs on the front'),
 'crusher':('Minerai → 2 minerais bruts','Ore → 2 raw ores'),
 'washer':('Minerai brut → 2 concentrés (pompe l\'eau voisine)','Raw ore → 2 concentrates (pumps adjacent water)'),
 'foundry':('Cuisson électrique, concentré → lingot','Electric smelting, concentrate → ingot'),
 'assembler_controller':('Multibloc 3×3×3 : composants de fin de jeu','3×3×3 multiblock: end-game parts'),
 'research_station':('Produit des points de recherche','Produces research points'),
 'quarry':('Creuse une zone de 17×17 jusqu\'en bas','Mines a 17×17 area down to bedrock'),
 'farm':('Récolte et replante dans un rayon de 4','Harvests and replants in a 4-block radius'),
 'trade_terminal':('Vend ta production contre des pièces REBIRTH+','Sells your production for REBIRTH+ coins'),
}
OTHERS=[ # id, fr, en, kind
 ('cable','Câble d\'énergie','Energy Cable','cable'),
 ('reinforced_cable','Câble renforcé','Reinforced Cable','cable'),
 ('item_pipe','Tuyau d\'objets','Item Pipe','pipe'),
 ('extractor','Extracteur','Extractor','pipe'),
 ('conveyor','Tapis roulant','Conveyor Belt','conveyor'),
 ('machine_frame','Cadre de machine','Machine Frame','cutout'),
 ('assembler_casing','Boîtier d\'assembleur','Assembler Casing','cube'),
 ('fusion_casing','Boîtier de fusion','Fusion Casing','cube'),
 ('fusion_glass','Verre de fusion','Fusion Glass','cutout'),
 ('fusion_core','Noyau de fusion','Fusion Core','cube'),
]
ITEMS=[('circuit','Circuit','Circuit'),('advanced_circuit','Circuit avancé','Advanced Circuit'),('elite_circuit','Circuit d\'élite','Elite Circuit'),
 ('copper_coil','Bobine de cuivre','Copper Coil'),('motor','Moteur','Motor'),('fusion_cell','Cellule de fusion','Fusion Cell'),
 ('concentrate','Concentré de minerai','Ore Concentrate'),('research_tablet','Tablette de recherche','Research Tablet')]

# ---------------------------------------------------------------- textures
def casing(top=False):
    im=Image.new('RGBA',(16,16)); p=im.load()
    for x in range(16):
        for y in range(16):
            n=random.randint(-5,5)
            p[x,y]=(42+n,40+n,56+n,255)
    for i in range(16):
        for (x,y) in [(i,0),(i,15),(0,i),(15,i)]: p[x,y]=(70,66,90,255)
        for (x,y) in [(i,1),(1,i)]: p[x,y]=(58,55,76,255)
    for (x,y) in [(2,2),(13,2),(2,13),(13,13)]: p[x,y]=(110,104,140,255)
    if top:
        for x in range(4,12): p[x,7]=(30,28,40,255); p[x,8]=(30,28,40,255)
    return im
def save(im,name): im.save(f'{A}/textures/block/{name}.png')
side=casing(); 
for i in range(3,13): side.load()[i,12]=hexc(0x8B5CF6,255)
save(side,'machine_side'); save(casing(True),'machine_top')
def front(color,motif,on):
    im=casing(); p=im.load(); c=hexc(color); dark=(12,11,18,255)
    glow=mix(c,(255,255,255,255),0.45) if on else mix(c,(0,0,0,255),0.45)
    base=c if on else mix(c,(0,0,0,255),0.55)
    for x in range(3,13):
        for y in range(3,13): p[x,y]=dark
    for i in range(3,13): p[i,3]=base; p[i,12]=base; p[3,i]=base; p[12,i]=base
    def px(x,y,col): 
        if 4<=x<=11 and 4<=y<=11: p[x,y]=col
    if motif=='fire':
        for x in range(4,12):
            h=random.randint(2,6) if on else 1
            for y in range(12-h,12): px(x,y,mix((255,220,80,255),(230,60,20,255),(12-y)/7) if on else (60,30,20,255))
    elif motif=='lava':
        for x in range(4,12):
            for y in range(4,12): px(x,y,mix((255,140,30,255),(160,30,10,255),((x+y)%4)/4) if on else (70,25,15,255))
    elif motif=='ring':
        for x in range(4,12):
            for y in range(4,12):
                d=math.hypot(x-7.5,y-7.5)
                if 2<d<3.8: px(x,y,glow)
                elif d<=1.2: px(x,y,(255,255,255,255) if on else base)
    elif motif=='bars':
        for i,x in enumerate([5,7,9]):
            for y in range(5,11): px(x,y,glow if (on or y>8) else base); px(x+1,y,glow if (on or y>8) else base)
    elif motif=='teeth':
        for x in range(4,12):
            for y in range(4,12):
                if (x+y)%3==0: px(x,y,glow)
    elif motif=='water':
        for x in range(4,12):
            for y in range(4,12): px(x,y,mix((90,170,255,255),(20,60,160,255),y/12) if on or y>7 else (20,40,70,255))
    elif motif=='slot':
        for x in range(5,11): px(x,7,glow); px(x,8,glow)
        for x in range(4,12): px(x,10,mix(c,(0,0,0,255),0.3))
    elif motif=='grid':
        for x in range(4,12):
            for y in range(4,12):
                if x%2==0 or y%2==0: px(x,y,glow if (x+y)%4==0 else base)
    elif motif=='screen':
        for y in [5,7,9]:
            l=random.randint(3,7)
            for x in range(5,5+l): px(x,y,glow)
    elif motif=='drill':
        for x in range(4,12):
            for y in range(4,12):
                d=math.hypot(x-7.5,y-7.5)
                if d<3.7 and (int(math.atan2(y-7.5,x-7.5)*3)%2==0): px(x,y,glow)
    elif motif=='leaf':
        for x in range(4,12):
            for y in range(4,12):
                if abs((x-7.5)-(y-7.5))<2.2 and math.hypot(x-7.5,y-7.5)<4: px(x,y,glow)
    elif motif=='coin':
        for x in range(4,12):
            for y in range(4,12):
                d=math.hypot(x-7.5,y-7.5)
                if d<3.6: px(x,y,glow if d>2.2 else base)
    elif motif=='solar':
        for x in range(4,12):
            for y in range(4,12): px(x,y,(30,50,120,255) if (x%4 and y%4) else (150,160,190,255))
    return im
def solar_top(adv):
    im=Image.new('RGBA',(16,16)); p=im.load()
    for x in range(16):
        for y in range(16):
            cell=(x%5!=0) and (y%5!=0)
            p[x,y]=((40,70,170,255) if not adv else (80,40,150,255)) if cell else (180,185,200,255)
            if cell and (x+y)%7==0: p[x,y]=(120,170,255,255)
    for i in range(16): p[i,0]=p[i,15]=p[0,i]=p[15,i]=(90,90,110,255)
    return im
for mid,fr,en,col,motif in MACHINES:
    random.seed(hash(mid)%1000)
    save(front(col,motif,False),mid+'_front'); random.seed(hash(mid)%1000); save(front(col,motif,True),mid+'_front_on')
save(solar_top(False),'solar_panel_top'); save(solar_top(True),'solar_panel_advanced_top')
def simple(name,fn):
    im=Image.new('RGBA',(16,16),(0,0,0,0)); p=im.load()
    for x in range(16):
        for y in range(16):
            c=fn(x,y)
            if c: p[x,y]=c
    save(im,name)
simple('cable',lambda x,y:(225,125,70,255) if y in (7,8) else ((150,80,45,255) if y in (6,9) else ((70,66,84,255) if (x+y)%5 else (50,48,62,255))))
simple('reinforced_cable',lambda x,y:(255,210,80,255) if y in (6,7,8,9) and x%4 else ((40,38,52,255) if (x+y)%4 else (90,70,30,255)))
simple('item_pipe',lambda x,y:(150,200,230,140) if 4<=y<=11 else (90,95,110,255))
simple('extractor',lambda x,y:(255,120,60,255) if 4<=y<=11 and (x//2)%2 else (90,95,110,255))
simple('machine_frame',lambda x,y:(110,104,140,255) if x<2 or y<2 or x>13 or y>13 or x==y or x==15-y else None)
def casing2(c1,c2,glow):
    def f(x,y):
        if x in(0,15) or y in(0,15): return c2
        if (x in (3,12) and 3<=y<=12) or (y in(3,12) and 3<=x<=12): return glow
        return mix(c1,(0,0,0,255),random.random()*0.1)
    return f
simple('assembler_casing',casing2((40,52,62,255),(80,110,125,255),(34,211,238,255)))
simple('fusion_casing',casing2((36,28,48,255),(90,70,120,255),(193,77,255,255)))
simple('fusion_glass',lambda x,y:(193,77,255,255) if x in(0,15) or y in(0,15) else ((220,180,255,90) if (x+y)%6==0 else (120,60,200,40)))
simple('fusion_core',lambda x,y: mix((255,255,255,255),(150,40,220,255),min(1,math.hypot(x-7.5,y-7.5)/8)))
# tapis anime
frames=8; im=Image.new('RGBA',(16,16*frames)); p=im.load()
for f in range(frames):
    for x in range(16):
        for y in range(16):
            yy=(y+f*2)%16
            c=(46,44,56,255)
            if x in(0,1,14,15): c=(110,110,125,255)
            elif (yy%8)<2 and abs(x-7.5)<(6-(yy%8)*2): c=(250,204,21,255)
            p[x,y+16*f]=c
im.save(f'{A}/textures/block/conveyor.png')
open(f'{A}/textures/block/conveyor.png.mcmeta','w').write(json.dumps({"animation":{"frametime":2}}))
simple('conveyor_side',lambda x,y:(80,80,95,255) if y<13 else (50,50,60,255))
# objets
def item(name,fn):
    im=Image.new('RGBA',(16,16),(0,0,0,0)); p=im.load()
    for x in range(16):
        for y in range(16):
            c=fn(x,y)
            if c: p[x,y]=c
    im.save(f'{A}/textures/item/{name}.png')
def circ(board,chip):
    def f(x,y):
        if 2<=x<=13 and 3<=y<=12:
            if 5<=x<=10 and 5<=y<=10: return chip
            if (x in(2,13) or y in(3,12)): return mix(board,(0,0,0,255),0.3)
            if (x+y)%3==0: return (230,190,90,255)
            return board
        if y in(1,2,13,14) and x%3==1 and 3<=x<=12: return (200,200,210,255)
    return f
item('circuit',circ((30,120,60,255),(30,30,30,255)))
item('advanced_circuit',circ((30,80,170,255),(40,40,60,255)))
item('elite_circuit',circ((130,40,170,255),(250,220,120,255)))
item('copper_coil',lambda x,y:(225,120,80,255) if 3<=x<=12 and 3<=y<=12 and (y%2==0) else ((150,150,160,255) if 6<=x<=9 and 2<=y<=13 else None))
item('motor',lambda x,y:(150,150,165,255) if 3<=x<=12 and 4<=y<=11 and not (5<=y<=10 and 5<=x<=10 and (x+y)%2) else ((225,120,80,255) if 5<=x<=10 and 5<=y<=10 else ((90,90,100,255) if 7<=y<=8 else None)))
item('fusion_cell',lambda x,y:((200,120,255,255) if 6<=x<=9 and 4<=y<=11 else (170,170,190,255)) if 5<=x<=10 and 2<=y<=13 else None)
item('concentrate',lambda x,y:(lambda d:(int(255-d*10),)*3+(255,))(math.hypot(x-7.5,(y-9)*1.4)) if math.hypot(x-7.5,(y-9)*1.4)<6.5 and y>3 else None)
item('research_tablet',lambda x,y:((60,200,240,255) if 4<=x<=11 and 3<=y<=11 and (y%3 or x<8) else (25,25,35,255)) if 3<=x<=12 and 2<=y<=13 else None)

# ---------------------------------------------------------------- modeles + blockstates
for mid,fr,en,col,motif in MACHINES:
    top='rebirthtech:block/'+(mid+'_top' if motif=='solar' else 'machine_top')
    for on in (False,True):
        W(f'{A}/models/block/{mid}{"_on" if on else ""}.json',{"parent":"minecraft:block/orientable","textures":{"top":top,"front":f"rebirthtech:block/{mid}_front{'_on' if on else ''}","side":"rebirthtech:block/machine_side"}})
    v={}
    for face,y in [('north',0),('east',90),('south',180),('west',270)]:
        for lit in ('false','true'):
            m={"model":f"rebirthtech:block/{mid}{'_on' if lit=='true' else ''}"}
            if y: m["y"]=y
            v[f"facing={face},lit={lit}"]=m
    W(f'{A}/blockstates/{mid}.json',{"variants":v})
    W(f'{A}/models/item/{mid}.json',{"parent":f"rebirthtech:block/{mid}"})
def tube(name,tex,a):
    b=16-a
    W(f'{A}/models/block/{name}_core.json',{"textures":{"t":tex,"particle":tex},"elements":[{"from":[a,a,a],"to":[b,b,b],"faces":{f:{"texture":"#t"} for f in ['north','south','east','west','up','down']}}]})
    W(f'{A}/models/block/{name}_arm.json',{"textures":{"t":tex,"particle":tex},"elements":[{"from":[a,a,0],"to":[b,b,a],"faces":{"north":{"texture":"#t"},"east":{"texture":"#t","uv":[0,a,a,b]},"west":{"texture":"#t","uv":[0,a,a,b]},"up":{"texture":"#t","uv":[a,0,b,a]},"down":{"texture":"#t","uv":[a,0,b,a]}}}]})
    parts=[{"apply":{"model":f"rebirthtech:block/{name}_core"}}]
    rot={'north':{},'east':{"y":90},'south':{"y":180},'west':{"y":270},'up':{"x":270},'down':{"x":90}}
    for d,r in rot.items(): parts.append({"when":{d:"true"},"apply":dict({"model":f"rebirthtech:block/{name}_arm"},**r)})
    W(f'{A}/blockstates/{name}.json',{"multipart":parts})
    W(f'{A}/models/item/{name}.json',{"parent":"minecraft:block/block","textures":{"t":tex,"particle":tex},"elements":[{"from":[a,a,0],"to":[b,b,16],"faces":{f:{"texture":"#t"} for f in ['north','south','east','west','up','down']}}],
       "display":{"gui":{"rotation":[30,225,0],"scale":[0.625,0.625,0.625]}}})
tube('cable','rebirthtech:block/cable',5); tube('reinforced_cable','rebirthtech:block/reinforced_cable',5)
tube('item_pipe','rebirthtech:block/item_pipe',5); tube('extractor','rebirthtech:block/extractor',4)
for n in ['item_pipe','extractor']:
    for suffix in ['_core','_arm']:
        f=f'{A}/models/block/{n}{suffix}.json'; o=json.load(open(f)); o["render_type"]="minecraft:translucent" if n=='item_pipe' else "minecraft:cutout"; W(f,o)
W(f'{A}/models/block/conveyor.json',{"parent":"minecraft:block/block","render_type":"minecraft:cutout","textures":{"top":"rebirthtech:block/conveyor","side":"rebirthtech:block/conveyor_side","particle":"rebirthtech:block/conveyor_side"},
  "elements":[{"from":[0,0,0],"to":[16,3,16],"faces":{"up":{"texture":"#top"},"down":{"texture":"#side"},"north":{"texture":"#side","uv":[0,13,16,16]},"south":{"texture":"#side","uv":[0,13,16,16]},"east":{"texture":"#side","uv":[0,13,16,16]},"west":{"texture":"#side","uv":[0,13,16,16]}}}]})
W(f'{A}/blockstates/conveyor.json',{"variants":{f"facing={f}":({"model":"rebirthtech:block/conveyor"} if y==0 else {"model":"rebirthtech:block/conveyor","y":y}) for f,y in [('north',0),('east',90),('south',180),('west',270)]}})
W(f'{A}/models/item/conveyor.json',{"parent":"rebirthtech:block/conveyor"})
for n,rt in [('machine_frame','cutout'),('fusion_glass','translucent'),('assembler_casing',None),('fusion_casing',None),('fusion_core',None)]:
    m={"parent":"minecraft:block/cube_all","textures":{"all":f"rebirthtech:block/{n}"}}
    if rt: m["render_type"]=f"minecraft:{rt}"
    W(f'{A}/models/block/{n}.json',m)
    W(f'{A}/blockstates/{n}.json',{"variants":{"":{"model":f"rebirthtech:block/{n}"}}})
    W(f'{A}/models/item/{n}.json',{"parent":f"rebirthtech:block/{n}"})
for iid,fr,en in ITEMS:
    W(f'{A}/models/item/{iid}.json',{"parent":"minecraft:item/generated","textures":{"layer0":f"rebirthtech:item/{iid}"}})

# ---------------------------------------------------------------- loot, tags
blocks=[m[0] for m in MACHINES]+[o[0] for o in OTHERS]
for b in blocks:
    W(f'{D}/loot_tables/blocks/{b}.json',{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":f"rebirthtech:{b}"}],"conditions":[{"condition":"minecraft:survives_explosion"}]}]})
W(R+'/data/minecraft/tags/blocks/mineable/pickaxe.json',{"replace":False,"values":[f"rebirthtech:{b}" for b in blocks]})

# ---------------------------------------------------------------- recettes
def shaped(name,pattern,key,res,count=1):
    W(f'{D}/recipes/{name}.json',{"type":"minecraft:crafting_shaped","category":"misc","pattern":pattern,"key":{k:{"item":v} if ':' in v and not v.startswith('#') else {"tag":v[1:]} for k,v in key.items()},"result":{"item":res,"count":count}})
def shapeless(name,ings,res,count=1):
    W(f'{D}/recipes/{name}.json',{"type":"minecraft:crafting_shapeless","category":"misc","ingredients":[{"item":i} for i in ings],"result":{"item":res,"count":count}})
T='rebirthtech:'; M='minecraft:'
shaped('circuit',[" R ","CIC"," R "],{'R':M+'redstone','C':M+'copper_ingot','I':M+'iron_ingot'},T+'circuit',2)
shaped('copper_coil',[" C ","CIC"," C "],{'C':M+'copper_ingot','I':M+'iron_ingot'},T+'copper_coil',2)
shaped('motor',["ICI","CRC","ICI"],{'I':M+'iron_ingot','C':T+'copper_coil','R':M+'redstone'},T+'motor')
shaped('machine_frame',["IGI","GCG","IGI"],{'I':M+'iron_ingot','G':M+'glass','C':T+'circuit'},T+'machine_frame')
shaped('combustion_generator',["IFI","CMC","III"],{'I':M+'iron_ingot','F':M+'furnace','C':T+'circuit','M':T+'machine_frame'},T+'combustion_generator')
shaped('cable',["CRC"],{'C':M+'copper_ingot','R':M+'redstone'},T+'cable',6)
shaped('reinforced_cable',["CCC","GRG","CCC"],{'C':T+'cable','G':M+'gold_ingot','R':M+'redstone_block'},T+'reinforced_cable',6)
shaped('battery',["IRI","RMR","IRI"],{'I':M+'iron_ingot','R':M+'redstone_block','M':T+'machine_frame'},T+'battery')
shaped('crusher',["FFF","OMO","ICI"],{'F':M+'flint','O':T+'motor','M':T+'machine_frame','I':M+'iron_ingot','C':T+'circuit'},T+'crusher')
shaped('washer',["IBI","OMO","ICI"],{'I':M+'iron_ingot','B':M+'water_bucket','O':T+'motor','M':T+'machine_frame','C':T+'circuit'},T+'washer')
shaped('foundry',["IAI","CMC","III"],{'I':M+'iron_ingot','A':M+'blast_furnace','C':T+'circuit','M':T+'machine_frame'},T+'foundry')
shaped('research_station',["GBG","CMC","III"],{'G':M+'glass','B':M+'book','C':T+'circuit','M':T+'machine_frame','I':M+'iron_ingot'},T+'research_station')
shaped('solar_panel',["GGG","LDL","ICI"],{'G':M+'glass','L':M+'lapis_lazuli','D':M+'daylight_detector','I':M+'iron_ingot','C':T+'circuit'},T+'solar_panel')
shaped('geothermal_generator',["NON","CMC","NLN"],{'N':M+'nether_bricks','O':M+'obsidian','C':T+'circuit','M':T+'machine_frame','L':M+'lava_bucket'},T+'geothermal_generator')
shaped('item_pipe',["IGI"],{'I':M+'iron_ingot','G':M+'glass'},T+'item_pipe',8)
shapeless('extractor',[T+'item_pipe',M+'hopper',T+'circuit'],T+'extractor',2)
shaped('conveyor',["DDD","IOI"],{'D':M+'dried_kelp','I':M+'iron_ingot','O':T+'motor'},T+'conveyor',8)
shaped('trade_terminal',["GEG","CMC","III"],{'G':M+'glass','E':M+'emerald','C':T+'circuit','M':T+'machine_frame','I':M+'iron_ingot'},T+'trade_terminal')
shaped('farm',["IHI","CMC","IWI"],{'I':M+'iron_ingot','H':M+'iron_hoe','C':T+'circuit','M':T+'machine_frame','W':M+'water_bucket'},T+'farm')
shaped('assembler_casing',["III","CFC","III"],{'I':M+'iron_ingot','C':T+'circuit','F':T+'machine_frame'},T+'assembler_casing',4)
shaped('assembler_controller',["IOI","CMC","IDI"],{'I':M+'iron_block','O':T+'motor','C':T+'circuit','M':T+'machine_frame','D':M+'diamond'},T+'assembler_controller')
shaped('fusion_casing',["OIO","IKI","OIO"],{'O':M+'obsidian','I':M+'iron_ingot','K':T+'advanced_circuit'},T+'fusion_casing',8)
shaped('fusion_glass',["GOG","GKG","GOG"],{'G':M+'glass','O':M+'obsidian','K':T+'advanced_circuit'},T+'fusion_glass',8)
shaped('fusion_controller',["EKE","KMK","ENE"],{'E':T+'elite_circuit','K':T+'fusion_casing','M':T+'machine_frame','N':M+'netherite_ingot'},T+'fusion_controller')
shaped('research_tablet',["IGI","ICI","IRI"],{'I':M+'iron_ingot','G':M+'glass_pane','C':T+'circuit','R':M+'redstone'},T+'research_tablet')

# ---------------------------------------------------------------- langues
fr={}; en={}
for mid,f,e,c,m in MACHINES:
    fr[f'block.rebirthtech.{mid}']=f; en[f'block.rebirthtech.{mid}']=e
    fr[f'tooltip.rebirthtech.{mid}']=TIPS[mid][0]; en[f'tooltip.rebirthtech.{mid}']=TIPS[mid][1]
for oid,f,e,k in OTHERS: fr[f'block.rebirthtech.{oid}']=f; en[f'block.rebirthtech.{oid}']=e
for iid,f,e in ITEMS: fr[f'item.rebirthtech.{iid}']=f; en[f'item.rebirthtech.{iid}']=e
fr['item.rebirthtech.concentrate_of']='Concentré (%s)'; en['item.rebirthtech.concentrate_of']='Concentrate (%s)'
fr['key.rebirthtech.tree']='Arbre de recherche'; en['key.rebirthtech.tree']='Research tree'
fr['key.categories.rebirthtech']='REBIRTH TECH'; en['key.categories.rebirthtech']='REBIRTH TECH'
fr['itemGroup.rebirthtech.main']='REBIRTH TECH'; en['itemGroup.rebirthtech.main']='REBIRTH TECH'
W(f'{A}/lang/fr_fr.json',fr); W(f'{A}/lang/en_us.json',en)
print('blocks',len(blocks),'recipes',len(os.listdir(D+'/recipes')))
