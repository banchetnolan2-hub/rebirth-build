package rebirth.plus.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import rebirth.plus.data.PlayerData;
import rebirth.plus.net.Net;

import java.security.SecureRandom;
import java.util.*;

/**
 * v5 : Casino (tout est tire au sort cote serveur). Mises directement en pieces, sans limite.
 * Machines a sous (jackpot progressif commun), roulette europeenne, blackjack, Crash, Mines, Plinko,
 * courses de chevaux, poker Texas Hold'em a plusieurs. Classement des plus gros gains de la semaine.
 */
public final class Casino {
    private Casino() {}

    static final SecureRandom R = new SecureRandom();

    static CompoundTag c() { return Logic.data().casino; }

    static long jackpot() { return Math.max(5000, c().getLong("jackpot")); }

    // ------------------------------------------------------------------ outils
    static boolean bet(ServerPlayer p, PlayerData d, long bet) {
        if (bet < 1) return false;
        if (d.coins < bet) { Logic.notify(p, "toast", "Pas assez de pièces", "Tu as " + d.coins + " ◎", 0xFF5A5A, "✖"); return false; }
        d.coins -= bet;
        c().putLong("played", c().getLong("played") + bet);
        Logic.dirty();
        return true;
    }

    static void win(ServerPlayer p, PlayerData d, long bet, long win, String game) {
        if (win > 0) { d.coins += win; d.earned += Math.max(0, win - bet); }
        long gain = win - bet;
        if (Math.abs(gain) >= 200) d.addBank((gain >= 0 ? "+" : "") + gain + "  Casino : " + game);
        if (gain > 0) record(d.name, gain, game);
        if (gain >= 5000) {
            for (ServerPlayer o : Logic.server().getPlayerList().getPlayers())
                Logic.notify(o, "big", "GROS GAIN AU CASINO", d.name + " gagne " + gain + " ◎ au " + game + " !", 0xFFD700, "♛");
            PhotoServer.systemPost(d.name + " vient de gagner " + gain + " ◎ au " + game + " ! 🎰");
        }
        Logic.dirty();
    }

    /** classement de la semaine : meilleur gain par joueur */
    static void record(String name, long gain, String game) {
        long week = System.currentTimeMillis() / (7L * 24 * 3600 * 1000);
        if (c().getLong("week") != week) { c().putLong("week", week); c().put("best", new CompoundTag()); }
        CompoundTag b = c().getCompound("best");
        CompoundTag e = b.getCompound(name);
        if (gain > e.getLong("g")) { e.putLong("g", gain); e.putString("gm", game); b.put(name, e); }
        c().put("best", b);
    }

    static void send(ServerPlayer p, String game, CompoundTag res) {
        res.putString("game", game);
        res.putLong("jackpot", jackpot());
        res.putLong("coins", Logic.pd(p).coins);
        Net.to(p, new Net.Sync("casino", res));
        Logic.syncMe(p);
    }

    // ------------------------------------------------------------------ actions
    static void handle(ServerPlayer p, PlayerData d, String action, CompoundTag a) {
        long bet = a.getLong("bet");
        switch (action) {
            case "cs_sync" -> {
                CompoundTag t = new CompoundTag();
                CompoundTag b = c().getCompound("best");
                List<String> names = new ArrayList<>(b.getAllKeys());
                names.sort((x, y) -> Long.compare(b.getCompound(y).getLong("g"), b.getCompound(x).getLong("g")));
                ListTag l = new ListTag();
                for (int i = 0; i < Math.min(10, names.size()); i++) {
                    CompoundTag e = b.getCompound(names.get(i)).copy(); e.putString("n", names.get(i)); l.add(e);
                }
                t.put("best", l);
                t.put("poker", Poker.state(p));
                send(p, "sync", t);
            }
            case "cs_slot" -> slot(p, d, bet);
            case "cs_roul" -> roulette(p, d, a);
            case "cs_bj" -> Blackjack.act(p, d, a);
            case "cs_crash" -> Crash.act(p, d, a);
            case "cs_mines" -> Mines.act(p, d, a);
            case "cs_plinko" -> plinko(p, d, bet, a.getInt("risk"));
            case "cs_race" -> race(p, d, bet, a.getInt("horse"));
            case "cs_poker" -> Poker.act(p, d, a);
            default -> {}
        }
    }

