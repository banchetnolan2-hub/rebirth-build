package rebirth.plus.server.ev;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Ile 4 : course de bateaux sur glace. Tours, checkpoints, turbos. */
final class CourseGlace extends Game {
    /** zones : cp1, cp2, cp3, ligne d'arrivee (x1,z1,x2,z2) */
    static final int[][] CP = {{-6855, -7169, -6845, -7167}, {-6913, -7207, -6911, -7197}, {-6979, -7169, -6969, -7167}, {-6913, -7139, -6911, -7129}};
    static final int Y = 880;

    final Map<UUID, int[]> prog = new HashMap<>(); // {tour fini, prochain checkpoint 0..3}
    final Map<UUID, Integer> done = new LinkedHashMap<>(); // arrivee -> temps
    final List<Boat> boats = new ArrayList<>();

    CourseGlace() { super(4, 124, new int[][]{{-6934, 872, -7178}, {-6934, 868, -7178}}); }

    @Override public List<Opt> opts() {
        return List.of(Opt.num("laps", "Tours", 1, 10, 1, 3),
                Opt.num("limit", "Temps limite (min)", 2, 20, 1, 6),
                Opt.pick("turbo", "Turbos aux checkpoints", 0, "Non", "Oui"));
    }

    @Override public String how() { return opt("laps") + " tours en bateau, 3 checkpoints dans l'ordre"; }
    @Override protected int timeLimit() { return opt("limit") * 1200; }

    int laps() { return opt("laps"); }

    @Override protected void prepare(List<ServerPlayer> ps) {
        prog.clear(); done.clear();
        cleanupBoats();
        Ev.fill(-6914, 881, -7138, -6914, 883, -7130, Blocks.BARRIER.defaultBlockState());
        List<double[]> spots = new ArrayList<>();
        for (int i = 0; i < 6; i++) for (double z : new double[]{-7135.5, -7131.5}) spots.add(new double[]{-6915.5 - 3 * i, z});
        Collections.shuffle(spots);
        int i = 0;
        for (ServerPlayer p : ps) {
            double[] s = spots.get(i % spots.size());
            double off = (i / spots.size()) * -1.5;
            i++;
            Ev.tp(p, s[0] + off, 881, s[1], -90);
            Boat b = new Boat(EntityType.BOAT, level());
            b.setPos(s[0] + off, 881.3, s[1]);
            b.setYRot(-90);
            b.setVariant(Boat.Type.SPRUCE);
            b.addTag("rc_boat");
            level().addFreshEntity(b);
            boats.add(b);
            p.startRiding(b, true);
            prog.put(p.getUUID(), new int[]{0, 0});
        }
    }

    @Override protected void go(List<ServerPlayer> ps) {
        Ev.fill(-6914, 881, -7138, -6914, 883, -7130, Blocks.AIR.defaultBlockState());
    }

    static boolean inBox(ServerPlayer p, int[] b) {
        return p.getX() >= b[0] && p.getX() <= b[2] + 1 && p.getZ() >= b[1] && p.getZ() <= b[3] + 1 && p.getY() >= Y && p.getY() <= Y + 4;
    }

