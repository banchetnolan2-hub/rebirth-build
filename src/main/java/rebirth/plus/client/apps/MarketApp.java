package rebirth.plus.client.apps;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import rebirth.plus.client.ClientHooks;
import rebirth.plus.client.ClientState;
import rebirth.plus.client.Draw;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Appli « Leboncoin » : annonces, encheres, offres, boite aux lettres, avis. */
final class MarketApp {
    private MarketApp() {}

    static final int ORANGE = 0xFFFF6E14;
    static String detail = null;
    static int sellSlot = -1, sellCount = 1, minutes = 60 * 24;
    static boolean sellAuction = false, sellOffers = true;
    static int buyNowMul = 0; // 0 = sans, sinon x1.5 / x2 / x3
    static final int[] DUR = {10, 60, 360, 1440, 4320, 10080};

    static CompoundTag mk() { return ClientState.market; }

    static String left(long end) {
        long ms = end - System.currentTimeMillis();
        if (ms <= 0) return "terminée";
        long m = ms / 60_000;
        if (m < 60) return m + " min";
        if (m < 1440) return (m / 60) + " h " + (m % 60) + " min";
        return (m / 1440) + " j " + ((m % 1440) / 60) + " h";
    }

    static String stars(String uuid) {
        CompoundTag r = mk().getCompound("rates").getCompound(uuid);
        if (r.getInt("n") == 0) return "nouveau vendeur";
        double avg = r.getInt("sum") / (double) r.getInt("n");
        return String.format(Locale.ROOT, "★ %.1f (%d avis)", avg, r.getInt("n"));
    }

    static CompoundTag find(String id) {
        for (var x : mk().getList("list", 10)) if (((CompoundTag) x).getString("id").equals(id)) return (CompoundTag) x;
        return null;
    }

    static void render(AppView v, GuiGraphics g) {
        String me = Minecraft.getInstance().player == null ? "" : Minecraft.getInstance().player.getStringUUID();
        if (detail != null) { detail(v, g, me); return; }
        int boxN = mk().getList("mail", 10).size() + mk().getList("torate", 10).size();
        String[][] tabs = {{"", "Annonces"}, {"sell", "Vendre"}, {"mine", "Mes ventes"}, {"box", "Boîte" + (boxN > 0 ? " (" + boxN + ")" : "")}};
        int per = v.wide ? 4 : 2, tw = (v.cw - 3 * (per - 1)) / per;
        for (int i = 0; i < tabs.length; i++) {
            String id = tabs[i][0];
            v.chip(g, v.cx + (i % per) * (tw + 3), v.cy + (i / per) * 16, tw, tabs[i][1], v.tab.equals(id), () -> { v.tab = id; v.scroll = 0; sellSlot = -1; v.click(); });
        }
        int top = v.cy + (tabs.length + per - 1) / per * 16 + 2;
        switch (v.tab) {
            case "sell" -> sell(v, g, top);
            case "mine" -> list(v, g, top, me, true);
            case "box" -> box(v, g, top);
            default -> list(v, g, top, me, false);
        }
    }

