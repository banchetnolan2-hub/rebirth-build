package rebirth.plus.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import rebirth.plus.data.PlayerData;
import rebirth.plus.net.Net;

import java.util.*;

/**
 * Poker Texas Hold'em a plusieurs : une table de 6 places, blindes 10 / 20.
 * On s'assoit avec une cave (pieces -> jetons de table) ; en partant, les jetons redeviennent des pieces.
 * 30 s pour jouer, sinon parole / couche automatique. Pots secondaires geres.
 */
public final class Poker {
    private Poker() {}

    static final int MAX = 6, SB = 10, BB = 20, TURN_MS = 30_000;

    static final class Seat {
        UUID id; String name; long stack, bet, total; int[] cards; boolean folded, allIn, acted, out;
    }

    static final Seat[] SEATS = new Seat[MAX];
    static final Set<UUID> WATCH = new HashSet<>();
    static List<Integer> deck;
    static final List<Integer> board = new ArrayList<>();
    static int dealer = -1, turn = -1, street = -1; // -1 = pas de main, 0 preflop, 1 flop, 2 turn, 3 river
    static long currentBet, turnEnd, nextHand, minRaise = BB;
    static String last = "";
    static CompoundTag showdown = null;

    static int seated() { int n = 0; for (Seat s : SEATS) if (s != null && s.stack > 0) n++; return n; }
    static Seat seatOf(UUID u) { for (Seat s : SEATS) if (s != null && s.id.equals(u)) return s; return null; }
    static int idx(Seat s) { for (int i = 0; i < MAX; i++) if (SEATS[i] == s) return i; return -1; }

    static void act(ServerPlayer p, PlayerData d, CompoundTag a) {
        String op = a.getString("op");
        UUID me = p.getUUID();
        Seat s = seatOf(me);
        switch (op) {
            case "watch" -> WATCH.add(me);
            case "unwatch" -> WATCH.remove(me);
            case "join" -> {
                if (s != null) return;
                long buy = Math.max(200, a.getLong("amount"));
                int free = -1;
                for (int i = 0; i < MAX; i++) if (SEATS[i] == null) { free = i; break; }
                if (free < 0) { Logic.notify(p, "toast", "Table pleine", "6 joueurs maximum", 0xFF5A5A, "✖"); return; }
                if (d.coins < buy) { Logic.notify(p, "toast", "Pas assez de pièces", "Cave : " + buy + " ◎", 0xFF5A5A, "✖"); return; }
                d.coins -= buy;
                d.addBank("-" + buy + "  Casino : cave au poker");
                Seat n = new Seat(); n.id = me; n.name = d.name; n.stack = buy; n.out = street >= 0;
                SEATS[free] = n;
                WATCH.add(me);
                last = d.name + " s'assoit avec " + buy + " jetons";
                Logic.dirty();
            }
            case "leave" -> leave(p);
            case "fold", "check", "call", "raise", "allin" -> {
                if (s == null || street < 0 || turn < 0 || SEATS[turn] != s) return;
                play(s, op, a.getLong("amount"));
            }
            default -> {}
        }
        broadcast();
    }

    static void leave(ServerPlayer p) {
        Seat s = seatOf(p.getUUID());
        WATCH.remove(p.getUUID());
        if (s == null) return;
        if (street >= 0 && !s.folded && !s.out) { if (turn >= 0 && SEATS[turn] == s) play(s, "fold", 0); else s.folded = true; }
        PlayerData d = Logic.pd(p);
        if (s.stack > 0) { d.coins += s.stack; d.addBank("+" + s.stack + "  Casino : jetons de poker rendus"); }
        SEATS[idx(s)] = null;
        last = s.name + " quitte la table";
        Logic.dirty();
        Logic.syncMe(p);
        broadcast();
    }

