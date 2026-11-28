package rebirth.plus.client.apps;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import rebirth.plus.client.ClientHooks;
import rebirth.plus.client.Draw;
import rebirth.plus.client.EvClient;
import rebirth.plus.client.admin.AdminActions;

import java.util.ArrayList;
import java.util.List;

/** v6 : appli admin « Îles d'events » — une fiche par île : contrôle, réglages, joueurs, scores, écran géant. */
final class EventsAdmin {
    private EventsAdmin() {}

    static String tab = "ctrl";
    static final String[][] TABS = {{"ctrl", "Jeu"}, {"opts", "Régl."}, {"players", "Joueurs"}, {"scores", "Scores"}, {"screen", "Écran"}};

    static void act(String action, String isle, CompoundTag extra) {
        CompoundTag a = extra == null ? new CompoundTag() : extra;
        a.putString("isle", isle);
        ClientHooks.action(action, a);
    }

    static int stateColor(String st) {
        return switch (st) {
            case "RUNNING" -> 0xFF22C55E;
            case "COUNTDOWN" -> 0xFFF59E0B;
            case "PAUSED" -> 0xFFEAB308;
            case "ENDED" -> 0xFFC69BFF;
            default -> 0xFF6B7280;
        };
    }

    static String stateName(String st) {
        return switch (st) {
            case "RUNNING" -> "EN COURS";
            case "COUNTDOWN" -> "DÉPART";
            case "PAUSED" -> "PAUSE";
            case "ENDED" -> "TERMINÉ";
            default -> "LIBRE";
        };
    }

    static void badge(AppView v, GuiGraphics g, int x, int y, String st) {
        String s = stateName(st);
        int w = Math.round(v.font.width(s) * 0.7f) + 10;
        Draw.round(g, x - w, y, w, 11, 5, stateColor(st));
        Draw.text(g, v.font, s, x - w + 5, y + 2, 0xFFFFFFFF, 0.7f, false);
    }

    // ------------------------------------------------------------------ liste des iles
    static int list(AppView v, GuiGraphics g, int y, int top, int bottom) {
        y = v.section(g, v.cx, y, "Les 13 îles");
        ListTag l = EvClient.isles();
        if (l.isEmpty()) {
            Draw.text(g, v.font, "Connexion au serveur…", v.cx + 4, y + 2, v.DIM, 0.8f, false);
            return y + 16;
        }
        for (Tag x : l) {
            CompoundTag is = (CompoundTag) x;
            String key = is.getString("key"), st = is.getString("state");
            int h = 30;
            if (y + h > top && y < bottom) {
                boolean hv = v.hover(v.cx, y, v.cw, h - 3);
                Draw.round(g, v.cx, y, v.cw, h - 3, 8, hv ? v.CARD2 : v.CARD);
                Draw.round(g, v.cx, y + 4, 3, h - 11, 1, stateColor(st));
                Draw.text(g, v.font, Draw.cut(v.font, is.getString("name"), Math.round((v.cw - 62) / 0.9f)), v.cx + 9, y + 5, v.TXT, 0.9f, false);
                String sub = st.equals("IDLE") ? "Prêt" : is.getString("timer") + (is.getInt("n") > 0 ? "  •  " + is.getInt("n") + " en jeu" : "");
                if (!is.getString("winner").isEmpty() && st.equals("ENDED")) sub = "Vainqueur : " + is.getString("winner");
                Draw.text(g, v.font, Draw.cut(v.font, sub, Math.round((v.cw - 70) / 0.7f)), v.cx + 9, y + 16, v.DIM, 0.7f, false);
                badge(v, g, v.cx + v.cw - 6, y + 8, st);
                if (y >= top && y + h - 3 <= bottom) v.hit(v.cx, y, v.cw, h - 3, () -> { v.islandSel = key; tab = "ctrl"; v.click(); });
            }
            y += h;
        }
        return y;
    }

