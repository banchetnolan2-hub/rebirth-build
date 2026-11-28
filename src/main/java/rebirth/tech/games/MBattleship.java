package rebirth.tech.games;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;

public class MBattleship extends MultiGame {
    public static final int S = 8;
    static final int[] SHIPS = {4, 3, 3, 2, 2};
    final int[][] ships = new int[2][S * S];   // 0 = eau, sinon numero du bateau
    final int[][] shots = new int[2][S * S];   // tirs recus sur la grille i : 1 rate, 2 touche
    int turn, lastShot = -1, lastBoard = -1;

    public MBattleship(RandomSource r) {
        super(2, r);
        turn = r.nextInt(2);
        for (int b = 0; b < 2; b++) place(ships[b]);
    }

    private void place(int[] g) {
        int id = 1;
        for (int len : SHIPS) {
            while (true) {
                boolean hor = r.nextBoolean();
                int x = r.nextInt(hor ? S - len + 1 : S), y = r.nextInt(hor ? S : S - len + 1);
                boolean ok = true;
                for (int k = 0; k < len && ok; k++) if (g[(y + (hor ? 0 : k)) * S + x + (hor ? k : 0)] != 0) ok = false;
                if (!ok) continue;
                for (int k = 0; k < len; k++) g[(y + (hor ? 0 : k)) * S + x + (hor ? k : 0)] = id;
                id++;
                break;
            }
        }
    }

    @Override public boolean realtime() { return false; }

    @Override
    public void action(int p, int cell) {
        if (over() || p != turn || cell < 0 || cell >= S * S) return;
        int target = 1 - p;
        if (shots[target][cell] != 0) return;
        shots[target][cell] = ships[target][cell] != 0 ? 2 : 1;
        lastShot = cell; lastBoard = target;
        boolean all = true;
        for (int i = 0; i < S * S; i++) if (ships[target][i] != 0 && shots[target][i] != 2) { all = false; break; }
        if (all) winner = p;
        turn = 1 - turn;
        dirty = true;
    }

    /** cases d'un bateau coule (toutes touchees) : on les montre a tout le monde */
    private int[] sunk(int b) {
        int[] out = new int[S * S];
        for (int id = 1; id <= SHIPS.length; id++) {
            boolean s = true;
            for (int i = 0; i < S * S; i++) if (ships[b][i] == id && shots[b][i] != 2) { s = false; break; }
            if (s) for (int i = 0; i < S * S; i++) if (ships[b][i] == id) out[i] = 1;
        }
        return out;
    }

    @Override
    public void write(CompoundTag t, int viewer) {
        t.putIntArray("s0", shots[0]); t.putIntArray("s1", shots[1]);
        t.putIntArray("k0", sunk(0)); t.putIntArray("k1", sunk(1));
        if (viewer == 0 || viewer == 1) t.putIntArray("own", ships[viewer]);
        if (over()) { t.putIntArray("r0", ships[0]); t.putIntArray("r1", ships[1]); }
        t.putInt("turn", turn); t.putInt("ls", lastShot); t.putInt("lb", lastBoard);
    }
}