    // ------------------------------------------------------------------ machines a sous
    /** symboles : 0 cerise, 1 citron, 2 orange, 3 cloche, 4 BAR, 5 sept, 6 diamant */
    static final int[] WEIGHT = {30, 24, 20, 12, 8, 4, 2};
    static final int[] PAY3 = {5, 8, 12, 20, 40, 100, 0}; // 3 diamants = jackpot

    static int symbol() {
        int tot = 0; for (int w : WEIGHT) tot += w;
        int r = R.nextInt(tot);
        for (int i = 0; i < WEIGHT.length; i++) { r -= WEIGHT[i]; if (r < 0) return i; }
        return 0;
    }

    static void slot(ServerPlayer p, PlayerData d, long bet) {
        if (!bet(p, d, bet)) return;
        c().putLong("jackpot", jackpot() + Math.max(1, bet * 3 / 100));
        int[] r = {symbol(), symbol(), symbol()};
        long win = 0;
        boolean jp = false;
        if (r[0] == r[1] && r[1] == r[2]) {
            if (r[0] == 6) { win = jackpot(); jp = true; c().putLong("jackpot", 5000); }
            else win = bet * PAY3[r[0]];
        } else {
            int cherries = 0; for (int x : r) if (x == 0) cherries++;
            if (cherries == 2) win = bet * 2;
            else if (cherries == 1) win = bet / 2 + (bet % 2);
            else if (r[0] == r[1] || r[1] == r[2]) win = bet;
        }
        win(p, d, bet, win, jp ? "JACKPOT" : "machine à sous");
        CompoundTag t = new CompoundTag();
        t.put("reels", new IntArrayTag(r)); t.putLong("win", win); t.putLong("bet", bet); t.putBoolean("jp", jp);
        send(p, "slot", t);
    }

    // ------------------------------------------------------------------ roulette europeenne
    public static final Set<Integer> RED = Set.of(1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36);

    static void roulette(ServerPlayer p, PlayerData d, CompoundTag a) {
        ListTag bets = a.getList("bets", Tag.TAG_COMPOUND);
        long total = 0;
        for (Tag x : bets) total += Math.max(0, ((CompoundTag) x).getLong("a"));
        if (bets.isEmpty() || bets.size() > 40 || !bet(p, d, total)) return;
        int n = R.nextInt(37);
        long win = 0;
        for (Tag x : bets) {
            CompoundTag b = (CompoundTag) x;
            long am = Math.max(0, b.getLong("a"));
            String k = b.getString("k");
            int v = b.getInt("v");
            boolean ok = switch (k) {
                case "num" -> n == v;
                case "red" -> RED.contains(n);
                case "black" -> n != 0 && !RED.contains(n);
                case "even" -> n != 0 && n % 2 == 0;
                case "odd" -> n % 2 == 1;
                case "low" -> n >= 1 && n <= 18;
                case "high" -> n >= 19;
                case "dozen" -> n != 0 && (n - 1) / 12 == v;
                case "col" -> n != 0 && (n - 1) % 3 == v;
                default -> false;
            };
            if (!ok) continue;
            int mult = switch (k) { case "num" -> 36; case "dozen", "col" -> 3; default -> 2; };
            win += am * mult;
        }
        win(p, d, total, win, "roulette");
        CompoundTag t = new CompoundTag();
        t.putInt("n", n); t.putLong("win", win); t.putLong("bet", total);
        send(p, "roul", t);
    }

    // ------------------------------------------------------------------ plinko (12 rangees)
    public static final double[][] PLINKO = {
            {5.6, 2.1, 1.1, 1, 0.5, 1, 0.3, 1, 0.5, 1, 1.1, 2.1, 5.6},
            {13, 3, 1.3, 0.7, 0.4, 0.3, 0.2, 0.3, 0.4, 0.7, 1.3, 3, 13},
            {33, 11, 4, 2, 0.6, 0.2, 0.2, 0.2, 0.6, 2, 4, 11, 33}};

    static void plinko(ServerPlayer p, PlayerData d, long bet, int risk) {
        risk = Math.max(0, Math.min(2, risk));
        if (!bet(p, d, bet)) return;
        int pos = 0, path = 0;
        for (int i = 0; i < 12; i++) if (R.nextBoolean()) { pos++; path |= 1 << i; }
        double m = PLINKO[risk][pos];
        long win = Math.round(bet * m);
        win(p, d, bet, win, "Plinko");
        CompoundTag t = new CompoundTag();
        t.putInt("path", path); t.putInt("slot", pos); t.putDouble("m", m); t.putLong("win", win); t.putLong("bet", bet); t.putInt("risk", risk);
        send(p, "plinko", t);
    }