    // ------------------------------------------------------------------ fiche d'une ile
    static void page(AppView v, GuiGraphics g) {
        CompoundTag is = EvClient.isle(v.islandSel);
        String key = v.islandSel;
        int top = v.cy, bottom = v.cy + v.ch;
        v.soft(g, v.cx, top, 52, 14, "‹ Îles", () -> { v.islandSel = null; v.click(); });
        badge(v, g, v.cx + v.cw - 2, top + 2, is.getString("state"));
        Draw.centered(g, v.font, Draw.cut(v.font, is.getString("name"), v.cw - 4), v.cx + v.cw / 2, top + 18, v.TXT, 1f, true);
        int ty = top + 31, tx = v.cx;
        int tw = (v.cw - 4 * 3) / 5;
        for (String[] t : TABS) { String id = t[0]; v.chip(g, tx, ty, tw, t[1], tab.equals(id), () -> { tab = id; v.click(); }); tx += tw + 3; }
        int y = v.beginScroll(g, ty + 18, bottom);
        int ctop = ty + 18;
        switch (tab) {
            case "opts" -> y = opts(v, g, is, key, y);
            case "players" -> y = players(v, g, is, key, y, ctop, bottom);
            case "scores" -> y = scores(v, g, is, y);
            case "screen" -> y = screen(v, g, is, key, y);
            default -> y = control(v, g, is, key, y);
        }
        v.endScroll(g, y + 6, ctop, bottom);
    }

    static int control(AppView v, GuiGraphics g, CompoundTag is, String key, int y) {
        String st = is.getString("state");
        Draw.round(g, v.cx, y, v.cw, 40, 8, v.CARD);
        String big = st.equals("IDLE") ? "Prêt à lancer" : st.equals("ENDED") ? "Vainqueur : " + is.getString("winner") : is.getString("timer");
        Draw.centered(g, v.font, Draw.cut(v.font, big, Math.round((v.cw - 12) / 1.3f)), v.cx + v.cw / 2, y + 7, v.TXT, 1.3f, false);
        Draw.centered(g, v.font, Draw.cut(v.font, is.getString("how"), Math.round((v.cw - 12) / 0.7f)), v.cx + v.cw / 2, y + 26, v.DIM, 0.7f, false);
        y += 46;
        int bw = (v.cw - 8) / 3;
        boolean running = st.equals("RUNNING") || st.equals("COUNTDOWN") || st.equals("PAUSED");
        v.button(g, v.cx, y, bw, 22, running ? "En cours" : "▶ Lancer", running ? 0xFF3F3F46 : 0xFF16A34A, () -> { if (!running) act("ev_go", key, null); v.click(); });
        v.button(g, v.cx + bw + 4, y, bw, 22, st.equals("PAUSED") ? "▶ Reprendre" : "⏸ Pause", 0xFFD97706, () -> { act("ev_pause", key, null); v.click(); });
        v.button(g, v.cx + 2 * (bw + 4), y, bw, 22, "■ Arrêter", 0xFFDC2626, () -> { act("ev_stop", key, null); v.click(); });
        y += 28;
        y = v.section(g, v.cx, y, "Téléportation");
        int hw = (v.cw - 4) / 2;
        v.soft(g, v.cx, y, hw, 16, "Moi", () -> { act("ev_tpme", key, null); v.click(); });
        v.soft(g, v.cx + hw + 4, y, hw, 16, "Les joueurs", () -> { act("ev_tpall", key, null); v.click(); });
        y += 19;
        v.soft(g, v.cx, y, v.cw, 16, "Tout le serveur sur l'île", () -> { act("ev_tpallall", key, null); v.click(); });
        y += 19;
        v.soft(g, v.cx, y, v.cw, 16, "Remettre l'arène en état", () -> { act("ev_repair", key, null); v.click(); });
        y += 22;
        int n = is.getList("here", Tag.TAG_STRING).size();
        Draw.wrap(g, v.font, n + " joueur(s) au prochain lancement (voir l'onglet Joueurs)", v.cx + 2, y, v.cw - 4, v.DIM, 2);
        return y + 20;
    }

