package rebirth.tech.client.games;

import java.util.*;

/** Les 8 jeux solo du PC. Toile 160 x 100. */
public final class SoloGames {
    private SoloGames() {}

    static final int BG = 0xFF070A12, GRID = 0xFF0D1220, TXT = 0xFFE8ECF6, DIM = 0xFF8A93AB;

    static void hud(Painter p, String left, String right) {
        p.text(left, 3, 2, TXT, 1f);
        p.text(right, 157 - p.width(right, 1f), 2, DIM, 1f);
    }

    // ================================================================== SNAKE
    public static class Snake extends SoloGame {
        static final int CW = 32, CH = 19, S = 5;
        final ArrayDeque<int[]> body = new ArrayDeque<>();
        int dir = 1, next = 1, ax, ay, wait, grow;

        public Snake() {
            super("snake");
            for (int i = 0; i < 4; i++) body.addFirst(new int[]{8 + i, 9});
            apple();
        }

        void apple() {
            while (true) {
                ax = r.nextInt(CW); ay = r.nextInt(CH);
                boolean ok = true;
                for (int[] b : body) if (b[0] == ax && b[1] == ay) ok = false;
                if (ok) return;
            }
        }

        @Override public void press(int b) {
            int d = b == UP ? 0 : b == RIGHT ? 1 : b == DOWN ? 2 : b == LEFT ? 3 : -1;
            if (d >= 0 && d != (dir + 2) % 4) next = d;
        }

        @Override protected void tick() {
            if (++wait < Math.max(2, 5 - score / 6)) return;
            wait = 0;
            dir = next;
            int[] h = body.peekFirst();
            int nx = h[0] + (dir == 1 ? 1 : dir == 3 ? -1 : 0), ny = h[1] + (dir == 2 ? 1 : dir == 0 ? -1 : 0);
            if (nx < 0 || ny < 0 || nx >= CW || ny >= CH) { over = true; GameSounds.play("over"); return; }
            for (int[] b : body) if (b[0] == nx && b[1] == ny) { over = true; GameSounds.play("over"); return; }
            body.addFirst(new int[]{nx, ny});
            if (nx == ax && ny == ay) { score++; grow += 2; apple(); GameSounds.play("point", 1f + Math.min(1f, score / 30f)); }
            if (grow > 0) grow--; else body.pollLast();
        }

        @Override public void render(Painter p, float pt) {
            p.rect(0, 0, 160, 100, BG);
            for (int y = 0; y < CH; y++) for (int x = 0; x < CW; x++) if ((x + y) % 2 == 0) p.rect(x * S, 5 + y * S, S, S, 0xFF0A1410);
            p.disc(ax * S + 2.5f, 5 + ay * S + 2.5f, 2.2f, 0xFFFF4D5E);
            p.rect(ax * S + 2, 5 + ay * S - 0.5f, 1, 1.5f, 0xFF84F06A);
            int i = 0;
            for (int[] b : body) {
                int c = i == 0 ? 0xFFB6FF9E : (i % 2 == 0 ? 0xFF84F06A : 0xFF6FD957);
                p.rect(b[0] * S + 0.4f, 5 + b[1] * S + 0.4f, S - 0.8f, S - 0.8f, c);
                i++;
            }
            int[] h = body.peekFirst();
            p.rect(h[0] * S + 1, 5 + h[1] * S + 1, 1, 1, 0xFF0A1410);
            p.rect(h[0] * S + 3, 5 + h[1] * S + 1, 1, 1, 0xFF0A1410);
            p.rect(0, 0, 160, 5, 0xFF0B0F1A);
            hud(p, "Pommes : " + score, "Snake");
        }
    }

    // ================================================================== CHUTE DE BLOCS
    public static class Blocks extends SoloGame {
        static final int BW = 10, BH = 20, S = 5, X0 = 55;
        static final int[][][] SHAPES = {
                {{0, 1}, {1, 1}, {2, 1}, {3, 1}}, {{0, 0}, {1, 0}, {0, 1}, {1, 1}}, {{1, 0}, {0, 1}, {1, 1}, {2, 1}},
                {{0, 0}, {0, 1}, {1, 1}, {2, 1}}, {{2, 0}, {0, 1}, {1, 1}, {2, 1}}, {{1, 0}, {2, 0}, {0, 1}, {1, 1}}, {{0, 0}, {1, 0}, {1, 1}, {2, 1}}};
        static final int[] COLORS = {0xFF22D3EE, 0xFFFACC15, 0xFFA78BFA, 0xFF3B82F6, 0xFFFB923C, 0xFF84F06A, 0xFFFF4D5E};
        final int[] board = new int[BW * BH];
        int[][] cur;
        int kind, nextKind, px, py, fall, lines, level = 1, das;

