package rebirth.plus.client.apps;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import rebirth.plus.client.ClientHooks;
import rebirth.plus.client.ClientState;
import rebirth.plus.client.Draw;

/** Appli Concours (joueurs) + reglages des evenements dans le tel admin. */
final class ContestApp {
    private ContestApp() {}

    private static final String[] DAYS = {"jamais", "lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi", "dimanche"};

    static void render(AppView v, GuiGraphics g) {
        CompoundTag c = ClientState.contests;
        int top = v.cy, bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        // chasse au tresor
        boolean hunt = c.getBoolean("hunt");
        Draw.roundGradient(g, v.cx, y, v.cw, 38, 9, hunt ? 0xFFD97706 : 0xFF57534E, 0xFF1C1917);
        g.drawString(v.font, hunt ? "✧ CHASSE AU TRÉSOR EN COURS" : "✧ Grande chasse au trésor", v.cx + 8, y + 5, 0xFFFFFFFF, true);
        String sub = hunt ? "Suis les indices dans le chat ! " + c.getList("hWin", Tag.TAG_STRING).size() + " / 3 gagnants"
                : (c.getInt("huntDay") == 0 ? "Lancée par l'admin" : "Chaque " + DAYS[Math.max(0, Math.min(7, c.getInt("huntDay")))] + " à " + c.getInt("huntHour") + " h");
        Draw.text(g, v.font, Draw.cut(v.font, sub, Math.round((v.cw - 16) / 0.75f)), v.cx + 8, y + 20, 0xDDFFFFFF, 0.75f, false);
        y += 44;
        // concours
        boolean on = c.getBoolean("contest");
        String type = c.getString("type");
        Draw.roundGradient(g, v.cx, y, v.cw, 38, 9, on ? 0xFF1DA1F2 : 0xFF334155, 0xFF0F172A);
        g.drawString(v.font, on ? (type.equals("photo") ? "◉ CONCOURS PHOTO" : "⌂ CONCOURS DE CONSTRUCTION") : "Pas de concours en ce moment", v.cx + 8, y + 5, 0xFFFFFFFF, true);
        long left = c.getLong("end") - System.currentTimeMillis();
        String s2 = on ? "Publie sur le Rézo avec #concours • fin dans " + Math.max(0, left / 60000) + " min" : (c.getString("lastWin").isEmpty() ? "L'admin lance les concours" : "Dernier gagnant : " + c.getString("lastWin"));
        Draw.text(g, v.font, Draw.cut(v.font, s2, Math.round((v.cw - 16) / 0.75f)), v.cx + 8, y + 20, 0xDDFFFFFF, 0.75f, false);
        y += 44;
        if (on) {
            var e = c.getList("entries", Tag.TAG_COMPOUND);
            y = v.section(g, v.cx, y, "Participations (" + e.size() + ") • 1 vote, pas pour toi");
            String my = c.getString("myVote");
            for (int i = 0; i < e.size(); i++) {
                CompoundTag o = e.getCompound(i);
                boolean voted = o.getString("post").equals(my);
                Draw.round(g, v.cx, y, v.cw, 30, 7, voted ? v.CARD2 : v.CARD);
                g.drawString(v.font, Draw.cut(v.font, o.getString("n") + "  •  " + o.getInt("votes") + " ♥", v.cw - 10), v.cx + 6, y + 3, v.TXT, false);
                Draw.text(g, v.font, Draw.cut(v.font, o.getString("txt"), Math.round((v.cw - 12) / 0.65f)), v.cx + 6, y + 13, v.DIM, 0.65f, false);
                String post = o.getString("post");
                if (y >= top && y + 30 <= bottom) {
                    v.button(g, v.cx + v.cw - 52, y + 16, 48, 11, voted ? "Voté ✔" : "Voter", voted ? 0xFF15803D : 0xFF1DA1F2, () -> { ClientHooks.action("contest_vote", "post", post); v.click(); });
                    if (type.equals("construction")) v.soft(g, v.cx + v.cw - 104, y + 16, 48, 11, "Y aller", () -> { ClientHooks.action("contest_tp", "post", post); v.click(); });
                }
                y += 33;
            }
        }
        v.endScroll(g, y + 4, top, bottom);
    }

    /** reglages pour le tel admin (appele depuis l'appli Serveur) */
    static int admin(AppView v, GuiGraphics g, int y) {
        CompoundTag c = ClientState.contests;
        y = v.section(g, v.cx, y, "Chasse au trésor");
        int bw = (v.cw - 8) / 3;
        v.button(g, v.cx, y, bw, 14, "Lancer", 0xFFD97706, () -> { ClientHooks.action("adm_hunt", new CompoundTag()); v.click(); });
        v.soft(g, v.cx + bw + 4, y, bw, 14, "Arrêter", () -> { ClientHooks.action("adm_hunt_stop", new CompoundTag()); v.click(); });
        y += 18;
        int day = c.getInt("huntDay"), hour = c.getInt("huntHour");
        Draw.text(g, v.font, "Auto : " + DAYS[Math.max(0, Math.min(7, day))] + " à " + hour + " h", v.cx + 2, y + 3, v.TXT, 0.8f, false);
        v.soft(g, v.cx + v.cw - 92, y, 44, 14, "Jour ⇄", () -> setHunt(v, (day + 1) % 8, hour));
        v.soft(g, v.cx + v.cw - 44, y, 44, 14, "Heure ⇄", () -> setHunt(v, day, (hour + 1) % 24));
        y += 20;
        y = v.section(g, v.cx, y, "Concours (votes au Rézo)");
        String[] types = {"photo", "construction"};
        int[] mins = {30, 120, 1440};
        String[] ml = {"30 min", "2 h", "24 h"};
        for (String t : types) {
            Draw.text(g, v.font, t.equals("photo") ? "Photo :" : "Construction :", v.cx + 2, y + 3, v.TXT, 0.75f, false);
            int bx = v.cx + 70, w3 = (v.cw - 70 - 8) / 3;
            for (int k = 0; k < 3; k++) {
                int m = mins[k];
                v.button(g, bx + k * (w3 + 4), y, w3, 13, ml[k], 0xFF1DA1F2, () -> {
                    CompoundTag a = new CompoundTag(); a.putString("type", t); a.putInt("min", m);
                    ClientHooks.action("adm_contest2", a); v.click();
                });
            }
            y += 17;
        }
        return y + 4;
    }

    private static void setHunt(AppView v, int day, int hour) {
        CompoundTag a = new CompoundTag(); a.putInt("day", day); a.putInt("hour", hour);
        ClientHooks.action("adm_hunt_time", a);
        v.click();
    }
}
