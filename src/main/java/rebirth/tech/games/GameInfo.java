package rebirth.tech.games;

import java.util.LinkedHashMap;
import java.util.Map;

/** Catalogue des mini-jeux : solo (PC) et multi (Console). Toutes les coordonnees de jeu sont sur une toile de 160 x 100. */
public record GameInfo(String id, String name, boolean multi, int min, int max, int price, int color, String desc) {
    public static final int W = 160, H = 100;
    public static final Map<String, GameInfo> ALL = new LinkedHashMap<>();

    private static void g(String id, String name, boolean multi, int min, int max, int price, int color, String desc) {
        ALL.put(id, new GameInfo(id, name, multi, min, max, price, color, desc));
    }

    static {
        // ---- jeux solo du PC (Store de jeux)
        g("snake", "Snake", false, 1, 1, 30, 0xFF84F06A, "Mange, grandis, ne te mords pas la queue.");
        g("blocks", "Chute de blocs", false, 1, 1, 60, 0xFF22D3EE, "Aligne les blocs qui tombent pour faire des lignes.");
        g("g2048", "2048", false, 1, 1, 40, 0xFFFFB020, "Fusionne les tuiles jusqu'à 2048.");
        g("mines", "Démineur", false, 1, 1, 30, 0xFF9CA3AF, "Trouve toutes les cases sans mine.");
        g("breakout", "Casse-briques", false, 1, 1, 50, 0xFFFF2E88, "Casse toutes les briques avec la balle.");
        g("flappy", "Flappy Bloc", false, 1, 1, 40, 0xFFFACC15, "Passe entre les tuyaux sans les toucher.");
        g("shooter", "Space Raid", false, 1, 1, 120, 0xFFA78BFA, "Détruis les vagues de vaisseaux ennemis.");
        g("runner", "Course infinie", false, 1, 1, 60, 0xFFFB923C, "Saute les obstacles le plus loin possible.");
        // ---- jeux multi de la Console (cartouches)
        g("pong", "Pong", true, 2, 2, 40, 0xFF22D3EE, "Le classique : 7 points pour gagner.");
        g("connect4", "Puissance 4", true, 2, 2, 40, 0xFFFFB020, "Aligne 4 jetons avant l'autre.");
        g("tictactoe", "Morpion", true, 2, 2, 40, 0xFF84F06A, "Aligne 3 symboles.");
        g("tron", "Tron", true, 2, 4, 40, 0xFFFF2E88, "Ne touche aucun mur lumineux.");
        g("battleship", "Bataille navale", true, 2, 2, 40, 0xFF38BDF8, "Coule toute la flotte adverse.");
        g("bomber", "Bombes & briques", true, 2, 4, 40, 0xFFF97316, "Pose des bombes, sois le dernier debout.");
        g("racing", "Mini Racing", true, 2, 4, 40, 0xFFE11D48, "3 tours de circuit, le premier gagne.");
    }

    public static GameInfo get(String id) { return ALL.get(id); }

    /** v9 : jeux de la borne d'arcade -> recherche qui les debloque */
    public static final String[][] ARCADE = {
            {"snake", "arcade"}, {"flappy", "arcade"}, {"breakout", "arcade"},
            {"blocks", "arcade2"}, {"g2048", "arcade2"}, {"mines", "arcade2"},
            {"shooter", "arcade3"}, {"runner", "arcade3"}};

    public static String arcadeNode(String game) {
        for (String[] a : ARCADE) if (a[0].equals(game)) return a[1];
        return null;
    }

    /** couleurs des joueurs (multi) */
    public static final int[] PLAYER_COLORS = {0xFF22D3EE, 0xFFFF2E88, 0xFF84F06A, 0xFFFFB020};
}
