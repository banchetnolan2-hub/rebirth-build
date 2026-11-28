package rebirth.plus.server.ev;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import rebirth.plus.Catalog;
import rebirth.plus.server.Logic;

import java.util.*;

/**
 * v6 : un event d'ile, entierement en Java (remplace les blocs de commande).
 * Cycle : IDLE -> COUNTDOWN -> RUNNING (pause possible) -> ENDED (vainqueur affiche) -> IDLE.
 */
public abstract class Game {
    public enum State { IDLE, COUNTDOWN, RUNNING, PAUSED, ENDED }

    /** un reglage de l'appli admin */
    public record Opt(String key, String label, int min, int max, int step, int def, String[] names) {
        public static Opt num(String k, String l, int min, int max, int step, int def) { return new Opt(k, l, min, max, step, def, null); }
        public static Opt pick(String k, String l, int def, String... names) { return new Opt(k, l, 0, names.length - 1, 1, def, names); }
    }

    public static final String[] DIFF = {"Facile", "Normal", "Difficile"};
    public static final String[] KITS = {"Aucun", "Épée", "Arc", "Épée + arc", "Complet"};

    public final Catalog.Island isl;
    public final String key;
    /** rayon (en blocs) de l'ile : on y est « sur l'ile » */
    public final int radius;
    /** anciens blocs de commande en boucle de l'ile (a couper) */
    final int[][] oldLoops;

    public State state = State.IDLE;
    int cd, endTimer;
    /** ticks de jeu ecoules (fige pendant la pause) */
    public int t;
    /** joueurs de la partie en cours (ordre d'inscription) */
    public final LinkedHashSet<UUID> in = new LinkedHashSet<>();
    /** joueurs elimines / arrives (gardes pour le classement) */
    public final LinkedHashSet<UUID> out = new LinkedHashSet<>();
    /** inscriptions manuelles (vide = tout le monde present sur l'ile) */
    public final LinkedHashSet<String> reg = new LinkedHashSet<>();
    public final Set<String> regOff = new HashSet<>();
    /** equipes : nom -> 0 rouge / 1 bleu */
    public final Map<String, Integer> teams = new LinkedHashMap<>();
    public final Map<UUID, Integer> score = new HashMap<>();
    public final Map<UUID, String> names = new HashMap<>();
    public String winner = "";
    public String announce = "";
    /** ce que montrent les ecrans : 0 auto, 1 scores, 2 vainqueur, 3 annonce */
    public int screenMode = 0;
    /** mode tournoi pour les jeux solo */
    public boolean tourney = true;

    protected Game(int num, int radius, int[][] oldLoops) {
        this.isl = Catalog.ISLANDS[num - 1];
        this.key = isl.key();
        this.radius = radius;
        this.oldLoops = oldLoops;
    }

    // ------------------------------------------------------------------ a definir par chaque ile
    public abstract List<Opt> opts();
    /** comment lancer, affiche dans l'appli */
    public abstract String how();
    /** prepare l'arene et place les joueurs (debut du compte a rebours) */
    protected abstract void prepare(List<ServerPlayer> ps);
    /** « GO ! » */
    protected void go(List<ServerPlayer> ps) {}
    /** chaque tick pendant la partie */
    protected abstract void tick(List<ServerPlayer> ps);
    /** fin de partie / arret : remettre l'arene en etat */
    protected abstract void cleanup();
    /** ligne 1 et 2 du bandeau pour ce joueur */
    protected abstract String[] hud(ServerPlayer p);
    /** jeux solo en continu (hors partie) : appele chaque tick */
    protected void idleTick() {}
    /** true si le jeu utilise des equipes */
    public boolean teamGame() { return false; }
    /** duree max (ticks, 0 = sans limite) */
    protected int timeLimit() { return 0; }
    /** a la fin du temps : qui gagne ? (par defaut le meilleur score) */
    protected void timeUp() { finishByScore(); }
    /** classement affiche (lignes « nom : valeur »), meilleur en premier */
    public List<String[]> board() {
        List<UUID> l = new ArrayList<>(names.keySet());
        l.sort((a, b) -> Integer.compare(score.getOrDefault(b, 0), score.getOrDefault(a, 0)));
        List<String[]> r = new ArrayList<>();
        for (UUID u : l) r.add(new String[]{names.get(u), String.valueOf(score.getOrDefault(u, 0))});
        return r;
    }

