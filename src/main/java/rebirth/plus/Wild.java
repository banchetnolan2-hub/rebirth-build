package rebirth.plus;

import java.util.LinkedHashMap;
import java.util.Map;

/** Contenu fixe de l'exploration et de la nature : poissons, recompenses, boutiques Explo / Nature. */
public final class Wild {
    private Wild() {}

    // ------------------------------------------------------------------ poissons (nouvelle peche)
    /** ou : river, ocean, fresh (riviere + lac), cold, warm, swamp ; nuit = seulement la nuit ; deep = eau profonde */
    public record Fish(String id, String name, int rarity, int min, int max, String where, boolean night, boolean deep, int c1, int c2) {}

    public static final String[] RARITY = {"Commun", "Peu commun", "Rare", "Épique", "Légendaire"};
    public static final int[] RARITY_COLOR = {0xFFB0B8C8, 0xFF4ADE80, 0xFF60A5FA, 0xFFC084FC, 0xFFFBBF24};
    public static final int[] FIRST_CATCH = {3, 6, 15, 30, 80};

    public static final Map<String, Fish> FISH = new LinkedHashMap<>();

    private static void f(String id, String name, int r, int min, int max, String where, boolean night, boolean deep, int c1, int c2) {
        FISH.put(id, new Fish(id, name, r, min, max, where, night, deep, c1, c2));
    }

    static {
        f("gardon", "Gardon", 0, 10, 25, "fresh", false, false, 0xB8C4CC, 0xD9564A);
        f("perche", "Perche", 0, 15, 40, "fresh", false, false, 0x8FA94A, 0x3B4A1E);
        f("carpe", "Carpe", 0, 25, 80, "fresh", false, false, 0xB08A3E, 0x6B5020);
        f("sardine", "Sardine", 0, 10, 20, "ocean", false, false, 0x9CB8D0, 0x3E5E80);
        f("maquereau", "Maquereau", 0, 20, 45, "ocean", false, false, 0x5E8FB0, 0x1F3A4E);
        f("truite", "Truite arc-en-ciel", 1, 20, 60, "cold", false, false, 0x9FB4A0, 0xE879A6);
        f("brochet", "Brochet", 1, 40, 110, "river", false, false, 0x7C8F4A, 0xD8E0A8);
        f("anguille", "Anguille", 1, 40, 120, "swamp", true, false, 0x4A4A2E, 0x8A8A5A);
        f("bar", "Bar", 1, 30, 90, "ocean", false, false, 0xA8B4BE, 0x5A6672);
        f("poulpe", "Poulpe", 1, 30, 120, "ocean", false, false, 0xD9734A, 0x8A3A20);
        f("clown", "Poisson-clown", 1, 6, 11, "warm", false, false, 0xF97316, 0xFFFFFF);
        f("silure", "Silure", 2, 80, 250, "river", true, true, 0x4A5040, 0x2A2E24);
        f("thon", "Thon rouge", 2, 100, 300, "ocean", false, true, 0x2E4A6E, 0xB8C8D8);
        f("raie", "Raie", 2, 50, 200, "ocean", false, false, 0x8A7A64, 0x4A4030);
        f("omble", "Omble arctique", 2, 25, 70, "cold", false, false, 0x6E7E8E, 0xF47A5A);
        f("espadon", "Espadon", 3, 150, 400, "warm", false, true, 0x3A5E8E, 0xC8D8E8);
        f("lune", "Poisson-lune", 3, 100, 300, "warm", false, false, 0xC8C0B0, 0x8A8070);
        f("lanterne", "Poisson-lanterne", 3, 5, 15, "ocean", true, true, 0x1E1E3A, 0x7DF9FF);
        f("koi", "Carpe koï dorée", 3, 30, 90, "fresh", false, false, 0xFFB020, 0xFFFFFF);
        f("coelacanthe", "Cœlacanthe", 4, 120, 200, "ocean", true, true, 0x3A4E6E, 0xD8E0F0);
        // v9 : 20 especes de plus (grottes, deep dark, champignons, cerisiers, End et biomes des mods)
        f("tanche", "Tanche", 0, 20, 50, "fresh", false, false, 0x6E7B3A, 0xC9A24A);
        f("hareng", "Hareng", 0, 15, 35, "ocean", false, false, 0xA9B8C6, 0x4E6478);
        f("piranha", "Piranha", 2, 15, 35, "warm", false, false, 0x7A8288, 0xE0452F);
        f("esturgeon", "Esturgeon", 3, 100, 350, "river", false, true, 0x5A5446, 0xB8AE96);
        f("requin", "Requin-bouledogue", 3, 150, 340, "warm", false, true, 0x6C7A86, 0xDDE3E8);
        f("aveugle", "Poisson aveugle", 1, 8, 18, "cave", false, false, 0xE8D6D0, 0xFFB6C1);
        f("anguille_grotte", "Anguille des grottes", 2, 40, 110, "cave", false, false, 0x3E4A3A, 0x9FE870);
        f("cristal", "Poisson de cristal", 3, 10, 30, "cave", false, true, 0xB4F0FF, 0x7C5CFF);
        f("sculk", "Poisson-sculk", 3, 20, 60, "deep_dark", false, false, 0x0F2A33, 0x2EE6D6);
        f("gueule", "Gueule abyssale", 4, 80, 200, "deep_dark", false, true, 0x0B1418, 0x29DFF2);
        f("champi", "Poisson-champignon", 2, 20, 50, "mushroom", false, false, 0xB23A3A, 0xF2E6D8);
        f("spore", "Truite à spores", 1, 20, 55, "mushroom", false, false, 0x8A7A9A, 0xD9C8E8);
        f("sakura", "Carpe sakura", 2, 30, 80, "cherry", false, false, 0xFFB7D5, 0xFFFFFF);
        f("petale", "Poisson-pétale", 1, 6, 14, "cherry", false, false, 0xF9A8D4, 0xFDE68A);
        f("ender", "Poisson de l'Ender", 3, 30, 90, "end", false, false, 0x1B0F2E, 0xC77DFF);
        f("chorus", "Poisson-chorus", 2, 20, 60, "end", false, false, 0x8E5A9E, 0xE6D3F0);
        f("neant", "Spectre du néant", 4, 60, 160, "end", false, true, 0x050008, 0xA855F7);
        f("exotique", "Poisson exotique", 1, 15, 45, "mod", false, false, 0x22C55E, 0xFDE047);
        f("arcenciel", "Poisson arc-en-ciel", 2, 20, 60, "mod", false, false, 0xF43F5E, 0x38BDF8);
        f("mystere", "Poisson mystère", 3, 30, 120, "mod", true, false, 0x4C1D95, 0xF0ABFC);
    }

