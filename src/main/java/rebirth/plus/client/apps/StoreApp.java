package rebirth.plus.client.apps;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import rebirth.plus.Styles;
import rebirth.plus.client.ClientState;
import rebirth.plus.client.ClientStyle;
import rebirth.plus.client.Draw;
import rebirth.plus.client.Toasts;

import java.util.*;

/** App Store : toutes les applis s'installent ici (gratuites ; les jeux s'achetent dans le Store de jeux du PC). */
final class StoreApp {
    private StoreApp() {}

    static void render(AppView v, GuiGraphics g) {
        String dev = v.styleDev;
        CompoundTag st = ClientStyle.of(dev);
        Map<String, String> all = Styles.APPS.getOrDefault(dev, Map.of());
        List<String> ids = new ArrayList<>(all.keySet());
        ids.removeIf(id -> Styles.SYSTEM_APPS.contains(id) || id.startsWith("a_"));
        ids.sort(Comparator.comparing(id -> all.getOrDefault(id, id).toLowerCase(Locale.ROOT)));
        int top = v.cy, bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        Draw.roundGradient(g, v.cx, y, v.cw, 30, 9, 0xFF2563EB, 0xFF1E3A8A);
        g.drawString(v.font, "⬇ Store", v.cx + 8, y + 5, 0xFFFFFFFF, true);
        int count = 0;
        for (String id : ids) if (Styles.installed(st, id)) count++;
        Draw.text(g, v.font, count + " / " + ids.size() + " applis installées • tout est gratuit", v.cx + 8, y + 18, 0xCCFFFFFF, 0.7f, false);
        y += 36;
        if (dev.equals("pc")) {
            Draw.text(g, v.font, "Les jeux s'achètent dans l'appli « Store de jeux ».", v.cx + 2, y, v.DIM, 0.7f, false);
            y += 11;
        }
        int cols = v.wide ? 2 : 1, cw = (v.cw - 4 * (cols - 1)) / cols, rh = v.wide ? 26 : 30;
        for (int i = 0; i < ids.size(); i++) {
            String id = ids.get(i);
            boolean inst = Styles.installed(st, id);
            int x = v.cx + (i % cols) * (cw + 4), yy = y + (i / cols) * rh;
            if (yy + rh > top && yy < bottom) {
                Draw.round(g, x, yy, cw, rh - 3, 7, v.CARD);
                AppView.App a = AppView.app(id);
                if (a.id().equals(id)) AppView.icon(g, v.font, a, x + 4, yy + 4, 17);
                else {
                    Draw.round(g, x + 4, yy + 4, 17, 17, 5, color(id));
                    Draw.centered(g, v.font, all.getOrDefault(id, id).substring(0, 1), x + 12, yy + 9, 0xFFFFFFFF, 0.8f, false);
                }
                String name = all.getOrDefault(id, id);
                int bx, by, bw = 58;
                if (v.wide) { g.drawString(v.font, Draw.cut(v.font, name, cw - 92), x + 26, yy + 8, v.TXT, false); bx = x + cw - 64; by = yy + 5; }
                else { Draw.text(g, v.font, Draw.cut(v.font, name, Math.round((cw - 30) / 0.8f)), x + 25, yy + 3, v.TXT, 0.8f, false); bx = x + 25; by = yy + 13; bw = Math.min(70, cw - 30); }
                if (yy >= top && yy + rh - 3 <= bottom) {
                    if (inst) v.soft(g, bx, by, bw, 12, "Désinstaller", () -> set(v, dev, id, false));
                    else v.button(g, bx, by, bw, 12, "Installer", 0xFF2563EB, () -> set(v, dev, id, true));
                }
            }
        }
        y += ((ids.size() + cols - 1) / cols) * rh + 4;
        v.endScroll(g, y, top, bottom);
    }

    private static int color(String id) {
        int h = id.hashCode();
        return 0xFF000000 | Draw.mix(0xFF000000 | (h & 0xFFFFFF), 0xFF334155, 0.35f);
    }

    private static void set(AppView v, String dev, String id, boolean on) {
        if (on && dev.equals("phone") && ClientState.net() == 0) {
            Toasts.push("toast", "Pas de réseau", "Impossible de télécharger l'appli", 0xFF5A6E, "✖");
            return;
        }
        CompoundTag s = ClientStyle.of(dev).copy();
        List<String> l = new ArrayList<>(Styles.strings(s, "inst"));
        l.remove(id);
        if (on) l.add(id);
        s.put("inst", AppView.strList(l));
        ClientStyle.save(dev, s);
        Toasts.push("toast", on ? "Appli installée" : "Appli désinstallée", Styles.APPS.getOrDefault(dev, Map.of()).getOrDefault(id, id), on ? 0x8BE36B : 0xB8B0D0, on ? "⬇" : "✖");
        v.click();
    }
}