    // ------------------------------------------------------------------ deroulement d'une main
    static void startHand() {
        showdown = null;
        board.clear();
        deck = Casino.deck();
        for (Seat s : SEATS) if (s != null) { s.bet = 0; s.total = 0; s.folded = s.stack <= 0; s.allIn = false; s.acted = false; s.out = s.stack <= 0; s.cards = null; }
        dealer = next(dealer);
        for (Seat s : SEATS) if (s != null && !s.out) s.cards = new int[]{deck.remove(0), deck.remove(0)};
        int sb = next(dealer), bb = next(sb);
        if (seated() == 2) { sb = dealer; bb = next(dealer); }
        blind(SEATS[sb], SB); blind(SEATS[bb], BB);
        currentBet = BB; minRaise = BB;
        street = 0;
        turn = next(bb);
        turnEnd = System.currentTimeMillis() + TURN_MS;
        last = "Nouvelle main : blindes " + SB + " / " + BB;
    }

    static void blind(Seat s, long amount) {
        long a = Math.min(amount, s.stack);
        s.stack -= a; s.bet += a; s.total += a;
        if (s.stack == 0) s.allIn = true;
    }

    /** prochaine place occupee avec des jetons, apres i */
    static int next(int i) {
        for (int k = 1; k <= MAX; k++) { int j = Math.floorMod(i + k, MAX); if (SEATS[j] != null && !SEATS[j].out && SEATS[j].stack + SEATS[j].bet > 0) return j; }
        return i;
    }

    static int nextToAct(int i) {
        for (int k = 1; k <= MAX; k++) {
            int j = Math.floorMod(i + k, MAX);
            Seat s = SEATS[j];
            if (s != null && !s.out && !s.folded && !s.allIn) return j;
        }
        return -1;
    }

    static List<Seat> live() { List<Seat> l = new ArrayList<>(); for (Seat s : SEATS) if (s != null && !s.out && !s.folded) l.add(s); return l; }

    static void play(Seat s, String op, long amount) {
        long toCall = currentBet - s.bet;
        switch (op) {
            case "fold" -> { s.folded = true; last = s.name + " se couche"; }
            case "check" -> { if (toCall > 0) return; last = s.name + " parle"; }
            case "call" -> { long a = Math.min(toCall, s.stack); s.stack -= a; s.bet += a; s.total += a; if (s.stack == 0) s.allIn = true; last = s.name + (a == 0 ? " parle" : " suit (" + a + ")"); }
            case "raise", "allin" -> {
                long target = op.equals("allin") ? s.bet + s.stack : Math.max(currentBet + minRaise, amount);
                target = Math.min(target, s.bet + s.stack);
                if (target <= currentBet && !op.equals("allin")) return;
                long a = target - s.bet;
                s.stack -= a; s.bet += a; s.total += a;
                if (s.stack == 0) s.allIn = true;
                if (target > currentBet) {
                    minRaise = Math.max(minRaise, target - currentBet);
                    currentBet = target;
                    for (Seat o : SEATS) if (o != null && o != s) o.acted = false;
                }
                last = s.name + (s.allIn ? " fait tapis (" + target + ")" : " relance à " + target);
            }
            default -> { return; }
        }
        s.acted = true;
        advance();
    }

    static void advance() {
        List<Seat> live = live();
        if (live.size() == 1) { win(List.of(live.get(0)), null); return; }
        boolean done = true;
        for (Seat s : live) if (!s.allIn && (!s.acted || s.bet != currentBet)) done = false;
        if (!done) {
            turn = nextToAct(turn);
            if (turn < 0) done = true;
            else { turnEnd = System.currentTimeMillis() + TURN_MS; return; }
        }
        // tour d'encheres fini : carte(s) suivante(s)
        for (Seat s : SEATS) if (s != null) { s.bet = 0; s.acted = false; }
        currentBet = 0; minRaise = BB;
        int canAct = 0;
        for (Seat s : live) if (!s.allIn) canAct++;
        while (true) {
            street++;
            if (street == 1) { board.add(deck.remove(0)); board.add(deck.remove(0)); board.add(deck.remove(0)); }
            else if (street <= 3) board.add(deck.remove(0));
            else { showdownNow(); return; }
            if (canAct >= 2) break; // sinon tout le monde est a tapis : on deroule le tableau
        }
        turn = nextToAct(dealer);
        turnEnd = System.currentTimeMillis() + TURN_MS;
    }

