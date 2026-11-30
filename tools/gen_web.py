"""REBIRTH TECH v9 : genere les recherches de la grande toile (Java) a partir de ce tableau.
Colonnes : id, nom, description, points, x, y, requis, debloque (blocs/objets), objets a livrer, titre REBIRTH+, couleur"""
import re
T = 'rebirthtech:'
N = []
def n(i, name, desc, pts, x, y, req, unl='', items='', title='', col=0x22D3EE):
    N.append((i, name, desc, pts, x, y, req.split() if req else [], unl.split() if unl else [], items.split() if items else [], title, col))

NEON = ["white", "red", "orange", "yellow", "green", "blue", "sky", "teal", "purple", "magenta", "rose", "violet"]
ALLN = ["cyan", "pink", "lime", "amber"] + NEON
# ---------------- metallurgie
n('rolling', 'Laminage', 'Le laminoir : 1 lingot de fer → 2 tiges de fer.', 60, 1, 5, 'workshop', 'rolling_mill', 'iron_plate*16 motor*2', col=0x94A3B8)
n('copper_rods', 'Tiges de cuivre', 'Le laminoir sait faire des tiges de cuivre.', 40, 2, 5, 'rolling', '', 'copper_ingot*32', col=0xF59E0B)
n('gold_rods', "Tiges d'or", "Le laminoir sait faire des tiges d'or.", 70, 3, 5, 'copper_rods', '', 'gold_ingot*16', col=0xFACC15)
n('steel_shaping', 'Acier façonné', "Bloc d'acier au laminoir, escaliers, dalles et barrières en acier.", 90, 1, 6, 'rolling', 'steel_block steel_stairs steel_slab metal_fence', 'iron_block*4', col=0x64748B)
n('drawing', 'Tréfilage', 'La tréfilerie : 1 tige de cuivre → 3 fils de cuivre.', 70, 2, 6, 'copper_rods', 'wire_drawer', 'iron_rod*16 motor*2', col=0xF59E0B)
n('gold_wire', "Fil d'or", "La tréfilerie fait du fil d'or (processeurs).", 90, 3, 6, 'drawing gold_rods', '', 'gold_rod*8', col=0xFACC15)
n('fencing', 'Grillages', 'Tige de fer → 4 barreaux, pépites → chaîne.', 50, 2, 7, 'drawing', '', 'iron_rod*16', col=0x94A3B8)
n('title_metal', 'Métallurgiste', 'Titre REBIRTH+ « Métallurgiste ».', 150, 4, 6, 'gold_wire steel_shaping fencing', '', 'iron_block*8 gold_block*2', 'metallurgiste', 0xFFD36B)
# ---------------- electronique
n('circuit_factory', 'Usine de circuits', 'Plaque de cuivre + 2 fils → 2 plaques de circuit.', 120, 5, 5, 'drawing industry', 'circuit_factory', 'circuit*8 copper_wire*32', col=0x22C55E)
n('cheap_circuits', 'Circuits en série', 'Plaque de circuit + 2 redstone → 3 circuits.', 80, 5, 6, 'circuit_factory', '', 'redstone*64', col=0x22C55E)
n('processors', 'Processeurs', "2 plaques de circuit + 2 fils d'or → 1 processeur.", 160, 6, 5, 'circuit_factory gold_wire', '', 'circuit_board*16 gold_wire*16', col=0x16A34A)
n('adv_route', 'Circuits avancés en usine', 'Processeur + 2 circuits → 2 circuits avancés.', 180, 7, 5, 'processors', '', 'processor*4', col=0x16A34A)
n('gamepads', 'Manettes', 'Plastique + circuit → manette de console.', 60, 6, 6, 'circuit_factory chem_plant', '', 'plastic*16', col=0x22D3EE)
n('chips', 'Puces', 'Processeur + 2 plastiques → 1 puce.', 260, 7, 6, 'processors chem_plant', '', 'processor*8 plastic*32', col=0x15803D)
n('elite_route', "Circuits d'élite en usine", '2 puces + 1 diamant → 1 circuit d’élite.', 400, 8, 6, 'chips adv_route', '', 'chip*8 diamond*8', col=0x15803D)
n('title_circuits', 'Maître des circuits', 'Titre REBIRTH+ « Maître des circuits ».', 300, 9, 6, 'elite_route gamepads', '', 'elite_circuit*4', 'maitre_circuits', 0xFFD36B)
# ---------------- petrochimie
n('refinery', 'Raffinerie', 'Charbon → goudron. Le début de la chimie.', 120, 5, 8, 'industry', 'refinery', 'coal_block*8 iron_plate*16', col=0x78716C)
n('oil', 'Pétrole', "Seau de pétrole (Immersive Petroleum) → 8 goudrons.", 100, 4, 9, 'refinery', '', 'bucket*4', col=0x44403C)
n('biomass', 'Biomasse', 'Algues séchées, cannes et chair → goudron.', 80, 5, 9, 'refinery', '', 'dried_kelp_block*16', col=0x65A30D)
n('asphalt', 'Asphalte', 'Gravier → 2 blocs d’asphalte (des routes !).', 70, 6, 9, 'refinery', 'asphalt', 'gravel*64', col=0x27272A)
n('chem_plant', 'Usine chimique', '2 goudrons + sable + eau → 2 plastiques.', 160, 6, 8, 'refinery', 'chemical_plant', 'tar*32 glass_bottle*8', col=0xA855F7)
n('rubber', 'Caoutchouc', 'Goudron + boule de slime → 2 caoutchoucs.', 100, 7, 8, 'chem_plant', '', 'slime_ball*16', col=0x9333EA)
n('resins', 'Résines', 'Goudron + poudre d’os → 3 plastiques.', 90, 7, 9, 'chem_plant', '', 'bone_meal*64', col=0x9333EA)
n('fertilizer', 'Engrais chimique', 'Goudron + os → 8 poudres d’os.', 80, 8, 9, 'chem_plant greenhouse', '', 'bone*32', col=0x84CC16)
n('plastic_blocks', 'Blocs de plastique', 'Plastique + colorant → 4 blocs (blanc, noir, rouge, bleu).', 90, 8, 8, 'chem_plant', 'plastic_white plastic_black plastic_red plastic_blue', 'plastic*32', col=0xF43F5E)
n('road_lines', 'Marquage routier', 'Asphalte + colorant → lignes blanches et jaunes.', 70, 6, 10, 'asphalt chem_plant', 'asphalt_line asphalt_line_yellow', 'white_dye*16 yellow_dye*16', col=0xFACC15)
n('title_chem', 'Chimiste', 'Titre REBIRTH+ « Chimiste ».', 250, 9, 8, 'rubber resins plastic_blocks', '', 'plastic*64 rubber*32', 'chimiste', 0xFFD36B)
# ---------------- chaine de montage
n('assembly_line', 'Chaîne de montage', '3 tapis + la machine : bras robotiques (plaques, moteur, processeur).', 300, 9, 4, 'processors logistics', 'assembly_line', 'processor*4 conveyor*16 motor*8', col=0xF97316)
n('frames_line', 'Cadres en série', '4 tiges + 2 plaques + 1 circuit → 4 cadres de machine.', 120, 10, 3, 'assembly_line', '', 'machine_frame*8', col=0xFB923C)
n('motors_line', 'Moteurs en série', '2 tiges + 2 fils + caoutchouc → 2 moteurs.', 140, 10, 4, 'assembly_line rubber', '', 'motor*8 rubber*16', col=0xFB923C)
n('coils_line', 'Bobines en série', 'Tige + 4 fils + caoutchouc → 2 bobines.', 120, 10, 5, 'assembly_line rubber', '', 'copper_coil*8', col=0xFB923C)
n('cables_line', 'Câbles en série', '4 fils + caoutchouc + tige → 16 câbles.', 100, 11, 3, 'motors_line', '', 'cable*32', col=0xEA580C)
n('belts_line', 'Tapis en série', '2 caoutchoucs + 2 tiges + moteur → 8 tapis roulants.', 100, 11, 4, 'motors_line', '', 'conveyor*16', col=0xEA580C)
n('solar_line', 'Panneaux en série', '3 verres + circuit + 2 plaques → 2 panneaux solaires.', 160, 11, 5, 'coils_line solar', '', 'solar_panel*4', col=0xEA580C)
n('battery_line', 'Batteries en série', '2 bobines + 2 blocs de redstone + 4 plastiques → batterie.', 200, 12, 3, 'cables_line storage', '', 'battery*2', col=0xC2410C)
n('modules_line', 'Modules en série', 'Puce + ingrédients → modules de vitesse et d’efficacité.', 350, 12, 4, 'belts_line chips modules', '', 'speed_module*2 efficiency_module*2', col=0xC2410C)
n('cells_line', 'Cellules en série', 'Puce + lumière + blaze → 3 cellules de fusion.', 400, 12, 5, 'solar_line chips fusion', '', 'fusion_cell*8', col=0xC2410C)
n('drone_line', 'Drones en série', 'Bras robotique + processeur + plastique → drone.', 250, 13, 3, 'battery_line drones', '', 'robot_arm*4', col=0x9A3412)
n('teleport_line', 'Téléporteurs en série', '2 puces + 4 perles + bras → 2 téléporteurs.', 500, 13, 4, 'modules_line teleport', '', 'chip*8 ender_pearl*16', col=0x9A3412)
n('title_robot', 'Roboticien', 'Titre REBIRTH+ « Roboticien ».', 400, 13, 5, 'drone_line teleport_line cells_line', '', 'robot_arm*16', 'roboticien', 0xFFD36B)
# ---------------- agriculture
n('greenhouse', 'Serre automatique', 'Une graine dedans : elle pousse et se récolte toute seule.', 120, 1, 3, 'agriculture', 'greenhouse', 'glass*32 bone_meal*64', col=0x4ADE80)
n('grow_lamps', 'Lampes de croissance', 'Une lumière forte au-dessus de la serre : 2× plus vite.', 90, 0, 3, 'greenhouse', '', 'glowstone*16', col=0xFDE047)
n('exotic_crops', 'Cultures exotiques', 'Pousses d’arbres, cannes, cactus, bambou, champignons.', 100, 1, 4, 'greenhouse', '', 'oak_sapling*16 cactus*16', col=0x22C55E)
n('nether_crops', 'Cultures du Nether', 'Verrues et champignons du Nether.', 140, 0, 4, 'exotic_crops', '', 'nether_wart*32', col=0xDC2626)
n('mod_crops', 'Potager des mods', 'Toutes les graines des mods (Farmer’s Delight, Croptopia…).', 100, 0, 5, 'greenhouse', '', 'wheat_seeds*64', col=0x65A30D)
n('title_garden', 'Jardinier high-tech', 'Titre REBIRTH+ « Jardinier high-tech ».', 200, -1, 4, 'nether_crops mod_crops grow_lamps', '', 'hay_block*16', 'jardinier_tech', 0xFFD36B)
# ---------------- loisirs
n('leisure', 'Loisirs', 'Les machines pour s’amuser : feux d’artifice, sono, distributeur, arcade.', 40, 1, -4, 'storage', '', 'gold_ingot*8', col=0xF472B6)
n('confetti', 'Canon à confettis', 'Le lance-feux d’artifice, en mode confettis (papier).', 60, 2, -5, 'leisure', 'firework_launcher', 'paper*32 gunpowder*16', col=0xF43F5E)
n('fw_rockets', 'Fusées programmées', 'Mode fusée : 1 poudre = 1 fusée, colorant = couleur.', 70, 3, -5, 'confetti', '', 'firework_rocket*16', col=0xF43F5E)
n('fw_salvo', 'Salves', 'Mode salve : 5 fusées d’un coup.', 100, 4, -5, 'fw_rockets', '', 'gunpowder*64', col=0xE11D48)
n('fw_finale', 'Grand final', 'Mode grand final : 16 fusées en cascade.', 160, 5, -5, 'fw_salvo', '', 'gunpowder*64 glowstone_dust*32', col=0xBE123C)
n('title_fw', 'Artificier', 'Titre REBIRTH+ « Artificier ».', 150, 6, -5, 'fw_finale', '', 'firework_rocket*64', 'artificier', 0xFFD36B)
n('sound', 'Sono', 'Colle un lien (YouTube, MP3…) : tout le monde autour l’entend.', 80, 2, -6, 'leisure', 'sound_system', 'note_block*8 jukebox*1', col=0xE879F9)
n('playlist', 'Playlists', 'Jusqu’à 10 liens à la suite, et le mode aléatoire.', 90, 3, -6, 'sound', '', 'music_disc_cat*1', col=0xD946EF)
n('screens_sync', 'Synchro des écrans', 'La sono envoie le clip aux écrans WaterFrames proches.', 120, 4, -6, 'playlist', '', 'glass_pane*32 redstone*32', col=0xC026D3)
n('big_sound', 'Grande portée', 'La sono s’entend jusqu’à 64 blocs au lieu de 32.', 100, 5, -6, 'playlist', '', 'note_block*16', col=0xA21CAF)
n('title_dj', 'DJ du serveur', 'Titre REBIRTH+ « DJ du serveur ».', 150, 6, -6, 'screens_sync big_sound', '', 'jukebox*2', 'dj', 0xFFD36B)
n('vending', 'Distributeur', 'Snacks contre des pièces REBIRTH+ : cookies, tartes, carottes dorées.', 60, 2, -7, 'leisure', 'vending_machine', 'glass*8 iron_plate*8', col=0xEF4444)
n('vending_drinks', 'Boissons', 'Le distributeur vend aussi des boissons.', 60, 3, -7, 'vending', '', 'glass_bottle*16', col=0xDC2626)
n('vending_delight', 'Plats cuisinés', 'Le distributeur vend des plats des mods Delight.', 90, 4, -7, 'vending_drinks', '', 'bread*32', col=0xB91C1C)
n('arcade', "Borne d'arcade", 'La borne + pack Classique : Snake, Flappy Bloc, Casse-briques.', 80, 2, -8, 'leisure', 'arcade_cabinet', 'glass_pane*8 redstone*16', col=0xFF2E88)
n('arcade2', 'Pack Réflexion', 'Chute de blocs, 2048 et Démineur.', 90, 3, -8, 'arcade', '', 'redstone*32', col=0xFF2E88)
n('arcade3', 'Pack Action', 'Space Raid et Course infinie.', 120, 4, -8, 'arcade2', '', 'redstone_block*8', col=0xFF2E88)
n('title_arcade', "Roi de l'arcade", 'Titre REBIRTH+ « Roi de l’arcade ».', 150, 5, -8, 'arcade3', '', 'gold_block*2', 'roi_arcade', 0xFFD36B)
# ---------------- deco
n('decoration', 'Décoration', 'La déco industrielle et les néons.', 20, -1, 0, 'electricity', '', 'iron_ingot*16', col=0xA78BFA)
n('neon_warm', 'Néons chauds', 'Néons rouge, orange et jaune.', 40, -2, -2, 'decoration', 'neon_red neon_orange neon_yellow', 'glowstone_dust*16', col=0xFB923C)
n('neon_cold', 'Néons froids', 'Néons bleu, ciel et turquoise.', 40, -3, -2, 'neon_warm', 'neon_blue neon_sky neon_teal', 'glowstone_dust*16', col=0x38BDF8)
n('neon_pastel', 'Néons pastel', 'Néons blanc, rose et violet.', 40, -4, -2, 'neon_cold', 'neon_white neon_rose neon_violet', 'glowstone_dust*16', col=0xF9A8D4)
n('neon_vivid', 'Néons vifs', 'Néons vert, pourpre et magenta.', 40, -5, -2, 'neon_pastel', 'neon_green neon_purple neon_magenta', 'glowstone_dust*16', col=0xD946EF)
n('neon_tubes', 'Tubes néon I', 'Des tubes fins à poser dans tous les sens (8 couleurs).', 60, -3, -3, 'neon_warm', ' '.join('neon_tube_' + c for c in ALLN[:8]), 'glass_pane*32 glowstone_dust*16', col=0x22D3EE)
n('neon_tubes2', 'Tubes néon II', 'Les 8 autres couleurs de tubes.', 60, -4, -3, 'neon_tubes neon_vivid', ' '.join('neon_tube_' + c for c in ALLN[8:]), 'glass_pane*32 glowstone_dust*16', col=0xF472B6)
n('title_neon', 'Roi du néon', 'Titre REBIRTH+ « Roi du néon ».', 120, -5, -3, 'neon_tubes2', '', 'glowstone*16', 'roi_neon', 0xFFD36B)
n('ind_grate', 'Grilles et passerelles', 'Grille métallique et passerelle (dalle ajourée).', 40, -2, 0, 'decoration', 'metal_grate catwalk', 'iron_bars*16', col=0x94A3B8)
n('ind_sheets', 'Tôles', 'Tôle d’acier, tôle rouillée et plaque rivetée.', 40, -3, 0, 'ind_grate', 'steel_sheet rusty_sheet riveted_plate', 'iron_plate*16', col=0x64748B)
n('ind_signal', 'Signalisation', 'Bloc danger (rayé) et bloc d’aération.', 40, -4, 0, 'ind_sheets', 'hazard_block vent_block', 'yellow_dye*8 black_dye*8', col=0xFACC15)
n('ind_scaffold', 'Échafaudages', 'Cadre d’échafaudage en acier.', 40, -5, 0, 'ind_signal', 'scaffold_frame', 'iron_rod*16', col=0x78716C)
n('ind_beams', 'Poutres et tuyaux', 'Poutre industrielle et tuyau de déco.', 50, -2, 1, 'decoration', 'industrial_beam deco_pipe', 'iron_rod*16', col=0x475569)
n('ind_light', 'Éclairage industriel', 'Lampe cage et panneau LED.', 60, -3, 1, 'ind_beams', 'cage_lamp led_panel', 'glowstone*8', col=0xFDE047)
n('ind_glass', 'Verre renforcé', 'Un verre solide qui résiste aux explosions.', 60, -4, 1, 'ind_light', 'reinforced_glass', 'glass*32 iron_rod*8', col=0x7DD3FC)
n('title_designer', 'Designer industriel', 'Titre REBIRTH+ « Designer industriel ».', 150, -6, 0, 'ind_scaffold ind_glass', '', 'iron_block*8', 'designer', 0xFFD36B)
n('skin_gold', 'Peinture dorée', 'Kit de peinture « Doré » pour tes machines.', 80, -2, 2, 'decoration', '', 'gold_ingot*16', col=0xFFD36B)
n('skin_carbon', 'Peinture carbone', 'Kit de peinture « Carbone ».', 80, -3, 2, 'skin_gold', '', 'coal_block*8', col=0x5A5F6E)
n('skin_retro', 'Peinture rétro', 'Kit de peinture « Rétro ».', 80, -4, 2, 'skin_carbon', '', 'brown_dye*16', col=0xD8B48A)
n('skin_ice', 'Peinture glace', 'Kit de peinture « Glace ».', 80, -5, 2, 'skin_retro', '', 'packed_ice*16', col=0xA8E6FF)
n('skin_rose', 'Peinture rose bonbon', 'Kit de peinture « Rose bonbon ».', 80, -6, 2, 'skin_ice', '', 'pink_dye*16', col=0xFF9EC8)
n('title_style', 'Styliste', 'Titre REBIRTH+ « Styliste ».', 150, -6, 3, 'skin_rose', '', 'diamond*4', 'styliste', 0xFFD36B)

