package rebirth.plus.server;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import rebirth.plus.Wild;
import rebirth.plus.data.PlayerData;
import rebirth.plus.net.Net;

import java.util.*;

/**
 * Exploration : nouveaux biomes (mods compris), structures, dimensions, distance a pied / a cheval,
 * et 100 balises cachees par joueur (radar, bip, indices a acheter). Rapporte des Explo coins.
 */
public final class Explore {
    private static final Map<UUID, double[]> LAST = new HashMap<>();

    private Explore() {}

    private static int mult() { CompoundTag s = Logic.data().settings; return s.contains("explo_mult") ? s.getInt("explo_mult") : 100; }

    public static void gainPublic(ServerPlayer p, int base, String why) { gain(p, base, why); }

    private static void gain(ServerPlayer p, int base, String why) {
        long n = Math.max(1, Math.round(base * mult() / 100.0 * rebirth.plus.skill.Powers.coinMult(p, "explo")));
        if (mult() <= 0) return;
        Wallet.add(p, "explo", n, why, true);
        Jobs.earn(p.getUUID(), "explo", n);
        Logic.addXp(p, (int) Math.max(2, n), "exploration");
    }

    private static boolean addTo(CompoundTag t, String key, String v) {
        ListTag l = t.getList(key, Tag.TAG_STRING);
        for (Tag x : l) if (x.getAsString().equals(v)) return false;
        l.add(StringTag.valueOf(v));
        t.put(key, l);
        return true;
    }

    /** position d'une structure trouvee (icone sur la Carte) ; 400 max */
    private static void addPos(CompoundTag t, String id, net.minecraft.core.BlockPos c, String dim) {
        ListTag l = t.getList("spos", Tag.TAG_COMPOUND);
        for (Tag x : l) {
            CompoundTag o = (CompoundTag) x;
            if (o.getString("id").equals(id) && o.getString("d").equals(dim) && Math.abs(o.getInt("x") - c.getX()) < 48 && Math.abs(o.getInt("z") - c.getZ()) < 48) return;
        }
        if (l.size() >= 400) l.remove(0);
        CompoundTag o = new CompoundTag();
        o.putString("id", id); o.putString("d", dim); o.putInt("x", c.getX()); o.putInt("z", c.getZ());
        l.add(o);
        t.put("spos", l);
    }

    public static String pretty(String id) {
        String p = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
        p = p.replace('_', ' ').replace('/', ' ');
        return p.isEmpty() ? id : Character.toUpperCase(p.charAt(0)) + p.substring(1);
    }