    @Override protected void tick(List<ServerPlayer> ps) {
        for (ServerPlayer p : ps) {
            int[] pr = prog.get(p.getUUID());
            if (pr == null) continue;
            if (inBox(p, CP[pr[1]])) {
                if (opt("turbo") == 1 && p.getVehicle() instanceof Boat b) {
                    Vec3 v = b.getDeltaMovement();
                    b.setDeltaMovement(v.x * 2.2, v.y, v.z * 2.2);
                    Ev.sound(List.of(p), "minecraft:entity.firework_rocket.launch", 1.4f);
                }
                if (pr[1] < 3) {
                    pr[1]++;
                    Ev.sound(List.of(p), "minecraft:entity.experience_orb.pickup", 1.6f);
                } else {
                    pr[0]++; pr[1] = 0;
                    if (pr[0] >= laps()) { arrive(p); continue; }
                    Ev.title(List.of(p), pr[0] == laps() - 1 ? "DERNIER TOUR !" : "TOUR " + (pr[0] + 1) + " / " + laps(), "", pr[0] == laps() - 1 ? 0xFFAA00 : 0x55FFFF);
                    Ev.sound(List.of(p), "minecraft:block.note_block.pling", 1.6f);
                }
            }
            // remonter dans un bateau si on en est sorti
            if (p.getVehicle() == null && t % 40 == 0) {
                Boat b = new Boat(EntityType.BOAT, level());
                b.setPos(p.getX(), p.getY() + 0.3, p.getZ());
                b.setYRot(p.getYRot());
                b.setVariant(Boat.Type.SPRUCE);
                b.addTag("rc_boat");
                level().addFreshEntity(b);
                boats.add(b);
                p.startRiding(b, true);
            }
        }
        if (in.isEmpty()) finishRace();
    }

    void arrive(ServerPlayer p) {
        done.put(p.getUUID(), t);
        int place = done.size();
        score.put(p.getUUID(), 1000 - place);
        Ev.title(around(), p.getGameProfile().getName() + " : " + place + (place == 1 ? "er" : "e"), "en " + Ev.chrono(t), 0xFFD700);
        if (place == 1) Ev.firework(p);
        if (p.getVehicle() != null) { Entity v = p.getVehicle(); p.stopRiding(); v.discard(); }
        in.remove(p.getUUID()); out.add(p.getUUID());
    }

    void finishRace() {
        if (done.isEmpty()) { finish(List.of(), "Personne n'a fini"); return; }
        UUID first = done.keySet().iterator().next();
        ServerPlayer w = level().getServer().getPlayerList().getPlayer(first);
        finish(w == null ? List.of() : List.of(w), names.get(first));
    }

    @Override protected void timeUp() { finishRace(); }

    @Override protected void cleanup() {
        cleanupBoats();
        Ev.fill(-6914, 881, -7138, -6914, 883, -7130, Blocks.AIR.defaultBlockState());
    }

    void cleanupBoats() {
        for (Boat b : boats) if (b.isAlive()) { b.ejectPassengers(); b.discard(); }
        boats.clear();
        for (Entity e : level().getEntities(EntityType.BOAT, x -> x.getTags().contains("rc_boat"))) { e.ejectPassengers(); e.discard(); }
    }

    int progress(UUID u) { int[] p = prog.get(u); return p == null ? 0 : p[0] * 4 + p[1]; }

    @Override public List<String[]> board() {
        List<String[]> r = new ArrayList<>();
        int i = 1;
        for (var e : done.entrySet()) r.add(new String[]{i++ + ". " + names.get(e.getKey()), Ev.chrono(e.getValue())});
        List<UUID> racing = new ArrayList<>(in);
        racing.sort((a, b) -> Integer.compare(progress(b), progress(a)));
        for (UUID u : racing) { int[] p = prog.get(u); r.add(new String[]{i++ + ". " + names.get(u), p == null ? "" : "tour " + Math.min(laps(), p[0] + 1) + "/" + laps()}); }
        return r;
    }

    @Override protected String[] hud(ServerPlayer p) {
        int[] pr = prog.get(p.getUUID());
        if (pr == null) return new String[]{"", ""};
        int place = done.size() + 1;
        for (UUID u : in) if (!u.equals(p.getUUID()) && progress(u) > progress(p.getUUID())) place++;
        return new String[]{"🚤 Tour " + Math.min(laps(), pr[0] + 1) + "/" + laps() + "   ⚑ " + (pr[1] == 3 ? "Ligne" : "Checkpoint " + (pr[1] + 1) + "/3"),
                "Position : " + place + (place == 1 ? "er" : "e") + " / " + names.size()};
    }
}
