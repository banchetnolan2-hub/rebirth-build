package rebirth.plus.server;

import net.minecraft.server.level.ServerPlayer;
import rebirth.plus.data.PlayerData;

/** Les monnaies speciales : tech (REBIRTH TECH), explo et nature. Les pieces REBIRTH+ restent la monnaie generale. */
public final class Wallet {
    public static final String[] CURRENCIES = {"tech", "explo", "nature"};

    /** acces aux tech coins (rempli par REBIRTH TECH s'il est installe) */
    public interface Ext {
        long get(ServerPlayer p);
        void add(ServerPlayer p, long delta, String reason);
    }

    public static Ext TECH = null;

    private Wallet() {}

    public static boolean has(String cur) { return !cur.equals("tech") || TECH != null; }

    public static String name(String cur) {
        return switch (cur) { case "tech" -> "Tech coins"; case "explo" -> "Explo coins"; case "nature" -> "Nature coins"; default -> "Pièces"; };
    }

    public static String symbol(String cur) {
        return switch (cur) { case "tech" -> "✦"; case "explo" -> "✧"; case "nature" -> "❀"; default -> "◎"; };
    }

    public static int color(String cur) {
        return switch (cur) { case "tech" -> 0x22D3EE; case "explo" -> 0x60A5FA; case "nature" -> 0x4ADE80; default -> 0xFFD34D; };
    }

    public static long get(ServerPlayer p, String cur) {
        PlayerData d = Logic.pd(p);
        return switch (cur) {
            case "tech" -> TECH == null ? 0 : TECH.get(p);
            case "explo" -> d.explo;
            case "nature" -> d.nature;
            default -> d.coins;
        };
    }

    /** ajoute (ou retire si delta < 0) ; notif si notify et delta > 0 */
    public static void add(ServerPlayer p, String cur, long delta, String reason, boolean notify) {
        if (delta == 0) return;
        PlayerData d = Logic.pd(p);
        switch (cur) {
            case "tech" -> { if (TECH != null) TECH.add(p, delta, reason); }
            case "explo" -> { d.explo = Math.max(0, d.explo + delta); if (delta > 0) d.exploEarned += delta; }
            case "nature" -> { d.nature = Math.max(0, d.nature + delta); if (delta > 0) d.natureEarned += delta; }
            default -> { Logic.addCoins(p, delta, reason); return; }
        }
        Logic.dirty();
        if (notify && delta > 0 && !cur.equals("tech"))
            Logic.notify(p, "toast", "+" + delta + " " + symbol(cur) + " " + name(cur), reason == null ? "" : reason, color(cur), symbol(cur));
        Logic.syncMe(p);
    }
}
