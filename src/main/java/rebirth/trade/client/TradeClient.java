package rebirth.trade.client;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import rebirth.trade.net.TNet;

/** Etat de la Bourse cote client (recu du serveur toutes les 2 s pendant que l'OS est ouvert). */
public final class TradeClient {
    public static CompoundTag state = new CompoundTag();

    private TradeClient() {}

    public static void onSync(String kind, CompoundTag t) {
        state = t;
        if (kind.equals("open")) Minecraft.getInstance().setScreen(new TradingScreen());
    }

    public static void act(String action, CompoundTag args) { TNet.server(new TNet.Act(action, args)); }

    public static void act(String action) { act(action, new CompoundTag()); }
}
