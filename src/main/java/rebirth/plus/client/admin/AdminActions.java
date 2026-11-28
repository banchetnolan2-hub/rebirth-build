package rebirth.plus.client.admin;

import net.minecraft.client.Minecraft;

import java.util.LinkedHashSet;
import java.util.Set;

/** Toutes les actions du panneau, traduites en commandes serveur (il faut etre op). */
public final class AdminActions {
    private static final int Y = 25;
    private static final int RETURN_Z = 116, BOOK_Z = 118;

    private AdminActions() {}

    private static String me() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null ? "@s" : mc.player.getGameProfile().getName();
    }

    /** pulse sur un declencheur de la salle de controle (pierre -> redstone) */
    private static void pulse(int z) {
        AdminCommandQueue.run("setblock -1 " + Y + " " + z + " minecraft:stone");
        AdminCommandQueue.later(2, "setblock -1 " + Y + " " + z + " minecraft:redstone_block");
    }

    // ---------------------------------------------------------------- îles
    public static void tpMe(AdminIslands.Island i) {
        AdminCommandQueue.run("tp @s " + i.x() + " " + i.y() + " " + i.z() + " 180 0");
    }

    public static void tpAll(AdminIslands.Island i) {
        AdminCommandQueue.run("tp @a " + i.x() + " " + i.y() + " " + i.z() + " 180 0");
    }

    public static void reveal(AdminIslands.Island i) {
        pulse(i.revealZ());
    }

    public static boolean canLaunch(AdminIslands.Island i) {
        return !i.goObjective().isEmpty();
    }

    public static void launch(AdminIslands.Island i) {
        if (canLaunch(i)) AdminCommandQueue.run("scoreboard players set #go " + i.goObjective() + " 1");
    }

    public static void stop(AdminIslands.Island i) {
        if (!i.stopCommand().isEmpty()) AdminCommandQueue.run(i.stopCommand());
    }

    /** Recharge l'île, repose ses declencheurs et relance ses blocs en boucle. */
    public static void repair(AdminIslands.Island... list) {
        Set<String> chunks = new LinkedHashSet<>();
        for (AdminIslands.Island i : list) {
            for (int[] p : i.repeating()) chunks.add((p[0] >> 4) * 16 + " " + (p[2] >> 4) * 16);
            for (String t : i.triggers()) {
                String[] w = t.split(" ");
                chunks.add((Integer.parseInt(w[1]) >> 4) * 16 + " " + (Integer.parseInt(w[3]) >> 4) * 16);
            }
        }
        for (String c : chunks) AdminCommandQueue.run("forceload add " + c);
        int d = 60;
        for (AdminIslands.Island i : list) {
            for (String t : i.triggers()) AdminCommandQueue.later(d, t);
            for (int[] p : i.repeating()) {
                String pos = p[0] + " " + p[1] + " " + p[2];
                AdminCommandQueue.later(d, "data merge block " + pos + " {auto:0b}");
                AdminCommandQueue.later(d, "data merge block " + pos + " {auto:1b}");
            }
        }
        AdminCommandQueue.later(d + 1, "tellraw " + me() + " {\"text\":\"[REBIRTH ADMIN] Réparation envoyée.\",\"color\":\"green\"}");
        for (String c : chunks) AdminCommandQueue.later(d + 40, "forceload remove " + c);
    }

    // ---------------------------------------------------------------- serveur
    public static void repairAll() {
        AdminCommandQueue.run("forceload add 0 80");
        AdminCommandQueue.later(40, "data merge block 0 22 89 {auto:0b}");
        AdminCommandQueue.later(40, "data merge block 0 22 89 {auto:1b}");
        repair(AdminIslands.ALL);
    }

    public static void spawn() { AdminCommandQueue.run("tp @s -0.5 77 86.5 180 0"); }
    public static void returnAll() { pulse(RETURN_Z); }
    public static void giveBook() { AdminCommandQueue.run("tag @s add rb_admin"); pulse(BOOK_Z); }
    public static void surpriseNow() { AdminCommandQueue.run("scoreboard players set #now sur 1"); }
    public static void surprises(boolean on) { AdminCommandQueue.run("scoreboard players set #on sur " + (on ? 1 : 0)); }
    public static void nextChallenge() { AdminCommandQueue.run("scoreboard players set #next df 1"); }
    public static void pointsTab(boolean on) { AdminCommandQueue.run(on ? "scoreboard objectives setdisplay list evpts" : "scoreboard objectives setdisplay list"); }

    public static void ranking() {
        AdminCommandQueue.run("execute as @a run tellraw " + me() + " [\"\",{\"text\":\"★ \",\"color\":\"gold\"},{\"selector\":\"@s\"},{\"text\":\" : \"},{\"score\":{\"name\":\"@s\",\"objective\":\"evpts\"},\"color\":\"gold\"},{\"text\":\" pts\"}]");
    }

    public static void whoIsWhere() {
        AdminCommandQueue.run("tellraw " + me() + " {\"text\":\"Joueurs sur une île (numéro de l'île) :\",\"color\":\"light_purple\"}");
        AdminCommandQueue.run("execute as @a[tag=ev_here] run tellraw " + me() + " [\"\",{\"selector\":\"@s\"},{\"text\":\" → île \"},{\"score\":{\"name\":\"@s\",\"objective\":\"evisle\"},\"color\":\"gold\"}]");
    }

    public static void gamemode(String mode) { AdminCommandQueue.run("gamemode " + mode); }
    public static void day() { AdminCommandQueue.run("time set day"); }
    public static void night() { AdminCommandQueue.run("time set night"); }
    public static void clearWeather() { AdminCommandQueue.run("weather clear"); }
    public static void healAll() { AdminCommandQueue.run("effect give @a minecraft:instant_health 1 4 true"); AdminCommandQueue.run("effect give @a minecraft:saturation 1 4 true"); }
}
