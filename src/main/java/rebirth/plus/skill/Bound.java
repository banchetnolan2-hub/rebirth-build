package rebirth.plus.skill;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import rebirth.plus.data.PlayerData;
import rebirth.plus.server.Logic;

import java.util.UUID;
import java.util.function.Supplier;

/** Objets des arbres lies a leur proprietaire : inutilisables par les autres, invendables, recuperables 1 fois par heure. */
public final class Bound {
    private Bound() {}

    public static final long RECOVER_MS = 3_600_000L;

    public static ItemStack make(ServerPlayer p, ItemStack s, String node) {
        CompoundTag t = s.getOrCreateTag();
        t.putUUID("rb_owner", p.getUUID());
        t.putString("rb_oname", p.getGameProfile().getName());
        t.putString("rb_node", node);
        return s;
    }

    public static void give(ServerPlayer p, ItemStack s, String node) {
        make(p, s, node);
        if (!p.getInventory().add(s)) p.drop(s, false);
    }

    public static boolean isBound(ItemStack s) { return !s.isEmpty() && s.hasTag() && s.getTag().hasUUID("rb_owner"); }

    public static UUID owner(ItemStack s) { return isBound(s) ? s.getTag().getUUID("rb_owner") : null; }

    public static boolean canUse(Player p, ItemStack s) { return !isBound(s) || p.getUUID().equals(owner(s)); }

    /** l'objet du noeud est-il encore chez le joueur (inventaire, armure, Ender chest) ? */
    public static boolean holds(ServerPlayer p, String node) {
        for (ItemStack s : p.getInventory().items) if (mine(p, s, node)) return true;
        for (ItemStack s : p.getInventory().armor) if (mine(p, s, node)) return true;
        for (ItemStack s : p.getInventory().offhand) if (mine(p, s, node)) return true;
        for (int i = 0; i < p.getEnderChestInventory().getContainerSize(); i++) if (mine(p, p.getEnderChestInventory().getItem(i), node)) return true;
        return false;
    }

    private static boolean mine(ServerPlayer p, ItemStack s, String node) {
        return isBound(s) && p.getUUID().equals(owner(s)) && node.equals(s.getTag().getString("rb_node"));
    }

    /** null si l'objet est redonne, sinon la raison du refus */
    public static String recover(ServerPlayer p, String node) {
        Supplier<ItemStack> make = rebirth.plus.wild.ExploGear.ITEM_OF.get(node);
        if (make == null || !rebirth.plus.wild.ExploGear.recoverable(node)) return "Rien à récupérer";
        String tree = SkillTree.EXPLO.containsKey(node) ? "explo" : "nature";
        if (!Skills.has(p, tree, node)) return "Pas débloqué";
        if (holds(p, node)) return "Tu l'as déjà (inventaire ou Ender chest)";
        PlayerData d = Logic.pd(p);
        CompoundTag rec = Skills.tag(d).getCompound("rec");
        long now = System.currentTimeMillis();
        long last = rec.getLong(node);
        if (last > 0 && now - last < RECOVER_MS) return "Encore " + Math.max(1, (RECOVER_MS - (now - last)) / 60_000) + " min d'attente";
        rec.putLong(node, now);
        Skills.tag(d).put("rec", rec);
        Logic.dirty();
        give(p, make.get(), node);
        return null;
    }
}