    // ------------------------------------------------------------------ annonces
    static void list(AppView v, GuiGraphics g, int top, String me, boolean mine) {
        String q = "";
        if (!mine) {
            Draw.round(g, v.cx, top, v.cw, 16, 6, v.CARD);
            v.box("mksearch", v.cx + 6, top + 4, v.cw - 12, 30, "🔍 Rechercher un objet…", null);
            q = v.boxValue().toLowerCase(Locale.ROOT).trim();
            top += 20;
        }
        int bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        List<CompoundTag> list = new ArrayList<>();
        for (var x : mk().getList("list", 10)) {
            CompoundTag l = (CompoundTag) x;
            if (mine != l.getString("s").equals(me)) continue;
            if (!q.isEmpty() && !ItemStack.of(l.getCompound("item")).getHoverName().getString().toLowerCase(Locale.ROOT).contains(q)) continue;
            list.add(l);
        }
        list.sort((a, b) -> Long.compare(b.getLong("t"), a.getLong("t")));
        if (list.isEmpty()) Draw.wrap(g, v.font, mine ? "Tu n'as rien en vente. Onglet « Vendre » pour poster une annonce." : "Aucune annonce pour l'instant.", v.cx + 2, y + 2, v.cw - 4, v.DIM, 3);
        for (CompoundTag l : list) {
            ItemStack it = ItemStack.of(l.getCompound("item"));
            boolean auc = l.getBoolean("auction");
            Draw.round(g, v.cx, y, v.cw, 32, 8, v.hover(v.cx, y, v.cw, 32) ? v.CARD2 : v.CARD);
            Draw.round(g, v.cx + 4, y + 4, 24, 24, 6, v.BG);
            g.renderItem(it, v.cx + 8, y + 8);
            g.renderItemDecorations(v.font, it, v.cx + 8, y + 8);
            g.drawString(v.font, Draw.cut(v.font, it.getHoverName().getString(), v.cw - 110), v.cx + 32, y + 5, v.TXT, false);
            String sub = auc ? "Enchère • " + left(l.getLong("end")) : l.getString("sn") + (l.getBoolean("offers") ? " • offres ok" : "");
            Draw.text(g, v.font, Draw.cut(v.font, sub, (int) ((v.cw - 110) / 0.7f)), v.cx + 32, y + 18, v.DIM, 0.7f, false);
            long price = auc && !l.getString("b").isEmpty() ? l.getLong("bid") : l.getLong("price");
            String ps = AppView.fmt(price) + " ◎";
            Draw.round(g, v.cx + v.cw - 70, y + 8, 64, 16, 6, auc ? 0xFF7C3AED : ORANGE);
            Draw.centered(g, v.font, ps, v.cx + v.cw - 38, y + 12, 0xFFFFFFFF, 0.8f, false);
            String id = l.getString("id");
            if (y >= top && y + 32 <= bottom) v.hit(v.cx, y, v.cw, 32, () -> { detail = id; v.click(); });
            y += 36;
        }
        v.endScroll(g, y, top, bottom);
    }

