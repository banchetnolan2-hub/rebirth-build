package rebirth.plus.client.apps;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import rebirth.plus.client.ClientHooks;
import rebirth.plus.client.Draw;
import rebirth.plus.client.VisioClient;
import rebirth.plus.client.VisioScreen;

import java.util.*;

/** v1.3.3 : appli Visio du telephone : appels video (a 2 ou en groupe) et Lives. */
final class VisioApp {
    private VisioApp() {}

    static String tab = "call";
    /** joueurs coches pour un appel de groupe */
    static final Set<String> PICK = new LinkedHashSet<>();
    static final int RED = 0xFFFF375F, GREEN = 0xFF30D158;

    static void render(AppView v, GuiGraphics g) {
        String st = VisioClient.state();
        if (!st.equals("none")) { call(v, g, st); return; }
        if (!VisioClient.watching.isEmpty()) { watch(v, g); return; }
        // onglets
        int half = (v.cw - 4) / 2;
        String[][] tabs = {{"call", v.cw > 200 ? "▶ Appel vidéo" : "▶ Appel"}, {"live", "● Lives"}};
        for (int i = 0; i < 2; i++) {
            String id = tabs[i][0];
            boolean on = tab.equals(id);
            Draw.round(g, v.cx + i * (half + 4), v.cy, half, 16, 8, on ? RED : v.CARD);
            Draw.centered(g, v.font, tabs[i][1], v.cx + i * (half + 4) + half / 2, v.cy + 4, on ? 0xFFFFFFFF : v.DIM, 0.85f, false);
            v.hit(v.cx + i * (half + 4), v.cy, half, 16, () -> { tab = id; v.click(); });
        }
        if (tab.equals("live")) lives(v, g); else picker(v, g);
    }

