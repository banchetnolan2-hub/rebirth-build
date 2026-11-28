package rebirth.plus.server.ev;

import net.minecraft.server.level.ServerPlayer;

/** Ile 2 : le Parcours. Plaque verte, 3 checkpoints, arrivee en haut de la tour. */
final class Parcours extends SoloGame {
    static final double[][] CP = {{-7167.5, 883, 6928.5}, {-7177.5, 899, 6920.5}, {-7179.5, 915, 6907.5}, {-7168.5, 930, 6899.5}};
    Parcours() { super(2, 96, new int[][]{{-7190, 873, 6898}, {-7190, 869, 6898}}); }
    @Override public String how() { return "Monte en haut de la tour ! (plaque verte au pied)"; }
    @Override String plateObjective() { return "pkev"; }
    @Override double[] lobby() { return new double[]{-7167.5, 882, 6932.5, 180}; }
    @Override void startRun(ServerPlayer p, Run r, boolean tourney) { if (tourney) Ev.tp(p, CP[0][0], CP[0][1], CP[0][2], 180); }
    @Override int tickRun(ServerPlayer p, Run r, int plate) {
        if (plate >= 1 && plate <= 3 && plate > r.cp) { r.cp = plate; Ev.sound(java.util.List.of(p), "minecraft:entity.experience_orb.pickup", 1.4f); }
        if (plate == FINISH) return 1;
        if (p.getY() < 881 && p.getY() > 840) { double[] c = CP[r.cp]; Ev.tp(p, c[0], c[1], c[2], p.getYRot()); }
        return 0;
    }
    @Override void retry(ServerPlayer p, Run r) { double[] c = CP[r.cp]; Ev.tp(p, c[0], c[1], c[2], 180); }
    @Override String progress(Run r) { return "checkpoint " + r.cp + "/3"; }
}
