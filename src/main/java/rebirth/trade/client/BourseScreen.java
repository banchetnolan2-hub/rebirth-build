package rebirth.trade.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import rebirth.trade.RebirthTrade;
import rebirth.trade.market.TradeShop;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * v2 : l'appli Bourse, refaite de zero, facon appli de banque moderne (fond clair, grosses cartes, gros chiffres).
 * S'ouvre depuis le PC REBIRTH (appli « Bourse »). Le distributeur de billets et le terminal de paiement l'ouvrent sur le portefeuille.
 */
public class BourseScreen extends Screen {
    // couleurs (theme clair)
    static final int BG = 0xFFF2F4F8, CARD = 0xFFFFFFFF, LINE = 0xFFE3E7EF, TXT = 0xFF111827, DIM = 0xFF6B7280, FAINT = 0xFFA3AAB8,
            GREEN = 0xFF16A34A, GREEN_BG = 0xFFDCFCE7, RED = 0xFFDC2626, RED_BG = 0xFFFEE2E2, ACC = 0xFF4F46E5, ACC_BG = 0xFFEEF2FF;

    private final Screen back;
    private final boolean bankOnly;
    private String tab;
    /** valeur ouverte en detail ("" = aucune) */
    private String detail = "";
    private String tf = "m";
    private EditBox amount;
    private int scroll;
    private final long opened = System.currentTimeMillis();
    private final List<Hit> hits = new ArrayList<>();
    private int mx, my;
    /** v2 : l'appli est dessinee sur un canevas d'au moins 600 x 340, reduit si l'ecran est plus petit */
    private float k = 1;
    private int W, H;

    private record Hit(int x, int y, int w, int h, Runnable r) {}

    /** depuis le PC (back = l'ecran du PC) */
    public BourseScreen(Screen back) { this(back, ""); }

    public BourseScreen(Screen back, String app) {
        super(Component.literal("Bourse"));
        this.back = back;
        this.bankOnly = app.equals("bank");
        this.tab = bankOnly ? "wallet" : "market";
    }

    @Override
    protected void init() {
        amount = new EditBox(font, 0, 0, 120, 16, Component.literal("Montant"));
        amount.setMaxLength(12);
        amount.setHint(Component.literal("Montant…"));
        amount.setFilter(s -> s.isEmpty() || s.matches("[0-9]{0,9}([.,][0-9]{0,2})?"));
        amount.setVisible(false);
        addWidget(amount);
        TradeClient.act("open");
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void onClose() {
        TradeClient.act("close");
        Minecraft.getInstance().setScreen(back);
    }

    // ------------------------------------------------------------------ donnees
    private static CompoundTag st() { return TradeClient.state; }

    private static CompoundTag me() { return st().getCompound("me"); }

    private static List<CompoundTag> assets() {
        List<CompoundTag> l = new ArrayList<>();
        for (Tag t : st().getList("assets", Tag.TAG_COMPOUND)) l.add((CompoundTag) t);
        return l;
    }

    private static CompoundTag asset(String id) {
        for (CompoundTag a : assets()) if (a.getString("id").equals(id)) return a;
        return null;
    }

    private static CompoundTag hold(String id) {
        for (Tag t : me().getList("hold", Tag.TAG_COMPOUND)) if (((CompoundTag) t).getString("a").equals(id)) return (CompoundTag) t;
        return null;
    }

    /** gain du jour : variation sur 24 h de ce qu'on possede */
    private static double dayGain() {
        double g = 0;
        for (Tag t : me().getList("hold", Tag.TAG_COMPOUND)) {
            CompoundTag h = (CompoundTag) t;
            CompoundTag a = asset(h.getString("a"));
            if (a == null) continue;
            double v = h.getDouble("q") * a.getDouble("p"), ch = a.getDouble("ch");
            g += v - v / (1 + ch / 100);
        }
        return g;
    }

    private double typed() {
        try { return Double.parseDouble(amount.getValue().replace(',', '.')); } catch (Exception e) { return 0; }
    }

    // ------------------------------------------------------------------ dessin : outils
    static String fmt(double v) { return String.format(Locale.FRANCE, "%,.2f", v).replace(' ', ' ').replace(' ', ' '); }

    static String fmt0(double v) { return String.format(Locale.FRANCE, "%,.0f", v).replace(' ', ' ').replace(' ', ' '); }

    static String pct(double v) { return (v >= 0 ? "+" : "") + String.format(Locale.FRANCE, "%.2f", v) + " %"; }

    private void round(GuiGraphics g, int x, int y, int w, int h, int r, int c) {
        r = Math.min(r, Math.min(w, h) / 2);
        g.fill(x + r, y, x + w - r, y + h, c);
        g.fill(x, y + r, x + r, y + h - r, c);
        g.fill(x + w - r, y + r, x + w, y + h - r, c);
        for (int i = 0; i < r; i++) {
            int d = r - (int) Math.round(Math.sqrt(r * r - (r - i - 0.5) * (r - i - 0.5)));
            g.fill(x + d, y + i, x + r, y + i + 1, c);
            g.fill(x + w - r, y + i, x + w - d, y + i + 1, c);
            g.fill(x + d, y + h - i - 1, x + r, y + h - i, c);
            g.fill(x + w - r, y + h - i - 1, x + w - d, y + h - i, c);
        }
    }

    private void card(GuiGraphics g, int x, int y, int w, int h) {
        round(g, x, y + 1, w, h, 8, 0x14000000);
        round(g, x, y, w, h, 8, CARD);
    }

    private void text(GuiGraphics g, String s, int x, int y, int c, float sc) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(sc, sc, 1);
        g.drawString(font, s, 0, 0, c, false);
        g.pose().popPose();
    }

