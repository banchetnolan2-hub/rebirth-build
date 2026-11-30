package rebirth.plus;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;

import java.util.LinkedHashMap;
import java.util.Map;

/** Tout le contenu fixe de REBIRTH+ : niveaux, titres, cosmetiques, iles. */
public final class Catalog {
    private Catalog() {}

    /** v4 : les cosmetiques REBIRTH (auras, trainees, ailes, chapeaux, compagnons, effets) sont remplaces par Simple Hats + Cosmetic Armor */
    public static final boolean COSMETICS_ON = false;

    // ------------------------------------------------------------------ niveaux
    public static final int MAX_LEVEL = 100;
    public static int xpForNext(int level) { return 100 + 40 * level; }
    public static int levelReward(int level) { return (20 + 5 * level) * 3 / 2; } // v6 : gains x1,5

    // ------------------------------------------------------------------ titres
    public enum Cond { LEVEL, TAG, EARNED, MESSAGES, ADMIN, SHOP }
    public record Title(String id, String name, ChatFormatting color, Cond cond, int value, String tag, String how) {}
    public static final Map<String, Title> TITLES = new LinkedHashMap<>();
    private static void t(String id, String name, ChatFormatting c, Cond cond, int v, String tag, String how) {
        TITLES.put(id, new Title(id, name, c, cond, v, tag, how));
    }
    static {
        t("novice", "Novice", ChatFormatting.GRAY, Cond.LEVEL, 1, null, "Niveau 1");
        t("aventurier", "Aventurier", ChatFormatting.GREEN, Cond.LEVEL, 5, null, "Niveau 5");
        t("explorateur", "Explorateur", ChatFormatting.AQUA, Cond.LEVEL, 10, null, "Niveau 10");
        t("veteran", "V\u00e9t\u00e9ran", ChatFormatting.BLUE, Cond.LEVEL, 20, null, "Niveau 20");
        t("heros", "H\u00e9ros", ChatFormatting.GOLD, Cond.LEVEL, 30, null, "Niveau 30");
        t("legende", "L\u00e9gende", ChatFormatting.LIGHT_PURPLE, Cond.LEVEL, 50, null, "Niveau 50");
        t("mythe", "Mythe", ChatFormatting.RED, Cond.LEVEL, 75, null, "Niveau 75");
        t("immortel", "Immortel", ChatFormatting.DARK_RED, Cond.LEVEL, 100, null, "Niveau 100");
        t("recordman", "Recordman", ChatFormatting.YELLOW, Cond.TAG, 0, "hof_", "Battre un record d'event");
        t("champion", "Champion", ChatFormatting.GOLD, Cond.TAG, 0, "hof_top", "\u00catre 1er aux points d'event");
        t("regicide", "R\u00e9gicide", ChatFormatting.DARK_RED, Cond.TAG, 0, "hof_boss", "Vaincre le Roi D\u00e9chu");
        t("roi", "Roi", ChatFormatting.GOLD, Cond.TAG, 0, "hof_kh", "Gagner le Roi de la colline");
        t("fortune", "Fortun\u00e9", ChatFormatting.YELLOW, Cond.EARNED, 5000, null, "Gagner 5 000 pi\u00e8ces");
        t("bavard", "Bavard", ChatFormatting.GREEN, Cond.MESSAGES, 50, null, "Envoyer 50 messages");
        t("ingenieur", "Ing\u00e9nieur", ChatFormatting.AQUA, Cond.SHOP, 0, null, "Boutique Tech (tablette / PC)");
        t("magnat", "Magnat de l'\u00e9nergie", ChatFormatting.GOLD, Cond.SHOP, 0, null, "Boutique Tech (tablette / PC)");
        t("legende_terres", "Légende des terres", ChatFormatting.AQUA, Cond.SHOP, 0, null, "Arbre Explo : Légende des terres");
        t("maitre_explorateur", "Maître explorateur", ChatFormatting.BLUE, Cond.SHOP, 0, null, "Sommet de l'arbre Explo");
        t("gardien_nature", "Gardien de la nature", ChatFormatting.GREEN, Cond.SHOP, 0, null, "Sommet de l'arbre Nature");
        t("chasseur_semaine", "Chasseur de la semaine", ChatFormatting.GOLD, Cond.SHOP, 0, null, "Gagner la grande chasse au trésor");
        t("tech_10", "Technicien", ChatFormatting.AQUA, Cond.SHOP, 0, null, "Métier Tech niveau 10");
        t("tech_25", "Ingénieur en chef", ChatFormatting.DARK_AQUA, Cond.SHOP, 0, null, "Métier Tech niveau 25");
        t("tech_50", "Génie industriel", ChatFormatting.LIGHT_PURPLE, Cond.SHOP, 0, null, "Métier Tech niveau 50");
        t("explo_10", "Baroudeur", ChatFormatting.BLUE, Cond.SHOP, 0, null, "Métier Exploration niveau 10");
        t("explo_25", "Grand explorateur", ChatFormatting.DARK_BLUE, Cond.SHOP, 0, null, "Métier Exploration niveau 25");
        t("explo_50", "Légende des terres", ChatFormatting.GOLD, Cond.SHOP, 0, null, "Métier Exploration niveau 50");
        t("nature_10", "Jardinier", ChatFormatting.GREEN, Cond.SHOP, 0, null, "Métier Nature niveau 10");
        t("nature_25", "Garde forestier", ChatFormatting.DARK_GREEN, Cond.SHOP, 0, null, "Métier Nature niveau 25");
        t("nature_50", "Druide", ChatFormatting.GOLD, Cond.SHOP, 0, null, "Métier Nature niveau 50");
        t("globe_trotteur", "Globe-trotteur", ChatFormatting.AQUA, Cond.SHOP, 0, null, "Boutique Explo (tablette / PC)");
        t("ami_betes", "Ami des b\u00eates", ChatFormatting.GREEN, Cond.SHOP, 0, null, "Boutique Nature (tablette / PC)");
        t("pecheur", "P\u00eacheur", ChatFormatting.BLUE, Cond.SHOP, 0, null, "Boutique Nature (tablette / PC)");
        t("roi_peche", "Roi de la p\u00eache", ChatFormatting.GOLD, Cond.ADMIN, 0, null, "Gagner un concours de p\u00eache");
        t("fondateur", "Fondateur", ChatFormatting.DARK_PURPLE, Cond.ADMIN, 0, null, "Donn\u00e9 par l'admin");
        // v7 : titres des succes et du passe de saison
        t("fleau", "Fléau des monstres", ChatFormatting.DARK_RED, Cond.SHOP, 0, null, "Succès : tuer 500 monstres");
        t("taupe", "Taupe", ChatFormatting.GRAY, Cond.SHOP, 0, null, "Succès : miner 50 000 blocs");
        t("pilier", "Pilier du serveur", ChatFormatting.GOLD, Cond.SHOP, 0, null, "Succès : jouer 100 heures");
        t("cresus", "Crésus", ChatFormatting.YELLOW, Cond.SHOP, 0, null, "Succès : gagner 100 000 pièces");
        t("gladiateur", "Gladiateur", ChatFormatting.RED, Cond.SHOP, 0, null, "Succès : 100 points d'event");
        t("indiana", "Indiana", ChatFormatting.GOLD, Cond.SHOP, 0, null, "Succès : 50 structures");
        t("heros_quotidien", "Héros du quotidien", ChatFormatting.GREEN, Cond.SHOP, 0, null, "Succès : 100 quêtes");
        t("saison1", "Saison 1", ChatFormatting.LIGHT_PURPLE, Cond.SHOP, 0, null, "Passe de saison : palier 30");
        // REBIRTH TRADE : titres de la Bourse
        t("trader", "Trader", ChatFormatting.GREEN, Cond.SHOP, 0, null, "Bourse : gagner 10 000 RD au total");
        t("loup_bourse", "Loup de la Bourse", ChatFormatting.GOLD, Cond.SHOP, 0, null, "Bourse : meilleur trader de la semaine");
        t("legende_saison", "Légende de la saison", ChatFormatting.GOLD, Cond.SHOP, 0, null, "Passe de saison : palier 45");
        // REBIRTH TECH v9 : titres de la grande toile de recherche
        t("metallurgiste", "Métallurgiste", ChatFormatting.GRAY, Cond.SHOP, 0, null, "Toile TECH : Métallurgie");
        t("maitre_circuits", "Maître des circuits", ChatFormatting.GREEN, Cond.SHOP, 0, null, "Toile TECH : Électronique");
        t("chimiste", "Chimiste", ChatFormatting.DARK_PURPLE, Cond.SHOP, 0, null, "Toile TECH : Pétrochimie");
        t("roboticien", "Roboticien", ChatFormatting.GOLD, Cond.SHOP, 0, null, "Toile TECH : Chaîne de montage");
        t("jardinier_tech", "Jardinier high-tech", ChatFormatting.GREEN, Cond.SHOP, 0, null, "Toile TECH : Serre");
        t("artificier", "Artificier", ChatFormatting.RED, Cond.SHOP, 0, null, "Toile TECH : Grand final");
        t("dj", "DJ du serveur", ChatFormatting.LIGHT_PURPLE, Cond.SHOP, 0, null, "Toile TECH : Sono");
        t("roi_arcade", "Roi de l'arcade", ChatFormatting.YELLOW, Cond.SHOP, 0, null, "Toile TECH : Borne d'arcade");
        t("roi_neon", "Roi du néon", ChatFormatting.AQUA, Cond.SHOP, 0, null, "Toile TECH : Néons");
        t("designer", "Designer industriel", ChatFormatting.DARK_GRAY, Cond.SHOP, 0, null, "Toile TECH : Déco industrielle");
        t("styliste", "Styliste", ChatFormatting.LIGHT_PURPLE, Cond.SHOP, 0, null, "Toile TECH : Peintures");
        t("maitre_toile", "Maître de la toile", ChatFormatting.DARK_AQUA, Cond.SHOP, 0, null, "Toile TECH : TOUTES les recherches");
    }

