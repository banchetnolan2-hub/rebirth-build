package rebirth.plus.client.apps;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import rebirth.plus.RebirthPlus;
import rebirth.plus.client.*;

import java.util.*;

/** Paint (PC) : dessiner sur une page blanche ou une photo, filtres, enregistrer, imprimer en tableau. */
final class PaintApp {
    static final int W = Photos.W, H = Photos.H;
    static final int[] PALETTE = {0x000000, 0xFFFFFF, 0x6B7280, 0xD1D5DB, 0xEF4444, 0xF97316, 0xFACC15, 0x84CC16,
            0x22C55E, 0x14B8A6, 0x06B6D4, 0x3B82F6, 0x6366F1, 0xA855F7, 0xEC4899, 0x92400E};
    static final String[][] TOOLS = {{"pen", "✐ Crayon"}, {"brush", "● Pinceau"}, {"eraser", "▭ Gomme"}, {"fill", "▼ Seau"},
            {"line", "╱ Ligne"}, {"rect", "▢ Cadre"}, {"pick", "✚ Pipette"}};
    static final String[][] FILTERS = {{"gray", "Noir & blanc"}, {"sepia", "Sépia"}, {"neg", "Négatif"}, {"pixel", "Pixel"}, {"blur", "Flou"}, {"contrast", "Contraste"}, {"warm", "Chaud"}, {"cold", "Froid"}};

    static final class State {
        final int[] px = new int[W * H];
        final Deque<int[]> undo = new ArrayDeque<>();
        String tool = "brush";
        int color = 0x3B82F6;
        int size = 3;
        boolean dirty = true, down = false, picking = false;
        int lastX = -1, lastY = -1, startX, startY;
        String pendingPhoto = null;
        DynamicTexture tex;
        ResourceLocation rl;
        // zone du dessin a l'ecran
        int ox, oy;
        float k = 1;

        State() { Arrays.fill(px, 0xFFFFFFFF); }
    }

    private PaintApp() {}

    static State st(AppView v) {
        if (!(v.paint instanceof State)) v.paint = new State();
        return (State) v.paint;
    }

    static void openPhoto(AppView v, String id) {
        State s = st(v);
        s.pendingPhoto = id;
        Photos.get(id);
    }

    private static void pushUndo(State s) {
        s.undo.push(s.px.clone());
        while (s.undo.size() > 15) s.undo.removeLast();
    }

