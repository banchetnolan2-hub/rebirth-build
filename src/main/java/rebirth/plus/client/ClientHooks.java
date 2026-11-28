package rebirth.plus.client;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import rebirth.plus.net.Net;

public final class ClientHooks {
    /** Ouvre l'arbre de recherche de REBIRTH TECH (rempli par ce mod s'il est installe). */
    public static Runnable OPEN_TREE = null;

    private ClientHooks() {}

    public static void openPhone() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof PhoneScreen) return;
        action("sync", "what", "me");
        mc.setScreen(new PhoneScreen());
    }

    public static void openAdminPhone() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof PhoneScreen) return;
        action("sync", "what", "me");
        mc.setScreen(new PhoneScreen(true));
    }

    public static void action(String action, CompoundTag args) { Net.server(new Net.Action(action, args)); }

    public static void action(String action, String key, String value) {
        CompoundTag t = new CompoundTag();
        t.putString(key, value);
        action(action, t);
    }
}