    // ------------------------------------------------------------------ fiche d'une annonce
    static void detail(AppView v, GuiGraphics g, String me) {
        CompoundTag l = find(detail);
        v.soft(g, v.cx, v.cy, 70, 15, "‹ Retour", () -> { detail = null; v.click(); });
        if (l == null) { Draw.wrap(g, v.font, "Cette annonce n'existe plus (vendue ou retirée).", v.cx + 2, v.cy + 24, v.cw - 4, v.DIM, 3); return; }
        int top = v.cy + 19, bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        ItemStack it = ItemStack.of(l.getCompound("item"));
        boolean auc = l.getBoolean("auction"), mine = l.getString("s").equals(me);
        Draw.round(g, v.cx, y, v.cw, 46, 10, v.CARD);
        g.pose().pushPose();
        g.pose().translate(v.cx + 8, y + 7, 0);
        g.pose().scale(2f, 2f, 1f);
        g.renderItem(it, 0, 0);
        g.pose().popPose();
        g.drawString(v.font, Draw.cut(v.font, it.getCount() + "× " + it.getHoverName().getString(), v.cw - 50), v.cx + 44, y + 8, v.TXT, false);
        Draw.text(g, v.font, "par " + l.getString("sn") + " • " + stars(l.getString("s")), v.cx + 44, y + 22, v.DIM, 0.7f, false);
        y += 50;
        if (!l.getString("desc").isEmpty()) { y = Draw.wrap(g, v.font, l.getString("desc"), v.cx + 2, y, v.cw - 4, v.TXT, 4) + 4; }
        long coins = ClientState.me.getLong("coins");
        if (auc) {
            boolean has = !l.getString("b").isEmpty();
            Draw.text(g, v.font, (has ? "Enchère actuelle : " + AppView.fmt(l.getLong("bid")) + " ◎ (" + l.getString("bn") + ")" : "Mise de départ : " + AppView.fmt(l.getLong("price")) + " ◎"), v.cx + 2, y, v.TXT, 0.85f, false);
            y += 11;
            Draw.text(g, v.font, "Fin dans " + left(l.getLong("end")) + " • " + l.getInt("bids") + " enchère(s)", v.cx + 2, y, v.DIM, 0.75f, false);
            y += 13;
            if (!mine) {
                long min = has ? l.getLong("bid") + Math.max(1, Math.round(l.getLong("bid") * 0.05)) : l.getLong("price");
                Draw.round(g, v.cx, y, v.cw - 76, 18, 6, v.CARD);
                v.box("num_bid", v.cx + 6, y + 5, v.cw - 88, 9, "min. " + min, null);
                v.button(g, v.cx + v.cw - 72, y, 72, 18, "Enchérir", 0xFF7C3AED, () -> {
                    long a; try { a = Long.parseLong(v.boxValue().trim()); } catch (Exception e) { a = min; }
                    CompoundTag t = new CompoundTag(); t.putString("id", l.getString("id")); t.putLong("amount", a);
                    ClientHooks.action("mk_bid", t); v.clearBox(); v.click();
                });
                y += 22;
                if (l.getLong("buyNow") > 0) {
                    v.button(g, v.cx, y, v.cw, 18, "Acheter maintenant : " + AppView.fmt(l.getLong("buyNow")) + " ◎", coins >= l.getLong("buyNow") ? ORANGE : 0xFF5A5A66, () -> { ClientHooks.action("mk_buy", "id", l.getString("id")); v.click(); });
                    y += 22;
                }
            }
        } else {
            Draw.text(g, v.font, "Prix : " + AppView.fmt(l.getLong("price")) + " ◎", v.cx + 2, y, v.TXT, 1f, false);
            y += 13;
            if (!mine) {
                v.button(g, v.cx, y, v.cw, 18, "Acheter : " + AppView.fmt(l.getLong("price")) + " ◎", coins >= l.getLong("price") ? ORANGE : 0xFF5A5A66, () -> { ClientHooks.action("mk_buy", "id", l.getString("id")); v.click(); });
                y += 22;
                if (l.getBoolean("offers")) {
                    Draw.round(g, v.cx, y, v.cw - 76, 18, 6, v.CARD);
                    v.box("num_offer", v.cx + 6, y + 5, v.cw - 88, 9, "Ton prix", null);
                    v.button(g, v.cx + v.cw - 72, y, 72, 18, "Proposer", 0xFF0EA5E9, () -> {
                        long a; try { a = Long.parseLong(v.boxValue().trim()); } catch (Exception e) { return; }
                        CompoundTag t = new CompoundTag(); t.putString("id", l.getString("id")); t.putLong("amount", a);
                        ClientHooks.action("mk_offer", t); v.clearBox(); v.click();
                    });
                    y += 22;
                }
            }
        }
        if (mine) {
            for (var x : l.getList("of", 10)) {
                CompoundTag o = (CompoundTag) x;
                Draw.round(g, v.cx, y, v.cw, 20, 6, v.CARD);
                Draw.text(g, v.font, o.getString("n") + " propose " + AppView.fmt(o.getLong("a")) + " ◎", v.cx + 6, y + 6, v.TXT, 0.75f, false);
                v.button(g, v.cx + v.cw - 74, y + 3, 34, 14, "Oui", 0xFF30D158, () -> { CompoundTag t = new CompoundTag(); t.putString("id", l.getString("id")); t.putString("u", o.getString("u")); ClientHooks.action("mk_accept", t); v.click(); });
                v.button(g, v.cx + v.cw - 37, y + 3, 34, 14, "Non", 0xFFFF3B30, () -> { CompoundTag t = new CompoundTag(); t.putString("id", l.getString("id")); t.putString("u", o.getString("u")); ClientHooks.action("mk_refuse", t); v.click(); });
                y += 23;
            }
            v.button(g, v.cx, y, v.cw, 18, "Retirer l'annonce", 0xFF5A5A66, () -> { ClientHooks.action("mk_cancel", "id", l.getString("id")); detail = null; v.click(); });
            y += 22;
        }
        if (v.admin) {
            v.button(g, v.cx, y, v.cw, 18, "Admin : retirer (remboursé)", 0xFFFF3B30, () -> { ClientHooks.action("mk_admdel", "id", l.getString("id")); detail = null; v.click(); });
            y += 22;
        }
        // avis sur le vendeur
        ListTag rev = mk().getCompound("rates").getCompound(l.getString("s")).getList("rev", 10);
        if (!rev.isEmpty()) {
            Draw.text(g, v.font, "AVIS SUR LE VENDEUR", v.cx + 2, y + 2, v.DIM, 0.7f, false);
            y += 12;
            for (int i = 0; i < Math.min(4, rev.size()); i++) {
                CompoundTag r = rev.getCompound(i);
                Draw.text(g, v.font, "★".repeat(r.getInt("s")) + "  " + r.getString("n") + (r.getString("x").isEmpty() ? "" : " : " + r.getString("x")), v.cx + 4, y, v.TXT, 0.7f, false);
                y += 10;
            }
        }
        v.endScroll(g, y + 4, top, bottom);
    }