    // ------------------------------------------------------------------ recompenses (avant multiplicateur admin)
    // v9 : gains passifs x0,7 (les contrats d'explorateur deviennent la vraie source)
    public static final int BIOME = 4, STRUCTURE = 11, DIMENSION = 35, PER_KM = 2, BEACON = 14, BEACON_10 = 100, BEACONS = 100, HINT_PRICE = 15;
    public static final int MEET = 1, BREED_FIRST = 8, TAME_FIRST = 10, TAME_AGAIN = 2, BREED_AGAIN = 1, BREED_DAY_CAP = 20, HERB = 3;

    // ------------------------------------------------------------------ boutiques Explo et Nature
    /** kind : item (id d'objet x n), cosmetic, title */
    public record Offer(String id, String shop, String name, String desc, int price, String kind, String ref, int count) {}

    public static final Map<String, Offer> OFFERS = new LinkedHashMap<>();

    /** monnaie d'une boutique : Explo coins, Nature coins, sinon pieces */
    public static String currency(String shop) { return shop.equals("explo") || shop.equals("nature") ? shop : "coins"; }

    private static void o(String id, String shop, String name, String desc, int price, String kind, String ref, int n) {
        OFFERS.put(id, new Offer(id, shop, name, desc, price, kind, ref, n));
    }