    private int tw(String s, float sc) { return Math.round(font.width(s) * sc); }

    private boolean hover(int x, int y, int w, int h) { return mx >= x && my >= y && mx < x + w && my < y + h; }

    private void hit(int x, int y, int w, int h, Runnable r) { hits.add(new Hit(x, y, w, h, r)); }

    private void button(GuiGraphics g, int x, int y, int w, int h, String label, int bg, int fg, Runnable r) {
        boolean hv = hover(x, y, w, h);
        round(g, x, y, w, h, Math.min(8, h / 2), hv ? mix(bg, 0xFF000000, 0.08f) : bg);
        g.drawString(font, label, x + (w - font.width(label)) / 2, y + (h - 8) / 2 + 1, fg, false);
        hit(x, y, w, h, r);
    }

    private void pill(GuiGraphics g, int x, int y, double ch, float sc) {
        String s = (ch >= 0 ? "▲ " : "▼ ") + pct(ch).replace("+", "").replace("-", "");
        int w = tw(s, sc) + 8;
        round(g, x, y, w, Math.round(11 * sc) + 2, 5, ch >= 0 ? GREEN_BG : RED_BG);
        text(g, s, x + 4, y + 2, ch >= 0 ? GREEN : RED, sc);
    }

    static int mix(int a, int b, float t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return 0xFF000000 | (Math.round(ar + (br - ar) * t) << 16) | (Math.round(ag + (bg - ag) * t) << 8) | Math.round(ab + (bb - ab) * t);
    }

    private static float[] floats(int[] bits) {
        float[] f = new float[bits.length];
        for (int i = 0; i < bits.length; i++) f[i] = Float.intBitsToFloat(bits[i]);
        return f;
    }

    /** courbe (avec aire coloree) dans un rectangle */
    private void line(GuiGraphics g, float[] v, int x, int y, int w, int h, int col, boolean area) {
        if (v.length < 2) { text(g, "En attente des premiers cours…", x + 4, y + h / 2 - 4, FAINT, 0.8f); return; }
        float min = Float.MAX_VALUE, max = -Float.MAX_VALUE;
        for (float f : v) { min = Math.min(min, f); max = Math.max(max, f); }
        if (max - min < 1e-6) { max += 1; min -= 1; }
        int prevY = -1;
        for (int px = 0; px < w; px++) {
            float t = px / (float) (w - 1) * (v.length - 1);
            int i = Math.min(v.length - 2, (int) t);
            float val = v[i] + (v[i + 1] - v[i]) * (t - i);
            int py = y + h - 1 - Math.round((val - min) / (max - min) * (h - 1));
            if (area) g.fill(x + px, py, x + px + 1, y + h, (col & 0xFFFFFF) | 0x22000000);
            int a = prevY < 0 ? py : Math.min(prevY, py), b = prevY < 0 ? py + 1 : Math.max(prevY, py) + 1;
            g.fill(x + px, a, x + px + 1, b + (area ? 1 : 0), col);
            prevY = py;
        }
    }

