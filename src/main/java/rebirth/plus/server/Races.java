package rebirth.plus.server;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.vehicle.Boat;
import rebirth.plus.data.PlayerData;
import rebirth.plus.net.Net;

import java.util.*;

/**
 * v5 : courses chronometrees. On cree un circuit en posant des points de passage la ou on se trouve
 * (a pied, en bateau ou en avion). Ensuite tout le monde peut le courir : depart dans 3 s,
 * il faut passer pres de chaque point dans l'ordre. Meilleurs temps par circuit.
 */
public final class Races {
    private Races() {}

    static final class Run { String circuit; int next; long start; boolean started; }
    static final Map<UUID, Run> RUNS = new HashMap<>();
    static final Map<UUID, ListTag> DRAFT = new HashMap<>();

    static CompoundTag all() { CompoundTag t = Logic.data().adventure.getCompound("races"); Logic.data().adventure.put("races", t); return t; }

    static int radius(String type) { return type.equals("pied") ? 5 : type.equals("bateau") ? 10 : 16; }

    static void handle(ServerPlayer p, PlayerData d, String action, CompoundTag a) {
        UUID me = p.getUUID();
        switch (action) {
            case "race_sync" -> {}
            case "race_point" -> {
                ListTag l = DRAFT.computeIfAbsent(me, k -> new ListTag());
                if (l.size() >= 40) return;
                CompoundTag pt = new CompoundTag(); pt.putInt("x", p.getBlockX()); pt.putInt("y", p.getBlockY()); pt.putInt("z", p.getBlockZ());
                l.add(pt);
                Logic.notify(p, "toast", "Point " + l.size() + " ajouté", p.getBlockX() + " " + p.getBlockY() + " " + p.getBlockZ(), 0x22C55E, "⚑");
            }
            case "race_undo" -> { ListTag l = DRAFT.get(me); if (l != null && !l.isEmpty()) l.remove(l.size() - 1); }
            case "race_save" -> {
                ListTag l = DRAFT.remove(me);
                String name = a.getString("name").replaceAll("[^\\p{L}\\p{N} '\\-]", "").trim();
                String type = List.of("pied", "bateau", "avion").contains(a.getString("type")) ? a.getString("type") : "pied";
                if (l == null || l.size() < 2 || name.isEmpty()) { Logic.notify(p, "toast", "Circuit incomplet", "Il faut un nom et au moins 2 points", 0xFF5A5A, "✖"); return; }
                if (name.length() > 24) name = name.substring(0, 24);
                CompoundTag c = new CompoundTag();
                c.putString("name", name); c.putString("type", type); c.putString("by", d.name); c.putString("byu", me.toString());
                c.putString("dim", p.level().dimension().location().toString());
                c.put("pts", l); c.put("best", new ListTag());
                all().put(Long.toString(System.currentTimeMillis(), 36), c);
                Logic.dirty();
                Logic.notify(p, "big", "Circuit créé !", name + " (" + l.size() + " points)", 0x22C55E, "⚑");
            }
            case "race_cancel" -> DRAFT.remove(me);
            case "race_del" -> {
                CompoundTag c = all().getCompound(a.getString("id"));
                if (c.isEmpty() || !(c.getString("byu").equals(me.toString()) || p.hasPermissions(2))) return;
                all().remove(a.getString("id"));
                Logic.dirty();
            }
            case "race_start" -> {
                CompoundTag c = all().getCompound(a.getString("id"));
                if (c.isEmpty()) return;
                if (!p.level().dimension().location().toString().equals(c.getString("dim"))) { Logic.notify(p, "toast", "Mauvaise dimension", "Ce circuit est dans une autre dimension", 0xFF5A5A, "✖"); return; }
                CompoundTag first = c.getList("pts", Tag.TAG_COMPOUND).getCompound(0);
                double dist = Math.sqrt(p.distanceToSqr(first.getInt("x") + 0.5, first.getInt("y"), first.getInt("z") + 0.5));
                if (dist > 30) { Logic.notify(p, "toast", "Trop loin du départ", "Va au point de départ (" + first.getInt("x") + " " + first.getInt("z") + ")", 0xFF5A5A, "✖"); return; }
                if (!c.getString("type").equals("pied") && p.getVehicle() == null) { Logic.notify(p, "toast", "Monte dans ton véhicule", "Course en " + c.getString("type"), 0xFF5A5A, "✖"); return; }
                Run r = new Run(); r.circuit = a.getString("id"); r.next = 1; r.start = System.currentTimeMillis() + 3000;
                RUNS.put(me, r);
            }
            case "race_quit" -> RUNS.remove(me);
            default -> { return; }
        }
        send(p);
    }

