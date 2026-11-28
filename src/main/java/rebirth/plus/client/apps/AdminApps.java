package rebirth.plus.client.apps;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import rebirth.plus.Catalog;
import rebirth.plus.client.ClientHooks;
import rebirth.plus.client.ClientState;
import rebirth.plus.client.Draw;
import rebirth.plus.client.admin.AdminActions;
import rebirth.plus.client.admin.AdminCommandQueue;
import rebirth.plus.client.admin.AdminIslands;

import java.util.*;

/** Applis du telephone admin (dore) : iles d'events (ancien panneau F10), joueurs, dons, Bourse, serveur, moderation, journal. */
final class AdminApps {
    private AdminApps() {}

    private static CompoundTag adm() { return ClientState.adm; }

    static void render(AppView v, GuiGraphics g) {
        if (!ClientState.me.getBoolean("op")) { Draw.centered(g, v.font, "Réservé aux admins", v.cx + v.cw / 2, v.cy + 20, 0xFFFF5A6E, 1f, false); return; }
        switch (v.app) {
            case "a_events" -> events(v, g);
            case "a_players" -> players(v, g);
            case "a_give" -> give(v, g);
            case "a_bourse" -> bourse(v, g);
            case "a_server" -> server(v, g);
            case "a_mod" -> moderation(v, g);
            case "a_log" -> log(v, g);
            default -> {}
        }
    }

    private static void cmd(AppView v, String c) { AdminCommandQueue.run(c); v.click(); }

    private static void refresh() { ClientHooks.action("adm_sync", new CompoundTag()); }

    // ------------------------------------------------------------------ iles d'events (ex-F10)
    private static void events(AppView v, GuiGraphics g) {
        if (v.islandSel != null && !rebirth.plus.client.EvClient.isle(v.islandSel).isEmpty()) { EventsAdmin.page(v, g); return; }
        int top = v.cy, bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        y = EventsAdmin.list(v, g, y, top, bottom);
        y += 4;
        y = EventsAdmin.global(v, g, y, top, bottom);
        y += 4;
        y = v.section(g, v.cx, y, "Mode de jeu (pour moi)");
        String[] gm = {"survival", "creative", "adventure", "spectator"};
        String[] gmn = {"Survie", "Créatif", "Aventure", "Spect."};
        int gw = (v.cw - 12) / 4;
        for (int i = 0; i < 4; i++) {
            String m = gm[i];
            if (y >= top && y + 14 <= bottom) v.soft(g, v.cx + i * (gw + 4), y, gw, 14, gmn[i], () -> { AdminActions.gamemode(m); v.click(); });
        }
        y += 20;
        v.endScroll(g, y, top, bottom);
    }

    // ------------------------------------------------------------------ joueurs
    private static List<CompoundTag> players() {
        List<CompoundTag> l = new ArrayList<>();
        ListTag pl = adm().getList("players", Tag.TAG_COMPOUND);
        for (int i = 0; i < pl.size(); i++) l.add(pl.getCompound(i));
        l.sort((a, b) -> Boolean.compare(b.getBoolean("on"), a.getBoolean("on")));
        return l;
    }

