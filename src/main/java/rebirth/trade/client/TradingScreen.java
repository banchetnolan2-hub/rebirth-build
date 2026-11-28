package rebirth.trade.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** L'OS de la station de trading : marche, graphique en bougies, levier, portefeuille, actualites, classement, banque. */
public class TradingScreen extends Screen {
    private static final int BG = 0xF00B0F17, PANEL = 0xFF121826, LINE = 0xFF1F2937, TXT = 0xFFE5E7EB, DIM = 0xFF9CA3AF,
            UP = 0xFF22C55E, DOWN = 0xFFEF4444, GOLD = 0xFFFACC15, ACCENT = 0xFF3B82F6;
    private static final String[] TABS = {"Marché", "Trading", "Portefeuille", "Actualités", "Classement", "Banque"};

    private static int tab = 0;
    private static String sel = "MINR", tf = "m";
    private static int lev = 10;

    private record Btn(int x, int y, int w, int h, Runnable r) {}
    private final List<Btn> btns = new ArrayList<>();
    private EditBox amount;
    private int scroll = 0;

    public TradingScreen() { super(Component.literal("REBIRTH TRADE")); }

    @Override
    protected void init() {
        amount = new EditBox(font, 0, 0, 90, 16, Component.literal("Montant"));
        amount.setMaxLength(12);
        amount.setValue("100");
        amount.setFilter(s -> s.matches("[0-9]*([.,][0-9]{0,2})?"));
        addRenderableWidget(amount);
        select(sel, tf);
    }

    @Override
    public void removed() { TradeClient.act("close"); }

    @Override
    public boolean isPauseScreen() { return false; }

    private void select(String id, String t) {
        sel = id; tf = t;
        CompoundTag a = new CompoundTag();
        a.putString("a", id); a.putString("tf", t);
        TradeClient.act("sel", a);
    }

    private double amountValue() {
        try { return Double.parseDouble(amount.getValue().replace(',', '.')); } catch (NumberFormatException e) { return 0; }
    }