    // ------------------------------------------------------------------ reglages
    public int opt(String k) {
        for (Opt o : opts()) if (o.key().equals(k)) {
            String sk = "ev_" + key + "_" + k;
            CompoundTag s = Logic.data().settings;
            return s.contains(sk) ? Math.max(o.min(), Math.min(o.max(), s.getInt(sk))) : o.def();
        }
        return 0;
    }

    public void setOpt(String k, int v) {
        for (Opt o : opts()) if (o.key().equals(k)) {
            Logic.data().settings.putInt("ev_" + key + "_" + k, Math.max(o.min(), Math.min(o.max(), v)));
            Logic.dirty();
        }
    }

    // ------------------------------------------------------------------ cycle de vie
    public boolean running() { return state == State.COUNTDOWN || state == State.RUNNING || state == State.PAUSED; }

    public boolean onIsle(ServerPlayer p) {
        if (p.level() != Ev.level()) return false;
        double dx = p.getX() - isl.x(), dz = p.getZ() - isl.z();
        return dx * dx + dz * dz <= (double) radius * radius && p.getY() > 560;
    }

    /** joueurs qui vont jouer : inscrits a la main, sinon tous ceux presents sur l'ile */
    public List<ServerPlayer> candidates() {
        List<ServerPlayer> l = new ArrayList<>();
        for (ServerPlayer p : Ev.players()) {
            String n = p.getGameProfile().getName();
            if (regOff.contains(n)) continue;
            if (reg.contains(n) || (reg.isEmpty() && onIsle(p))) l.add(p);
        }
        return l;
    }

    public String launch() {
        if (running()) return "Déjà en cours";
        List<ServerPlayer> ps = candidates();
        if (ps.isEmpty()) return "Personne sur l'île (ou aucun inscrit)";
        in.clear(); out.clear(); score.clear(); names.clear(); winner = ""; t = 0;
        for (ServerPlayer p : ps) {
            in.add(p.getUUID()); names.put(p.getUUID(), p.getGameProfile().getName());
            if (!onIsle(p)) Ev.tp(p, isl.x() + 0.5, isl.y(), isl.z() + 0.5, 180);
            Ev.arrive(this, p);
        }
        if (teamGame()) balanceMissing(ps);
        try { prepare(ps); } catch (Exception e) { Ev.log("prepare " + key, e); }
        giveKit(ps);
        state = State.COUNTDOWN; cd = 70;
        return null;
    }

    public void pause() {
        if (state == State.RUNNING) state = State.PAUSED;
        else if (state == State.PAUSED) state = State.RUNNING;
    }

    public void stop() {
        if (!running() && state != State.ENDED) return;
        try { cleanup(); } catch (Exception e) { Ev.log("cleanup " + key, e); }
        for (ServerPlayer p : live()) Ev.clearKit(p);
        state = State.IDLE; in.clear();
        Ev.title(around(), "Event arrêté", isl.name(), 0xFF5A5A);
    }

    /** chaque tick serveur */
    void serverTick() {
        switch (state) {
            case IDLE -> { try { idleTick(); } catch (Exception e) { Ev.log("idle " + key, e); } }
            case COUNTDOWN -> {
                List<ServerPlayer> ps = live();
                if (cd == 60 || cd == 40 || cd == 20) {
                    String n = String.valueOf(cd / 20);
                    Ev.title(ps, n, isl.name(), cd == 60 ? 0xFF5555 : cd == 40 ? 0xFFAA00 : 0xFFFF55);
                    Ev.sound(ps, "minecraft:block.note_block.bit", 1f);
                }
                if (--cd <= 0) {
                    state = State.RUNNING;
                    Ev.title(ps, "GO !", "", 0x55FF55);
                    Ev.sound(ps, "minecraft:block.note_block.pling", 2f);
                    try { go(ps); } catch (Exception e) { Ev.log("go " + key, e); }
                }
            }
            case RUNNING -> {
                t++;
                List<ServerPlayer> ps = live();
                try { tick(ps); } catch (Exception e) { Ev.log("tick " + key, e); }
                if (state == State.RUNNING && timeLimit() > 0 && t >= timeLimit()) timeUp();
            }
            case PAUSED -> { if (t % 20 == 0) for (ServerPlayer p : live()) Ev.freeze(p); }
            case ENDED -> { if (--endTimer <= 0) state = State.IDLE; }
        }
    }