    // ------------------------------------------------------------------ cosmetiques
    public enum Slot { AURA, TRAIL, WINGS, HAT, PET, EFFECT }
    public record Cosmetic(String id, String name, Slot slot, int level, int price, ParticleOptions particle, int color) {}
    public static final Map<String, Cosmetic> COSMETICS = new LinkedHashMap<>();
    private static void c(String id, String name, Slot s, int lvl, int price, ParticleOptions p, int col) {
        COSMETICS.put(id, new Cosmetic(id, name, s, lvl, price, p, col));
    }
    static {
        c("aura_flamme", "Aura de flammes", Slot.AURA, 5, 0, ParticleTypes.FLAME, 0xFF8A2B);
        c("aura_neige", "Aura de neige", Slot.AURA, 10, 0, ParticleTypes.SNOWFLAKE, 0xBFEFFF);
        c("aura_ame", "Aura des \u00e2mes", Slot.AURA, 15, 0, ParticleTypes.SOUL_FIRE_FLAME, 0x3FD9E8);
        c("aura_magie", "Aura magique", Slot.AURA, 0, 300, ParticleTypes.ENCHANT, 0xB28CFF);
        c("aura_notes", "Aura musicale", Slot.AURA, 0, 400, ParticleTypes.NOTE, 0x6BFF6B);
        c("aura_coeurs", "Aura d'amour", Slot.AURA, 0, 500, ParticleTypes.HEART, 0xFF4D6D);
        c("aura_totem", "Aura du totem", Slot.AURA, 0, 1500, ParticleTypes.TOTEM_OF_UNDYING, 0xFFE14D);
        c("aura_vent", "Aura du vent", Slot.AURA, -1, 0, ParticleTypes.CLOUD, 0xE0F2FE);
        // v9 : sommets des arbres Explo / Nature (jamais en vente)
        c("aura_maitre", "Aura du maître explorateur", Slot.AURA, -1, 0, ParticleTypes.END_ROD, 0xBFDBFE);
        c("aura_gardien", "Aura du gardien", Slot.AURA, -1, 0, ParticleTypes.SPORE_BLOSSOM_AIR, 0x86EFAC);
        c("trail_legende", "Traînée de légende", Slot.TRAIL, -1, 0, ParticleTypes.WAX_ON, 0xFDE047);
        c("aura_petales", "Aura des p\u00e9tales", Slot.AURA, -1, 0, ParticleTypes.CHERRY_LEAVES, 0xFBCFE8);
        c("trail_comete", "Tra\u00een\u00e9e des com\u00e8tes", Slot.TRAIL, -1, 0, ParticleTypes.FIREWORK, 0xFDE68A);
        c("aura_dragon", "Aura du dragon", Slot.AURA, 40, 0, ParticleTypes.DRAGON_BREATH, 0xC14DFF);
        c("aura_circuit", "Aura \u00e9lectrique", Slot.AURA, -1, 0, ParticleTypes.ELECTRIC_SPARK, 0x22D3EE);
        c("trail_fumee", "Tra\u00een\u00e9e de fum\u00e9e", Slot.TRAIL, 3, 0, ParticleTypes.SMOKE, 0x9A9A9A);
        c("trail_etoiles", "Tra\u00een\u00e9e d'\u00e9toiles", Slot.TRAIL, 12, 0, ParticleTypes.END_ROD, 0xFFFFFF);
        c("trail_cerisier", "P\u00e9tales de cerisier", Slot.TRAIL, 0, 600, ParticleTypes.CHERRY_LEAVES, 0xFFB7D5);
        c("trail_sorciere", "Tra\u00een\u00e9e de sorci\u00e8re", Slot.TRAIL, 0, 800, ParticleTypes.WITCH, 0x9B3BD1);
        c("trail_eclair", "\u00c9tincelles", Slot.TRAIL, 0, 1200, ParticleTypes.ELECTRIC_SPARK, 0x7FE7FF);
        c("trail_neon", "Tra\u00een\u00e9e n\u00e9on", Slot.TRAIL, -1, 0, ParticleTypes.GLOW, 0xFF2E88);
        c("ailes_ange", "Ailes d'ange", Slot.WINGS, 25, 0, ParticleTypes.END_ROD, 0xFFFFFF);
        c("ailes_demon", "Ailes de d\u00e9mon", Slot.WINGS, 35, 0, ParticleTypes.FLAME, 0xFF5A1F);
        c("ailes_papillon", "Ailes de papillon", Slot.WINGS, 0, 2500, ParticleTypes.CHERRY_LEAVES, 0xFF9AD5);
        c("ailes_dragon", "Ailes de dragon", Slot.WINGS, 60, 0, ParticleTypes.DRAGON_BREATH, 0xB14DFF);
        c("ailes_ender", "Ailes de l'End", Slot.WINGS, 0, 4000, ParticleTypes.PORTAL, 0x7A3BFF);
        // ---------------- v3 (bloc 7) : 40 nouveaux cosmetiques
        c("aura_bulles", "Aura de bulles", Slot.AURA, 0, 450, ParticleTypes.BUBBLE_POP, 0x7DD3FC);
        c("aura_cendres", "Aura de cendres", Slot.AURA, 0, 350, ParticleTypes.ASH, 0x6B7280);
        c("aura_lucioles", "Aura des lucioles", Slot.AURA, 20, 0, ParticleTypes.GLOW, 0xFDE047);
        c("aura_cire", "Aura scintillante", Slot.AURA, 0, 900, ParticleTypes.WAX_ON, 0xFBBF24);
        c("aura_nether", "Aura du Nether", Slot.AURA, 0, 1100, ParticleTypes.CRIMSON_SPORE, 0xDC2626);
        c("aura_sculk", "Aura du sculk", Slot.AURA, 45, 0, ParticleTypes.SCULK_SOUL, 0x0EA5E9);
        c("trail_bulles", "Tra\u00een\u00e9e de bulles", Slot.TRAIL, 0, 300, ParticleTypes.BUBBLE_POP, 0x93C5FD);
        c("trail_notes", "Tra\u00een\u00e9e musicale", Slot.TRAIL, 0, 450, ParticleTypes.NOTE, 0x4ADE80);
        c("trail_ame", "Tra\u00een\u00e9e des \u00e2mes", Slot.TRAIL, 18, 0, ParticleTypes.SOUL, 0x67E8F9);
        c("trail_paillettes", "Paillettes", Slot.TRAIL, 0, 700, ParticleTypes.WAX_ON, 0xFDE68A);
        c("trail_spores", "Tra\u00een\u00e9e de spores", Slot.TRAIL, 0, 550, ParticleTypes.SPORE_BLOSSOM_AIR, 0xF9A8D4);
        c("trail_lave", "Gouttes de lave", Slot.TRAIL, 30, 0, ParticleTypes.DRIPPING_LAVA, 0xF97316);
        c("ailes_feu", "Ailes de feu", Slot.WINGS, 0, 3000, ParticleTypes.SOUL_FIRE_FLAME, 0x22D3EE);
        c("ailes_glace", "Ailes de glace", Slot.WINGS, 50, 0, ParticleTypes.SNOWFLAKE, 0xE0F2FE);
        c("ailes_or", "Ailes d'or", Slot.WINGS, 0, 5000, ParticleTypes.WAX_ON, 0xFACC15);
        c("ailes_nuit", "Ailes de la nuit", Slot.WINGS, 70, 0, ParticleTypes.SQUID_INK, 0x1E1B4B);
        // chapeaux 3D (modeles models/hat/<id>.json, a ouvrir dans Blockbench)
        c("hat_couronne", "Couronne", Slot.HAT, 0, 2500, null, 0xFACC15);
        c("hat_aureole", "Aur\u00e9ole", Slot.HAT, 0, 1800, null, 0xFEF9C3);
        c("hat_cornes", "Cornes", Slot.HAT, 0, 1500, null, 0xE7E5E4);
        c("hat_chantier", "Casque de chantier", Slot.HAT, -1, 0, null, 0xFACC15);
        c("hat_casquette", "Casquette REBIRTH", Slot.HAT, 10, 0, null, 0x7C3AED);
        c("hat_explorateur", "Chapeau d'explorateur", Slot.HAT, -1, 0, null, 0xA16207);
        c("hat_bob", "Bob de p\u00eacheur", Slot.HAT, -1, 0, null, 0x65A30D);
        c("hat_oreilles", "Oreilles de chat", Slot.HAT, 0, 900, null, 0xF472B6);
        c("hat_citrouille", "Citrouille", Slot.HAT, 0, 700, null, 0xF97316);
        c("hat_fete", "Chapeau de f\u00eate", Slot.HAT, 0, 500, null, 0x22D3EE);
        // compagnons (flottent pres de toi et reagissent)
        c("pet_fantome", "Petit fant\u00f4me", Slot.PET, 0, 1500, null, 0xF8FAFC);
        c("pet_cube", "Cube n\u00e9on", Slot.PET, -1, 0, null, 0x22D3EE);
        c("pet_drone", "Mini-drone", Slot.PET, 0, 2500, null, 0x64748B);
        c("pet_abeille", "Abeille", Slot.PET, 0, 1200, null, 0xFACC15);
        c("pet_hibou", "Hibou", Slot.PET, -1, 0, null, 0x92400E);
        c("pet_slime", "Mini-slime", Slot.PET, 25, 0, null, 0x4ADE80);
        c("pet_etoile", "\u00c9toile filante", Slot.PET, 0, 3500, null, 0xFDE047);
        c("pet_dragon", "B\u00e9b\u00e9 dragon", Slot.PET, 80, 0, null, 0xA855F7);
        // effets (arrivee sur le serveur, niveau gagne, atterrissage apres une chute, monstre vaincu)
        c("fx_etoiles", "Effets \u00e9toil\u00e9s", Slot.EFFECT, 0, 800, ParticleTypes.END_ROD, 0xFFFFFF);
        c("fx_coeurs", "Effets d'amour", Slot.EFFECT, 0, 800, ParticleTypes.HEART, 0xF43F5E);
        c("fx_eclair", "Effets \u00e9lectriques", Slot.EFFECT, 0, 1200, ParticleTypes.ELECTRIC_SPARK, 0x7DD3FC);
        c("fx_feu", "Effets de feu", Slot.EFFECT, 15, 0, ParticleTypes.FLAME, 0xF97316);
        c("fx_neige", "Effets de neige", Slot.EFFECT, 0, 600, ParticleTypes.SNOWFLAKE, 0xE0F2FE);
        c("fx_totem", "Effets du totem", Slot.EFFECT, 60, 0, ParticleTypes.TOTEM_OF_UNDYING, 0xFDE047);
    }

