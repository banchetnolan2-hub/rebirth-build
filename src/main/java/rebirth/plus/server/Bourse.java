package rebirth.plus.server;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import rebirth.plus.net.Net;

import java.util.*;

/**
 * La Bourse REBIRTH : chaque monnaie speciale a un cours en pieces REBIRTH+ (depart 1 coin = 10 pieces).
 * Le cours change toutes les heures (hasard + achats/ventes des joueurs), 5 % de frais par echange,
 * et 1 a 2 fois par semaine un krach ou une envolee.
 */
public final class Bourse {
    public static final double START = 10.0, MIN = 2.0, MAX = 60.0;
    public static final int HISTORY = 168; // 7 jours de points horaires
    public static final long HOUR = 3_600_000L;
    private static final Random RNG = new Random();

    private Bourse() {}

    private static CompoundTag b() { return Logic.data().bourse; }

    public static int feePct() {
        CompoundTag s = Logic.data().settings;
        return s.contains("bourse_fee") ? Math.max(0, Math.min(30, s.getInt("bourse_fee"))) : 5;
    }

    public static double rate(String cur) {
        CompoundTag r = b().getCompound("rates");
        return r.contains(cur) ? r.getDouble(cur) : START;
    }

    static void setRate(String cur, double v) {
        CompoundTag r = b().getCompound("rates");
        r.putDouble(cur, Math.max(MIN, Math.min(MAX, v)));
        b().put("rates", r);
        Logic.dirty();
    }

    private static int[] history(String cur) {
        CompoundTag h = b().getCompound("hist");
        int[] a = h.getIntArray(cur);
        if (a.length == 0) a = new int[]{(int) Math.round(rate(cur) * 100)};
        return a;
    }

    private static void push(String cur, double v) {
        CompoundTag h = b().getCompound("hist");
        int[] a = h.getIntArray(cur);
        int[] n = Arrays.copyOf(a, Math.min(HISTORY, a.length + 1));
        if (a.length >= HISTORY) { System.arraycopy(a, 1, n, 0, HISTORY - 1); n[HISTORY - 1] = (int) Math.round(v * 100); }
        else n[a.length] = (int) Math.round(v * 100);
        h.put(cur, new IntArrayTag(n));
        b().put("hist", h);
    }

    // ------------------------------------------------------------------ cours en direct (1.3.2)
    /** secondes entre deux petits mouvements du cours (0 = coupe). Reglable : /rbbourse vitesse */
    public static int liveSec() {
        CompoundTag s = Logic.data().settings;
        return s.contains("bourse_live") ? Math.max(0, Math.min(3600, s.getInt("bourse_live"))) : 5;
    }

    /** variation maximale d'un petit mouvement, en % (defaut 0,10 %). Reglable : /rbbourse ampleur */
    public static double livePct() {
        CompoundTag s = Logic.data().settings;
        return s.contains("bourse_amp") ? Math.max(0, Math.min(1000, s.getInt("bourse_amp"))) / 100.0 : 0.10;
    }

    public static void setLive(int sec, double pct) {
        CompoundTag s = Logic.data().settings;
        if (sec >= 0) s.putInt("bourse_live", Math.min(3600, sec));
        if (pct >= 0) s.putInt("bourse_amp", (int) Math.round(Math.min(10, pct) * 100));
        Logic.dirty();
    }

    private static int liveCount = 0;

    /** petit mouvement : le dernier point du graphique suit le cours en direct */
    static void liveStep() {
        int sec = liveSec();
        double amp = livePct() / 100.0;
        for (String c : Wallet.CURRENCIES) {
            double r = rate(c);
            double move = Math.max(-1, Math.min(1, RNG.nextGaussian() / 2)) * amp;
            double revert = (START - r) / START * 0.03 * sec / 3600.0;
            setRate(c, r * (1 + move + revert));
            CompoundTag h = b().getCompound("hist");
            int[] a = h.getIntArray(c);
            if (a.length > 0) { a[a.length - 1] = (int) Math.round(rate(c) * 100); h.put(c, new IntArrayTag(a)); b().put("hist", h); }
        }
        broadcast();
    }

