package rebirth.plus.client.apps;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import rebirth.plus.client.ClientHooks;
import rebirth.plus.client.ClientState;
import rebirth.plus.client.Draw;
import rebirth.plus.server.Garage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Appli Garage : bateaux et avions, achetes en pieces. */
final class GarageApp {
    private GarageApp() {}

    private static List<Item> items;

    static void render(AppView v, GuiGraphics g) {
        if (items == null) {
            items = new ArrayList<>();
            for (Item it : BuiltInRegistries.ITEM) if (Garage.vehicle(BuiltInRegistries.ITEM.getKey(it))) items.add(it);
            items.sort(Comparator.comparingInt((Item it) -> Garage.price(BuiltInRegistries.ITEM.getKey(it))).thenComparing(it -> it.getDescription().getString()));
        }
        long coins = ClientState.me.getLong("coins");
        Draw.roundGradient(g, v.cx, v.cy, v.cw, 24, 8, 0xFF0EA5E9, 0xFF075985);
        g.drawString(v.font, "Garage  •  ◎ " + AppView.fmt(coins), v.cx + 8, v.cy + 8, 0xFFFFFFFF, true);
        int top = v.cy + 28, bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        if (items.isEmpty()) Draw.wrap(g, v.font, "Aucun mod de véhicules installé (Small Ships, Simple Planes, Immersive Aircraft).", v.cx + 2, y + 2, v.cw - 4, v.DIM, 4);
        String last = "";
        for (Item it : items) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(it);
            if (!id.getNamespace().equals(last)) {
                last = id.getNamespace();
                Draw.text(g, v.font, Garage.NAMES.getOrDefault(last, last).toUpperCase(), v.cx + 2, y + 2, v.DIM, 0.7f, false);
                y += 12;
            }
            int price = Garage.price(id);
            Draw.round(g, v.cx, y, v.cw, 28, 7, v.CARD);
            Draw.round(g, v.cx + 4, y + 4, 20, 20, 5, v.BG);
            g.renderItem(new ItemStack(it), v.cx + 6, y + 6);
            g.drawString(v.font, Draw.cut(v.font, it.getDescription().getString(), v.cw - 110), v.cx + 29, y + 5, v.TXT, false);
            Draw.text(g, v.font, AppView.fmt(price) + " ◎", v.cx + 29, y + 17, 0xFFFACC15, 0.75f, false);
            if (y >= top && y + 28 <= bottom) v.button(g, v.cx + v.cw - 56, y + 7, 52, 14, "Acheter", coins >= price ? 0xFF0EA5E9 : 0xFF5A5A66, () -> {
                CompoundTag t = new CompoundTag(); t.putString("id", id.toString()); ClientHooks.action("garage_buy", t); v.click();
            });
            y += 31;
        }
        v.endScroll(g, y, top, bottom);
    }
}