TECHI = {'iron_plate','copper_plate','gold_plate','motor','circuit','iron_rod','copper_rod','gold_rod','copper_wire','gold_wire','circuit_board','processor','chip',
         'tar','plastic','rubber','robot_arm','machine_frame','copper_coil','cable','conveyor','solar_panel','battery','speed_module','efficiency_module','fusion_cell','elite_circuit'}
def J(s): return '"' + s.replace('\\', '\\\\').replace('"', '\\"') + '"'
ids = set()
out = []
for (i, name, desc, pts, x, y, req, unl, items, title, col) in N:
    assert i not in ids, i
    ids.add(i)
    its = []
    for it in items:
        k, c = it.split('*')
        its.append(('rebirthtech:' if k in TECHI else 'minecraft:') + k + '*' + c)
    out.append(f'        w({J(i)}, {J(name)}, {J(desc)}, {pts}, {x}, {y}, s({", ".join(J(r) for r in req)}), s({", ".join(J(u) for u in unl)}), s({", ".join(J(t) for t in its)}), {J(title)}, 0xFF{col:06X});')
code = '\n'.join(out)
f = '/home/claude/rebirth-tech/src/main/java/rebirth/tech/Research.java'
src = open(f, encoding='utf-8').read()
start = src.index('        // ---------------- v9 GENERE')  if '// ---------------- v9 GENERE' in src else None
if start is not None:
    end = src.index('        // ---------------- fin v9', start)
    src = src[:start] + '        // ---------------- v9 GENERE (tools/gen_web.py)\n' + code + '\n' + src[end:]
else:
    anchor = '    }\n\n    private Research() {}'
    src = src.replace(anchor, '        // ---------------- v9 GENERE (tools/gen_web.py)\n' + code + '\n        // ---------------- fin v9\n' + anchor, 1)
open(f, 'w', encoding='utf-8').write(src)
# verification : tous les requis existent
old = set(re.findall(r'n\("([a-z_0-9]+)"', src))
allids = old | ids
for (i, *_r) in N:
    for r in _r[5]:
        assert r in allids, (i, r)
pos = {}
for (i, name, desc, pts, x, y, *rest) in N: 
    assert (x, y) not in pos, (i, pos.get((x, y)))
    pos[(x, y)] = i
print(len(N), 'recherches v9 ;', len(allids), 'au total')