    // ------------------------------------------------------------------ courses de chevaux
    public static final String[] HORSES = {"Éclair", "Tonnerre", "Comète", "Biscotte", "Pégase", "Caramel"};
    static final double[] FORCE = {1.30, 1.15, 1.05, 0.95, 0.85, 0.70};

    public static double odds(int h) {
        double tot = 0; for (double f : FORCE) tot += f;
        return Math.max(1.2, Math.round((tot / FORCE[h]) * 0.92 * 10) / 10.0);
    }

    static void race(ServerPlayer p, PlayerData d, long bet, int horse) {
        if (horse < 0 || horse >= HORSES.length || !bet(p, d, bet)) return;
        // course simulee : 40 etapes, vitesse = force + hasard
        double[] pos = new double[6];
        ListTag steps = new ListTag();
        int winner = -1;
        for (int s = 0; s < 60 && winner < 0; s++) {
            int[] snap = new int[6];
            for (int h = 0; h < 6; h++) {
                pos[h] += FORCE[h] * (0.6 + R.nextDouble() * 0.9);
                snap[h] = (int) Math.min(1000, pos[h] * 1000 / 40);
            }
            steps.add(new IntArrayTag(snap));
            for (int h = 0; h < 6; h++) if (pos[h] >= 40 && (winner < 0 || pos[h] > pos[winner])) winner = h;
        }
        if (winner < 0) winner = 0;
        long win = winner == horse ? Math.round(bet * odds(horse)) : 0;
        win(p, d, bet, win, "course de chevaux");
        CompoundTag t = new CompoundTag();
        t.put("steps", steps); t.putInt("winner", winner); t.putInt("horse", horse); t.putLong("win", win); t.putLong("bet", bet);
        send(p, "race", t);
    }

    // ------------------------------------------------------------------ cartes
    static List<Integer> deck() {
        List<Integer> d = new ArrayList<>();
        for (int i = 0; i < 52; i++) d.add(i);
        Collections.shuffle(d, R);
        return d;
    }

    /** valeur de blackjack d'une main (as = 1 ou 11) */
    static int bjValue(List<Integer> h) {
        int v = 0, aces = 0;
        for (int c : h) { int r = c % 13; if (r == 0) { aces++; v += 11; } else v += Math.min(10, r + 1); }
        while (v > 21 && aces-- > 0) v -= 10;
        return v;
    }

    static IntArrayTag ints(List<Integer> l) { return new IntArrayTag(l.stream().mapToInt(Integer::intValue).toArray()); }

    // ------------------------------------------------------------------ blackjack
    static final class Blackjack {
        static final Map<UUID, Object[]> GAMES = new HashMap<>(); // {deck, joueur, croupier, mise}

        @SuppressWarnings("unchecked")
        static void act(ServerPlayer p, PlayerData d, CompoundTag a) {
            String op = a.getString("op");
            Object[] g = GAMES.get(p.getUUID());
            if (op.equals("start")) {
                if (g != null) return;
                long bet = a.getLong("bet");
                if (!bet(p, d, bet)) return;
                List<Integer> deck = deck(), me = new ArrayList<>(), dl = new ArrayList<>();
                me.add(deck.remove(0)); dl.add(deck.remove(0)); me.add(deck.remove(0)); dl.add(deck.remove(0));
                g = new Object[]{deck, me, dl, bet};
                GAMES.put(p.getUUID(), g);
                if (bjValue(me) == 21) { finish(p, d, g, true); return; }
                show(p, g, false, 0, "");
                return;
            }
            if (g == null) return;
            List<Integer> deck = (List<Integer>) g[0], me = (List<Integer>) g[1];
            switch (op) {
                case "hit" -> {
                    me.add(deck.remove(0));
                    if (bjValue(me) > 21) finish(p, d, g, false);
                    else if (bjValue(me) == 21) finish(p, d, g, false);
                    else show(p, g, false, 0, "");
                }
                case "double" -> {
                    long bet = (long) g[3];
                    if (me.size() != 2 || !bet(p, d, bet)) return;
                    g[3] = bet * 2;
                    me.add(deck.remove(0));
                    finish(p, d, g, false);
                }
                case "stand" -> finish(p, d, g, false);
                default -> {}
            }
        }