    private static void players(AppView v, GuiGraphics g) {
        v.soft(g, v.cx + v.cw - 60, v.cy, 60, 13, "↻ Actualiser", () -> { refresh(); v.click(); });
        Draw.text(g, v.font, players().size() + " joueurs connus", v.cx + 2, v.cy + 3, v.DIM, 0.75f, false);
        int top = v.cy + 17, bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        String me = AppView.myName();
        for (CompoundTag p : players()) {
            String n = p.getString("n");
            boolean on = p.getBoolean("on"), open = n.equals(v.selPlayer);
            int h = open ? 74 : 24;
            if (y + h > top && y < bottom) {
                Draw.round(g, v.cx, y, v.cw, h - 2, 7, open ? v.CARD2 : v.CARD);
                Draw.round(g, v.cx + 5, y + 6, 6, 6, 3, on ? 0xFF22C55E : 0xFF6B7280);
                g.drawString(v.font, n, v.cx + 15, y + 4, v.TXT, false);
                String sub = "Niv. " + p.getInt("lv") + "  •  " + AppView.fmt(p.getLong("coins")) + " ◎" + (on ? "  •  " + p.getString("dim") + " " + p.getInt("x") + " " + p.getInt("y") + " " + p.getInt("z") : "  •  hors ligne");
                Draw.text(g, v.font, Draw.cut(v.font, sub, Math.round((v.cw - 20) / 0.7f)), v.cx + 15, y + 14, v.DIM, 0.7f, false);
                if (y >= top && y + 20 <= bottom) v.hit(v.cx, y, v.cw, 20, () -> { v.selPlayer = open ? null : n; v.click(); });
                if (open) {
                    CompoundTag x2 = p.getCompound("x2");
                    String eco = "✧ " + p.getLong("explo") + "   ❀ " + p.getLong("nature") + (x2.contains("tech") ? "   ✦ " + x2.getLong("tech") : "")
                            + (x2.contains("research") ? "   •   " + x2.getInt("research") + " recherches" : "") + "   •   " + (p.getInt("play") / 60) + " h de jeu";
                    Draw.text(g, v.font, Draw.cut(v.font, eco, Math.round((v.cw - 12) / 0.7f)), v.cx + 6, y + 26, v.TXT, 0.7f, false);
                    int bw = (v.cw - 12 - 10) / 3;
                    int by = y + 38;
                    if (on && by + 14 <= bottom && by >= top) {
                        v.button(g, v.cx + 6, by, bw, 14, "Aller vers", 0xFF2563EB, () -> cmd(v, "tp @s " + n));
                        v.button(g, v.cx + 11 + bw, by, bw, 14, "Faire venir", 0xFF7C3AED, () -> cmd(v, "tp " + n + " " + me));
                        v.button(g, v.cx + 16 + 2 * bw, by, bw, 14, "Donner…", 0xFF16A34A, () -> { v.open("a_give"); v.selPlayer = n; });
                    }
                    by += 17;
                    if (on && by + 14 <= bottom && by >= top) {
                        v.soft(g, v.cx + 6, by, bw, 14, "Soigner", () -> cmd(v, "effect give " + n + " minecraft:instant_health 1 4 true"));
                        v.soft(g, v.cx + 11 + bw, by, bw, 14, "Créatif", () -> cmd(v, "gamemode creative " + n));
                        v.soft(g, v.cx + 16 + 2 * bw, by, bw, 14, "Survie", () -> cmd(v, "gamemode survival " + n));
                    }
                }
            }
            y += h;
        }
        v.endScroll(g, y, top, bottom);
    }

