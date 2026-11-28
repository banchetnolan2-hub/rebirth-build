package rebirth.tech.games;

import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

/**
 * Bots des jeux de console (places vides). Niveau 0 facile, 1 moyen, 2 difficile.
 * Ils jouent avec les memes regles que les joueurs (touches ou coups).
 */
public final class Bots {
    public static final String[] NAMES = {"Claude", "ChatGPT", "Gemini", "Grok", "Mistral", "Copilot", "Llama", "DeepSeek"};
    public static final String[] LEVELS = {"facile", "moyen", "difficile"};

    private Bots() {}

    /** delai de reflexion (jeux au tour par tour) */
    private static final int[] WAIT = new int[8];

    public static void think(MultiGame g, int i, int lvl, RandomSource r) {
        if (g.over() || !g.alive[i]) { g.input[i] = 0; return; }
        if (g instanceof MPong p) pong(p, i, lvl, r);
        else if (g instanceof MTron t) tron(t, i, lvl, r);
        else if (g instanceof MRacing c) racing(c, i, lvl, r);
        else if (g instanceof MBomber b) bomber(b, i, lvl, r);
        else {
            // tour par tour : on attend un peu avant de jouer (on "reflechit")
            if (++WAIT[i % 8] < 18 + r.nextInt(14)) return;
            WAIT[i % 8] = 0;
            if (g instanceof MTicTacToe t && t.turn == i) g.action(i, ttt(t, i, lvl, r));
            else if (g instanceof MConnect4 c && c.turn == i) g.action(i, c4(c, i, lvl, r));
            else if (g instanceof MBattleship s && s.turn == i) g.action(i, ship(s, i, lvl, r));
        }
    }

    // ------------------------------------------------------------------ Pong : suit la balle (avec un peu de retard selon le niveau)
    private static void pong(MPong p, int i, int lvl, RandomSource r) {
        float target = p.by + MPong.BS / 2f;
        boolean coming = (i == 0 && p.vx < 0) || (i == 1 && p.vx > 0);
        if (!coming && lvl < 2) target = 48;
        float center = p.py[i] + MPong.PH / 2f;
        float dead = lvl == 0 ? 7 : lvl == 1 ? 4 : 1.5f;
        int m = 0;
        if (lvl == 0 && r.nextInt(5) == 0) m = 0;
        else if (target < center - dead) m = MultiGame.UP;
        else if (target > center + dead) m = MultiGame.DOWN;
        p.input[i] = m;
    }

    // ------------------------------------------------------------------ Tron : va vers la direction la plus degagee
    private static int free(MTron t, int x, int y, int d, int depth) {
        int n = 0;
        for (int k = 1; k <= depth; k++) {
            int nx = x + (d == 1 ? k : d == 3 ? -k : 0), ny = y + (d == 2 ? k : d == 0 ? -k : 0);
            if (nx < 0 || ny < 0 || nx >= MTron.GW || ny >= MTron.GH || t.grid[ny * MTron.GW + nx] != 0) break;
            n++;
        }
        return n;
    }

    private static void tron(MTron t, int i, int lvl, RandomSource r) {
        int depth = lvl == 0 ? 3 : lvl == 1 ? 8 : 20;
        int cur = t.dir[i], best = cur, bestScore = free(t, t.x[i], t.y[i], cur, depth) * 10 + 3;
        for (int d = 0; d < 4; d++) {
            if (d == (cur + 2) % 4) continue;
            int s = free(t, t.x[i], t.y[i], d, depth) * 10 + (lvl == 0 ? r.nextInt(30) : 0);
            if (s > bestScore) { bestScore = s; best = d; }
        }
        t.input[i] = best == 0 ? MultiGame.UP : best == 1 ? MultiGame.RIGHT : best == 2 ? MultiGame.DOWN : MultiGame.LEFT;
    }

    // ------------------------------------------------------------------ course : vise le prochain point du circuit
    private static void racing(MRacing c, int i, int lvl, RandomSource r) {
        float[] cp = MRacing.TRACK[c.next[i]], cp2 = MRacing.TRACK[(c.next[i] + 1) % MRacing.TRACK.length];
        float tx = lvl == 2 ? cp[0] * 0.7f + cp2[0] * 0.3f : cp[0], ty = lvl == 2 ? cp[1] * 0.7f + cp2[1] * 0.3f : cp[1];
        float want = (float) Math.atan2(ty - c.y[i], tx - c.x[i]);
        float diff = want - c.a[i];
        while (diff > Math.PI) diff -= (float) (Math.PI * 2);
        while (diff < -Math.PI) diff += (float) (Math.PI * 2);
        int m = 0;
        if (diff > 0.08f) m |= MultiGame.RIGHT;
        else if (diff < -0.08f) m |= MultiGame.LEFT;
        float maxSpeed = lvl == 0 ? 1.2f : lvl == 1 ? 1.7f : 2.2f;
        if (Math.abs(diff) > 0.9f && c.v[i] > 1.0f) m |= MultiGame.DOWN;
        else if (c.v[i] < maxSpeed) m |= MultiGame.UP;
        if (lvl == 0 && r.nextInt(12) == 0) m = 0;
        c.input[i] = m;
    }

