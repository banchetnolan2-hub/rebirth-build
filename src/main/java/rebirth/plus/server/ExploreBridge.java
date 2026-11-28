package rebirth.plus.server;

/** petit acces public aux outils de l'exploration */
public final class ExploreBridge {
    private ExploreBridge() {}

    public static String dir(double dx, double dz) { return Explore.direction(dx, dz); }
}
