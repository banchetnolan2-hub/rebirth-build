package rebirth.trade.market;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;

import java.util.ArrayList;
import java.util.List;

/** Une valeur cotee : action d'une entreprise inventee, crypto, ou (plus tard) entreprise d'un joueur. */
public final class Asset {
    public static final int MAX_MIN = 720;   // 12 h de bougies d'une minute
    public static final int MAX_HOUR = 336;  // 14 jours de bougies d'une heure

    public final String id, name, sector, kind, activity;
    public final double base, vol, liquidity;
    public double price, trend;
    public int regimeLeft;
    /** bougies : {cle (minute ou heure epoch), ouverture, haut, bas, cloture} */
    public final List<double[]> min = new ArrayList<>(), hour = new ArrayList<>();
    /** volume echange (en RD) depuis le debut de l'heure */
    public double volHour;

    public Asset(String id, String name, String sector, String kind, String activity, double base, double vol, double liquidity) {
        this.id = id; this.name = name; this.sector = sector; this.kind = kind; this.activity = activity;
        this.base = base; this.vol = vol; this.liquidity = liquidity;
        this.price = base;
    }

    public boolean crypto() { return kind.equals("crypto"); }

    /** met a jour les bougies avec le prix actuel */
    public void candle(long epochSec) {
        push(min, epochSec / 60, MAX_MIN);
        push(hour, epochSec / 3600, MAX_HOUR);
    }

    private void push(List<double[]> l, long key, int max) {
        double[] last = l.isEmpty() ? null : l.get(l.size() - 1);
        if (last == null || (long) last[0] != key) {
            double o = last == null ? price : last[4];
            l.add(new double[]{key, o, Math.max(o, price), Math.min(o, price), price});
            while (l.size() > max) l.remove(0);
        } else {
            last[2] = Math.max(last[2], price);
            last[3] = Math.min(last[3], price);
            last[4] = price;
        }
    }

    /** variation sur 24 h, en % */
    public double change24(long epochSec) {
        long key = epochSec / 3600 - 24;
        double ref = hour.isEmpty() ? price : hour.get(0)[1];
        for (double[] c : hour) if ((long) c[0] <= key) ref = c[4];
        return ref <= 0 ? 0 : (price / ref - 1) * 100;
    }

    // ------------------------------------------------------------------ sauvegarde
    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putDouble("p", price); t.putDouble("tr", trend); t.putInt("rl", regimeLeft); t.putDouble("vh", volHour);
        t.put("m", pack(min)); t.put("h", pack(hour));
        return t;
    }

    public void load(CompoundTag t) {
        if (t.contains("p")) price = t.getDouble("p");
        trend = t.getDouble("tr"); regimeLeft = t.getInt("rl"); volHour = t.getDouble("vh");
        unpack(t.getLongArray("m"), min); unpack(t.getLongArray("h"), hour);
    }

    private static LongArrayTag pack(List<double[]> l) {
        long[] a = new long[l.size() * 5];
        for (int i = 0; i < l.size(); i++) for (int j = 0; j < 5; j++) a[i * 5 + j] = Double.doubleToLongBits(l.get(i)[j]);
        return new LongArrayTag(a);
    }

    private static void unpack(long[] a, List<double[]> l) {
        l.clear();
        for (int i = 0; i + 4 < a.length; i += 5) {
            double[] c = new double[5];
            for (int j = 0; j < 5; j++) c[j] = Double.longBitsToDouble(a[i + j]);
            l.add(c);
        }
    }
}
