package rebirth.tech;

import java.util.*;

/** L'arbre de recherche : chaque noeud debloque des blocs ou des bonus. */
public final class Research {
    public record Node(String id, String name, String desc, int cost, int x, int y, List<String> requires, List<String> unlocks, int color,
                       List<String> items, String title) {
        Node(String id, String name, String desc, int cost, int x, int y, List<String> requires, List<String> unlocks, int color) {
            this(id, name, desc, cost, x, y, requires, unlocks, color, List.of(), "");
        }
    }

    public static final Map<String, Node> NODES = new LinkedHashMap<>();
    /** id de bloc -> noeud qui le debloque */
    public static final Map<String, String> BLOCK_NODE = new HashMap<>();

    private static void n(String id, String name, String desc, int cost, int x, int y, String[] req, String[] unlocks, int color) {
        NODES.put(id, new Node(id, name, desc, cost, x, y, List.of(req), List.of(unlocks), color));
        for (String b : unlocks) BLOCK_NODE.put(b, id);
    }

    private static final String[] NONE = {};

    /** v9 : recherche de la grande toile (points + objets a livrer + titre REBIRTH+ eventuel) */
    private static void w(String id, String name, String desc, int cost, int x, int y, String[] req, String[] unlocks, String[] items, String title, int color) {
        NODES.put(id, new Node(id, name, desc, cost, x, y, List.of(req), List.of(unlocks), color, List.of(items), title));
        for (String b : unlocks) BLOCK_NODE.put(b, id);
    }

    private static String[] s(String... a) { return a; }

    /** "mod:objet*nombre" -> {id, nombre} */
    public static String[] cost(String c) {
        int k = c.lastIndexOf('*');
        return k < 0 ? new String[]{c, "1"} : new String[]{c.substring(0, k), c.substring(k + 1)};
    }

