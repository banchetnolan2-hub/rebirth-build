package rebirth.trade.client;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import rebirth.trade.net.TNet;

/** Etat de la Bourse cote client (recu du serveur toutes les 2 s pendant que l'OS est ouvert). */
public final class TradeClient {
    public static CompoundTag state = new CompoundTag();
    /** donnees des ecrans geants (toutes les 10 s, pour tout le monde) */
    public static CompoundTag feed = new CompoundTag();

    private TradeClient() {}

    public static void onSync(String kind, CompoundTag t) {
        switch (kind) {
            case "feed" -> feed = t;
            case "screencfg" -> Minecraft.getInstance().setScreen(new ScreenConfigScreen(t));
            case "open" -> {
                state = t;
                // v2 : la Bourse s'ouvre depuis le PC REBIRTH ; le distributeur de billets / terminal l'ouvrent sur le portefeuille
                if (!(Minecraft.getInstance().screen instanceof BourseScreen)) Minecraft.getInstance().setScreen(new BourseScreen(null, t.getString("app")));
            }
            default -> state = t;
        }
    }

    public static void act(String action, CompoundTag args) { TNet.server(new TNet.Act(action, args)); }

    public static void act(String action) { act(action, new CompoundTag()); }
}