    // ------------------------------------------------------------------ rendu
    static void render(AppView v, GuiGraphics g) {
        State s = st(v);
        if (s.pendingPhoto != null) {
            Photos.Tex t = Photos.get(s.pendingPhoto);
            if (t != null) { pushUndo(s); load(s, t.img()); s.pendingPhoto = null; }
        }
        // barre d'outils a gauche
        int tw = 74, x = v.cx, y = v.cy;
        for (String[] t : TOOLS) {
            boolean on = s.tool.equals(t[0]);
            v.chip(g, x, y, tw, t[1], on, () -> { s.tool = t[0]; v.click(); });
            y += 16;
        }
        y += 2;
        Draw.text(g, v.font, "Taille " + s.size, x + 2, y + 2, v.DIM, 0.75f, false);
        v.soft(g, x + 44, y, 14, 12, "−", () -> { s.size = Math.max(1, s.size - 1); v.click(); });
        v.soft(g, x + 60, y, 14, 12, "+", () -> { s.size = Math.min(12, s.size + 1); v.click(); });
        y += 16;
        // palette
        for (int i = 0; i < PALETTE.length; i++) {
            int c = PALETTE[i];
            int px = x + (i % 4) * 18, py = y + (i / 4) * 14;
            Draw.round(g, px, py, 16, 12, 3, s.color == c ? v.TXT : v.LINE);
            Draw.round(g, px + 1, py + 1, 14, 10, 2, 0xFF000000 | c);
            v.hit(px, py, 16, 12, () -> { s.color = c; if (s.tool.equals("eraser") || s.tool.equals("pick")) s.tool = "brush"; v.click(); });
        }
        y += 58;
        Draw.round(g, x, y, tw, 12, 3, 0xFF000000 | s.color);
        Draw.text(g, v.font, String.format("#%06X", s.color), x + 4, y + 3, lum(s.color) > 140 ? 0xFF000000 : 0xFFFFFFFF, 0.7f, false);

        // barre du haut (fichier)
        int ax = v.cx + tw + 6, aw = v.cw - tw - 6;
        String[][] acts = {{"new", "Nouveau"}, {"open", "Ouvrir"}, {"undo", "↶ Annuler"}, {"save", "Enregistrer"}};
        int bw = Math.min(70, (aw - 3 * 4 - 92) / 4);
        int bx = ax;
        for (String[] a : acts) {
            v.soft(g, bx, v.cy, bw, 14, a[1], () -> action(v, s, a[0]));
            bx += bw + 4;
        }
        v.button(g, ax + aw - 88, v.cy, 88, 14, "▣ Imprimer " + v.printSize.replace('x', '×'), 0xFFF97316, () -> action(v, s, "print"));

        // zone de dessin
        int top = v.cy + 18, filterH = 30, sizesH = 16;
        int availW = aw, availH = v.ch - 18 - filterH - sizesH - 4;
        float k = Math.min(availW / (float) W, availH / (float) H);
        int dw = Math.round(W * k), dh = Math.round(H * k);
        int dx = ax + (aw - dw) / 2, dy = top;
        s.ox = dx; s.oy = dy; s.k = k;
        if (s.picking) { picker(v, g, s, ax, top, aw, availH); }
        else {
            upload(s);
            Draw.round(g, dx - 2, dy - 2, dw + 4, dh + 4, 3, v.LINE);
            g.blit(s.rl, dx, dy, dw, dh, 0, 0, W, H, W, H);
            // apercu ligne / cadre
            if (s.down && (s.tool.equals("line") || s.tool.equals("rect"))) {
                int[] c = canvas(s, v.mouseX, v.mouseY);
                int x0 = dx + Math.round(s.startX * k), y0 = dy + Math.round(s.startY * k), x1 = dx + Math.round(c[0] * k), y1 = dy + Math.round(c[1] * k);
                int col = 0xFF000000 | s.color;
                if (s.tool.equals("rect")) {
                    g.fill(Math.min(x0, x1), Math.min(y0, y1), Math.max(x0, x1) + 1, Math.min(y0, y1) + 1, col);
                    g.fill(Math.min(x0, x1), Math.max(y0, y1), Math.max(x0, x1) + 1, Math.max(y0, y1) + 1, col);
                    g.fill(Math.min(x0, x1), Math.min(y0, y1), Math.min(x0, x1) + 1, Math.max(y0, y1) + 1, col);
                    g.fill(Math.max(x0, x1), Math.min(y0, y1), Math.max(x0, x1) + 1, Math.max(y0, y1) + 1, col);
                } else {
                    int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
                    for (int i = 0; i <= steps; i++) {
                        int lx = x0 + (steps == 0 ? 0 : (x1 - x0) * i / steps), ly = y0 + (steps == 0 ? 0 : (y1 - y0) * i / steps);
                        g.fill(lx, ly, lx + 1, ly + 1, col);
                    }
                }
            }
            // pinceau sous la souris
            if (v.hover(dx, dy, dw, dh)) {
                int r = Math.max(1, Math.round(s.size * k / 2));
                Draw.outline(g, v.mouseX - r, v.mouseY - r, r * 2, r * 2, r, 0x55000000);
            }
        }
        // filtres
        int fy = top + availH + 4;
        Draw.text(g, v.font, "FILTRES", ax + 2, fy, v.DIM, 0.7f, false);
        int fx = ax;
        for (String[] f : FILTERS) {
            int w = v.font.width(f[1]) + 10;
            if (fx + w > ax + aw) break;
            v.soft(g, fx, fy + 9, w, 13, f[1], () -> { pushUndo(s); filter(s, f[0]); s.dirty = true; v.click(); });
            fx += w + 3;
        }
        // tailles du tableau
        int sy = fy + 26;
        Draw.text(g, v.font, "TABLEAU", ax + 2, sy + 3, v.DIM, 0.7f, false);
        int cx2 = ax + 40;
        for (String sz : SocialApps.SIZES) {
            v.chip(g, cx2, sy, 30, sz.replace('x', '×'), sz.equals(v.printSize), () -> { v.printSize = sz; v.click(); });
            cx2 += 33;
        }
    }