    // ------------------------------------------------------------------ chaque seconde
    static void second(ServerPlayer p, PlayerData d) {
        if (p.isSpectator()) return;
        CompoundTag e = d.explore;
        ServerLevel lvl = p.serverLevel();
        BlockPos pos = p.blockPosition();
        // dimension
        String dim = lvl.dimension().location().toString();
        if (addTo(e, "dims", dim) && e.getList("dims", Tag.TAG_STRING).size() > 1) {
            Logic.notify(p, "big", "NOUVELLE DIMENSION", pretty(dim), 0x60A5FA, "✧");
            gain(p, Wild.DIMENSION, "Dimension découverte : " + pretty(dim));
            ExploContracts.progress(p, "dimension", dim, 1);
        }
        // biome
        lvl.getBiome(pos).unwrapKey().ifPresent(k -> {
            String id = k.location().toString();
            if (addTo(e, "biomes", id)) {
                gain(p, Wild.BIOME, "Nouveau biome : " + pretty(id));
                ExploContracts.progress(p, "biome", id, 1);
                ExploContracts.progress(p, "new_biomes", "", 1);
            }
        });
        // structures (toutes les 3 secondes, c'est un peu plus lourd)
        if (d.playSeconds % 3 == 0) {
            try {
                var reg = lvl.registryAccess().registryOrThrow(Registries.STRUCTURE);
                for (Map.Entry<Structure, it.unimi.dsi.fastutil.longs.LongSet> en : lvl.structureManager().getAllStructuresAt(pos).entrySet()) {
                    StructureStart st = lvl.structureManager().getStructureAt(pos, en.getKey());
                    if (st == null || !st.isValid()) continue;
                    ResourceLocation id = reg.getKey(en.getKey());
                    if (id != null) addPos(e, id.toString(), st.getBoundingBox().getCenter(), lvl.dimension().location().toString());
                    if (id != null && addTo(e, "structs", id.toString())) {
                        Logic.notify(p, "big", "STRUCTURE DÉCOUVERTE", pretty(id.toString()), 0x60A5FA, "✧");
                        gain(p, Wild.STRUCTURE, "Structure : " + pretty(id.toString()));
                        ExploContracts.progress(p, "structure", id.toString(), 1);
                    }
                }
            } catch (Exception ignored) {}
        }
        // distance a pied ou a cheval (pas en volant, ni en bateau, ni en elytres)
        double[] last = LAST.get(p.getUUID());
        double x = p.getX(), z = p.getZ();
        LAST.put(p.getUUID(), new double[]{x, z, lvl.dimension().location().hashCode()});
        boolean foot = p.getVehicle() == null ? (!p.getAbilities().flying && !p.isFallFlying() && !p.isSwimming()) : p.getVehicle() instanceof AbstractHorse;
        if (last != null && last[2] == lvl.dimension().location().hashCode() && foot) {
            double dd = Math.hypot(x - last[0], z - last[1]);
            if (dd > 0.2 && dd < 14) {
                ExploContracts.moved(p, p.getVehicle() == null ? "walk" : "horse", dd);
                long cm = e.getLong("dist") + Math.round(dd * 100);
                e.putLong("dist", cm);
                int km = (int) (cm / 100_000);
                if (km > e.getInt("km")) {
                    e.putInt("km", km);
                    gain(p, Wild.PER_KM, km + " km parcourus");
                }
            }
        }
        // v9 : contrats (bateau, altitude)
        if (last != null && last[2] == lvl.dimension().location().hashCode() && p.getVehicle() instanceof net.minecraft.world.entity.vehicle.Boat) {
            double db = Math.hypot(x - last[0], z - last[1]);
            if (db > 0.2 && db < 20) ExploContracts.moved(p, "boat", db);
        }
        ExploContracts.altitude(p);
        // balises (overworld)
        if (lvl.dimension() == net.minecraft.world.level.Level.OVERWORLD) { beacons(p, d, x, z); destination(p, d, x, z); }
        Logic.dirty();
    }

    public static void forget(ServerPlayer p) { LAST.remove(p.getUUID()); }

    // ------------------------------------------------------------------ v7 : destination du jour
    /** un point a 500-1200 blocs de l'endroit ou le joueur etait au debut de sa journee ; l'atteindre rapporte gros */
    static CompoundTag dest(PlayerData d, double x, double z) {
        CompoundTag t = d.v7.getCompound("dest");
        long day = java.time.LocalDate.now(java.time.ZoneId.of("Europe/Paris")).toEpochDay();
        if (t.getLong("day") != day) {
            Random r = new Random(d.explore.getLong("seed") * 13 + day * 104729L);
            double ang = r.nextDouble() * Math.PI * 2, dist = 500 + r.nextDouble() * 700;
            t = new CompoundTag();
            t.putLong("day", day);
            t.putInt("x", (int) Math.round(x + Math.cos(ang) * dist));
            t.putInt("z", (int) Math.round(z + Math.sin(ang) * dist));
            t.putBoolean("done", false);
            d.v7.put("dest", t);
            Logic.dirty();
        }
        return t;
    }