    /** les joueurs encore en jeu et connectes */
    public List<ServerPlayer> live() {
        List<ServerPlayer> l = new ArrayList<>();
        for (UUID u : in) {
            ServerPlayer p = Logic.server().getPlayerList().getPlayer(u);
            if (p != null) l.add(p);
        }
        return l;
    }

    /** tous les joueurs presents sur l'ile (spectateurs compris) */
    public List<ServerPlayer> around() {
        List<ServerPlayer> l = new ArrayList<>();
        for (ServerPlayer p : Ev.players()) if (onIsle(p) || in.contains(p.getUUID())) l.add(p);
        return l;
    }

    public void eliminate(ServerPlayer p, String why) {
        if (!in.remove(p.getUUID())) return;
        out.add(p.getUUID());
        com.mojang.logging.LogUtils.getLogger().info("[REBIRTH events] {} : {} elimine ({}) a y={}", key, p.getGameProfile().getName(), why, (int) p.getY());
        Ev.clearKit(p);
        Ev.title(List.of(p), "Éliminé", why, 0xFF5A5A);
    }

    /** zone sous l'ile ou on a le droit d'etre (ex. puits du dropper) */
    protected boolean fallOk(ServerPlayer p) { return false; }

    /** tombe sous l'ile pendant la partie */
    protected void fell(ServerPlayer p) {
        eliminate(p, "Chute !");
        Ev.tp(p, isl.x() + 0.5, isl.y(), isl.z() + 0.5, 180);
    }

    /** mort pendant la partie (la salle de controle le ramene sur l'ile) */
    protected void died(ServerPlayer p) { eliminate(p, "Mort"); }

    // ------------------------------------------------------------------ fin de partie
    /** gagnant(s) annonces, points evpts (+3 gagnant, +1 participant), XP */
    protected void finish(Collection<ServerPlayer> winners, String label) {
        if (state == State.ENDED || state == State.IDLE) return;
        List<String> wn = new ArrayList<>();
        for (ServerPlayer w : winners) wn.add(w.getGameProfile().getName());
        winner = label != null ? label : wn.isEmpty() ? "Personne" : String.join(", ", wn);
        Set<UUID> all = new HashSet<>(names.keySet());
        for (UUID u : all) {
            ServerPlayer p = Logic.server().getPlayerList().getPlayer(u);
            if (p == null) continue;
            boolean won = winners.contains(p);
            Ev.addPoints(p, won ? 3 : 1);
            Ev.clearKit(p);
        }
        for (ServerPlayer w : winners) Ev.firework(w);
        Ev.title(around(), "VICTOIRE : " + winner, isl.name(), 0xFFD700);
        Logic.notifyAll("toast", isl.name() + " : terminé", "Vainqueur : " + winner, 0xFFD700, "★");
        try { cleanup(); } catch (Exception e) { Ev.log("cleanup " + key, e); }
        in.clear();
        state = State.ENDED; endTimer = 200;
    }

    protected void finishByScore() {
        int best = Integer.MIN_VALUE;
        for (UUID u : names.keySet()) best = Math.max(best, score.getOrDefault(u, 0));
        List<ServerPlayer> w = new ArrayList<>();
        for (UUID u : names.keySet()) if (score.getOrDefault(u, 0) == best) {
            ServerPlayer p = Logic.server().getPlayerList().getPlayer(u);
            if (p != null) w.add(p);
        }
        finish(w, null);
    }

    protected void finishTeam(int team) {
        List<ServerPlayer> w = new ArrayList<>();
        for (UUID u : names.keySet()) {
            ServerPlayer p = Logic.server().getPlayerList().getPlayer(u);
            if (p != null && team(p) == team) w.add(p);
        }
        finish(w, team == 0 ? "Équipe ROUGE" : "Équipe BLEUE");
    }

    // ------------------------------------------------------------------ equipes
    public int team(ServerPlayer p) { return teams.getOrDefault(p.getGameProfile().getName(), 0); }

    public void autoTeams(List<ServerPlayer> ps) {
        teams.clear();
        List<ServerPlayer> l = new ArrayList<>(ps);
        Collections.shuffle(l);
        for (int i = 0; i < l.size(); i++) teams.put(l.get(i).getGameProfile().getName(), i % 2);
    }

