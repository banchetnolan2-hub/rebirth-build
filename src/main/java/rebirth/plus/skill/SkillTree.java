package rebirth.plus.skill;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Les deux arbres de competences (Explo, Nature), facon arbre de recherche de REBIRTH TECH. */
public final class SkillTree {
    /** x/y : colonne/ligne dans l'ecran ; icon : id d'objet affiche ; soon : affiche « Bientot », pas achetable */
    public record Node(String id, String name, String desc, int cost, int x, int y, List<String> requires, int color, String icon, boolean soon) {}

    public static final Map<String, Node> EXPLO = new LinkedHashMap<>();
    public static final Map<String, Node> NATURE = new LinkedHashMap<>();

    private SkillTree() {}

    public static Map<String, Node> of(String tree) {
        return "nature".equals(tree) ? NATURE : "explo".equals(tree) ? EXPLO : null;
    }

    private static void e(String id, String name, String desc, int cost, int x, int y, int color, String icon, String... req) {
        EXPLO.put(id, new Node(id, name, desc, cost, x, y, List.of(req), color, icon, false));
    }

    private static void n(String id, String name, String desc, int cost, int x, int y, int color, String icon, String... req) {
        NATURE.put(id, new Node(id, name, desc, cost, x, y, List.of(req), color, icon, false));
    }

