package rebirth.plus.client.apps;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import rebirth.plus.client.ClientHooks;
import rebirth.plus.client.ClientState;
import rebirth.plus.client.Draw;

import java.util.Locale;

/** Appli Bourse : cours des 3 monnaies speciales, graphiques 24 h / 7 jours, acheter et vendre (5 % de frais). */
final class BourseApp {
    static final String[] CUR = {"tech", "explo", "nature"};
    static final String[] NAME = {"Tech coins", "Explo coins", "Nature coins"};
    static final String[] SYM = {"✦", "✧", "❀"};
    static final int[] COL = {0xFF22D3EE, 0xFF60A5FA, 0xFF4ADE80};
    static String range = "24h";

    private BourseApp() {}

    static int idx(String c) { for (int i = 0; i < CUR.length; i++) if (CUR[i].equals(c)) return i; return 0; }

    static String f2(double v) { return String.format(Locale.FRANCE, "%.2f", v); }

    static void render(AppView v, GuiGraphics g) {
        CompoundTag b = ClientState.bourse;
        if (!b.contains("coins")) { Draw.centered(g, v.font, "Connexion à la Bourse…", v.cx + v.cw / 2, v.cy + v.ch / 2, v.DIM, 1f, false); return; }
        if (!b.contains(v.curSel)) for (String c : CUR) if (b.contains(c)) { v.curSel = c; break; }
        // bandeau evenement (moins de 24 h)
        int y = v.cy;
        CompoundTag ev = b.getCompound("event");
        if (ev.contains("t") && System.currentTimeMillis() - ev.getLong("t") < 86_400_000L && (v.wide || v.ch > 240)) {
            boolean crash = ev.getBoolean("crash");
            int i = idx(ev.getString("cur"));
            Draw.round(g, v.cx, y, v.cw, 14, 6, crash ? 0xFF7F1D1D : 0xFF14532D);
            String s = (crash ? "▼ KRACH des " : "▲ ENVOLÉE des ") + NAME[i] + "  " + (ev.getInt("pct") > 0 ? "+" : "") + ev.getInt("pct") + " %  •  " + SocialApps.ago(ev.getLong("t"));
            g.drawString(v.font, Draw.cut(v.font, s, v.cw - 10), v.cx + 6, y + 3, 0xFFFFFFFF, false);
            y += 18;
        }
        // cartes des monnaies
        int n = 0;
        for (String c : CUR) if (b.contains(c)) n++;
        int cw = (v.cw - 4 * (n - 1)) / Math.max(1, n), k = 0;
        for (int i = 0; i < CUR.length; i++) {
            if (!b.contains(CUR[i])) continue;
            CompoundTag x = b.getCompound(CUR[i]);
            int cx = v.cx + k * (cw + 4);
            k++;
            boolean sel = CUR[i].equals(v.curSel);
            Draw.round(g, cx, y, cw, 34, 7, sel ? Draw.mix(COL[i], v.BG, 0.72f) : v.CARD);
            if (sel) Draw.outline(g, cx, y, cw, 34, 7, COL[i]);
            if (sel) Draw.round(g, cx + 1, y + 1, cw - 2, 32, 6, Draw.mix(COL[i], v.BG, 0.72f));
            int[] h = x.getIntArray("hist");
            double r = x.getDouble("rate");
            double ref = h.length > 24 ? h[h.length - 25] / 100.0 : h.length > 0 ? h[0] / 100.0 : r;
            double pct = ref <= 0 ? 0 : (r / ref - 1) * 100;
            Draw.text(g, v.font, SYM[i] + " " + (v.cw < 260 ? NAME[i].split(" ")[0] : NAME[i]), cx + 5, y + 4, v.DIM, 0.7f, false);
            g.drawString(v.font, f2(r), cx + 5, y + 13, v.TXT, false);
            String ps = (pct >= 0 ? "+" : "") + String.format(Locale.FRANCE, "%.1f", pct) + " %";
            Draw.text(g, v.font, ps, cx + 5, y + 24, pct >= 0 ? 0xFF22C55E : 0xFFEF4444, 0.7f, false);
            if (cw >= 110) spark(g, h, cx + cw - 40, y + 8, 34, 18, COL[i]);
            String cur = CUR[i];
            v.hit(cx, y, cw, 34, () -> { v.curSel = cur; v.click(); });
        }
        y += 40;

        int ci = idx(v.curSel);
        CompoundTag x = b.getCompound(v.curSel);
        double rate = x.getDouble("rate");
        int fee = b.getInt("fee");
        boolean side = v.wide;
        int gw = side ? v.cw * 3 / 5 : v.cw, gh = side ? Math.min(v.ch - (y - v.cy), 130) : Math.min(90, Math.max(50, v.ch - (y - v.cy) - 96));
        // graphique
        Draw.round(g, v.cx, y, gw, gh, 7, v.CARD);
        boolean narrow = gw < 220;
        int chw = narrow ? 22 : 34;
        v.chip(g, v.cx + gw - 2 * chw - 6, y + 4, chw, narrow ? "24h" : "24 h", range.equals("24h"), () -> { range = "24h"; v.click(); });
        v.chip(g, v.cx + gw - chw - 4, y + 4, chw, narrow ? "7j" : "7 j", range.equals("7j"), () -> { range = "7j"; v.click(); });
        Draw.text(g, v.font, "1 " + SYM[ci] + " = " + f2(rate) + (narrow ? "" : " pièces"), v.cx + 6, y + 6, v.TXT, narrow ? 0.7f : 0.85f, false);
        int[] h = x.getIntArray("hist");
        int len = range.equals("24h") ? Math.min(25, h.length) : h.length;
        int[] pts = new int[len];
        System.arraycopy(h, h.length - len, pts, 0, len);
        chart(g, v, pts, v.cx + 8, y + 22, gw - 16, gh - 34, COL[ci]);
        long next = b.getLong("next");
        if (next > 0) {
            long m = Math.max(0, (next - System.currentTimeMillis()) / 60000);
            Draw.text(g, v.font, "▲ " + x.getInt("buys") + " achats  ▼ " + x.getInt("sells") + " ventes (cette heure) • point du graphique dans " + m + " min", v.cx + 6, y + gh - 9, v.FAINT, 0.6f, false);
        }
        // echange
        int ex = side ? v.cx + gw + 6 : v.cx, ey = side ? y : y + gh + 6, ew = side ? v.cw - gw - 6 : v.cw;
        Draw.round(g, ex, ey, ew, 88, 7, v.CARD);
        Draw.text(g, v.font, "TON PORTEFEUILLE", ex + 6, ey + 5, v.DIM, 0.7f, false);
        Draw.text(g, v.font, AppView.fmt(b.getLong("coins")) + " ◎   •   " + AppView.fmt(x.getLong("bal")) + " " + SYM[ci], ex + 6, ey + 14, v.TXT, 0.85f, false);
        Draw.round(g, ex + 6, ey + 26, ew - 12, 16, 6, v.CARD2);
        v.box("bourse", ex + 11, ey + 30, ew - 22, 7, "Quantité de " + SYM[ci] + "…", null);
        long amt = 0;
        try { amt = Long.parseLong(v.boxValue().trim()); } catch (NumberFormatException ignored) {}
        long cost = (long) Math.ceil(amt * rate * (1 + fee / 100.0)), gain = (long) Math.floor(amt * rate * (1 - fee / 100.0));
        Draw.text(g, v.font, amt > 0 ? "Achat : " + AppView.fmt(cost) + " ◎   •   Vente : " + AppView.fmt(gain) + " ◎" : "Frais " + fee + " % • acheter fait monter le cours, vendre le fait baisser", ex + 6, ey + 46, v.DIM, 0.7f, false);
        final long a = amt;
        int bw = (ew - 16) / 2;
        v.button(g, ex + 6, ey + 58, bw, 16, "Acheter", a > 0 && b.getLong("coins") >= cost ? 0xFF16A34A : 0xFF5A5A66, () -> trade(v, "bourse_buy", a));
        v.button(g, ex + 10 + bw, ey + 58, bw, 16, "Vendre", a > 0 && x.getLong("bal") >= a ? 0xFFDC2626 : 0xFF5A5A66, () -> trade(v, "bourse_sell", a));
        Draw.text(g, v.font, "Le cours change toutes les heures.", ex + 6, ey + 78, v.FAINT, 0.62f, false);
    }