    // ------------------------------------------------------------------ donner
    private static void give(AppView v, GuiGraphics g) {
        int top = v.cy, bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        y = v.section(g, v.cx, y, "À qui ? (joueurs connectés)");
        int x = v.cx;
        for (CompoundTag p : players()) {
            if (!p.getBoolean("on")) continue;
            String n = p.getString("n");
            int w = v.font.width(n) + 12;
            if (x + w > v.cx + v.cw) { x = v.cx; y += 16; }
            if (v.selPlayer == null) v.selPlayer = n;
            v.chip(g, x, y, w, n, n.equals(v.selPlayer), () -> { v.selPlayer = n; v.click(); });
            x += w + 3;
        }
        y += 20;
        y = v.section(g, v.cx, y, "Quoi ?");
        String[][] kinds = {{"coins", "Pièces"}, {"tech", "Tech coins"}, {"explo", "Explo"}, {"nature", "Nature"}, {"xp", "XP"}, {"title", "Titre"}, {"cosmetic", "Cosmétique"}, {"item", "Objet"}};
        x = v.cx;
        for (String[] k : kinds) {
            int w = v.font.width(k[1]) + 12;
            if (x + w > v.cx + v.cw) { x = v.cx; y += 16; }
            v.chip(g, x, y, w, k[1], v.giveKind.equals(k[0]), () -> { v.giveKind = k[0]; v.giveId = ""; v.click(); });
            x += w + 3;
        }
        y += 20;
        boolean needId = v.giveKind.equals("title") || v.giveKind.equals("cosmetic") || v.giveKind.equals("item");
        boolean needN = !v.giveKind.equals("title") && !v.giveKind.equals("cosmetic");
        if (needId) {
            List<String[]> ids = new ArrayList<>();
            switch (v.giveKind) {
                case "title" -> { for (Catalog.Title t : Catalog.TITLES.values()) ids.add(new String[]{t.id(), t.name()}); }
                case "cosmetic" -> { for (Catalog.Cosmetic c : Catalog.COSMETICS.values()) ids.add(new String[]{c.id(), c.name()}); }
                default -> {
                    for (ResourceLocation rl : BuiltInRegistries.ITEM.keySet())
                        if (rl.getNamespace().startsWith("rebirth")) ids.add(new String[]{rl.toString(), BuiltInRegistries.ITEM.get(rl).getDescription().getString()});
                    ids.sort(Comparator.comparing(a -> a[1]));
                }
            }
            int cols = v.wide ? 3 : 2, iw = (v.cw - 3 * (cols - 1)) / cols;
            for (int i = 0; i < ids.size(); i++) {
                String[] it = ids.get(i);
                int ix = v.cx + (i % cols) * (iw + 3), iy = y + (i / cols) * 15;
                if (iy + 13 < top || iy > bottom) continue;
                boolean sel = it[0].equals(v.giveId);
                Draw.round(g, ix, iy, iw, 13, 4, sel ? v.ACC : v.hover(ix, iy, iw, 13) ? v.CARD2 : v.CARD);
                Draw.text(g, v.font, Draw.cut(v.font, it[1], Math.round((iw - 6) / 0.75f)), ix + 4, iy + 3, sel ? 0xFFFFFFFF : v.TXT, 0.75f, false);
                if (iy >= top && iy + 13 <= bottom) v.hit(ix, iy, iw, 13, () -> { v.giveId = it[0]; v.click(); });
            }
            y += ((ids.size() + cols - 1) / cols) * 15 + 4;
        }
        if (needN) {
            Draw.round(g, v.cx, y, v.cw, 16, 6, v.CARD2);
            v.box("numgive", v.cx + 6, y + 4, v.cw - 12, 9, "Quantité", null);
            y += 20;
        }
        long n = 1;
        try { n = Long.parseLong(v.boxValue().trim()); } catch (NumberFormatException ignored) { if (needN) n = 0; }
        final long fn = n;
        int bw = (v.cw - 4) / 2;
        boolean ok = (!needId || !v.giveId.isEmpty()) && (!needN || n > 0);
        v.button(g, v.cx, y, bw, 16, "Donner à " + (v.selPlayer == null ? "?" : v.selPlayer), ok && v.selPlayer != null ? 0xFF16A34A : 0xFF5A5A66, () -> send(v, v.selPlayer, fn));
        v.button(g, v.cx + bw + 4, y, bw, 16, "Me le donner", ok ? 0xFF2563EB : 0xFF5A5A66, () -> send(v, AppView.myName(), fn));
        y += 22;
        if (v.giveKind.equals("coins") || v.giveKind.equals("tech") || v.giveKind.equals("explo") || v.giveKind.equals("nature"))
            Draw.text(g, v.font, "Astuce : pour retirer, utilise /rbplus coins <joueur> -<n>", v.cx + 2, y, v.FAINT, 0.65f, false);
        y += 12;
        v.endScroll(g, y, top, bottom);
    }