    static int opts(AppView v, GuiGraphics g, CompoundTag is, String key, int y) {
        ListTag os = is.getList("opts", Tag.TAG_COMPOUND);
        if (os.isEmpty()) { Draw.text(g, v.font, "Pas de réglage pour cette île.", v.cx + 2, y + 2, v.DIM, 0.8f, false); return y + 16; }
        for (Tag x : os) {
            CompoundTag o = (CompoundTag) x;
            String k = o.getString("k");
            int val = o.getInt("v"), min = o.getInt("min"), max = o.getInt("max"), step = o.getInt("step");
            ListTag names = o.getList("names", Tag.TAG_STRING);
            Draw.round(g, v.cx, y, v.cw, 32, 7, v.CARD);
            Draw.text(g, v.font, Draw.cut(v.font, o.getString("l"), Math.round((v.cw - 12) / 0.8f)), v.cx + 7, y + 4, v.DIM, 0.8f, false);
            String shown = names.isEmpty() ? String.valueOf(val) : names.getString(Math.max(0, Math.min(names.size() - 1, val)));
            v.soft(g, v.cx + 6, y + 14, 22, 14, "−", () -> { set(key, k, Math.max(min, val - step)); v.click(); });
            Draw.centered(g, v.font, Draw.cut(v.font, shown, v.cw - 70), v.cx + v.cw / 2, y + 17, 0xFFFFFFFF, 1f, true);
            v.soft(g, v.cx + v.cw - 28, y + 14, 22, 14, "+", () -> { set(key, k, Math.min(max, val + step)); v.click(); });
            y += 35;
        }
        Draw.text(g, v.font, "Les réglages servent au prochain lancement.", v.cx + 2, y + 2, v.DIM, 0.7f, false);
        return y + 14;
    }

    static void set(String isle, String k, int val) {
        CompoundTag a = new CompoundTag(); a.putString("k", k); a.putInt("v", val);
        act("ev_set", isle, a);
    }

    static List<String> online() {
        List<String> l = new ArrayList<>();
        var c = Minecraft.getInstance().getConnection();
        if (c != null) for (var p : c.getOnlinePlayers()) l.add(p.getProfile().getName());
        l.sort(String::compareToIgnoreCase);
        return l;
    }

    static boolean has(ListTag l, String n) { for (Tag t : l) if (t.getAsString().equals(n)) return true; return false; }