    // ------------------------------------------------------------------ bombes : fuit les flammes, pose des bombes pres des caisses / joueurs
    private static boolean danger(MBomber b, int x, int y) {
        for (int[] f : b.flames) if (f[0] == x && f[1] == y) return true;
        for (int[] bo : b.bombs) {
            if (bo[0] == x && bo[1] == y) return true;
            if ((bo[0] == x && Math.abs(bo[1] - y) <= bo[3]) || (bo[1] == y && Math.abs(bo[0] - x) <= bo[3])) return true;
        }
        return false;
    }

    private static boolean walk(MBomber b, int x, int y) {
        if (x < 0 || y < 0 || x >= MBomber.GW || y >= MBomber.GH) return false;
        byte g = b.grid[y * MBomber.GW + x];
        if (g == MBomber.WALL || g == MBomber.CRATE) return false;
        for (int[] bo : b.bombs) if (bo[0] == x && bo[1] == y) return false;
        return true;
    }

    private static void bomber(MBomber b, int i, int lvl, RandomSource r) {
        int x = b.cx[i], y = b.cy[i];
        int[][] dirs = {{0, -1, MultiGame.UP}, {0, 1, MultiGame.DOWN}, {-1, 0, MultiGame.LEFT}, {1, 0, MultiGame.RIGHT}};
        int m = 0;
        if (danger(b, x, y)) {
            // fuir vers une case sure (ou au moins libre)
            List<int[]> ok = new ArrayList<>();
            for (int[] d : dirs) if (walk(b, x + d[0], y + d[1])) ok.add(d);
            int[] pick = null;
            for (int[] d : ok) if (!danger(b, x + d[0], y + d[1])) { pick = d; break; }
            if (pick == null && !ok.isEmpty()) pick = ok.get(r.nextInt(ok.size()));
            if (pick != null) m = pick[2];
        } else {
            boolean target = false;
            for (int[] d : dirs) {
                int nx = x + d[0], ny = y + d[1];
                if (nx >= 0 && ny >= 0 && nx < MBomber.GW && ny < MBomber.GH && b.grid[ny * MBomber.GW + nx] == MBomber.CRATE) target = true;
                for (int o = 0; o < b.alive.length; o++) if (o != i && b.alive[o] && Math.abs(b.cx[o] - x) + Math.abs(b.cy[o] - y) <= (lvl == 2 ? 2 : 1)) target = true;
            }
            // il faut une sortie avant de poser une bombe
            boolean exit = false;
            for (int[] d : dirs) if (walk(b, x + d[0], y + d[1])) exit = true;
            if (target && exit && r.nextInt(lvl == 0 ? 6 : 2) == 0) m = MultiGame.ACT;
            else {
                List<int[]> ok = new ArrayList<>();
                for (int[] d : dirs) if (walk(b, x + d[0], y + d[1]) && !danger(b, x + d[0], y + d[1])) ok.add(d);
                if (!ok.isEmpty() && r.nextInt(3) > 0) m = ok.get(r.nextInt(ok.size()))[2];
            }
        }
        b.input[i] = m;
    }

    // ------------------------------------------------------------------ morpion
    private static int ttt(MTicTacToe t, int i, int lvl, RandomSource r) {
        int me = i + 1, him = 2 - i;
        List<Integer> free = new ArrayList<>();
        for (int k = 0; k < 9; k++) if (t.b[k] == 0) free.add(k);
        if (free.isEmpty()) return -1;
        if (lvl == 2) return minimax(t.b, me, me, him)[1];
        if (lvl == 1 || r.nextBoolean()) {
            for (int k : free) { t.b[k] = me; boolean w = won(t.b, me); t.b[k] = 0; if (w) return k; }
            for (int k : free) { t.b[k] = him; boolean w = won(t.b, him); t.b[k] = 0; if (w) return k; }
            if (t.b[4] == 0) return 4;
        }
        return free.get(r.nextInt(free.size()));
    }