    // ------------------------------------------------------------------ toutes les heures
    /** appele chaque seconde par le tick du serveur */
    public static void tick() {
        long now = System.currentTimeMillis();
        int sec = liveSec();
        if (sec > 0 && b().contains("next") && ++liveCount >= sec) { liveCount = 0; liveStep(); }
        CompoundTag bb = b();
        if (!bb.contains("next")) {
            bb.putLong("next", now + HOUR);
            for (String c : Wallet.CURRENCIES) { setRate(c, START); push(c, START); }
            Logic.dirty();
            return;
        }
        if (now < bb.getLong("next")) return;
        // si le serveur etait eteint longtemps, on ne fait qu'une seule etape
        bb.putLong("next", Math.max(bb.getLong("next") + HOUR, now + HOUR / 2));
        step(true);
    }

    /** une etape de cotation (admin : /rbbourse tick) */
    public static void step(boolean allowEvent) {
        CompoundTag dem = b().getCompound("demand");
        for (String c : Wallet.CURRENCIES) {
            double r = rate(c);
            // en direct, le hasard vient deja des petits mouvements : l'etape horaire garde l'offre/demande
            double noise = liveSec() > 0 ? 0 : RNG.nextGaussian() * 0.03;
            double act = Math.max(-1, Math.min(1, dem.getLong(c) / 400.0)) * 0.05;
            double revert = (START - r) / START * 0.03;
            setRate(c, r * (1 + noise + act + revert));
            push(c, rate(c));
        }
        b().put("demand", new CompoundTag());
        b().put("count", new CompoundTag());
        // evenement rare : en moyenne 1,5 par semaine
        if (allowEvent && RNG.nextDouble() < 1.5 / 168.0) event(Wallet.CURRENCIES[RNG.nextInt(3)], RNG.nextBoolean());
        Logic.dirty();
        broadcast();
    }