    static {
        // ---------------------------------------------------------------- EXPLO
        e("vagabond", "Vagabond", "Débloque les contrats d'explorateur.", 0, 0, 0, 0xFF60A5FA, "minecraft:compass");
        // mobilite
        e("pas_leger", "Pas léger", "Dégâts de chute -30 %.", 80, 1, -2, 0xFF93C5FD, "minecraft:feather", "vagabond");
        e("bottes", "Bottes de vitesse", "Des bottes : +15 % de vitesse.", 200, 2, -2, 0xFF38BDF8, "rebirthplus:speed_boots", "pas_leger");
        e("planeur", "Planeur", "Avec les bottes : Maj en l'air pour planer.", 450, 3, -2, 0xFF7DD3FC, "minecraft:phantom_membrane", "bottes");
        e("pied_marin", "Pied marin", "Nage 30 % plus vite.", 300, 4, -2, 0xFF22D3EE, "minecraft:heart_of_the_sea", "planeur");
        // outils
        e("grappin", "Grappin", "Un grappin : tire-toi vers un bloc (30 blocs).", 150, 1, -1, 0xFFA5B4FC, "rebirthplus:grapple", "vagabond");
        e("grappin2", "Grappin renforcé", "Portée du grappin : 45 blocs.", 400, 2, -1, 0xFF818CF8, "minecraft:chain", "grappin");
        e("boussole", "Boussole des structures", "Pointe vers la structure inconnue la plus proche.", 120, 1, 0, 0xFFFBBF24, "rebirthplus:structure_compass", "vagabond");
        e("sac", "Sac à dos", "Un sac à dos Sophisticated en fer.", 200, 2, 0, 0xFFD6A35C, "sophisticatedbackpacks:iron_backpack", "boussole");
        e("sac2", "Sac agrandi", "Un sac à dos Sophisticated en or.", 600, 3, 0, 0xFFFACC15, "sophisticatedbackpacks:gold_backpack", "sac");
        // survie
        e("oeil_nuit", "Œil de nuit", "Vision nocturne sous la couche 40.", 80, 1, 1, 0xFFC4B5FD, "minecraft:spider_eye", "vagabond");
        e("pied_chevre", "Pied de chèvre", "Aucun dégât pour une chute de moins de 8 blocs.", 250, 2, 1, 0xFFA78BFA, "minecraft:goat_horn", "oeil_nuit", "pas_leger");
        e("cuir_epais", "Cuir épais", "-10 % de dégâts des monstres (hors îles).", 450, 3, 1, 0xFF8B5CF6, "minecraft:leather_chestplate", "pied_chevre");
        // monture
        e("cavalier", "Cavalier", "Ta monture : +20 % de vitesse, +2 cœurs.", 120, 1, 2, 0xFFF59E0B, "minecraft:saddle", "vagabond");
        e("grand_cavalier", "Grand cavalier", "Ta monture : +40 % de vitesse, saute plus haut.", 400, 2, 2, 0xFFF97316, "minecraft:golden_horse_armor", "cavalier");
        // contrats
        e("contrat4", "Carnet de route", "Une 4e case de contrat.", 200, 1, 3, 0xFF34D399, "minecraft:writable_book", "vagabond");
        e("contrats_elite", "Contrats d'élite", "Contrats : récompenses x1,5.", 500, 2, 3, 0xFF10B981, "minecraft:emerald", "contrat4");
        e("legende", "Légende des terres", "Titre « Légende des terres » + cosmétique.", 700, 3, 3, 0xFFFDE047, "minecraft:nether_star", "contrats_elite");
        // sommet
        e("maitre", "Maître explorateur", "+25 % d'Explo coins et une aura exclusive.", 1000, 5, 0, 0xFFFFFFFF, "minecraft:recovery_compass",
                "pied_marin", "grappin2", "sac2", "cuir_epais", "grand_cavalier", "legende");

        // ---------------------------------------------------------------- NATURE
        n("apprenti", "Apprenti naturaliste", "Te donne le chaudron d'herboriste (tisanes).", 0, 0, 0, 0xFF4ADE80, "minecraft:oak_sapling");
        // peche
        n("oeil_pecheur", "Œil du pêcheur", "Pêche : zone verte 10 % plus large.", 100, 1, -1, 0xFF38BDF8, "minecraft:fishing_rod", "apprenti");
        n("eaux_lointaines", "Eaux lointaines", "Pêche dans l'End et les biomes des mods.", 300, 2, -1, 0xFF0EA5E9, "minecraft:ender_eye", "oeil_pecheur");
        n("pecheur_rare", "Pêcheur rare", "Plus de poissons rares et épiques.", 500, 3, -1, 0xFF6366F1, "minecraft:tropical_fish", "eaux_lointaines");
        n("canne_legendaire", "Canne légendaire", "Une canne légendaire : le mini-jeu le plus facile.", 800, 4, -1, 0xFFFBBF24, "rebirthplus:legendary_rod", "pecheur_rare", "herbes");
        // herboriste
        n("herbes", "Herbes rares", "Les 6 herbes rares apparaissent à la cueillette.", 150, 1, 0, 0xFF84CC16, "minecraft:fern", "apprenti");
        n("tisanes1", "Tisanes I", "3 recettes de tisanes (5 min).", 250, 2, 0, 0xFF22C55E, "minecraft:potion", "herbes");
        n("tisanes2", "Tisanes II", "3 recettes de plus, durées x2.", 600, 3, 0, 0xFF16A34A, "minecraft:brewing_stand", "tisanes1");
        n("serre", "Serre", "Récolte ★★★ dès qu'elle est arrosée ou engraissée.", 400, 4, 0, 0xFF15803D, "minecraft:glass", "tisanes2");
        // compagnons
        n("ami_betes", "Ami des bêtes", "Ton chien / chat : +4 cœurs et régénération.", 120, 1, 1, 0xFFF472B6, "minecraft:bone", "apprenti");
        n("compagnon", "Compagnon de combat", "Ton chien fait +50 % de dégâts.", 350, 2, 1, 0xFFEC4899, "minecraft:iron_sword", "ami_betes");
        n("familier", "Familier", "Perroquet, renard ou chat près de toi : un petit effet.", 600, 3, 1, 0xFFDB2777, "minecraft:sweet_berries", "compagnon");
        // survie
        n("cueilleur", "Cueilleur", "Baies et pommes x2.", 80, 1, 2, 0xFFFB923C, "minecraft:apple", "apprenti");
        n("pouce_vert", "Pouce vert", "Les cultures autour de toi poussent plus vite.", 350, 2, 2, 0xFFF97316, "minecraft:bone_meal", "cueilleur");
        // sommet
        n("gardien", "Gardien de la nature", "+25 % de Nature coins, titre et cosmétique.", 1000, 5, 0, 0xFFFFFFFF, "minecraft:flowering_azalea",
                "canne_legendaire", "serre", "familier", "pouce_vert");
    }
}