    // ------------------------------------------------------------------ rendu
    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        k = Math.min(1f, Math.min(width / 600f, height / 340f));
        W = Math.round(width / k); H = Math.round(height / k);
        mx = Math.round(mouseX / k); my = Math.round(mouseY / k);
        g.pose().pushPose();
        g.pose().scale(k, k, 1);
        try { draw(g, pt); } finally { g.pose().popPose(); }
    }

    private void draw(GuiGraphics g, float pt) {
        hits.clear();
        amount.setVisible(false);
        g.fill(0, 0, W, H, BG);
        // barre du haut
        g.fill(0, 0, W, 30, CARD);
        g.fill(0, 30, W, 31, LINE);
        round(g, 10, 7, 16, 16, 5, ACC);
        g.drawString(font, "$", 15, 11, 0xFFFFFFFF, false);
        g.drawString(font, "Bourse", 32, 11, TXT, false);
        int tx = 90;
        String[][] tabs = bankOnly ? new String[][]{{"wallet", "Portefeuille"}} : new String[][]{{"market", "Marché"}, {"wallet", "Portefeuille"}, {"ranking", "Classement"}, {"shop", "Boutique"}};
        for (String[] t : tabs) {
            int w = font.width(t[1]) + 18;
            boolean on = tab.equals(t[0]);
            if (on) round(g, tx, 6, w, 18, 9, ACC_BG);
            else if (hover(tx, 6, w, 18)) round(g, tx, 6, w, 18, 9, 0xFFF3F4F6);
            g.drawString(font, t[1], tx + 9, 11, on ? ACC : DIM, false);
            String id = t[0];
            hit(tx, 6, w, 18, () -> { tab = id; detail = ""; scroll = 0; amount.setValue(""); click(); });
            tx += w + 4;
        }
        String bal = fmt(me().getDouble("cash")) + " RD";
        int bw = font.width(bal) + 16;
        round(g, W - bw - 34, 6, bw, 18, 9, 0xFFF3F4F6);
        g.drawString(font, bal, W - bw - 26, 11, TXT, false);
        button(g, W - 26, 6, 18, 18, "✕", 0xFFF3F4F6, DIM, this::onClose);

        if (st().isEmpty()) { text(g, "Connexion à la Bourse…", W / 2 - 50, H / 2, DIM, 1f); return; }
        int top = 40;
        switch (tab) {
            case "market" -> { if (detail.isEmpty()) market(g, top); else detail(g, top); }
            case "wallet" -> wallet(g, top);
            case "ranking" -> ranking(g, top);
            case "shop" -> shop(g, top);
            default -> {}
        }
        float intro = Math.min(1, (System.currentTimeMillis() - opened) / 250f);
        if (amount.isVisible()) amount.render(g, mx, my, pt);
        if (intro < 1) g.fill(0, 0, W, H, ((int) ((1 - intro) * 255) << 24) | 0xF2F4F8);
    }

    // ------------------------------------------------------------------ Marche (accueil)
    private void market(GuiGraphics g, int top) {
        int pad = 12, newsW = Math.max(140, Math.min(220, (W - pad * 3) / 4)), mainW = W - pad * 3 - newsW;
        int x = pad, y = top;
        // carte patrimoine
        card(g, x, y, mainW, 58);
        text(g, "Ton patrimoine", x + 14, y + 9, DIM, 0.85f);
        String worth = fmt(me().getDouble("worth")) + " RD";
        text(g, worth, x + 14, y + 20, TXT, 1.7f);
        double day = dayGain();
        text(g, (day >= 0 ? "▲ +" : "▼ ") + fmt(day) + " RD aujourd'hui", x + 14, y + 40, day >= 0 ? GREEN : RED, 0.8f);
        String cash = "Disponible : " + fmt(me().getDouble("cash")) + " RD";
        text(g, cash, x + mainW - tw(cash, 0.75f) - 14, y + 12, DIM, 0.75f);
        double wkv = me().getDouble("week");
        String wk = "Semaine : " + (wkv >= 0 ? "+" : "") + fmt(wkv) + " RD";
        text(g, wk, x + mainW - tw(wk, 0.75f) - 14, y + 24, wkv >= 0 ? GREEN : RED, 0.75f);
        // les 8 valeurs en cartes
        List<CompoundTag> as = assets();
        int cols = 4, gap = 8, cw = (mainW - gap * (cols - 1)) / cols, chh = Math.max(64, Math.min(92, (H - y - 70 - gap) / 2 - gap));
        int gy = y + 58 + 10;
        text(g, "Marché", x + 2, gy, TXT, 1.1f);
        text(g, "Clique sur une valeur pour acheter ou vendre", x + 50, gy + 2, FAINT, 0.75f);
        gy += 14;
        for (int i = 0; i < as.size(); i++) {
            CompoundTag a = as.get(i);
            int cx = x + (i % cols) * (cw + gap), cy = gy + (i / cols) * (chh + gap);
            boolean hv = hover(cx, cy, cw, chh);
            card(g, cx, cy, cw, chh);
            if (hv) round(g, cx, cy, cw, chh, 8, 0x084F46E5);
            boolean crypto = a.getString("k").equals("crypto");
            round(g, cx + 10, cy + 10, 22, 22, 11, crypto ? 0xFFFEF3C7 : ACC_BG);
            String sym = a.getString("id").substring(0, 1);
            g.drawString(font, sym, cx + 21 - font.width(sym) / 2, cy + 17, crypto ? 0xFFD97706 : ACC, false);
            text(g, a.getString("id"), cx + 38, cy + 11, TXT, 1f);
            text(g, cut(a.getString("n"), cw - 46, 0.7f), cx + 38, cy + 22, DIM, 0.7f);
            text(g, fmt(a.getDouble("p")) + " RD", cx + 10, cy + 38, TXT, 1.2f);
            pill(g, cx + 10, cy + 52, a.getDouble("ch"), 0.75f);
            float[] sp = floats(a.getIntArray("sp"));
            int lx = cx + 10, lw = cw - 20, ly = cy + 66, lh = chh - 72;
            if (lh > 6) line(g, sp, lx, ly, lw, lh, a.getDouble("ch") >= 0 ? GREEN : RED, true);
            CompoundTag h = hold(a.getString("id"));
            if (h != null) { round(g, cx + cw - 16, cy + 8, 8, 8, 4, ACC); }
            String id = a.getString("id");
            hit(cx, cy, cw, chh, () -> openDetail(id));
        }
        // actualites
        int nx = pad * 2 + mainW;
        card(g, nx, top, newsW, H - top - pad);
        text(g, "Actualités", nx + 12, top + 10, TXT, 1.1f);
        int ny = top + 26;
        long now = st().getLong("now");
        for (Tag t : st().getList("news", Tag.TAG_COMPOUND)) {
            CompoundTag n = (CompoundTag) t;
            if (ny > H - pad - 30) break;
            double p = n.getDouble("pct");
            round(g, nx + 12, ny, 3, 24, 1, p >= 0 ? GREEN : RED);
            text(g, n.getString("a") + "  " + pct(p) + "  •  " + ago(now - n.getLong("t")), nx + 20, ny, p >= 0 ? GREEN : RED, 0.7f);
            List<String> lines = wrap(n.getString("txt"), newsW - 34, 0.75f);
            for (int k = 0; k < Math.min(2, lines.size()); k++) text(g, lines.get(k), nx + 20, ny + 9 + k * 8, TXT, 0.75f);
            ny += 13 + Math.min(2, lines.size()) * 8 + 6;
        }
    }

    private static String ago(long s) {
        if (s < 60) return "à l'instant";
        if (s < 3600) return "il y a " + s / 60 + " min";
        return "il y a " + s / 3600 + " h";
    }

    private void openDetail(String id) {
        detail = id;
        tf = "m";
        amount.setValue("");
        CompoundTag t = new CompoundTag();
        t.putString("a", id); t.putString("tf", tf);
        TradeClient.act("sel", t);
        click();
    }

    // ------------------------------------------------------------------ detail d'une valeur : graphique + acheter / vendre
    private void detail(GuiGraphics g, int top) {
        CompoundTag a = asset(detail);
        if (a == null) { detail = ""; return; }
        int pad = 12, sideW = Math.max(170, W / 3), mainW = W - pad * 3 - sideW;
        int x = pad, y = top;
        button(g, x, y, 70, 16, "‹ Marché", CARD, DIM, () -> { detail = ""; click(); });
        y += 22;
        card(g, x, y, mainW, H - y - pad);
        text(g, a.getString("n"), x + 14, y + 10, DIM, 0.9f);
        text(g, a.getString("id") + "  —  " + a.getString("s"), x + 14, y + 22, FAINT, 0.75f);
        text(g, fmt(a.getDouble("p")) + " RD", x + 14, y + 34, TXT, 2.2f);
        pill(g, x + 18 + tw(fmt(a.getDouble("p")) + " RD", 2.2f), y + 40, a.getDouble("ch"), 0.85f);
        // choix de l'echelle
        String[][] tfs = {{"m", "1 min"}, {"h", "1 heure"}};
        int bx = x + mainW - 14;
        for (int i = tfs.length - 1; i >= 0; i--) {
            String[] t = tfs[i];
            int w = font.width(t[1]) + 14;
            bx -= w + 4;
            boolean on = tf.equals(t[0]);
            button(g, bx, y + 10, w, 16, t[1], on ? ACC_BG : 0xFFF3F4F6, on ? ACC : DIM, () -> {
                tf = t[0];
                CompoundTag q = new CompoundTag();
                q.putString("a", detail); q.putString("tf", tf);
                TradeClient.act("sel", q);
                click();
            });
        }
        // graphique (cours de cloture)
        CompoundTag ch = st().getCompound("chart");
        int gx = x + 14, gyy = y + 64, gw = mainW - 28, gh = H - gyy - pad - 14;
        if (ch.getString("id").equals(detail) && ch.getString("tf").equals(tf)) {
            ListTag cs = ch.getList("c", Tag.TAG_LIST);
            float[] v = new float[cs.size()];
            for (int i = 0; i < cs.size(); i++) v[i] = cs.getList(i).getFloat(3);
            for (int k = 1; k < 4; k++) g.fill(gx, gyy + gh * k / 4, gx + gw, gyy + gh * k / 4 + 1, 0xFFF1F3F7);
            line(g, v, gx, gyy, gw, gh, a.getDouble("ch") >= 0 ? GREEN : RED, true);
            if (v.length > 1) {
                float mn = Float.MAX_VALUE, mxv = -Float.MAX_VALUE;
                for (float f : v) { mn = Math.min(mn, f); mxv = Math.max(mxv, f); }
                text(g, fmt(mxv), gx + gw - tw(fmt(mxv), 0.7f), gyy - 9, FAINT, 0.7f);
                text(g, fmt(mn), gx + gw - tw(fmt(mn), 0.7f), gyy + gh + 3, FAINT, 0.7f);
            }
        } else text(g, "Chargement du graphique…", gx + 4, gyy + gh / 2, FAINT, 0.9f);

        // panneau d'achat / vente
        int sx = pad * 2 + mainW, sy = top;
        card(g, sx, sy, sideW, H - sy - pad);
        int yy = sy + 12;
        text(g, "Ce que tu possèdes", sx + 14, yy, DIM, 0.85f);
        CompoundTag h = hold(detail);
        double q = h == null ? 0 : h.getDouble("q"), cost = h == null ? 0 : h.getDouble("c"), val = q * a.getDouble("p");
        text(g, h == null ? "Rien pour l'instant" : fmt(val) + " RD", sx + 14, yy + 12, TXT, 1.4f);
        if (h != null) {
            double pnl = val - cost;
            text(g, String.format(Locale.FRANCE, "%.4f", q) + " parts  •  " + (pnl >= 0 ? "+" : "") + fmt(pnl) + " RD (" + pct(cost > 0 ? pnl / cost * 100 : 0) + ")",
                    sx + 14, yy + 28, pnl >= 0 ? GREEN : RED, 0.72f);
        }
        yy += 46;
        g.fill(sx + 14, yy, sx + sideW - 14, yy + 1, LINE);
        yy += 10;
        text(g, "Montant en RD", sx + 14, yy, DIM, 0.85f);
        yy += 12;
        amount.setX(sx + 14);
        amount.setY(yy);
        amount.setWidth(sideW - 28 - 44);
        amount.setVisible(true);
        button(g, sx + sideW - 14 - 40, yy - 1, 40, 18, "Max", 0xFFF3F4F6, DIM, () -> {
            amount.setValue(String.format(Locale.ROOT, "%.2f", Math.max(0, me().getDouble("cash"))));
        });
        yy += 22;
        text(g, "Disponible : " + fmt(me().getDouble("cash")) + " RD  •  frais 0,5 %", sx + 14, yy, FAINT, 0.72f);
        yy += 14;
        int half = (sideW - 28 - 6) / 2;
        button(g, sx + 14, yy, half, 24, "Acheter", GREEN, 0xFFFFFFFF, () -> trade("buy"));
        button(g, sx + 20 + half, yy, half, 24, "Vendre", RED, 0xFFFFFFFF, () -> trade("sell_rd"));
        yy += 30;
        if (h != null) button(g, sx + 14, yy, sideW - 28, 16, "Tout vendre (" + fmt(val) + " RD)", 0xFFF3F4F6, RED, () -> {
            CompoundTag t = new CompoundTag();
            t.putString("a", detail); t.putDouble("f", 1);
            TradeClient.act("sell", t);
            click();
        });
        yy += 26;
        // actualites de cette valeur
        text(g, "Actualités " + detail, sx + 14, yy, DIM, 0.85f);
        yy += 12;
        long now = st().getLong("now");
        for (Tag t : st().getList("news", Tag.TAG_COMPOUND)) {
            CompoundTag n = (CompoundTag) t;
            if (!n.getString("a").equals(detail)) continue;
            if (yy > H - pad - 20) break;
            double p = n.getDouble("pct");
            text(g, pct(p) + "  •  " + ago(now - n.getLong("t")), sx + 14, yy, p >= 0 ? GREEN : RED, 0.7f);
            List<String> lines = wrap(n.getString("txt"), sideW - 30, 0.72f);
            for (int k = 0; k < Math.min(2, lines.size()); k++) text(g, lines.get(k), sx + 14, yy + 9 + k * 8, TXT, 0.72f);
            yy += 12 + Math.min(2, lines.size()) * 8 + 4;
        }
    }

    private void trade(String action) {
        double v = typed();
        if (v <= 0) { Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6f, 0.5f)); return; }
        CompoundTag t = new CompoundTag();
        t.putString("a", detail); t.putDouble("v", v);
        TradeClient.act(action, t);
        amount.setValue("");
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.2f, 0.4f));
    }

    // ------------------------------------------------------------------ Portefeuille (banque + mes actions)
    private void wallet(GuiGraphics g, int top) {
        int pad = 12, colW = (W - pad * 3) / 2;
        int x = pad, y = top;
        card(g, x, y, colW, 132);
        text(g, "Compte de Bourse", x + 14, y + 10, DIM, 0.9f);
        text(g, fmt(me().getDouble("cash")) + " RD", x + 14, y + 22, TXT, 2f);
        text(g, "Pièces REBIRTH+ : " + fmt0(me().getLong("coins")) + "  •  1 pièce = 1 RD (frais 2 %)", x + 14, y + 44, DIM, 0.75f);
        amount.setX(x + 14);
        amount.setY(y + 58);
        amount.setWidth(colW - 28);
        amount.setVisible(true);
        int half = (colW - 28 - 6) / 2;
        button(g, x + 14, y + 80, half, 20, "Pièces → RD", ACC, 0xFFFFFFFF, () -> {
            long v = (long) Math.floor(typed());
            if (v <= 0) return;
            CompoundTag t = new CompoundTag(); t.putLong("v", v);
            TradeClient.act("ex_in", t); amount.setValue(""); click();
        });
        button(g, x + 20 + half, y + 80, half, 20, "RD → Pièces", 0xFFF3F4F6, ACC, () -> {
            double v = typed();
            if (v <= 0) return;
            CompoundTag t = new CompoundTag(); t.putDouble("v", v);
            TradeClient.act("ex_out", t); amount.setValue(""); click();
        });
        // billets
        text(g, "Retirer un billet :", x + 14, y + 108, DIM, 0.75f);
        int bx = x + 14 + tw("Retirer un billet :", 0.75f) + 6;
        for (int d : RebirthTrade.DENOMS) {
            String s = d + "";
            int w = font.width(s) + 12;
            button(g, bx, y + 104, w, 16, s, 0xFFFEF3C7, 0xFFB45309, () -> {
                CompoundTag t = new CompoundTag(); t.putInt("d", d); t.putInt("n", 1);
                TradeClient.act("withdraw", t); click();
            });
            bx += w + 4;
        }
        // resume
        int ry = y + 140;
        card(g, x, ry, colW, H - ry - pad);
        text(g, "Résumé", x + 14, ry + 10, DIM, 0.9f);
        String[][] rows = {
                {"Patrimoine total", fmt(me().getDouble("worth")) + " RD"},
                {"Gain du jour", (dayGain() >= 0 ? "+" : "") + fmt(dayGain()) + " RD"},
                {"Gain de la semaine", (me().getDouble("week") >= 0 ? "+" : "") + fmt(me().getDouble("week")) + " RD"},
                {"Gain total", (me().getDouble("total") >= 0 ? "+" : "") + fmt(me().getDouble("total")) + " RD"}};
        for (int i = 0; i < rows.length; i++) {
            int yy = ry + 26 + i * 16;
            text(g, rows[i][0], x + 14, yy, DIM, 0.85f);
            text(g, rows[i][1], x + colW - 14 - tw(rows[i][1], 0.85f), yy, i == 0 ? TXT : rows[i][1].startsWith("-") ? RED : GREEN, 0.85f);
        }
        // mes actions
        int x2 = pad * 2 + colW;
        card(g, x2, y, colW, H - y - pad);
        text(g, "Mes actions", x2 + 14, y + 10, TXT, 1.1f);
        ListTag hs = me().getList("hold", Tag.TAG_COMPOUND);
        if (hs.isEmpty()) text(g, bankOnly ? "Tu n'as pas encore d'actions." : "Tu n'as pas encore d'actions : va dans Marché.", x2 + 14, y + 30, FAINT, 0.85f);
        int yy = y + 28;
        for (Tag t : hs) {
            CompoundTag h = (CompoundTag) t;
            CompoundTag a = asset(h.getString("a"));
            if (a == null || yy > H - pad - 30) continue;
            double val = h.getDouble("q") * a.getDouble("p"), pnl = val - h.getDouble("c");
            boolean hv = !bankOnly && hover(x2 + 8, yy - 3, colW - 16, 26);
            if (hv) round(g, x2 + 8, yy - 3, colW - 16, 26, 6, 0xFFF5F6FA);
            text(g, a.getString("id"), x2 + 14, yy, TXT, 1f);
            text(g, cut(a.getString("n"), colW / 2 - 20, 0.7f), x2 + 14, yy + 11, DIM, 0.7f);
            String vs = fmt(val) + " RD";
            text(g, vs, x2 + colW - 14 - tw(vs, 1f), yy, TXT, 1f);
            String ps = (pnl >= 0 ? "+" : "") + fmt(pnl) + " RD";
            text(g, ps, x2 + colW - 14 - tw(ps, 0.75f), yy + 11, pnl >= 0 ? GREEN : RED, 0.75f);
            if (!bankOnly) {
                String id = a.getString("id");
                hit(x2 + 8, yy - 3, colW - 16, 26, () -> { tab = "market"; openDetail(id); });
            }
            yy += 30;
        }
    }

    // ------------------------------------------------------------------ Classement
    private void ranking(GuiGraphics g, int top) {
        int pad = 12, colW = (W - pad * 3) / 2;
        board(g, pad, top, colW, "Meilleurs traders de la semaine", st().getList("lbWeek", Tag.TAG_COMPOUND), true);
        board(g, pad * 2 + colW, top, colW, "Plus gros patrimoines", st().getList("lbWorth", Tag.TAG_COMPOUND), false);
    }

    private void board(GuiGraphics g, int x, int y, int w, String title, ListTag l, boolean gain) {
        card(g, x, y, w, H - y - 12);
        text(g, title, x + 14, y + 10, TXT, 1.1f);
        if (gain) text(g, "Le 1er du lundi gagne le titre « Loup de la Bourse »", x + 14, y + 22, FAINT, 0.7f);
        String meName = Minecraft.getInstance().player == null ? "" : Minecraft.getInstance().player.getGameProfile().getName();
        int[] medal = {0xFFFACC15, 0xFFCBD5E1, 0xFFD97706};
        for (int i = 0; i < l.size(); i++) {
            CompoundTag e = l.getCompound(i);
            int yy = y + 36 + i * 22;
            if (yy > H - 40) break;
            boolean mine = e.getString("n").equals(meName);
            if (mine) round(g, x + 8, yy - 4, w - 16, 20, 6, ACC_BG);
            round(g, x + 14, yy - 1, 14, 14, 7, i < 3 ? medal[i] : 0xFFF3F4F6);
            String r = (i + 1) + "";
            g.drawString(font, r, x + 21 - font.width(r) / 2, yy + 2, i < 3 ? 0xFFFFFFFF : DIM, false);
            text(g, e.getString("n"), x + 36, yy + 2, TXT, 1f);
            double v = e.getDouble("v");
            String vs = (gain && v >= 0 ? "+" : "") + fmt(v) + " RD";
            text(g, vs, x + w - 14 - tw(vs, 1f), yy + 2, gain ? (v >= 0 ? GREEN : RED) : TXT, 1f);
        }
        if (l.isEmpty()) text(g, "Personne pour l'instant", x + 14, y + 40, FAINT, 0.85f);
    }

    // ------------------------------------------------------------------ Boutique (deco et accessoires en RD)
    private void shop(GuiGraphics g, int top) {
        int pad = 12;
        text(g, "Boutique de la Bourse", pad + 2, top, TXT, 1.1f);
        text(g, "Déco et accessoires, payés en RD", pad + 2, top + 12, FAINT, 0.75f);
        int cols = Math.max(3, (W - pad * 2) / 120), gap = 8, cw = (W - pad * 2 - gap * (cols - 1)) / cols, chh = 46;
        int i = 0;
        for (var e : TradeShop.PRICES.entrySet()) {
            var item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(RebirthTrade.MODID, e.getKey()));
            if (item == null) continue;
            int cx = pad + (i % cols) * (cw + gap), cy = top + 28 + (i / cols) * (chh + gap) - scroll;
            i++;
            if (cy < top + 20 || cy + chh > H - 6) continue;
            card(g, cx, cy, cw, chh);
            ItemStack s = new ItemStack(item);
            g.renderItem(s, cx + 10, cy + 15);
            text(g, cut(s.getHoverName().getString(), cw - 40, 0.8f), cx + 32, cy + 10, TXT, 0.8f);
            text(g, fmt0(e.getValue()) + " RD", cx + 32, cy + 22, ACC, 0.9f);
            boolean can = me().getDouble("cash") >= e.getValue();
            String id = e.getKey();
            button(g, cx + cw - 52, cy + 26, 44, 14, "Acheter", can ? ACC : 0xFFE5E7EB, can ? 0xFFFFFFFF : FAINT, () -> {
                CompoundTag t = new CompoundTag(); t.putString("id", id); t.putInt("n", 1);
                TradeClient.act("shop_buy", t); click();
            });
        }
    }

    // ------------------------------------------------------------------ texte
    private String cut(String s, int w, float sc) {
        if (tw(s, sc) <= w) return s;
        while (s.length() > 1 && tw(s + "…", sc) > w) s = s.substring(0, s.length() - 1);
        return s + "…";
    }

    private List<String> wrap(String s, int w, float sc) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String word : s.split(" ")) {
            String test = cur.length() == 0 ? word : cur + " " + word;
            if (tw(test, sc) > w && cur.length() > 0) { out.add(cur.toString()); cur = new StringBuilder(word); }
            else cur = new StringBuilder(test);
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }

    private void click() { Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.3f, 0.3f)); }

    // ------------------------------------------------------------------ entrees
    @Override
    public boolean mouseClicked(double rx, double ry, int b) {
        double x = rx / k, y = ry / k;
        if (amount.isVisible() && amount.mouseClicked(x, y, b)) { setFocused(amount); return true; }
        amount.setFocused(false);
        if (b == 0) for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (x >= h.x && y >= h.y && x < h.x + h.w && y < h.y + h.h) { h.r.run(); return true; }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double d) {
        if (tab.equals("shop")) { scroll = Math.max(0, scroll - (int) (d * 20)); return true; }
        return super.mouseScrolled(x, y, d);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (amount.isFocused()) {
            if (key == 256) { amount.setFocused(false); return true; }
            return amount.keyPressed(key, scan, mods) || true;
        }
        if (key == 256) {
            if (!detail.isEmpty()) { detail = ""; return true; }
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
}