    private static void trade(AppView v, String action, long amt) {
        if (amt <= 0) return;
        CompoundTag t = new CompoundTag();
        t.putString("cur", v.curSel); t.putLong("amount", amt);
        ClientHooks.action(action, t);
        v.clearBox();
        v.click();
    }

    static void spark(GuiGraphics g, int[] h, int x, int y, int w, int hh, int col) {
        int len = Math.min(25, h.length);
        if (len < 2) return;
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        for (int i = h.length - len; i < h.length; i++) { min = Math.min(min, h[i]); max = Math.max(max, h[i]); }
        int span = Math.max(1, max - min);
        int px = -1, py = -1;
        for (int i = 0; i < len; i++) {
            int xx = x + i * (w - 1) / (len - 1), yy = y + hh - 1 - (h[h.length - len + i] - min) * (hh - 1) / span;
            if (px >= 0) line(g, px, py, xx, yy, col);
            px = xx; py = yy;
        }
    }

    static void chart(GuiGraphics g, AppView v, int[] pts, int x, int y, int w, int h, int col) {
        if (pts.length < 2) { Draw.centered(g, v.font, "Pas encore assez de cotations", x + w / 2, y + h / 2 - 4, v.DIM, 0.8f, false); return; }
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        for (int p : pts) { min = Math.min(min, p); max = Math.max(max, p); }
        int pad = Math.max(10, (max - min) / 8);
        min -= pad; max += pad;
        int span = Math.max(1, max - min);
        // grille + echelle
        for (int i = 0; i <= 3; i++) {
            int yy = y + i * (h - 1) / 3;
            g.fill(x, yy, x + w, yy + 1, v.LINE);
            Draw.text(g, v.font, f2((max - (long) i * span / 3) / 100.0), x + w - 22, yy + 1, v.FAINT, 0.55f, false);
        }
        int px = -1, py = -1;
        for (int i = 0; i < pts.length; i++) {
            int xx = x + i * (w - 1) / (pts.length - 1), yy = y + h - 1 - (pts[i] - min) * (h - 1) / span;
            g.fill(xx, yy + 1, xx + 1, y + h, Draw.alpha(col, 0.12f));
            if (px >= 0) { line(g, px, py, xx, yy, col); line(g, px, py + 1, xx, yy + 1, Draw.alpha(col, 0.5f)); }
            px = xx; py = yy;
        }
        Draw.round(g, px - 2, py - 2, 5, 5, 2, col);
        // valeur sous la souris
        if (v.hover(x, y, w, h)) {
            int i = Math.round((v.mouseX - x) * (pts.length - 1) / (float) Math.max(1, w - 1));
            i = Math.max(0, Math.min(pts.length - 1, i));
            int xx = x + i * (w - 1) / (pts.length - 1);
            g.fill(xx, y, xx + 1, y + h, Draw.alpha(v.TXT, 0.4f));
            String s = f2(pts[i] / 100.0) + "  (" + (pts.length - 1 - i) + " h)";
            int tw = v.font.width(s) + 8;
            int tx = Math.min(x + w - tw, xx + 4);
            Draw.round(g, tx, y + 2, tw, 12, 4, 0xEE000000);
            g.drawString(v.font, s, tx + 4, y + 4, 0xFFFFFFFF, false);
        }
    }

    static void line(GuiGraphics g, int x0, int y0, int x1, int y1, int col) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int i = 0; i <= steps; i++) {
            int x = x0 + (steps == 0 ? 0 : (x1 - x0) * i / steps), y = y0 + (steps == 0 ? 0 : (y1 - y0) * i / steps);
            g.fill(x, y, x + 1, y + 1, col);
        }
    }
}