        @SuppressWarnings("unchecked")
        static void finish(ServerPlayer p, PlayerData d, Object[] g, boolean natural) {
            GAMES.remove(p.getUUID());
            List<Integer> deck = (List<Integer>) g[0], me = (List<Integer>) g[1], dl = (List<Integer>) g[2];
            long bet = (long) g[3];
            int mv = bjValue(me);
            String res;
            long win;
            if (mv > 21) { res = "Perdu : tu dépasses 21"; win = 0; }
            else {
                while (bjValue(dl) < 17) dl.add(deck.remove(0));
                int dv = bjValue(dl);
                if (natural && !(dv == 21 && dl.size() == 2)) { res = "BLACKJACK !"; win = bet + bet * 3 / 2; }
                else if (dv > 21) { res = "Gagné : la banque dépasse 21"; win = bet * 2; }
                else if (mv > dv) { res = "Gagné " + mv + " contre " + dv; win = bet * 2; }
                else if (mv == dv) { res = "Égalité : mise rendue"; win = bet; }
                else { res = "Perdu " + mv + " contre " + dv; win = 0; }
            }
            win(p, d, bet, win, "blackjack");
            show(p, g, true, win, res);
        }

        @SuppressWarnings("unchecked")
        static void show(ServerPlayer p, Object[] g, boolean done, long win, String res) {
            List<Integer> me = (List<Integer>) g[1], dl = (List<Integer>) g[2];
            CompoundTag t = new CompoundTag();
            t.put("me", ints(me)); t.putInt("mv", bjValue(me));
            List<Integer> shown = done ? dl : List.of(dl.get(0));
            t.put("dl", ints(shown)); t.putInt("dv", bjValue(shown));
            t.putBoolean("done", done); t.putLong("win", win); t.putString("res", res); t.putLong("bet", (long) g[3]);
            send(p, "bj", t);
        }
    }

    // ------------------------------------------------------------------ crash
    static final class Crash {
        static final Map<UUID, long[]> GAMES = new HashMap<>(); // {mise, debut, point (x100)}

        /** multiplicateur au temps t (ms) : x1.00 puis monte de plus en plus vite */
        static double mult(long ms) { return Math.floor(Math.pow(Math.E, 0.00006 * ms) * 100) / 100.0; }

        static void act(ServerPlayer p, PlayerData d, CompoundTag a) {
            String op = a.getString("op");
            long[] g = GAMES.get(p.getUUID());
            long now = System.currentTimeMillis();
            if (op.equals("start")) {
                if (g != null) return;
                long bet = a.getLong("bet");
                if (!bet(p, d, bet)) return;
                // point de crash : 3 % d'avantage pour la banque
                double u = R.nextDouble();
                double crash = Math.max(1.0, Math.floor(0.97 / (1 - u) * 100) / 100.0);
                GAMES.put(p.getUUID(), new long[]{bet, now, Math.round(crash * 100)});
                CompoundTag t = new CompoundTag(); t.putLong("start", now); t.putLong("bet", bet); t.putBoolean("run", true);
                send(p, "crash", t);
                return;
            }
            if (g == null || !op.equals("cash")) return;
            double m = mult(now - g[1]);
            GAMES.remove(p.getUUID());
            CompoundTag t = new CompoundTag();
            t.putLong("bet", g[0]); t.putDouble("crash", g[2] / 100.0); t.putBoolean("run", false);
            if (m < g[2] / 100.0) {
                long win = Math.round(g[0] * m);
                win(p, d, g[0], win, "Crash (x" + m + ")");
                t.putLong("win", win); t.putDouble("m", m);
            } else { win(p, d, g[0], 0, "Crash"); t.putLong("win", 0); t.putDouble("m", g[2] / 100.0); }
            send(p, "crash", t);
        }

        /** appele chaque tick : les parties qui ont « crashe » sont perdues */
        static void tick() {
            if (GAMES.isEmpty()) return;
            long now = System.currentTimeMillis();
            for (var e : new ArrayList<>(GAMES.entrySet())) {
                long[] g = e.getValue();
                if (mult(now - g[1]) < g[2] / 100.0) continue;
                GAMES.remove(e.getKey());
                ServerPlayer p = Logic.server().getPlayerList().getPlayer(e.getKey());
                if (p == null) continue;
                win(p, Logic.pd(p), g[0], 0, "Crash");
                CompoundTag t = new CompoundTag(); t.putLong("bet", g[0]); t.putDouble("crash", g[2] / 100.0); t.putBoolean("run", false); t.putLong("win", 0); t.putDouble("m", g[2] / 100.0);
                send(p, "crash", t);
            }
        }
    }