    private static void picker(AppView v, GuiGraphics g, State s, int x, int y, int w, int h) {
        Draw.round(g, x, y, w, h, 6, v.CARD);
        Draw.text(g, v.font, "Ouvrir une photo de ta galerie", x + 6, y + 5, v.TXT, 0.85f, false);
        v.soft(g, x + w - 50, y + 3, 46, 12, "Fermer", () -> { s.picking = false; v.click(); });
        List<String> ids = Photos.galleryIds();
        int cols = Math.max(3, w / 80), tw = (w - 12 - 4 * (cols - 1)) / cols, th = tw * 9 / 16;
        for (int i = 0; i < ids.size(); i++) {
            int px = x + 6 + (i % cols) * (tw + 4), py = y + 18 + (i / cols) * (th + 4);
            if (py + th > y + h) break;
            String id = ids.get(i);
            Draw.round(g, px - 1, py - 1, tw + 2, th + 2, 3, v.hover(px, py, tw, th) ? v.ACC : v.LINE);
            SocialApps.image(g, id, px, py, tw, th, v.CARD2);
            v.hit(px, py, tw, th, () -> { openPhoto(v, id); s.picking = false; v.click(); });
        }
        if (ids.isEmpty()) Draw.text(g, v.font, "Ta galerie est vide.", x + 6, y + 22, v.DIM, 0.8f, false);
    }

    private static void action(AppView v, State s, String a) {
        v.click();
        switch (a) {
            case "new" -> { pushUndo(s); Arrays.fill(s.px, 0xFFFFFFFF); s.dirty = true; }
            case "open" -> s.picking = !s.picking;
            case "undo" -> { if (!s.undo.isEmpty()) { System.arraycopy(s.undo.pop(), 0, s.px, 0, s.px.length); s.dirty = true; } }
            case "save", "print" -> {
                NativeImage img = image(s);
                String err = Photos.send(img, true, a.equals("print") ? v.printSize : null);
                img.close();
                if (err != null) Toasts.push("toast", "Dessin non envoyé", err, 0xFF5A5A, "✖");
            }
            default -> {}
        }
    }

    static void demo(AppView v) {
        State s = st(v);
        s.tool = "brush"; s.size = 6; s.color = 0xFACC15;
        for (int a = 0; a < 360; a += 4) { double r = Math.toRadians(a); dab(s, 150 + (int) (Math.cos(r) * 14), 28 + (int) (Math.sin(r) * 14)); }
        s.color = 0xEC4899; s.size = 4;
        stroke(s, 20, 90, 60, 40); stroke(s, 60, 40, 100, 90);
        s.color = 0x22D3EE;
        stroke(s, 10, 100, 182, 100);
        s.tool = "pen"; s.color = 0x000000;
        stroke(s, 110, 70, 130, 70); stroke(s, 110, 70, 120, 55); stroke(s, 130, 70, 120, 55);
        s.dirty = true;
    }

    // ------------------------------------------------------------------ souris
    private static int[] canvas(State s, double mx, double my) {
        int x = (int) Math.floor((mx - s.ox) / s.k), y = (int) Math.floor((my - s.oy) / s.k);
        return new int[]{Math.max(0, Math.min(W - 1, x)), Math.max(0, Math.min(H - 1, y))};
    }

    private static boolean inside(State s, double mx, double my) {
        return mx >= s.ox && my >= s.oy && mx < s.ox + W * s.k && my < s.oy + H * s.k;
    }

    static boolean press(AppView v, double mx, double my) {
        State s = st(v);
        if (s.picking || !inside(s, mx, my)) return false;
        int[] c = canvas(s, mx, my);
        switch (s.tool) {
            case "pick" -> { s.color = s.px[c[1] * W + c[0]] & 0xFFFFFF; s.tool = "brush"; v.click(); return true; }
            case "fill" -> { pushUndo(s); fill(s, c[0], c[1], 0xFF000000 | s.color); s.dirty = true; return true; }
            default -> {}
        }
        pushUndo(s);
        s.down = true; s.startX = c[0]; s.startY = c[1]; s.lastX = c[0]; s.lastY = c[1];
        if (!s.tool.equals("line") && !s.tool.equals("rect")) { dab(s, c[0], c[1]); s.dirty = true; }
        return true;
    }