    // ------------------------------------------------------------------ choisir qui appeler (1 a 4 personnes)
    private static void picker(AppView v, GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        int top = v.cy + 22, bottom = v.cy + v.ch - 26;
        Draw.text(g, v.font, Draw.cut(v.font, "Coche jusqu'à 4 joueurs (appel de groupe)", Math.round(v.cw / 0.7f)), v.cx + 2, top, v.DIM, 0.7f, false);
        int y = v.beginScroll(g, top + 10, bottom);
        List<String> names = new ArrayList<>();
        if (mc.getConnection() != null) for (var pi : mc.getConnection().getOnlinePlayers()) {
            String n = pi.getProfile().getName();
            if (mc.player != null && n.equals(mc.player.getGameProfile().getName())) continue;
            names.add(n);
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        PICK.retainAll(names);
        for (String n : names) {
            boolean on = PICK.contains(n);
            Draw.round(g, v.cx, y, v.cw, 24, 7, on ? Draw.mix(RED, v.CARD, 0.75f) : v.CARD);
            Draw.round(g, v.cx + 4, y + 4, 16, 16, 8, on ? RED : Draw.mix(RED, v.BG, 0.5f));
            Draw.centered(g, v.font, on ? "✔" : n.substring(0, 1).toUpperCase(), v.cx + 12, y + 8, 0xFFFFFFFF, 0.8f, false);
            g.drawString(v.font, Draw.cut(v.font, n, v.cw - 90), v.cx + 25, y + 8, v.TXT, false);
            if (y >= top + 10 && y + 24 <= bottom) {
                v.hit(v.cx, y, v.cw - 62, 24, () -> { if (!PICK.remove(n) && PICK.size() < 4) PICK.add(n); v.click(); });
                v.button(g, v.cx + v.cw - 58, y + 5, 54, 14, "▶ Appeler", RED, () -> {
                    CompoundTag t = new CompoundTag(); t.putString("one", n); ClientHooks.action("visio_start", t); v.click();
                });
            }
            y += 27;
        }
        if (names.isEmpty()) { Draw.wrap(g, v.font, "Personne d'autre n'est connecté.", v.cx + 2, y + 2, v.cw - 4, v.DIM, 3); y += 30; }
        v.endScroll(g, y, top + 10, bottom);
        if (PICK.size() >= 1) {
            String lbl = "▶ Appel de groupe (" + (PICK.size() + 1) + " personnes)";
            v.button(g, v.cx, v.cy + v.ch - 22, v.cw, 20, lbl, RED, () -> {
                CompoundTag t = new CompoundTag();
                ListTag l = new ListTag();
                for (String n : PICK) l.add(StringTag.valueOf(n));
                t.put("to", l);
                ClientHooks.action("visio_start", t);
                PICK.clear();
                v.click();
            });
        } else Draw.wrap(g, v.font, "Ton perso apparaît en direct chez les autres ; la voix passe par Simple Voice Chat.", v.cx + 2, v.cy + v.ch - 20, v.cw - 4, v.FAINT, 3);
    }

    // ------------------------------------------------------------------ appel en cours / qui sonne
    private static void call(AppView v, GuiGraphics g, String st) {
        if (st.equals("in")) {
            int mx2 = v.cx + v.cw / 2, y = v.cy + v.ch / 8;
            long now = System.currentTimeMillis();
            int pulse = (int) (4 * Math.abs(Math.sin(now / 300.0)));
            Draw.round(g, mx2 - 26 - pulse, y - pulse, 52 + pulse * 2, 52 + pulse * 2, 26 + pulse, Draw.alpha(RED, 0.25f));
            Draw.round(g, mx2 - 24, y + 2, 48, 48, 24, RED);
            Draw.centered(g, v.font, "▶", mx2, y + 18, 0xFFFFFFFF, 2f, false);
            Draw.centered(g, v.font, VisioClient.visio.getString("host"), mx2, y + 60, v.TXT, 1.1f, false);
            int n = VisioClient.visio.getList("members", Tag.TAG_COMPOUND).size() + VisioClient.visio.getList("invited", Tag.TAG_STRING).size();
            Draw.centered(g, v.font, n > 2 ? "appel vidéo de groupe (" + n + ")" : "t'appelle en vidéo…", mx2, y + 74, v.DIM, 0.85f, false);
            int bw = Math.min(140, v.cw - 10), bx = v.cx + v.cw / 2 - bw / 2;
            v.button(g, bx, v.cy + v.ch - 52, bw, 20, "▶ Décrocher", GREEN, () -> { ClientHooks.action("visio_accept", new CompoundTag()); v.click(); });
            v.button(g, bx, v.cy + v.ch - 28, bw, 20, "✖ Refuser", RED, () -> { ClientHooks.action("visio_end", new CompoundTag()); v.click(); });
            return;
        }
        // l'appel : mosaique en direct
        int bh = 20;
        VisioClient.drawMosaic(g, v.cx, v.cy, v.cw, v.ch - bh * 2 - 10);
        ListTag inv = VisioClient.visio.getList("invited", Tag.TAG_STRING);
        String sub = st.equals("out") ? "Ça sonne chez " + join(inv) + "…" : "En ligne  " + VisioClient.timer() + (inv.isEmpty() ? "" : "  •  ça sonne : " + join(inv))
                + (VisioClient.visio.getBoolean("voice") ? "" : "  •  sans voix");
        Draw.text(g, v.font, Draw.cut(v.font, sub, Math.round(v.cw / 0.7f)), v.cx + 2, v.cy + v.ch - bh * 2 - 8, v.DIM, 0.7f, false);
        int third = (v.cw - 8) / 3;
        boolean small = third < 62;
        v.button(g, v.cx, v.cy + v.ch - bh, third, bh, small ? "✖" : "✖ Quitter", RED, () -> { ClientHooks.action("visio_end", new CompoundTag()); v.click(); });
        v.soft(g, v.cx + third + 4, v.cy + v.ch - bh, third, bh, small ? "⛶" : "⛶ Grand écran", () -> { Minecraft.getInstance().setScreen(new VisioScreen(Minecraft.getInstance().screen)); v.click(); });
        v.soft(g, v.cx + 2 * (third + 4), v.cy + v.ch - bh, third, bh, small ? "+" : "+ Ajouter", () -> { tab = "call"; adding = !adding; v.click(); });
        if (adding) addList(v, g);
    }

    static boolean adding;

    private static void addList(AppView v, GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        Set<String> in = new HashSet<>();
        for (Tag t : VisioClient.visio.getList("members", Tag.TAG_COMPOUND)) in.add(((CompoundTag) t).getString("n"));
        for (Tag t : VisioClient.visio.getList("invited", Tag.TAG_STRING)) in.add(t.getAsString());
        int y = v.cy + 4, x = v.cx + 6, w = v.cw - 12;
        Draw.round(g, x - 2, y - 2, w + 4, 18 + 14 * 6, 8, 0xEE111111);
        Draw.text(g, v.font, "Ajouter à l'appel :", x + 2, y + 2, 0xFFFFFFFF, 0.75f, false);
        y += 14;
        int k = 0;
        if (mc.getConnection() != null) for (var pi : mc.getConnection().getOnlinePlayers()) {
            String n = pi.getProfile().getName();
            if (in.contains(n) || (mc.player != null && n.equals(mc.player.getGameProfile().getName())) || k >= 6) continue;
            v.button(g, x, y, w, 12, "+ " + n, RED, () -> { CompoundTag t = new CompoundTag(); t.putString("to", n); ClientHooks.action("visio_invite", t); adding = false; v.click(); });
            y += 14; k++;
        }
        if (k == 0) Draw.text(g, v.font, "Personne d'autre à ajouter", x + 2, y, 0xFFAAAAAA, 0.7f, false);
    }

    private static String join(ListTag l) {
        List<String> s = new ArrayList<>();
        for (Tag t : l) s.add(t.getAsString());
        return String.join(", ", s);
    }

    // ------------------------------------------------------------------ Lives
    private static void lives(AppView v, GuiGraphics g) {
        int top = v.cy + 22, bottom = v.cy + v.ch - 26;
        boolean me = VisioClient.streaming;
        int y = v.beginScroll(g, top, bottom);
        ListTag l = VisioClient.lives.getList("l", Tag.TAG_COMPOUND);
        String myName = Minecraft.getInstance().player == null ? "" : Minecraft.getInstance().player.getGameProfile().getName();
        int shown = 0;
        for (Tag t : l) {
            CompoundTag c = (CompoundTag) t;
            String n = c.getString("n");
            if (n.equals(myName)) continue;
            Draw.round(g, v.cx, y, v.cw, 30, 7, v.CARD);
            Draw.round(g, v.cx + 4, y + 5, 20, 20, 10, RED);
            Draw.centered(g, v.font, "●", v.cx + 14, y + 11, 0xFFFFFFFF, 0.8f, false);
            g.drawString(v.font, Draw.cut(v.font, n, v.cw - 100), v.cx + 29, y + 5, v.TXT, false);
            long mins = Math.max(0, (System.currentTimeMillis() - c.getLong("t")) / 60000);
            Draw.text(g, v.font, "EN DIRECT • " + c.getInt("v") + " spectateur(s) • " + mins + " min", v.cx + 29, y + 17, RED, 0.65f, false);
            if (y >= top && y + 30 <= bottom) v.button(g, v.cx + v.cw - 56, y + 8, 52, 14, "Regarder", RED, () -> { VisioClient.watch(n); v.click(); });
            y += 33; shown++;
        }
        if (shown == 0) { Draw.wrap(g, v.font, "Personne n'est en direct pour l'instant.", v.cx + 2, y + 4, v.cw - 4, v.DIM, 3); y += 30; }
        v.endScroll(g, y, top, bottom);
        if (me) v.button(g, v.cx, v.cy + v.ch - 22, v.cw, 20, "■ Arrêter mon Live", 0xFF6B7280, () -> { ClientHooks.action("live_stop", new CompoundTag()); v.click(); });
        else v.button(g, v.cx, v.cy + v.ch - 22, v.cw, 20, v.cw > 200 ? "● Lancer mon Live (ce que tu vois)" : "● Lancer mon Live", RED, () -> { ClientHooks.action("live_start", new CompoundTag()); v.click(); });
    }

    private static void watch(AppView v, GuiGraphics g) {
        int bh = 20, vh = Math.min(v.ch - bh - 22, Math.round(v.cw * 9 / 16f));
        VisioClient.drawLive(g, v.cx, v.cy, v.cw, vh);
        if (!VisioClient.liveFresh()) Draw.centered(g, v.font, "Connexion au Live…", v.cx + v.cw / 2, v.cy + vh / 2 - 4, 0xFFFFFFFF, 0.9f, false);
        Draw.round(g, v.cx + 4, v.cy + 4, 46, 12, 6, RED);
        Draw.text(g, v.font, "● LIVE", v.cx + 9, v.cy + 7, 0xFFFFFFFF, 0.75f, false);
        Draw.text(g, v.font, VisioClient.watching, v.cx + 2, v.cy + vh + 4, v.TXT, 0.9f, false);
        int half = (v.cw - 4) / 2;
        v.soft(g, v.cx, v.cy + v.ch - bh, half, bh, "⛶ Grand écran", () -> { Minecraft.getInstance().setScreen(new VisioScreen(Minecraft.getInstance().screen)); v.click(); });
        v.button(g, v.cx + half + 4, v.cy + v.ch - bh, half, bh, "✖ Quitter le Live", RED, () -> { VisioClient.unwatch(); v.click(); });
    }
}
