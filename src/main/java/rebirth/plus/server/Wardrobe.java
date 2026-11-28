package rebirth.plus.server;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.ItemStack;
import rebirth.plus.data.PlayerData;
import rebirth.plus.wear.Outfits;

/**
 * v4.1 Garde-robe : on range dans la garde-robe un chapeau (Simple Hats) et des tenues REBIRTH.
 * Ils sont portes PAR-DESSUS l'armure (l'armure est cachee dessous, cote rendu uniquement : elle protege toujours).
 * Les objets ranges quittent l'inventaire ; on les recupere avec « Retirer ».
 */
public final class Wardrobe {
    private Wardrobe() {}

    public static final String[] SLOTS = {"head", "chest", "legs", "feet"};

    /** ce qui peut aller dans un emplacement */
    public static boolean fits(String slot, ItemStack s) {
        if (s.isEmpty()) return false;
        if (slot.equals("head")) {
            var k = BuiltInRegistries.ITEM.getKey(s.getItem());
            return k.getNamespace().equals("simplehats") && !k.getPath().contains("hatbag") && !k.getPath().contains("scrap");
        }
        if (s.getItem() instanceof Outfits.Piece pc) {
            return switch (pc.getType()) {
                case CHESTPLATE -> slot.equals("chest");
                case LEGGINGS -> slot.equals("legs");
                case BOOTS -> slot.equals("feet");
                default -> false;
            };
        }
        return false;
    }

    // ------------------------------------------------------------------ v5.1 : collection + boutique Cosmetiques
    /** tous les cosmetiques vendus : chapeaux Simple Hats (hors sacs) + tenues REBIRTH */
    public static java.util.List<net.minecraft.world.item.Item> catalog() {
        java.util.List<net.minecraft.world.item.Item> l = new java.util.ArrayList<>();
        for (var it : BuiltInRegistries.ITEM) {
            ItemStack s = new ItemStack(it);
            if (fits("head", s) || it instanceof Outfits.Piece) l.add(it);
        }
        return l;
    }

    public static int price(net.minecraft.world.item.Item it) {
        if (it instanceof Outfits.Piece pc) return switch (pc.getType()) { case CHESTPLATE -> 150; case LEGGINGS -> 120; default -> 100; };
        return switch (new ItemStack(it).getRarity()) { case UNCOMMON -> 600; case RARE -> 1200; case EPIC -> 2500; default -> 300; };
    }

    public static String slotOf(ItemStack s) {
        for (String sl : SLOTS) if (fits(sl, s)) return sl;
        return null;
    }

    static boolean owns(PlayerData d, String id) {
        for (var t : d.cosm) if (t.getAsString().equals(id)) return true;
        return false;
    }

    static void own(PlayerData d, String id) { if (!owns(d, id)) d.cosm.add(net.minecraft.nbt.StringTag.valueOf(id)); }

