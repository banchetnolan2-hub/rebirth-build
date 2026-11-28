package rebirth.plus.server;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;
import rebirth.plus.data.PlayerData;
import rebirth.plus.net.Net;
import rebirth.plus.skill.Skills;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

/**
 * Contrats d'explorateur (v9) : 3 missions a la fois (4 avec « Carnet de route »), sur le modele des contrats d'usine TECH.
 * Etat : PlayerData.v7.ec = {list:[{k,t,n,h,r}], rr:jour du dernier changement, done:nombre}.
 */
public final class ExploContracts {
    private ExploContracts() {}

    /** kind : type ; target : biome / structure / dimension / altitude (vide = n'importe) ; need/have : quantite (km en metres) */
    public record C(String kind, String target, int need, int have, int reward) {
        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("k", kind); t.putString("t", target); t.putInt("n", need); t.putInt("h", have); t.putInt("r", reward);
            return t;
        }

        static C load(CompoundTag t) { return new C(t.getString("k"), t.getString("t"), t.getInt("n"), t.getInt("h"), t.getInt("r")); }
    }

    public static final List<String> KINDS = List.of("biome", "structure", "y_low", "y_high", "walk_km", "horse_km", "boat_km",
            "dimension", "beacons", "sleep", "chest", "new_biomes");

    private static CompoundTag ec(PlayerData d) {
        CompoundTag t = d.v7.getCompound("ec");
        d.v7.put("ec", t);
        return t;
    }

    public static List<C> list(ServerPlayer p) {
        List<C> l = new ArrayList<>();
        PlayerData d = Logic.pd(p);
        if (!d.v7.contains("ec")) return l;
        for (Tag x : d.v7.getCompound("ec").getList("list", Tag.TAG_COMPOUND)) l.add(C.load((CompoundTag) x));
        return l;
    }

    private static void save(ServerPlayer p, List<C> l) {
        ListTag t = new ListTag();
        for (C c : l) t.add(c.save());
        ec(Logic.pd(p)).put("list", t);
        Logic.dirty();
    }

    public static int done(ServerPlayer p) { return Logic.pd(p).v7.getCompound("ec").getInt("done"); }

    public static int slots(ServerPlayer p) { return Skills.has(p, "explo", "contrat4") ? 4 : 3; }

    public static int reward(ServerPlayer p, int base) {
        return Skills.has(p, "explo", "contrats_elite") ? (int) Math.round(base * 1.5) : base;
    }

    /** pour les tests et l'admin : remplace la case slot */
    public static void put(ServerPlayer p, int slot, C c) {
        List<C> l = list(p);
        while (l.size() <= slot) l.add(c);
        l.set(slot, c);
        save(p, l);
    }

    /** complete les cases vides (rien sans le noeud « Vagabond ») */
    public static void fill(ServerPlayer p) {
        if (!Skills.has(p, "explo", "vagabond")) return;
        List<C> l = list(p);
        boolean changed = false;
        while (l.size() < slots(p)) {
            Set<String> used = new HashSet<>();
            for (C c : l) used.add(c.kind());
            C c = roll(p, new Random(), used);
            if (c == null) break;
            l.add(c);
            changed = true;
        }
        if (changed) save(p, l);
    }

    // ------------------------------------------------------------------ tirage
    static C roll(ServerPlayer p, Random r, Set<String> avoid) {
        List<String> kinds = new ArrayList<>(KINDS);
        Collections.shuffle(kinds, r);
        for (String k : kinds) {
            if (avoid.contains(k)) continue;
            C c = make(p, k, r);
            if (c != null) return c;
        }
        // tout est deja pris : on autorise un doublon de type
        return make(p, "walk_km", r);
    }

    private static C make(ServerPlayer p, String k, Random r) {
        PlayerData d = Logic.pd(p);
        switch (k) {
            case "biome" -> {
                String id = pick(r, unknownBiomes(p.server, d));
                return id == null ? null : new C(k, id, 1, 0, reward(p, 60));
            }
            case "structure" -> {
                String id = pick(r, unknownStructures(p.server, d));
                return id == null ? null : new C(k, id, 1, 0, reward(p, 90));
            }
            case "dimension" -> {
                Set<String> seen = set(d.explore, "dims");
                List<String> l = new ArrayList<>();
                for (ServerLevel lv : p.server.getAllLevels()) {
                    String id = lv.dimension().location().toString();
                    if (!seen.contains(id)) l.add(id);
                }
                String id = pick(r, l);
                return id == null ? null : new C(k, id, 1, 0, reward(p, 120));
            }
            case "y_low" -> { boolean deep = r.nextBoolean(); return new C(k, deep ? "-900" : "-500", 1, 0, reward(p, deep ? 110 : 70)); }
            case "y_high" -> { return new C(k, "600", 1, 0, reward(p, 70)); }
            case "walk_km" -> { int km = 1 + r.nextInt(5); return new C(k, "", km * 1000, 0, reward(p, 25 * km)); }
            case "horse_km" -> { int km = 1 + r.nextInt(3); return new C(k, "", km * 1000, 0, reward(p, 20 * km + 10)); }
            case "boat_km" -> { int km = 1 + r.nextInt(3); return new C(k, "", km * 1000, 0, reward(p, 20 * km + 10)); }
            case "beacons" -> {
                int left = rebirth.plus.Wild.BEACONS - d.explore.getIntArray("found").length;
                if (left <= 0) return null;
                int n = Math.min(left, 1 + r.nextInt(3));
                return new C(k, "", n, 0, reward(p, 30 * n));
            }
            case "sleep" -> { return new C(k, "", 1, 0, reward(p, 40)); }
            case "chest" -> { int n = 2 + r.nextInt(4); return new C(k, "", n, 0, reward(p, 15 * n)); }
            case "new_biomes" -> {
                if (unknownBiomes(p.server, d).size() < 4) return null;
                int n = 2 + r.nextInt(3);
                return new C(k, "", n, 0, reward(p, 35 * n));
            }
        }
        return null;
    }

    private static String pick(Random r, List<String> l) { return l.isEmpty() ? null : l.get(r.nextInt(l.size())); }

    private static Set<String> set(CompoundTag t, String key) {
        Set<String> s = new HashSet<>();
        for (Tag x : t.getList(key, Tag.TAG_STRING)) s.add(x.getAsString());
        return s;
    }

    /** biomes qui peuvent vraiment apparaitre dans une dimension du serveur (mods compris) */
    private static Set<Holder<Biome>> possible(MinecraftServer s) {
        Set<Holder<Biome>> all = new HashSet<>();
        for (ServerLevel lv : s.getAllLevels()) all.addAll(lv.getChunkSource().getGenerator().getBiomeSource().possibleBiomes());
        return all;
    }

    static List<String> unknownBiomes(MinecraftServer s, PlayerData d) {
        Set<String> seen = set(d.explore, "biomes");
        List<String> l = new ArrayList<>();
        for (Holder<Biome> b : possible(s)) b.unwrapKey().ifPresent(k -> { String id = k.location().toString(); if (!seen.contains(id)) l.add(id); });
        Collections.sort(l);
        return l;
    }

    static List<String> unknownStructures(MinecraftServer s, PlayerData d) {
        Set<String> seen = set(d.explore, "structs");
        Set<Holder<Biome>> bio = possible(s);
        var reg = s.registryAccess().registryOrThrow(Registries.STRUCTURE);
        List<String> l = new ArrayList<>();
        for (Structure st : reg) {
            ResourceLocation id = reg.getKey(st);
            if (id == null || seen.contains(id.toString())) continue;
            boolean can = false;
            for (Holder<Biome> b : st.biomes()) if (bio.contains(b)) { can = true; break; }
            if (can) l.add(id.toString());
        }
        Collections.sort(l);
        return l;
    }

    // ------------------------------------------------------------------ progression
    public static void progress(ServerPlayer p, String kind, String target, int amount) {
        if (!Skills.has(p, "explo", "vagabond")) return;
        List<C> l = list(p);
        boolean changed = false;
        for (int i = 0; i < l.size(); i++) {
            C c = l.get(i);
            if (!c.kind().equals(kind) || !(c.target().isEmpty() || c.target().equals(target))) continue;
            C n = new C(c.kind(), c.target(), c.need(), Math.min(c.need(), c.have() + amount), c.reward());
            changed = true;
            if (n.have() >= n.need()) {
                complete(p, n);
                Set<String> used = new HashSet<>();
                for (int j = 0; j < l.size(); j++) if (j != i) used.add(l.get(j).kind());
                used.add(c.kind());
                C nx = roll(p, new Random(), used);
                l.set(i, nx);
            } else l.set(i, n);
        }
        if (changed) { save(p, l); send(p); }
    }

    private static void complete(ServerPlayer p, C c) {
        CompoundTag t = ec(Logic.pd(p));
        t.putInt("done", t.getInt("done") + 1);
        Logic.notify(p, "big", "CONTRAT RÉUSSI !", title(c) + "  •  +" + c.reward() + " ✧", 0x34D399, "✧");
        p.level().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, net.minecraft.sounds.SoundSource.PLAYERS, 0.7f, 1.3f);
        Explore.gainPublic(p, c.reward(), "Contrat : " + title(c));
    }

    /** coffre de structure ouvert */
    public static void chestOpened(ServerPlayer p, net.minecraft.core.BlockPos pos) {
        CompoundTag t = ec(Logic.pd(p));
        ListTag l = t.getList("chests", Tag.TAG_STRING);
        String k = p.level().dimension().location() + "|" + pos.getX() + "," + pos.getY() + "," + pos.getZ();
        for (Tag x : l) if (x.getAsString().equals(k)) return;
        l.add(StringTag.valueOf(k));
        while (l.size() > 2000) l.remove(0);
        t.put("chests", l);
        progress(p, "chest", "", 1);
    }

    /** altitude (chaque seconde) */
    public static void altitude(ServerPlayer p) {
        double y = p.getY();
        if (y < -900) progress(p, "y_low", "-900", 1);
        if (y < -500) progress(p, "y_low", "-500", 1);
        if (y > 600 && y < rebirth.plus.skill.Powers.ISLAND_Y) progress(p, "y_high", "600", 1);
    }

    /** distance parcourue : mode walk / horse / boat, en blocs */
    public static void moved(ServerPlayer p, String mode, double blocks) {
        CompoundTag t = ec(Logic.pd(p));
        String key = "m_" + mode;
        double acc = t.getDouble(key) + blocks;
        int whole = (int) acc;
        t.putDouble(key, acc - whole);
        if (whole > 0) progress(p, mode + "_km", "", whole);
    }

    /** dormir dans un biome ou l'on n'a jamais dormi */
    public static void slept(ServerPlayer p) {
        p.serverLevel().getBiome(p.blockPosition()).unwrapKey().ifPresent(k -> {
            CompoundTag t = ec(Logic.pd(p));
            ListTag l = t.getList("slept", Tag.TAG_STRING);
            String id = k.location().toString();
            for (Tag x : l) if (x.getAsString().equals(id)) return;
            l.add(StringTag.valueOf(id));
            t.put("slept", l);
            progress(p, "sleep", "", 1);
        });
    }

    // ------------------------------------------------------------------ changer un contrat
    static long today() { return LocalDate.now(ZoneId.of("Europe/Paris")).toEpochDay(); }

    public static String reroll(ServerPlayer p, int slot) {
        List<C> l = list(p);
        if (slot < 0 || slot >= l.size()) return "Contrat introuvable";
        CompoundTag t = ec(Logic.pd(p));
        if (t.getLong("rr") == today() + 1) return "Déjà changé aujourd'hui";
        Set<String> used = new HashSet<>();
        for (C c : l) used.add(c.kind());
        C n = roll(p, new Random(), used);
        if (n == null) return "Aucun autre contrat";
        l.set(slot, n);
        t.putLong("rr", today() + 1);
        save(p, l);
        send(p);
        return null;
    }

    // ------------------------------------------------------------------ affichage
    public static String title(C c) {
        return switch (c.kind()) {
            case "biome" -> "Trouver le biome " + Explore.pretty(c.target());
            case "structure" -> "Trouver : " + Explore.pretty(c.target());
            case "dimension" -> "Visiter : " + Explore.pretty(c.target());
            case "y_low" -> "Descendre sous Y " + c.target();
            case "y_high" -> "Monter au-dessus de Y " + c.target();
            case "walk_km" -> "Marcher " + c.need() / 1000 + " km";
            case "horse_km" -> "Chevaucher " + c.need() / 1000 + " km";
            case "boat_km" -> "Naviguer " + c.need() / 1000 + " km";
            case "beacons" -> "Trouver " + c.need() + " balise(s)";
            case "sleep" -> "Dormir dans un nouveau biome";
            case "chest" -> "Ouvrir " + c.need() + " coffres de structure";
            case "new_biomes" -> "Découvrir " + c.need() + " nouveaux biomes";
            default -> c.kind();
        };
    }

    public static void send(ServerPlayer p) {
        fill(p);
        CompoundTag t = new CompoundTag();
        ListTag l = new ListTag();
        for (C c : list(p)) {
            CompoundTag x = c.save();
            x.putString("title", title(c));
            boolean km = c.kind().endsWith("_km");
            x.putString("prog", km ? String.format(Locale.FRANCE, "%.1f / %d km", c.have() / 1000.0, c.need() / 1000) : c.have() + " / " + c.need());
            l.add(x);
        }
        t.put("list", l);
        t.putBoolean("rr", ec(Logic.pd(p)).getLong("rr") != today() + 1);
        t.putInt("done", done(p));
        t.putBoolean("on", Skills.has(p, "explo", "vagabond"));
        Net.to(p, new Net.Sync("ec", t));
    }
}
