package rebirth.plus.client.apps;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import rebirth.plus.client.ClientHooks;
import rebirth.plus.client.ClientState;
import rebirth.plus.client.Draw;
import rebirth.plus.client.WearClient;
import rebirth.plus.server.Wardrobe;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Appli Cosmetiques : boutique des chapeaux (Simple Hats) et tenues REBIRTH, avec essayage sur ton skin en 3D. */
final class CosmeticsApp {
    private CosmeticsApp() {}

    static List<Item> items;
    static String selected = null;

    static void render(AppView v, GuiGraphics g) {
        if (items == null) {
            items = Wardrobe.catalog();
            items.sort(Comparator.comparingInt(Wardrobe::price).thenComparing(i -> i.getDescription().getString()));
        }
        Set<String> owned = new HashSet<>();
        for (var t : ClientState.me.getList("cosm", 8)) owned.add(t.getAsString());
        String[][] tabs = {{"", "Chapeaux"}, {"outfit", "Tenues"}};
        int tw = (v.cw - 3) / 2;
        for (int i = 0; i < 2; i++) { String id = tabs[i][0]; v.chip(g, v.cx + i * (tw + 3), v.cy, tw, tabs[i][1], v.tab.equals(id), () -> { v.tab = id; v.scroll = 0; selected = null; WearClient.preview = null; v.click(); }); }
        int top = v.cy + 18;
        Minecraft mc = Minecraft.getInstance();
        // apercu 3D (essayage)
        int pw = v.wide ? 100 : v.cw, ph = v.wide ? v.ch - 18 : 78;
        Draw.roundGradient(g, v.cx, top, pw, ph, 8, Draw.mix(0xFFDB2777, v.BG, 0.6f), Draw.mix(0xFFDB2777, v.BG, 0.9f));
        if (mc.player != null) {
            int sc = v.wide ? 42 : 30, ex = v.cx + pw / 2, ey = top + ph - 6;
            net.minecraft.client.gui.screens.inventory.InventoryScreen.renderEntityInInventoryFollowsMouse(g, ex, ey, sc, ex - v.mouseX, ey - sc * 2 - v.mouseY, mc.player);
        }
        Draw.text(g, v.font, selected == null ? "Clique un objet pour l'essayer" : "Essayage", v.cx + 5, top + 4, v.TXT, 0.65f, false);
        int lx = v.wide ? v.cx + pw + 6 : v.cx, lw = v.wide ? v.cw - pw - 6 : v.cw, lt = v.wide ? top : top + ph + 4, bottom = v.cy + v.ch;
        int y = v.beginScroll(g, lt, bottom);
        long coins = ClientState.me.getLong("coins");
        int k = 0;
        for (Item it : items) {
            boolean hat = Wardrobe.fits("head", new ItemStack(it));
            if (hat != v.tab.isEmpty()) continue;
            String id = BuiltInRegistries.ITEM.getKey(it).toString();
            ItemStack s = new ItemStack(it);
            boolean own = owned.contains(id), sel = id.equals(selected);
            int price = Wardrobe.price(it);
            Draw.round(g, lx, y, lw, 26, 7, sel ? Draw.mix(0xFFDB2777, v.CARD, 0.6f) : v.CARD);
            g.renderItem(s, lx + 4, y + 5);
            g.drawString(v.font, Draw.cut(v.font, s.getHoverName().getString(), lw - 96), lx + 25, y + 4, v.TXT, false);
            Draw.text(g, v.font, own ? "Dans ta collection" : AppView.fmt(price) + " ◎", lx + 25, y + 15, own ? 0xFF22C55E : 0xFFFACC15, 0.7f, false);
            if (y >= lt && y + 26 <= bottom) {
                v.hit(lx, y, lw - 60, 26, () -> {
                    selected = id;
                    String slot = Wardrobe.slotOf(s);
                    CompoundTag pv = new CompoundTag();
                    if (slot != null) pv.put(slot, s.save(new CompoundTag()));
                    WearClient.preview = pv;
                    v.click();
                });
                if (!own) v.button(g, lx + lw - 56, y + 6, 52, 14, "Acheter", coins >= price ? 0xFFDB2777 : 0xFF5A5A66, () -> {
                    CompoundTag t = new CompoundTag(); t.putString("id", id); ClientHooks.action("cosm_buy", t); v.click();
                });
            }
            y += 29; k++;
        }
        if (k == 0) Draw.wrap(g, v.font, v.tab.isEmpty() ? "Aucun chapeau : le mod Simple Hats n'est pas installé." : "Aucune tenue.", lx + 2, y, lw - 4, v.DIM, 3);
        v.endScroll(g, y + (k == 0 ? 30 : 0), lt, bottom);
    }
}