    static {
        n("electricity", "Électricité", "Les bases : produire et transporter l'énergie.", 0, 0, 0, NONE,
                new String[]{"combustion_generator", "cable", "machine_frame"}, 0xFFFF8A2B);
        n("storage", "Stockage", "Garde ton énergie pour plus tard.", 10, 1, -1, new String[]{"electricity"}, new String[]{"battery"}, 0xFF34D399);
        n("crushing", "Broyage", "Broie les minerais : x2 minerais bruts.", 15, 1, 0, new String[]{"electricity"}, new String[]{"crusher"}, 0xFF9CA3AF);
        n("research", "Laboratoire", "Une station qui produit des points de recherche.", 0, 1, 1, new String[]{"electricity"}, new String[]{"research_station"}, 0xFFA78BFA);
        n("solar", "Énergie solaire", "De l'énergie gratuite le jour.", 25, 2, -2, new String[]{"storage"}, new String[]{"solar_panel"}, 0xFFFFD34D);
        n("smelting", "Fonderie", "Cuisson électrique rapide.", 25, 2, 0, new String[]{"crushing"}, new String[]{"foundry"}, 0xFFFB923C);
        n("logistics", "Logistique", "Tuyaux, extracteurs et tapis roulants.", 30, 2, 1, new String[]{"crushing"}, new String[]{"item_pipe", "extractor", "conveyor"}, 0xFF60A5FA);
        n("washing", "Lavage", "Minerais bruts → concentrés : x4 au total !", 45, 3, 0, new String[]{"smelting"}, new String[]{"washer"}, 0xFF38BDF8);
        n("geothermal", "Géothermie", "L'énergie de la lave.", 50, 3, -2, new String[]{"solar"}, new String[]{"geothermal_generator"}, 0xFFFF5A1F);
        n("speed1", "Optimisation I", "Toutes tes machines vont 25 % plus vite.", 60, 3, -1, new String[]{"smelting"}, NONE, 0xFFF472B6);
        n("agriculture", "Agriculture", "Une ferme qui récolte et replante seule.", 60, 3, 2, new String[]{"logistics"}, new String[]{"farm"}, 0xFF4ADE80);
        n("efficiency", "Rendement", "Tes machines consomment 25 % d'énergie en moins.", 90, 4, -1, new String[]{"speed1"}, NONE, 0xFF2DD4BF);
        n("advanced_power", "Haute tension", "Solaire avancé et câbles renforcés.", 100, 4, -2, new String[]{"geothermal", "storage"}, new String[]{"solar_panel_advanced", "reinforced_cable"}, 0xFFFFB020);
        n("drilling", "Forage", "Une foreuse qui creuse toute une zone.", 120, 4, 1, new String[]{"washing", "logistics"}, new String[]{"quarry"}, 0xFFF59E0B);
        n("generation", "Surcharge", "Tes générateurs produisent 25 % de plus.", 120, 5, -2, new String[]{"advanced_power"}, NONE, 0xFFEF4444);
        n("assembly", "Assemblage", "Multibloc 3×3×3 : composants de fin de jeu.", 180, 5, 0, new String[]{"advanced_power", "drilling"}, new String[]{"assembler_controller", "assembler_casing"}, 0xFF22D3EE);
        n("speed2", "Optimisation II", "Encore +50 % de vitesse pour toutes tes machines.", 220, 6, -1, new String[]{"assembly", "efficiency"}, NONE, 0xFFEC4899);
        n("fusion", "Fusion", "Le réacteur à fusion 5×5×5 : 2 500 RF/t.", 400, 6, 0, new String[]{"assembly"}, new String[]{"fusion_controller", "fusion_casing", "fusion_glass", "fusion_core"}, 0xFFC14DFF);
        n("mastery", "Ma\u00eetrise REBIRTH", "+50 % de production d'\u00e9nergie.", 600, 7, 0, new String[]{"fusion", "speed2"}, NONE, 0xFFFFFFFF);
        // ---------------- v2
        n("magma", "Magmatique", "Un g\u00e9n\u00e9rateur qui br\u00fble le Nether : 120 RF/t.", 70, 4, -3, new String[]{"geothermal"}, new String[]{"magma_generator"}, 0xFFE2531F);
        n("recycling", "Recyclage", "D\u00e9monte les objets en ressources.", 60, 4, 2, new String[]{"logistics", "smelting"}, new String[]{"recycler"}, 0xFF84CC16);
        n("mobfarm", "\u00c2mes", "Capture l'\u00e2me d'un monstre et g\u00e9n\u00e8re son butin.", 160, 4, 3, new String[]{"agriculture"}, new String[]{"mob_farm"}, 0xFFDC2626);
        n("digital", "Stockage num\u00e9rique", "Un terminal qui voit tous tes coffres reli\u00e9s.", 140, 5, 2, new String[]{"recycling"}, new String[]{"storage_terminal"}, 0xFF22D3EE);
        n("modules", "Modules", "Modules de vitesse, d'efficacit\u00e9 et de rendement.", 200, 6, -2, new String[]{"assembly", "generation"}, NONE, 0xFFFACC15);
        n("tools", "Outillage \u00e9lectrique", "Station de recharge, foreuse 3\u00d73 et tron\u00e7onneuse.", 150, 6, 1, new String[]{"assembly", "drilling"}, new String[]{"charger"}, 0xFF34D399);
        n("teleport", "T\u00e9l\u00e9portation", "Des pads reli\u00e9s entre eux, m\u00eame entre dimensions.", 250, 6, 2, new String[]{"assembly", "digital"}, new String[]{"teleporter"}, 0xFF60A5FA);
        n("tesla", "Tesla", "Une tour qui envoie l'\u00e9nergie sans fil (32 blocs).", 450, 7, -2, new String[]{"modules", "fusion"}, new String[]{"tesla_tower"}, 0xFF7DD3FC);
        n("antimatter", "Antimati\u00e8re", "Multibloc 7\u00d77\u00d77 : 20 000 RF/t. Le sommet de l'\u00e9nergie.", 1500, 8, -1, new String[]{"mastery", "tesla"}, new String[]{"antimatter_controller", "antimatter_casing", "antimatter_glass", "antimatter_core"}, 0xFFFF2E88);
        // ---------------- v3 (bloc 6)
        n("renewables", "Renouvelables", "\u00c9olienne, turbine hydraulique et solaire flottant.", 40, 2, -3, new String[]{"storage"},
                new String[]{"wind_turbine", "hydro_turbine", "floating_solar"}, 0xFF7DD3FC);
        n("mass_storage", "Stockage de masse", "La batterie g\u00e9ante : multibloc 3\u00d73\u00d73, 50 M RF.", 150, 5, -3, new String[]{"advanced_power", "renewables"},
                new String[]{"giant_battery", "battery_casing"}, 0xFF10B981);
        n("superconductor", "Supraconducteurs", "C\u00e2ble supraconducteur et c\u00e2bles a\u00e9riens.", 220, 6, -3, new String[]{"mass_storage"},
                new String[]{"superconductor_cable", "cable_connector"}, 0xFFA855F7);
        n("workshop", "Atelier", "Presse \u00e0 plaques et scierie \u00e9lectrique.", 35, 2, 2, new String[]{"logistics"}, new String[]{"plate_press", "sawmill"}, 0xFF94A3B8);
        n("automation", "Automatisation", "Trieur, aspirateur d'objets et ascenseur.", 70, 2, 3, new String[]{"logistics"}, new String[]{"sorter", "item_vacuum", "elevator"}, 0xFF60A5FA);
        n("drones", "Drones", "Le drone de livraison entre deux pads.", 160, 3, 3, new String[]{"automation", "workshop"}, new String[]{"drone_pad"}, 0xFFFACC15);
        n("separation", "S\u00e9paration", "La centrifugeuse.", 80, 3, 4, new String[]{"washing", "workshop"}, new String[]{"centrifuge"}, 0xFFF472B6);
        n("printing", "Impression 3D", "L'imprimante 3D de d\u00e9co.", 120, 4, 4, new String[]{"separation"}, new String[]{"printer_3d"}, 0xFFFB7185);
        // ---------------- v7
        n("industry", "Industrie", "Compacteur, four \u00e0 arc et malaxeur.", 60, 3, 1, new String[]{"workshop", "smelting"},
                new String[]{"compactor", "arc_furnace", "mixer"}, 0xFF38BDF8);
        // ---------------- v9 GENERE (tools/gen_web.py)
        w("rolling", "Laminage", "Le laminoir : 1 lingot de fer → 2 tiges de fer.", 60, 1, 5, s("workshop"), s("rolling_mill"), s("rebirthtech:iron_plate*16", "rebirthtech:motor*2"), "", 0xFF94A3B8);
        w("copper_rods", "Tiges de cuivre", "Le laminoir sait faire des tiges de cuivre.", 40, 2, 5, s("rolling"), s(), s("minecraft:copper_ingot*32"), "", 0xFFF59E0B);
        w("gold_rods", "Tiges d'or", "Le laminoir sait faire des tiges d'or.", 70, 3, 5, s("copper_rods"), s(), s("minecraft:gold_ingot*16"), "", 0xFFFACC15);
        w("steel_shaping", "Acier façonné", "Bloc d'acier au laminoir, escaliers, dalles et barrières en acier.", 90, 1, 6, s("rolling"), s("steel_block", "steel_stairs", "steel_slab", "metal_fence"), s("minecraft:iron_block*4"), "", 0xFF64748B);
        w("drawing", "Tréfilage", "La tréfilerie : 1 tige de cuivre → 3 fils de cuivre.", 70, 2, 6, s("copper_rods"), s("wire_drawer"), s("rebirthtech:iron_rod*16", "rebirthtech:motor*2"), "", 0xFFF59E0B);
        w("gold_wire", "Fil d'or", "La tréfilerie fait du fil d'or (processeurs).", 90, 3, 6, s("drawing", "gold_rods"), s(), s("rebirthtech:gold_rod*8"), "", 0xFFFACC15);
        w("fencing", "Grillages", "Tige de fer → 4 barreaux, pépites → chaîne.", 50, 2, 7, s("drawing"), s(), s("rebirthtech:iron_rod*16"), "", 0xFF94A3B8);
        w("title_metal", "Métallurgiste", "Titre REBIRTH+ « Métallurgiste ».", 150, 4, 6, s("gold_wire", "steel_shaping", "fencing"), s(), s("minecraft:iron_block*8", "minecraft:gold_block*2"), "metallurgiste", 0xFFFFD36B);
        w("circuit_factory", "Usine de circuits", "Plaque de cuivre + 2 fils → 2 plaques de circuit.", 120, 5, 5, s("drawing", "industry"), s("circuit_factory"), s("rebirthtech:circuit*8", "rebirthtech:copper_wire*32"), "", 0xFF22C55E);
        w("cheap_circuits", "Circuits en série", "Plaque de circuit + 2 redstone → 3 circuits.", 80, 5, 6, s("circuit_factory"), s(), s("minecraft:redstone*64"), "", 0xFF22C55E);
        w("processors", "Processeurs", "2 plaques de circuit + 2 fils d'or → 1 processeur.", 160, 6, 5, s("circuit_factory", "gold_wire"), s(), s("rebirthtech:circuit_board*16", "rebirthtech:gold_wire*16"), "", 0xFF16A34A);
        w("adv_route", "Circuits avancés en usine", "Processeur + 2 circuits → 2 circuits avancés.", 180, 7, 5, s("processors"), s(), s("rebirthtech:processor*4"), "", 0xFF16A34A);
        w("gamepads", "Manettes", "Plastique + circuit → manette de console.", 60, 6, 6, s("circuit_factory", "chem_plant"), s(), s("rebirthtech:plastic*16"), "", 0xFF22D3EE);
        w("chips", "Puces", "Processeur + 2 plastiques → 1 puce.", 260, 7, 6, s("processors", "chem_plant"), s(), s("rebirthtech:processor*8", "rebirthtech:plastic*32"), "", 0xFF15803D);
        w("elite_route", "Circuits d'élite en usine", "2 puces + 1 diamant → 1 circuit d’élite.", 400, 8, 6, s("chips", "adv_route"), s(), s("rebirthtech:chip*8", "minecraft:diamond*8"), "", 0xFF15803D);
        w("title_circuits", "Maître des circuits", "Titre REBIRTH+ « Maître des circuits ».", 300, 9, 6, s("elite_route", "gamepads"), s(), s("rebirthtech:elite_circuit*4"), "maitre_circuits", 0xFFFFD36B);
        w("refinery", "Raffinerie", "Charbon → goudron. Le début de la chimie.", 120, 5, 8, s("industry"), s("refinery"), s("minecraft:coal_block*8", "rebirthtech:iron_plate*16"), "", 0xFF78716C);
        w("oil", "Pétrole", "Seau de pétrole (Immersive Petroleum) → 8 goudrons.", 100, 4, 9, s("refinery"), s(), s("minecraft:bucket*4"), "", 0xFF44403C);
        w("biomass", "Biomasse", "Algues séchées, cannes et chair → goudron.", 80, 5, 9, s("refinery"), s(), s("minecraft:dried_kelp_block*16"), "", 0xFF65A30D);
        w("asphalt", "Asphalte", "Gravier → 2 blocs d’asphalte (des routes !).", 70, 6, 9, s("refinery"), s("asphalt"), s("minecraft:gravel*64"), "", 0xFF27272A);
        w("chem_plant", "Usine chimique", "2 goudrons + sable + eau → 2 plastiques.", 160, 6, 8, s("refinery"), s("chemical_plant"), s("rebirthtech:tar*32", "minecraft:glass_bottle*8"), "", 0xFFA855F7);
        w("rubber", "Caoutchouc", "Goudron + boule de slime → 2 caoutchoucs.", 100, 7, 8, s("chem_plant"), s(), s("minecraft:slime_ball*16"), "", 0xFF9333EA);
        w("resins", "Résines", "Goudron + poudre d’os → 3 plastiques.", 90, 7, 9, s("chem_plant"), s(), s("minecraft:bone_meal*64"), "", 0xFF9333EA);
        w("fertilizer", "Engrais chimique", "Goudron + os → 8 poudres d’os.", 80, 8, 9, s("chem_plant", "greenhouse"), s(), s("minecraft:bone*32"), "", 0xFF84CC16);
        w("plastic_blocks", "Blocs de plastique", "Plastique + colorant → 4 blocs (blanc, noir, rouge, bleu).", 90, 8, 8, s("chem_plant"), s("plastic_white", "plastic_black", "plastic_red", "plastic_blue"), s("rebirthtech:plastic*32"), "", 0xFFF43F5E);
        w("road_lines", "Marquage routier", "Asphalte + colorant → lignes blanches et jaunes.", 70, 6, 10, s("asphalt", "chem_plant"), s("asphalt_line", "asphalt_line_yellow"), s("minecraft:white_dye*16", "minecraft:yellow_dye*16"), "", 0xFFFACC15);
        w("title_chem", "Chimiste", "Titre REBIRTH+ « Chimiste ».", 250, 9, 8, s("rubber", "resins", "plastic_blocks"), s(), s("rebirthtech:plastic*64", "rebirthtech:rubber*32"), "chimiste", 0xFFFFD36B);
        w("assembly_line", "Chaîne de montage", "3 tapis + la machine : bras robotiques (plaques, moteur, processeur).", 300, 9, 4, s("processors", "logistics"), s("assembly_line"), s("rebirthtech:processor*4", "rebirthtech:conveyor*16", "rebirthtech:motor*8"), "", 0xFFF97316);
        w("frames_line", "Cadres en série", "4 tiges + 2 plaques + 1 circuit → 4 cadres de machine.", 120, 10, 3, s("assembly_line"), s(), s("rebirthtech:machine_frame*8"), "", 0xFFFB923C);
        w("motors_line", "Moteurs en série", "2 tiges + 2 fils + caoutchouc → 2 moteurs.", 140, 10, 4, s("assembly_line", "rubber"), s(), s("rebirthtech:motor*8", "rebirthtech:rubber*16"), "", 0xFFFB923C);
        w("coils_line", "Bobines en série", "Tige + 4 fils + caoutchouc → 2 bobines.", 120, 10, 5, s("assembly_line", "rubber"), s(), s("rebirthtech:copper_coil*8"), "", 0xFFFB923C);
        w("cables_line", "Câbles en série", "4 fils + caoutchouc + tige → 16 câbles.", 100, 11, 3, s("motors_line"), s(), s("rebirthtech:cable*32"), "", 0xFFEA580C);
        w("belts_line", "Tapis en série", "2 caoutchoucs + 2 tiges + moteur → 8 tapis roulants.", 100, 11, 4, s("motors_line"), s(), s("rebirthtech:conveyor*16"), "", 0xFFEA580C);
        w("solar_line", "Panneaux en série", "3 verres + circuit + 2 plaques → 2 panneaux solaires.", 160, 11, 5, s("coils_line", "solar"), s(), s("rebirthtech:solar_panel*4"), "", 0xFFEA580C);
        w("battery_line", "Batteries en série", "2 bobines + 2 blocs de redstone + 4 plastiques → batterie.", 200, 12, 3, s("cables_line", "storage"), s(), s("rebirthtech:battery*2"), "", 0xFFC2410C);
        w("modules_line", "Modules en série", "Puce + ingrédients → modules de vitesse et d’efficacité.", 350, 12, 4, s("belts_line", "chips", "modules"), s(), s("rebirthtech:speed_module*2", "rebirthtech:efficiency_module*2"), "", 0xFFC2410C);
        w("cells_line", "Cellules en série", "Puce + lumière + blaze → 3 cellules de fusion.", 400, 12, 5, s("solar_line", "chips", "fusion"), s(), s("rebirthtech:fusion_cell*8"), "", 0xFFC2410C);
        w("drone_line", "Drones en série", "Bras robotique + processeur + plastique → drone.", 250, 13, 3, s("battery_line", "drones"), s(), s("rebirthtech:robot_arm*4"), "", 0xFF9A3412);
        w("teleport_line", "Téléporteurs en série", "2 puces + 4 perles + bras → 2 téléporteurs.", 500, 13, 4, s("modules_line", "teleport"), s(), s("rebirthtech:chip*8", "minecraft:ender_pearl*16"), "", 0xFF9A3412);
        w("title_robot", "Roboticien", "Titre REBIRTH+ « Roboticien ».", 400, 13, 5, s("drone_line", "teleport_line", "cells_line"), s(), s("rebirthtech:robot_arm*16"), "roboticien", 0xFFFFD36B);
        w("greenhouse", "Serre automatique", "Une graine dedans : elle pousse et se récolte toute seule.", 120, 1, 3, s("agriculture"), s("greenhouse"), s("minecraft:glass*32", "minecraft:bone_meal*64"), "", 0xFF4ADE80);
        w("grow_lamps", "Lampes de croissance", "Une lumière forte au-dessus de la serre : 2× plus vite.", 90, 0, 3, s("greenhouse"), s(), s("minecraft:glowstone*16"), "", 0xFFFDE047);
        w("exotic_crops", "Cultures exotiques", "Pousses d’arbres, cannes, cactus, bambou, champignons.", 100, 1, 4, s("greenhouse"), s(), s("minecraft:oak_sapling*16", "minecraft:cactus*16"), "", 0xFF22C55E);
        w("nether_crops", "Cultures du Nether", "Verrues et champignons du Nether.", 140, 0, 4, s("exotic_crops"), s(), s("minecraft:nether_wart*32"), "", 0xFFDC2626);
        w("mod_crops", "Potager des mods", "Toutes les graines des mods (Farmer’s Delight, Croptopia…).", 100, 0, 5, s("greenhouse"), s(), s("minecraft:wheat_seeds*64"), "", 0xFF65A30D);
        w("title_garden", "Jardinier high-tech", "Titre REBIRTH+ « Jardinier high-tech ».", 200, -1, 4, s("nether_crops", "mod_crops", "grow_lamps"), s(), s("minecraft:hay_block*16"), "jardinier_tech", 0xFFFFD36B);
        w("leisure", "Loisirs", "Les machines pour s’amuser : feux d’artifice, sono, distributeur, arcade.", 40, 1, -4, s("storage"), s(), s("minecraft:gold_ingot*8"), "", 0xFFF472B6);
        w("confetti", "Canon à confettis", "Le lance-feux d’artifice, en mode confettis (papier).", 60, 2, -5, s("leisure"), s("firework_launcher"), s("minecraft:paper*32", "minecraft:gunpowder*16"), "", 0xFFF43F5E);
        w("fw_rockets", "Fusées programmées", "Mode fusée : 1 poudre = 1 fusée, colorant = couleur.", 70, 3, -5, s("confetti"), s(), s("minecraft:firework_rocket*16"), "", 0xFFF43F5E);
        w("fw_salvo", "Salves", "Mode salve : 5 fusées d’un coup.", 100, 4, -5, s("fw_rockets"), s(), s("minecraft:gunpowder*64"), "", 0xFFE11D48);
        w("fw_finale", "Grand final", "Mode grand final : 16 fusées en cascade.", 160, 5, -5, s("fw_salvo"), s(), s("minecraft:gunpowder*64", "minecraft:glowstone_dust*32"), "", 0xFFBE123C);
        w("title_fw", "Artificier", "Titre REBIRTH+ « Artificier ».", 150, 6, -5, s("fw_finale"), s(), s("minecraft:firework_rocket*64"), "artificier", 0xFFFFD36B);
        w("sound", "Sono", "Colle un lien (YouTube, MP3…) : tout le monde autour l’entend.", 80, 2, -6, s("leisure"), s("sound_system"), s("minecraft:note_block*8", "minecraft:jukebox*1"), "", 0xFFE879F9);
        w("playlist", "Playlists", "Jusqu’à 10 liens à la suite, et le mode aléatoire.", 90, 3, -6, s("sound"), s(), s("minecraft:music_disc_cat*1"), "", 0xFFD946EF);
        w("screens_sync", "Synchro des écrans", "La sono envoie le clip aux écrans WaterFrames proches.", 120, 4, -6, s("playlist"), s(), s("minecraft:glass_pane*32", "minecraft:redstone*32"), "", 0xFFC026D3);
        w("big_sound", "Grande portée", "La sono s’entend jusqu’à 64 blocs au lieu de 32.", 100, 5, -6, s("playlist"), s(), s("minecraft:note_block*16"), "", 0xFFA21CAF);
        w("title_dj", "DJ du serveur", "Titre REBIRTH+ « DJ du serveur ».", 150, 6, -6, s("screens_sync", "big_sound"), s(), s("minecraft:jukebox*2"), "dj", 0xFFFFD36B);
        w("vending", "Distributeur", "Snacks contre des pièces REBIRTH+ : cookies, tartes, carottes dorées.", 60, 2, -7, s("leisure"), s("vending_machine"), s("minecraft:glass*8", "rebirthtech:iron_plate*8"), "", 0xFFEF4444);
        w("vending_drinks", "Boissons", "Le distributeur vend aussi des boissons.", 60, 3, -7, s("vending"), s(), s("minecraft:glass_bottle*16"), "", 0xFFDC2626);
        w("vending_delight", "Plats cuisinés", "Le distributeur vend des plats des mods Delight.", 90, 4, -7, s("vending_drinks"), s(), s("minecraft:bread*32"), "", 0xFFB91C1C);
        w("arcade", "Borne d'arcade", "La borne + pack Classique : Snake, Flappy Bloc, Casse-briques.", 80, 2, -8, s("leisure"), s("arcade_cabinet"), s("minecraft:glass_pane*8", "minecraft:redstone*16"), "", 0xFFFF2E88);
        w("arcade2", "Pack Réflexion", "Chute de blocs, 2048 et Démineur.", 90, 3, -8, s("arcade"), s(), s("minecraft:redstone*32"), "", 0xFFFF2E88);
        w("arcade3", "Pack Action", "Space Raid et Course infinie.", 120, 4, -8, s("arcade2"), s(), s("minecraft:redstone_block*8"), "", 0xFFFF2E88);
        w("title_arcade", "Roi de l'arcade", "Titre REBIRTH+ « Roi de l’arcade ».", 150, 5, -8, s("arcade3"), s(), s("minecraft:gold_block*2"), "roi_arcade", 0xFFFFD36B);
        w("decoration", "Décoration", "La déco industrielle et les néons.", 20, -1, 0, s("electricity"), s(), s("minecraft:iron_ingot*16"), "", 0xFFA78BFA);
        w("neon_warm", "Néons chauds", "Néons rouge, orange et jaune.", 40, -2, -2, s("decoration"), s("neon_red", "neon_orange", "neon_yellow"), s("minecraft:glowstone_dust*16"), "", 0xFFFB923C);
        w("neon_cold", "Néons froids", "Néons bleu, ciel et turquoise.", 40, -3, -2, s("neon_warm"), s("neon_blue", "neon_sky", "neon_teal"), s("minecraft:glowstone_dust*16"), "", 0xFF38BDF8);
        w("neon_pastel", "Néons pastel", "Néons blanc, rose et violet.", 40, -4, -2, s("neon_cold"), s("neon_white", "neon_rose", "neon_violet"), s("minecraft:glowstone_dust*16"), "", 0xFFF9A8D4);
        w("neon_vivid", "Néons vifs", "Néons vert, pourpre et magenta.", 40, -5, -2, s("neon_pastel"), s("neon_green", "neon_purple", "neon_magenta"), s("minecraft:glowstone_dust*16"), "", 0xFFD946EF);
        w("neon_tubes", "Tubes néon I", "Des tubes fins à poser dans tous les sens (8 couleurs).", 60, -3, -3, s("neon_warm"), s("neon_tube_cyan", "neon_tube_pink", "neon_tube_lime", "neon_tube_amber", "neon_tube_white", "neon_tube_red", "neon_tube_orange", "neon_tube_yellow"), s("minecraft:glass_pane*32", "minecraft:glowstone_dust*16"), "", 0xFF22D3EE);
        w("neon_tubes2", "Tubes néon II", "Les 8 autres couleurs de tubes.", 60, -4, -3, s("neon_tubes", "neon_vivid"), s("neon_tube_green", "neon_tube_blue", "neon_tube_sky", "neon_tube_teal", "neon_tube_purple", "neon_tube_magenta", "neon_tube_rose", "neon_tube_violet"), s("minecraft:glass_pane*32", "minecraft:glowstone_dust*16"), "", 0xFFF472B6);
        w("title_neon", "Roi du néon", "Titre REBIRTH+ « Roi du néon ».", 120, -5, -3, s("neon_tubes2"), s(), s("minecraft:glowstone*16"), "roi_neon", 0xFFFFD36B);
        w("ind_grate", "Grilles et passerelles", "Grille métallique et passerelle (dalle ajourée).", 40, -2, 0, s("decoration"), s("metal_grate", "catwalk"), s("minecraft:iron_bars*16"), "", 0xFF94A3B8);
        w("ind_sheets", "Tôles", "Tôle d’acier, tôle rouillée et plaque rivetée.", 40, -3, 0, s("ind_grate"), s("steel_sheet", "rusty_sheet", "riveted_plate"), s("rebirthtech:iron_plate*16"), "", 0xFF64748B);
        w("ind_signal", "Signalisation", "Bloc danger (rayé) et bloc d’aération.", 40, -4, 0, s("ind_sheets"), s("hazard_block", "vent_block"), s("minecraft:yellow_dye*8", "minecraft:black_dye*8"), "", 0xFFFACC15);
        w("ind_scaffold", "Échafaudages", "Cadre d’échafaudage en acier.", 40, -5, 0, s("ind_signal"), s("scaffold_frame"), s("rebirthtech:iron_rod*16"), "", 0xFF78716C);
        w("ind_beams", "Poutres et tuyaux", "Poutre industrielle et tuyau de déco.", 50, -2, 1, s("decoration"), s("industrial_beam", "deco_pipe"), s("rebirthtech:iron_rod*16"), "", 0xFF475569);
        w("ind_light", "Éclairage industriel", "Lampe cage et panneau LED.", 60, -3, 1, s("ind_beams"), s("cage_lamp", "led_panel"), s("minecraft:glowstone*8"), "", 0xFFFDE047);
        w("ind_glass", "Verre renforcé", "Un verre solide qui résiste aux explosions.", 60, -4, 1, s("ind_light"), s("reinforced_glass"), s("minecraft:glass*32", "rebirthtech:iron_rod*8"), "", 0xFF7DD3FC);
        w("title_designer", "Designer industriel", "Titre REBIRTH+ « Designer industriel ».", 150, -6, 0, s("ind_scaffold", "ind_glass"), s(), s("minecraft:iron_block*8"), "designer", 0xFFFFD36B);
        w("skin_gold", "Peinture dorée", "Kit de peinture « Doré » pour tes machines.", 80, -2, 2, s("decoration"), s(), s("minecraft:gold_ingot*16"), "", 0xFFFFD36B);
        w("skin_carbon", "Peinture carbone", "Kit de peinture « Carbone ».", 80, -3, 2, s("skin_gold"), s(), s("minecraft:coal_block*8"), "", 0xFF5A5F6E);
        w("skin_retro", "Peinture rétro", "Kit de peinture « Rétro ».", 80, -4, 2, s("skin_carbon"), s(), s("minecraft:brown_dye*16"), "", 0xFFD8B48A);
        w("skin_ice", "Peinture glace", "Kit de peinture « Glace ».", 80, -5, 2, s("skin_retro"), s(), s("minecraft:packed_ice*16"), "", 0xFFA8E6FF);
        w("skin_rose", "Peinture rose bonbon", "Kit de peinture « Rose bonbon ».", 80, -6, 2, s("skin_ice"), s(), s("minecraft:pink_dye*16"), "", 0xFFFF9EC8);
        w("title_style", "Styliste", "Titre REBIRTH+ « Styliste ».", 150, -6, 3, s("skin_rose"), s(), s("minecraft:diamond*4"), "styliste", 0xFFFFD36B);
        // ---------------- fin v9
    }

    private Research() {}

    public static double speedOf(Set<String> done) { return speed(done); }

    public static double speed(Set<String> done) { return 1 + (done.contains("speed1") ? 0.25 : 0) + (done.contains("speed2") ? 0.5 : 0); }

    public static double cost(Set<String> done) { return done.contains("efficiency") ? 0.75 : 1.0; }

    public static double gen(Set<String> done) { return 1 + (done.contains("generation") ? 0.25 : 0) + (done.contains("mastery") ? 0.5 : 0); }

    public static boolean available(Node n, Set<String> done) {
        return !done.contains(n.id()) && done.containsAll(n.requires());
    }
}
