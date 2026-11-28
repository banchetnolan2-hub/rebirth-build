package rebirth.plus.server.ev;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import rebirth.plus.server.Logic;

import java.util.*;

/**
 * Jeux « chacun son essai » (labyrinthe, parcours, dropper, elytres) :
 * en continu toute la journee (record de l'ile), ou en tournoi lance par l'admin (depart commun, classement).
 */
abstract class SoloGame extends Game implements Solo {
    static final class Run { int t; int cp; int lap; }
    static final int START = 100, FINISH = 200;

    final Map<UUID, Run> runs = new HashMap<>();     // essais solo
    final Map<UUID, Run> truns = new HashMap<>();    // essais du tournoi
    final Map<UUID, Integer> done = new LinkedHashMap<>();

    SoloGame(int num, int radius, int[][] old) { super(num, radius, old); }

    // ------------------------------------------------------------------ a definir
    /** objectif de score mis par les plaques (100 depart, 200 arrivee, 1..n checkpoints), ou null */
    abstract String plateObjective();
    /** x, y, z, yaw de l'attente du tournoi */
    abstract double[] lobby();
    /** debut d'un essai (solo ou tournoi) */
    void startRun(ServerPlayer p, Run r, boolean tourney) {}
    /** chaque tick d'un essai : 0 continue, 1 arrive, -1 rate */
    abstract int tickRun(ServerPlayer p, Run r, int plate);
    /** fin d'un essai (reussi ou non) */
    void endRun(ServerPlayer p, boolean ok) {}
    /** en tournoi, un essai rate : on repart (par defaut du depart, chrono continue) */
    void retry(ServerPlayer p, Run r) { startRun(p, r, true); }
    /** depart sans plaque (ex. sauter dans le puits) */
    boolean autoStart(ServerPlayer p) { return false; }
    /** texte de progression pour le bandeau */
    abstract String progress(Run r);

    @Override public List<Opt> opts() { return List.of(Opt.num("min", "Temps limite du tournoi (min)", 1, 20, 1, 5)); }
    @Override protected int timeLimit() { return opt("min") * 1200; }

    int plate(ServerPlayer p) {
        String o = plateObjective();
        if (o == null) return 0;
        int v = Logic.score(p.getScoreboardName(), o);
        if (v == Integer.MIN_VALUE || v == 0) return 0;
        Ev.setScore(p.getScoreboardName(), o, 0);
        return v;
    }

    // ------------------------------------------------------------------ record de l'ile
    int record() { CompoundTag s = Logic.data().settings; return s.contains("ev_rec_" + key) ? s.getInt("ev_rec_" + key) : 0; }
    String recordName() { return Logic.data().settings.getString("ev_recn_" + key); }

    void solved(ServerPlayer p, int ticks) {
        Ev.addPoints(p, 2);
        int rec = record();
        if (rec == 0 || ticks < rec) {
            Logic.data().settings.putInt("ev_rec_" + key, ticks);
            Logic.data().settings.putString("ev_recn_" + key, p.getGameProfile().getName());
            Logic.dirty();
            Ev.addPoints(p, 3);
            Ev.title(List.of(p), "NOUVEAU RECORD !", Ev.chrono(ticks), 0xFFD700);
            Logic.notifyAll("toast", "Record : " + isl.name(), p.getGameProfile().getName() + " en " + Ev.chrono(ticks), 0xFFD700, "★");
            Ev.firework(p);
        } else Ev.title(List.of(p), "Arrivée !", Ev.chrono(ticks) + "  (record : " + Ev.chrono(rec) + ")", 0x55FF55);
    }

    // ------------------------------------------------------------------ solo, en continu
    @Override protected void idleTick() { soloTick(); }

    void soloTick() {
        for (ServerPlayer p : Ev.players()) {
            if (in.contains(p.getUUID())) continue;
            Run r = runs.get(p.getUUID());
            if (r == null) {
                if (!onIsle(p)) continue;
                if (autoStart(p) || plate(p) == START) { r = new Run(); runs.put(p.getUUID(), r); startRun(p, r, false); }
                continue;
            }
            if (!onIsle(p)) { runs.remove(p.getUUID()); endRun(p, false); continue; }
            r.t++;
            int pl = plate(p);
            if (pl == START) { r.t = 0; r.cp = 0; r.lap = 0; startRun(p, r, false); continue; }
            int st = tickRun(p, r, pl);
            if (st == 1) { runs.remove(p.getUUID()); endRun(p, true); solved(p, r.t); }
            else if (st == -1) { runs.remove(p.getUUID()); endRun(p, false); Ev.title(List.of(p), "Raté !", "Recommence quand tu veux", 0xFF5555); }
        }
    }

