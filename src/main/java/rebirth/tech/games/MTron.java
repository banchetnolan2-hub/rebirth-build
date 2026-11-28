package rebirth.tech.games;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;

public class MTron extends MultiGame {
    public static final int GW = 80, GH = 50;
    final byte[] grid = new byte[GW * GH];
    final int[] x, y, dir; // dir : 0 haut, 1 droite, 2 bas, 3 gauche
    int countdown = 50, step;

    public MTron(int n, RandomSource r) {
        super(n, r);
        x = new int[n]; y = new int[n]; dir = new int[n];
        int[][] start = {{10, 25, 1}, {69, 24, 3}, {40, 5, 2}, {39, 44, 0}};
        for (int i = 0; i < n; i++) { x[i] = start[i][0]; y[i] = start[i][1]; dir[i] = start[i][2]; grid[y[i] * GW + x[i]] = (byte) (i + 1); }
    }

    @Override public boolean realtime() { return true; }

    @Override
    public void tick() {
        if (over()) return;
        for (int i = 0; i < n; i++) {
            int m = input[i], want = (m & UP) != 0 ? 0 : (m & RIGHT) != 0 ? 1 : (m & DOWN) != 0 ? 2 : (m & LEFT) != 0 ? 3 : -1;
            if (want >= 0 && want != (dir[i] + 2) % 4) dir[i] = want;
        }
        if (countdown > 0) { countdown--; return; }
        if (++step % 2 != 0) return;
        int[] nx = new int[n], ny = new int[n];
        for (int i = 0; i < n; i++) {
            if (!alive[i]) continue;
            nx[i] = x[i] + (dir[i] == 1 ? 1 : dir[i] == 3 ? -1 : 0);
            ny[i] = y[i] + (dir[i] == 2 ? 1 : dir[i] == 0 ? -1 : 0);
            if (nx[i] < 0 || ny[i] < 0 || nx[i] >= GW || ny[i] >= GH || grid[ny[i] * GW + nx[i]] != 0) alive[i] = false;
        }
        for (int i = 0; i < n; i++) for (int j = i + 1; j < n; j++)
            if (alive[i] && alive[j] && nx[i] == nx[j] && ny[i] == ny[j]) { alive[i] = false; alive[j] = false; }
        for (int i = 0; i < n; i++) if (alive[i]) { x[i] = nx[i]; y[i] = ny[i]; grid[y[i] * GW + x[i]] = (byte) (i + 1); }
        lastAlive();
        dirty = true;
    }

    @Override
    public void write(CompoundTag t, int viewer) {
        t.putByteArray("g", grid); t.putIntArray("x", x); t.putIntArray("y", y); t.putInt("cd", countdown);
        byte[] a = new byte[n];
        for (int i = 0; i < n; i++) a[i] = (byte) (alive[i] ? 1 : 0);
        t.putByteArray("alive", a);
    }
}
