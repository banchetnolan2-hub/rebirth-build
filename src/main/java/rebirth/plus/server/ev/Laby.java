package rebirth.plus.server.ev;

import net.minecraft.server.level.ServerPlayer;

/** Ile 8 : le Labyrinthe. Plaque d'entree -> plaque d'arrivee. */
final class Laby extends SoloGame {
    Laby() { super(8, 106, new int[][]{{-12, 872, -9228}, {-12, 868, -9228}}); }
    @Override public String how() { return "Trouve la sortie le plus vite possible ! (plaque à l'entrée)"; }
    @Override String plateObjective() { return "lbev"; }
    @Override double[] lobby() { return new double[]{0.5, 881, -9218.5, 0}; }
    @Override void startRun(ServerPlayer p, Run r, boolean tourney) { if (tourney) Ev.tp(p, 0.5, 881, -9215.5, 0); }
    @Override int tickRun(ServerPlayer p, Run r, int plate) { return plate == FINISH ? 1 : 0; }
    @Override void retry(ServerPlayer p, Run r) { Ev.tp(p, 0.5, 881, -9215.5, 0); }
    @Override String progress(Run r) { return "dans le labyrinthe"; }
}
