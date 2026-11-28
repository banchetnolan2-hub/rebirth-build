package rebirth.trade.market;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Le compte de trading d'un joueur (en RD, la monnaie de la Bourse). */
public final class Account {
    /** une position a effet de levier (a la hausse) */
    public static final class Pos {
        public int id;
        public String asset;
        public double margin, qty, entry;
        public int lev;
        public long time;

        public double equity(double price) { return margin + qty * (price - entry); }

        /** prix ou la position est liquidee (il ne reste que 10 % de la mise) */
        public double liquidation() { return entry * (1 - 0.9 / lev); }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("id", id); t.putString("a", asset); t.putDouble("m", margin); t.putDouble("q", qty);
            t.putDouble("e", entry); t.putInt("l", lev); t.putLong("t", time);
            return t;
        }

        static Pos load(CompoundTag t) {
            Pos p = new Pos();
            p.id = t.getInt("id"); p.asset = t.getString("a"); p.margin = t.getDouble("m"); p.qty = t.getDouble("q");
            p.entry = t.getDouble("e"); p.lev = Math.max(1, t.getInt("l")); p.time = t.getLong("t");
            return p;
        }
    }

    public String name = "";
    public double cash;
    /** actions detenues : id -> {quantite, cout total} */
    public final Map<String, double[]> hold = new LinkedHashMap<>();
    public final List<Pos> pos = new ArrayList<>();
    public double weekPnl, totalPnl;
    public int nextId = 1, liquidations;

    public double worth(Map<String, Asset> assets) {
        double w = cash;
        for (Map.Entry<String, double[]> e : hold.entrySet()) {
            Asset a = assets.get(e.getKey());
            if (a != null) w += e.getValue()[0] * a.price;
        }
        for (Pos p : pos) {
            Asset a = assets.get(p.asset);
            if (a != null) w += Math.max(0, p.equity(a.price));
        }
        return w;
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("n", name); t.putDouble("c", cash); t.putDouble("w", weekPnl); t.putDouble("tp", totalPnl);
        t.putInt("ni", nextId); t.putInt("liq", liquidations);
        CompoundTag h = new CompoundTag();
        for (Map.Entry<String, double[]> e : hold.entrySet()) {
            CompoundTag x = new CompoundTag();
            x.putDouble("q", e.getValue()[0]); x.putDouble("c", e.getValue()[1]);
            h.put(e.getKey(), x);
        }
        t.put("h", h);
        ListTag l = new ListTag();
        for (Pos p : pos) l.add(p.save());
        t.put("p", l);
        return t;
    }

    public static Account load(CompoundTag t) {
        Account a = new Account();
        a.name = t.getString("n"); a.cash = t.getDouble("c"); a.weekPnl = t.getDouble("w"); a.totalPnl = t.getDouble("tp");
        a.nextId = Math.max(1, t.getInt("ni")); a.liquidations = t.getInt("liq");
        CompoundTag h = t.getCompound("h");
        for (String k : h.getAllKeys()) {
            CompoundTag x = h.getCompound(k);
            a.hold.put(k, new double[]{x.getDouble("q"), x.getDouble("c")});
        }
        for (Tag x : t.getList("p", Tag.TAG_COMPOUND)) a.pos.add(Pos.load((CompoundTag) x));
        return a;
    }
}