    public static void event(String cur, boolean crash) {
        if (!Arrays.asList(Wallet.CURRENCIES).contains(cur)) return;
        double k = crash ? 0.6 + RNG.nextDouble() * 0.15 : 1.3 + RNG.nextDouble() * 0.2;
        double before = rate(cur);
        setRate(cur, before * k);
        CompoundTag e = new CompoundTag();
        e.putString("cur", cur); e.putBoolean("crash", crash); e.putLong("t", System.currentTimeMillis());
        e.putInt("pct", (int) Math.round((rate(cur) / before - 1) * 100));
        b().put("event", e);
        push(cur, rate(cur));
        String title = (crash ? "KRACH" : "ENVOLÉE") + " DES " + Wallet.name(cur).toUpperCase(Locale.ROOT);
        String sub = (e.getInt("pct") > 0 ? "+" : "") + e.getInt("pct") + " %  •  1 " + Wallet.symbol(cur) + " = " + fmt(rate(cur)) + " pièces";
        Logic.notifyAll("big", title, sub, crash ? 0xFF5A6E : 0x34D399, crash ? "▼" : "▲");
        Logic.server().getPlayerList().broadcastSystemMessage(Component.literal("[Bourse] ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(title + " : " + sub).withStyle(crash ? ChatFormatting.RED : ChatFormatting.GREEN)), false);
        AdminLog.log("Bourse : " + title + " (" + sub + ")");
        Logic.dirty();
        broadcast();
    }

    public static String fmt(double v) { return String.format(Locale.FRANCE, "%.2f", v); }

    // ------------------------------------------------------------------ echanges
    /** acheter des coins avec des pieces */
    static void buy(ServerPlayer p, String cur, long amount) {
        if (!Wallet.has(cur) || amount <= 0 || amount > 100_000) return;
        long cost = (long) Math.ceil(amount * rate(cur) * (1 + feePct() / 100.0));
        if (Wallet.get(p, "coins") < cost) { Logic.notify(p, "toast", "Pas assez de pièces", "Il te faut " + Logic.coins(cost), 0xFF5A5A, "✖"); return; }
        Wallet.add(p, "coins", -cost, "Bourse : achat de " + amount + " " + Wallet.symbol(cur), false);
        Wallet.add(p, cur, amount, "Bourse", false);
        demand(cur, amount);
        impact(cur, amount, true);
        Logic.notify(p, "toast", "Achat à la Bourse", "+" + amount + " " + Wallet.symbol(cur) + " pour " + Logic.coins(cost), Wallet.color(cur), Wallet.symbol(cur));
        send(p);
    }

    /** vendre des coins contre des pieces */
    static void sell(ServerPlayer p, String cur, long amount) {
        if (!Wallet.has(cur) || amount <= 0 || amount > 100_000) return;
        if (Wallet.get(p, cur) < amount) { Logic.notify(p, "toast", "Pas assez de " + Wallet.name(cur), "Tu n'en as que " + Wallet.get(p, cur), 0xFF5A5A, "✖"); return; }
        long gain = (long) Math.floor(amount * rate(cur) * (1 - feePct() / 100.0));
        Wallet.add(p, cur, -amount, "Bourse : vente", false);
        Wallet.add(p, "coins", gain, "Bourse : vente de " + amount + " " + Wallet.symbol(cur), false);
        demand(cur, -amount);
        impact(cur, amount, false);
        Logic.notify(p, "toast", "Vente à la Bourse", "-" + amount + " " + Wallet.symbol(cur) + "  →  +" + Logic.coins(gain), 0xFFD34D, "◎");
        send(p);
    }

    /**
     * v5.1 : l'offre et la demande bougent le cours TOUT DE SUITE.
     * Chaque achat fait monter le cours, chaque vente le fait baisser (environ 1 % par tranche de 50 coins,
     * 8 % maximum par operation). Le nombre d'achats et de ventes de l'heure est affiche dans l'appli.
     */
    private static void impact(String cur, long amount, boolean buy) {
        double pct = Math.min(0.08, amount / 50.0 * 0.01);
        setRate(cur, rate(cur) * (buy ? 1 + pct : 1 - pct));
        CompoundTag cnt = b().getCompound("count");
        CompoundTag c = cnt.getCompound(cur);
        c.putInt(buy ? "b" : "s", c.getInt(buy ? "b" : "s") + 1);
        cnt.put(cur, c);
        b().put("count", cnt);
        Logic.dirty();
        broadcast();
    }

    private static void demand(String cur, long d) {
        CompoundTag dem = b().getCompound("demand");
        dem.putLong(cur, dem.getLong(cur) + d);
        b().put("demand", dem);
        Logic.dirty();
    }

    // ------------------------------------------------------------------ synchro
    public static CompoundTag data(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        for (String c : Wallet.CURRENCIES) {
            if (!Wallet.has(c)) continue;
            CompoundTag x = new CompoundTag();
            x.putDouble("rate", rate(c));
            x.putIntArray("hist", history(c));
            x.putLong("bal", Wallet.get(p, c));
            x.putInt("buys", b().getCompound("count").getCompound(c).getInt("b"));
            x.putInt("sells", b().getCompound("count").getCompound(c).getInt("s"));
            t.put(c, x);
        }
        t.putLong("coins", Wallet.get(p, "coins"));
        t.putInt("fee", feePct());
        t.putLong("next", b().getLong("next"));
        t.put("event", b().getCompound("event"));
        return t;
    }

    public static void send(ServerPlayer p) { Net.to(p, new Net.Sync("bourse", data(p))); }

    static void broadcast() { for (ServerPlayer p : Logic.server().getPlayerList().getPlayers()) send(p); }
}
