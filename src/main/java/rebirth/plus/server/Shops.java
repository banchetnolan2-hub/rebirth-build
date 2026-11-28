package rebirth.plus.server;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import rebirth.plus.Catalog;
import rebirth.plus.Wild;
import rebirth.plus.data.PlayerData;
import rebirth.plus.net.Net;

/** Boutiques Explo et Nature : seulement des objets speciaux, de la deco, du loisir et des cosmetiques. */
public final class Shops {
    private Shops() {}

    static boolean open(String shop) {
        CompoundTag s = Logic.data().settings;
        String k = "shop_" + shop;
        return !s.contains(k) || s.getInt(k) != 0;
    }

    static void buy(ServerPlayer p, String id) {
        Wild.Offer o = Wild.OFFERS.get(id);
        if (o == null || (o.kind().equals("cosmetic") && !Catalog.COSMETICS_ON)) return;
        if (!open(o.shop())) { Logic.notify(p, "toast", "Boutique fermée", "L'admin a fermé la boutique pour l'instant", 0xFF5A5A, "✖"); return; }
        PlayerData d = Logic.pd(p);
        if (owned(d, o)) return;
        String cur = Wild.currency(o.shop());
        if (o.kind().equals("item") && !BuiltInRegistries.ITEM.containsKey(new ResourceLocation(o.ref()))) return;
        if (Wallet.get(p, cur) < o.price()) { Logic.notify(p, "toast", "Pas assez de " + Wallet.name(cur), "Il te faut " + o.price() + " " + Wallet.symbol(cur), 0xFF5A5A, "✖"); return; }
        Wallet.add(p, cur, -o.price(), "Achat : " + o.name(), false);
        switch (o.kind()) {
            case "title" -> d.titles.add(o.ref());
            case "cosmetic" -> d.owned.add(o.ref());
            case "treasure" -> { ItemStack s = rebirth.plus.wild.TreasureMap.of(Integer.parseInt(o.ref())); if (!p.getInventory().add(s)) p.drop(s, false); }
            default -> {
                var item = BuiltInRegistries.ITEM.getOptional(new ResourceLocation(o.ref())).orElse(null);
                if (item != null) {
                    ItemStack s = new ItemStack(item, o.count());
                    if (!p.getInventory().add(s)) p.drop(s, false);
                    StyleServer.paint(p);
                }
            }
        }
        Logic.dirty();
        Logic.notify(p, "toast", "Achat réussi", o.name() + "  (-" + o.price() + " " + Wallet.symbol(cur) + ")", Wallet.color(cur), Wallet.symbol(cur));
        Logic.syncMe(p);
        send(p);
    }

    static boolean owned(PlayerData d, Wild.Offer o) {
        return switch (o.kind()) {
            case "title" -> d.titles.contains(o.ref());
            case "cosmetic" -> d.owned.contains(o.ref());
            default -> false;
        };
    }

    static void send(ServerPlayer p) {
        PlayerData d = Logic.pd(p);
        CompoundTag t = new CompoundTag();
        ListTag owned = new ListTag();
        for (Wild.Offer o : Wild.OFFERS.values()) if (owned(d, o)) owned.add(net.minecraft.nbt.StringTag.valueOf(o.id()));
        t.put("owned", owned);
        t.putBoolean("explo_open", open("explo"));
        t.putBoolean("nature_open", open("nature"));
        t.putLong("explo", d.explo);
        t.putLong("nature", d.nature);
        t.putLong("coins", d.coins);
        Net.to(p, new Net.Sync("shops", t));
    }
}
