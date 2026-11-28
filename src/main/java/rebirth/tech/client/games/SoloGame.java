package rebirth.tech.client.games;

import java.util.Random;

/** Un jeu solo du PC (tout se passe chez le joueur ; seul le score final est envoye au serveur). */
public abstract class SoloGame {
    public static final int UP = 1, DOWN = 2, LEFT = 4, RIGHT = 8, ACT = 16;
    public final String id;
    public int score;
    public boolean over, won;
    public int held;
    protected int t;
    protected final Random r = new Random();

    protected SoloGame(String id) { this.id = id; }

    /** appele quand une touche vient d'etre enfoncee */
    public void press(int bit) {}

    public void click(float x, float y, int button) {}

    public final void step() { t++; if (!over) tick(); }

    protected abstract void tick();

    public abstract void render(Painter p, float pt);

    public String help() { return "Flèches / ZQSD + Espace"; }

    public static SoloGame create(String id) {
        return switch (id) {
            case "snake" -> new SoloGames.Snake();
            case "blocks" -> new SoloGames.Blocks();
            case "g2048" -> new SoloGames.G2048();
            case "mines" -> new SoloGames.Mines();
            case "breakout" -> new SoloGames.Breakout();
            case "flappy" -> new SoloGames.Flappy();
            case "shooter" -> new SoloGames.Shooter();
            case "runner" -> new SoloGames.Runner();
            default -> null;
        };
    }
}