    // ------------------------------------------------------------------ mines (5x5)
    static final class Mines {
        static final Map<UUID, Object[]> GAMES = new HashMap<>(); // {mise, nbMines, Set mines, Set ouvertes}

        static double mult(int mines, int opened) {
            double m = 1;
            for (int k = 0; k < opened; k++) m *= (25.0 - k) / (25.0 - mines - k);
            return Math.floor(m * 0.97 * 100) / 100.0;
        }

        @SuppressWarnings("unchecked")
        static void act(ServerPlayer p, PlayerData d, CompoundTag a) {
            String op = a.getString("op");
            Object[] g = GAMES.get(p.getUUID());
            if (op.equals("start")) {
                if (g != null) return;
                long bet = a.getLong("bet");
                int n = Math.max(1, Math.min(24, a.getInt("mines")));
                if (!bet(p, d, bet)) return;
                Set<Integer> mines = new HashSet<>();
                while (mines.size() < n) mines.add(R.nextInt(25));
                GAMES.put(p.getUUID(), new Object[]{bet, n, mines, new LinkedHashSet<Integer>()});
                show(p, GAMES.get(p.getUUID()), false, 0, false);
                return;
            }
            if (g == null) return;
            long bet = (long) g[0];
            int n = (int) g[1];
            Set<Integer> mines = (Set<Integer>) g[2], open = (Set<Integer>) g[3];
            if (op.equals("pick")) {
                int i = a.getInt("i");
                if (i < 0 || i >= 25 || open.contains(i)) return;
                open.add(i);
                if (mines.contains(i)) { GAMES.remove(p.getUUID()); win(p, d, bet, 0, "Mines"); show(p, g, true, 0, true); return; }
                if (open.size() == 25 - n) { GAMES.remove(p.getUUID()); long w = Math.round(bet * mult(n, open.size())); win(p, d, bet, w, "Mines"); show(p, g, true, w, false); return; }
                show(p, g, false, 0, false);
            } else if (op.equals("cash") && !open.isEmpty()) {
                GAMES.remove(p.getUUID());
                long w = Math.round(bet * mult(n, open.size()));
                win(p, d, bet, w, "Mines (x" + mult(n, open.size()) + ")");
                show(p, g, true, w, false);
            }
        }

        @SuppressWarnings("unchecked")
        static void show(ServerPlayer p, Object[] g, boolean done, long win, boolean boom) {
            Set<Integer> mines = (Set<Integer>) g[2], open = (Set<Integer>) g[3];
            CompoundTag t = new CompoundTag();
            t.put("open", ints(new ArrayList<>(open)));
            if (done) t.put("mines", ints(new ArrayList<>(mines)));
            t.putBoolean("done", done); t.putBoolean("boom", boom); t.putLong("win", win);
            t.putLong("bet", (long) g[0]); t.putInt("n", (int) g[1]);
            t.putDouble("m", mult((int) g[1], open.size())); t.putDouble("next", mult((int) g[1], open.size() + 1));
            send(p, "mines", t);
        }
    }

    static void tick() {
        Crash.tick();
        Poker.tick();
    }

    static void logout(ServerPlayer p) {
        // une partie en cours est jouee pour le joueur : blackjack = rester, crash = encaisser, mines = encaisser
        PlayerData d = Logic.pd(p);
        if (Blackjack.GAMES.containsKey(p.getUUID())) Blackjack.finish(p, d, Blackjack.GAMES.get(p.getUUID()), false);
        if (Crash.GAMES.containsKey(p.getUUID())) { CompoundTag t = new CompoundTag(); t.putString("op", "cash"); Crash.act(p, d, t); }
        Object[] mg = Mines.GAMES.get(p.getUUID());
        if (mg != null) {
            if (((Set<?>) mg[3]).isEmpty()) { Mines.GAMES.remove(p.getUUID()); d.coins += (long) mg[0]; }
            else { CompoundTag t = new CompoundTag(); t.putString("op", "cash"); Mines.act(p, d, t); }
        }
        Poker.leave(p);
    }

    static ListTag strings(List<String> l) { ListTag t = new ListTag(); for (String s : l) t.add(StringTag.valueOf(s)); return t; }
}
