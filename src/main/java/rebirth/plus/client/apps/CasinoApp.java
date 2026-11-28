package rebirth.plus.client.apps;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.sounds.SoundEvents;
import rebirth.plus.client.ClientHooks;
import rebirth.plus.client.ClientState;
import rebirth.plus.client.Draw;
import rebirth.plus.client.Settings;

import java.util.*;

/** Appli Casino : lobby + 8 jeux (tout est tire cote serveur, ici on affiche et on anime). */
public final class CasinoApp {
    private CasinoApp() {}

    static final int GOLD = 0xFFFFC53D, GREEN = 0xFF0F5132, RED = 0xFFDC2626;
    static final Map<String, CompoundTag> RES = new HashMap<>();
    static final Map<String, Long> AT = new HashMap<>();
    static long bet = 50;
    public static String game = "";
    static final List<CompoundTag> roulBets = new ArrayList<>();
    static int risk = 1, mines = 3, horse = 0;

    /** resultat recu du serveur */
    public static void onResult(CompoundTag t) {
        String g = t.getString("game");
        RES.put(g, t);
        AT.put(g, System.currentTimeMillis());
        if (t.contains("poker")) RES.put("poker", t);
    }

    static CompoundTag res(String g) { return RES.getOrDefault(g, new CompoundTag()); }
    static long since(String g) { return System.currentTimeMillis() - AT.getOrDefault(g, 0L); }