    private static void send(AppView v, String to, long n) {
        if (to == null) return;
        boolean needId = v.giveKind.equals("title") || v.giveKind.equals("cosmetic") || v.giveKind.equals("item");
        if (needId && v.giveId.isEmpty()) return;
        CompoundTag t = new CompoundTag();
        t.putString("to", to); t.putString("kind", v.giveKind); t.putString("id", v.giveId); t.putLong("n", n);
        ClientHooks.action("adm_give", t);
        v.click();
    }

    // ------------------------------------------------------------------ bourse admin
    private static void bourse(AppView v, GuiGraphics g) {
        CompoundTag b = ClientState.bourse;
        int top = v.cy, bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        y = v.section(g, v.cx, y, "Cours actuels");
        for (int i = 0; i < BourseApp.CUR.length; i++) {
            String c = BourseApp.CUR[i];
            if (!b.contains(c)) continue;
            double r = b.getCompound(c).getDouble("rate");
            Draw.round(g, v.cx, y, v.cw, 40, 7, v.CARD);
            g.drawString(v.font, BourseApp.SYM[i] + " " + BourseApp.NAME[i] + " : " + BourseApp.f2(r) + " pièces", v.cx + 6, y + 4, BourseApp.COL[i], false);
            int bw = (v.cw - 12 - 5 * 3) / 6;
            String[] lab = {"−20 %", "−5 %", "+5 %", "+20 %", "Krach", "Envolée"};
            double[] mul = {0.8, 0.95, 1.05, 1.2, 0, 0};
            for (int k = 0; k < 6; k++) {
                int bx = v.cx + 6 + k * (bw + 3), by = y + 18;
                final int kk = k;
                if (by >= top && by + 14 <= bottom) v.button(g, bx, by, bw, 14, lab[k], k < 2 || k == 4 ? 0xFFB91C1C : 0xFF15803D, () -> {
                    CompoundTag t = new CompoundTag();
                    t.putString("cur", c);
                    if (kk < 4) { t.putDouble("rate", r * mul[kk]); ClientHooks.action("adm_rate", t); }
                    else { t.putBoolean("crash", kk == 4); ClientHooks.action("adm_event", t); }
                    v.click();
                });
            }
            y += 44;
        }
        int fee = adm().getCompound("settings").contains("bourse_fee") ? adm().getCompound("settings").getInt("bourse_fee") : 5;
        Draw.round(g, v.cx, y, v.cw, 20, 7, v.CARD);
        g.drawString(v.font, "Frais par échange : " + fee + " %", v.cx + 6, y + 6, v.TXT, false);
        v.soft(g, v.cx + v.cw - 36, y + 3, 14, 14, "−", () -> set(v, "bourse_fee", Math.max(0, fee - 1)));
        v.soft(g, v.cx + v.cw - 18, y + 3, 14, 14, "+", () -> set(v, "bourse_fee", Math.min(30, fee + 1)));
        y += 24;
        v.button(g, v.cx, y, v.cw, 16, "Nouvelle cotation maintenant", 0xFF2563EB, () -> { ClientHooks.action("adm_step", new CompoundTag()); v.click(); });
        y += 22;
        Draw.text(g, v.font, "Commandes : /rbbourse info | set | krach | envolee | tick", v.cx + 2, y, v.FAINT, 0.65f, false);
        y += 12;
        v.endScroll(g, y, top, bottom);
    }

    private static void set(AppView v, String key, int val) {
        CompoundTag t = new CompoundTag();
        t.putString("key", key); t.putInt("v", val);
        ClientHooks.action("adm_set", t);
        v.click();
    }