    static void showdownNow() {
        List<Seat> live = live();
        // pots secondaires : par couches de mise totale
        List<Seat> all = new ArrayList<>();
        for (Seat s : SEATS) if (s != null && s.total > 0) all.add(s);
        Map<Seat, Long> score = new HashMap<>();
        for (Seat s : live) score.put(s, best(s.cards));
        Map<Seat, Long> won = new LinkedHashMap<>();
        List<Long> levels = new ArrayList<>();
        for (Seat s : all) if (!levels.contains(s.total)) levels.add(s.total);
        Collections.sort(levels);
        long prev = 0;
        for (long lv : levels) {
            long pot = 0;
            for (Seat s : all) pot += Math.max(0, Math.min(s.total, lv) - prev);
            List<Seat> elig = new ArrayList<>();
            for (Seat s : live) if (s.total >= lv) elig.add(s);
            prev = lv;
            if (pot == 0 || elig.isEmpty()) continue;
            long top = elig.stream().mapToLong(score::get).max().orElse(0);
            List<Seat> w = elig.stream().filter(s -> score.get(s) == top).toList();
            for (int i = 0; i < w.size(); i++) won.merge(w.get(i), pot / w.size() + (i == 0 ? pot % w.size() : 0), Long::sum);
        }
        showdown = new CompoundTag();
        ListTag l = new ListTag();
        for (Seat s : live) {
            CompoundTag t = new CompoundTag();
            t.putString("n", s.name); t.put("c", new IntArrayTag(s.cards)); t.putString("h", handName(score.get(s))); t.putLong("w", won.getOrDefault(s, 0L));
            l.add(t);
        }
        showdown.put("hands", l);
        StringBuilder sb = new StringBuilder();
        for (var e : won.entrySet()) {
            e.getKey().stack += e.getValue();
            sb.append(sb.length() == 0 ? "" : ", ").append(e.getKey().name).append(" gagne ").append(e.getValue()).append(" (").append(handName(score.get(e.getKey()))).append(")");
            long gain = e.getValue() - e.getKey().total;
            if (gain > 0) Casino.record(e.getKey().name, gain, "poker");
        }
        last = sb.toString();
        endHand();
    }

    static void win(List<Seat> winners, String why) {
        long pot = 0;
        for (Seat s : SEATS) if (s != null) pot += s.total;
        Seat w = winners.get(0);
        w.stack += pot;
        long gain = pot - w.total;
        if (gain > 0) Casino.record(w.name, gain, "poker");
        last = w.name + " remporte " + pot + " (les autres se sont couchés)";
        showdown = null;
        endHand();
    }

    static void endHand() {
        street = -1; turn = -1;
        nextHand = System.currentTimeMillis() + 6000;
        for (Seat s : SEATS) if (s != null) { s.bet = 0; s.total = 0; }
        Logic.dirty();
    }

    static void tick() {
        long now = System.currentTimeMillis();
        boolean changed = false;
        if (street < 0) {
            if (seated() >= 2 && now >= nextHand) { startHand(); changed = true; }
        } else if (turn >= 0 && now > turnEnd) {
            Seat s = SEATS[turn];
            if (s != null) play(s, currentBet > s.bet ? "fold" : "check", 0);
            changed = true;
        }
        if (changed) broadcast();
    }

    // ------------------------------------------------------------------ evaluation des mains (meilleure main de 5 parmi 7)
    static long best(int[] hole) {
        List<Integer> cards = new ArrayList<>(board);
        for (int c : hole) cards.add(c);
        long best = 0;
        int n = cards.size();
        for (int a = 0; a < n; a++) for (int b = a + 1; b < n; b++) {
            List<Integer> five = new ArrayList<>();
            for (int i = 0; i < n; i++) if (i != a && i != b) five.add(cards.get(i));
            if (five.size() == 5) best = Math.max(best, eval5(five));
        }
        if (n == 5) best = eval5(cards);
        return best;
    }