        public Blocks() { super("blocks"); nextKind = r.nextInt(7); spawn(); }

        void spawn() {
            kind = nextKind; nextKind = r.nextInt(7);
            cur = new int[4][];
            for (int i = 0; i < 4; i++) cur[i] = SHAPES[kind][i].clone();
            px = 3; py = 0;
            if (!fits(cur, px, py)) { over = true; GameSounds.play("over"); }
        }

        boolean fits(int[][] c, int x, int y) {
            for (int[] b : c) {
                int bx = x + b[0], by = y + b[1];
                if (bx < 0 || bx >= BW || by >= BH) return false;
                if (by >= 0 && board[by * BW + bx] != 0) return false;
            }
            return true;
        }

        void rotate() {
            if (kind == 1) return;
            int[][] n = new int[4][];
            int size = kind == 0 ? 4 : 3;
            for (int i = 0; i < 4; i++) n[i] = new int[]{size - 1 - cur[i][1], cur[i][0]};
            for (int kick : new int[]{0, -1, 1, -2, 2}) if (fits(n, px + kick, py)) { cur = n; px += kick; GameSounds.play("blip", 1.6f); return; }
        }

        void lock() {
            for (int[] b : cur) if (py + b[1] >= 0) board[(py + b[1]) * BW + px + b[0]] = kind + 1;
            int cleared = 0;
            for (int y = BH - 1; y >= 0; y--) {
                boolean full = true;
                for (int x = 0; x < BW; x++) if (board[y * BW + x] == 0) { full = false; break; }
                if (full) {
                    cleared++;
                    System.arraycopy(board, 0, board, BW, y * BW);
                    Arrays.fill(board, 0, BW, 0);
                    y++;
                }
            }
            if (cleared > 0) {
                score += new int[]{0, 40, 100, 300, 1200}[cleared] * level;
                lines += cleared;
                level = 1 + lines / 10;
                GameSounds.play("line", 1f + cleared * 0.15f);
            } else GameSounds.play("blip", 0.8f);
            spawn();
        }

        @Override public void press(int b) {
            if (b == LEFT && fits(cur, px - 1, py)) px--;
            if (b == RIGHT && fits(cur, px + 1, py)) px++;
            if (b == UP) rotate();
            if (b == ACT) { while (fits(cur, px, py + 1)) { py++; score += 2; } lock(); }
            if (b == LEFT || b == RIGHT) das = 0;
        }

        @Override protected void tick() {
            if ((held & (LEFT | RIGHT)) != 0 && ++das > 6 && das % 2 == 0) {
                int dx = (held & LEFT) != 0 ? -1 : 1;
                if (fits(cur, px + dx, py)) px += dx;
            }
            int speed = (held & DOWN) != 0 ? 1 : Math.max(2, 18 - level * 2);
            if (++fall >= speed) {
                fall = 0;
                if (fits(cur, px, py + 1)) { py++; if ((held & DOWN) != 0) score++; }
                else lock();
            }
        }