    // ------------------------------------------------------------------ iles
    public record Island(int num, String key, String name, int x, int y, int z) {}
    public static final Island[] ISLANDS = new Island[]{
        new Island(1, "vagues", "Ar\u00e8ne des Vagues", 6912, 881, 7212),
        new Island(2, "parcours", "Le Parcours", -7168, 881, 6944),
        new Island(3, "spleef", "Le Spleef", 7168, 881, -6874),
        new Island(4, "course", "La Course sur Glace", -6898, 881, -7120),
        new Island(5, "tntrun", "TNT Run", 9216, 881, 37),
        new Island(6, "dropper", "Le Dropper", -9216, 881, 28),
        new Island(7, "roi", "Roi de la colline", 0, 881, 9258),
        new Island(8, "laby", "Le Labyrinthe", 0, 881, -9176),
        new Island(9, "elytres", "La Course d\u2019\u00c9lytres", 11264, 881, 11292),
        new Island(10, "tir", "Le Tir \u00e0 l\u2019arc", -11264, 881, 11291),
        new Island(11, "ctf", "Capture du drapeau", 11264, 881, -11214),
        new Island(12, "boss", "Le Roi D\u00e9chu (boss final)", -11264, 881, -11220),
        new Island(13, "finale", "La Grande Finale", 0, 881, 13348)
    };
}
