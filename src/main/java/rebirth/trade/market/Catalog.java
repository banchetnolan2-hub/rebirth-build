package rebirth.trade.market;

import java.util.Map;

/** Les valeurs cotees au lancement : 16 entreprises inventees + 5 cryptos. */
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
        stock(m, "MINR", "Mines Profondes SA", "Mines", "mined", 120);
        stock(m, "FORG", "Forge & Acier", "Industrie", "mined", 85);
        stock(m, "BOIS", "Scieries du Nord", "Bois", "logs", 40);
        stock(m, "AGRI", "Coopérative des Champs", "Agriculture", "crops", 55);
        stock(m, "PECH", "Pêcheries du Lac", "Pêche", "fished", 35);
        stock(m, "CHAS", "Guilde des Chasseurs", "Sécurité", "kills", 70);
        stock(m, "IMMO", "Immobilier du Château", "Immobilier", "placed", 150);
        stock(m, "ENRG", "Énergie Rebirth", "Énergie", null, 95);
        stock(m, "RTEC", "RebirthTech Industries", "Technologie", null, 210);
        stock(m, "CASI", "Casino Royal du Spawn", "Loisirs", null, 60);
        stock(m, "NAVI", "Chantiers Navals", "Transport", null, 45);
        stock(m, "AERO", "Rebirth Airlines", "Transport", null, 130);
        stock(m, "BANQ", "Banque Centrale Rebirth", "Finance", null, 300);
        stock(m, "TELE", "Rézo Télécom", "Télécom", null, 75);
        stock(m, "MAGI", "Arcanes & Grimoires", "Magie", null, 90);
        stock(m, "EXPL", "Compagnie des Explorateurs", "Tourisme", null, 50);
        crypto(m, "BLOC", "BlockCoin", 400);
        crypto(m, "CREP", "CreeperCash", 12);
        crypto(m, "DIAM", "DiamondToken", 90);
        crypto(m, "ENDR", "EnderCoin", 30);
        crypto(m, "SLIM", "SlimeDoge", 2);
    }
}