        @Override public void render(Painter p, float pt) {
            p.rect(0, 0, 160, 100, BG);
            p.rect(X0 - 2, 0, BW * S + 4, 100, 0xFF1A2236);
            p.rect(X0, 0, BW * S, 100, 0xFF0A0E18);
            for (int y = 0; y < BH; y++) for (int x = 0; x < BW; x++) {
                int v = board[y * BW + x];
                if (v != 0) cell(p, X0 + x * S, y * S, COLORS[v - 1]);
            }
            if (!over) {
                int gy = py;
                while (fits(cur, px, gy + 1)) gy++;
                for (int[] b : cur) p.frame(X0 + (px + b[0]) * S + 0.5f, (gy + b[1]) * S + 0.5f, S - 1, S - 1, 0.5f, 0x55FFFFFF);
                for (int[] b : cur) if (py + b[1] >= 0) cell(p, X0 + (px + b[0]) * S, (py + b[1]) * S, COLORS[kind]);
            }
            p.text("SUIVANT", 112, 6, DIM, 1f);
            p.rect(112, 13, 26, 16, 0xFF0A0E18);
            for (int[] b : SHAPES[nextKind]) cell(p, 115 + b[0] * S, 16 + b[1] * S, COLORS[nextKind]);
            p.text("SCORE", 6, 6, DIM, 1f); p.text(String.valueOf(score), 6, 13, TXT, 1.4f);
            p.text("LIGNES", 6, 30, DIM, 1f); p.text(String.valueOf(lines), 6, 37, TXT, 1.4f);
            p.text("NIVEAU", 6, 54, DIM, 1f); p.text(String.valueOf(level), 6, 61, TXT, 1.4f);
            p.text("↑ tourner", 112, 40, DIM, 0.8f);
            p.text("↓ accélérer", 112, 46, DIM, 0.8f);
            p.text("Espace : poser", 112, 52, DIM, 0.8f);
        }

        static void cell(Painter p, float x, float y, int c) {
            p.rect(x, y, S, S, c);
            p.rect(x, y, S, 1, 0x55FFFFFF);
            p.rect(x, y + S - 1, S, 1, 0x44000000);
        }
    }

    // ================================================================== 2048
    public static class G2048 extends SoloGame {
        final int[] g = new int[16];
        final float[] pop = new float[16];

        public G2048() { super("g2048"); add(); add(); }

        void add() {
            List<Integer> free = new ArrayList<>();
            for (int i = 0; i < 16; i++) if (g[i] == 0) free.add(i);
            if (free.isEmpty()) return;
            int k = free.get(r.nextInt(free.size()));
            g[k] = r.nextInt(10) == 0 ? 4 : 2;
            pop[k] = 1;
        }

        boolean move(int dir) {
            boolean moved = false;
            for (int line = 0; line < 4; line++) {
                int[] idx = new int[4];
                for (int i = 0; i < 4; i++) idx[i] = switch (dir) {
                    case 0 -> i * 4 + line;          // haut
                    case 2 -> (3 - i) * 4 + line;    // bas
                    case 3 -> line * 4 + i;          // gauche
                    default -> line * 4 + 3 - i;     // droite
                };
                int[] vals = new int[4];
                int n = 0;
                for (int i : idx) if (g[i] != 0) vals[n++] = g[i];
                int[] out = new int[4];
                int o = 0;
                for (int i = 0; i < n; i++) {
                    if (i + 1 < n && vals[i] == vals[i + 1]) { out[o++] = vals[i] * 2; score += vals[i] * 2; i++; }
                    else out[o++] = vals[i];
                }
                for (int i = 0; i < 4; i++) { if (g[idx[i]] != out[i]) { moved = true; if (out[i] != 0 && out[i] != g[idx[i]]) pop[idx[i]] = 0.6f; } g[idx[i]] = out[i]; }
            }
            return moved;
        }

        boolean canMove() {
            for (int i = 0; i < 16; i++) {
                if (g[i] == 0) return true;
                if (i % 4 < 3 && g[i] == g[i + 1]) return true;
                if (i < 12 && g[i] == g[i + 4]) return true;
            }
            return false;
        }

        @Override public void press(int b) {
            int d = b == UP ? 0 : b == RIGHT ? 1 : b == DOWN ? 2 : b == LEFT ? 3 : -1;
            if (d < 0) return;
            if (move(d)) { add(); GameSounds.play("blip", 1.3f); if (!canMove()) { over = true; GameSounds.play("over"); } }
        }

        @Override protected void tick() { for (int i = 0; i < 16; i++) pop[i] = Math.max(0, pop[i] - 0.15f); }

        static int color(int v) {
            return switch (v) {
                case 2 -> 0xFF1E293B; case 4 -> 0xFF253552; case 8 -> 0xFF0E7490; case 16 -> 0xFF0891B2; case 32 -> 0xFF7C3AED;
                case 64 -> 0xFFA21CAF; case 128 -> 0xFFDB2777; case 256 -> 0xFFE11D48; case 512 -> 0xFFEA580C; case 1024 -> 0xFFD97706;
                default -> v >= 2048 ? 0xFFFACC15 : 0xFF111827;
            };
        }