    // ------------------------------------------------------------------ serveur
    private static void server(AppView v, GuiGraphics g) {
        int top = v.cy, bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        int bw = (v.cw - 8) / 3;
        y = ContestApp.admin(v, g, y);
        y = v.section(g, v.cx, y, "Heure");
        String[][] t = {{"Matin", "time set 1000"}, {"Midi", "time set 6000"}, {"Nuit", "time set 14000"}};
        for (int i = 0; i < 3; i++) { String c = t[i][1]; v.soft(g, v.cx + i * (bw + 4), y, bw, 14, t[i][0], () -> cmd(v, c)); }
        y += 18;
        y = v.section(g, v.cx, y, "Météo");
        String[][] w = {{"Soleil", "weather clear"}, {"Pluie", "weather rain"}, {"Orage", "weather thunder"}};
        for (int i = 0; i < 3; i++) { String c = w[i][1]; v.soft(g, v.cx + i * (bw + 4), y, bw, 14, w[i][0], () -> cmd(v, c)); }
        y += 18;
        y = v.section(g, v.cx, y, "Annonce à tout le monde");
        Draw.round(g, v.cx, y, v.cw, 16, 6, v.CARD2);
        Runnable announce = () -> {
            String txt = v.boxValue().trim();
            if (txt.isEmpty()) return;
            cmd(v, "rbplus notify @a \"ANNONCE\" " + txt);
            cmd(v, "tellraw @a [\"\",{\"text\":\"[Annonce] \",\"color\":\"gold\"},{\"text\":\"" + txt.replace("\\", "").replace("\"", "'") + "\",\"color\":\"yellow\"}]");
            v.clearBox();
        };
        v.box("announce", v.cx + 6, y + 4, v.cw - 40, 120, "Texte de l'annonce…", announce);
        v.button(g, v.cx + v.cw - 30, y + 1, 28, 14, "↑", 0xFFD97706, announce);
        y += 22;
        y = v.section(g, v.cx, y, "Concours de pêche");
        int cb = (v.cw - 8) / 3;
        int[] mins = {5, 10, 20};
        for (int i = 0; i < 3; i++) {
            int mn = mins[i];
            v.button(g, v.cx + i * (cb + 4), y, cb, 14, mn + " min", 0xFF0EA5E9, () -> { CompoundTag ct = new CompoundTag(); ct.putInt("min", mn); ClientHooks.action("adm_contest", ct); v.click(); });
        }
        y += 20;
        y = v.section(g, v.cx, y, "Réglages");
        CompoundTag s = adm().getCompound("settings");
        y = setting(v, g, y, "Gains des contrats d'usine", "contract_mult", s.contains("contract_mult") ? s.getInt("contract_mult") : 100, "%", 10, 0, 500);
        y = setting(v, g, y, "Gains d'exploration", "explo_mult", s.contains("explo_mult") ? s.getInt("explo_mult") : 100, "%", 10, 0, 500);
        y = setting(v, g, y, "Gains de nature", "nature_mult", s.contains("nature_mult") ? s.getInt("nature_mult") : 100, "%", 10, 0, 500);
        y = v.toggle(g, v.cx, y, v.cw, "Boutique Tech ouverte", !s.contains("shop_tech") || s.getInt("shop_tech") != 0, () -> set(v, "shop_tech", s.contains("shop_tech") && s.getInt("shop_tech") == 0 ? 1 : 0));
        y = v.toggle(g, v.cx, y, v.cw, "Boutique Explo ouverte", !s.contains("shop_explo") || s.getInt("shop_explo") != 0, () -> set(v, "shop_explo", s.contains("shop_explo") && s.getInt("shop_explo") == 0 ? 1 : 0));
        y = v.toggle(g, v.cx, y, v.cw, "Boutique Nature ouverte", !s.contains("shop_nature") || s.getInt("shop_nature") != 0, () -> set(v, "shop_nature", s.contains("shop_nature") && s.getInt("shop_nature") == 0 ? 1 : 0));
        Draw.wrap(g, v.font, "Rappel : après avoir changé max-tick-time dans server.properties, il faut redémarrer le serveur.", v.cx + 2, y + 2, v.cw - 4, v.FAINT, 3);
        y += 34;
        v.endScroll(g, y, top, bottom);
    }

