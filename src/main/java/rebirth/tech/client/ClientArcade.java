package rebirth.tech.client;

import java.util.HashMap;
import java.util.Map;

/** v9 : records d'arcade connus du client (les siens, depuis la synchro de la tablette, plus ceux de la session). */
public final class ClientArcade {
    private static final Map<String, Integer> BEST = new HashMap<>();

    private ClientArcade() {}

    public static void local(String game, int score) { BEST.merge(game, score, Math::max); }

    public static String record(String game) {
        int a = BEST.getOrDefault(game, 0);
        return a <= 0 ? "—" : a + " pts";
    }
}
