package rebirth.tech.logic;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraftforge.server.ServerLifecycleHooks;
import rebirth.tech.Research;
import rebirth.tech.compat.PlusBridge;
import rebirth.tech.data.TechData;

import java.util.*;

/**
 * Les tech coins : une monnaie gagnee SANS vendre de ressources.
 * Sources : recherches terminees, paliers d'energie produite, contrats d'usine.
 */
public final class TechEconomy {
    private TechEconomy() {}

    /** paliers d'energie produite au total (RF) et leur recompense */
    public static final long[] TIERS = {100_000L, 1_000_000L, 10_000_000L, 100_000_000L, 1_000_000_000L, 10_000_000_000L, 100_000_000_000L};
    public static final int[] TIER_REWARD = {10, 25, 50, 100, 200, 400, 800};

    /** types de contrats : id, libelle, recherche requise, cible min/max, tech coins par unite */
    public record Kind(String id, String label, String node, int min, int max, double perUnit, String icon) {}

    public static final Map<String, Kind> KINDS = new LinkedHashMap<>();

    private static void k(String id, String label, String node, int min, int max, double per, String icon) {
        KINDS.put(id, new Kind(id, label, node, min, max, per, icon));
    }

    static {
        k("energy", "Produire de l'énergie", "electricity", 50, 400, 0.08, "combustion_generator");
        k("crush", "Broyer des minerais", "crushing", 32, 128, 0.25, "crusher");
        k("research", "Cycles de recherche", "research", 8, 32, 0.9, "research_station");
        k("smelt", "Cuire à la fonderie", "smelting", 32, 128, 0.22, "foundry");
        k("wash", "Laver des minerais", "washing", 32, 128, 0.3, "washer");
        k("farm", "Récoltes de la ferme", "agriculture", 32, 128, 0.2, "farm");
        k("recycle", "Objets recyclés", "recycling", 16, 64, 0.4, "recycler");
        k("quarry", "Blocs creusés (foreuse)", "drilling", 128, 512, 0.06, "quarry");
        k("mob", "Butins de monstres", "mobfarm", 16, 64, 0.5, "mob_farm");
        k("assemble", "Assemblages", "assembly", 2, 8, 6, "assembler_controller");
        k("press", "Plaques press\u00e9es", "workshop", 32, 128, 0.2, "plate_press");
        k("compact", "Blocs compact\u00e9s", "industry", 16, 64, 0.35, "compactor");
        k("arc", "Cuissons au four \u00e0 arc", "industry", 64, 256, 0.12, "arc_furnace");
        k("mix", "M\u00e9langes au malaxeur", "industry", 32, 128, 0.2, "mixer");
        // v9
        k("roll", "Tiges laminées", "rolling", 32, 128, 0.2, "rolling_mill");
        k("draw", "Fils tréfilés", "drawing", 32, 128, 0.2, "wire_drawer");
        k("circuits", "Pièces électroniques", "circuit_factory", 16, 64, 0.5, "circuit_factory");
        k("refine", "Goudron raffiné", "refinery", 32, 128, 0.2, "refinery");
        k("chem", "Produits chimiques", "chem_plant", 16, 64, 0.4, "chemical_plant");
        k("line", "Pièces montées à la chaîne", "assembly_line", 8, 32, 1.5, "assembly_line");
        k("greenhouse", "Récoltes de la serre", "greenhouse", 32, 128, 0.2, "greenhouse");
    }

    public static final int SLOTS = 3, REROLL_PRICE = 3;

    // ------------------------------------------------------------------ gains
    public static void addCoins(UUID id, long n, String reason) {
        addCoins(id, n, reason, true);
    }

    /** job = compte pour le metier Tech (faux pour la Bourse et les dons) */
    public static void addCoins(UUID id, long n, String reason, boolean job) {
        if (id == null || n <= 0) return;
        if (job) PlusBridge.jobEarn(id, n);
        TechData data = TechData.get();
        TechData.P p = data.of(id);
        p.coins += n;
        p.earned += n;
        p.osDirty = true;
        data.setDirty();
        ServerPlayer sp = online(id);
        if (sp != null) {
            if (!PlusBridge.toast(sp, "Tech coins", "+" + n + " ✦  " + reason, 0x22D3EE, "✦"))
                sp.displayClientMessage(Component.literal("✦ +" + n + " tech coins : " + reason).withStyle(ChatFormatting.AQUA), true);
        }
    }

    /** une recherche vient d'etre terminee */
    public static void research(ServerPlayer p, Research.Node n) {
        addCoins(p.getUUID(), Math.max(5, n.cost() / 5), "recherche « " + n.name() + " »");
    }

