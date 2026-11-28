package rebirth.plus.client;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import rebirth.plus.RebirthPlus;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Garde-robe : pendant le rendu d'un joueur, on remplace (cote client seulement) ses pieces d'armure
 * par ce qu'il porte dans la garde-robe, puis on remet tout en place juste apres.
 * Resultat : la tenue / le chapeau s'affiche par-dessus et l'armure est cachee dessous.
 */
@Mod.EventBusSubscriber(modid = RebirthPlus.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class WearClient {
    private WearClient() {}

    /** emplacement -> indice dans Inventory.armor (0 pieds, 1 jambes, 2 torse, 3 tete) */
    private static final String[] SLOTS = {"feet", "legs", "chest", "head"};
    private static final Map<Player, ItemStack[]> SAVED = new IdentityHashMap<>();
    private static final Map<String, ItemStack> CACHE = new java.util.HashMap<>();

    /** essayage dans l'appli Cosmetiques (seulement pour son propre perso, le temps de l'appli) */
    public static CompoundTag preview = null;

    public static CompoundTag wearOf(Player p) {
        if (p == net.minecraft.client.Minecraft.getInstance().player && preview != null) {
            CompoundTag t = ClientState.me.getCompound("wear").copy();
            for (String k : preview.getAllKeys()) t.put(k, preview.get(k));
            return t;
        }
        if (p == net.minecraft.client.Minecraft.getInstance().player && ClientState.me.contains("wear")) return ClientState.me.getCompound("wear");
        CompoundTag t = ClientState.players.get(p.getUUID());
        return t == null ? new CompoundTag() : t.getCompound("wear");
    }

    static ItemStack stack(CompoundTag t) {
        String k = t.toString();
        return CACHE.computeIfAbsent(k, x -> { if (CACHE.size() > 256) CACHE.clear(); return ItemStack.of(t); });
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void pre(RenderPlayerEvent.Pre e) {
        Player p = e.getEntity();
        CompoundTag w = wearOf(p);
        if (w.isEmpty()) return;
        var armor = p.getInventory().armor;
        ItemStack[] saved = new ItemStack[4];
        boolean any = false;
        for (int i = 0; i < 4; i++) {
            if (!w.contains(SLOTS[i])) continue;
            ItemStack s = stack(w.getCompound(SLOTS[i]));
            if (s.isEmpty()) continue;
            saved[i] = armor.get(i);
            armor.set(i, s);
            any = true;
        }
        if (any) SAVED.put(p, saved);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void post(RenderPlayerEvent.Post e) { restore(e.getEntity()); }

    /** filet de securite : si un autre mod annule le rendu, on remet l'armure au tick suivant */
    @SubscribeEvent
    public static void tick(net.minecraftforge.event.TickEvent.RenderTickEvent e) {
        if (e.phase == net.minecraftforge.event.TickEvent.Phase.START && !SAVED.isEmpty())
            for (Player p : new java.util.ArrayList<>(SAVED.keySet())) restore(p);
    }

    static void restore(Player p) {
        ItemStack[] saved = SAVED.remove(p);
        if (saved == null) return;
        var armor = p.getInventory().armor;
        for (int i = 0; i < 4; i++) if (saved[i] != null) armor.set(i, saved[i]);
    }
}