    private static boolean won(int[] b, int v) {
        for (int[] l : MTicTacToe.LINES) if (b[l[0]] == v && b[l[1]] == v && b[l[2]] == v) return true;
        return false;
    }

    /** {score, case} */
    private static int[] minimax(int[] b, int turn, int me, int him) {
        if (won(b, me)) return new int[]{10, -1};
        if (won(b, him)) return new int[]{-10, -1};
        int best = turn == me ? -100 : 100, move = -1;
        boolean any = false;
        for (int k = 0; k < 9; k++) {
            if (b[k] != 0) continue;
            any = true;
            b[k] = turn;
            int s = minimax(b, turn == me ? him : me, me, him)[0];
            b[k] = 0;
            if (turn == me ? s > best : s < best) { best = s; move = k; }
        }
        if (!any) return new int[]{0, -1};
        return new int[]{best, move};
    }

    // ------------------------------------------------------------------ puissance 4
    private static int drop(int[] b, int col) {
        for (int y = MConnect4.R - 1; y >= 0; y--) if (b[y * MConnect4.C + col] == 0) return y;
        return -1;
    }

    private static boolean line4(int[] b, int x, int y, int v) {
        int[][] dirs = {{1, 0}, {0, 1}, {1, 1}, {1, -1}};
        for (int[] d : dirs) {
            int c = 1;
            for (int s = -1; s <= 1; s += 2)
                for (int k = 1; k < 4; k++) {
                    int xx = x + d[0] * k * s, yy = y + d[1] * k * s;
                    if (xx < 0 || yy < 0 || xx >= MConnect4.C || yy >= MConnect4.R || b[yy * MConnect4.C + xx] != v) break;
                    c++;
                }
            if (c >= 4) return true;
        }
        return false;
    }

    private static int c4(MConnect4 c, int i, int lvl, RandomSource r) {
        int me = i + 1, him = 2 - i;
        List<Integer> cols = new ArrayList<>();
        for (int x = 0; x < MConnect4.C; x++) if (drop(c.b, x) >= 0) cols.add(x);
        if (cols.isEmpty()) return 0;
        if (lvl >= 1) {
            for (int x : cols) { int y = drop(c.b, x); c.b[y * MConnect4.C + x] = me; boolean w = line4(c.b, x, y, me); c.b[y * MConnect4.C + x] = 0; if (w) return x; }
            for (int x : cols) { int y = drop(c.b, x); c.b[y * MConnect4.C + x] = him; boolean w = line4(c.b, x, y, him); c.b[y * MConnect4.C + x] = 0; if (w) return x; }
        }
        if (lvl == 2) {
            // evite de donner la victoire au-dessus de sa piece, prefere le centre
            List<Integer> safe = new ArrayList<>();
            for (int x : cols) {
                int y = drop(c.b, x);
                c.b[y * MConnect4.C + x] = me;
                boolean bad = y > 0 && (c.b[(y - 1) * MConnect4.C + x] = him) == him && line4(c.b, x, y - 1, him);
                if (y > 0) c.b[(y - 1) * MConnect4.C + x] = 0;
                c.b[y * MConnect4.C + x] = 0;
                if (!bad) safe.add(x);
            }
            if (!safe.isEmpty()) cols = safe;
            cols.sort((a, b) -> Integer.compare(Math.abs(a - 3), Math.abs(b - 3)));
            return cols.get(r.nextInt(Math.min(2, cols.size())));
        }
        return cols.get(r.nextInt(cols.size()));
    }

    // ------------------------------------------------------------------ bataille navale : chasse autour des touches
    private static int ship(MBattleship s, int i, int lvl, RandomSource r) {
        int[] shots = s.shots[1 - i];
        int S = MBattleship.S;
        if (lvl >= 1) {
            for (int k = 0; k < S * S; k++) {
                if (shots[k] != 2) continue;
                int x = k % S, y = k / S;
                int[][] n = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                for (int[] d : n) {
                    int nx = x + d[0], ny = y + d[1];
                    if (nx >= 0 && ny >= 0 && nx < S && ny < S && shots[ny * S + nx] == 0 && (lvl == 2 || r.nextBoolean())) return ny * S + nx;
                }
            }
        }
        List<Integer> free = new ArrayList<>();
        for (int k = 0; k < S * S; k++) if (shots[k] == 0 && (lvl < 2 || (k % S + k / S) % 2 == 0)) free.add(k);
        if (free.isEmpty()) for (int k = 0; k < S * S; k++) if (shots[k] == 0) free.add(k);
        return free.isEmpty() ? 0 : free.get(r.nextInt(free.size()));
    }
}