    /** energie produite par une machine d'un joueur (appele toutes les secondes, regroupe) */
    public static void produced(UUID id, long rf) {
        if (id == null || rf <= 0) return;
        TechData data = TechData.get();
        TechData.P p = data.of(id);
        p.produced += rf;
        p.energyAcc += rf;
        if (p.energyAcc >= 1000) {
            int k = (int) Math.min(Integer.MAX_VALUE, p.energyAcc / 1000);
            p.energyAcc -= k * 1000L;
            job(id, "energy", k);
        }
        while (p.tier < TIERS.length && p.produced >= TIERS[p.tier]) {
            int r = TIER_REWARD[p.tier];
            p.tier++;
            addCoins(id, r, "palier d'énergie " + rfShort(TIERS[p.tier - 1]));
        }
        p.osDirty = true;
        data.setDirty();
    }

    /** une machine du joueur a termine une action qui compte pour les contrats */
    public static void job(UUID id, String kind, int n) {
        if (id == null || n <= 0) return;
        TechData data = TechData.get();
        TechData.P p = data.of(id);
        ensure(p, RandomSource.create());
        for (TechData.Contract c : p.contracts) {
            if (!c.kind.equals(kind) || c.done()) continue;
            c.progress = Math.min(c.target, c.progress + n);
            p.osDirty = true;
            data.setDirty();
            if (c.done()) {
                ServerPlayer sp = online(id);
                if (sp != null && !PlusBridge.toast(sp, "Contrat rempli !", KINDS.get(kind).label() + " — récupère " + c.reward + " ✦ sur ta tablette", 0x22D3EE, "✔"))
                    sp.displayClientMessage(Component.literal("✔ Contrat rempli : récupère " + c.reward + " tech coins sur ta tablette").withStyle(ChatFormatting.AQUA), false);
            }
        }
    }

    // ------------------------------------------------------------------ contrats
    public static List<Kind> available(TechData.P p) {
        List<Kind> l = new ArrayList<>();
        for (Kind k : KINDS.values()) if (p.done.contains(k.node())) l.add(k);
        return l;
    }

    public static TechData.Contract roll(TechData.P p, RandomSource r, Set<String> avoid) {
        List<Kind> l = available(p);
        List<Kind> pool = new ArrayList<>(l);
        pool.removeIf(k -> avoid.contains(k.id()));
        if (pool.isEmpty()) pool = l;
        Kind k = pool.get(r.nextInt(pool.size()));
        int target = k.min() + r.nextInt(k.max() - k.min() + 1);
        if (target >= 32) target = Math.round(target / 8f) * 8;
        int reward = (int) Math.max(5, Math.round(target * k.perUnit()));
        return new TechData.Contract(k.id(), target, reward);
    }

    /** complete les contrats manquants ; renvoie true si la liste a change */
    public static boolean ensure(TechData.P p, RandomSource r) {
        boolean ch = false;
        while (p.contracts.size() < SLOTS) {
            Set<String> used = new HashSet<>();
            for (TechData.Contract c : p.contracts) used.add(c.kind);
            p.contracts.add(roll(p, r, used));
            ch = true;
        }
        if (ch) p.osDirty = true;
        return ch;
    }

    public static String claim(ServerPlayer sp, int slot) {
        TechData data = TechData.get();
        TechData.P p = data.of(sp.getUUID());
        if (slot < 0 || slot >= p.contracts.size()) return "Contrat introuvable";
        TechData.Contract c = p.contracts.get(slot);
        if (!c.done()) return "Ce contrat n'est pas encore rempli";
        Set<String> used = new HashSet<>();
        for (TechData.Contract o : p.contracts) if (o != c) used.add(o.kind);
        used.add(c.kind);
        p.contracts.set(slot, roll(p, sp.getRandom(), used));
        data.setDirty();
        addCoins(sp.getUUID(), Math.max(1, Math.round(c.reward * PlusBridge.setting("contract_mult", 100) / 100.0)), "contrat d'usine");
        return null;
    }

    public static String reroll(ServerPlayer sp, int slot) {
        TechData data = TechData.get();
        TechData.P p = data.of(sp.getUUID());
        if (slot < 0 || slot >= p.contracts.size()) return "Contrat introuvable";
        TechData.Contract c = p.contracts.get(slot);
        if (c.done()) return "Récupère d'abord la récompense";
        if (p.coins < REROLL_PRICE) return "Il te faut " + REROLL_PRICE + " tech coins";
        p.coins -= REROLL_PRICE;
        Set<String> used = new HashSet<>();
        for (TechData.Contract o : p.contracts) used.add(o.kind);
        p.contracts.set(slot, roll(p, sp.getRandom(), used));
        p.osDirty = true;
        data.setDirty();
        return null;
    }

    // ------------------------------------------------------------------ outils
    public static ServerPlayer online(UUID id) {
        var s = ServerLifecycleHooks.getCurrentServer();
        return s == null ? null : s.getPlayerList().getPlayer(id);
    }

    public static String rfShort(long v) {
        if (v >= 1_000_000_000L) return (v / 1_000_000_000L) + " G RF";
        if (v >= 1_000_000L) return (v / 1_000_000L) + " M RF";
        if (v >= 1000L) return (v / 1000L) + " k RF";
        return v + " RF";
    }
}
