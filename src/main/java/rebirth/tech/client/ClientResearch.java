package rebirth.tech.client;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import rebirth.tech.net.TNet;

import java.util.HashSet;
import java.util.Set;

public final class ClientResearch {
    public static double points = 0;
    public static final Set<String> done = new HashSet<>(Set.of("electricity"));

    private ClientResearch() {}

    public static void onSync(CompoundTag t) {
        points = t.getDouble("points");
        done.clear();
        ListTag l = t.getList("done", Tag.TAG_STRING);
        for (int i = 0; i < l.size(); i++) done.add(l.getString(i));
    }

    /** ouvre l'arbre ; en le fermant on revient sur "back" (tablette ou PC) */
    public static void openTreeFrom(net.minecraft.client.gui.screens.Screen back) {
        TNet.server(new TNet.Req(""));
        Minecraft.getInstance().setScreen(new ResearchScreen(back));
    }

    public static void openTree() {
        TNet.server(new TNet.Req(""));
        Minecraft.getInstance().setScreen(new ResearchScreen());
    }
}
