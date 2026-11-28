package rebirth.trade.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import rebirth.trade.RebirthTrade;

import java.time.LocalTime;
import java.util.*;

/**
 * REBIRTH TRADE OS : le bureau du PC de trading. Fenetres multiples (deplacer, agrandir, reduire, fermer),
 * dock d'applis, bandeau des cours en haut. Applis : Marche, Graphique, Ordres, Portefeuille, Actualites,
 * Classement, Banque.
 */
public class TradingScreen extends Screen {
    // ------------------------------------------------------------------ palette
    static final int BG0 = 0xFF060912, CARD = 0xF0101626, CARD2 = 0xFF161E33, LINE = 0xFF243049, TXT = 0xFFE8ECF6, DIM = 0xFF8A93AB,
            FAINT = 0xFF4B5470, UP = 0xFF22C55E, DOWN = 0xFFEF4444, GOLD = 0xFFFACC15, ACC = 0xFF3B82F6, VIOLET = 0xFFA78BFA;

    record App(String id, String name, String glyph, int color) {}

    static final App[] APPS = {
            new App("market", "Marché", "≡", 0xFF3B82F6),
            new App("chart", "Graphique", "▟", 0xFF22C55E),
            new App("order", "Ordres", "⇅", 0xFFF59E0B),
            new App("folio", "Portefeuille", "◔", 0xFFA78BFA),
            new App("news", "Actualités", "✉", 0xFFEF4444),
            new App("rank", "Classement", "♔", 0xFFFACC15),
            new App("bank", "Banque", "$", 0xFF14B8A6),
            new App("shop", "Boutique", "⌂", 0xFFEC4899),
            new App("guide", "Guide", "?", 0xFF64748B),
    };

    static final class Win {
        final String app;
        int x, y, w, h, px, py, pw, ph;
        boolean max;
        Win(String app, int x, int y, int w, int h) { this.app = app; this.x = x; this.y = y; this.w = w; this.h = h; }
    }

    /** fenetres ouvertes (la derniere est au premier plan) ; gardees entre deux ouvertures */
    private static final List<Win> WINS = new ArrayList<>();
    private static String sel = "MINR", tf = "m", marketFilter = "all", sortBy = "id";
    private static int lev = 10;
    private static boolean sortDesc = false, guideSeen = false;

    private record Btn(int x, int y, int w, int h, Runnable r, Win owner) {
        Btn(int x, int y, int w, int h, Runnable r) { this(x, y, w, h, r, CUR); }
    }
    /** fenetre en cours de dessin (proprietaire des boutons crees) */
    private static Win CUR = null;
    private final List<Btn> btns = new ArrayList<>();
    private EditBox orderBox, bankBox;
    /** fenetre de confirmation (gros levier) : message + action */
    private String confirmMsg = null;
    private Runnable confirmAction = null;
    private String tipText = null;
    private int tipX, tipY;
    private Win drag;
    private int dragDX, dragDY, scrollMarket, scrollNews;
    private long openedAt;

    private final String focusApp;

    public TradingScreen(String focusApp) {
        super(Component.literal("REBIRTH TRADE"));
        this.focusApp = focusApp == null ? "" : focusApp;
    }

    @Override
    protected void init() {
        orderBox = box("100");
        bankBox = box("100");
        openedAt = System.currentTimeMillis();
        if (WINS.isEmpty()) {
            int top = 18, bh = height - top - 44;
            WINS.add(new Win("market", 8, top + 6, width / 2 - 12, bh - 6));
            WINS.add(new Win("chart", width / 2, top + 6, width / 2 - 8, (bh - 6) * 3 / 5));
            WINS.add(new Win("order", width / 2, top + 6 + (bh - 6) * 3 / 5 + 4, width / 2 - 8, (bh - 6) * 2 / 5 - 4));
        }
        for (Win w : WINS) fit(w);
        if (!focusApp.isEmpty()) open(focusApp);
        if (!guideSeen) { guideSeen = true; open("guide"); }
        select(sel, tf);
    }

    private EditBox box(String v) {
        EditBox b = new EditBox(font, 0, 0, 80, 14, Component.literal("Montant"));
        b.setMaxLength(12);
        b.setValue(v);
        b.setFilter(s -> s.matches("[0-9]*([.,][0-9]{0,2})?"));
        b.setBordered(true);
        b.visible = false;
        addRenderableWidget(b);
        return b;
    }

    private void fit(Win w) {
        w.w = Math.min(w.w, width - 8); w.h = Math.min(w.h, height - 66);
        w.x = Mth.clamp(w.x, 0, width - w.w); w.y = Mth.clamp(w.y, 18, height - 44 - 20);
    }

    @Override
    public void removed() { TradeClient.act("close"); }

    @Override
    public boolean isPauseScreen() { return false; }

    static void select(String id, String t) {
        sel = id; tf = t;
        CompoundTag a = new CompoundTag();
        a.putString("a", id); a.putString("tf", t);
        TradeClient.act("sel", a);
    }

    private static double val(EditBox b) {
        try { return Double.parseDouble(b.getValue().replace(',', '.')); } catch (NumberFormatException e) { return 0; }
    }

    private void open(String app) {
        for (Win w : WINS) if (w.app.equals(app)) { WINS.remove(w); WINS.add(w); return; }
        int n = WINS.size();
        Win w = new Win(app, 40 + n * 18, 40 + n * 14, Math.min(360, width - 60), Math.min(240, height - 90));
        fit(w);
        WINS.add(w);
    }

