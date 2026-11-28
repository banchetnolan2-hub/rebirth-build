package rebirth.tech.games;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

/** Bombes & briques : deplacement case par case, bombes en croix, bonus de portee et de bombes. */
public class MBomber extends MultiGame {
    public static final int GW = 15, GH = 9;
    public static final byte FLOOR = 0, WALL = 1, CRATE = 2, P_RANGE = 3, P_BOMB = 4;
    static final int MOVE = 6, FUSE = 50, FLAME = 12;
    final byte[] grid = new byte[GW * GH];
    final int[] cx, cy, tx, ty, prog, range, maxBombs;
    final List<int[]> bombs = new ArrayList<>();   // x, y, timer, range, owner
    final List<int[]> flames = new ArrayList<>();  // x, y, timer
    int countdown = 50;

    public MBomber(int n, RandomSource r) {
        super(n, r);
        cx = new int[n]; cy = new int[n]; tx = new int[n]; ty = new int[n]; prog = new int[n]; range = new int[n]; maxBombs = new int[n];
        int[][] spawn = {{1, 1}, {13, 7}, {13, 1}, {1, 7}};
        for (int y = 0; y < GH; y++) for (int x = 0; x < GW; x++) {
            boolean wall = x == 0 || y == 0 || x == GW - 1 || y == GH - 1 || (x % 2 == 0 && y % 2 == 0);
            grid[y * GW + x] = wall ? WALL : FLOOR;
        }
        for (int y = 1; y < GH - 1; y++) for (int x = 1; x < GW - 1; x++) {
            if (grid[y * GW + x] != FLOOR) continue;
            boolean near = false;
            for (int[] s : spawn) if (Math.abs(s[0] - x) + Math.abs(s[1] - y) <= 2) near = true;
            if (!near && r.nextFloat() < 0.62f) grid[y * GW + x] = CRATE;
        }
        for (int i = 0; i < n; i++) { cx[i] = tx[i] = spawn[i][0]; cy[i] = ty[i] = spawn[i][1]; range[i] = 2; maxBombs[i] = 1; }
    }

    @Override public boolean realtime() { return true; }

    private boolean free(int x, int y, int self) {
        if (x < 0 || y < 0 || x >= GW || y >= GH) return false;
        byte g = grid[y * GW + x];
        if (g == WALL || g == CRATE) return false;
        for (int[] b : bombs) if (b[0] == x && b[1] == y) return false;
        return true;
    }

    @Override
    public void tick() {
        if (over()) return;
        if (countdown > 0) { countdown--; return; }
        for (int i = 0; i < n; i++) {
            if (!alive[i]) continue;
            if (cx[i] != tx[i] || cy[i] != ty[i]) {
                if (++prog[i] >= MOVE) { cx[i] = tx[i]; cy[i] = ty[i]; prog[i] = 0; pickup(i); }
            } else {
                int m = input[i];
                int dx = (m & LEFT) != 0 ? -1 : (m & RIGHT) != 0 ? 1 : 0, dy = dx != 0 ? 0 : (m & UP) != 0 ? -1 : (m & DOWN) != 0 ? 1 : 0;
                if ((dx != 0 || dy != 0) && free(cx[i] + dx, cy[i] + dy, i)) { tx[i] = cx[i] + dx; ty[i] = cy[i] + dy; prog[i] = 0; }
            }
            if ((input[i] & ACT) != 0) {
                int bx = prog[i] * 2 >= MOVE ? tx[i] : cx[i], by = prog[i] * 2 >= MOVE ? ty[i] : cy[i];
                int mine = 0;
                boolean here = false;
                for (int[] b : bombs) { if (b[4] == i) mine++; if (b[0] == bx && b[1] == by) here = true; }
                if (!here && mine < maxBombs[i]) bombs.add(new int[]{bx, by, FUSE, range[i], i});
            }
        }
        for (int[] b : new ArrayList<>(bombs)) if (--b[2] <= 0) explode(b);
        flames.removeIf(f -> --f[2] <= 0);
        for (int i = 0; i < n; i++) {
            if (!alive[i]) continue;
            int px = prog[i] * 2 >= MOVE ? tx[i] : cx[i], py = prog[i] * 2 >= MOVE ? ty[i] : cy[i];
            for (int[] f : flames) if (f[0] == px && f[1] == py) { alive[i] = false; break; }
        }
        lastAlive();
        dirty = true;
    }

    private void pickup(int i) {
        int k = cy[i] * GW + cx[i];
        if (grid[k] == P_RANGE) { range[i] = Math.min(6, range[i] + 1); grid[k] = FLOOR; }
        if (grid[k] == P_BOMB) { maxBombs[i] = Math.min(4, maxBombs[i] + 1); grid[k] = FLOOR; }
    }

    private void explode(int[] b) {
        if (!bombs.remove(b)) return;
        flames.add(new int[]{b[0], b[1], FLAME});
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] d : dirs) {
            for (int k = 1; k <= b[3]; k++) {
                int x = b[0] + d[0] * k, y = b[1] + d[1] * k;
                byte g = grid[y * GW + x];
                if (g == WALL) break;
                flames.add(new int[]{x, y, FLAME});
                if (g == CRATE) {
                    float roll = r.nextFloat();
                    grid[y * GW + x] = roll < 0.15f ? P_RANGE : roll < 0.28f ? P_BOMB : FLOOR;
                    break;
                }
                if (g == P_RANGE || g == P_BOMB) grid[y * GW + x] = FLOOR;
                for (int[] o : bombs) if (o[0] == x && o[1] == y && o[2] > 1) o[2] = 1;
            }
        }
    }

    @Override
    public void write(CompoundTag t, int viewer) {
        t.putByteArray("g", grid);
        float[] fx = new float[n], fy = new float[n];
        int[] px = new int[n], py = new int[n];
        byte[] a = new byte[n];
        for (int i = 0; i < n; i++) {
            float k = prog[i] / (float) MOVE;
            px[i] = Math.round((cx[i] + (tx[i] - cx[i]) * k) * 100);
            py[i] = Math.round((cy[i] + (ty[i] - cy[i]) * k) * 100);
            a[i] = (byte) (alive[i] ? 1 : 0);
        }
        t.putIntArray("px", px); t.putIntArray("py", py); t.putByteArray("alive", a);
        int[] bb = new int[bombs.size() * 3];
        for (int i = 0; i < bombs.size(); i++) { bb[i * 3] = bombs.get(i)[0]; bb[i * 3 + 1] = bombs.get(i)[1]; bb[i * 3 + 2] = bombs.get(i)[2]; }
        t.putIntArray("bombs", bb);
        int[] ff = new int[flames.size() * 2];
        for (int i = 0; i < flames.size(); i++) { ff[i * 2] = flames.get(i)[0]; ff[i * 2 + 1] = flames.get(i)[1]; }
        t.putIntArray("flames", ff);
        t.putInt("cd", countdown);
    }
}
