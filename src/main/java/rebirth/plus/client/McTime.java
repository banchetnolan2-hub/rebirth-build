package rebirth.plus.client;

import net.minecraft.client.Minecraft;

/** Heure du jour Minecraft (aube = 06:00) pour tous les appareils REBIRTH. */
public final class McTime {
    private McTime() {}

    private static long dayTime() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 6000 : mc.level.getDayTime();
    }

    /** heure 0-23 */
    public static int hour() { return (int) (((dayTime() + 6000) % 24000) / 1000); }

    /** minute 0-59 */
    public static int minute() { return (int) ((((dayTime() + 6000) % 24000) % 1000) * 60 / 1000); }

    /** "06:30" */
    public static String hhmm() { return String.format("%02d:%02d", hour(), minute()); }

    /** numero du jour (1 = premier jour du monde) */
    public static long day() { return dayTime() / 24000 + 1; }

    /** soleil ou lune */
    public static boolean isDay() { int h = hour(); return h >= 6 && h < 18; }

    public static String icon() { return isDay() ? "☀" : "☾"; }

    /** "Jour 12 ☀" */
    public static String dayLabel() { return "Jour " + day() + " " + icon(); }
}
