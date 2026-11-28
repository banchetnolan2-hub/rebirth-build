package rebirth.plus.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Petites aides de dessin : rectangles arrondis, degrades, texte agrandi. */
public final class Draw {
    private Draw() {}

    public static int alpha(int argb, float a) {
        int base = (argb >>> 24) == 0 ? 255 : (argb >>> 24);
        int na = Math.max(0, Math.min(255, Math.round(base * a)));
        return (na << 24) | (argb & 0xFFFFFF);
    }

    public static int opaque(int rgb) { return 0xFF000000 | (rgb & 0xFFFFFF); }

    public static int mix(int a, int b, float t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255, aa = (a >>> 24);
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255, ba = (b >>> 24);
        return ((int) (aa + (ba - aa) * t) << 24) | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    private static int inset(int r, int row) {
        double dy = r - row - 0.5;
        return (int) Math.round(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
    }

    public static void round(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        r = Math.min(r, Math.min(w, h) / 2);
        if (r <= 0) { g.fill(x, y, x + w, y + h, color); return; }
        g.fill(x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            int in = inset(r, i);
            g.fill(x + in, y + i, x + w - in, y + i + 1, color);
            g.fill(x + in, y + h - 1 - i, x + w - in, y + h - i, color);
        }
    }

    public static void roundGradient(GuiGraphics g, int x, int y, int w, int h, int r, int top, int bottom) {
        r = Math.min(r, Math.min(w, h) / 2);
        float k = h <= 1 ? 0 : 1f / (h - 1);
        // coins : une ligne par pixel ; milieu : un seul degrade (avant : une ligne par pixel sur toute
        // la hauteur, soit des centaines de dessins par image pour la coque du telephone)
        for (int i = 0; i < r; i++) {
            int in = inset(r, i);
            g.fill(x + in, y + i, x + w - in, y + i + 1, mix(top, bottom, i * k));
            int j = h - 1 - i;
            g.fill(x + in, y + j, x + w - in, y + j + 1, mix(top, bottom, j * k));
        }
        if (h - 2 * r > 0) g.fillGradient(x, y + r, x + w, y + h - r, mix(top, bottom, r * k), mix(top, bottom, (h - r) * k));
    }

    public static void outline(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        round(g, x, y, w, h, r, color);
    }

    public static void text(GuiGraphics g, Font f, String s, int x, int y, int color, float scale, boolean shadow) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(f, s, 0, 0, color, shadow);
        g.pose().popPose();
    }

    public static void centered(GuiGraphics g, Font f, String s, int cx, int y, int color, float scale, boolean shadow) {
        int w = Math.round(f.width(s) * scale);
        text(g, f, s, cx - w / 2, y, color, scale, shadow);
    }

    public static String cut(Font f, String s, int w) {
        if (f.width(s) <= w) return s;
        return f.plainSubstrByWidth(s, Math.max(0, w - f.width("…"))) + "…";
    }

    public static int wrap(GuiGraphics g, Font f, String s, int x, int y, int w, int color, int maxLines) {
        List<FormattedCharSequence> lines = f.split(Component.literal(s), w);
        int n = Math.min(maxLines, lines.size());
        for (int i = 0; i < n; i++) g.drawString(f, lines.get(i), x, y + i * 10, color, false);
        return n;
    }

    public static float ease(float t) {
        t = Math.max(0, Math.min(1, t));
        return 1 - (float) Math.pow(1 - t, 3);
    }

    public static float back(float t) {
        t = Math.max(0, Math.min(1, t));
        float c1 = 1.70158f, c3 = c1 + 1;
        return 1 + c3 * (float) Math.pow(t - 1, 3) + c1 * (float) Math.pow(t - 1, 2);
    }
}