    // ------------------------------------------------------------------ vendre
    static void sell(AppView v, GuiGraphics g, int top) {
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        var inv = mc.player.getInventory().items;
        int bottom = v.cy + v.ch;
        if (sellSlot < 0 || sellSlot >= inv.size() || inv.get(sellSlot).isEmpty()) {
            sellSlot = -1;
            Draw.text(g, v.font, "Choisis l'objet à vendre :", v.cx + 2, top + 2, v.DIM, 0.8f, false);
            int s = 20, per = Math.max(1, (v.cw + 2) / (s + 2));
            int k = 0;
            for (int i = 0; i < inv.size(); i++) {
                ItemStack st = inv.get(i);
                if (st.isEmpty()) continue;
                int x = v.cx + (k % per) * (s + 2), y = top + 14 + (k / per) * (s + 2);
                k++;
                Draw.round(g, x, y, s, s, 4, v.hover(x, y, s, s) ? v.CARD2 : v.CARD);
                g.renderItem(st, x + 2, y + 2);
                g.renderItemDecorations(v.font, st, x + 2, y + 2);
                int slot = i;
                v.hit(x, y, s, s, () -> { sellSlot = slot; sellCount = inv.get(slot).getCount(); v.click(); });
            }
            if (k == 0) Draw.wrap(g, v.font, "Ton inventaire est vide.", v.cx + 2, top + 16, v.cw - 4, v.DIM, 2);
            return;
        }
        ItemStack st = inv.get(sellSlot);
        int y = v.beginScroll(g, top, bottom);
        Draw.round(g, v.cx, y, v.cw, 26, 7, v.CARD);
        g.renderItem(st, v.cx + 5, y + 5);
        g.drawString(v.font, Draw.cut(v.font, st.getHoverName().getString(), v.cw - 110), v.cx + 26, y + 9, v.TXT, false);
        v.soft(g, v.cx + v.cw - 50, y + 6, 46, 14, "Changer", () -> { sellSlot = -1; v.click(); });
        y += 30;
        // quantite
        Draw.text(g, v.font, "Quantité : " + sellCount + " / " + st.getCount(), v.cx + 2, y + 4, v.TXT, 0.8f, false);
        v.button(g, v.cx + v.cw - 40, y, 18, 14, "−", 0xFF5A5A66, () -> sellCount = Math.max(1, sellCount - 1));
        v.button(g, v.cx + v.cw - 20, y, 18, 14, "+", v.ACC, () -> sellCount = Math.min(st.getCount(), sellCount + 1));
        y += 18;
        int hw = (v.cw - 3) / 2;
        v.chip(g, v.cx, y, hw, "Prix fixe", !sellAuction, () -> { sellAuction = false; v.click(); });
        v.chip(g, v.cx + hw + 3, y, hw, "Enchère", sellAuction, () -> { sellAuction = true; v.click(); });
        y += 18;
        Draw.round(g, v.cx, y, v.cw, 18, 6, v.CARD);
        v.box("num_price", v.cx + 6, y + 5, v.cw - 12, 9, sellAuction ? "Mise de départ (pièces)" : "Prix (pièces)", null);
        y += 22;
        long price;
        try { price = Long.parseLong(v.boxValue().trim()); } catch (Exception e) { price = 0; }
        if (sellAuction) {
            Draw.text(g, v.font, "Durée : " + left(System.currentTimeMillis() + minutes * 60_000L), v.cx + 2, y + 2, v.TXT, 0.8f, false);
            y += 12;
            int dw = (v.cw - 5 * 2) / 6;
            String[] dl = {"10m", "1h", "6h", "24h", "3j", "7j"};
            for (int i = 0; i < DUR.length; i++) { int d = DUR[i]; v.chip(g, v.cx + i * (dw + 2), y, dw, dl[i], minutes == d, () -> { minutes = d; v.click(); }); }
            y += 16;
            v.button(g, v.cx, y, 40, 14, "−1 h", 0xFF5A5A66, () -> minutes = Math.max(10, minutes - 60));
            v.button(g, v.cx + 44, y, 40, 14, "+1 h", v.ACC, () -> minutes = Math.min(10080, minutes + 60));
            y += 18;
            String[] bl = {"Sans", "×1,5", "×2", "×3"};
            Draw.text(g, v.font, "Achat immédiat :", v.cx + 2, y + 2, v.TXT, 0.8f, false);
            y += 12;
            int bw = (v.cw - 6) / 4;
            for (int i = 0; i < 4; i++) { int m = i; v.chip(g, v.cx + i * (bw + 2), y, bw, bl[i], buyNowMul == m, () -> { buyNowMul = m; v.click(); }); }
            y += 18;
        } else {
            v.toggle(g, v.cx, y, v.cw, "Accepter les offres", sellOffers, () -> sellOffers = !sellOffers);
            y += 20;
        }
        long p0 = price;
        if (price > 0) {
            Draw.text(g, v.font, "Tu toucheras " + AppView.fmt(Math.round(price * 0.95)) + " ◎ (taxe 5 %)", v.cx + 2, y, v.DIM, 0.75f, false);
            y += 12;
        }
        v.button(g, v.cx, y, v.cw, 20, "Mettre en vente", p0 > 0 ? ORANGE : 0xFF5A5A66, () -> {
            if (p0 <= 0) return;
            CompoundTag t = new CompoundTag();
            t.putInt("inv", sellSlot); t.putInt("count", sellCount); t.putBoolean("auction", sellAuction);
            t.putLong("price", p0); t.putInt("minutes", minutes); t.putBoolean("offers", sellOffers);
            double[] mul = {0, 1.5, 2, 3};
            if (sellAuction && buyNowMul > 0) t.putLong("buyNow", Math.round(p0 * mul[buyNowMul]));
            ClientHooks.action("mk_sell", t);
            sellSlot = -1; v.clearBox(); v.tab = "mine"; v.click();
        });
        y += 24;
        v.endScroll(g, y, top, bottom);
    }