    static boolean drag(AppView v, double mx, double my) {
        State s = st(v);
        if (!s.down) return false;
        int[] c = canvas(s, mx, my);
        if (!s.tool.equals("line") && !s.tool.equals("rect")) {
            stroke(s, s.lastX, s.lastY, c[0], c[1]);
            s.lastX = c[0]; s.lastY = c[1];
            s.dirty = true;
        }
        return true;
    }

    static boolean release(AppView v, double mx, double my) {
        State s = st(v);
        if (!s.down) return false;
        s.down = false;
        int[] c = canvas(s, mx, my);
        if (s.tool.equals("line")) { stroke(s, s.startX, s.startY, c[0], c[1]); s.dirty = true; }
        if (s.tool.equals("rect")) {
            int x0 = Math.min(s.startX, c[0]), x1 = Math.max(s.startX, c[0]), y0 = Math.min(s.startY, c[1]), y1 = Math.max(s.startY, c[1]);
            stroke(s, x0, y0, x1, y0); stroke(s, x1, y0, x1, y1); stroke(s, x1, y1, x0, y1); stroke(s, x0, y1, x0, y0);
            s.dirty = true;
        }
        return true;
    }

    // ------------------------------------------------------------------ dessin
    private static void stroke(State s, int x0, int y0, int x1, int y1) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int i = 0; i <= steps; i++) {
            int x = x0 + (steps == 0 ? 0 : Math.round((x1 - x0) * i / (float) steps));
            int y = y0 + (steps == 0 ? 0 : Math.round((y1 - y0) * i / (float) steps));
            dab(s, x, y);
        }
    }

    private static void dab(State s, int x, int y) {
        int col = s.tool.equals("eraser") ? 0xFFFFFFFF : 0xFF000000 | s.color;
        int r = s.tool.equals("pen") ? 0 : Math.max(0, s.size / 2);
        boolean soft = s.tool.equals("brush") && s.size > 2;
        for (int dy = -r; dy <= r; dy++)
            for (int dx = -r; dx <= r; dx++) {
                if (dx * dx + dy * dy > r * r + r) continue;
                int px = x + dx, py = y + dy;
                if (px < 0 || py < 0 || px >= W || py >= H) continue;
                if (soft && dx * dx + dy * dy > (r - 1) * (r - 1)) s.px[py * W + px] = blend(s.px[py * W + px], col, 0.5f);
                else s.px[py * W + px] = col;
            }
    }

    private static void fill(State s, int x, int y, int col) {
        int target = s.px[y * W + x];
        if (target == col) return;
        Deque<int[]> q = new ArrayDeque<>();
        q.add(new int[]{x, y});
        int n = 0;
        while (!q.isEmpty() && n++ < W * H) {
            int[] p = q.poll();
            int i = p[1] * W + p[0];
            if (p[0] < 0 || p[1] < 0 || p[0] >= W || p[1] >= H || !close(s.px[i], target)) continue;
            s.px[i] = col;
            q.add(new int[]{p[0] + 1, p[1]}); q.add(new int[]{p[0] - 1, p[1]}); q.add(new int[]{p[0], p[1] + 1}); q.add(new int[]{p[0], p[1] - 1});
        }
    }

    private static boolean close(int a, int b) {
        return Math.abs(((a >> 16) & 255) - ((b >> 16) & 255)) + Math.abs(((a >> 8) & 255) - ((b >> 8) & 255)) + Math.abs((a & 255) - (b & 255)) < 40;
    }

    private static int blend(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int gg = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bb = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | (r << 16) | (gg << 8) | bb;
    }

    private static int lum(int c) { return (((c >> 16) & 255) * 3 + ((c >> 8) & 255) * 6 + (c & 255)) / 10; }

    private static void filter(State s, String f) {
        int[] p = s.px;
        switch (f) {
            case "gray" -> { for (int i = 0; i < p.length; i++) { int l = lum(p[i]); p[i] = 0xFF000000 | (l << 16) | (l << 8) | l; } }
            case "sepia" -> {
                for (int i = 0; i < p.length; i++) {
                    int r = (p[i] >> 16) & 255, g = (p[i] >> 8) & 255, b = p[i] & 255;
                    int nr = Math.min(255, (int) (r * .393 + g * .769 + b * .189)), ng = Math.min(255, (int) (r * .349 + g * .686 + b * .168)), nb = Math.min(255, (int) (r * .272 + g * .534 + b * .131));
                    p[i] = 0xFF000000 | (nr << 16) | (ng << 8) | nb;
                }
            }
            case "neg" -> { for (int i = 0; i < p.length; i++) p[i] = 0xFF000000 | (~p[i] & 0xFFFFFF); }
            case "pixel" -> {
                int b = 6;
                for (int y = 0; y < H; y += b) for (int x = 0; x < W; x += b) {
                    int c = p[Math.min(H - 1, y + b / 2) * W + Math.min(W - 1, x + b / 2)];
                    for (int yy = y; yy < Math.min(H, y + b); yy++) for (int xx = x; xx < Math.min(W, x + b); xx++) p[yy * W + xx] = c;
                }
            }
            case "blur" -> {
                int[] o = p.clone();
                for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
                    int r = 0, g = 0, b = 0, n = 0;
                    for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                        int xx = x + dx, yy = y + dy;
                        if (xx < 0 || yy < 0 || xx >= W || yy >= H) continue;
                        int c = o[yy * W + xx]; r += (c >> 16) & 255; g += (c >> 8) & 255; b += c & 255; n++;
                    }
                    p[y * W + x] = 0xFF000000 | ((r / n) << 16) | ((g / n) << 8) | (b / n);
                }
            }
            case "contrast", "warm", "cold" -> {
                for (int i = 0; i < p.length; i++) {
                    int r = (p[i] >> 16) & 255, g = (p[i] >> 8) & 255, b = p[i] & 255;
                    if (f.equals("contrast")) { r = cl((r - 128) * 1.35 + 128); g = cl((g - 128) * 1.35 + 128); b = cl((b - 128) * 1.35 + 128); }
                    else if (f.equals("warm")) { r = cl(r * 1.12 + 10); b = cl(b * 0.85); }
                    else { b = cl(b * 1.15 + 10); r = cl(r * 0.85); }
                    p[i] = 0xFF000000 | (r << 16) | (g << 8) | b;
                }
            }
            default -> {}
        }
    }

    private static int cl(double v) { return (int) Math.max(0, Math.min(255, v)); }

    // ------------------------------------------------------------------ image <-> pixels
    private static void load(State s, NativeImage img) {
        float k = Math.max(W / (float) img.getWidth(), H / (float) img.getHeight());
        float cw = W / k, ch = H / k, ox = (img.getWidth() - cw) / 2f, oy = (img.getHeight() - ch) / 2f;
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            int sx = Math.min(img.getWidth() - 1, (int) (ox + x / k)), sy = Math.min(img.getHeight() - 1, (int) (oy + y / k));
            int abgr = img.getPixelRGBA(sx, sy);
            int r = abgr & 255, g = (abgr >> 8) & 255, b = (abgr >> 16) & 255;
            s.px[y * W + x] = 0xFF000000 | (r << 16) | (g << 8) | b;
        }
        s.dirty = true;
    }

    private static NativeImage image(State s) {
        NativeImage img = new NativeImage(W, H, false);
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            int c = s.px[y * W + x];
            int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
            img.setPixelRGBA(x, y, 0xFF000000 | (b << 16) | (g << 8) | r);
        }
        return img;
    }

    private static void upload(State s) {
        if (s.tex == null) {
            s.tex = new DynamicTexture(W, H, false);
            s.rl = RebirthPlus.rl("paint_canvas_" + Integer.toHexString(System.identityHashCode(s)));
            Minecraft.getInstance().getTextureManager().register(s.rl, s.tex);
            s.dirty = true;
        }
        if (!s.dirty) return;
        s.dirty = false;
        NativeImage img = s.tex.getPixels();
        if (img == null) return;
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            int c = s.px[y * W + x];
            int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
            img.setPixelRGBA(x, y, 0xFF000000 | (b << 16) | (g << 8) | r);
        }
        s.tex.upload();
    }
}