        @Override public void render(Painter p, float pt) {
            p.rect(0, 0, 160, 100, BG);
            float s = 22, gap = 2, x0 = 31, y0 = 1;
            p.rect(x0 - 1, y0 - 1, 4 * s + 5 * gap + 2, 4 * s + 5 * gap + 2, 0xFF1A2236);
            for (int i = 0; i < 16; i++) {
                float x = x0 + gap + (i % 4) * (s + gap), y = y0 + gap + (i / 4) * (s + gap);
                float k = 1 - pop[i] * 0.3f, d = s * (1 - k) / 2;
                p.rect(x, y, s, s, 0xFF0A0E18);
                if (g[i] == 0) continue;
                p.rect(x + d, y + d, s - 2 * d, s - 2 * d, color(g[i]));
                String v = String.valueOf(g[i]);
                float sc = v.length() <= 2 ? 2f : v.length() == 3 ? 1.5f : 1.15f;
                p.center(v, x + s / 2, y + s / 2 - 2.2f * sc, g[i] >= 2048 ? 0xFF111111 : TXT, sc);
            }
            p.text("SCORE", 130, 6, DIM, 1f);
            p.text(String.valueOf(score), 130, 13, TXT, 1.2f);
        }
    }

    // ================================================================== DEMINEUR
    public static class Mines extends SoloGame {
        static final int CW = 16, CH = 10, S = 9, X0 = 8, Y0 = 9, MINES = 22;
        final boolean[] mine = new boolean[CW * CH], open = new boolean[CW * CH], flag = new boolean[CW * CH];
        boolean placed;
        int startT;

        public Mines() { super("mines"); }

        @Override public String help() { return "Clic gauche : ouvrir  •  Clic droit : drapeau"; }

        int around(int x, int y) {
            int n = 0;
            for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                int xx = x + dx, yy = y + dy;
                if (xx >= 0 && yy >= 0 && xx < CW && yy < CH && mine[yy * CW + xx]) n++;
            }
            return n;
        }

        void place(int sx, int sy) {
            int n = 0;
            while (n < MINES) {
                int x = r.nextInt(CW), y = r.nextInt(CH);
                if (Math.abs(x - sx) <= 1 && Math.abs(y - sy) <= 1 || mine[y * CW + x]) continue;
                mine[y * CW + x] = true; n++;
            }
            placed = true;
            startT = t;
        }

