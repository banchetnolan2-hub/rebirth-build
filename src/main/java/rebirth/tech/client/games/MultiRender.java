package rebirth.tech.client.games;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import rebirth.tech.games.*;

/** Dessine l'etat d'une partie de Console (meme code pour l'ecran du joueur et pour la TV). */
public final class MultiRender {
    private MultiRender() {}

    static final int BG = 0xFF070A12, TXT = 0xFFE8ECF6, DIM = 0xFF8A93AB;
    static final int[] PC = GameInfo.PLAYER_COLORS;

    public static String name(CompoundTag t, int i) {
        ListTag l = t.getList("names", Tag.TAG_STRING);
        return i >= 0 && i < l.size() ? l.getString(i) : "?";
    }

    static int dark(int c, float k) {
        int r = (int) (((c >> 16) & 255) * k), g = (int) (((c >> 8) & 255) * k), b = (int) ((c & 255) * k);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** t = tag complet (names, me, status, state...). hoverCol : colonne survolee (Puissance 4) ou -1 */
    public static void render(CompoundTag t, Painter p, long now, int hover) {
        String game = t.getString("game");
        CompoundTag s = t.getCompound("state");
        int me = t.getInt("me");
        switch (game) {
            case "pong" -> pong(t, s, p);
            case "connect4" -> connect4(t, s, p, me, hover);
            case "tictactoe" -> tictactoe(t, s, p, me, hover);
            case "tron" -> tron(t, s, p, now);
            case "battleship" -> battleship(t, s, p, me, hover);
            case "bomber" -> bomber(t, s, p, now);
            case "racing" -> racing(t, s, p);
            default -> p.rect(0, 0, 160, 100, BG);
        }
        int cd = s.getInt("cd");
        if (cd > 0) {
            p.rect(55, 38, 50, 24, 0xCC000000);
            p.center(cd > 10 ? String.valueOf(1 + cd / 20) : "GO !", 80, 42, TXT, 3.2f);
        }
        if (t.getInt("status") == ConsoleManager.OVER) {
            p.rect(0, 36, 160, 28, 0xDD000000);
            int w = s.getInt("win");
            p.center(t.getString("result"), 80, 40, w >= 0 ? PC[w % 4] : TXT, 2.4f);
            p.center(w == me && me >= 0 ? "Bravo !" : "Retour au salon dans un instant…", 80, 54, DIM, 1f);
        }
    }

    /** clic sur la toile : action a envoyer (-1 = rien) */
    public static int click(CompoundTag t, float x, float y) {
        int me = t.getInt("me");
        CompoundTag s = t.getCompound("state");
        switch (t.getString("game")) {
            case "connect4" -> { return col(x); }
            case "tictactoe" -> {
                if (x < 41 || x >= 119 || y < 16 || y >= 94) return -1;
                return (int) ((y - 16) / 26) * 3 + (int) ((x - 41) / 26);
            }
            case "battleship" -> {
                if (me < 0 || x < 88 || x >= 88 + 64 || y < 22 || y >= 22 + 64) return -1;
                return (int) ((y - 22) / 8) * 8 + (int) ((x - 88) / 8);
            }
            default -> { return -1; }
        }
    }

    public static int col(float x) {
        if (x < 34.5f || x >= 34.5f + 7 * 13) return -1;
        return (int) ((x - 34.5f) / 13);
    }

    static void names2(CompoundTag t, Painter p, int turn) {
        String a = name(t, 0), b = name(t, 1);
        p.rect(0, 0, 160, 9, 0xFF0B0F1A);
        p.text((turn == 0 ? "▶ " : "") + a, 3, 2, PC[0], 1f);
        String bb = b + (turn == 1 ? " ◀" : "");
        p.text(bb, 157 - p.width(bb, 1f), 2, PC[1], 1f);
    }

    // ------------------------------------------------------------------ Pong
    static void pong(CompoundTag t, CompoundTag s, Painter p) {
        p.rect(0, 0, 160, 100, BG);
        for (int y = 0; y < 100; y += 6) p.rect(79.5f, y, 1, 3, 0x33FFFFFF);
        int[] sc = s.getIntArray("score");
        if (sc.length == 2) {
            p.center(String.valueOf(sc[0]), 60, 6, dark(PC[0], 0.8f), 3f);
            p.center(String.valueOf(sc[1]), 100, 6, dark(PC[1], 0.8f), 3f);
        }
        p.text(name(t, 0), 3, 92, PC[0], 0.9f);
        String b = name(t, 1);
        p.text(b, 157 - p.width(b, 0.9f), 92, PC[1], 0.9f);
        p.rect(MPong.PX0, s.getFloat("p0"), MPong.PW, MPong.PH, PC[0]);
        p.rect(MPong.PX1, s.getFloat("p1"), MPong.PW, MPong.PH, PC[1]);
        if (s.getInt("serve") % 6 < 4 || s.getInt("serve") == 0) p.rect(s.getFloat("bx"), s.getFloat("by"), MPong.BS, MPong.BS, 0xFFFFFFFF);
    }

    // ------------------------------------------------------------------ Puissance 4
    static void connect4(CompoundTag t, CompoundTag s, Painter p, int me, int hover) {
        p.rect(0, 0, 160, 100, BG);
        int turn = s.getInt("turn");
        names2(t, p, turn);
        int[] b = s.getIntArray("b");
        int[] line = s.getIntArray("line");
        float x0 = 34.5f, y0 = 14, c = 13;
        if (hover >= 0 && me == turn && t.getInt("status") == ConsoleManager.PLAYING) {
            p.rect(x0 + hover * c, y0, c, 6 * c, 0x22FFFFFF);
            p.disc(x0 + hover * c + c / 2, 11.5f, 2.5f, PC[me]);
        }
        p.rect(x0 - 2, y0 - 1, 7 * c + 4, 6 * c + 3, 0xFF1D4ED8);
        for (int i = 0; i < 42 && i < b.length; i++) {
            float cx = x0 + (i % 7) * c + c / 2, cy = y0 + (i / 7) * c + c / 2;
            p.disc(cx, cy, 5.2f, b[i] == 0 ? 0xFF0A1022 : PC[b[i] - 1]);
            if (b[i] != 0) p.disc(cx - 1.4f, cy - 1.4f, 1.6f, 0x44FFFFFF);
        }
        for (int i : line) p.disc(x0 + (i % 7) * c + c / 2, y0 + (i / 7) * c + c / 2, 1.8f, 0xFFFFFFFF);
    }

    // ------------------------------------------------------------------ Morpion
    static void tictactoe(CompoundTag t, CompoundTag s, Painter p, int me, int hover) {
        p.rect(0, 0, 160, 100, BG);
        int turn = s.getInt("turn");
        names2(t, p, turn);
        int[] b = s.getIntArray("b");
        float x0 = 41, y0 = 16, c = 26;
        p.rect(x0 + c - 0.75f, y0 + 2, 1.5f, 3 * c - 4, 0xFF334155);
        p.rect(x0 + 2 * c - 0.75f, y0 + 2, 1.5f, 3 * c - 4, 0xFF334155);
        p.rect(x0 + 2, y0 + c - 0.75f, 3 * c - 4, 1.5f, 0xFF334155);
        p.rect(x0 + 2, y0 + 2 * c - 0.75f, 3 * c - 4, 1.5f, 0xFF334155);
        int[] line = s.getIntArray("line");
        for (int i : line) p.rect(x0 + (i % 3) * c + 2, y0 + (i / 3) * c + 2, c - 4, c - 4, 0x33FFFFFF);
        for (int i = 0; i < 9 && i < b.length; i++) {
            float cx = x0 + (i % 3) * c + c / 2, cy = y0 + (i / 3) * c + c / 2;
            if (b[i] == 1) for (int k = -7; k <= 7; k++) { p.rect(cx + k - 1, cy + k - 1, 2.4f, 2.4f, PC[0]); p.rect(cx + k - 1, cy - k - 1, 2.4f, 2.4f, PC[0]); }
            if (b[i] == 2) { p.disc(cx, cy, 8.5f, PC[1]); p.disc(cx, cy, 6.2f, BG); }
            if (b[i] == 0 && hover == i && me == turn) p.rect(cx - 3, cy - 3, 6, 6, 0x33FFFFFF);
        }
    }

    // ------------------------------------------------------------------ Tron
    static void tron(CompoundTag t, CompoundTag s, Painter p, long now) {
        p.rect(0, 0, 160, 100, 0xFF03050B);
        for (int x = 0; x < 160; x += 10) p.rect(x, 0, 0.3f, 100, 0x2222D3EE);
        for (int y = 0; y < 100; y += 10) p.rect(0, y, 160, 0.3f, 0x2222D3EE);
        byte[] g = s.getByteArray("g");
        // une bande par suite de cases de la meme couleur (beaucoup moins de formes a dessiner)
        for (int y = 0; y < MTron.GH; y++) {
            int x = 0;
            while (x < MTron.GW) {
                int k = y * MTron.GW + x;
                if (k >= g.length) return;
                int v = g[k];
                if (v == 0) { x++; continue; }
                int x2 = x;
                while (x2 + 1 < MTron.GW && g[y * MTron.GW + x2 + 1] == v) x2++;
                p.rect(x * 2, y * 2, (x2 - x + 1) * 2, 2, dark(PC[(v - 1) % 4], 0.75f));
                x = x2 + 1;
            }
        }
        int[] xs = s.getIntArray("x"), ys = s.getIntArray("y");
        byte[] al = s.getByteArray("alive");
        for (int i = 0; i < xs.length; i++) {
            boolean a = i < al.length && al[i] == 1;
            p.rect(xs[i] * 2 - 0.5f, ys[i] * 2 - 0.5f, 3, 3, a ? 0xFFFFFFFF : 0xFF555555);
            p.text(name(t, i), Math.min(150, xs[i] * 2 + 3), Math.max(1, ys[i] * 2 - 5), a ? PC[i] : DIM, 0.7f);
        }
    }

    // ------------------------------------------------------------------ Bataille navale
    static void battleship(CompoundTag t, CompoundTag s, Painter p, int me, int hover) {
        p.rect(0, 0, 160, 100, 0xFF06111F);
        int turn = s.getInt("turn");
        names2(t, p, turn);
        int left = me >= 0 ? me : 0, right = 1 - left;
        board(p, 8, 22, s, left, me == left, -1);
        board(p, 88, 22, s, right, false, me >= 0 && turn == me ? hover : -1);
        p.center(me >= 0 ? "Ta flotte" : name(t, left), 40, 13, PC[left], 1f);
        p.center(me >= 0 ? "Flotte ennemie" : name(t, right), 120, 13, PC[right], 1f);
        if (me >= 0 && t.getInt("status") == ConsoleManager.PLAYING)
            p.center(turn == me ? "À toi : clique sur la grille ennemie" : "L'adversaire vise…", 80, 90, turn == me ? 0xFF84F06A : DIM, 0.9f);
    }

    static void board(Painter p, float x0, float y0, CompoundTag s, int b, boolean own, int hover) {
        int[] shots = s.getIntArray("s" + b), sunk = s.getIntArray("k" + b);
        int[] ships = own ? s.getIntArray("own") : s.getIntArray("r" + b);
        p.rect(x0 - 1, y0 - 1, 66, 66, 0xFF1E3A5F);
        for (int i = 0; i < 64; i++) {
            float x = x0 + (i % 8) * 8, y = y0 + (i / 8) * 8;
            boolean ship = ships.length == 64 && ships[i] != 0, sk = sunk.length == 64 && sunk[i] == 1;
            p.rect(x, y, 7.4f, 7.4f, sk ? 0xFF7F1D1D : ship ? 0xFF64748B : 0xFF0C2440);
            int sh = shots.length == 64 ? shots[i] : 0;
            if (sh == 1) p.disc(x + 3.7f, y + 3.7f, 1.2f, 0xFFCBD5E1);
            if (sh == 2) { p.disc(x + 3.7f, y + 3.7f, 2.6f, 0xFFFF4D5E); p.disc(x + 3.7f, y + 3.7f, 1.1f, 0xFFFACC15); }
            if (hover == i && sh == 0) p.frame(x, y, 7.4f, 7.4f, 0.8f, 0xFFFFFFFF);
        }
    }

    // ------------------------------------------------------------------ Bombes & briques
    static void bomber(CompoundTag t, CompoundTag s, Painter p, long now) {
        p.rect(0, 0, 160, 100, 0xFF0B1020);
        byte[] g = s.getByteArray("g");
        float x0 = 5, y0 = 8, c = 10;
        for (int i = 0; i < g.length; i++) {
            float x = x0 + (i % MBomber.GW) * c, y = y0 + (i / MBomber.GW) * c;
            switch (g[i]) {
                case MBomber.WALL -> { p.rect(x, y, c, c, 0xFF334155); p.rect(x, y, c, 1, 0xFF475569); }
                case MBomber.CRATE -> { p.rect(x + 0.5f, y + 0.5f, c - 1, c - 1, 0xFF92400E); p.rect(x + 1.5f, y + 4.5f, c - 3, 1, 0xFF78350F); p.rect(x + 4.5f, y + 1.5f, 1, c - 3, 0xFF78350F); }
                case MBomber.P_RANGE -> { p.rect(x, y, c, c, 0xFF111827); p.disc(x + 5, y + 5, 3.2f, 0xFFFB923C); p.center("+", x + 5, y + 2.6f, 0xFFFFFFFF, 1f); }
                case MBomber.P_BOMB -> { p.rect(x, y, c, c, 0xFF111827); p.disc(x + 5, y + 5, 3.2f, 0xFF22D3EE); p.center("B", x + 5, y + 2.6f, 0xFFFFFFFF, 1f); }
                default -> p.rect(x, y, c, c, ((i % MBomber.GW + i / MBomber.GW) % 2 == 0) ? 0xFF14532D : 0xFF166534);
            }
        }
        int[] bombs = s.getIntArray("bombs");
        for (int i = 0; i + 2 < bombs.length; i += 3) {
            float pulse = 3 + (bombs[i + 2] % 10 < 5 ? 0.6f : 0);
            p.disc(x0 + bombs[i] * c + 5, y0 + bombs[i + 1] * c + 5.5f, pulse, 0xFF111111);
            p.rect(x0 + bombs[i] * c + 6, y0 + bombs[i + 1] * c + 1, 1, 2, bombs[i + 2] % 4 < 2 ? 0xFFFACC15 : 0xFFFB923C);
        }
        int[] fl = s.getIntArray("flames");
        for (int i = 0; i + 1 < fl.length; i += 2) {
            p.rect(x0 + fl[i] * c, y0 + fl[i + 1] * c, c, c, 0xFFF97316);
            p.rect(x0 + fl[i] * c + 2, y0 + fl[i + 1] * c + 2, c - 4, c - 4, 0xFFFDE68A);
        }
        int[] px = s.getIntArray("px"), py = s.getIntArray("py");
        byte[] al = s.getByteArray("alive");
        for (int i = 0; i < px.length; i++) {
            if (i < al.length && al[i] == 0) continue;
            float x = x0 + px[i] / 100f * c + 1.5f, y = y0 + py[i] / 100f * c + 1;
            p.rect(x, y, 7, 8, PC[i % 4]);
            p.rect(x + 1.5f, y + 2, 1.2f, 1.5f, 0xFF111111); p.rect(x + 4.3f, y + 2, 1.2f, 1.5f, 0xFF111111);
        }
        p.rect(0, 0, 160, 7, 0xFF0B0F1A);
        float tx = 3;
        for (int i = 0; i < px.length; i++) {
            boolean a = i < al.length && al[i] == 1;
            String n = (a ? "" : "✖ ") + name(t, i);
            p.text(n, tx, 1.5f, a ? PC[i % 4] : DIM, 0.8f);
            tx += p.width(n, 0.8f) + 8;
        }
    }

    // ------------------------------------------------------------------ Mini Racing
    private static boolean[] road;

    static void racing(CompoundTag t, CompoundTag s, Painter p) {
        if (road == null) {
            road = new boolean[80 * 50];
            for (int y = 0; y < 50; y++) for (int x = 0; x < 80; x++) road[y * 80 + x] = MRacing.distToTrack(x * 2 + 1, y * 2 + 1) < MRacing.HALF;
        }
        p.rect(0, 0, 160, 100, 0xFF166534);
        for (int y = 0; y < 50; y++) {
            int x = 0;
            while (x < 80) {
                if (!road[y * 80 + x]) { x++; continue; }
                int x2 = x;
                while (x2 + 1 < 80 && road[y * 80 + x2 + 1]) x2++;
                p.rect(x * 2, y * 2, (x2 - x + 1) * 2, 2, 0xFF3F3F46);
                x = x2 + 1;
            }
        }
        float[] a = MRacing.TRACK[0], b = MRacing.TRACK[1];
        float ang = (float) Math.atan2(b[1] - a[1], b[0] - a[0]);
        for (int k = -4; k <= 4; k++) {
            float px = a[0] - (float) Math.sin(ang) * k * 2.2f, py = a[1] + (float) Math.cos(ang) * k * 2.2f;
            p.rect(px - 1, py - 1, 2, 2, (k + 4) % 2 == 0 ? 0xFFFFFFFF : 0xFF111111);
        }
        int[] xs = s.getIntArray("x"), ys = s.getIntArray("y"), as = s.getIntArray("a"), lap = s.getIntArray("lap");
        p.rect(0, 0, 160, 7, 0xAA0B0F1A);
        float tx = 3;
        for (int i = 0; i < xs.length; i++) {
            String n = name(t, i) + " " + Math.min(MRacing.LAPS, (i < lap.length ? lap[i] : 0) + 1) + "/" + MRacing.LAPS;
            p.text(n, tx, 1.5f, PC[i % 4], 0.8f);
            tx += p.width(n, 0.8f) + 8;
        }
        for (int i = 0; i < xs.length; i++) {
            float x = xs[i] / 100f, y = ys[i] / 100f, an = as[i] / 1000f;
            float dx = (float) Math.cos(an), dy = (float) Math.sin(an);
            for (int k = -2; k <= 2; k++) p.rect(x + dx * k * 0.9f - 1.4f, y + dy * k * 0.9f - 1.4f, 2.8f, 2.8f, PC[i % 4]);
            p.rect(x + dx * 2.6f - 0.8f, y + dy * 2.6f - 0.8f, 1.6f, 1.6f, 0xFFFFFFFF);
        }
    }

    // ------------------------------------------------------------------ ecrans hors partie (TV)
    public static void idle(Painter p, long now, String line1, String line2) {
        p.rect(0, 0, 160, 100, 0xFF060814);
        for (int i = 0; i < 5; i++) {
            float k = ((now / 40 + i * 20) % 100) / 100f;
            p.rect(0, k * 100, 160, 0.4f, 0x1522D3EE);
        }
        p.center("REBIRTH", 80, 30, 0xFF22D3EE, 3.2f);
        p.center("T V", 80, 46, 0xFFFF2E88, 1.6f);
        if (line1 != null) p.center(line1, 80, 62, TXT, 1.2f);
        if (line2 != null) p.center(line2, 80, 72, DIM, 1f);
    }
}