    // ------------------------------------------------------------------ rendu du bureau
    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        btns.clear();
        lastMx = mx; lastMy = my;
        CompoundTag s = TradeClient.state, me = s.getCompound("me");
        wallpaper(g);
        topBar(g, s, me);
        orderBox.visible = false; bankBox.visible = false;
        Win front = WINS.isEmpty() ? null : WINS.get(WINS.size() - 1);
        for (Win w : WINS) { CUR = w; window(g, w, s, me, mx, my, w == front); }
        CUR = null;
        dock(g, mx, my);
        super.render(g, mx, my, pt);
        if (tipText != null && confirmMsg == null) {
            List<net.minecraft.util.FormattedCharSequence> lines = font.split(Component.literal(tipText), 180);
            g.renderTooltip(font, lines, tipX, tipY);
        }
        tipText = null;
        if (confirmMsg != null) confirmBox(g);
    }

    private void tip(int x, int y, int w, int h, int mx, int my, String text) {
        if (mx >= x && mx < x + w && my >= y && my < y + h) { tipText = text; tipX = mx; tipY = my; }
    }

    private int lastMx, lastMy;

    private void confirmBox(GuiGraphics g) {
        btns.clear();
        g.fill(0, 0, width, height, 0xA0000000);
        int w = 260, h = 90, x = (width - w) / 2, y = (height - h) / 2;
        g.fill(x, y, x + w, y + h, 0xFF101626);
        g.fill(x, y, x + w, y + 2, 0xFFF59E0B);
        g.drawString(font, "⚠ Attention", x + 10, y + 8, 0xFFF59E0B, false);
        int ly = y + 22;
        for (var l : font.split(Component.literal(confirmMsg), w - 20)) { g.drawString(font, l, x + 10, ly, TXT, false); ly += 10; }
        bigButton(g, x + 10, y + h - 22, 115, 16, "Oui, j'y vais", 0xFFF59E0B, () -> { Runnable r = confirmAction; confirmMsg = null; confirmAction = null; if (r != null) r.run(); });
        bigButton(g, x + w - 125, y + h - 22, 115, 16, "Annuler", 0xFF374151, () -> { confirmMsg = null; confirmAction = null; });
    }

    private void wallpaper(GuiGraphics g) {
        g.fillGradient(0, 0, width, height, 0xFF0A1024, 0xFF1A0B2E);
        for (int x = 0; x < width; x += 24) g.fill(x, 0, x + 1, height, 0x0AFFFFFF);
        for (int y = 0; y < height; y += 24) g.fill(0, y, width, y + 1, 0x0AFFFFFF);
        // courbe decorative du fond
        int[] sp = spark(TradeClient.state, sel);
        if (sp.length > 2) line(g, sp, 0, height / 3, width, height / 2, 0x1822C55E);
        g.pose().pushPose();
        g.pose().translate(width / 2f, height / 2f, 0);
        g.pose().scale(4, 4, 1);
        String logo = "REBIRTH TRADE";
        g.drawString(font, logo, -font.width(logo) / 2, -4, 0x10FFFFFF, false);
        g.pose().popPose();
    }

    private void topBar(GuiGraphics g, CompoundTag s, CompoundTag me) {
        g.fill(0, 0, width, 16, 0xE0060912);
        g.fill(0, 16, width, 17, LINE);
        g.drawString(font, "◆ REBIRTH TRADE", 6, 4, GOLD, false);
        String right = money(me.getDouble("cash")) + " RD   ◎ " + me.getLong("coins") + "   " + LocalTime.now().withNano(0).withSecond(0);
        int rw = font.width(right);
        g.drawString(font, right, width - rw - 6, 4, TXT, false);
        // bandeau des cours qui defile
        int x0 = 100, x1 = width - rw - 16;
        if (x1 - x0 < 60) return;
        g.enableScissor(x0, 0, x1, 16);
        StringBuilder sb = new StringBuilder();
        List<int[]> colors = new ArrayList<>();
        ListTag as = s.getList("assets", Tag.TAG_COMPOUND);
        int px = 0;
        List<String> parts = new ArrayList<>();
        for (Tag t : as) {
            CompoundTag a = (CompoundTag) t;
            parts.add(a.getString("id") + " " + money(a.getDouble("p")) + " " + pct(a.getDouble("ch")) + "     ");
            colors.add(new int[]{a.getDouble("ch") >= 0 ? UP : DOWN});
        }
        int total = 0;
        for (String p : parts) total += font.width(p);
        if (total > 0) {
            int off = (int) ((System.currentTimeMillis() - openedAt) / 30 % total);
            for (int rep = 0; rep < 3; rep++) {
                int x = x0 - off + rep * total;
                for (int i = 0; i < parts.size(); i++) {
                    if (x > x1) break;
                    String p = parts.get(i);
                    int sp = p.indexOf(' ');
                    g.drawString(font, p.substring(0, sp), x, 4, TXT, false);
                    g.drawString(font, p.substring(sp), x + font.width(p.substring(0, sp)), 4, colors.get(i)[0], false);
                    x += font.width(p);
                }
            }
        }
        g.disableScissor();
    }

    private void dock(GuiGraphics g, int mx, int my) {
        int size = 26, gap = 6, n = APPS.length, dw = n * size + (n - 1) * gap + 16;
        int dx = (width - dw) / 2, dy = height - size - 12;
        g.fill(dx, dy - 4, dx + dw, dy + size + 6, 0xC0101626);
        g.fill(dx, dy - 4, dx + dw, dy - 3, 0x30FFFFFF);
        for (int i = 0; i < n; i++) {
            App a = APPS[i];
            int x = dx + 8 + i * (size + gap), y = dy;
            boolean hover = mx >= x && mx < x + size && my >= y && my < y + size;
            if (hover) y -= 3;
            g.fill(x, y, x + size, y + size, a.color);
            g.fillGradient(x, y, x + size, y + size, 0x30FFFFFF, 0x30000000);
            g.pose().pushPose();
            g.pose().translate(x + size / 2f, y + size / 2f, 0);
            g.pose().scale(1.6f, 1.6f, 1);
            g.drawString(font, a.glyph, -font.width(a.glyph) / 2, -4, 0xFFFFFFFF, false);
            g.pose().popPose();
            boolean opened = WINS.stream().anyMatch(w -> w.app.equals(a.id));
            if (opened) g.fill(x + size / 2 - 2, dy + size + 2, x + size / 2 + 2, dy + size + 4, 0xFFFFFFFF);
            if (hover) {
                int tw = font.width(a.name) + 8;
                g.fill(x + size / 2 - tw / 2, y - 16, x + size / 2 + tw / 2, y - 4, 0xE0000000);
                g.drawString(font, a.name, x + size / 2 - tw / 2 + 4, y - 14, TXT, false);
            }
            String id = a.id;
            btns.add(new Btn(x, dy - 3, size, size + 3, () -> open(id)));
        }
    }

    private App app(String id) { for (App a : APPS) if (a.id.equals(id)) return a; return APPS[0]; }

    private void window(GuiGraphics g, Win w, CompoundTag s, CompoundTag me, int mx, int my, boolean front) {
        App a = app(w.app);
        // ombre + cadre
        g.fill(w.x + 3, w.y + 3, w.x + w.w + 3, w.y + w.h + 3, 0x60000000);
        g.fill(w.x, w.y, w.x + w.w, w.y + w.h, CARD);
        g.fill(w.x, w.y, w.x + w.w, w.y + 14, front ? 0xFF1B2440 : 0xFF141A2C);
        g.fill(w.x, w.y + 14, w.x + w.w, w.y + 15, a.color);
        g.drawString(font, a.glyph + "  " + a.name, w.x + 6, w.y + 3, front ? 0xFFFFFFFF : DIM, false);
        // boutons de fenetre
        int bx = w.x + w.w - 12;
        g.fill(bx, w.y + 3, bx + 8, w.y + 11, 0xFFEF4444);
        btns.add(new Btn(bx, w.y + 2, 9, 10, () -> WINS.remove(w)));
        g.fill(bx - 11, w.y + 3, bx - 3, w.y + 11, 0xFF22C55E);
        btns.add(new Btn(bx - 11, w.y + 2, 9, 10, () -> toggleMax(w)));
        // contenu (coupe aux bords de la fenetre)
        int cx = w.x + 6, cy = w.y + 19, cw = w.w - 12, ch = w.h - 23;
        g.enableScissor(w.x, w.y + 15, w.x + w.w, w.y + w.h);
        int before = btns.size();
        switch (w.app) {
            case "market" -> market(g, s, cx, cy, cw, ch, mx, my);
            case "chart" -> chart(g, s, cx, cy, cw, ch, mx, my);
            case "order" -> order(g, s, me, cx, cy, cw, ch, front);
            case "folio" -> folio(g, s, me, cx, cy, cw);
            case "news" -> news(g, s, cx, cy, cw, ch);
            case "rank" -> rank(g, s, cx, cy, cw);
            case "bank" -> bank(g, me, cx, cy, cw, front);
            case "guide" -> guide(g, cx, cy, cw);
            case "shop" -> shop(g, me, cx, cy, cw, ch, mx, my);
        }
        g.disableScissor();
        // les boutons d'une fenetre en arriere-plan ne servent qu'a la ramener devant
        if (!front) {
            while (btns.size() > before) btns.remove(btns.size() - 1);
            btns.add(new Btn(w.x, w.y + 15, w.w, w.h - 15, () -> { WINS.remove(w); WINS.add(w); }));
        }
        // poignee de redimensionnement
        g.fill(w.x + w.w - 5, w.y + w.h - 5, w.x + w.w - 1, w.y + w.h - 1, FAINT);
    }

    private void toggleMax(Win w) {
        if (!w.max) { w.px = w.x; w.py = w.y; w.pw = w.w; w.ph = w.h; w.x = 2; w.y = 19; w.w = width - 4; w.h = height - 19 - 46; }
        else { w.x = w.px; w.y = w.py; w.w = w.pw; w.h = w.ph; }
        w.max = !w.max;
        WINS.remove(w); WINS.add(w);
    }

    // ------------------------------------------------------------------ appli Marche
    private void market(GuiGraphics g, CompoundTag s, int x, int y, int w, int h, int mx, int my) {
        String[][] filters = {{"all", "Tout"}, {"action", "Actions"}, {"crypto", "Cryptos"}};
        int fx = x;
        for (String[] f : filters) { int fw = font.width(f[1]) + 12; chip(g, fx, y, fw, f[1], marketFilter.equals(f[0]), () -> { marketFilter = f[0]; scrollMarket = 0; }); fx += fw + 3; }
        y += 16;
        int cPrice = x + w - 190, cCh = x + w - 120, cSp = x + w - 64;
        header(g, "VALEUR", x + 2, y, "id");
        header(g, "PRIX", cPrice, y, "p");
        header(g, "24 H", cCh, y, "ch");
        g.drawString(font, "1 H", cSp, y, FAINT, false);
        y += 11;
        List<CompoundTag> rows = new ArrayList<>();
        for (Tag t : s.getList("assets", Tag.TAG_COMPOUND)) {
            CompoundTag a = (CompoundTag) t;
            if (marketFilter.equals("all") || a.getString("k").equals(marketFilter)) rows.add(a);
        }
        Comparator<CompoundTag> c = switch (sortBy) {
            case "p" -> Comparator.comparingDouble(a -> a.getDouble("p"));
            case "ch" -> Comparator.comparingDouble(a -> a.getDouble("ch"));
            default -> Comparator.comparing(a -> a.getString("id"));
        };
        rows.sort(sortDesc ? c.reversed() : c);
        int rh = 17, vis = Math.max(1, (h - 27) / rh);
        scrollMarket = Mth.clamp(scrollMarket, 0, Math.max(0, rows.size() - vis));
        for (int i = 0; i < Math.min(vis, rows.size() - scrollMarket); i++) {
            CompoundTag a = rows.get(i + scrollMarket);
            int ry = y + i * rh;
            String id = a.getString("id");
            boolean hover = mx >= x && mx < x + w && my >= ry && my < ry + rh - 1, on = id.equals(sel);
            g.fill(x, ry, x + w, ry + rh - 1, on ? 0xFF1E3A8A : hover ? 0xFF1A2340 : (i % 2 == 0 ? 0x40000000 : 0x20000000));
            boolean crypto = a.getString("k").equals("crypto");
            g.fill(x, ry, x + 2, ry + rh - 1, crypto ? VIOLET : ACC);
            g.drawString(font, id, x + 6, ry + 4, crypto ? VIOLET : 0xFF93C5FD, false);
            g.drawString(font, cut(a.getString("n"), cPrice - x - 46), x + 40, ry + 4, DIM, false);
            g.drawString(font, money(a.getDouble("p")), cPrice, ry + 4, TXT, false);
            double chg = a.getDouble("ch");
            g.drawString(font, pct(chg), cCh, ry + 4, chg >= 0 ? UP : DOWN, false);
            int[] sp = a.getIntArray("sp");
            if (sp.length > 1) line(g, sp, cSp, ry + 2, 58, rh - 5, Float.intBitsToFloat(sp[sp.length - 1]) >= Float.intBitsToFloat(sp[0]) ? UP : DOWN);
            btns.add(new Btn(x, ry, w, rh - 1, () -> { select(id, tf); open("chart"); }));
        }
    }

    private void header(GuiGraphics g, String label, int x, int y, String key) {
        boolean on = sortBy.equals(key);
        String l = label + (on ? (sortDesc ? " ▼" : " ▲") : "");
        g.drawString(font, l, x, y, on ? TXT : FAINT, false);
        btns.add(new Btn(x, y - 1, font.width(l) + 2, 10, () -> { if (sortBy.equals(key)) sortDesc = !sortDesc; else { sortBy = key; sortDesc = !key.equals("id"); } }));
    }

    // ------------------------------------------------------------------ appli Graphique
    private void chart(GuiGraphics g, CompoundTag s, int x, int y, int w, int h, int mx, int my) {
        CompoundTag a = asset(s, sel);
        g.drawString(font, sel, x, y, a.getString("k").equals("crypto") ? VIOLET : 0xFF93C5FD, false);
        g.drawString(font, a.getString("n"), x + font.width(sel) + 6, y, DIM, false);
        double chg = a.getDouble("ch");
        String p = money(a.getDouble("p")) + " RD";
        g.pose().pushPose();
        g.pose().translate(x, y + 11, 0);
        g.pose().scale(1.5f, 1.5f, 1);
        g.drawString(font, p, 0, 0, TXT, false);
        g.pose().popPose();
        g.drawString(font, pct(chg) + " (24 h)", x + (int) (font.width(p) * 1.5f) + 8, y + 14, chg >= 0 ? UP : DOWN, false);
        chip(g, x + w - 84, y, 40, "1 min", tf.equals("m"), () -> select(sel, "m"));
        chip(g, x + w - 42, y, 40, "1 h", tf.equals("h"), () -> select(sel, "h"));
        candles(g, s.getCompound("chart"), x, y + 28, w, h - 28, mx, my);
    }

    private void candles(GuiGraphics g, CompoundTag chart, int x, int y, int w, int h, int mx, int my) {
        g.fill(x, y, x + w, y + h, 0x60000000);
        ListTag cs = chart.getList("c", Tag.TAG_LIST);
        if (cs.isEmpty() || !chart.getString("id").equals(sel)) { g.drawString(font, "Chargement…", x + 8, y + 8, DIM, false); return; }
        float mn = Float.MAX_VALUE, mxv = -Float.MAX_VALUE;
        for (int i = 0; i < cs.size(); i++) { ListTag c = cs.getList(i); mn = Math.min(mn, c.getFloat(2)); mxv = Math.max(mxv, c.getFloat(1)); }
        float pad = (mxv - mn) * 0.1f + 1e-4f;
        mn -= pad; mxv += pad;
        int gx = x + 2, gw = w - 52, gy = y + 4, gh = h - 8;
        for (int k = 0; k <= 4; k++) {
            int ly = gy + gh * k / 4;
            g.fill(gx, ly, gx + gw, ly + 1, 0x18FFFFFF);
            g.drawString(font, money(mxv - (mxv - mn) * k / 4f), gx + gw + 4, ly - 4, FAINT, false);
        }
        float slot = gw / (float) Math.max(40, cs.size());
        float[] closes = new float[cs.size()];
        for (int i = 0; i < cs.size(); i++) {
            ListTag c = cs.getList(i);
            float o = c.getFloat(0), hi = c.getFloat(1), lo = c.getFloat(2), cl = c.getFloat(3);
            closes[i] = cl;
            int col = cl >= o ? UP : DOWN;
            int cx = gx + (int) (i * slot + slot / 2);
            g.fill(cx, yOf(hi, mn, mxv, gy, gh), cx + 1, yOf(lo, mn, mxv, gy, gh) + 1, col);
            int bw = Math.max(1, (int) (slot * 0.7f));
            int top = yOf(Math.max(o, cl), mn, mxv, gy, gh), bot = yOf(Math.min(o, cl), mn, mxv, gy, gh);
            g.fill(cx - bw / 2, top, cx - bw / 2 + bw, Math.max(bot, top + 1), col);
        }
        // moyenne mobile sur 20 bougies
        int prevY = -1, prevX = -1;
        for (int i = 0; i < closes.length; i++) {
            if (i < 19) continue;
            float sum = 0;
            for (int j = i - 19; j <= i; j++) sum += closes[j];
            int px = gx + (int) (i * slot + slot / 2), py = yOf(sum / 20, mn, mxv, gy, gh);
            if (prevX >= 0) seg(g, prevX, prevY, px, py, GOLD);
            prevX = px; prevY = py;
        }
        // dernier prix
        int ly = yOf(closes[closes.length - 1], mn, mxv, gy, gh);
        for (int xx = gx; xx < gx + gw; xx += 4) g.fill(xx, ly, xx + 2, ly + 1, 0xA0FFFFFF);
        g.fill(gx + gw + 1, ly - 5, gx + gw + 50, ly + 5, ACC);
        g.drawString(font, money(closes[closes.length - 1]), gx + gw + 3, ly - 4, 0xFFFFFFFF, false);
        // reticule
        if (mx >= gx && mx < gx + gw && my >= gy && my < gy + gh) {
            g.fill(mx, gy, mx + 1, gy + gh, 0x40FFFFFF);
            g.fill(gx, my, gx + gw, my + 1, 0x40FFFFFF);
            float v = mxv - (my - gy) / (float) gh * (mxv - mn);
            g.fill(gx + gw + 1, my - 5, gx + gw + 50, my + 5, 0xFF374151);
            g.drawString(font, money(v), gx + gw + 3, my - 4, TXT, false);
            int idx = (int) ((mx - gx) / slot);
            if (idx >= 0 && idx < cs.size()) {
                ListTag c = cs.getList(idx);
                String info = "O " + money(c.getFloat(0)) + "  H " + money(c.getFloat(1)) + "  B " + money(c.getFloat(2)) + "  C " + money(c.getFloat(3));
                g.fill(gx + 2, gy + 2, gx + 6 + font.width(info), gy + 13, 0xC0000000);
                g.drawString(font, info, gx + 4, gy + 4, TXT, false);
            }
        }
        g.drawString(font, "— moyenne 20", gx + gw - 66, gy + gh - 10, GOLD, false);
    }

    private static int yOf(float v, float mn, float mx, int y, int h) { return y + h - (int) ((v - mn) / (mx - mn) * h); }

    // ------------------------------------------------------------------ appli Ordres
    private void order(GuiGraphics g, CompoundTag s, CompoundTag me, int x, int y, int w, int h, boolean front) {
        CompoundTag a = asset(s, sel);
        double price = a.getDouble("p"), cash = me.getDouble("cash");
        g.drawString(font, "Ordre sur " + sel + "  •  " + money(price) + " RD", x, y, TXT, false);
        g.drawString(font, "Disponible : " + money(cash) + " RD", x, y + 11, DIM, false);
        int col = Math.max(140, w / 2 - 6);
        // colonne achat / vente
        g.drawString(font, "Montant (RD)", x, y + 26, DIM, false);
        if (front) { orderBox.setX(x); orderBox.setY(y + 37); orderBox.setWidth(col - 4); orderBox.visible = true; }
        else { g.fill(x, y + 37, x + col - 4, y + 51, 0xFF000000); g.drawString(font, orderBox.getValue(), x + 4, y + 40, TXT, false); }
        int qw = (col - 4 - 9) / 4;
        String[] qs = {"10 %", "25 %", "50 %", "Max"};
        double[] qv = {0.1, 0.25, 0.5, 1};
        for (int i = 0; i < 4; i++) { double f = qv[i]; chip(g, x + i * (qw + 3), y + 54, qw, qs[i], false, () -> orderBox.setValue(String.format(Locale.ROOT, "%.2f", Math.floor(cash * f * 100) / 100))); }
        double amt = val(orderBox);
        g.drawString(font, "≈ " + String.format(Locale.FRANCE, "%.4f", price > 0 ? amt * 0.995 / price : 0) + " " + sel + " (frais 0,5 %)", x, y + 70, FAINT, false);
        bigButton(g, x, y + 82, col - 4, 16, "ACHETER", UP, () -> send("buy", amt, 0));
        tip(x, y + 82, col - 4, 16, lastMx, lastMy, "Achète " + sel + " pour le montant indiqué. Revends plus cher pour gagner (onglet Portefeuille ou boutons ci-dessous).");
        double held = 0;
        for (Tag t : s.getCompound("me").getList("hold", Tag.TAG_COMPOUND)) if (((CompoundTag) t).getString("a").equals(sel)) held = ((CompoundTag) t).getDouble("q");
        g.drawString(font, "Détenu : " + String.format(Locale.FRANCE, "%.4f", held), x, y + 102, DIM, false);
        int sw = (col - 4 - 6) / 3;
        bigButton(g, x, y + 113, sw, 14, "−25 %", DOWN, () -> sell(0.25));
        bigButton(g, x + sw + 3, y + 113, sw, 14, "−50 %", DOWN, () -> sell(0.5));
        bigButton(g, x + 2 * (sw + 3), y + 113, sw, 14, "TOUT", DOWN, () -> sell(1));
        // colonne levier
        int lx = x + col + 6, lw = w - col - 6;
        if (lw < 120) { lx = x; lw = col; y += 134; }
        g.fill(lx - 4, y + 24, lx - 3, y + 128, LINE);
        g.drawString(font, "EFFET DE LEVIER  (à la hausse)", lx, y + 26, GOLD, false);
        int[] levs = {2, 5, 10, 25, 50, 100};
        int cwid = (lw - 5 * 2) / 6;
        for (int i = 0; i < 6; i++) { int l = levs[i]; chip(g, lx + i * (cwid + 2), y + 38, cwid, "x" + l, lev == l, () -> lev = l); }
        double liq = price * (1 - 0.9 / lev);
        g.drawString(font, "Mise : " + money(amt) + " RD  →  exposition " + money(amt * lev) + " RD", lx, y + 56, TXT, false);
        g.drawString(font, "Frais : " + money(amt * lev * 0.001) + " RD", lx, y + 67, FAINT, false);
        g.drawString(font, "Liquidé si le cours ≤ " + money(liq) + " RD", lx, y + 78, DOWN, false);
        g.drawString(font, "(" + String.format(Locale.FRANCE, "%.2f", 90.0 / lev) + " % de baisse)", lx, y + 89, DOWN, false);
        int L = lev;
        bigButton(g, lx, y + 104, lw, 18, "OUVRIR UNE POSITION x" + lev, 0xFFF59E0B, () -> {
            if (L >= 25) { confirmMsg = "Levier x" + L + " : si " + sel + " baisse de " + String.format(Locale.FRANCE, "%.1f", 90.0 / L) + " %, tu perds toute ta mise (" + money(amt) + " RD). Continuer ?"; confirmAction = () -> send("lev_open", amt, L); }
            else send("lev_open", amt, L);
        });
        tip(lx, y + 104, lw, 18, lastMx, lastMy, "Tu paries que " + sel + " va monter. Le gain ET la perte sont multipliés par " + lev + ". Ferme la position dans Portefeuille.");
    }

    // ------------------------------------------------------------------ appli Portefeuille
    private void folio(GuiGraphics g, CompoundTag s, CompoundTag me, int x, int y, int w) {
        double worth = me.getDouble("worth"), cash = me.getDouble("cash"), wk = me.getDouble("week"), tot = me.getDouble("total");
        stat(g, x, y, (w - 8) / 3, "PATRIMOINE", money(worth) + " RD", GOLD);
        stat(g, x + (w - 8) / 3 + 4, y, (w - 8) / 3, "CETTE SEMAINE", signed(wk) + " RD", wk >= 0 ? UP : DOWN);
        stat(g, x + 2 * ((w - 8) / 3 + 4), y, (w - 8) / 3, "DEPUIS LE DÉBUT", signed(tot) + " RD", tot >= 0 ? UP : DOWN);
        y += 30;
        // repartition
        ListTag hold = me.getList("hold", Tag.TAG_COMPOUND), pos = me.getList("pos", Tag.TAG_COMPOUND);
        double inv = 0, lv = 0;
        for (Tag t : hold) inv += ((CompoundTag) t).getDouble("q") * asset(s, ((CompoundTag) t).getString("a")).getDouble("p");
        for (Tag t : pos) lv += Math.max(0, ((CompoundTag) t).getDouble("eq"));
        double sum = Math.max(1e-6, cash + inv + lv);
        int bx = x;
        int c1 = (int) (w * cash / sum), c2 = (int) (w * inv / sum);
        g.fill(bx, y, bx + c1, y + 6, 0xFF14B8A6);
        g.fill(bx + c1, y, bx + c1 + c2, y + 6, ACC);
        g.fill(bx + c1 + c2, y, x + w, y + 6, 0xFFF59E0B);
        g.drawString(font, "■ Liquide " + pctRaw(cash / sum), x, y + 9, 0xFF14B8A6, false);
        g.drawString(font, "■ Actions " + pctRaw(inv / sum), x + 90, y + 9, ACC, false);
        g.drawString(font, "■ Levier " + pctRaw(lv / sum), x + 180, y + 9, 0xFFF59E0B, false);
        y += 24;
        g.drawString(font, "ACTIONS ET CRYPTOS", x, y, DIM, false);
        y += 11;
        if (hold.isEmpty()) { g.drawString(font, "Aucune. Achète depuis l'appli Ordres.", x, y, FAINT, false); y += 12; }
        for (Tag t : hold) {
            CompoundTag hd = (CompoundTag) t;
            String id = hd.getString("a");
            double q = hd.getDouble("q"), cost = hd.getDouble("c"), v = q * asset(s, id).getDouble("p");
            g.fill(x, y, x + w, y + 15, 0x40000000);
            g.drawString(font, id, x + 4, y + 4, 0xFF93C5FD, false);
            g.drawString(font, String.format(Locale.FRANCE, "%.4f", q), x + 44, y + 4, DIM, false);
            g.drawString(font, money(v) + " RD", x + 110, y + 4, TXT, false);
            g.drawString(font, signed(v - cost) + " (" + pctRaw(cost > 0 ? (v - cost) / cost : 0) + ")", x + 190, y + 4, v >= cost ? UP : DOWN, false);
            bigButton(g, x + w - 44, y + 1, 42, 13, "Vendre", DOWN, () -> { CompoundTag a = new CompoundTag(); a.putString("a", id); a.putDouble("f", 1); TradeClient.act("sell", a); });
            y += 17;
        }
        y += 6;
        g.drawString(font, "POSITIONS À EFFET DE LEVIER", x, y, GOLD, false);
        y += 11;
        if (pos.isEmpty()) g.drawString(font, "Aucune position ouverte.", x, y, FAINT, false);
        for (Tag t : pos) {
            CompoundTag p = (CompoundTag) t;
            double m = p.getDouble("m"), eq = p.getDouble("eq");
            double price = asset(s, p.getString("a")).getDouble("p"), liq = p.getDouble("liq"), entry = p.getDouble("e");
            g.fill(x, y, x + w, y + 24, 0x40000000);
            g.drawString(font, p.getString("a") + " x" + p.getInt("l"), x + 4, y + 3, 0xFFF59E0B, false);
            g.drawString(font, "mise " + money(m) + "   entrée " + money(entry), x + 70, y + 3, DIM, false);
            g.drawString(font, signed(eq - m) + " RD", x + w - 130, y + 3, eq >= m ? UP : DOWN, false);
            // jauge de risque : entree -> liquidation
            double risk = Mth.clamp((entry - price) / Math.max(1e-6, entry - liq), 0, 1);
            int gw = w - 60;
            g.fill(x + 4, y + 15, x + 4 + gw, y + 19, 0xFF1F2937);
            g.fill(x + 4, y + 15, x + 4 + (int) (gw * risk), y + 19, risk > 0.7 ? DOWN : risk > 0.4 ? 0xFFF59E0B : UP);
            int id = p.getInt("id");
            bigButton(g, x + w - 44, y + 3, 42, 16, "Fermer", ACC, () -> { CompoundTag a = new CompoundTag(); a.putInt("id", id); TradeClient.act("lev_close", a); });
            y += 26;
        }
    }

    private void stat(GuiGraphics g, int x, int y, int w, String label, String value, int color) {
        g.fill(x, y, x + w, y + 26, 0x50000000);
        g.fill(x, y, x + 2, y + 26, color);
        g.drawString(font, label, x + 6, y + 3, FAINT, false);
        g.drawString(font, value, x + 6, y + 14, color, false);
    }

    // ------------------------------------------------------------------ appli Actualites
    private void news(GuiGraphics g, CompoundTag s, int x, int y, int w, int h) {
        long now = s.getLong("now");
        ListTag l = s.getList("news", Tag.TAG_COMPOUND);
        int rh = 28, vis = Math.max(1, h / rh);
        scrollNews = Mth.clamp(scrollNews, 0, Math.max(0, l.size() - vis));
        if (l.isEmpty()) g.drawString(font, "Pas encore d'actualité. La première tombe dans quelques minutes.", x, y, FAINT, false);
        for (int i = 0; i < Math.min(vis, l.size() - scrollNews); i++) {
            CompoundTag n = l.getCompound(i + scrollNews);
            double p = n.getDouble("pct");
            int ry = y + i * rh;
            g.fill(x, ry, x + w, ry + rh - 3, 0x40000000);
            g.fill(x, ry, x + 3, ry + rh - 3, p >= 0 ? UP : DOWN);
            String badge = (p >= 0 ? "▲ " : "▼ ") + pct(p);
            g.drawString(font, n.getString("a"), x + 8, ry + 4, 0xFF93C5FD, false);
            g.drawString(font, "il y a " + ago(now - n.getLong("t")), x + 44, ry + 4, FAINT, false);
            g.drawString(font, badge, x + w - font.width(badge) - 4, ry + 4, p >= 0 ? UP : DOWN, false);
            g.drawString(font, cut(n.getString("txt"), w - 14), x + 8, ry + 14, TXT, false);
        }
    }

    // ------------------------------------------------------------------ appli Classement
    private void rank(GuiGraphics g, CompoundTag s, int x, int y, int w) {
        ListTag wk = s.getList("lbWeek", Tag.TAG_COMPOUND);
        // podium de la semaine
        int pw = Math.min(70, (w - 20) / 3), base = y + 70, cx = x + w / 2;
        int[][] spots = {{1, cx - pw / 2, 46}, {0, cx - pw / 2 - pw - 4, 32}, {2, cx + pw / 2 + 4, 22}};
        int[] colors = {GOLD, 0xFFCBD5E1, 0xFFD97706};
        for (int[] sp : spots) {
            int idx = sp[0] == 1 ? 0 : sp[0] == 0 ? 1 : 2;
            int hgt = sp[2];
            g.fill(sp[1], base - hgt, sp[1] + pw, base, colors[idx] & 0x60FFFFFF | 0x60000000);
            g.fill(sp[1], base - hgt, sp[1] + pw, base - hgt + 2, colors[idx]);
            g.drawString(font, String.valueOf(idx + 1), sp[1] + pw / 2 - 2, base - hgt + 6, colors[idx], false);
            if (idx < wk.size()) {
                CompoundTag e = wk.getCompound(idx);
                String n = cut(e.getString("n"), pw + 20);
                g.drawString(font, n, sp[1] + pw / 2 - font.width(n) / 2, base - hgt - 20, TXT, false);
                String v = signed(e.getDouble("v"));
                g.drawString(font, v, sp[1] + pw / 2 - font.width(v) / 2, base - hgt - 10, e.getDouble("v") >= 0 ? UP : DOWN, false);
            }
        }
        g.drawString(font, "TRADERS DE LA SEMAINE", x, y, GOLD, false);
        y = base + 8;
        int half = w / 2 - 3;
        list(g, "SEMAINE (gains)", wk, x, y, half, true);
        list(g, "LES PLUS RICHES", s.getList("lbWorth", Tag.TAG_COMPOUND), x + half + 6, y, half, false);
        ListTag lw = s.getList("lastWeek", Tag.TAG_COMPOUND);
        if (!lw.isEmpty())
            g.drawString(font, "♔ Loup de la Bourse (semaine dernière) : " + lw.getCompound(0).getString("n"), x, y + 12 + 10 * 13 + 4, GOLD, false);
    }

    private void list(GuiGraphics g, String title, ListTag l, int x, int y, int w, boolean signedV) {
        g.drawString(font, title, x, y, DIM, false);
        for (int i = 0; i < Math.min(10, l.size()); i++) {
            CompoundTag e = l.getCompound(i);
            int ry = y + 11 + i * 13;
            g.fill(x, ry, x + w, ry + 12, i % 2 == 0 ? 0x40000000 : 0x20000000);
            g.drawString(font, (i + 1) + ". " + cut(e.getString("n"), w - 80), x + 3, ry + 2, i == 0 ? GOLD : TXT, false);
            double v = e.getDouble("v");
            String vs = signedV ? signed(v) : money(v);
            g.drawString(font, vs, x + w - font.width(vs) - 3, ry + 2, signedV ? (v >= 0 ? UP : DOWN) : TXT, false);
        }
    }

    // ------------------------------------------------------------------ appli Banque
    private void bank(GuiGraphics g, CompoundTag me, int x, int y, int w, boolean front) {
        stat(g, x, y, (w - 4) / 2, "PIÈCES REBIRTH+", "◎ " + me.getLong("coins"), GOLD);
        stat(g, x + (w - 4) / 2 + 4, y, (w - 4) / 2, "COMPTE DE BOURSE", money(me.getDouble("cash")) + " RD", 0xFF14B8A6);
        y += 32;
        g.drawString(font, "BUREAU DE CHANGE  •  1 pièce = 1 RD  •  2 % de frais", x, y, DIM, false);
        if (front) { bankBox.setX(x); bankBox.setY(y + 11); bankBox.setWidth(90); bankBox.visible = true; }
        double v = val(bankBox);
        bigButton(g, x + 96, y + 11, 90, 14, "Pièces → RD", 0xFF14B8A6, () -> { CompoundTag a = new CompoundTag(); a.putLong("v", (long) v); TradeClient.act("ex_in", a); });
        tip(x + 96, y + 11, 90, 14, lastMx, lastMy, "Change tes pièces REBIRTH+ en RD, la monnaie de la Bourse. Il faut des RD pour acheter.");
        bigButton(g, x + 190, y + 11, 90, 14, "RD → Pièces", GOLD, () -> { CompoundTag a = new CompoundTag(); a.putDouble("v", v); TradeClient.act("ex_out", a); });
        y += 34;
        g.drawString(font, "BILLETS  •  clic droit avec un billet en main pour le redéposer", x, y, DIM, false);
        y += 11;
        int i = 0;
        for (int d : RebirthTrade.DENOMS) {
            int ry = y + i * 20;
            g.fill(x, ry, x + Math.min(w, 300), ry + 18, 0x40000000);
            var item = RebirthTrade.BILLETS.get(d);
            if (item != null) g.renderItem(new ItemStack(item.get()), x + 2, ry + 1);
            g.drawString(font, "Billet de " + d + " RD", x + 22, ry + 5, TXT, false);
            int dd = d;
            bigButton(g, x + 150, ry + 2, 66, 14, "Retirer 1", ACC, () -> withdraw(dd, 1));
            bigButton(g, x + 220, ry + 2, 72, 14, "Retirer 10", ACC, () -> withdraw(dd, 10));
            i++;
        }
    }

    // ------------------------------------------------------------------ appli Boutique (deco et accessoires en RD)
    private int scrollShop;

    private void shop(GuiGraphics g, CompoundTag me, int x, int y, int w, int h, int mx, int my) {
        double cash = me.getDouble("cash");
        g.drawString(font, "Déco, accessoires et écrans pour ta salle des marchés  •  " + money(cash) + " RD", x, y, DIM, false);
        y += 12;
        List<Map.Entry<String, Integer>> l = new ArrayList<>(rebirth.trade.market.TradeShop.PRICES.entrySet());
        int cols = Math.max(1, w / 120), cw = (w - (cols - 1) * 4) / cols, rh = 34;
        int rows = (l.size() + cols - 1) / cols, vis = Math.max(1, (h - 12) / (rh + 4));
        scrollShop = Mth.clamp(scrollShop, 0, Math.max(0, rows - vis));
        for (int i = scrollShop * cols; i < l.size(); i++) {
            int r = i / cols - scrollShop, c = i % cols;
            if (r >= vis) break;
            int xx = x + c * (cw + 4), yy = y + r * (rh + 4);
            String id = l.get(i).getKey();
            int price = l.get(i).getValue();
            var item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation(RebirthTrade.MODID, id));
            g.fill(xx, yy, xx + cw, yy + rh, 0x50000000);
            if (item != null) {
                ItemStack st = new ItemStack(item);
                g.renderItem(st, xx + 3, yy + 3);
                g.drawString(font, cut(st.getHoverName().getString(), cw - 26), xx + 22, yy + 3, TXT, false);
            }
            g.drawString(font, money(price) + " RD", xx + 22, yy + 13, cash >= price ? GOLD : DOWN, false);
            bigButton(g, xx + cw - 40, yy + rh - 13, 38, 11, "Acheter", cash >= price ? 0xFFEC4899 : 0xFF374151, () -> { CompoundTag a = new CompoundTag(); a.putString("id", id); a.putInt("n", 1); TradeClient.act("shop_buy", a); });
        }
    }

    // ------------------------------------------------------------------ appli Guide
    private void guide(GuiGraphics g, int x, int y, int w) {
        String[][] steps = {
                {"1", "Change des pièces en RD", "Ouvre la Banque ($) et clique « Pièces → RD ». Le RD est la monnaie de la Bourse."},
                {"2", "Choisis une valeur", "Dans le Marché, clique sur une entreprise (bleu) ou une crypto (violet, plus risquée)."},
                {"3", "Achète, puis revends plus cher", "Dans Ordres : tape un montant, ACHETER. Quand le cours a monté, revends (−25 %, −50 %, TOUT)."},
                {"4", "Le levier : pour les pros", "Il multiplie gains ET pertes. Si le cours baisse trop, la position est liquidée : tu perds ta mise."},
                {"5", "Suis les actus", "Les actualités font bondir ou chuter les cours. Miner, pêcher, couper du bois… fait aussi bouger certaines actions."},
                {"6", "Les billets", "Retire des billets à la Banque pour payer quelqu'un en main propre. Clic droit avec un billet pour le redéposer."},
        };
        g.drawString(font, "Bienvenue sur REBIRTH TRADE !", x, y, GOLD, false);
        g.drawString(font, "Les fenêtres se déplacent par leur barre de titre, s'agrandissent (vert) et se ferment (rouge).", x, y + 10, DIM, false);
        int ry = y + 26;
        for (String[] st : steps) {
            g.fill(x, ry, x + w, ry + 26, 0x40000000);
            g.fill(x + 3, ry + 4, x + 17, ry + 18, ACC);
            g.drawString(font, st[0], x + 8, ry + 7, 0xFFFFFFFF, false);
            g.drawString(font, st[1], x + 22, ry + 3, TXT, false);
            g.drawString(font, cut(st[2], w - 26), x + 22, ry + 14, DIM, false);
            ry += 28;
        }
        bigButton(g, x, ry + 2, 110, 16, "Ouvrir la Banque", 0xFF14B8A6, () -> open("bank"));
        bigButton(g, x + 114, ry + 2, 110, 16, "Ouvrir le Marché", ACC, () -> open("market"));
        g.drawString(font, "Frais : change 2 %, achat/vente 0,5 %, levier 0,1 %.", x, ry + 24, FAINT, false);
    }

    private void withdraw(int d, int n) { CompoundTag a = new CompoundTag(); a.putInt("d", d); a.putInt("n", n); TradeClient.act("withdraw", a); }

    private void send(String action, double v, int l) {
        CompoundTag a = new CompoundTag();
        a.putString("a", sel); a.putDouble("v", v); a.putInt("l", l);
        TradeClient.act(action, a);
    }

    private void sell(double f) { CompoundTag a = new CompoundTag(); a.putString("a", sel); a.putDouble("f", f); TradeClient.act("sell", a); }

    // ------------------------------------------------------------------ petits elements
    private void chip(GuiGraphics g, int x, int y, int w, String label, boolean on, Runnable r) {
        g.fill(x, y, x + w, y + 12, on ? ACC : 0xFF1F2937);
        g.drawString(font, label, x + (w - font.width(label)) / 2, y + 2, on ? 0xFFFFFFFF : DIM, false);
        btns.add(new Btn(x, y, w, 12, r));
    }

    private void bigButton(GuiGraphics g, int x, int y, int w, int h, String label, int color, Runnable r) {
        g.fill(x, y, x + w, y + h, color);
        g.fillGradient(x, y, x + w, y + h, 0x30FFFFFF, 0x20000000);
        g.drawString(font, label, x + (w - font.width(label)) / 2, y + (h - 8) / 2 + 1, 0xFFFFFFFF, true);
        btns.add(new Btn(x, y, w, h, r));
    }

    private void seg(GuiGraphics g, int x0, int y0, int x1, int y1, int col) {
        int n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int i = 0; i <= n; i++) {
            int px = x0 + (n == 0 ? 0 : (x1 - x0) * i / n), py = y0 + (n == 0 ? 0 : (y1 - y0) * i / n);
            g.fill(px, py, px + 1, py + 1, col);
        }
    }

    private void line(GuiGraphics g, int[] sp, int x, int y, int w, int h, int col) {
        float mn = Float.MAX_VALUE, mx = -Float.MAX_VALUE;
        for (int v : sp) { float f = Float.intBitsToFloat(v); mn = Math.min(mn, f); mx = Math.max(mx, f); }
        float range = Math.max(1e-6f, mx - mn);
        int px = -1, py = -1;
        for (int i = 0; i < sp.length; i++) {
            int xx = x + i * w / Math.max(1, sp.length - 1), yy = y + h - (int) ((Float.intBitsToFloat(sp[i]) - mn) / range * h);
            if (px >= 0) seg(g, px, py, xx, yy, col);
            px = xx; py = yy;
        }
    }

    private static int[] spark(CompoundTag s, String id) {
        for (Tag t : s.getList("assets", Tag.TAG_COMPOUND)) if (((CompoundTag) t).getString("id").equals(id)) return ((CompoundTag) t).getIntArray("sp");
        return new int[0];
    }

    private static CompoundTag asset(CompoundTag s, String id) {
        for (Tag t : s.getList("assets", Tag.TAG_COMPOUND)) if (((CompoundTag) t).getString("id").equals(id)) return (CompoundTag) t;
        return new CompoundTag();
    }

    private String cut(String s, int w) {
        if (font.width(s) <= w) return s;
        while (s.length() > 1 && font.width(s + "…") > w) s = s.substring(0, s.length() - 1);
        return s + "…";
    }

    // ------------------------------------------------------------------ souris
    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (confirmMsg != null) {
            for (Btn bt : new ArrayList<>(btns)) if (mx >= bt.x && mx < bt.x + bt.w && my >= bt.y && my < bt.y + bt.h) { bt.r.run(); return true; }
            return true;
        }
        if (super.mouseClicked(mx, my, b)) return true;
        // barre de titre : deplacer la fenetre
        for (int i = WINS.size() - 1; i >= 0; i--) {
            Win w = WINS.get(i);
            if (mx >= w.x && mx < w.x + w.w - 26 && my >= w.y && my < w.y + 14) {
                WINS.remove(w); WINS.add(w);
                drag = w; dragDX = (int) mx - w.x; dragDY = (int) my - w.y;
                return true;
            }
            if (mx >= w.x + w.w - 6 && mx < w.x + w.w && my >= w.y + w.h - 6 && my < w.y + w.h) {
                WINS.remove(w); WINS.add(w);
                drag = w; dragDX = -1; dragDY = -1;
                return true;
            }
            if (mx >= w.x && mx < w.x + w.w && my >= w.y && my < w.y + w.h) break;
        }
        Win under = null;
        for (int i = WINS.size() - 1; i >= 0 && under == null; i--) {
            Win w = WINS.get(i);
            if (mx >= w.x && mx < w.x + w.w && my >= w.y && my < w.y + w.h) under = w;
        }
        for (int i = btns.size() - 1; i >= 0; i--) {
            Btn bt = btns.get(i);
            if (bt.owner != null && bt.owner != under) continue;
            if (mx >= bt.x && mx < bt.x + bt.w && my >= bt.y && my < bt.y + bt.h) {
                bt.r.run();
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        if (drag != null) {
            if (dragDX < 0) { drag.w = Math.max(160, (int) mx - drag.x); drag.h = Math.max(90, (int) my - drag.y); }
            else { drag.x = (int) mx - dragDX; drag.y = (int) my - dragDY; }
            drag.max = false;
            fit(drag);
            return true;
        }
        return super.mouseDragged(mx, my, b, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int b) {
        drag = null;
        return super.mouseReleased(mx, my, b);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double d) {
        for (int i = WINS.size() - 1; i >= 0; i--) {
            Win w = WINS.get(i);
            if (mx >= w.x && mx < w.x + w.w && my >= w.y && my < w.y + w.h) {
                if (w.app.equals("market")) scrollMarket -= (int) Math.signum(d);
                if (w.app.equals("news")) scrollNews -= (int) Math.signum(d);
                if (w.app.equals("shop")) scrollShop -= (int) Math.signum(d);
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ format
    static String money(double v) {
        String f = Math.abs(v) >= 1000 ? "%,.0f" : Math.abs(v) >= 10 ? "%,.2f" : "%,.3f";
        return String.format(Locale.FRANCE, f, v).replace(' ', ' ').replace(' ', ' ');
    }

    static String signed(double v) { return (v >= 0 ? "+" : "") + money(v); }

    static String pct(double v) { return (v >= 0 ? "+" : "") + String.format(Locale.FRANCE, "%.2f", v) + " %"; }

    static String pctRaw(double f) { return String.format(Locale.FRANCE, "%.0f", f * 100) + " %"; }

    static String ago(long s) { return s < 60 ? s + " s" : s < 3600 ? s / 60 + " min" : s / 3600 + " h"; }
}
