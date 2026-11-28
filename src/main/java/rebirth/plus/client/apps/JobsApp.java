package rebirth.plus.client.apps;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import rebirth.plus.client.ClientState;
import rebirth.plus.client.Draw;

import java.util.List;

/** Appli Metier (tablette et PC) : Tech, Exploration, Nature -> niveau, gains, classement et raccourcis vers les applis du metier. */
final class JobsApp {
    private JobsApp() {}

    private static final String[] JOBS = {"tech", "explo", "nature"};
    private static final String[] NAMES = {"Tech", "Exploration", "Nature"};
    private static final String[] TITLES = {"Ingénieur", "Explorateur", "Naturaliste"};
    private static final int[] COLORS = {0xFF22D3EE, 0xFF3B82F6, 0xFF22C55E};
    private static final String[] SYMS = {"✦", "✧", "❀"};
    /** applis de chaque metier : id, nom */
    private static final String[][][] APPS = {
            {{"usine", "Usine"}, {"recherche", "Recherche"}, {"contrats", "Contrats"}, {"boutique", "Boutique Tech"}, {"guide", "Guide"}},
            {{"explo", "Explo"}, {"shop_explo", "Boutique Explo"}, {"map", "Carte"}, {"bourse", "Bourse"}},
            {{"nature", "Nature"}, {"shop_nature", "Boutique Nature"}, {"photo", "Photo"}, {"bourse", "Bourse"}}};

    static void render(AppView v, GuiGraphics g) {
        CompoundTag t = ClientState.jobs;
        if (v.tab.isEmpty()) v.tab = "tech";
        int k = Math.max(0, List.of(JOBS).indexOf(v.tab));
        int col = COLORS[k];
        // onglets
        int tw = (v.cw - 8) / 3;
        for (int i = 0; i < 3; i++) {
            String id = JOBS[i];
            v.chip(g, v.cx + i * (tw + 4), v.cy, tw, SYMS[i] + " " + NAMES[i], v.tab.equals(id), () -> { v.tab = id; v.scroll = 0; v.click(); });
        }
        int top = v.cy + 18, bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        CompoundTag j = t.getCompound(JOBS[k]);
        int lv = Math.max(1, j.getInt("lv"));
        long pts = j.getLong("pts"), cur = j.getLong("cur"), next = j.getLong("next");
        // carte du niveau
        Draw.roundGradient(g, v.cx, y, v.cw, 46, 10, col, Draw.mix(col, 0xFF000000, 0.6f));
        g.drawString(v.font, TITLES[k] + " • niveau " + lv + (lv >= 50 ? " (max)" : ""), v.cx + 9, y + 6, 0xFFFFFFFF, true);
        Draw.text(g, v.font, AppView.fmt(pts) + " points" + (lv < 50 ? " • prochain niveau à " + AppView.fmt(next) : ""), v.cx + 9, y + 19, 0xDDFFFFFF, 0.7f, false);
        Draw.round(g, v.cx + 9, y + 31, v.cw - 18, 6, 3, 0x55000000);
        float f = lv >= 50 ? 1f : (float) (pts - cur) / Math.max(1, next - cur);
        Draw.round(g, v.cx + 9, y + 31, Math.max(4, Math.round((v.cw - 18) * Math.min(1f, f))), 6, 3, 0xFFFFFFFF);
        y += 52;
        // raccourcis
        y = v.section(g, v.cx, y, "Applis du métier");
        String[][] apps = APPS[k];
        int cols = v.wide ? apps.length : 2, bw = (v.cw - 4 * (cols - 1)) / cols;
        for (int i = 0; i < apps.length; i++) {
            String id = apps[i][0];
            int bx = v.cx + (i % cols) * (bw + 4), by = y + (i / cols) * 18;
            if (by >= top && by + 15 <= bottom) v.button(g, bx, by, bw, 15, apps[i][1], Draw.mix(col, 0xFF000000, 0.35f), () -> { if (v.opener != null) v.opener.accept(id); v.click(); });
        }
        y += ((apps.length + cols - 1) / cols) * 18 + 4;
        // graphique 14 jours
        y = v.section(g, v.cx, y, "Points gagnés (14 derniers jours)");
        int gh = 54;
        Draw.round(g, v.cx, y, v.cw, gh, 8, v.CARD);
        var hist = t.getList("hist", Tag.TAG_INT_ARRAY);
        int max = 1;
        for (int i = 0; i < hist.size(); i++) { int[] d = hist.getIntArray(i); if (d.length > k) max = Math.max(max, d[k]); }
        int n = Math.max(1, hist.size()), bw2 = Math.max(2, (v.cw - 16) / n - 2);
        for (int i = 0; i < hist.size(); i++) {
            int[] d = hist.getIntArray(i);
            int val = d.length > k ? d[k] : 0;
            int bh = Math.round((gh - 18) * val / (float) max);
            int bx = v.cx + 8 + i * (bw2 + 2);
            Draw.round(g, bx, y + gh - 8 - Math.max(1, bh), bw2, Math.max(1, bh), 1, i == hist.size() - 1 ? col : Draw.alpha(col, 0.55f));
        }
        Draw.text(g, v.font, "max " + AppView.fmt(max) + " / jour", v.cx + 8, y + 3, v.DIM, 0.6f, false);
        y += gh + 6;
        // classement
        y = v.section(g, v.cx, y, "Classement " + NAMES[k] + (j.getInt("rank") > 0 ? " • tu es " + j.getInt("rank") + (j.getInt("rank") == 1 ? "er" : "e") : ""));
        var lb = j.getList("lb", Tag.TAG_COMPOUND);
        if (lb.isEmpty()) { Draw.text(g, v.font, "Personne pour l'instant.", v.cx + 4, y + 2, v.FAINT, 0.8f, false); y += 14; }
        for (int i = 0; i < lb.size(); i++) {
            CompoundTag e = lb.getCompound(i);
            Draw.round(g, v.cx, y, v.cw, 16, 6, i % 2 == 0 ? v.CARD : v.CARD2);
            String medal = i == 0 ? "🥇" : i == 1 ? "🥈" : i == 2 ? "🥉" : (i + 1) + ".";
            g.drawString(v.font, Draw.cut(v.font, medal + " " + e.getString("n"), v.cw - 90), v.cx + 6, y + 4, v.TXT, false);
            String r = "niv. " + e.getInt("l") + " • " + AppView.fmt(e.getLong("p"));
            Draw.text(g, v.font, r, v.cx + v.cw - 6 - Math.round(v.font.width(r) * 0.75f), y + 5, col, 0.75f, false);
            y += 18;
        }
        // recompenses
        y += 4;
        y = v.section(g, v.cx, y, "Récompenses");
        String[] rw = {"Niveau 10 : titre", "Niveau 20 : fond d'écran exclusif", "Niveau 25 : titre", "Niveau 30 : coque exclusive", "Niveau 40 : déco exclusive", "Niveau 50 : titre légendaire"};
        int[] lvls = {10, 20, 25, 30, 40, 50};
        for (int i = 0; i < rw.length; i++) {
            boolean ok = lv >= lvls[i];
            Draw.text(g, v.font, (ok ? "✔ " : "○ ") + rw[i], v.cx + 4, y, ok ? col : v.DIM, 0.75f, false);
            y += 10;
        }
        v.endScroll(g, y + 6, top, bottom);
    }
}
