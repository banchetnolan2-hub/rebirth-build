package rebirth.tech.client.os;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import rebirth.tech.net.TNet;

/** Donnees recues du serveur pour la tablette et le PC. */
public final class OsClient {
    public static CompoundTag data = new CompoundTag();
    public static long lastSync = 0;

    private OsClient() {}

    public static void onSync(CompoundTag t) {
        data = t;
        lastSync = System.currentTimeMillis();
    }

    public static void open(boolean pc) { open(pc, null); }

    public static void open(boolean pc, net.minecraft.core.BlockPos at) {
        Minecraft.getInstance().setScreen(new OsScreen(pc, at));
    }

    static void send(String action, CompoundTag args) {
        TNet.server(new TNet.OsAction(action, args == null ? new CompoundTag() : args));
    }
}