    static void sound(float pitch) {
        if (Settings.nv() > 0.01f) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_HAT.value(), pitch, 0.5f * Settings.nv()));
    }

    static void render(AppView v, GuiGraphics g) {
        long coins = ClientState.me.getLong("coins");
        long jp = res("sync").getLong("jackpot");
        for (CompoundTag t : RES.values()) jp = Math.max(jp, t.getLong("jackpot"));
        Draw.roundGradient(g, v.cx, v.cy, v.cw, 24, 8, 0xFF7C2D12, 0xFF1C1917);
        if (!game.isEmpty()) v.soft(g, v.cx + 4, v.cy + 5, 34, 14, "‹", () -> { if (game.equals("poker")) { CompoundTag t = new CompoundTag(); t.putString("op", "unwatch"); ClientHooks.action("cs_poker", t); } game = ""; v.click(); });
        Draw.text(g, v.font, "◎ " + AppView.fmt(coins), v.cx + (game.isEmpty() ? 8 : 42), v.cy + 8, GOLD, 0.9f, true);
        String j = (v.cw < 230 ? "JP " : "JACKPOT ") + AppView.fmt(jp);
        Draw.text(g, v.font, j, v.cx + v.cw - Math.round(v.font.width(j) * 0.8f) - 8, v.cy + 9, (System.currentTimeMillis() / 400) % 2 == 0 ? 0xFFFFE066 : 0xFFFF9F1C, 0.8f, true);
        int top = v.cy + 28;
        switch (game) {
            case "slot" -> slot(v, g, top);
            case "roul" -> roulette(v, g, top);
            case "bj" -> blackjack(v, g, top);
            case "poker" -> poker(v, g, top);
            case "crash" -> crash(v, g, top);
            case "mines" -> mines(v, g, top);
            case "plinko" -> plinko(v, g, top);
            case "race" -> race(v, g, top);
            case "top" -> top(v, g, top);
            default -> lobby(v, g, top);
        }
    }

    static void lobby(AppView v, GuiGraphics g, int top) {
        String[][] games = {{"slot", "Machines à sous", "♦"}, {"roul", "Roulette", "◉"}, {"bj", "Blackjack", "♠"}, {"poker", "Poker", "♣"},
                {"crash", "Crash", "↗"}, {"mines", "Mines", "✹"}, {"plinko", "Plinko", "⁘"}, {"race", "Courses", "♞"}, {"top", "Classement", "♛"}};
        int[] cols = {0xFFB91C1C, 0xFF15803D, 0xFF1F2937, 0xFF7C3AED, 0xFF0EA5E9, 0xFFEA580C, 0xFFDB2777, 0xFF92400E, 0xFFCA8A04};
        int per = v.wide ? 3 : 2, w = (v.cw - 4 * (per - 1)) / per, h = 40;
        int bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        for (int i = 0; i < games.length; i++) {
            int x = v.cx + (i % per) * (w + 4), yy = y + (i / per) * (h + 4);
            boolean hv = v.hover(x, yy, w, h);
            Draw.roundGradient(g, x, yy, w, h, 9, hv ? Draw.mix(cols[i], 0xFFFFFFFF, 0.15f) : cols[i], Draw.mix(cols[i], 0xFF000000, 0.55f));
            Draw.text(g, v.font, games[i][2], x + 6, yy + 6, 0xFFFFFFFF, 1.4f, true);
            Draw.text(g, v.font, Draw.cut(v.font, games[i][1], Math.round((w - 10) / 0.75f)), x + 6, yy + 27, 0xFFFFFFFF, 0.75f, true);
            String id = games[i][0];
            if (yy >= top && yy + h <= bottom) v.hit(x, yy, w, h, () -> {
                game = id; v.scroll = 0; v.click();
                if (id.equals("poker")) { CompoundTag t = new CompoundTag(); t.putString("op", "watch"); ClientHooks.action("cs_poker", t); }
                ClientHooks.action("cs_sync", new CompoundTag());
            });
        }
        y += (games.length + per - 1) / per * (h + 4);
        Draw.wrap(g, v.font, "Les mises sont en pièces REBIRTH. Joue avec modération : la banque gagne toujours un peu sur la durée.", v.cx + 2, y + 2, v.cw - 4, v.FAINT, 3);
        v.endScroll(g, y + 30, top, bottom);
    }

    /** choix de la mise ; renvoie y sous le bloc */
    static int betBar(AppView v, GuiGraphics g, int y) {
        long[] chips = {10, 50, 100, 500, 1000, 5000};
        int per = v.wide ? 6 : 3, w = (v.cw - 3 * (per - 1)) / per;
        for (int i = 0; i < chips.length; i++) {
            long c = chips[i];
            v.chip(g, v.cx + (i % per) * (w + 3), y + (i / per) * 16, w, AppView.fmt(c), bet == c, () -> { bet = c; sound(1.6f); });
        }
        y += (chips.length + per - 1) / per * 16;
        Draw.text(g, v.font, "Mise : " + AppView.fmt(bet) + " ◎", v.cx + 2, y + 3, GOLD, 0.85f, false);
        v.button(g, v.cx + v.cw - 70, y, 22, 14, "÷2", 0xFF5A5A66, () -> bet = Math.max(1, bet / 2));
        v.button(g, v.cx + v.cw - 46, y, 22, 14, "×2", 0xFF5A5A66, () -> bet = Math.min(10_000_000, bet * 2));
        v.button(g, v.cx + v.cw - 22, y, 22, 14, "Max", 0xFF5A5A66, () -> bet = Math.max(1, ClientState.me.getLong("coins")));
        return y + 18;
    }

    static void result(AppView v, GuiGraphics g, int y, CompoundTag r) {
        long win = r.getLong("win"), b = r.getLong("bet");
        String s = win > b ? "GAGNÉ +" + AppView.fmt(win - b) + " ◎" : win == b && b > 0 ? "Mise rendue" : "Perdu −" + AppView.fmt(b) + " ◎";
        int col = win > b ? 0xFF22C55E : win == b ? 0xFFFACC15 : 0xFFEF4444;
        Draw.centered(g, v.font, s, v.cx + v.cw / 2, y, col, 1.1f, true);
    }

    // ------------------------------------------------------------------ machines a sous
    static final String[] SYM = {"●", "●", "●", "♫", "BAR", "7", "◆"};
    static final int[] SYMC = {0xFFE11D48, 0xFFFACC15, 0xFFF97316, 0xFFFBBF24, 0xFFFFFFFF, 0xFFEF4444, 0xFF22D3EE};

    static void slot(AppView v, GuiGraphics g, int top) {
        CompoundTag r = res("slot");
        long t = since("slot");
        int[] reels = r.getIntArray("reels");
        int rw = Math.min(54, (v.cw - 20) / 3), rh = 50, x0 = v.cx + v.cw / 2 - (rw * 3 + 8) / 2;
        Draw.round(g, x0 - 6, top, rw * 3 + 20, rh + 12, 10, 0xFF3F0D0D);
        for (int i = 0; i < 3; i++) {
            boolean spinning = reels.length == 3 && t < 700 + i * 350;
            int sym = reels.length == 3 && !spinning ? reels[i] : (int) ((System.currentTimeMillis() / 60 + i * 3) % 7);
            int x = x0 + i * (rw + 4);
            Draw.round(g, x, top + 6, rw, rh, 6, 0xFFF8FAFC);
            Draw.centered(g, v.font, SYM[sym], x + rw / 2, top + 6 + rh / 2 - 7, SYMC[sym] | 0xFF000000, SYM[sym].length() > 1 ? 1.3f : 2.4f, false);
            if (!spinning && reels.length == 3 && i == 2 && t < 1500 && t > 1350) sound(r.getLong("win") > 0 ? 2f : 0.7f);
        }
        int y = top + rh + 18;
        if (reels.length == 3 && t > 1400) { if (r.getBoolean("jp")) Draw.centered(g, v.font, "★ JACKPOT ★", v.cx + v.cw / 2, y - 2, 0xFFFFE066, 1.4f, true); else result(v, g, y, r); }
        y += 14;
        y = betBar(v, g, y);
        v.button(g, v.cx, y, v.cw, 22, "TOURNER", 0xFFDC2626, () -> {
            if (since("slot") < 1400 && res("slot").contains("reels")) return;
            CompoundTag a = new CompoundTag(); a.putLong("bet", bet); ClientHooks.action("cs_slot", a); sound(1.2f);
        });
        y += 26;
        Draw.wrap(g, v.font, "3× ◆ = JACKPOT • 3× 7 = ×100 • 3× BAR = ×40 • 3× ♫ = ×20 • 3 fruits identiques = ×5 à ×12 • 2 cerises = ×2", v.cx + 2, y, v.cw - 4, v.DIM, 4);
    }

    // ------------------------------------------------------------------ roulette
    static void roulette(AppView v, GuiGraphics g, int top) {
        CompoundTag r = res("roul");
        long t = since("roul");
        int n = r.contains("n") ? r.getInt("n") : -1;
        boolean spin = n >= 0 && t < 2500;
        int show = spin ? (int) ((System.currentTimeMillis() / 70) % 37) : n;
        int cx = v.cx + v.cw / 2;
        Draw.round(g, cx - 28, top, 56, 40, 20, 0xFF14532D);
        if (show >= 0) {
            int col = show == 0 ? 0xFF16A34A : rebirth.plus.server.Casino.RED.contains(show) ? RED : 0xFF111111;
            Draw.round(g, cx - 16, top + 6, 32, 28, 14, col);
            Draw.centered(g, v.font, String.valueOf(show), cx, top + 14, 0xFFFFFFFF, 1.4f, true);
        }
        int y = top + 46;
        if (n >= 0 && !spin) { result(v, g, y, r); }
        y += 14;
        y = betBar(v, g, y);
        String[][] bets = {{"red", "0", "Rouge"}, {"black", "0", "Noir"}, {"even", "0", "Pair"}, {"odd", "0", "Impair"}, {"low", "0", "1-18"}, {"high", "0", "19-36"},
                {"dozen", "0", "1-12"}, {"dozen", "1", "13-24"}, {"dozen", "2", "25-36"}};
        int per = v.cw < 200 ? 2 : 3, w = (v.cw - 3 * (per - 1)) / per;
        for (int i = 0; i < bets.length; i++) {
            String[] b = bets[i];
            int col = b[0].equals("red") ? RED : b[0].equals("black") ? 0xFF262626 : 0xFF166534;
            v.button(g, v.cx + (i % per) * (w + 3), y + (i / per) * 17, w, 15, b[2], col, () -> addBet(b[0], Integer.parseInt(b[1])));
        }
        y += (bets.length + per - 1) / per * 17 + 2;
        Draw.round(g, v.cx, y, v.cw - 76, 15, 5, v.CARD);
        v.box("num_roul", v.cx + 5, y + 4, v.cw - 86, 2, "Numéro 0-36", null);
        v.button(g, v.cx + v.cw - 72, y, 72, 15, "Sur ce n° (×36)", 0xFF166534, () -> {
            try { int k = Integer.parseInt(v.boxValue().trim()); if (k >= 0 && k <= 36) addBet("num", k); } catch (Exception ignored) {}
        });
        y += 19;
        long total = 0; StringBuilder sb = new StringBuilder();
        for (CompoundTag b : roulBets) { total += b.getLong("a"); sb.append(sb.length() > 0 ? ", " : "").append(b.getString("lbl")); }
        Draw.wrap(g, v.font, roulBets.isEmpty() ? "Aucune mise : clique sur une case." : "Mises (" + AppView.fmt(total) + " ◎) : " + sb, v.cx + 2, y, v.cw - 4, v.TXT, 3);
        y += 22;
        int hw = (v.cw - 4) / 2;
        v.button(g, v.cx, y, hw, 20, "Effacer", 0xFF5A5A66, roulBets::clear);
        v.button(g, v.cx + hw + 4, y, hw, 20, "LANCER", 0xFF15803D, () -> {
            if (roulBets.isEmpty() || (n >= 0 && since("roul") < 2500)) return;
            CompoundTag a = new CompoundTag(); ListTag l = new ListTag(); l.addAll(roulBets); a.put("bets", l);
            ClientHooks.action("cs_roul", a); roulBets.clear(); sound(1f);
        });
    }

    static void addBet(String k, int val) {
        CompoundTag b = new CompoundTag();
        b.putString("k", k); b.putInt("v", val); b.putLong("a", bet);
        String lbl = switch (k) { case "num" -> "n°" + val; case "red" -> "Rouge"; case "black" -> "Noir"; case "even" -> "Pair"; case "odd" -> "Impair"; case "low" -> "1-18"; case "high" -> "19-36"; case "dozen" -> (val * 12 + 1) + "-" + (val * 12 + 12); default -> k; };
        b.putString("lbl", lbl + " " + AppView.fmt(bet));
        roulBets.add(b);
        sound(1.8f);
    }

    // ------------------------------------------------------------------ cartes
    static void card(AppView v, GuiGraphics g, int x, int y, int c, boolean hidden) {
        int w = 22, h = 30;
        if (hidden) { Draw.round(g, x, y, w, h, 3, 0xFF1E3A8A); Draw.round(g, x + 3, y + 3, w - 6, h - 6, 2, 0xFF2563EB); return; }
        Draw.round(g, x, y, w, h, 3, 0xFFF8FAFC);
        String[] R = {"A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "V", "D", "R"};
        String[] S = {"♠", "♥", "♦", "♣"};
        int col = (c / 13 == 1 || c / 13 == 2) ? 0xFFDC2626 : 0xFF111827;
        Draw.text(g, v.font, R[c % 13], x + 3, y + 3, col, 0.8f, false);
        Draw.centered(g, v.font, S[c / 13], x + w / 2, y + 13, col, 1.3f, false);
    }

    // ------------------------------------------------------------------ blackjack
    static void blackjack(AppView v, GuiGraphics g, int top) {
        CompoundTag r = res("bj");
        boolean playing = r.contains("me") && !r.getBoolean("done");
        Draw.round(g, v.cx, top, v.cw, 92, 10, GREEN);
        if (r.contains("me")) {
            int[] dl = r.getIntArray("dl"), me = r.getIntArray("me");
            Draw.text(g, v.font, "Banque : " + r.getInt("dv"), v.cx + 6, top + 4, 0xFFE2E8F0, 0.75f, false);
            for (int i = 0; i < dl.length; i++) card(v, g, v.cx + 6 + i * 25, top + 13, dl[i], false);
            if (playing) card(v, g, v.cx + 6 + dl.length * 25, top + 13, 0, true);
            Draw.text(g, v.font, "Toi : " + r.getInt("mv"), v.cx + 6, top + 47, 0xFFE2E8F0, 0.75f, false);
            for (int i = 0; i < me.length; i++) card(v, g, v.cx + 6 + i * 25, top + 56, me[i], false);
        } else Draw.centered(g, v.font, "Blackjack : approche-toi de 21 sans dépasser", v.cx + v.cw / 2, top + 40, 0xFFE2E8F0, 0.8f, false);
        int y = top + 96;
        if (r.getBoolean("done")) { Draw.centered(g, v.font, r.getString("res"), v.cx + v.cw / 2, y, 0xFFFFFFFF, 0.85f, false); y += 11; result(v, g, y, r); y += 14; }
        if (playing) {
            int w = (v.cw - 6) / 3;
            v.button(g, v.cx, y, w, 20, "Tirer", 0xFF2563EB, () -> bj("hit"));
            v.button(g, v.cx + w + 3, y, w, 20, "Rester", 0xFFDC2626, () -> bj("stand"));
            v.button(g, v.cx + 2 * (w + 3), y, w, 20, "×2 mise", 0xFFCA8A04, () -> bj("double"));
        } else {
            y = betBar(v, g, y);
            v.button(g, v.cx, y, v.cw, 22, "DISTRIBUER", 0xFF15803D, () -> { CompoundTag a = new CompoundTag(); a.putString("op", "start"); a.putLong("bet", bet); ClientHooks.action("cs_bj", a); sound(1.3f); });
        }
    }

    static void bj(String op) { CompoundTag a = new CompoundTag(); a.putString("op", op); ClientHooks.action("cs_bj", a); sound(1.5f); }

    // ------------------------------------------------------------------ poker
    static void poker(AppView v, GuiGraphics g, int top) {
        CompoundTag st = res("poker").getCompound("poker");
        ListTag seats = st.getList("seats", 10);
        int bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        Draw.round(g, v.cx, y, v.cw, 44, 14, GREEN);
        int[] board = st.getIntArray("board");
        for (int i = 0; i < 5; i++) {
            int x = v.cx + v.cw / 2 - (5 * 25) / 2 + i * 25;
            if (i < board.length) card(v, g, x, y + 4, board[i], false); else Draw.round(g, x, y + 4, 22, 30, 3, 0x33FFFFFF);
        }
        Draw.centered(g, v.font, "Pot : " + AppView.fmt(st.getLong("pot")), v.cx + v.cw / 2, y + 36, GOLD, 0.7f, false);
        y += 48;
        int turn = st.getInt("turn");
        CompoundTag mine = null; int myIdx = -1;
        int per = v.wide ? 3 : 2, w = (v.cw - 3 * (per - 1)) / per;
        for (int i = 0; i < seats.size(); i++) {
            CompoundTag s = seats.getCompound(i);
            int x = v.cx + (i % per) * (w + 3), yy = y + (i / per) * 42;
            boolean on = i == turn;
            Draw.round(g, x, yy, w, 39, 7, s.contains("n") ? (on ? 0xFF854D0E : v.CARD) : v.CARD2);
            if (!s.contains("n")) { Draw.centered(g, v.font, "Place libre", x + w / 2, yy + 15, v.FAINT, 0.7f, false); continue; }
            if (s.getBoolean("me")) { mine = s; myIdx = i; }
            Draw.text(g, v.font, Draw.cut(v.font, (i == st.getInt("dealer") ? "Ⓓ " : "") + s.getString("n"), (int) ((w - 6) / 0.75f)), x + 4, yy + 3, s.getBoolean("me") ? GOLD : v.TXT, 0.75f, false);
            Draw.text(g, v.font, AppView.fmt(s.getLong("st")) + (s.getLong("b") > 0 ? "  mise " + s.getLong("b") : "") + (s.getBoolean("f") ? "  couché" : s.getBoolean("a") ? "  TAPIS" : ""), x + 4, yy + 12, v.DIM, 0.65f, false);
            int[] c = s.getIntArray("c");
            if (s.getBoolean("hc")) {
                g.pose().pushPose(); g.pose().translate(x + 4, yy + 20, 0); g.pose().scale(0.6f, 0.6f, 1);
                if (c.length == 2) { card(v, g, 0, 0, c[0], false); card(v, g, 25, 0, c[1], false); } else { card(v, g, 0, 0, 0, true); card(v, g, 25, 0, 0, true); }
                g.pose().popPose();
            }
        }
        y += (seats.size() + per - 1) / per * 42 + 2;
        y = Draw.wrap(g, v.font, st.getString("last"), v.cx + 2, y, v.cw - 4, v.TXT, 3) + 2;
        if (st.contains("sd")) for (var x : st.getCompound("sd").getList("hands", 10)) {
            CompoundTag hnd = (CompoundTag) x;
            Draw.text(g, v.font, hnd.getString("n") + " : " + hnd.getString("h") + (hnd.getLong("w") > 0 ? "  +" + hnd.getLong("w") : ""), v.cx + 4, y, hnd.getLong("w") > 0 ? 0xFF22C55E : v.DIM, 0.7f, false);
            y += 10;
        }
        if (mine == null) {
            Draw.text(g, v.font, "S'asseoir avec :", v.cx + 2, y + 2, v.TXT, 0.8f, false);
            y += 12;
            long[] caves = {200, 500, 1000, 5000};
            int cw4 = (v.cw - 9) / 4;
            for (int i = 0; i < 4; i++) { long c = caves[i]; v.button(g, v.cx + i * (cw4 + 3), y, cw4, 16, AppView.fmt(c), 0xFF7C3AED, () -> pk("join", c)); }
            y += 20;
        } else {
            if (myIdx == turn && st.getInt("street") >= 0) {
                long toCall = st.getLong("cur") - mine.getLong("b");
                long left = Math.max(0, (st.getLong("turnEnd") - System.currentTimeMillis()) / 1000);
                Draw.text(g, v.font, "À toi de jouer (" + left + " s)", v.cx + 2, y, GOLD, 0.85f, false);
                y += 11;
                int bw = (v.cw - 9) / 4;
                v.button(g, v.cx, y, bw, 18, "Coucher", 0xFF5A5A66, () -> pk("fold", 0));
                v.button(g, v.cx + bw + 3, y, bw, 18, toCall > 0 ? "Suivre " + toCall : "Parler", 0xFF2563EB, () -> pk(toCall > 0 ? "call" : "check", 0));
                long raise = st.getLong("cur") + st.getLong("minr");
                v.button(g, v.cx + 2 * (bw + 3), y, bw, 18, "→ " + raise, 0xFFCA8A04, () -> pk("raise", raise));
                v.button(g, v.cx + 3 * (bw + 3), y, bw, 18, "Tapis", 0xFFDC2626, () -> pk("allin", 0));
                y += 22;
                long pot = st.getLong("pot");
                v.button(g, v.cx, y, (v.cw - 3) / 2, 16, "Relance ×2 (" + (raise * 2) + ")", 0xFF92400E, () -> pk("raise", raise * 2));
                v.button(g, v.cx + (v.cw - 3) / 2 + 3, y, (v.cw - 3) / 2, 16, "Relance pot (" + Math.max(raise, pot) + ")", 0xFF92400E, () -> pk("raise", Math.max(raise, pot)));
                y += 20;
            } else if (st.getInt("street") < 0) { Draw.text(g, v.font, "La prochaine main commence bientôt (2 joueurs minimum)…", v.cx + 2, y, v.DIM, 0.7f, false); y += 12; }
            v.button(g, v.cx, y, v.cw, 16, "Quitter la table (jetons → pièces)", 0xFF5A5A66, () -> pk("leave", 0));
            y += 20;
        }
        v.endScroll(g, y, top, bottom);
    }

    static void pk(String op, long amount) {
        CompoundTag a = new CompoundTag(); a.putString("op", op); a.putLong("amount", amount);
        ClientHooks.action("cs_poker", a); sound(1.4f);
    }

    // ------------------------------------------------------------------ crash
    static double mult(long ms) { return Math.floor(Math.pow(Math.E, 0.00006 * ms) * 100) / 100.0; }

    static void crash(AppView v, GuiGraphics g, int top) {
        CompoundTag r = res("crash");
        boolean run = r.getBoolean("run");
        double m = run ? mult(System.currentTimeMillis() - r.getLong("start")) : r.getDouble("m");
        int h = 70;
        Draw.round(g, v.cx, top, v.cw, h, 10, 0xFF0B1120);
        // courbe
        double maxM = Math.max(2, m * 1.2);
        long dur = (long) (Math.log(Math.max(1.0001, m)) / 0.00006);
        int px = -1, py = -1;
        for (int i = 0; i <= 40; i++) {
            long t = dur * i / 40;
            double mm = Math.pow(Math.E, 0.00006 * t);
            int x = v.cx + 6 + (v.cw - 12) * i / 40, y = top + h - 6 - (int) ((h - 12) * (mm - 1) / (maxM - 1));
            if (px >= 0) g.fill(Math.min(px, x), Math.min(py, y), Math.max(px, x) + 1, Math.max(py, y) + 1, run ? 0xFF22C55E : (r.getLong("win") > 0 ? 0xFF22C55E : 0xFFEF4444));
            px = x; py = y;
        }
        Draw.centered(g, v.font, String.format(Locale.ROOT, "×%.2f", m), v.cx + v.cw / 2, top + 22, run ? 0xFFFFFFFF : (r.getLong("win") > 0 ? 0xFF22C55E : 0xFFEF4444), 2.2f, true);
        int y = top + h + 4;
        if (!run && r.contains("crash")) {
            Draw.centered(g, v.font, "Crash à ×" + r.getDouble("crash"), v.cx + v.cw / 2, y, v.DIM, 0.75f, false);
            y += 10; result(v, g, y, r); y += 14;
        }
        if (run) {
            v.button(g, v.cx, y, v.cw, 24, "ENCAISSER " + AppView.fmt(Math.round(r.getLong("bet") * m)) + " ◎", 0xFF16A34A, () -> { CompoundTag a = new CompoundTag(); a.putString("op", "cash"); ClientHooks.action("cs_crash", a); sound(2f); });
        } else {
            y = betBar(v, g, y);
            v.button(g, v.cx, y, v.cw, 22, "LANCER", 0xFF0EA5E9, () -> { CompoundTag a = new CompoundTag(); a.putString("op", "start"); a.putLong("bet", bet); ClientHooks.action("cs_crash", a); sound(1f); });
            y += 26;
            Draw.wrap(g, v.font, "Le multiplicateur monte… encaisse avant qu'il ne s'écrase !", v.cx + 2, y, v.cw - 4, v.DIM, 2);
        }
    }

    // ------------------------------------------------------------------ mines
    static void mines(AppView v, GuiGraphics g, int top) {
        CompoundTag r = res("mines");
        boolean playing = r.contains("open") && !r.getBoolean("done");
        Set<Integer> open = new HashSet<>(), bombs = new HashSet<>();
        for (int i : r.getIntArray("open")) open.add(i);
        for (int i : r.getIntArray("mines")) bombs.add(i);
        int s = Math.min(26, (v.cw - 20) / 5), x0 = v.cx + v.cw / 2 - (s * 5 + 8) / 2;
        for (int i = 0; i < 25; i++) {
            int x = x0 + (i % 5) * (s + 2), y = top + (i / 5) * (s + 2);
            boolean o = open.contains(i), b = bombs.contains(i);
            int col = o ? (b ? 0xFFDC2626 : 0xFF16A34A) : b ? 0xFF7F1D1D : v.hover(x, y, s, s) && playing ? 0xFF475569 : 0xFF334155;
            Draw.round(g, x, y, s, s, 4, col);
            if (o && !b) Draw.centered(g, v.font, "◆", x + s / 2, y + s / 2 - 4, 0xFFBBF7D0, 1f, false);
            if (b) Draw.centered(g, v.font, "✹", x + s / 2, y + s / 2 - 4, 0xFFFFFFFF, 1f, false);
            int idx = i;
            if (playing && !o) v.hit(x, y, s, s, () -> { CompoundTag a = new CompoundTag(); a.putString("op", "pick"); a.putInt("i", idx); ClientHooks.action("cs_mines", a); sound(1.7f); });
        }
        int y = top + 5 * (s + 2) + 4;
        if (r.getBoolean("done")) { result(v, g, y, r); y += 14; }
        if (playing) {
            Draw.text(g, v.font, String.format(Locale.ROOT, "Actuel ×%.2f • prochain ×%.2f", r.getDouble("m"), r.getDouble("next")), v.cx + 2, y, v.TXT, 0.8f, false);
            y += 12;
            v.button(g, v.cx, y, v.cw, 22, "ENCAISSER " + AppView.fmt(Math.round(r.getLong("bet") * r.getDouble("m"))) + " ◎", open.isEmpty() ? 0xFF5A5A66 : 0xFF16A34A, () -> { CompoundTag a = new CompoundTag(); a.putString("op", "cash"); ClientHooks.action("cs_mines", a); sound(2f); });
        } else {
            int[] opts = {1, 3, 5, 10, 24};
            int w = (v.cw - 12) / 5;
            for (int i = 0; i < opts.length; i++) { int m = opts[i]; v.chip(g, v.cx + i * (w + 3), y, w, m + " ✹", mines == m, () -> mines = m); }
            y += 18;
            y = betBar(v, g, y);
            v.button(g, v.cx, y, v.cw, 22, "JOUER", 0xFFEA580C, () -> { CompoundTag a = new CompoundTag(); a.putString("op", "start"); a.putLong("bet", bet); a.putInt("mines", mines); ClientHooks.action("cs_mines", a); sound(1f); });
        }
    }

    // ------------------------------------------------------------------ plinko
    static void plinko(AppView v, GuiGraphics g, int top) {
        CompoundTag r = res("plinko");
        long t = since("plinko");
        int rows = 12, h = 96, w = v.cw;
        Draw.round(g, v.cx, top, w, h + 16, 10, 0xFF1E1B4B);
        for (int row = 0; row < rows; row++) for (int k = 0; k <= row; k++) {
            int x = v.cx + w / 2 + (int) ((k - row / 2.0) * (w - 20) / 13.0), y = top + 6 + row * h / rows;
            g.fill(x, y, x + 2, y + 2, 0xFFC7D2FE);
        }
        double[] mult = rebirth.plus.server.Casino.PLINKO[Math.max(0, Math.min(2, r.contains("risk") ? r.getInt("risk") : risk))];
        for (int k = 0; k < 13; k++) {
            int x = v.cx + 4 + k * (w - 8) / 13;
            double m = mult[k];
            int col = m >= 5 ? 0xFFDC2626 : m >= 1.5 ? 0xFFF97316 : m >= 1 ? 0xFFFACC15 : 0xFF64748B;
            Draw.round(g, x, top + h + 2, (w - 8) / 13 - 1, 12, 3, col);
            Draw.centered(g, v.font, m >= 10 ? String.valueOf((int) m) : String.valueOf(m), x + (w - 8) / 26, top + h + 5, 0xFF111111, 0.5f, false);
        }
        boolean anim = r.contains("path") && t < 1800;
        if (r.contains("path")) {
            int path = r.getInt("path");
            double prog = Math.min(1, t / 1800.0) * rows;
            int row = (int) prog; double f = prog - row;
            int k0 = 0; for (int i = 0; i < Math.min(row, rows); i++) if ((path >> i & 1) == 1) k0++;
            int k1 = k0 + (row < rows && (path >> row & 1) == 1 ? 1 : 0);
            double kk = k0 + (k1 - k0) * f, rr = Math.min(rows, row + f);
            int x = v.cx + w / 2 + (int) ((kk - rr / 2.0) * (w - 20) / 13.0), y = top + 4 + (int) (rr * h / rows);
            Draw.round(g, x - 3, y - 3, 7, 7, 3, 0xFFFF4D8D);
        }
        int y = top + h + 20;
        if (r.contains("path") && !anim) { result(v, g, y, r); y += 14; }
        String[] rl = {"Faible", "Moyen", "Fort"};
        int rw = (v.cw - 6) / 3;
        for (int i = 0; i < 3; i++) { int k = i; v.chip(g, v.cx + i * (rw + 3), y, rw, "Risque " + rl[i], risk == k, () -> risk = k); }
        y += 18;
        y = betBar(v, g, y);
        v.button(g, v.cx, y, v.cw, 22, "LÂCHER LA BILLE", 0xFFDB2777, () -> {
            if (since("plinko") < 1800 && res("plinko").contains("path")) return;
            CompoundTag a = new CompoundTag(); a.putLong("bet", bet); a.putInt("risk", risk); ClientHooks.action("cs_plinko", a); sound(1.2f);
        });
    }

    // ------------------------------------------------------------------ courses
    static void race(AppView v, GuiGraphics g, int top) {
        CompoundTag r = res("race");
        long t = since("race");
        ListTag steps = r.getList("steps", 11);
        int step = steps.isEmpty() ? -1 : (int) Math.min(steps.size() - 1, t / 150);
        boolean running = step >= 0 && step < steps.size() - 1;
        String[] names = rebirth.plus.server.Casino.HORSES;
        int[] cols = {0xFFEF4444, 0xFF3B82F6, 0xFF22C55E, 0xFFF59E0B, 0xFFA855F7, 0xFFEC4899};
        int lane = 15, w = v.cw - 70;
        Draw.round(g, v.cx, top, v.cw, lane * 6 + 6, 8, 0xFF365314);
        for (int i = 0; i < 6; i++) {
            int y = top + 4 + i * lane;
            g.fill(v.cx + 66, y + lane - 2, v.cx + v.cw - 4, y + lane - 1, 0x33FFFFFF);
            Draw.text(g, v.font, Draw.cut(v.font, names[i], 70), v.cx + 4, y + 3, horse == i ? GOLD : 0xFFFFFFFF, 0.7f, false);
            int prog = step >= 0 ? steps.get(step) instanceof net.minecraft.nbt.IntArrayTag ia ? ia.getAsIntArray()[i] : 0 : 0;
            int x = v.cx + 66 + (w - 12) * Math.min(1000, prog) / 1000;
            Draw.text(g, v.font, "♞", x, y + 1, cols[i], 1.1f, true);
        }
        g.fill(v.cx + v.cw - 6, top + 4, v.cx + v.cw - 5, top + 4 + lane * 6, 0xFFFFFFFF);
        int y = top + lane * 6 + 10;
        if (step >= 0 && !running) {
            Draw.centered(g, v.font, "Vainqueur : " + names[r.getInt("winner")], v.cx + v.cw / 2, y, GOLD, 0.9f, true);
            y += 11; result(v, g, y, r); y += 14;
        }
        int hper = v.cw < 200 ? 2 : 3, hw = (v.cw - 3 * (hper - 1)) / hper;
        for (int i = 0; i < 6; i++) {
            int k = i;
            v.chip(g, v.cx + (i % hper) * (hw + 3), y + (i / hper) * 16, hw, names[i] + " ×" + rebirth.plus.server.Casino.odds(i), horse == k, () -> horse = k);
        }
        y += (6 + hper - 1) / hper * 16 + 2;
        y = betBar(v, g, y);
        v.button(g, v.cx, y, v.cw, 22, "PARIER ET LANCER LA COURSE", 0xFF92400E, () -> {
            if (running) return;
            CompoundTag a = new CompoundTag(); a.putLong("bet", bet); a.putInt("horse", horse); ClientHooks.action("cs_race", a); sound(1f);
        });
    }

    // ------------------------------------------------------------------ classement
    static void top(AppView v, GuiGraphics g, int top) {
        ListTag l = res("sync").getList("best", 10);
        Draw.text(g, v.font, "PLUS GROS GAINS DE LA SEMAINE", v.cx + 2, top, v.DIM, 0.75f, false);
        int y = top + 12;
        if (l.isEmpty()) Draw.text(g, v.font, "Personne n'a encore gagné cette semaine.", v.cx + 2, y, v.DIM, 0.8f, false);
        for (int i = 0; i < l.size(); i++) {
            CompoundTag e = l.getCompound(i);
            Draw.round(g, v.cx, y, v.cw, 20, 6, i == 0 ? 0xFF854D0E : v.CARD);
            Draw.text(g, v.font, (i + 1) + ". " + e.getString("n"), v.cx + 6, y + 6, v.TXT, 0.85f, false);
            String w = "+" + AppView.fmt(e.getLong("g")) + " ◎ (" + e.getString("gm") + ")";
            Draw.text(g, v.font, w, v.cx + v.cw - Math.round(v.font.width(w) * 0.7f) - 6, y + 7, GOLD, 0.7f, false);
            y += 23;
        }
    }
}
