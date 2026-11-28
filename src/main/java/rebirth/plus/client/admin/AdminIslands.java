package rebirth.plus.client.admin;

/** Donnees generees automatiquement a partir des schematics REBIRTH. */
public final class AdminIslands {
    public record Island(String name, String key, int x, int y, int z, int revealZ, String goObjective, String stopCommand, String how,
                         int[][] repeating, String[] triggers) {}

    public static final Island[] ALL = new Island[]{
        new Island("Ar\u00e8ne des Vagues", "vagues", 6912, 881, 7212, 90, "evw", "scoreboard players set #fin evw 1", "Entrez dans l'arene puis Lancer (ou bouton dore).",
            new int[][]{new int[]{6892,873,7160}, new int[]{6892,869,7160}},
            new String[]{"setblock 6917 880 7188 minecraft:command_block[conditional=false,facing=down]{Command:'scoreboard players set #go evw 1',auto:0b} replace"}),
        new Island("Le Parcours", "parcours", -7168, 881, 6944, 92, "", "", "En continu : plaque verte au pied de la tour.",
            new int[][]{new int[]{-7190,873,6898}, new int[]{-7190,869,6898}},
            new String[]{"setblock -7168 881 6928 minecraft:command_block[conditional=false,facing=down]{Command:'scoreboard players set @p[distance=..3] pkev 100',auto:0b} replace", "setblock -7178 897 6920 minecraft:command_block[conditional=false,facing=down]{Command:'scoreboard players set @p[distance=..3] pkev 1',auto:0b} replace", "setblock -7180 913 6907 minecraft:command_block[conditional=false,facing=down]{Command:'scoreboard players set @p[distance=..3] pkev 2',auto:0b} replace", "setblock -7169 928 6899 minecraft:command_block[conditional=false,facing=down]{Command:'scoreboard players set @p[distance=..3] pkev 3',auto:0b} replace", "setblock -7158 944 6903 minecraft:command_block[conditional=false,facing=down]{Command:'scoreboard players set @p[distance=..3] pkev 200',auto:0b} replace"}),
        new Island("Le Spleef", "spleef", 7168, 881, -6874, 94, "spl", "scoreboard players set #win spl 1", "Joueurs sur le tapis bleu, puis Lancer.",
            new int[][]{new int[]{7150,873,-6928}, new int[]{7150,869,-6928}},
            new String[]{"setblock 7168 889 -6893 minecraft:command_block[conditional=false,facing=down]{Command:'scoreboard players set #go spl 1',auto:0b} replace"}),
        new Island("La Course sur Glace", "course", -6898, 881, -7120, 96, "rc", "scoreboard players set #fin rc 1", "Joueurs sur le tapis cyan (centre), puis Lancer.",
            new int[][]{new int[]{-6934,872,-7178}, new int[]{-6934,868,-7178}},
            new String[]{"setblock -6912 880 -7163 minecraft:command_block[conditional=false,facing=down]{Command:'scoreboard players set #go rc 1',auto:0b} replace"}),
        new Island("TNT Run", "tntrun", 9216, 881, 37, 98, "tr", "scoreboard players set #win tr 1", "Joueurs sur le tapis rouge, puis Lancer.",
            new int[][]{new int[]{9204,872,-12}, new int[]{9204,868,-12}},
            new String[]{"setblock 9216 880 23 minecraft:command_block[conditional=false,facing=down]{Command:'scoreboard players set #go tr 1',auto:0b} replace"}),
        new Island("Le Dropper", "dropper", -9216, 881, 28, 100, "", "", "En continu : sauter dans le puits.",
            new int[][]{new int[]{-9228,872,12}, new int[]{-9228,868,12}},
            new String[]{}),
        new Island("Roi de la colline", "roi", 0, 881, 9258, 102, "kh", "scoreboard players set #fin kh 1", "Joueurs sur le tapis jaune, puis Lancer.",
            new int[][]{new int[]{-12,872,9204}, new int[]{-12,868,9204}},
            new String[]{"setblock 0 880 9243 minecraft:command_block[conditional=false,facing=down]{Command:'scoreboard players set #go kh 1',auto:0b} replace"}),
        new Island("Le Labyrinthe", "laby", 0, 881, -9176, 104, "", "", "En continu : plaque a l'entree.",
            new int[][]{new int[]{-12,872,-9228}, new int[]{-12,868,-9228}},
            new String[]{"setblock 0 880 -9216 minecraft:command_block[conditional=false,facing=down]{Command:'scoreboard players set @p[distance=..3] lbev 200',auto:0b} replace", "setblock 0 879 -9185 minecraft:command_block[conditional=false,facing=down]{Command:'scoreboard players set @p[distance=..3] lbev 100',auto:0b} replace"}),
        new Island("La Course d\u2019\u00c9lytres", "elytres", 11264, 881, 11292, 106, "", "", "En continu : plaque d'or au pied de la tour (sans plastron).",
            new int[][]{new int[]{11252,872,11252}, new int[]{11252,868,11252}},
            new String[]{"setblock 11264 880 11274 minecraft:command_block[conditional=false,facing=down]{Command:'scoreboard players set @p[distance=..3] elev 100',auto:0b} replace"}),
        new Island("Le Tir \u00e0 l\u2019arc", "tir", -11264, 881, 11291, 108, "tir", "scoreboard players set #fin tir 1", "Joueurs sur le stand, puis Lancer.",
            new int[][]{new int[]{-11276,872,11252}, new int[]{-11276,868,11252}},
            new String[]{"setblock -11257 880 11279 minecraft:command_block[conditional=false,facing=down]{Command:'scoreboard players set #go tir 1',auto:0b} replace"}),
        new Island("Capture du drapeau", "ctf", 11264, 881, -11214, 110, "ctf", "scoreboard players set #fin ctf 1", "Tapis rouge / bleu pour les equipes, puis Lancer.",
            new int[][]{new int[]{11252,872,-11276}, new int[]{11252,868,-11276}},
            new String[]{"setblock 11264 880 -11233 minecraft:command_block[conditional=false,facing=down]{Command:'scoreboard players set #go ctf 1',auto:0b} replace"}),
        new Island("Le Roi D\u00e9chu (boss final)", "boss", -11264, 881, -11220, 112, "boss", "scoreboard players set #fin boss 1", "Joueurs dans l'arene, puis Lancer.",
            new int[][]{new int[]{-11276,872,-11276}, new int[]{-11276,868,-11276}},
            new String[]{"setblock -11260 880 -11240 minecraft:command_block[conditional=false,facing=down]{Command:'scoreboard players set #go boss 1',auto:0b} replace"}),
        new Island("La Grande Finale", "finale", 0, 881, 13348, 114, "fin", "scoreboard players set #actif fin 0", "Lancer = la ceremonie de fin commence.",
            new int[][]{new int[]{-12,872,13300}, new int[]{-12,868,13300}},
            new String[]{})
    };

    private AdminIslands() {}
}
