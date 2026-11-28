package rebirth.plus.client.apps;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import rebirth.plus.client.ClientHooks;
import rebirth.plus.client.ClientState;
import rebirth.plus.client.Draw;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Applis Meteo + Calendrier et Courses chronometrees. */
public final class AgendaApps {
    private AgendaApps() {}

    public static CompoundTag agenda = new CompoundTag(), races = new CompoundTag();
    static String raceType = "pied";

    static String ticks(int t) {
        int min = t / 20 / 60;
        if (min < 60) return min + " min";
        return (min / 60) + " h " + (min % 60) + " min";
    }

    // ------------------------------------------------------------------ Meteo + Calendrier
    static void meteo(AppView v, GuiGraphics g) {
        CompoundTag a = agenda;
        boolean rain = a.getBoolean("rain"), thunder = a.getBoolean("thunder");
        int sky = thunder ? 0xFF334155 : rain ? 0xFF475569 : 0xFF38BDF8;
        Draw.roundGradient(g, v.cx, v.cy, v.cw, 64, 10, sky, Draw.mix(sky, 0xFF0F172A, 0.6f));
        Draw.text(g, v.font, thunder ? "⚡" : rain ? "☂" : "☀", v.cx + 10, v.cy + 14, 0xFFFFFFFF, 2.6f, true);
        Draw.text(g, v.font, thunder ? "Orage" : rain ? "Pluie" : "Beau temps", v.cx + 44, v.cy + 12, 0xFFFFFFFF, v.cw < 200 ? 0.9f : 1.2f, true);
        long dt = a.getLong("dayTime") % 24000;
        int h = (int) ((dt / 1000 + 6) % 24), m = (int) (dt % 1000 * 60 / 1000);
        Draw.text(g, v.font, String.format("Jour %d • %02d:%02d", a.getLong("day") + 1, h, m), v.cx + 44, v.cy + 28, 0xFFE2E8F0, 0.8f, false);
        String next;
        if (thunder) next = "L'orage s'arrête dans environ " + ticks(a.getInt("thunderTime"));
        else if (rain) next = "La pluie s'arrête dans environ " + ticks(a.getInt("rainTime"));
        else if (a.getInt("clear") > 0) next = "Beau temps garanti encore " + ticks(a.getInt("clear"));
        else next = "Pluie prévue dans environ " + ticks(a.getInt("rainTime"));
        Draw.text(g, v.font, Draw.cut(v.font, next, (int) ((v.cw - 52) / 0.7f)), v.cx + 44, v.cy + 42, 0xFFE2E8F0, 0.7f, false);
        if (!thunder && !rain && a.getInt("thunderTime") > 0 && a.getInt("thunderTime") < a.getInt("rainTime") + 6000)
            Draw.text(g, v.font, "⚡ Risque d'orage ensuite", v.cx + 44, v.cy + 52, 0xFFFDE68A, 0.65f, false);
        int top = v.cy + 70, bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        Draw.text(g, v.font, "CALENDRIER", v.cx + 2, y, v.DIM, 0.75f, false);
        y += 12;
        String[] days = {"", "lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi", "dimanche"};
        int hd = a.getInt("huntDay");
        row(v, g, y, "🏴‍☠", hd > 0 ? "Chasse au trésor : chaque " + days[Math.min(7, hd)] + " à " + a.getInt("huntHour") + " h" : "Chasse au trésor : lancée par l'admin", 0xFFF59E0B);
        y += 24;
        CompoundTag c = a.getCompound("contests");
        if (c.getBoolean("hunt")) { row(v, g, y, "★", "Chasse au trésor EN COURS !", 0xFFEF4444); y += 24; }
        if (c.getBoolean("contest")) { row(v, g, y, "♛", "Concours " + c.getString("type") + " en cours !", 0xFF8B5CF6); y += 24; }
        SimpleDateFormat df = new SimpleDateFormat("EEE dd/MM HH:mm", Locale.FRANCE);
        ListTag ev = a.getList("events", 10);
        for (int i = 0; i < ev.size(); i++) {
            CompoundTag e = ev.getCompound(i);
            row(v, g, y, "◷", df.format(new Date(e.getLong("t"))) + " — " + e.getString("x"), 0xFF0EA5E9);
            int idx = i;
            if (v.admin) v.button(g, v.cx + v.cw - 22, y + 4, 18, 14, "✖", 0xFFFF3B30, () -> { CompoundTag t = new CompoundTag(); t.putInt("i", idx); ClientHooks.action("agenda_del", t); v.click(); });
            y += 24;
        }
        if (ev.isEmpty()) { Draw.text(g, v.font, "Pas d'autre événement prévu.", v.cx + 2, y, v.DIM, 0.75f, false); y += 12; }
        if (v.admin) {
            y += 4;
            Draw.round(g, v.cx, y, v.cw, 16, 6, v.CARD);
            v.box("agenda", v.cx + 5, y + 4, v.cw - 10, 80, "Admin : « 25/12 20:00 Fête de Noël »", () -> {
                String s = v.boxValue().trim();
                try {
                    String[] parts = s.split(" ", 3);
                    Date d = new SimpleDateFormat("dd/MM HH:mm yyyy", Locale.FRANCE).parse(parts[0] + " " + parts[1] + " " + (new Date().getYear() + 1900));
                    CompoundTag t = new CompoundTag(); t.putLong("t", d.getTime()); t.putString("x", parts[2]);
                    ClientHooks.action("agenda_add", t); v.clearBox();
                } catch (Exception ignored) {}
            });
            y += 20;
        }
        v.endScroll(g, y, top, bottom);
    }