    @Override public Object soloRun(ServerPlayer p) { return runs.get(p.getUUID()); }
    @Override public void soloQuit(ServerPlayer p) { runs.remove(p.getUUID()); truns.remove(p.getUUID()); }

    // ------------------------------------------------------------------ tournoi
    @Override protected void prepare(List<ServerPlayer> ps) {
        truns.clear(); done.clear();
        double[] l = lobby();
        int i = 0;
        for (ServerPlayer p : ps) {
            runs.remove(p.getUUID());
            Ev.tp(p, l[0] + (i % 3) - 1, l[1], l[2] + (i / 3), (float) l[3]);
            i++;
        }
    }

    @Override protected void go(List<ServerPlayer> ps) {
        for (ServerPlayer p : ps) { Run r = new Run(); truns.put(p.getUUID(), r); plate(p); startRun(p, r, true); }
    }

    @Override protected void tick(List<ServerPlayer> ps) {
        soloTick();
        for (ServerPlayer p : ps) {
            Run r = truns.get(p.getUUID());
            if (r == null) continue;
            r.t = t;
            int pl = plate(p);
            if (pl == START) pl = 0;
            int st = tickRun(p, r, pl);
            if (st == 1) {
                done.put(p.getUUID(), t);
                score.put(p.getUUID(), 100000 - t);
                endRun(p, true);
                int place = done.size();
                Ev.title(around(), p.getGameProfile().getName() + " : " + place + (place == 1 ? "er" : "e"), Ev.chrono(t), 0xFFD700);
                if (record() == 0 || t < record()) solved(p, t);
                in.remove(p.getUUID()); out.add(p.getUUID());
            } else if (st == -1) retry(p, r);
        }
        if (in.isEmpty()) finishRace();
    }

    void finishRace() {
        if (done.isEmpty()) { finish(List.of(), "Personne n'a fini"); return; }
        UUID first = done.keySet().iterator().next();
        ServerPlayer w = Logic.server().getPlayerList().getPlayer(first);
        finish(w == null ? List.of() : List.of(w), names.get(first));
    }

    @Override protected void timeUp() { finishRace(); }

    @Override protected void fell(ServerPlayer p) {
        Run r = truns.get(p.getUUID());
        if (r != null) retry(p, r); else { double[] l = lobby(); Ev.tp(p, l[0], l[1], l[2], (float) l[3]); }
    }

    @Override protected void died(ServerPlayer p) {}

    @Override protected void cleanup() {
        for (ServerPlayer p : live()) { endRun(p, false); double[] l = lobby(); Ev.tp(p, l[0], l[1], l[2], (float) l[3]); }
        truns.clear();
    }

    @Override public List<String[]> board() {
        List<String[]> r = new ArrayList<>();
        if (state == State.IDLE || state == State.ENDED) {
            if (record() > 0) r.add(new String[]{"Record : " + recordName(), Ev.chrono(record())});
            if (state == State.IDLE) return r;
        }
        int i = 1;
        for (var e : done.entrySet()) r.add(new String[]{i++ + ". " + names.get(e.getKey()), Ev.chrono(e.getValue())});
        for (UUID u : in) { Run run = truns.get(u); r.add(new String[]{"   " + names.get(u), run == null ? "" : progress(run)}); }
        return r;
    }

    @Override protected String[] hud(ServerPlayer p) {
        Run r = truns.get(p.getUUID());
        boolean tourney = r != null;
        if (r == null) r = runs.get(p.getUUID());
        if (r == null) return new String[]{"", ""};
        String rec = record() > 0 ? "Record : " + Ev.chrono(record()) + " (" + recordName() + ")" : "Pas encore de record";
        return new String[]{"⏱ " + Ev.chrono(r.t) + "   •   " + progress(r), tourney ? "Tournoi • arrivés : " + done.size() + " / " + names.size() : rec};
    }
}