    // ------------------------------------------------------------------ boite aux lettres + avis a donner
    static void box(AppView v, GuiGraphics g, int top) {
        int bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        ListTag mail = mk().getList("mail", 10);
        if (mail.size() > 1) { v.button(g, v.cx, y, v.cw, 16, "Tout récupérer", ORANGE, () -> { CompoundTag t = new CompoundTag(); t.putInt("i", -1); ClientHooks.action("mk_claim", t); v.click(); }); y += 20; }
        if (mail.isEmpty()) { Draw.text(g, v.font, "Boîte aux lettres vide.", v.cx + 2, y + 2, v.DIM, 0.8f, false); y += 14; }
        for (int i = 0; i < mail.size(); i++) {
            CompoundTag t = mail.getCompound(i);
            Draw.round(g, v.cx, y, v.cw, 26, 7, v.CARD);
            if (t.contains("item")) g.renderItem(ItemStack.of(t.getCompound("item")), v.cx + 5, y + 5);
            Draw.text(g, v.font, Draw.cut(v.font, t.getString("x"), (int) ((v.cw - 90) / 0.75f)), v.cx + 26, y + 9, v.TXT, 0.75f, false);
            int idx = i;
            v.button(g, v.cx + v.cw - 58, y + 5, 54, 16, "Récupérer", ORANGE, () -> { CompoundTag c = new CompoundTag(); c.putInt("i", idx); ClientHooks.action("mk_claim", c); v.click(); });
            y += 29;
        }
        ListTag rate = mk().getList("torate", 10);
        if (!rate.isEmpty()) {
            Draw.text(g, v.font, "NOTE TES ACHATS", v.cx + 2, y + 4, v.DIM, 0.7f, false);
            y += 14;
            for (int i = 0; i < rate.size(); i++) {
                CompoundTag t = rate.getCompound(i);
                Draw.round(g, v.cx, y, v.cw, 30, 7, v.CARD);
                Draw.text(g, v.font, Draw.cut(v.font, t.getString("it") + " — " + t.getString("sn"), (int) ((v.cw - 8) / 0.75f)), v.cx + 5, y + 4, v.TXT, 0.75f, false);
                for (int s = 1; s <= 5; s++) {
                    int st = s, idx = i;
                    v.button(g, v.cx + 5 + (s - 1) * 20, y + 14, 18, 13, "★" + s, 0xFFF59E0B, () -> {
                        CompoundTag c = new CompoundTag(); c.putInt("i", idx); c.putInt("stars", st); ClientHooks.action("mk_rate", c); v.click();
                    });
                }
                y += 33;
            }
        }
        v.endScroll(g, y, top, bottom);
    }
}
