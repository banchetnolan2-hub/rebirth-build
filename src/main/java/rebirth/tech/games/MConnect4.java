package rebirth.tech.games;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;

public class MConnect4 extends MultiGame {
    public static final int C = 7, R = 6;
    final int[] b = new int[C * R];
    int turn = 0, last = -1;
    int[] line = new int[0];

    public MConnect4(RandomSource r) { super(2, r); turn = r.nextInt(2); }

    @Override public boolean realtime() { return false; }

    @Override
    public void action(int p, int col) {
        if (over() || p != turn || col < 0 || col >= C) return;
        int row = -1;
        for (int y = R - 1; y >= 0; y--) if (b[y * C + col] == 0) { row = y; break; }
        if (row < 0) return;
        b[row * C + col] = p + 1;
        last = row * C + col;
        if (win(col, row, p + 1)) winner = p;
        else {
            boolean full = true;
            for (int v : b) if (v == 0) { full = false; break; }
            if (full) winner = -1;
        }
        turn = 1 - turn;
        dirty = true;
    }

    private boolean win(int x, int y, int v) {
        int[][] dirs = {{1, 0}, {0, 1}, {1, 1}, {1, -1}};
        for (int[] d : dirs) {
            java.util.List<Integer> cells = new java.util.ArrayList<>();
            cells.add(y * C + x);
            for (int s = -1; s <= 1; s += 2)
                for (int k = 1; k < 4; k++) {
                    int xx = x + d[0] * k * s, yy = y + d[1] * k * s;
                    if (xx < 0 || yy < 0 || xx >= C || yy >= R || b[yy * C + xx] != v) break;
                    cells.add(yy * C + xx);
                }
            if (cells.size() >= 4) { line = cells.stream().mapToInt(Integer::intValue).toArray(); return true; }
        }
        return false;
    }

    @Override
    public void write(CompoundTag t, int viewer) {
        t.putIntArray("b", b); t.putInt("turn", turn); t.putInt("last", last); t.putIntArray("line", line);
    }
}