    private static int setting(AppView v, GuiGraphics g, int y, String label, String key, int val, String unit, int step, int min, int max) {
        Draw.round(g, v.cx, y, v.cw, 30, 7, v.CARD);
        Draw.text(g, v.font, Draw.cut(v.font, label, Math.round((v.cw - 12) / 0.8f)), v.cx + 6, y + 4, v.TXT, 0.8f, false);
        String s = val + " " + unit;
        g.drawString(v.font, s, v.cx + 6, y + 16, v.ACC, false);
        v.soft(g, v.cx + v.cw - 36, y + 13, 14, 14, "−", () -> set(v, key, Math.max(min, val - step)));
        v.soft(g, v.cx + v.cw - 18, y + 13, 14, 14, "+", () -> set(v, key, Math.min(max, val + step)));
        return y + 34;
    }

    // ------------------------------------------------------------------ moderation
    private static void moderation(AppView v, GuiGraphics g) {
        Draw.text(g, v.font, adm().getInt("photos") + " photos sur le serveur  •  posts signalés en premier", v.cx + 2, v.cy + 2, v.DIM, 0.75f, false);
        List<CompoundTag> posts = new ArrayList<>();
        ListTag pl = adm().getList("posts", Tag.TAG_COMPOUND);
        for (int i = 0; i < pl.size(); i++) posts.add(pl.getCompound(i));
        posts.sort((a, b) -> Integer.compare(b.getInt("rep"), a.getInt("rep")));
        int top = v.cy + 14, bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        if (posts.isEmpty()) Draw.text(g, v.font, "Aucune publication.", v.cx + 4, y + 4, v.FAINT, 0.85f, false);
        for (CompoundTag p : posts) {
            Draw.round(g, v.cx, y, v.cw, 26, 6, p.getInt("rep") > 0 ? Draw.mix(v.CARD, 0xFFB45309, 0.25f) : v.CARD);
            g.drawString(v.font, Draw.cut(v.font, p.getString("an") + (p.getBoolean("ph") ? "  ◉" : "") + (p.getInt("rep") > 0 ? "  ⚑ " + p.getInt("rep") : ""), v.cw - 60), v.cx + 6, y + 3, v.TXT, false);
            Draw.text(g, v.font, Draw.cut(v.font, p.getString("x"), Math.round((v.cw - 60) / 0.7f)), v.cx + 6, y + 14, v.DIM, 0.7f, false);
            String id = p.getString("id");
            if (y >= top && y + 22 <= bottom) v.button(g, v.cx + v.cw - 52, y + 6, 48, 14, "Supprimer", 0xFFB91C1C, () -> { ClientHooks.action("adm_delpost", "id", id); refresh(); v.click(); });
            y += 29;
        }
        v.endScroll(g, y, top, bottom);
    }

    // ------------------------------------------------------------------ journal
    private static void log(AppView v, GuiGraphics g) {
        v.soft(g, v.cx + v.cw - 60, v.cy, 60, 13, "↻ Actualiser", () -> { ClientHooks.action("adm_log", new CompoundTag()); v.click(); });
        Draw.text(g, v.font, "logs/rebirth_admin.log (100 dernières lignes)", v.cx + 2, v.cy + 3, v.DIM, 0.7f, false);
        int top = v.cy + 17, bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        ListTag l = ClientState.admlog.getList("lines", Tag.TAG_STRING);
        if (l.isEmpty()) Draw.text(g, v.font, "Rien pour l'instant.", v.cx + 4, y + 2, v.FAINT, 0.85f, false);
        for (int i = 0; i < l.size(); i++) {
            String s = l.getString(i);
            int n = Draw.wrap(g, v.font, s, v.cx + 2, y, v.cw - 4, v.TXT, 3);
            y += n * 10 + 3;
        }
        v.endScroll(g, y, top, bottom);
    }
}
