package rebirth.tech;

import java.util.*;

/** L'arbre de recherche : chaque noeud debloque des blocs ou des bonus. */
public final class Research {
    public record Node(String id, String name, String desc, int cost, int x, int y, List<String> requires, List<String> unlocks, int color) {}

    public static final Map<String, Node> NODES = new LinkedHashMap<>();
    /** id de bloc -> noeud qui le debloque */
    public static final Map<String, String> BLOCK_NODE = new HashMap<>();

    private static void n(String id, String name, String desc, int cost, int x, int y, String[] req, String[] unlocks, int color) {
        NODES.put(id, new Node(id, name, desc, cost, x, y, List.of(req), List.of(unlocks), color));
        for (String b : unlocks) BLOCK_NODE.put(b, id);
    }

    private static final String[] NONE = {};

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
        n("replication", "R\u00e9plication", "Copie n'importe quel objet\u2026 contre une \u00e9nergie folle.", 2500, 9, 0, new String[]{"antimatter", "digital"}, new String[]{"replicator"}, 0xFFE879F9);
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