    /** rang : 2..14 (as = 14) ; categorie 0 hauteur .. 8 quinte flush */
    static long eval5(List<Integer> five) {
        int[] r = new int[5];
        boolean flush = true;
        for (int i = 0; i < 5; i++) { int c = five.get(i); r[i] = c % 13 == 0 ? 14 : c % 13 + 1; if (c / 13 != five.get(0) / 13) flush = false; }
        Arrays.sort(r);
        int[] cnt = new int[15];
        for (int x : r) cnt[x]++;
        boolean straight = true;
        for (int i = 1; i < 5; i++) if (r[i] != r[i - 1] + 1) straight = false;
        int high = r[4];
        if (!straight && r[0] == 2 && r[1] == 3 && r[2] == 4 && r[3] == 5 && r[4] == 14) { straight = true; high = 5; }
        List<Integer> order = new ArrayList<>();
        for (int k = 4; k >= 1; k--) for (int v = 14; v >= 2; v--) if (cnt[v] == k) order.add(v);
        int cat;
        int top = cnt[order.get(0)];
        if (straight && flush) cat = 8;
        else if (top == 4) cat = 7;
        else if (top == 3 && order.size() == 2) cat = 6;
        else if (flush) cat = 5;
        else if (straight) cat = 4;
        else if (top == 3) cat = 3;
        else if (top == 2 && order.size() == 3) cat = 2;
        else if (top == 2) cat = 1;
        else cat = 0;
        long v = cat;
        if (straight) { v = v * 15 + high; for (int i = 0; i < 4; i++) v *= 15; return v; }
        for (int i = 0; i < 5; i++) v = v * 15 + (i < order.size() ? order.get(i) : 0);
        return v;
    }

    static String handName(Long score) {
        if (score == null) return "";
        long cat = score;
        for (int i = 0; i < 5; i++) cat /= 15;
        return switch ((int) cat) {
            case 8 -> "quinte flush"; case 7 -> "carré"; case 6 -> "full"; case 5 -> "couleur"; case 4 -> "quinte";
            case 3 -> "brelan"; case 2 -> "deux paires"; case 1 -> "paire"; default -> "hauteur";
        };
    }

    // ------------------------------------------------------------------ envoi de l'etat
    static CompoundTag state(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        ListTag seats = new ListTag();
        for (int i = 0; i < MAX; i++) {
            Seat s = SEATS[i];
            CompoundTag c = new CompoundTag();
            if (s != null) {
                c.putString("n", s.name); c.putLong("st", s.stack); c.putLong("b", s.bet);
                c.putBoolean("f", s.folded); c.putBoolean("a", s.allIn); c.putBoolean("o", s.out);
                c.putBoolean("me", s.id.equals(p.getUUID()));
                if (s.cards != null && s.id.equals(p.getUUID())) c.put("c", new IntArrayTag(s.cards));
                c.putBoolean("hc", s.cards != null && !s.folded);
            }
            seats.add(c);
        }
        t.put("seats", seats);
        t.put("board", Casino.ints(board));
        long pot = 0; for (Seat s : SEATS) if (s != null) pot += s.total;
        t.putLong("pot", pot); t.putInt("turn", turn); t.putInt("dealer", dealer); t.putInt("street", street);
        t.putLong("cur", currentBet); t.putLong("minr", minRaise); t.putLong("turnEnd", turnEnd); t.putString("last", last);
        if (showdown != null) t.put("sd", showdown);
        return t;
    }

    static void broadcast() {
        for (UUID u : new ArrayList<>(WATCH)) {
            ServerPlayer p = Logic.server().getPlayerList().getPlayer(u);
            if (p == null) { WATCH.remove(u); continue; }
            CompoundTag t = new CompoundTag();
            t.put("poker", state(p));
            Casino.send(p, "poker", t);
        }
    }
}