    private static void destination(ServerPlayer p, PlayerData d, double x, double z) {
        CompoundTag t = dest(d, x, z);
        if (t.getBoolean("done")) return;
        if (Math.hypot(t.getInt("x") + 0.5 - x, t.getInt("z") + 0.5 - z) > 12) return;
        t.putBoolean("done", true);
        d.v7.put("dest", t);
        d.v7.putInt("destN", d.v7.getInt("destN") + 1);
        Logic.notify(p, "big", "DESTINATION ATTEINTE !", "Une nouvelle t'attend demain", 0xF59E0B, "⚑");
        p.level().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, net.minecraft.sounds.SoundSource.PLAYERS, 0.7f, 1.2f);
        gain(p, 40, "Destination du jour");
        send(p);
    }

    /** GPS vers la destination du jour */
    static void destGps(ServerPlayer p) {
        PlayerData d = Logic.pd(p);
        CompoundTag t = dest(d, p.getX(), p.getZ());
        CompoundTag w = new CompoundTag();
        w.putString("name", "Destination du jour"); w.putInt("x", t.getInt("x")); w.putInt("z", t.getInt("z"));
        Net.to(p, new Net.Sync("waypoint", w));
        Logic.notify(p, "toast", "Destination du jour", Math.round(Math.hypot(t.getInt("x") - p.getX(), t.getInt("z") - p.getZ())) + " blocs " + direction(t.getInt("x") - p.getX(), t.getInt("z") - p.getZ()), 0xF59E0B, "⚑");
    }

    // ------------------------------------------------------------------ balises
    /** position de la balise i du joueur (meme position a chaque fois : graine du joueur) */
    public static int[] beacon(PlayerData d, int i) {
        long seed = d.explore.getLong("seed");
        if (seed == 0) { seed = new Random().nextLong() | 1; d.explore.putLong("seed", seed); Logic.dirty(); }
        Random r = new Random(seed * 31 + i * 7919L);
        double ang = r.nextDouble() * Math.PI * 2;
        // les 20 premieres pas trop loin, puis de plus en plus loin
        double dist = 150 + (i < 20 ? r.nextDouble() * 800 : i < 60 ? 600 + r.nextDouble() * 1800 : 1500 + r.nextDouble() * 3500);
        return new int[]{(int) Math.round(Math.cos(ang) * dist), (int) Math.round(Math.sin(ang) * dist)};
    }

    private static Set<Integer> found(PlayerData d) {
        Set<Integer> s = new HashSet<>();
        for (int i : d.explore.getIntArray("found")) s.add(i);
        return s;
    }

    private static void beacons(ServerPlayer p, PlayerData d, double x, double z) {
        Set<Integer> f = found(d);
        boolean better = hasItem(p, "better_map");
        int radar = better ? 400 : 160;
        ListTag near = new ListTag();
        for (int i = 0; i < Wild.BEACONS; i++) {
            if (f.contains(i)) continue;
            int[] b = beacon(d, i);
            double dist = Math.hypot(b[0] + 0.5 - x, b[1] + 0.5 - z);
            if (dist < 5) {
                f.add(i);
                d.explore.put("found", new IntArrayTag(new ArrayList<>(f)));
                ExploContracts.progress(p, "beacons", "", 1);
                Logic.notify(p, "big", "BALISE TROUVÉE !", "Balise n°" + (i + 1) + "  •  " + f.size() + " / " + Wild.BEACONS, 0x38BDF8, "✧");
                p.level().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, 1.6f);
                gain(p, Wild.BEACON, "Balise n°" + (i + 1));
                if (f.size() % 10 == 0) gain(p, Wild.BEACON_10, f.size() + " balises trouvées !");
                continue;
            }
            if (dist < radar) {
                CompoundTag c = new CompoundTag();
                c.putInt("i", i); c.putInt("x", b[0]); c.putInt("z", b[1]);
                near.add(c);
            }
        }
        if (d.playSeconds % 2 == 0 || !near.isEmpty()) {
            CompoundTag t = new CompoundTag();
            t.put("near", near);
            t.putInt("found", f.size());
            Net.to(p, new Net.Sync("beacons", t));
        }
    }

    static boolean hasItem(ServerPlayer p, String path) {
        for (var s : p.getInventory().items) if (!s.isEmpty() && rebirth.plus.RebirthPlus.MODID.equals(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace())
                && net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().equals(path)) return true;
        return false;
    }

    /** achat d'un indice : direction et distance de la balise la plus proche + repere GPS */
    static void hint(ServerPlayer p, PlayerData d) {
        if (Wallet.get(p, "explo") < Wild.HINT_PRICE) { Logic.notify(p, "toast", "Pas assez d'Explo coins", "Un indice coûte " + Wild.HINT_PRICE + " ✧", 0xFF5A5A, "✖"); return; }
        Set<Integer> f = found(d);
        int best = -1;
        double bd = Double.MAX_VALUE;
        for (int i = 0; i < Wild.BEACONS; i++) {
            if (f.contains(i)) continue;
            int[] b = beacon(d, i);
            double dist = Math.hypot(b[0] - p.getX(), b[1] - p.getZ());
            if (dist < bd) { bd = dist; best = i; }
        }
        if (best < 0) { Logic.notify(p, "toast", "Bravo !", "Tu as trouvé toutes les balises", 0x38BDF8, "✧"); return; }
        Wallet.add(p, "explo", -Wild.HINT_PRICE, "Indice de balise", false);
        int[] b = beacon(d, best);
        String dir = direction(b[0] - p.getX(), b[1] - p.getZ());
        Logic.notify(p, "big", "INDICE", "Balise n°" + (best + 1) + " : " + Math.round(bd) + " blocs " + dir, 0x38BDF8, "✧");
        CompoundTag t = new CompoundTag();
        t.putString("name", "Balise " + (best + 1)); t.putInt("x", b[0]); t.putInt("z", b[1]);
        Net.to(p, new Net.Sync("waypoint", t));
        send(p);
    }

    public static String direction(double dx, double dz) {
        String[] n = {"au sud", "au sud-ouest", "à l'ouest", "au nord-ouest", "au nord", "au nord-est", "à l'est", "au sud-est"};
        double a = Math.toDegrees(Math.atan2(-dx, dz));
        int k = (int) Math.round(((a % 360) + 360) % 360 / 45.0) % 8;
        return n[k];
    }

    // ------------------------------------------------------------------ synchro pour l'appli Explo
    public static CompoundTag data(ServerPlayer p) {
        PlayerData d = Logic.pd(p);
        CompoundTag t = d.explore.copy();
        t.remove("seed");
        t.putInt("foundCount", found(d).size());
        t.putLong("coins", d.explo);
        t.putLong("earned", d.exploEarned);
        int biomes = 0, structs = 0;
        try {
            biomes = p.serverLevel().registryAccess().registryOrThrow(Registries.BIOME).size();
            structs = p.serverLevel().registryAccess().registryOrThrow(Registries.STRUCTURE).size();
        } catch (Exception ignored) {}
        t.putInt("biomesTotal", biomes);
        t.putInt("structsTotal", structs);
        // v7 : carnet complet (tout ce qui existe, trouve ou non) et destination du jour
        try {
            ListTag ab = new ListTag(), as = new ListTag();
            for (var k : p.serverLevel().registryAccess().registryOrThrow(Registries.BIOME).keySet()) ab.add(StringTag.valueOf(k.toString()));
            for (var k : p.serverLevel().registryAccess().registryOrThrow(Registries.STRUCTURE).keySet()) as.add(StringTag.valueOf(k.toString()));
            t.put("allB", ab); t.put("allS", as);
        } catch (Exception ignored) {}
        CompoundTag ds = p.level().dimension() == net.minecraft.world.level.Level.OVERWORLD ? dest(d, p.getX(), p.getZ()) : d.v7.getCompound("dest");
        t.put("dest", ds.copy());
        t.putInt("destN", d.v7.getInt("destN"));
        return t;
    }

    static void send(ServerPlayer p) { Net.to(p, new Net.Sync("explo", data(p))); }
}
