package rebirth.tech.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Petites aides de dessin pour les interfaces REBIRTH TECH. */
public final class Ui {
    private Ui() {}

    public static int mix(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int aa = a >>> 24, ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int ba = b >>> 24, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return ((int) (aa + (ba - aa) * t) << 24) | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    public static int alpha(int c, float a) { return ((int) (Math.max(0, Math.min(1, a)) * 255) << 24) | (c & 0xFFFFFF); }

    private static int inset(int r, int row) {
        double dy = r - row - 0.5;
        return (int) Math.round(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
    }

    public static void round(GuiGraphics g, int x, int y, int w, int h, int r, int c) {
        r = Math.min(r, Math.min(w, h) / 2);
        if (r <= 0) { g.fill(x, y, x + w, y + h, c); return; }
        g.fill(x, y + r, x + w, y + h - r, c);
        for (int i = 0; i < r; i++) {
            int in = inset(r, i);
            g.fill(x + in, y + i, x + w - in, y + i + 1, c);
            g.fill(x + in, y + h - 1 - i, x + w - in, y + h - i, c);
        }
    }

    public static void gradient(GuiGraphics g, int x, int y, int w, int h, int r, int top, int bottom) {
        r = Math.min(r, Math.min(w, h) / 2);
        float k = h <= 1 ? 0 : 1f / (h - 1);
        for (int i = 0; i < r; i++) {
            int in = inset(r, i);
            g.fill(x + in, y + i, x + w - in, y + i + 1, mix(top, bottom, i * k));
            int j = h - 1 - i;
            g.fill(x + in, y + j, x + w - in, y + j + 1, mix(top, bottom, j * k));
        }
        if (h - 2 * r > 0) g.fillGradient(x, y + r, x + w, y + h - r, mix(top, bottom, r * k), mix(top, bottom, (h - r) * k));
    }

    /** contour arrondi de 1 px */
    public static void outline(GuiGraphics g, int x, int y, int w, int h, int r, int c) {
        r = Math.min(r, Math.min(w, h) / 2);
        g.fill(x + r, y, x + w - r, y + 1, c);
        g.fill(x + r, y + h - 1, x + w - r, y + h, c);
        g.fill(x, y + r, x + 1, y + h - r, c);
        g.fill(x + w - 1, y + r, x + w, y + h - r, c);
        for (int i = 0; i < r; i++) {
            int a = inset(r, i), b = i + 1 < r ? inset(r, i + 1) : 0;
            int lo = Math.min(a, b), hi = Math.max(a, b) + 1;
            g.fill(x + lo, y + i, x + hi, y + i + 1, c);
            g.fill(x + w - hi, y + i, x + w - lo, y + i + 1, c);
            g.fill(x + lo, y + h - 1 - i, x + hi, y + h - i, c);
            g.fill(x + w - hi, y + h - 1 - i, x + w - lo, y + h - i, c);
        }
    }

    public static void frame(GuiGraphics g, int x, int y, int w, int h, int r, int border, int top, int bottom) {
        round(g, x - 1, y - 1, w + 2, h + 2, r + 1, border);
        gradient(g, x, y, w, h, r, top, bottom);
    }

    public static void text(GuiGraphics g, Font f, String s, int x, int y, int c, float scale) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(f, s, 0, 0, c, false);
        g.pose().popPose();
    }

    public static String cut(Font f, String s, int w) {
        if (f.width(s) <= w) return s;
        return f.plainSubstrByWidth(s, Math.max(0, w - f.width("…"))) + "…";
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

    public static String num(long n) {
        String s = Long.toString(Math.abs(n));
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) { if (i > 0 && (s.length() - i) % 3 == 0) b.append(' '); b.append(s.charAt(i)); }
        return (n < 0 ? "-" : "") + b;
    }
}
