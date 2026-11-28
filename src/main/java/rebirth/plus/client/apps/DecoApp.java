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
import rebirth.plus.server.Deco;

import java.util.*;

/** Boutique Deco : meubles et deco des mods (Macaw's, Handcrafted, Another Furniture), en pieces. */
final class DecoApp {
    private DecoApp() {}

    private static Map<String, List<Item>> byMod;

    private static Map<String, List<Item>> items() {
        if (byMod == null) {
            byMod = new LinkedHashMap<>();
            for (String m : Deco.MODS) byMod.put(m, new ArrayList<>());
            for (Item it : BuiltInRegistries.ITEM) {
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(it);
                if (Deco.sold(id)) byMod.get(id.getNamespace()).add(it);
            }
            byMod.values().removeIf(List::isEmpty);
            for (List<Item> l : byMod.values()) l.sort(Comparator.comparing(i -> i.getDescription().getString()));
        }
        return byMod;
    }

    static void render(AppView v, GuiGraphics g) {
        Map<String, List<Item>> all = items();
        long coins = ClientState.me.getLong("coins");
        Draw.roundGradient(g, v.cx, v.cy, v.cw, 22, 8, 0xFFB45309, 0xFF451A03);
        g.drawString(v.font, "Boutique Déco  •  ◎ " + AppView.fmt(coins), v.cx + 8, v.cy + 7, 0xFFFFFFFF, true);
        if (all.isEmpty()) { Draw.wrap(g, v.font, "Aucun mod de déco installé (Macaw's, Handcrafted, Another Furniture).", v.cx + 4, v.cy + 30, v.cw - 8, v.DIM, 3); return; }
        List<String> mods = new ArrayList<>(all.keySet());
        if (!mods.contains(v.tab)) v.tab = mods.get(0);
        // categories (defilent sur 2 lignes si besoin)
        int y = v.cy + 26, x = v.cx;
        for (String m : mods) {
            String label = Deco.NAMES.getOrDefault(m, m);
            int w = Math.min(v.cw, v.font.width(label) + 10);
            if (x + w > v.cx + v.cw) { x = v.cx; y += 16; }
            String mm = m;
            v.chip(g, x, y, w, label, v.tab.equals(m), () -> { v.tab = mm; v.scroll = 0; v.click(); });
            x += w + 3;
        }
        y += 17;
        // recherche
        Draw.round(g, v.cx, y, v.cw, 13, 5, v.CARD2);
        var box = v.box("deco", v.cx + 5, y + 3, v.cw - 10, 30, "Rechercher…", () -> {});
        String q = box.getValue().toLowerCase(Locale.ROOT).trim();
        y += 16;
        List<Item> list = new ArrayList<>();
        for (Item it : q.isEmpty() ? all.get(v.tab) : all.values().stream().flatMap(List::stream).toList())
            if (q.isEmpty() || it.getDescription().getString().toLowerCase(Locale.ROOT).contains(q)) list.add(it);
        int top = y, bottom = v.cy + v.ch;
        int sy = v.beginScroll(g, top, bottom);
        int cols = Math.max(2, v.cw / 70), iw = (v.cw - 3 * (cols - 1)) / cols, ih = 44;
        for (int i = 0; i < list.size(); i++) {
            Item it = list.get(i);
            int xx = v.cx + (i % cols) * (iw + 3), yy = sy + (i / cols) * (ih + 3);
            if (yy + ih < top || yy > bottom) continue;
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(it);
            int price = Deco.price(id);
            Draw.round(g, xx, yy, iw, ih, 6, v.CARD);
            g.renderItem(new ItemStack(it), xx + 3, yy + 3);
            Draw.text(g, v.font, Draw.cut(v.font, it.getDescription().getString(), Math.round((iw - 24) / 0.6f)), xx + 21, yy + 4, v.TXT, 0.6f, false);
            Draw.text(g, v.font, price + " ◎", xx + 21, yy + 12, 0xFFFACC15, 0.65f, false);
            if (yy >= top && yy + ih <= bottom) {
                int bw = (iw - 9) / 2;
                v.button(g, xx + 3, yy + ih - 15, bw, 12, "×1", coins >= price ? 0xFFB45309 : 0xFF5A5A66, () -> buy(v, id, 1));
                v.button(g, xx + 6 + bw, yy + ih - 15, bw, 12, "×8", coins >= price * 8L ? 0xFFB45309 : 0xFF5A5A66, () -> buy(v, id, 8));
            }
        }
        v.endScroll(g, sy + ((list.size() + cols - 1) / cols) * (ih + 3), top, bottom);
    }

    private static void buy(AppView v, ResourceLocation id, int n) {
        CompoundTag t = new CompoundTag();
        t.putString("id", id.toString()); t.putInt("n", n);
        ClientHooks.action("deco_buy", t);
        v.click();
    }
}
