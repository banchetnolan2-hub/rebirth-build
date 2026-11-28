package rebirth.tech.games;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;

public class MTicTacToe extends MultiGame {
    final int[] b = new int[9];
    int turn;
    int[] line = new int[0];
    static final int[][] LINES = {{0, 1, 2}, {3, 4, 5}, {6, 7, 8}, {0, 3, 6}, {1, 4, 7}, {2, 5, 8}, {0, 4, 8}, {2, 4, 6}};

    public MTicTacToe(RandomSource r) { super(2, r); turn = r.nextInt(2); }

    @Override public boolean realtime() { return false; }

    @Override
    public void action(int p, int cell) {
        if (over() || p != turn || cell < 0 || cell > 8 || b[cell] != 0) return;
        b[cell] = p + 1;
        for (int[] l : LINES) if (b[l[0]] == p + 1 && b[l[1]] == p + 1 && b[l[2]] == p + 1) { winner = p; line = l; }
        if (!over()) {
            boolean full = true;
            for (int v : b) if (v == 0) { full = false; break; }
            if (full) winner = -1;
        }
        turn = 1 - turn;
        dirty = true;
    }

    @Override
    public void write(CompoundTag t, int viewer) { t.putIntArray("b", b); t.putInt("turn", turn); t.putIntArray("line", line); }
}
