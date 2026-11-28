package rebirth.plus.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Notifications animees : "big" (banniere centrale), "toast" (carte a droite), "msg" (banniere de message). */
public final class Toasts {
    private record N(String style, String title, String sub, int color, String icon, long start, long life) {}

    private static final List<N> LIST = new ArrayList<>();

    private Toasts() {}

    public static void push(String style, String title, String sub, int color, String icon) {
        long life = switch (style) { case "big" -> 5200; case "msg" -> 5500; default -> 4500; };
        if (style.equals("big")) LIST.removeIf(n -> n.style.equals("big"));
        LIST.add(new N(style, title, sub == null ? "" : sub, color, icon == null ? "✦" : icon, System.currentTimeMillis(), life));
        if (LIST.size() > 8) LIST.remove(0);
        float v = Settings.nv();
        if (v > 0.01f) {
            var snd = Minecraft.getInstance().getSoundManager();
            switch (style) {
                case "big" -> snd.play(SimpleSoundInstance.forUI(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f * v));
                case "msg" -> snd.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.9f, 1.25f * v));
                default -> snd.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), 1.6f, 0.85f * v));
            }
        }
    }

    public static void render(GuiGraphics g, int sw, int sh) {
        if (LIST.isEmpty()) return;
        Font f = Minecraft.getInstance().font;
        long now = System.currentTimeMillis();
        int toastY = 8, msgY = 6;
        g.pose().pushPose();
        g.pose().translate(0, 0, 900);
        for (Iterator<N> it = LIST.iterator(); it.hasNext(); ) {
            N n = it.next();
            long age = now - n.start;
            if (age > n.life) { it.remove(); continue; }
            float in = Math.min(1, age / 350f), out = Math.min(1, (n.life - age) / 350f);
            float vis = Math.min(in, out);
            switch (n.style) {
                case "big" -> big(g, f, n, sw, sh, age, vis);
                case "msg" -> msgY += msg(g, f, n, sw, msgY, vis) + 4;
                default -> toastY += toast(g, f, n, sw, toastY, vis) + 4;
            }
        }
        g.pose().popPose();
    }

    private static int toast(GuiGraphics g, Font f, N n, int sw, int y, float vis) {
        int w = Math.max(150, Math.min(240, Math.max(f.width(n.title), f.width(n.sub)) + 44));
        int h = 34;
        int x = sw - 8 - w + Math.round((1 - Draw.ease(vis)) * (w + 12));
        Draw.round(g, x + 2, y + 2, w, h, 7, 0x55000000);
        Draw.roundGradient(g, x, y, w, h, 7, Draw.alpha(0xF0201A2E, 1), Draw.alpha(0xF0120F1C, 1));
        Draw.round(g, x, y, 3, h, 1, Draw.opaque(n.color));
        Draw.round(g, x + 8, y + 7, 20, 20, 6, Draw.alpha(Draw.opaque(n.color), 0.25f));
        Draw.centered(g, f, n.icon, x + 18, y + 13, Draw.opaque(n.color), 1f, false);
        g.drawString(f, Draw.cut(f, n.title, w - 42), x + 34, y + 7, 0xFFFFFFFF, false);
        g.drawString(f, Draw.cut(f, n.sub, w - 42), x + 34, y + 19, 0xFFB9B4C8, false);
        return h;
    }

    private static int msg(GuiGraphics g, Font f, N n, int sw, int y, float vis) {
        int w = Math.min(260, sw - 40), h = 40;
        int x = sw / 2 - w / 2;
        int yy = y - Math.round((1 - Draw.ease(vis)) * (h + 12));
        Draw.round(g, x + 2, yy + 2, w, h, 10, 0x55000000);
        Draw.round(g, x, yy, w, h, 10, 0xF21C1C24);
        Draw.round(g, x + 8, yy + 8, 24, 24, 7, 0xFF34C759);
        Draw.centered(g, f, "✉", x + 20, yy + 16, 0xFFFFFFFF, 1f, false);
        g.drawString(f, "MESSAGES", x + 38, yy + 7, 0xFF8E8E98, false);
        g.drawString(f, "maintenant", x + w - 8 - f.width("maintenant"), yy + 7, 0xFF8E8E98, false);
        g.drawString(f, Draw.cut(f, n.title, w - 46), x + 38, yy + 18, 0xFFFFFFFF, false);
        g.drawString(f, Draw.cut(f, n.sub, w - 46), x + 38, yy + 28, 0xFFC8C8D0, false);
        return h;
    }

    private static void big(GuiGraphics g, Font f, N n, int sw, int sh, long age, float vis) {
        float pop = Draw.back(Math.min(1, age / 450f));
        float a = Math.max(0.06f, vis);
        int cx = sw / 2, cy = sh / 4;
        int w = Math.max(200, Math.max(f.width(n.title) * 2, f.width(n.sub)) + 50), h = 50;
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().scale(pop, pop, 1);
        int x = -w / 2, y = -h / 2;
        int col = Draw.opaque(n.color);
        // halo
        for (int i = 4; i >= 1; i--) Draw.round(g, x - i * 3, y - i * 3, w + i * 6, h + i * 6, 12 + i * 3, Draw.alpha(col, 0.05f * a));
        Draw.roundGradient(g, x, y, w, h, 12, Draw.alpha(0xF0221A33, a), Draw.alpha(0xF0100C18, a));
        // barre lumineuse qui balaie
        float sweep = (age % 1600) / 1600f;
        int bw = w - 24;
        g.fill(x + 12, y + h - 4, x + 12 + bw, y + h - 3, Draw.alpha(col, 0.25f * a));
        int sx = x + 12 + Math.round(sweep * bw);
        g.fill(Math.max(x + 12, sx - 18), y + h - 4, Math.min(x + 12 + bw, sx + 18), y + h - 3, Draw.alpha(0xFFFFFFFF, a));
        Draw.centered(g, f, n.icon + "  " + n.title + "  " + n.icon, 0, y + 8, Draw.alpha(col, a), 2f, true);
        Draw.centered(g, f, n.sub, 0, y + 30, Draw.alpha(0xFFE8E4F2, a), 1f, false);
        g.pose().popPose();
    }
}
