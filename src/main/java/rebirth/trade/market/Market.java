package rebirth.trade.market;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

import java.util.*;

/**
 * Le moteur des cours, appele chaque seconde.
 * Un cours bouge avec : le hasard, une tendance (cycles de 10 a 90 min), un retour lent vers sa valeur de base,
 * l'activite reelle du serveur (minage, peche...), les actualites inventees et les achats/ventes des joueurs.
 */
public final class Market {
    private static final Random RNG = new Random();
    /** compteurs d'activite de la minute en cours */
    private static final Map<String, Integer> ACTIVITY = new HashMap<>();

    private static long lastMin = 0, lastHour = 0, lastStep = 0;
    /** secondes entre deux mouvements du cours */
    public static final int STEP = 10;

    private Market() {}

    /** pour les tests : force un mouvement au prochain appel */
    public static void resetClock() { lastStep = 0; }

    public static long now() { return System.currentTimeMillis() / 1000; }

    public static void activity(String key) { ACTIVITY.merge(key, 1, Integer::sum); }

    /** retourne une actualite importante a annoncer a tout le serveur, ou null */
    public static CompoundTag second(TradeData d) {
        long t = now();
        // le cours change toutes les STEP secondes, par petits mouvements (meme agitation sur une heure)
        if (t - lastStep >= STEP) {
            int dt = lastStep == 0 ? STEP : (int) Math.min(60, t - lastStep);
            lastStep = t;
            for (Asset a : d.assets.values()) {
                a.regimeLeft -= dt;
                if (a.regimeLeft <= 0) {
                    a.trend = RNG.nextGaussian() * (a.crypto() ? 0.00004 : 0.000012);
                    a.regimeLeft = 600 + RNG.nextInt(4800);
                }
                double revert = (Math.log(a.base) - Math.log(a.price)) * (a.crypto() ? 0.00001 : 0.00002);
                a.price *= Math.exp((a.trend + revert) * dt + RNG.nextGaussian() * a.vol * Math.sqrt(dt));
                clamp(a);
                a.candle(t);
            }
        }
        if (t / 60 != lastMin) { if (lastMin != 0) activityMinute(d); lastMin = t / 60; }
        if (t / 3600 != lastHour) { if (lastHour != 0) for (Asset a : d.assets.values()) a.volHour = 0; lastHour = t / 3600; }
        CompoundTag big = null;
        if (d.nextNews == 0) d.nextNews = t + 120;
        if (t >= d.nextNews) {
            big = news(d, null, 0);
            d.nextNews = t + 180 + RNG.nextInt(300);
        }
        d.setDirty();
        return big;
    }

    static void clamp(Asset a) { a.price = Math.max(a.base * 0.02, Math.min(a.base * 50, a.price)); }

    private static void activityMinute(TradeData d) {
        Set<String> keys = new HashSet<>(ACTIVITY.keySet());
        for (Asset a : d.assets.values()) if (a.activity != null) keys.add(a.activity);
        for (String k : keys) {
            int cnt = ACTIVITY.getOrDefault(k, 0);
            double ema = d.activityEma.getOrDefault(k, (double) cnt);
            double dev = Math.max(-1, Math.min(1, (cnt - ema) / (ema + 20)));
            d.activityEma.put(k, ema * 0.95 + cnt * 0.05);
            if (Math.abs(dev) < 0.05) continue;
            for (Asset a : d.assets.values()) if (k.equals(a.activity)) { a.price *= 1 + dev * 0.01; clamp(a); }
        }
        ACTIVITY.clear();
    }

    // ------------------------------------------------------------------ actualites
    private static final String[] GOOD = {
            "%s signe un énorme contrat avec le spawn",
            "%s annonce des bénéfices records",
            "Rumeur : %s serait racheté par la Banque Centrale",
            "%s découvre un nouveau filon",
            "Les joueurs s'arrachent les produits de %s",
            "%s lance un produit révolutionnaire",
            "Un célèbre aventurier investit massivement dans %s",
    };
    private static final String[] BAD = {
            "Incendie dans les entrepôts de %s",
            "%s visé par une enquête de l'admin",
            "Le patron de %s disparaît dans le Nether",
            "Grève générale chez %s",
            "Des creepers ont détruit l'usine de %s",
            "%s rate ses objectifs du trimestre",
            "Scandale : %s aurait triché aux events",
    };
    private static final String[] CRYPTO_GOOD = {
            "Un villageois accepte désormais le %s comme moyen de paiement",
            "Le %s grimpe sur toutes les plateformes",
            "Un mystérieux joueur achète des millions de %s",
    };
    private static final String[] CRYPTO_BAD = {
            "Piratage géant : des %s volés par un Enderman",
            "Panique sur le %s après une rumeur d'interdiction",
            "Le créateur du %s a vendu tous ses jetons",
    };

    /** cree une actualite (asset null = au hasard, pct 0 = au hasard). Retourne la news si elle est importante. */
    public static CompoundTag news(TradeData d, String assetId, double pct) {
        List<Asset> all = new ArrayList<>(d.assets.values());
        Asset a = assetId != null ? d.assets.get(assetId) : all.get(RNG.nextInt(all.size()));
        if (a == null) return null;
        if (pct == 0) {
            double mag = a.crypto() ? 0.05 + RNG.nextDouble() * 0.25 : 0.03 + RNG.nextDouble() * 0.09;
            pct = (RNG.nextBoolean() ? 1 : -1) * mag * 100;
        }
        boolean good = pct > 0;
        String[] tpl = a.crypto() ? (good ? CRYPTO_GOOD : CRYPTO_BAD) : (good ? GOOD : BAD);
        String txt = String.format(tpl[RNG.nextInt(tpl.length)], a.crypto() ? a.name : a.name);
        double before = a.price;
        a.price *= 1 + pct / 100.0;
        clamp(a);
        // la nouvelle oriente aussi la tendance pour un moment
        a.trend = Math.abs(a.trend) * Math.signum(pct) + Math.signum(pct) * (a.crypto() ? 0.00002 : 0.000006);
        a.regimeLeft = 900 + RNG.nextInt(1800);
        a.candle(now());
        CompoundTag n = new CompoundTag();
        n.putLong("t", now()); n.putString("txt", txt); n.putString("a", a.id);
        n.putDouble("pct", (a.price / before - 1) * 100);
        d.news.addFirst(n);
        while (d.news.size() > 50) d.news.removeLast();
        d.setDirty();
        return Math.abs(pct) >= 8 ? n : null;
    }

    // ------------------------------------------------------------------ palmares
    public static ListTag top(TradeData d, boolean week, int n) {
        List<Map.Entry<UUID, Account>> l = new ArrayList<>(d.accounts.entrySet());
        l.removeIf(e -> e.getValue().name.isEmpty());
        Comparator<Map.Entry<UUID, Account>> c = week
                ? Comparator.comparingDouble(e -> e.getValue().weekPnl)
                : Comparator.comparingDouble(e -> e.getValue().worth(d.assets));
        l.sort(c.reversed());
        ListTag out = new ListTag();
        for (int i = 0; i < Math.min(n, l.size()); i++) {
            CompoundTag x = new CompoundTag();
            x.putString("n", l.get(i).getValue().name);
            x.putDouble("v", week ? l.get(i).getValue().weekPnl : l.get(i).getValue().worth(d.assets));
            x.putString("id", l.get(i).getKey().toString());
            out.add(x);
        }
        return out;
    }

    public static long weekKey() { return (now() / 86400 + 3) / 7; } // semaines du lundi au dimanche
}
