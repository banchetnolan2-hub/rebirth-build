package rebirth.plus.server.ev;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

/** Ile 5 : TNT Run. Le sol disparait sous les pieds ; dernier debout gagne la manche. */
final class TntRun extends Game {
    static final int X1 = 9196, X2 = 9236, Z1 = -20, Z2 = 20, CX = 9216;
    static final int[] LAYERS = {907, 900, 893, 886};

    final Map<BlockPos, Integer> fading = new HashMap<>();
    int round;
    final Map<UUID, Integer> wins = new HashMap<>();
    int pauseBetween;

    TntRun() { super(5, 102, new int[][]{{9204, 872, -12}, {9204, 868, -12}}); }

    @Override public List<Opt> opts() {
        return List.of(Opt.pick("rounds", "Manches", 0, "1", "3", "5"),
                Opt.pick("speed", "Vitesse du sol", 1, "Lent", "Normal", "Rapide"),
                Opt.pick("size", "Taille de l'arène", 1, "Petite", "Grande"));
    }

    @Override public String how() { return "Le sol disparaît sous tes pieds. Dernier debout gagne !"; }

    int rounds() { return new int[]{1, 3, 5}[opt("rounds")]; }
    int delay() { return new int[]{14, 9, 5}[opt("speed")]; }
    int half() { return opt("size") == 0 ? 12 : 20; }

    void buildFloors() {
        BlockState tnt = Blocks.TNT.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        int h = half();
        for (int y : LAYERS) {
            Ev.fill(X1, y, Z1, X2, y, Z2, tnt);
            if (h < 20) {
                Ev.fill(X1, y, Z1, X2, y, -h - 1, air);
                Ev.fill(X1, y, h + 1, X2, y, Z2, air);
                Ev.fill(X1, y, -h, CX - h - 1, y, h, air);
                Ev.fill(CX + h + 1, y, -h, X2, y, h, air);
            }
        }
        fading.clear();
    }

    void place(List<ServerPlayer> ps) {
        int h = half() - 4;
        List<double[]> spots = new ArrayList<>();
        for (int x = -h; x <= h; x += 8) for (int z = -h; z <= h; z += 8) spots.add(new double[]{CX + x + 0.5, z + 0.5});
        Collections.shuffle(spots);
        int i = 0;
        for (ServerPlayer p : ps) {
            double[] s = spots.get(i++ % spots.size());
            float yaw = (float) Math.toDegrees(Math.atan2(-(CX + 0.5 - s[0]), 0.5 - s[1]));
            Ev.tp(p, s[0], 908, s[1], yaw);
        }
    }

    @Override protected void prepare(List<ServerPlayer> ps) {
        round = 1; wins.clear(); pauseBetween = 0;
        buildFloors();
        place(ps);
    }

    @Override protected void tick(List<ServerPlayer> ps) {
        if (pauseBetween > 0) {
            if (--pauseBetween == 0) {
                buildFloors();
                List<ServerPlayer> back = new ArrayList<>();
                for (UUID u : names.keySet()) {
                    ServerPlayer p = level().getServer().getPlayerList().getPlayer(u);
                    if (p != null) { back.add(p); in.add(u); out.remove(u); }
                }
                place(back);
                state = State.COUNTDOWN; cd = 70;
            }
            return;
        }
        int d = delay();
        for (ServerPlayer p : ps) {
            if (p.getY() < 885 && p.getY() > 870) { eliminate(p, "Tombé !"); Ev.tp(p, CX, 882, 26, 180); continue; }
            for (double ox : new double[]{-0.3, 0.3}) for (double oz : new double[]{-0.3, 0.3}) {
                BlockPos b = BlockPos.containing(p.getX() + ox, p.getY() - 0.5, p.getZ() + oz);
                if (!fading.containsKey(b) && level().getBlockState(b).is(Blocks.TNT)) {
                    fading.put(b, d);
                    level().setBlock(b, Blocks.RED_CONCRETE.defaultBlockState(), 2);
                }
            }
        }
        Iterator<Map.Entry<BlockPos, Integer>> it = fading.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            if (e.getValue() <= 1) { level().setBlock(e.getKey(), Blocks.AIR.defaultBlockState(), 2); it.remove(); }
            else e.setValue(e.getValue() - 1);
        }
        int alive = in.size();
        if (alive == 0 || (names.size() >= 2 && alive <= 1) || (names.size() == 1 && alive == 0)) endRound();
    }

    void endRound() {
        ServerPlayer w = live().isEmpty() ? null : live().get(0);
        if (w != null) {
            wins.merge(w.getUUID(), 1, Integer::sum);
            score.put(w.getUUID(), wins.get(w.getUUID()));
            Ev.title(around(), "Manche " + round + " : " + w.getGameProfile().getName(), rounds() > 1 ? "Manches gagnées : " + wins.get(w.getUUID()) : "", 0xFFD700);
            Ev.tp(w, CX, 882, 26, 180);
        }
        int need = rounds() / 2 + 1;
        boolean over = round >= rounds() || (w != null && wins.get(w.getUUID()) >= need && rounds() > 1);
        if (over) { finishByScore(); return; }
        round++;
        in.clear();
        pauseBetween = 100;
    }

    @Override protected void fell(ServerPlayer p) { eliminate(p, "Tombé !"); Ev.tp(p, CX, 882, 26, 180); }

    @Override protected void cleanup() { buildFloors(); pauseBetween = 0; }

    @Override public List<String[]> board() {
        List<String[]> r = new ArrayList<>();
        List<UUID> l = new ArrayList<>(names.keySet());
        l.sort((a, b) -> {
            int c = Integer.compare(wins.getOrDefault(b, 0), wins.getOrDefault(a, 0));
            return c != 0 ? c : Boolean.compare(in.contains(b), in.contains(a));
        });
        for (UUID u : l) r.add(new String[]{names.get(u), (rounds() > 1 ? wins.getOrDefault(u, 0) + " manche(s)" : "") + (in.contains(u) ? "  ✔" : "")});
        return r;
    }

    @Override protected String[] hud(ServerPlayer p) {
        if (pauseBetween > 0) return new String[]{"Manche suivante…", "Manche " + (round) + " / " + rounds()};
        return new String[]{"💥 Encore en vie : " + in.size() + " / " + names.size(), rounds() > 1 ? "Manche " + round + " / " + rounds() + "  •  tes manches : " + wins.getOrDefault(p.getUUID(), 0) : "Ne t'arrête pas !"};
    }
}