    void balanceMissing(List<ServerPlayer> ps) {
        int[] c = new int[2];
        for (ServerPlayer p : ps) if (teams.containsKey(p.getGameProfile().getName())) c[team(p)]++;
        for (ServerPlayer p : ps) if (!teams.containsKey(p.getGameProfile().getName())) {
            int tm = c[0] <= c[1] ? 0 : 1; teams.put(p.getGameProfile().getName(), tm); c[tm]++;
        }
    }

    // ------------------------------------------------------------------ kit
    void giveKit(List<ServerPlayer> ps) {
        int k = hasKit() ? opt("kit") : 0;
        if (k == 0) return;
        for (ServerPlayer p : ps) Ev.kit(p, k, teamGame() ? team(p) : -1);
    }

    boolean hasKit() { for (Opt o : opts()) if (o.key().equals("kit")) return true; return false; }

    // ------------------------------------------------------------------ synchro
    public String timer() {
        if (state == State.COUNTDOWN) return "Départ dans " + (cd / 20 + 1);
        if (state == State.ENDED) return "Terminé";
        if (state == State.IDLE) return "";
        int ticks = timeLimit() > 0 ? Math.max(0, timeLimit() - t) : t;
        return Ev.time(ticks) + (state == State.PAUSED ? "  (pause)" : "");
    }

    CompoundTag sync(boolean admin) {
        CompoundTag c = new CompoundTag();
        c.putString("key", key); c.putString("name", isl.name());
        c.putString("state", state.name()); c.putString("timer", timer());
        c.putString("winner", winner); c.putString("ann", announce); c.putInt("screen", screenMode);
        c.putInt("x", isl.x()); c.putInt("y", isl.y()); c.putInt("z", isl.z());
        c.putInt("n", in.size());
        ListTag b = new ListTag();
        int i = 0;
        for (String[] row : board()) {
            if (i++ >= 8) break;
            CompoundTag r = new CompoundTag(); r.putString("n", row[0]); r.putString("v", row[1]);
            if (teamGame()) r.putInt("t", teams.getOrDefault(row[0], -1));
            b.add(r);
        }
        c.put("board", b);
        if (admin) {
            c.putString("how", how());
            c.putBoolean("teams", teamGame());
            ListTag os = new ListTag();
            for (Opt o : opts()) {
                CompoundTag ot = new CompoundTag();
                ot.putString("k", o.key()); ot.putString("l", o.label());
                ot.putInt("min", o.min()); ot.putInt("max", o.max()); ot.putInt("step", o.step()); ot.putInt("v", opt(o.key()));
                if (o.names() != null) { ListTag nl = new ListTag(); for (String s : o.names()) nl.add(StringTag.valueOf(s)); ot.put("names", nl); }
                os.add(ot);
            }
            c.put("opts", os);
            ListTag rl = new ListTag(); for (String s : reg) rl.add(StringTag.valueOf(s)); c.put("reg", rl);
            ListTag ro = new ListTag(); for (String s : regOff) ro.add(StringTag.valueOf(s)); c.put("off", ro);
            CompoundTag tm = new CompoundTag(); teams.forEach(tm::putInt); c.put("tm", tm);
            ListTag here = new ListTag(); for (ServerPlayer p : candidates()) here.add(StringTag.valueOf(p.getGameProfile().getName())); c.put("here", here);
        }
        return c;
    }

    /** bandeau d'un joueur en partie */
    CompoundTag hudFor(ServerPlayer p) {
        CompoundTag c = new CompoundTag();
        c.putString("t", isl.name());
        String[] l;
        if (state == State.COUNTDOWN) l = new String[]{"Départ dans " + (cd / 20 + 1) + "…", how()};
        else if (state == State.PAUSED) l = new String[]{"⏸ PAUSE", "L'admin a mis la partie en pause"};
        else { try { l = hud(p); } catch (Exception e) { l = new String[]{"", ""}; } }
        c.putString("a", l.length > 0 ? l[0] : "");
        c.putString("b", l.length > 1 ? l[1] : "");
        c.putString("c", timer());
        if (teamGame()) c.putInt("team", team(p));
        return c;
    }

    protected ServerLevel level() { return Ev.level(); }
    protected void survivalBack(ServerPlayer p) { if (p.gameMode.getGameModeForPlayer() == GameType.SPECTATOR) p.setGameMode(GameType.ADVENTURE); }
}