    static void row(AppView v, GuiGraphics g, int y, String icon, String txt, int col) {
        Draw.round(g, v.cx, y, v.cw, 21, 7, v.CARD);
        Draw.round(g, v.cx + 3, y + 3, 15, 15, 5, col);
        Draw.centered(g, v.font, icon.length() > 1 ? "☠" : icon, v.cx + 10, y + 7, 0xFFFFFFFF, 0.75f, false);
        Draw.text(g, v.font, Draw.cut(v.font, txt, (int) ((v.cw - 50) / 0.75f)), v.cx + 22, y + 7, v.TXT, 0.75f, false);
    }

    // ------------------------------------------------------------------ Courses
    static void courses(AppView v, GuiGraphics g) {
        CompoundTag all = races.getCompound("all");
        ListTag draft = races.getList("draft", 10);
        boolean editing = races.contains("draft") || "new".equals(v.tab);
        int top = v.cy, bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        if (races.contains("run")) {
            CompoundTag r = races.getCompound("run");
            Draw.round(g, v.cx, y, v.cw, 30, 8, 0xFF14532D);
            Draw.text(g, v.font, "Course en cours : point " + r.getInt("next") + " / " + (r.getInt("total") - 1), v.cx + 6, y + 5, 0xFFFFFFFF, 0.85f, false);
            v.button(g, v.cx + v.cw - 60, y + 7, 56, 16, "Abandonner", 0xFFFF3B30, () -> { ClientHooks.action("race_quit", new CompoundTag()); v.click(); });
            y += 34;
        }
        if (editing) {
            Draw.text(g, v.font, "NOUVEAU CIRCUIT — " + draft.size() + " point(s)", v.cx + 2, y, v.DIM, 0.75f, false);
            y += 12;
            String[][] types = {{"pied", "À pied"}, {"bateau", "Bateau"}, {"avion", "Avion"}};
            int w = (v.cw - 6) / 3;
            for (int i = 0; i < 3; i++) { String t = types[i][0]; v.chip(g, v.cx + i * (w + 3), y, w, types[i][1], raceType.equals(t), () -> raceType = t); }
            y += 18;
            Draw.wrap(g, v.font, "Va à chaque point du parcours (le 1er est le départ, le dernier l'arrivée) et appuie sur « Point ici ».", v.cx + 2, y, v.cw - 4, v.DIM, 3);
            y += 30;
            int hw = (v.cw - 4) / 2;
            v.button(g, v.cx, y, hw, 18, "⚑ Point ici", 0xFF22C55E, () -> { ClientHooks.action("race_point", new CompoundTag()); v.click(); });
            v.button(g, v.cx + hw + 4, y, hw, 18, "↶ Annuler le dernier", 0xFF5A5A66, () -> { ClientHooks.action("race_undo", new CompoundTag()); v.click(); });
            y += 22;
            Draw.round(g, v.cx, y, v.cw, 16, 6, v.CARD);
            v.box("racename", v.cx + 5, y + 4, v.cw - 10, 24, "Nom du circuit", null);
            y += 20;
            v.button(g, v.cx, y, hw, 18, "Enregistrer", 0xFF0EA5E9, () -> {
                CompoundTag t = new CompoundTag(); t.putString("name", v.boxValue()); t.putString("type", raceType);
                ClientHooks.action("race_save", t); v.clearBox(); v.tab = ""; v.click();
            });
            v.button(g, v.cx + hw + 4, y, hw, 18, "Abandonner", 0xFF5A5A66, () -> { ClientHooks.action("race_cancel", new CompoundTag()); v.tab = ""; v.click(); });
            y += 22;
            v.endScroll(g, y, top, bottom);
            return;
        }
        v.button(g, v.cx, y, v.cw, 18, "✚ Créer un circuit", 0xFF22C55E, () -> { v.tab = "new"; v.click(); });
        y += 22;
        if (all.isEmpty()) { Draw.wrap(g, v.font, "Aucun circuit. Crée le premier : à pied, en bateau ou en avion !", v.cx + 2, y, v.cw - 4, v.DIM, 3); y += 24; }
        String me = Minecraft.getInstance().player == null ? "" : Minecraft.getInstance().player.getGameProfile().getName();
        for (String id : all.getAllKeys()) {
            CompoundTag c = all.getCompound(id);
            ListTag best = c.getList("best", 10);
            CompoundTag p0 = c.getList("pts", 10).getCompound(0);
            int h = 46 + Math.min(3, best.size()) * 10;
            Draw.round(g, v.cx, y, v.cw, h, 8, v.CARD);
            String ic = c.getString("type").equals("bateau") ? "⛵" : c.getString("type").equals("avion") ? "✈" : "♟";
            g.drawString(v.font, Draw.cut(v.font, ic + " " + c.getString("name"), v.cw - 80), v.cx + 6, y + 5, v.TXT, false);
            Draw.text(g, v.font, c.getList("pts", 10).size() + " points • par " + c.getString("by") + " • départ " + p0.getInt("x") + " " + p0.getInt("z"), v.cx + 6, y + 17, v.DIM, 0.65f, false);
            for (int i = 0; i < Math.min(3, best.size()); i++) {
                CompoundTag b = best.getCompound(i);
                long ms = b.getLong("ms");
                Draw.text(g, v.font, (i + 1) + ". " + b.getString("n") + "  " + String.format("%d:%02d.%d", ms / 60000, (ms / 1000) % 60, (ms / 100) % 10), v.cx + 8, y + 28 + i * 10, b.getString("n").equals(me) ? 0xFFFACC15 : v.TXT, 0.7f, false);
            }
            v.button(g, v.cx + v.cw - 60, y + 5, 56, 16, "Courir", 0xFF0EA5E9, () -> { ClientHooks.action("race_start", "id", id); v.click(); });
            if (c.getString("by").equals(me) || v.admin) v.button(g, v.cx + v.cw - 22, y + h - 18, 18, 14, "✖", 0xFF5A5A66, () -> { ClientHooks.action("race_del", "id", id); v.click(); });
            y += h + 4;
        }
        v.endScroll(g, y, top, bottom);
    }
}