    static {
        // Boutique (telephone) : les appareils, en pieces
        o("tel4g", "boutique", "Téléphone 4G", "Le téléphone REBIRTH : toutes les applis, partout.", 100, "item", "rebirthplus:phone", 1);
        o("tel5g", "boutique", "Téléphone 5G", "Le même en version premium (logo 5G). Toutes les applis, partout.", 400, "item", "rebirthplus:phone_5g", 1);
        o("tenue_casual_veste", "boutique", "Veste décontractée", "Tenue de déco teignable, aucune protection.", 120, "item", "rebirthplus:tenue_casual_veste", 1);
        o("tenue_casual_pantalon", "boutique", "Pantalon décontractée", "Tenue de déco teignable, aucune protection.", 100, "item", "rebirthplus:tenue_casual_pantalon", 1);
        o("tenue_casual_chaussures", "boutique", "Chaussures décontractée", "Tenue de déco teignable, aucune protection.", 80, "item", "rebirthplus:tenue_casual_chaussures", 1);
        o("tenue_chic_veste", "boutique", "Veste chic", "Tenue de déco teignable, aucune protection.", 120, "item", "rebirthplus:tenue_chic_veste", 1);
        o("tenue_chic_pantalon", "boutique", "Pantalon chic", "Tenue de déco teignable, aucune protection.", 100, "item", "rebirthplus:tenue_chic_pantalon", 1);
        o("tenue_chic_chaussures", "boutique", "Chaussures chic", "Tenue de déco teignable, aucune protection.", 80, "item", "rebirthplus:tenue_chic_chaussures", 1);
        o("tenue_sport_veste", "boutique", "Veste sport", "Tenue de déco teignable, aucune protection.", 120, "item", "rebirthplus:tenue_sport_veste", 1);
        o("tenue_sport_pantalon", "boutique", "Pantalon sport", "Tenue de déco teignable, aucune protection.", 100, "item", "rebirthplus:tenue_sport_pantalon", 1);
        o("tenue_sport_chaussures", "boutique", "Chaussures sport", "Tenue de déco teignable, aucune protection.", 80, "item", "rebirthplus:tenue_sport_chaussures", 1);
        o("sh_hatbag_common", "boutique", "Sac à chapeau commun", "Ouvre-le pour un chapeau Simple Hats au hasard.", 150, "item", "simplehats:hatbag_common", 1);
        o("sh_hatbag_uncommon", "boutique", "Sac à chapeau peu commun", "Ouvre-le pour un chapeau Simple Hats au hasard.", 300, "item", "simplehats:hatbag_uncommon", 1);
        o("sh_hatbag_rare", "boutique", "Sac à chapeau rare", "Ouvre-le pour un chapeau Simple Hats au hasard.", 600, "item", "simplehats:hatbag_rare", 1);
        o("sh_hatbag_epic", "boutique", "Sac à chapeau épique", "Ouvre-le pour un chapeau Simple Hats au hasard.", 1200, "item", "simplehats:hatbag_epic", 1);
        o("trepied", "boutique", "Trépied photo", "Pose ton téléphone dessus : photo à distance avec un compte à rebours de 3 s.", 120, "item", "rebirthplus:phone_tripod", 1);
        o("fete_feux", "boutique", "Feux d'artifice ×16", "Pour les fêtes et les victoires.", 80, "item", "minecraft:firework_rocket", 16);
        o("fete_jukebox", "boutique", "Jukebox", "Pour passer des disques.", 150, "item", "minecraft:jukebox", 1);
        o("fete_disque_cat", "boutique", "Disque « cat »", "Disque de musique.", 200, "item", "minecraft:music_disc_cat", 1);
        o("fete_disque_pigstep", "boutique", "Disque « Pigstep »", "Disque de musique.", 300, "item", "minecraft:music_disc_pigstep", 1);
        o("fete_disque_otherside", "boutique", "Disque « otherside »", "Disque de musique.", 300, "item", "minecraft:music_disc_otherside", 1);
        o("fete_cloche", "boutique", "Cloche", "Pour appeler tout le monde.", 120, "item", "minecraft:bell", 1);
        o("fete_gateau", "boutique", "Gâteau", "Un gâteau d'anniversaire.", 40, "item", "minecraft:cake", 1);
        o("fete_bougies", "boutique", "Bougies ×8", "Pour le gâteau et la déco.", 40, "item", "minecraft:candle", 8);
        o("fete_corne", "boutique", "Corne de chèvre", "Pour sonner le rassemblement.", 150, "item", "minecraft:goat_horn", 1);
        o("fete_notes", "boutique", "Blocs musicaux ×4", "Compose ta musique.", 40, "item", "minecraft:note_block", 4);
        o("pra_etiquette", "boutique", "Étiquette", "Nomme un animal ou un objet.", 60, "item", "minecraft:name_tag", 1);
        o("pra_laisse", "boutique", "Laisse ×2", "Pour promener ses animaux.", 40, "item", "minecraft:lead", 2);
        o("pra_selle", "boutique", "Selle", "Pour monter à cheval.", 80, "item", "minecraft:saddle", 1);
        o("pra_longuevue", "boutique", "Longue-vue", "Pour observer de loin.", 60, "item", "minecraft:spyglass", 1);
        o("pra_cadres", "boutique", "Cadres lumineux ×8", "Pour exposer tes objets.", 60, "item", "minecraft:glow_item_frame", 8);
        o("pra_supports", "boutique", "Supports d'armure ×2", "Pour exposer tes tenues.", 50, "item", "minecraft:armor_stand", 2);
        o("pra_lit", "boutique", "Lit", "Un lit de plus pour les amis.", 50, "item", "minecraft:white_bed", 1);
        o("pra_carte", "boutique", "Carte vierge ×4", "Pour faire des cartes.", 40, "item", "minecraft:map", 4);
        o("pra_shulker", "boutique", "Boîte de rangement", "Une boîte de Shulker pour ranger.", 900, "item", "minecraft:shulker_box", 1);
        o("pra_teinture", "boutique", "Lot de colorants ×16", "Pour teindre tes tenues et la déco.", 60, "item", "minecraft:white_dye", 16);
        o("sonnette", "boutique", "Sonnette + interphone", "Pose-la devant chez toi : quand on sonne, ton téléphone sonne et tu peux répondre.", 150, "item", "rebirthplus:doorbell", 1);
        o("enceinte", "boutique", "Enceinte", "Joue la musique pour tout le monde autour (playlist, portée réglable).", 250, "item", "rebirthplus:speaker", 1);
        o("tablette", "boutique", "Tablette REBIRTH", "Tes applis pro (métiers, boutiques, bourse) partout avec toi.", 600, "item", "rebirthtech:tablet", 1);
        o("pc", "boutique", "PC REBIRTH", "Un poste de travail à poser chez toi : toutes les applis en grand.", 700, "item", "rebirthtech:computer", 1);
        o("console", "boutique", "Console de jeux", "Pour jouer à plusieurs (avec une TV). 2 manettes incluses.", 800, "item", "rebirthtech:console", 1);
        o("tv", "boutique", "Bloc TV", "Colle-les pour faire un écran géant.", 150, "item", "rebirthtech:tv", 1);

        o("jumelles", "explo", "Jumelles", "Clic droit maintenu : zoom puissant pour repérer le paysage.", 60, "item", "rebirthplus:binoculars", 1);
        o("boussole", "explo", "Boussole de la maison", "Indique ta maison (lit) et pose un repère GPS.", 40, "item", "rebirthplus:home_compass", 1);
        o("lanterne", "explo", "Lanterne d'aventurier", "Une lanterne qui éclaire très fort, à poser ou suspendre.", 25, "item", "rebirthplus:adventure_lantern", 2);
        o("carte", "explo", "Carte améliorée", "Dans ton inventaire : le radar de la carte voit les balises de plus loin.", 120, "item", "rebirthplus:better_map", 1);
        o("tresor_c", "explo", "Carte au trésor commune", "Le X est marqué : va le déterrer !", 40, "treasure", "0", 1);
        o("tresor_r", "explo", "Carte au trésor rare", "3 indices à suivre avant le X.", 120, "treasure", "1", 1);
        o("tresor_l", "explo", "Carte au trésor légendaire", "5 indices, un énorme trésor au bout.", 320, "treasure", "2", 1);
        o("t_globe", "explo", "Titre « Globe-trotteur »", "Un titre pour les grands voyageurs.", 200, "title", "globe_trotteur", 1);
        o("c_comete", "explo", "Traînée des comètes", "Cosmétique : une traînée d'étincelles.", 150, "cosmetic", "trail_comete", 1);
        o("h_explo", "explo", "Chapeau d'explorateur", "Cosmétique : un vrai chapeau d'aventurier.", 150, "cosmetic", "hat_explorateur", 1);
        o("c_vent", "explo", "Aura du vent", "Cosmétique : des petits nuages autour de toi.", 100, "cosmetic", "aura_vent", 1);

        o("arrosoir", "nature", "Arrosoir", "Arrose 3x3 : récoltes de meilleure qualité (★★).", 30, "item", "rebirthplus:watering_can", 1);
        o("engrais", "nature", "Engrais (x8)", "Fait pousser une culture et améliore la récolte (★).", 10, "item", "rebirthplus:fertilizer", 8);
        o("brosse", "nature", "Brosse pour animaux", "Clic droit sur ton animal : +20 de bonheur par jour.", 25, "item", "rebirthplus:pet_brush", 1);
        o("friandises", "nature", "Friandises (x4)", "Un gros bonus de bonheur pour tes animaux.", 15, "item", "rebirthplus:pet_treat", 4);
        o("carnet", "nature", "Carnet de naturaliste", "Clic droit sur une plante pour l'ajouter à ton herbier.", 5, "item", "rebirthplus:naturalist_notebook", 1);
        o("appat", "nature", "Appâts (x8)", "Plus de chances d'attraper un poisson peu commun.", 8, "item", "rebirthplus:bait", 8);
        o("appat_dore", "nature", "Appâts dorés (x4)", "Les poissons rares adorent ça.", 30, "item", "rebirthplus:golden_bait", 4);
        o("canne_fer", "nature", "Canne en fer", "Mini-jeu plus facile, poissons plus rares.", 60, "item", "rebirthplus:iron_rod", 1);
        o("canne_carbone", "nature", "Canne en carbone", "La meilleure canne de pêche du serveur.", 150, "item", "rebirthplus:carbon_rod", 1);
        o("bourriche", "nature", "Bourriche", "Un panier pour garder tes poissons (27 places).", 35, "item", "rebirthplus:fish_basket", 1);
        o("aquarium", "nature", "Aquarium", "Clic droit avec un poisson pour l'exposer.", 60, "item", "rebirthplus:aquarium", 1);
        o("jardiniere", "nature", "Jardinière", "Déco : un bac à fleurs en bois.", 15, "item", "rebirthplus:planter", 2);
        o("nichoir", "nature", "Nichoir", "Déco : une petite maison pour les oiseaux.", 20, "item", "rebirthplus:birdhouse", 1);
        o("mangeoire", "nature", "Mangeoire", "Déco : une mangeoire à graines.", 20, "item", "rebirthplus:feeder", 1);
        o("niche", "nature", "Niche", "Déco : la maison de ton chien.", 40, "item", "rebirthplus:doghouse", 1);
        o("panier", "nature", "Panier pour animal", "Déco : un coussin douillet pour chat ou chien.", 30, "item", "rebirthplus:pet_basket", 1);
        o("sifflet", "nature", "Sifflet", "Fait venir tes animaux apprivoisés près de toi.", 50, "item", "rebirthplus:whistle", 1);
        o("collier", "nature", "Collier coloré", "Clic droit sur ton chien ou chat : change la couleur de son collier.", 25, "item", "rebirthplus:collar", 1);
        o("laisse", "nature", "Laisses (x2)", "Pour promener tes animaux.", 10, "item", "minecraft:lead", 2);
        o("t_ami", "nature", "Titre « Ami des bêtes »", "Pour les vrais amis des animaux.", 200, "title", "ami_betes", 1);
        o("t_peche", "nature", "Titre « Pêcheur »", "Pour les patients du bord de l'eau.", 150, "title", "pecheur", 1);
        o("h_bob", "nature", "Bob de pêcheur", "Cosmétique : le chapeau des pêcheurs.", 120, "cosmetic", "hat_bob", 1);
        o("p_hibou", "nature", "Compagnon hibou", "Cosmétique : un petit hibou qui te suit.", 220, "cosmetic", "pet_hibou", 1);
        o("c_papillons", "nature", "Aura des pétales", "Cosmétique : des pétales qui tombent autour de toi.", 120, "cosmetic", "aura_petales", 1);
    }
}
