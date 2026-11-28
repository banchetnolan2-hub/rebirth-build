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
import rebirth.plus.server.Materials;

import java.util.*;

/** Appli Materiaux : tous les blocs de construction (jeu + mods), payes en pieces, livres dans l'inventaire. */
final class MaterialsApp {
    private MaterialsApp() {}

    private static Map<String, List<Item>> byCat;

    private static Map<String, List<Item>> items() {
        if (byCat == null) {
            byCat = new LinkedHashMap<>();
            for (String c : Materials.CATS) byCat.put(c, new ArrayList<>());
            for (Item it : BuiltInRegistries.ITEM) {
                if (!Materials.sold(it)) continue;
                byCat.get(Materials.category(BuiltInRegistries.ITEM.getKey(it))).add(it);
            }
            byCat.values().removeIf(List::isEmpty);
            for (List<Item> l : byCat.values()) l.sort(Comparator.comparing(i -> i.getDescription().getString()));
        }
        return byCat;
    }

    static void render(AppView v, GuiGraphics g) {
        Map<String, List<Item>> all = items();
        long coins = ClientState.me.getLong("coins");
        Draw.roundGradient(g, v.cx, v.cy, v.cw, 22, 8, 0xFF0F766E, 0xFF042F2E);
        g.drawString(v.font, "▦ Matériaux  •  ◎ " + AppView.fmt(coins), v.cx + 8, v.cy + 7, 0xFFFFFFFF, true);
        if (all.isEmpty()) return;
        List<String> cats = new ArrayList<>(all.keySet());
        if (!cats.contains(v.tab)) v.tab = cats.get(0);
        int y = v.cy + 26, x = v.cx;
        for (String c : cats) {
            String label = c + " " + all.get(c).size();
            int w = Math.min(v.cw, v.font.width(label) + 10);
            if (x + w > v.cx + v.cw) { x = v.cx; y += 16; }
            String cc = c;
            v.chip(g, x, y, w, label, v.tab.equals(c), () -> { v.tab = cc; v.scroll = 0; v.click(); });
            x += w + 3;
        }
        y += 17;
        Draw.round(g, v.cx, y, v.cw, 13, 5, v.CARD2);
        var box = v.box("mat", v.cx + 5, y + 3, v.cw - 10, 30, "Rechercher un bloc…", () -> {});
        String q = box.getValue().toLowerCase(Locale.ROOT).trim();
        y += 16;
        List<Item> list = new ArrayList<>();
        for (Item it : q.isEmpty() ? all.get(v.tab) : all.values().stream().flatMap(List::stream).toList())
            if (q.isEmpty() || it.getDescription().getString().toLowerCase(Locale.ROOT).contains(q)) list.add(it);
        int top = y, bottom = v.cy + v.ch;
        int sy = v.beginScroll(g, top, bottom);
        int cols = Math.max(2, v.cw / 76), iw = (v.cw - 3 * (cols - 1)) / cols, ih = 44;
        for (int i = 0; i < list.size(); i++) {
            Item it = list.get(i);
            int xx = v.cx + (i % cols) * (iw + 3), yy = sy + (i / cols) * (ih + 3);
            if (yy + ih < top || yy > bottom) continue;
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(it);
            int price = Materials.price(id);
            Draw.round(g, xx, yy, iw, ih, 6, v.CARD);
            g.renderItem(new ItemStack(it), xx + 3, yy + 3);
            Draw.text(g, v.font, Draw.cut(v.font, it.getDescription().getString(), Math.round((iw - 24) / 0.6f)), xx + 21, yy + 4, v.TXT, 0.6f, false);
            Draw.text(g, v.font, price + " ◎ / bloc", xx + 21, yy + 12, 0xFFFACC15, 0.6f, false);
            if (yy >= top && yy + ih <= bottom) {
                int bw = (iw - 12) / 3;
                v.button(g, xx + 3, yy + ih - 15, bw, 12, "×1", coins >= price ? 0xFF0F766E : 0xFF5A5A66, () -> buy(v, id, 1));
                v.button(g, xx + 6 + bw, yy + ih - 15, bw, 12, "×16", coins >= price * 16L ? 0xFF0F766E : 0xFF5A5A66, () -> buy(v, id, 16));
                v.button(g, xx + 9 + 2 * bw, yy + ih - 15, bw, 12, "×64", coins >= price * 64L ? 0xFF0F766E : 0xFF5A5A66, () -> buy(v, id, 64));
            }
        }
        v.endScroll(g, sy + ((list.size() + cols - 1) / cols) * (ih + 3), top, bottom);
    }

    private static void buy(AppView v, ResourceLocation id, int n) {
        CompoundTag t = new CompoundTag();
        t.putString("id", id.toString()); t.putInt("n", n);
        ClientHooks.action("mat_buy", t);
        v.click();
    }
}
