package rebirth.trade.market;

import java.util.Map;

/** Les valeurs cotees : 6 entreprises inventees + 2 cryptos (v2, plus simple). */
public final class Catalog {
    private Catalog() {}

    // vol = ecart type par seconde ; liquidite = RD a acheter d'un coup pour faire monter le cours de 1 %... x100
    private static void stock(Map<String, Asset> m, String id, String name, String sector, String act, double base) {
        m.put(id, new Asset(id, name, sector, "action", act, base, 0.0006, 50_000));
    }

    private static void crypto(Map<String, Asset> m, String id, String name, double base) {
        m.put(id, new Asset(id, name, "Crypto", "crypto", null, base, 0.0018, 15_000));
    }

    public static void fill(Map<String, Asset> m) {
        // v2 (plus simple) : 6 entreprises liees a ce que font les joueurs + 2 cryptos
        stock(m, "MINR", "Mines Profondes SA", "Mines", "mined", 120);
        stock(m, "BOIS", "Scieries du Nord", "Bois", "logs", 40);
        stock(m, "AGRI", "Coopérative des Champs", "Agriculture", "crops", 55);
        stock(m, "PECH", "Pêcheries du Lac", "Pêche", "fished", 35);
        stock(m, "CHAS", "Guilde des Chasseurs", "Chasse", "kills", 70);
        stock(m, "IMMO", "Immobilier du Château", "Immobilier", "placed", 150);
        crypto(m, "BLOC", "BlockCoin", 400);
        crypto(m, "DIAM", "DiamondToken", 90);
    }
}