    static int players(AppView v, GuiGraphics g, CompoundTag is, String key, int y, int top, int bottom) {
        ListTag reg = is.getList("reg", Tag.TAG_STRING), off = is.getList("off", Tag.TAG_STRING), here = is.getList("here", Tag.TAG_STRING);
        CompoundTag tm = is.getCompound("tm");
        boolean teams = is.getBoolean("teams");
        Draw.wrap(g, v.font, reg.isEmpty() ? "Mode auto : tous ceux qui sont sur l'île jouent. Touche « Inscrit » pour choisir à la main."
                : "Mode manuel : seuls les inscrits jouent.", v.cx + 2, y, v.cw - 4, v.DIM, 2);
        y += 20;
        int hw = (v.cw - 4) / 2;
        v.soft(g, v.cx, y, hw, 15, "Remettre en auto", () -> { act("ev_regreset", key, null); v.click(); });
        if (teams) v.soft(g, v.cx + hw + 4, y, hw, 15, "Équipes au hasard", () -> { act("ev_autoteam", key, null); v.click(); });
        y += 20;
        for (String n : online()) {
            if (y + 20 > top && y < bottom) {
                boolean in = has(here, n);
                Draw.round(g, v.cx, y, v.cw, 18, 6, v.CARD);
                Draw.round(g, v.cx + 5, y + 6, 6, 6, 3, in ? 0xFF22C55E : 0xFF6B7280);
                g.drawString(v.font, Draw.cut(v.font, n, v.cw - (teams ? 170 : 120)), v.cx + 15, y + 5, v.TXT, false);
                int mode = has(reg, n) ? 1 : has(off, n) ? 2 : 0;
                String[] ml = {"Auto", "Inscrit", "Exclu"};
                int mx = v.cx + v.cw - (teams ? 152 : 104);
                for (int i = 0; i < 3; i++) {
                    int m = i;
                    v.chip(g, mx + i * 34, y + 2, 32, ml[i], mode == i, () -> { CompoundTag a = new CompoundTag(); a.putString("name", n); a.putInt("mode", m); act("ev_reg", key, a); v.click(); });
                }
                if (teams) {
                    int t = tm.contains(n) ? tm.getInt(n) : -1;
                    v.button(g, v.cx + v.cw - 46, y + 2, 20, 14, "R", t == 0 ? 0xFFDC2626 : 0xFF3F3F46, () -> { CompoundTag a = new CompoundTag(); a.putString("name", n); a.putInt("t", 0); act("ev_team", key, a); v.click(); });
                    v.button(g, v.cx + v.cw - 24, y + 2, 20, 14, "B", t == 1 ? 0xFF2563EB : 0xFF3F3F46, () -> { CompoundTag a = new CompoundTag(); a.putString("name", n); a.putInt("t", 1); act("ev_team", key, a); v.click(); });
                }
            }
            y += 20;
        }
        return y;
    }

    static int scores(AppView v, GuiGraphics g, CompoundTag is, int y) {
        ListTag b = is.getList("board", Tag.TAG_COMPOUND);
        if (!is.getString("winner").isEmpty()) {
            Draw.round(g, v.cx, y, v.cw, 22, 8, 0xFF8B5CF6);
            Draw.centered(g, v.font, Draw.cut(v.font, "★ " + is.getString("winner"), v.cw - 10), v.cx + v.cw / 2, y + 7, 0xFFFFFFFF, 1f, true);
            y += 26;
        }
        if (b.isEmpty()) { Draw.text(g, v.font, "Pas encore de score.", v.cx + 2, y + 2, v.DIM, 0.8f, false); return y + 16; }
        int i = 0;
        for (Tag x : b) {
            CompoundTag r = (CompoundTag) x;
            int col = r.contains("t") ? (r.getInt("t") == 0 ? 0xFFDC2626 : r.getInt("t") == 1 ? 0xFF2563EB : v.CARD) : v.CARD;
            Draw.round(g, v.cx, y, v.cw, 18, 6, i == 0 ? Draw.mix(v.CARD, 0xFFFFD700, 0.18f) : v.CARD);
            if (col != v.CARD) Draw.round(g, v.cx, y + 3, 3, 12, 1, col);
            g.drawString(v.font, Draw.cut(v.font, r.getString("n"), v.cw - 90), v.cx + 8, y + 5, v.TXT, false);
            String val = r.getString("v");
            g.drawString(v.font, val, v.cx + v.cw - 6 - v.font.width(val), y + 5, v.DIM, false);
            y += 20; i++;
        }
        return y;
    }

    static final String[] PRESETS = {"Ça commence dans 5 minutes !", "Rendez-vous sur l'île !", "Bravo à tous !", "Pause, on revient vite"};