    // ------------------------------------------------------------------ rendu
    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        btns.clear();
        g.fill(0, 0, width, height, BG);
        CompoundTag s = TradeClient.state, me = s.getCompound("me");
        // barre du haut
        g.fill(0, 0, width, 20, PANEL);
        g.drawString(font, "◆ REBIRTH TRADE", 8, 6, GOLD, false);
        String top = "Compte : " + money(me.getDouble("cash")) + " RD   •   Patrimoine : " + money(me.getDouble("worth")) + " RD   •   Pièces : " + me.getLong("coins");
        g.drawString(font, top, width - font.width(top) - 8, 6, TXT, false);
        // onglets
        int sx = 0, sw = 92;
        g.fill(sx, 20, sw, height, PANEL);
        for (int i = 0; i < TABS.length; i++) {
            int y = 28 + i * 22;
            final int ti = i;
            boolean on = tab == i;
            if (on) g.fill(4, y - 3, sw - 4, y + 15, 0xFF1E3A8A);
            g.drawString(font, TABS[i], 12, y + 1, on ? 0xFFFFFFFF : DIM, false);
            btns.add(new Btn(4, y - 3, sw - 8, 18, () -> { tab = ti; scroll = 0; }));
        }
        int x0 = sw + 8, y0 = 28, w = width - x0 - 8, h = height - y0 - 8;
        amount.visible = false;
        switch (tab) {
            case 0 -> market(g, s, x0, y0, w, h, mx, my);
            case 1 -> trading(g, s, me, x0, y0, w, h);
            case 2 -> portfolio(g, s, me, x0, y0, w);
            case 3 -> news(g, s, x0, y0, w);
            case 4 -> ranking(g, s, x0, y0, w);
            case 5 -> bank(g, me, x0, y0, w);
        }
        super.render(g, mx, my, pt);
    }

    private void market(GuiGraphics g, CompoundTag s, int x, int y, int w, int h, int mx, int my) {
        g.drawString(font, "VALEUR", x + 4, y, DIM, false);
        g.drawString(font, "PRIX (RD)", x + w / 2, y, DIM, false);
        g.drawString(font, "24 H", x + w / 2 + 80, y, DIM, false);
        ListTag as = s.getList("assets", Tag.TAG_COMPOUND);
        int rowH = 18, rows = (h - 14) / rowH;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, as.size() - rows)));
        for (int i = 0; i < Math.min(rows, as.size() - scroll); i++) {
            CompoundTag a = as.getCompound(i + scroll);
            int ry = y + 12 + i * rowH;
            boolean hover = mx >= x && mx < x + w && my >= ry && my < ry + rowH;
            g.fill(x, ry, x + w, ry + rowH - 2, hover ? 0xFF1F2A44 : PANEL);
            boolean crypto = a.getString("k").equals("crypto");
            g.drawString(font, a.getString("id"), x + 4, ry + 5, crypto ? 0xFFC084FC : ACCENT, false);
            g.drawString(font, a.getString("n") + "  §8" + a.getString("s"), x + 40, ry + 5, TXT, false);
            g.drawString(font, money(a.getDouble("p")), x + w / 2, ry + 5, TXT, false);
            double ch = a.getDouble("ch");
            g.drawString(font, pct(ch), x + w / 2 + 80, ry + 5, ch >= 0 ? UP : DOWN, false);
            spark(g, a.getIntArray("sp"), x + w - 110, ry + 2, 100, rowH - 6);
            final String id = a.getString("id");
            btns.add(new Btn(x, ry, w, rowH - 2, () -> { select(id, tf); tab = 1; }));
        }
    }

    private void spark(GuiGraphics g, int[] sp, int x, int y, int w, int h) {
        if (sp.length < 2) return;
        float mn = Float.MAX_VALUE, mx = -Float.MAX_VALUE;
        for (int v : sp) { float f = Float.intBitsToFloat(v); mn = Math.min(mn, f); mx = Math.max(mx, f); }
        float range = Math.max(1e-6f, mx - mn);
        int col = Float.intBitsToFloat(sp[sp.length - 1]) >= Float.intBitsToFloat(sp[0]) ? UP : DOWN;
        for (int i = 0; i < sp.length; i++) {
            int px = x + i * w / sp.length;
            int py = y + h - (int) ((Float.intBitsToFloat(sp[i]) - mn) / range * h);
            g.fill(px, py, px + Math.max(1, w / sp.length), py + 1, col);
        }
    }

    private CompoundTag asset(CompoundTag s, String id) {
        for (Tag t : s.getList("assets", Tag.TAG_COMPOUND)) if (((CompoundTag) t).getString("id").equals(id)) return (CompoundTag) t;
        return new CompoundTag();
    }

    private void trading(GuiGraphics g, CompoundTag s, CompoundTag me, int x, int y, int w, int h) {
        CompoundTag a = asset(s, sel);
        int cw = w * 2 / 3;
        g.drawString(font, sel + " — " + a.getString("n"), x, y, 0xFFFFFFFF, false);
        double ch = a.getDouble("ch");
        g.drawString(font, money(a.getDouble("p")) + " RD   " + pct(ch) + " (24 h)", x, y + 12, ch >= 0 ? UP : DOWN, false);
        // echelle
        button(g, x + cw - 90, y, 42, 14, "1 min", tf.equals("m"), () -> select(sel, "m"));
        button(g, x + cw - 44, y, 42, 14, "1 h", tf.equals("h"), () -> select(sel, "h"));
        candles(g, s.getCompound("chart"), x, y + 28, cw - 4, h - 30);
        // panneau d'ordre
        int px = x + cw + 6, pw = w - cw - 6, py = y;
        g.fill(px, py, px + pw, y + h, PANEL);
        int cx = px + 6;
        g.drawString(font, "Montant (RD)", cx, py + 6, DIM, false);
        amount.setX(cx); amount.setY(py + 18); amount.setWidth(pw - 12); amount.visible = true;
        g.drawString(font, "Disponible : " + money(me.getDouble("cash")) + " RD", cx, py + 38, DIM, false);
        button(g, cx, py + 52, pw - 12, 16, "ACHETER " + sel, false, () -> send("buy", sel, amountValue(), 0));
        double held = 0;
        for (Tag t : me.getList("hold", Tag.TAG_COMPOUND)) if (((CompoundTag) t).getString("a").equals(sel)) held = ((CompoundTag) t).getDouble("q");
        g.drawString(font, "Tu détiens : " + String.format(Locale.FRANCE, "%.4f", held), cx, py + 74, DIM, false);
        int bw = (pw - 12 - 8) / 3;
        button(g, cx, py + 86, bw, 14, "Vendre 25 %", false, () -> sendSell(0.25));
        button(g, cx + bw + 4, py + 86, bw, 14, "50 %", false, () -> sendSell(0.5));
        button(g, cx + 2 * (bw + 4), py + 86, bw, 14, "Tout", false, () -> sendSell(1));
        // levier
        g.fill(cx, py + 110, px + pw - 6, py + 111, LINE);
        g.drawString(font, "EFFET DE LEVIER (à la hausse)", cx, py + 116, GOLD, false);
        int[] levs = {2, 5, 10, 25, 50, 100};
        int lw = (pw - 12 - 10) / 6;
        for (int i = 0; i < levs.length; i++) {
            final int l = levs[i];
            button(g, cx + i * (lw + 2), py + 130, lw, 14, "x" + l, lev == l, () -> lev = l);
        }
        double price = a.getDouble("p");
        g.drawString(font, "Mise : montant ci-dessus", cx, py + 150, DIM, false);
        g.drawString(font, "Liquidé si ≤ " + money(price * (1 - 0.9 / lev)) + " RD", cx, py + 162, DOWN, false);
        button(g, cx, py + 176, pw - 12, 16, "OUVRIR x" + lev, false, () -> send("lev_open", sel, amountValue(), lev));
        g.drawString(font, "§8Plus le levier est haut, plus", cx, py + 198, DIM, false);
        g.drawString(font, "§8une petite baisse te ruine.", cx, py + 208, DIM, false);
    }

    private void candles(GuiGraphics g, CompoundTag chart, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, PANEL);
        ListTag cs = chart.getList("c", Tag.TAG_LIST);
        if (cs.isEmpty() || !chart.getString("id").equals(sel)) { g.drawString(font, "Chargement…", x + 8, y + 8, DIM, false); return; }
        float mn = Float.MAX_VALUE, mx = -Float.MAX_VALUE;
        for (int i = 0; i < cs.size(); i++) { ListTag c = cs.getList(i); mn = Math.min(mn, c.getFloat(2)); mx = Math.max(mx, c.getFloat(1)); }
        float pad = (mx - mn) * 0.08f + 1e-4f;
        mn -= pad; mx += pad;
        int gx = x + 4, gw = w - 60, gh = h - 8, gy = y + 4;
        for (int k = 0; k <= 4; k++) {
            int ly = gy + gh * k / 4;
            g.fill(gx, ly, gx + gw, ly + 1, LINE);
            g.drawString(font, money(mx - (mx - mn) * k / 4f), gx + gw + 4, ly - 4, DIM, false);
        }
        float slot = gw / (float) Math.max(30, cs.size());
        for (int i = 0; i < cs.size(); i++) {
            ListTag c = cs.getList(i);
            float o = c.getFloat(0), hi = c.getFloat(1), lo = c.getFloat(2), cl = c.getFloat(3);
            int col = cl >= o ? UP : DOWN;
            int cx = gx + (int) (i * slot + slot / 2);
            g.fill(cx, yOf(hi, mn, mx, gy, gh), cx + 1, yOf(lo, mn, mx, gy, gh) + 1, col);
            int bw = Math.max(1, (int) (slot * 0.7f));
            int top = yOf(Math.max(o, cl), mn, mx, gy, gh), bot = yOf(Math.min(o, cl), mn, mx, gy, gh);
            g.fill(cx - bw / 2, top, cx - bw / 2 + bw, Math.max(bot, top + 1), col);
        }
    }

    private static int yOf(float v, float mn, float mx, int y, int h) { return y + h - (int) ((v - mn) / (mx - mn) * h); }

    private void portfolio(GuiGraphics g, CompoundTag s, CompoundTag me, int x, int y, int w) {
        g.drawString(font, "Compte : " + money(me.getDouble("cash")) + " RD", x, y, TXT, false);
        g.drawString(font, "Patrimoine total : " + money(me.getDouble("worth")) + " RD", x, y + 12, GOLD, false);
        double wk = me.getDouble("week"), tot = me.getDouble("total");
        g.drawString(font, "Gains de la semaine : " + signed(wk) + " RD   •   Depuis le début : " + signed(tot) + " RD   •   Liquidations : " + me.getInt("liq"), x, y + 24, wk >= 0 ? UP : DOWN, false);
        int ry = y + 42;
        g.drawString(font, "ACTIONS ET CRYPTOS", x, ry, DIM, false);
        ry += 12;
        for (Tag t : me.getList("hold", Tag.TAG_COMPOUND)) {
            CompoundTag hd = (CompoundTag) t;
            String id = hd.getString("a");
            double q = hd.getDouble("q"), cost = hd.getDouble("c"), val = q * asset(s, id).getDouble("p");
            g.fill(x, ry, x + w, ry + 16, PANEL);
            g.drawString(font, id + "   " + String.format(Locale.FRANCE, "%.4f", q) + "   valeur " + money(val) + " RD", x + 4, ry + 4, TXT, false);
            g.drawString(font, signed(val - cost) + " RD", x + w - 150, ry + 4, val >= cost ? UP : DOWN, false);
            button(g, x + w - 64, ry + 1, 60, 14, "Tout vendre", false, () -> { CompoundTag a = new CompoundTag(); a.putString("a", id); a.putDouble("f", 1); TradeClient.act("sell", a); });
            ry += 18;
        }
        ry += 6;
        g.drawString(font, "POSITIONS À EFFET DE LEVIER", x, ry, GOLD, false);
        ry += 12;
        for (Tag t : me.getList("pos", Tag.TAG_COMPOUND)) {
            CompoundTag p = (CompoundTag) t;
            double m = p.getDouble("m"), eq = p.getDouble("eq");
            g.fill(x, ry, x + w, ry + 16, PANEL);
            g.drawString(font, p.getString("a") + " x" + p.getInt("l") + "   mise " + money(m) + "   entrée " + money(p.getDouble("e")) + "   liquidé à " + money(p.getDouble("liq")), x + 4, ry + 4, TXT, false);
            g.drawString(font, signed(eq - m) + " RD", x + w - 150, ry + 4, eq >= m ? UP : DOWN, false);
            final int id = p.getInt("id");
            button(g, x + w - 64, ry + 1, 60, 14, "Fermer", false, () -> { CompoundTag a = new CompoundTag(); a.putInt("id", id); TradeClient.act("lev_close", a); });
            ry += 18;
        }
    }

    private void news(GuiGraphics g, CompoundTag s, int x, int y, int w) {
        long now = s.getLong("now");
        int ry = y;
        for (Tag t : s.getList("news", Tag.TAG_COMPOUND)) {
            CompoundTag n = (CompoundTag) t;
            double p = n.getDouble("pct");
            g.fill(x, ry, x + w, ry + 20, PANEL);
            g.drawString(font, ago(now - n.getLong("t")), x + 4, ry + 6, DIM, false);
            g.drawString(font, n.getString("a"), x + 50, ry + 6, ACCENT, false);
            g.drawString(font, n.getString("txt"), x + 90, ry + 6, TXT, false);
            g.drawString(font, pct(p), x + w - 50, ry + 6, p >= 0 ? UP : DOWN, false);
            ry += 22;
            if (ry > height - 20) break;
        }
    }

    private void ranking(GuiGraphics g, CompoundTag s, int x, int y, int w) {
        int half = w / 2 - 4;
        rankList(g, "MEILLEURS TRADERS DE LA SEMAINE", s.getList("lbWeek", Tag.TAG_COMPOUND), x, y, half, true);
        rankList(g, "LES PLUS RICHES (PATRIMOINE)", s.getList("lbWorth", Tag.TAG_COMPOUND), x + half + 8, y, half, false);
        ListTag lw = s.getList("lastWeek", Tag.TAG_COMPOUND);
        if (!lw.isEmpty()) {
            int ry = y + 14 + 10 * 16 + 10;
            g.drawString(font, "Semaine dernière : 1er " + lw.getCompound(0).getString("n") + " (" + signed(lw.getCompound(0).getDouble("v")) + " RD) — titre « Loup de la Bourse »", x, ry, GOLD, false);
        }
    }

    private void rankList(GuiGraphics g, String title, ListTag l, int x, int y, int w, boolean signedV) {
        g.drawString(font, title, x, y, GOLD, false);
        for (int i = 0; i < l.size(); i++) {
            CompoundTag e = l.getCompound(i);
            int ry = y + 14 + i * 16;
            g.fill(x, ry, x + w, ry + 14, PANEL);
            g.drawString(font, (i + 1) + ". " + e.getString("n"), x + 4, ry + 3, i == 0 ? GOLD : TXT, false);
            double v = e.getDouble("v");
            String vs = (signedV ? signed(v) : money(v)) + " RD";
            g.drawString(font, vs, x + w - font.width(vs) - 4, ry + 3, signedV ? (v >= 0 ? UP : DOWN) : TXT, false);
        }
    }

    private void bank(GuiGraphics g, CompoundTag me, int x, int y, int w) {
        g.drawString(font, "BUREAU DE CHANGE  (2 % de frais)", x, y, GOLD, false);
        g.drawString(font, "Pièces REBIRTH+ : " + me.getLong("coins") + "    •    Compte de Bourse : " + money(me.getDouble("cash")) + " RD", x, y + 14, TXT, false);
        g.drawString(font, "Montant :", x, y + 34, DIM, false);
        amount.setX(x + 50); amount.setY(y + 30); amount.setWidth(100); amount.visible = true;
        button(g, x + 160, y + 30, 120, 16, "Pièces → RD", false, () -> { CompoundTag a = new CompoundTag(); a.putLong("v", (long) amountValue()); TradeClient.act("ex_in", a); });
        button(g, x + 286, y + 30, 120, 16, "RD → Pièces", false, () -> { CompoundTag a = new CompoundTag(); a.putDouble("v", amountValue()); TradeClient.act("ex_out", a); });
        g.drawString(font, "BILLETS  (clic droit avec un billet en main pour le redéposer)", x, y + 62, GOLD, false);
        int[] denoms = {10, 50, 100, 500, 1000};
        for (int i = 0; i < denoms.length; i++) {
            final int d = denoms[i];
            int ry = y + 76 + i * 20;
            g.fill(x, ry, x + 300, ry + 18, PANEL);
            g.drawString(font, "Billet de " + d + " RD", x + 6, ry + 5, TXT, false);
            button(g, x + 150, ry + 2, 70, 14, "Retirer 1", false, () -> withdraw(d, 1));
            button(g, x + 224, ry + 2, 72, 14, "Retirer 10", false, () -> withdraw(d, 10));
        }
    }

    private void withdraw(int d, int n) { CompoundTag a = new CompoundTag(); a.putInt("d", d); a.putInt("n", n); TradeClient.act("withdraw", a); }

    private void send(String action, String id, double v, int l) {
        CompoundTag a = new CompoundTag();
        a.putString("a", id); a.putDouble("v", v); a.putInt("l", l);
        TradeClient.act(action, a);
    }

    private void sendSell(double f) { CompoundTag a = new CompoundTag(); a.putString("a", sel); a.putDouble("f", f); TradeClient.act("sell", a); }

    private void button(GuiGraphics g, int x, int y, int w, int h, String label, boolean on, Runnable r) {
        g.fill(x, y, x + w, y + h, on ? ACCENT : 0xFF1F2937);
        g.fill(x, y + h - 1, x + w, y + h, 0xFF000000);
        g.drawString(font, label, x + (w - font.width(label)) / 2, y + (h - 8) / 2, 0xFFFFFFFF, false);
        btns.add(new Btn(x, y, w, h, r));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (super.mouseClicked(mx, my, b)) return true;
        for (int i = btns.size() - 1; i >= 0; i--) {
            Btn bt = btns.get(i);
            if (mx >= bt.x && mx < bt.x + bt.w && my >= bt.y && my < bt.y + bt.h) {
                bt.r.run();
                minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1f));
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double d) {
        scroll -= (int) Math.signum(d);
        return true;
    }

    // ------------------------------------------------------------------ format
    static String money(double v) {
        String f = Math.abs(v) >= 1000 ? "%,.0f" : Math.abs(v) >= 10 ? "%,.2f" : "%,.3f";
        return String.format(Locale.FRANCE, f, v).replace(' ', ' ').replace(' ', ' ');
    }

    static String signed(double v) { return (v >= 0 ? "+" : "") + money(v); }

    static String pct(double v) { return (v >= 0 ? "+" : "") + String.format(Locale.FRANCE, "%.2f", v) + " %"; }

    static String ago(long s) { return s < 60 ? s + " s" : s < 3600 ? s / 60 + " min" : s / 3600 + " h"; }
}