    /** ancien systeme : ce qui etait porte (objet consomme) rejoint la collection */
    static void migrate(PlayerData d) {
        for (String sl : SLOTS) if (d.wear.contains(sl)) {
            ItemStack s = ItemStack.of(d.wear.getCompound(sl));
            if (!s.isEmpty()) own(d, BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
        }
    }

    static void cosm(ServerPlayer p, PlayerData d, String action, CompoundTag a) {
        migrate(d);
        switch (action) {
            case "cosm_buy" -> {
                var id = net.minecraft.resources.ResourceLocation.tryParse(a.getString("id"));
                if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return;
                var it = BuiltInRegistries.ITEM.get(id);
                if (!catalog().contains(it)) return;
                if (owns(d, id.toString())) { Logic.notify(p, "toast", "Déjà à toi", "Il est dans ta Garde-robe", 0xFF6FB5, "✦"); return; }
                int cost = price(it);
                if (d.coins < cost) { Logic.notify(p, "toast", "Pas assez de pièces", "Il te faut " + Logic.coins(cost), 0xFF5A5A, "✖"); return; }
                d.coins -= cost;
                d.addBank("-" + cost + "  Cosmétiques : " + new ItemStack(it).getHoverName().getString());
                own(d, id.toString());
                Logic.notify(p, "big", "Nouveau cosmétique !", new ItemStack(it).getHoverName().getString() + " — porte-le depuis la Garde-robe", 0xFF6FB5, "✦");
            }
            case "cosm_add" -> {
                int inv = a.getInt("inv");
                if (inv < 0 || inv >= p.getInventory().getContainerSize()) return;
                ItemStack s = p.getInventory().getItem(inv);
                if (slotOf(s) == null) return;
                String id = BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
                if (owns(d, id)) { Logic.notify(p, "toast", "Déjà dans ta collection", s.getHoverName().getString(), 0xFF6FB5, "✦"); return; }
                own(d, id);
                s.shrink(1);
                p.getInventory().setChanged();
                Logic.notify(p, "toast", "Ajouté à ta collection", s.getHoverName().getString(), 0xFF6FB5, "✦");
            }
            case "wear_c" -> {
                String slot = a.getString("slot"), id = a.getString("id");
                var rl = net.minecraft.resources.ResourceLocation.tryParse(id);
                if (rl == null || !owns(d, id) || !BuiltInRegistries.ITEM.containsKey(rl)) return;
                ItemStack s = new ItemStack(BuiltInRegistries.ITEM.get(rl));
                if (!fits(slot, s)) return;
                // on garde la couleur choisie pour ce meme objet
                if (d.wear.contains(slot)) {
                    ItemStack old = ItemStack.of(d.wear.getCompound(slot));
                    if (old.is(s.getItem()) && old.getItem() instanceof DyeableLeatherItem dy && dy.hasCustomColor(old)) ((DyeableLeatherItem) s.getItem()).setColor(s, dy.getColor(old));
                }
                d.wear.put(slot, s.save(new CompoundTag()));
            }
            case "unwear" -> d.wear.remove(a.getString("slot"));
            default -> {}
        }
        Logic.dirty();
        Logic.syncMe(p);
        Logic.broadcastWorld();
    }

    static void handle(ServerPlayer p, PlayerData d, String action, CompoundTag a) {
        if (action.equals("unwear")) { cosm(p, d, action, a); return; }
        String slot = a.getString("slot");
        if (!java.util.Arrays.asList(SLOTS).contains(slot)) return;
        switch (action) {
            case "wear" -> {
                int inv = a.getInt("inv");
                if (inv < 0 || inv >= p.getInventory().getContainerSize()) return;
                ItemStack s = p.getInventory().getItem(inv);
                if (!fits(slot, s)) return;
                ItemStack one = s.split(1);
                p.getInventory().setChanged();
                giveBack(p, d, slot);
                d.wear.put(slot, one.save(new CompoundTag()));
            }
            case "unwear" -> giveBack(p, d, slot);
            case "wear_color" -> {
                if (!d.wear.contains(slot)) return;
                ItemStack s = ItemStack.of(d.wear.getCompound(slot));
                if (!(s.getItem() instanceof DyeableLeatherItem dy)) return;
                int c = a.getInt("color") & 0xFFFFFF;
                if (a.getBoolean("reset")) dy.clearColor(s); else dy.setColor(s, c);
                d.wear.put(slot, s.save(new CompoundTag()));
            }
            default -> { return; }
        }
        Logic.dirty();
        Logic.syncMe(p);
        Logic.broadcastWorld();
    }

    private static void giveBack(ServerPlayer p, PlayerData d, String slot) {
        if (!d.wear.contains(slot)) return;
        ItemStack old = ItemStack.of(d.wear.getCompound(slot));
        d.wear.remove(slot);
        if (!old.isEmpty() && !p.getInventory().add(old)) p.drop(old, false);
    }
}