        void reveal(int x, int y) {
            ArrayDeque<int[]> q = new ArrayDeque<>();
            q.add(new int[]{x, y});
            while (!q.isEmpty()) {
                int[] c = q.poll();
                int k = c[1] * CW + c[0];
                if (open[k] || flag[k]) continue;
                open[k] = true;
                if (around(c[0], c[1]) == 0)
                    for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                        int xx = c[0] + dx, yy = c[1] + dy;
                        if (xx >= 0 && yy >= 0 && xx < CW && yy < CH && !open[yy * CW + xx]) q.add(new int[]{xx, yy});
                    }
            }
        }

        @Override public void click(float fx, float fy, int button) {
            if (over) return;
            int x = (int) ((fx - X0) / S), y = (int) ((fy - Y0) / S);
            if (fx < X0 || fy < Y0 || x >= CW || y >= CH) return;
            int k = y * CW + x;
            if (button == 1) { if (!open[k]) { flag[k] = !flag[k]; GameSounds.play("blip", 1.8f); } return; }
            if (flag[k]) return;
            if (!placed) place(x, y);
            if (mine[k]) { open[k] = true; over = true; GameSounds.play("boom"); return; }
            reveal(x, y);
            GameSounds.play("blip", 1.2f);
            int closed = 0;
            for (int i = 0; i < CW * CH; i++) if (!open[i]) closed++;
            if (closed == MINES) { over = true; won = true; score = Math.max(10, 2000 - (t - startT) / 2); GameSounds.play("win"); }
        }

        @Override protected void tick() {}

        @Override public void render(Painter p, float pt) {
            p.rect(0, 0, 160, 100, BG);
            int flags = 0;
            for (boolean f : flag) if (f) flags++;
            hud(p, "Mines : " + (MINES - flags), "Temps : " + (placed ? (over ? 0 : (t - startT) / 20) : 0) + " s");
            int[] nc = {0, 0xFF60A5FA, 0xFF84F06A, 0xFFFF4D5E, 0xFFA78BFA, 0xFFFB923C, 0xFF22D3EE, 0xFFE8ECF6, 0xFF9CA3AF};
            for (int y = 0; y < CH; y++) for (int x = 0; x < CW; x++) {
                int k = y * CW + x;
                float px = X0 + x * S, py = Y0 + y * S;
                if (open[k]) {
                    p.rect(px, py, S - 0.6f, S - 0.6f, mine[k] ? 0xFF7F1D1D : 0xFF111827);
                    if (mine[k]) p.disc(px + 4.2f, py + 4.2f, 2.4f, 0xFF0B0B0B);
                    else { int n = around(x, y); if (n > 0) p.center(String.valueOf(n), px + 4.2f, py + 1.3f, nc[n], 1.4f); }
                } else {
                    p.rect(px, py, S - 0.6f, S - 0.6f, 0xFF2A3550);
                    p.rect(px, py, S - 0.6f, 1, 0xFF3B4A6E);
                    if (flag[k]) { p.rect(px + 3.5f, py + 2, 0.8f, 5, 0xFFE8ECF6); p.rect(px + 4.3f, py + 2, 2.6f, 2, 0xFFFF4D5E); }
                    if (over && !won && mine[k]) p.disc(px + 4.2f, py + 4.2f, 2f, 0xFF0B0B0B);
                }
            }
        }
    }

    // ================================================================== CASSE-BRIQUES
    public static class Breakout extends SoloGame {
        static final int COLS = 10, ROWS = 5;
        final boolean[] bricks = new boolean[COLS * ROWS];
        float px = 68, bx, by, vx, vy;
        boolean stuck = true;
        int lives = 3, level = 1;
        static final int[] RC = {0xFFFF4D5E, 0xFFFB923C, 0xFFFACC15, 0xFF84F06A, 0xFF22D3EE};

        public Breakout() { super("breakout"); Arrays.fill(bricks, true); }

        @Override public String help() { return "← → bouger  •  Espace : lancer"; }

        @Override public void press(int b) {
            if (b == ACT && stuck) { stuck = false; vx = (r.nextBoolean() ? 1 : -1) * 1.2f; vy = -(1.6f + level * 0.15f); GameSounds.play("blip"); }
        }

        @Override protected void tick() {
            if ((held & LEFT) != 0) px -= 3.2f;
            if ((held & RIGHT) != 0) px += 3.2f;
            px = Math.max(0, Math.min(160 - 24, px));
            if (stuck) { bx = px + 12; by = 88; return; }
            for (int s = 0; s < 2; s++) {
                bx += vx / 2; by += vy / 2;
                if (bx < 2) { bx = 2; vx = -vx; }
                if (bx > 158) { bx = 158; vx = -vx; }
                if (by < 8) { by = 8; vy = -vy; }
                if (vy > 0 && by + 2 >= 91 && by + 2 <= 94 && bx >= px - 2 && bx <= px + 26) {
                    vy = -Math.abs(vy);
                    vx = ((bx - (px + 12)) / 12f) * 2.2f;
                    GameSounds.play("blip", 1.4f);
                }
                int cx = (int) ((bx - 5) / 15), cy = (int) ((by - 12) / 6);
                if (bx >= 5 && by >= 12 && cx < COLS && cy < ROWS && bricks[cy * COLS + cx]) {
                    bricks[cy * COLS + cx] = false;
                    vy = -vy;
                    score += (ROWS - cy) * 10;
                    GameSounds.play("point", 1f + (ROWS - cy) * 0.1f);
                    boolean any = false;
                    for (boolean b : bricks) if (b) { any = true; break; }
                    if (!any) { level++; Arrays.fill(bricks, true); stuck = true; GameSounds.play("win"); }
                }
                if (by > 102) {
                    lives--;
                    stuck = true;
                    GameSounds.play("over", 1.3f);
                    if (lives <= 0) { over = true; GameSounds.play("over"); }
                    break;
                }
            }
        }

        @Override public void render(Painter p, float pt) {
            p.rect(0, 0, 160, 100, BG);
            hud(p, "Score : " + score, "Vies : " + "♥".repeat(Math.max(0, lives)) + "   Niv. " + level);
            for (int y = 0; y < ROWS; y++) for (int x = 0; x < COLS; x++) if (bricks[y * COLS + x]) {
                float bxp = 5 + x * 15, byp = 12 + y * 6;
                p.rect(bxp, byp, 14, 5, RC[y]);
                p.rect(bxp, byp, 14, 1, 0x55FFFFFF);
            }
            p.rect(px, 91, 24, 3, 0xFFE8ECF6);
            p.rect(px, 91, 24, 1, 0xFF22D3EE);
            p.disc(bx, by, 1.8f, 0xFFFFFFFF);
            if (stuck) p.center("Espace pour lancer", 80, 60, DIM, 1f);
        }
    }

    // ================================================================== FLAPPY BLOC
    public static class Flappy extends SoloGame {
        float y = 50, vy;
        final List<float[]> pipes = new ArrayList<>(); // x, trou y, deja compte (0/1)
        boolean started;

        public Flappy() { super("flappy"); }

        @Override public String help() { return "Espace / ↑ : battre des ailes"; }

        @Override public void press(int b) {
            if (b == ACT || b == UP) { started = true; vy = -3.3f; GameSounds.play("jump", 1.3f); }
        }

        @Override protected void tick() {
            if (!started) { y = 50 + (float) Math.sin(t / 6.0) * 2; return; }
            vy += 0.32f; y += vy;
            if (pipes.isEmpty() || pipes.get(pipes.size() - 1)[0] < 110) pipes.add(new float[]{165, 22 + r.nextInt(50), 0});
            for (float[] pp : pipes) {
                pp[0] -= 1.5f;
                if (pp[2] == 0 && pp[0] + 12 < 40) { pp[2] = 1; score++; GameSounds.play("point", 1.2f); }
                if (40 + 4 > pp[0] && 40 - 4 < pp[0] + 12 && (y - 3.5f < pp[1] || y + 3.5f > pp[1] + 32)) die();
            }
            pipes.removeIf(pp -> pp[0] < -20);
            if (y > 96 || y < 0) die();
        }

        void die() { if (!over) { over = true; GameSounds.play("over"); } }

        @Override public void render(Painter p, float pt) {
            p.rect(0, 0, 160, 100, 0xFF0B1D3A);
            p.rect(0, 70, 160, 30, 0xFF0E2747);
            for (int i = 0; i < 6; i++) p.disc((i * 37 - t * 0.3f) % 200 + 10, 80 + (i % 2) * 4, 14, 0xFF12305A);
            for (float[] pp : pipes) {
                p.rect(pp[0], 0, 12, pp[1], 0xFF16A34A); p.rect(pp[0] - 1, pp[1] - 4, 14, 4, 0xFF22C55E);
                p.rect(pp[0], pp[1] + 32, 12, 100, 0xFF16A34A); p.rect(pp[0] - 1, pp[1] + 32, 14, 4, 0xFF22C55E);
                p.rect(pp[0] + 2, 0, 2, pp[1] - 4, 0x3384F06A); p.rect(pp[0] + 2, pp[1] + 36, 2, 100, 0x3384F06A);
            }
            p.rect(0, 96, 160, 4, 0xFF854D0E);
            p.rect(36, y - 3.5f, 8, 7, 0xFFFACC15);
            p.rect(41, y - 2.5f, 2, 2, 0xFF111111);
            p.rect(44, y - 0.5f, 2.5f, 1.5f, 0xFFFB923C);
            p.rect(36, y + (vy < 0 ? -1 : 0.5f), 3, 2, 0xFFFDE68A);
            p.center(String.valueOf(score), 80, 6, TXT, 2.4f);
            if (!started) p.center("Espace pour s'envoler", 80, 70, TXT, 1f);
        }
    }

    // ================================================================== SPACE RAID
    public static class Shooter extends SoloGame {
        float x = 76;
        int lives = 3, wave = 0, cool, hurt;
        final List<float[]> shots = new ArrayList<>(), enemyShots = new ArrayList<>(), enemies = new ArrayList<>(), stars = new ArrayList<>(), boom = new ArrayList<>();
        float dirX = 0.4f;

        public Shooter() {
            super("shooter");
            for (int i = 0; i < 40; i++) stars.add(new float[]{r.nextFloat() * 160, r.nextFloat() * 100, 0.3f + r.nextFloat()});
            next();
        }

        @Override public String help() { return "← → bouger  •  Espace : tirer"; }

        void next() {
            wave++;
            for (int y = 0; y < 3 + Math.min(2, wave / 3); y++) for (int i = 0; i < 8; i++) enemies.add(new float[]{18 + i * 16, 10 + y * 9, y % 3});
            dirX = 0.35f + wave * 0.08f;
        }

        @Override protected void tick() {
            for (float[] s : stars) { s[1] += s[2]; if (s[1] > 100) { s[1] = 0; s[0] = r.nextFloat() * 160; } }
            if ((held & LEFT) != 0) x -= 2.4f;
            if ((held & RIGHT) != 0) x += 2.4f;
            x = Math.max(4, Math.min(152, x));
            if (cool > 0) cool--;
            if ((held & ACT) != 0 && cool == 0) { shots.add(new float[]{x + 4, 86}); cool = 7; GameSounds.play("shoot", 1.3f); }
            if (hurt > 0) hurt--;
            for (float[] s : shots) s[1] -= 3.5f;
            shots.removeIf(s -> s[1] < -4);
            boolean edge = false;
            for (float[] e : enemies) { e[0] += dirX; if (e[0] < 2 || e[0] > 150) edge = true; }
            if (edge) { dirX = -dirX; for (float[] e : enemies) e[1] += 3; }
            for (float[] e : enemies) {
                if (r.nextInt(Math.max(60, 500 - wave * 30)) == 0) enemyShots.add(new float[]{e[0] + 4, e[1] + 6});
                if (e[1] > 82) { lives = 0; }
            }
            for (float[] s : enemyShots) s[1] += 1.6f + wave * 0.1f;
            enemyShots.removeIf(s -> {
                if (s[1] > 86 && s[1] < 94 && s[0] > x && s[0] < x + 8 && hurt == 0) { lives--; hurt = 40; GameSounds.play("boom", 0.7f); return true; }
                return s[1] > 104;
            });
            for (Iterator<float[]> it = enemies.iterator(); it.hasNext(); ) {
                float[] e = it.next();
                for (Iterator<float[]> is = shots.iterator(); is.hasNext(); ) {
                    float[] s = is.next();
                    if (s[0] > e[0] - 1 && s[0] < e[0] + 9 && s[1] > e[1] && s[1] < e[1] + 7) {
                        is.remove(); it.remove();
                        score += 10 * (3 - (int) e[2]) + wave;
                        boom.add(new float[]{e[0] + 4, e[1] + 3, 0});
                        GameSounds.play("boom", 1.4f);
                        break;
                    }
                }
            }
            for (float[] b : boom) b[2]++;
            boom.removeIf(b -> b[2] > 10);
            if (enemies.isEmpty()) { score += 50 * wave; next(); GameSounds.play("win"); }
            if (lives <= 0) { over = true; GameSounds.play("over"); }
        }

        @Override public void render(Painter p, float pt) {
            p.rect(0, 0, 160, 100, 0xFF05060D);
            for (float[] s : stars) p.rect(s[0], s[1], 0.8f, 0.8f, s[2] > 0.9f ? 0xFFFFFFFF : 0x88A5B4FC);
            int[] ec = {0xFFFF2E88, 0xFFA78BFA, 0xFF22D3EE};
            for (float[] e : enemies) {
                int c = ec[(int) e[2]];
                p.rect(e[0], e[1] + 2, 9, 3, c); p.rect(e[0] + 2, e[1], 5, 6, c);
                p.rect(e[0] + (t / 8 % 2 == 0 ? 0 : 7), e[1] + 5, 2, 2, c);
                p.rect(e[0] + 3, e[1] + 2, 1, 1, 0xFF05060D); p.rect(e[0] + 5, e[1] + 2, 1, 1, 0xFF05060D);
            }
            for (float[] s : shots) p.rect(s[0] - 0.5f, s[1], 1, 4, 0xFF84F06A);
            for (float[] s : enemyShots) p.rect(s[0] - 0.5f, s[1], 1.2f, 3, 0xFFFF4D5E);
            for (float[] b : boom) { float k = b[2]; p.disc(b[0], b[1], 1 + k * 0.6f, (int) (255 * (1 - k / 10)) << 24 | 0xFFB020); }
            if (hurt == 0 || t % 4 < 2) {
                p.rect(x, 89, 9, 4, 0xFFE8ECF6); p.rect(x + 3, 85, 3, 5, 0xFFE8ECF6); p.rect(x + 4, 84, 1, 2, 0xFF22D3EE);
                p.rect(x + 1, 93, 2, 1 + (t % 3), 0xFFFB923C); p.rect(x + 6, 93, 2, 1 + (t % 3), 0xFFFB923C);
            }
            hud(p, "Score : " + score, "Vague " + wave + "   " + "♥".repeat(Math.max(0, lives)));
        }
    }

    // ================================================================== COURSE INFINIE
    public static class Runner extends SoloGame {
        float y = 0, vy, speed = 2.2f, dist;
        final List<float[]> obs = new ArrayList<>(); // x, largeur, hauteur, volant(0/1)
        float nextGap = 60;

        public Runner() { super("runner"); }

        @Override public String help() { return "Espace / ↑ : sauter  •  ↓ : se baisser"; }

        @Override public void press(int b) {
            if ((b == ACT || b == UP) && y == 0) { vy = 4.4f; GameSounds.play("jump"); }
        }

        @Override protected void tick() {
            speed = Math.min(5.5f, 2.2f + dist / 2500f);
            dist += speed;
            score = (int) (dist / 10);
            boolean duck = (held & DOWN) != 0;
            if (y > 0 || vy > 0) { y += vy; vy -= duck ? 0.6f : 0.32f; if (y <= 0) { y = 0; vy = 0; } }
            nextGap -= speed;
            if (nextGap <= 0) {
                boolean fly = dist > 1500 && r.nextInt(4) == 0;
                obs.add(fly ? new float[]{165, 10, 4, 1} : new float[]{165, 4 + r.nextInt(5), 7 + r.nextInt(9), 0});
                nextGap = 55 + r.nextInt(70) + speed * 6;
            }
            for (float[] o : obs) o[0] -= speed;
            obs.removeIf(o -> o[0] < -20);
            float ph = duck && y == 0 ? 6 : 10;
            for (float[] o : obs) {
                float top = o[3] == 1 ? 80 - 15 : 80 - o[2], bottom = o[3] == 1 ? 80 - 11 : 80;
                float pTop = 80 - y - ph, pBottom = 80 - y;
                if (24 + 6 > o[0] && 24 < o[0] + o[1] && pBottom > top && pTop < bottom) { over = true; GameSounds.play("over"); }
            }
            if (score > 0 && score % 100 == 0 && dist % 10 < speed) GameSounds.play("point", 1.5f);
        }

        @Override public void render(Painter p, float pt) {
            p.rect(0, 0, 160, 100, 0xFF140B24);
            for (int i = 0; i < 5; i++) {
                float mx = ((i * 50 - dist * 0.2f) % 250 + 250) % 250 - 40;
                p.rect(mx, 55, 40, 25, 0xFF241640); p.rect(mx + 10, 45, 20, 10, 0xFF241640);
            }
            p.rect(0, 80, 160, 20, 0xFF2A1B47);
            p.rect(0, 80, 160, 1, 0xFFFB923C);
            for (int i = 0; i < 12; i++) p.rect(((i * 16 - dist) % 160 + 160) % 160, 86, 6, 1, 0xFF4C2F7A);
            for (float[] o : obs) {
                if (o[3] == 1) { p.rect(o[0], 80 - 15, o[1], 4, 0xFFFF2E88); p.rect(o[0] + (t / 4 % 2) * 6, 80 - 17, 4, 2, 0xFFFF2E88); }
                else { p.rect(o[0], 80 - o[2], o[1], o[2], 0xFF84F06A); p.rect(o[0], 80 - o[2], o[1], 1, 0xFFB6FF9E); }
            }
            boolean duck = (held & DOWN) != 0 && y == 0;
            float ph = duck ? 6 : 10;
            p.rect(24, 80 - y - ph, 6, ph, 0xFFFB923C);
            p.rect(27, 80 - y - ph + 1, 2, 2, 0xFF111111);
            if (y == 0 && !duck) { p.rect(24 + (t / 3 % 2) * 3, 80, 2, 1, 0xFFFB923C); }
            hud(p, "Distance : " + score + " m", "Vitesse " + String.format("%.1f", speed));
        }
    }
}
