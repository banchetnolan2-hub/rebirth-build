package rebirth.tech.games;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;

/** Un jeu multijoueur dont l'etat est gere par le serveur. Touches : 1 haut, 2 bas, 4 gauche, 8 droite, 16 action. */
public abstract class MultiGame {
    public static final int UP = 1, DOWN = 2, LEFT = 4, RIGHT = 8, ACT = 16;

    protected final int n;
    protected final RandomSource r;
    public final boolean[] alive;
    public final int[] input;
    /** -2 en cours, -1 egalite, >= 0 index du gagnant */
    public int winner = -2;
    public boolean dirty = true;

    protected MultiGame(int n, RandomSource r) {
        this.n = n; this.r = r;
        alive = new boolean[n]; input = new int[n];
        java.util.Arrays.fill(alive, true);
    }

    /** true = temps reel (envoye souvent), false = tour par tour */
    public abstract boolean realtime();

    public void tick() {}

    public void action(int p, int a) {}

    /** un joueur quitte : il perd */
    public void leave(int p) {
        alive[p] = false;
        lastAlive();
        dirty = true;
    }

    /** s'il ne reste qu'un joueur en vie, il gagne */
    protected void lastAlive() {
        int count = 0, last = -1;
        for (int i = 0; i < n; i++) if (alive[i]) { count++; last = i; }
        if (count == 1) winner = last;
        else if (count == 0) winner = -1;
    }

    public boolean over() { return winner != -2; }

    /** etat a envoyer a un joueur (viewer = son index) ou a un spectateur (viewer = -1) */
    public abstract void write(CompoundTag t, int viewer);

    public static MultiGame create(String id, int n, RandomSource r) {
        return switch (id) {
            case "pong" -> new MPong(r);
            case "connect4" -> new MConnect4(r);
            case "tictactoe" -> new MTicTacToe(r);
            case "tron" -> new MTron(n, r);
            case "battleship" -> new MBattleship(r);
            case "bomber" -> new MBomber(n, r);
            case "racing" -> new MRacing(n, r);
            default -> null;
        };
    }
}