    static int screen(AppView v, GuiGraphics g, CompoundTag is, String key, int y) {
        Draw.wrap(g, v.font, "Les écrans géants posés près de l'île affichent ce que tu choisis ici.", v.cx + 2, y, v.cw - 4, v.DIM, 2);
        y += 20;
        String[] modes = {"Auto", "Scores", "Vainqueur", "Annonce"};
        int cur = is.getInt("screen");
        int cw = (v.cw - 9) / 4;
        for (int i = 0; i < 4; i++) {
            int m = i;
            v.chip(g, v.cx + i * (cw + 3), y, cw, modes[i], cur == i, () -> { CompoundTag a = new CompoundTag(); a.putInt("mode", m); act("ev_screen", key, a); v.click(); });
        }
        y += 20;
        y = v.section(g, v.cx, y, "Annonce");
        Draw.round(g, v.cx, y, v.cw, 18, 6, v.CARD);
        Runnable send = () -> {
            CompoundTag a = new CompoundTag(); a.putInt("mode", 3); a.putString("text", v.boxValue());
            act("ev_screen", key, a); v.clearBox(); v.click();
        };
        v.box("evann", v.cx + 6, y + 5, v.cw - 60, 60, "Écris ton annonce…", send);
        v.button(g, v.cx + v.cw - 50, y + 2, 48, 14, "Afficher", 0xFF8B5CF6, send);
        y += 22;
        if (!is.getString("ann").isEmpty()) { Draw.text(g, v.font, Draw.cut(v.font, "Affichée : « " + is.getString("ann") + " »", Math.round((v.cw - 4) / 0.75f)), v.cx + 2, y, v.TXT, 0.75f, false); y += 12; }
        for (String p : PRESETS) {
            v.soft(g, v.cx, y, v.cw, 15, p, () -> { CompoundTag a = new CompoundTag(); a.putInt("mode", 3); a.putString("text", p); act("ev_screen", key, a); v.click(); });
            y += 18;
        }
        y += 4;
        Draw.wrap(g, v.font, "Pour poser un écran : appli Donner → objet « Écran géant d'event », puis pose-le près de l'île.", v.cx + 2, y, v.cw - 4, v.DIM, 3);
        return y + 30;
    }

    // ------------------------------------------------------------------ boutons generaux (sans le livre-telecommande)
    static int global(AppView v, GuiGraphics g, int y, int top, int bottom) {
        int gc = v.cw < 220 ? 1 : 2, bw = (v.cw - 4 * (gc - 1)) / gc;
        String[][] global = {{"Aller au spawn", "spawn"}, {"Ramener tout le monde", "return"}, {"Surprise maintenant", "surprise"},
                {"Surprises : ON", "son"}, {"Surprises : OFF", "soff"}, {"Défi suivant", "next"}, {"Classement events", "rank"},
                {"Qui est où ?", "where"}, {"Points TAB : ON", "tabon"}, {"Points TAB : OFF", "taboff"}, {"Soigner tout le monde", "heal"}, {"Couper les anciens blocs", "off"},
                {"/manger : ON", "mangeron"}, {"/manger : OFF", "mangeroff"}};
        y = v.section(g, v.cx, y, "Serveur et events");
        for (int i = 0; i < global.length; i++) {
            String id = global[i][1];
            int x = v.cx + (i % gc) * (bw + 4), yy = y + (i / gc) * 17;
            if (yy >= top && yy + 15 <= bottom) v.soft(g, x, yy, bw, 15, global[i][0], () -> {
                switch (id) {
                    case "spawn" -> AdminActions.spawn();
                    case "return" -> AdminActions.returnAll();
                    case "surprise" -> AdminActions.surpriseNow();
                    case "son" -> AdminActions.surprises(true);
                    case "soff" -> AdminActions.surprises(false);
                    case "next" -> AdminActions.nextChallenge();
                    case "rank" -> AdminActions.ranking();
                    case "where" -> AdminActions.whoIsWhere();
                    case "tabon" -> AdminActions.pointsTab(true);
                    case "taboff" -> AdminActions.pointsTab(false);
                    case "heal" -> AdminActions.healAll();
                    case "off" -> ClientHooks.action("ev_off", new CompoundTag());
                    case "mangeron", "mangeroff" -> { CompoundTag t = new CompoundTag(); t.putBoolean("on", id.equals("mangeron")); ClientHooks.action("manger_set", t); }
                    default -> {}
                }
                v.click();
            });
        }
        return y + ((global.length + gc - 1) / gc) * 17 + 4;
    }
}
