package rebirth.tech.client;

import net.minecraft.client.Minecraft;

/** Heure du jour Minecraft (aube = 06:00) affichee sur la tablette, le PC et la console. */
public final class GameClock {
    private GameClock() {}

    private static long t() { Minecraft mc = Minecraft.getInstance(); return mc.level == null ? 6000 : mc.level.getDayTime(); }

    public static String hhmm() {
        long d = (t() + 6000) % 24000;
        return String.format("%02d:%02d", d / 1000, (d % 1000) * 60 / 1000);
    }

    public static long day() { return t() / 24000 + 1; }

    public static String icon() { long h = ((t() + 6000) % 24000) / 1000; return h >= 6 && h < 18 ? "☀" : "☾"; }

    public static String label() { return "Jour " + day() + " " + icon(); }
}
