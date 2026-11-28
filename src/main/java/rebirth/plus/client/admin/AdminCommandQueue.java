package rebirth.plus.client.admin;

import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** File de commandes envoyees au serveur avec un delai (en ticks), 3 par tick au maximum. */
public final class AdminCommandQueue {
    private record Item(long at, String cmd) {}

    private static final List<Item> ITEMS = new ArrayList<>();
    private static long now = 0;

    private AdminCommandQueue() {}

    public static void run(String cmd) {
        later(0, cmd);
    }

    public static void later(int delayTicks, String cmd) {
        Item item = new Item(now + delayTicks, cmd.startsWith("/") ? cmd.substring(1) : cmd);
        int idx = ITEMS.size();
        while (idx > 0 && ITEMS.get(idx - 1).at() > item.at()) idx--;
        ITEMS.add(idx, item);
    }

    public static int pending() {
        return ITEMS.size();
    }

    public static void tick() {
        now++;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) {
            ITEMS.clear();
            return;
        }
        int sent = 0;
        Iterator<Item> it = ITEMS.iterator();
        while (it.hasNext() && sent < 3) {
            Item i = it.next();
            if (i.at() <= now) {
                rebirth.plus.client.ClientHooks.action("adm_cmd", "cmd", i.cmd());
                it.remove();
                sent++;
            } else {
                break; // on garde l'ordre d'envoi
            }
        }
    }
}