    /** chaque tick (toutes les 2) : points de passage, chrono */
    static void tick() {
        if (RUNS.isEmpty()) return;
        long now = System.currentTimeMillis();
        for (var e : new ArrayList<>(RUNS.entrySet())) {
            ServerPlayer p = Logic.server().getPlayerList().getPlayer(e.getKey());
            Run r = e.getValue();
            CompoundTag c = all().getCompound(r.circuit);
            if (p == null || c.isEmpty()) { RUNS.remove(e.getKey()); continue; }
            ListTag pts = c.getList("pts", Tag.TAG_COMPOUND);
            if (!r.started) {
                if (now >= r.start) { r.started = true; Logic.notify(p, "big", "PARTEZ !", c.getString("name"), 0x22C55E, "⚑"); send(p); }
                continue;
            }
            if (!c.getString("type").equals("pied") && p.getVehicle() == null) { RUNS.remove(e.getKey()); Logic.notify(p, "toast", "Course annulée", "Tu es descendu de ton véhicule", 0xFF5A5A, "✖"); send(p); continue; }
            CompoundTag pt = pts.getCompound(r.next);
            double dx = pt.getInt("x") + 0.5 - p.getX(), dy = pt.getInt("y") - p.getY(), dz = pt.getInt("z") + 0.5 - p.getZ();
            p.serverLevel().sendParticles(p, ParticleTypes.END_ROD, true, pt.getInt("x") + 0.5, pt.getInt("y") + 1, pt.getInt("z") + 0.5, 6, 0.4, 2, 0.4, 0.01);
            int rad = radius(c.getString("type"));
            if (dx * dx + dz * dz <= rad * rad && Math.abs(dy) <= rad + 4) {
                r.next++;
                p.playNotifySound(net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, net.minecraft.sounds.SoundSource.PLAYERS, 1f, 1.5f);
                if (r.next >= pts.size()) { finish(p, r, c, now - r.start); RUNS.remove(e.getKey()); }
                send(p);
            }
        }
    }

    static void finish(ServerPlayer p, Run r, CompoundTag c, long ms) {
        String name = Logic.pd(p).name;
        ListTag best = c.getList("best", Tag.TAG_COMPOUND);
        long prev = -1;
        for (Tag x : best) if (((CompoundTag) x).getString("n").equals(name)) prev = ((CompoundTag) x).getLong("ms");
        boolean record = best.isEmpty() || ms < best.getCompound(0).getLong("ms");
        if (prev < 0 || ms < prev) {
            best.removeIf(x -> ((CompoundTag) x).getString("n").equals(name));
            CompoundTag e = new CompoundTag(); e.putString("n", name); e.putLong("ms", ms);
            best.add(e);
            best.sort(Comparator.comparingLong(x -> ((CompoundTag) x).getLong("ms")));
            while (best.size() > 10) best.remove(best.size() - 1);
            c.put("best", best);
            Logic.dirty();
        }
        String t = fmt(ms);
        Logic.notify(p, "big", record ? "RECORD DU CIRCUIT !" : "Arrivée !", c.getString("name") + " en " + t, record ? 0xFFD700 : 0x22C55E, "⚑");
        if (record) for (ServerPlayer o : Logic.server().getPlayerList().getPlayers())
            if (o != p) Logic.notify(o, "toast", "Nouveau record", name + " : " + c.getString("name") + " en " + t, 0xFFD700, "⚑");
        Logic.addXp(p, 20, "course");
    }

    static String fmt(long ms) { return String.format("%d:%02d.%d", ms / 60000, (ms / 1000) % 60, (ms / 100) % 10); }

    static void send(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        t.put("all", all().copy());
        ListTag dr = DRAFT.get(p.getUUID());
        if (dr != null) t.put("draft", dr.copy());
        Run r = RUNS.get(p.getUUID());
        if (r != null) {
            CompoundTag run = new CompoundTag();
            run.putString("id", r.circuit); run.putInt("next", r.next); run.putLong("start", r.start);
            CompoundTag pt = all().getCompound(r.circuit).getList("pts", Tag.TAG_COMPOUND).getCompound(Math.min(r.next, all().getCompound(r.circuit).getList("pts", Tag.TAG_COMPOUND).size() - 1));
            run.put("pt", pt);
            run.putInt("total", all().getCompound(r.circuit).getList("pts", Tag.TAG_COMPOUND).size());
            t.put("run", run);
        }
        Net.to(p, new Net.Sync("races", t));
    }

    static void logout(ServerPlayer p) { RUNS.remove(p.getUUID()); DRAFT.remove(p.getUUID()); }
}
