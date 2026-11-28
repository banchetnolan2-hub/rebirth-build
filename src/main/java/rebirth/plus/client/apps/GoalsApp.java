package rebirth.plus.client.apps;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import rebirth.plus.client.Draw;

/** v7 : appli « Objectifs » — tutoriel, quetes du jour / de la semaine, succes, passe de saison. */
public final class GoalsApp {
    private GoalsApp() {}

    public static CompoundTag data = new CompoundTag();
    static String tab = "quests";

    static void progress(AppView v, GuiGraphics g, int x, int y, int w, long p, long need, int col) {
        Draw.round(g, x, y, w, 5, 2, 0x33FFFFFF);
        int fw = need <= 0 ? w : (int) Math.round(w * Math.min(1.0, p / (double) need));
        if (fw > 0) Draw.round(g, x, y, Math.max(4, fw), 5, 2, col);
    }

    static int quest(AppView v, GuiGraphics g, CompoundTag q, int y, int col) {
        boolean done = q.getBoolean("done");
        Draw.round(g, v.cx, y, v.cw, 40, 8, done ? Draw.mix(v.CARD, 0xFF22C55E, 0.15f) : v.CARD);
        Draw.text(g, v.font, (done ? "✔ " : "") + Draw.cut(v.font, q.getString("t"), Math.round((v.cw - 14) / 0.8f)), v.cx + 7, y + 5, done ? 0xFF86EFAC : v.TXT, 0.8f, false);
        String r = "+" + q.getInt("coins") + " ◎  ·  +" + q.getInt("sxp") + " XP";
        Draw.text(g, v.font, r, v.cx + 7, y + 16, 0xFFFFD34D, 0.65f, false);
        String pr = done ? "Fait" : q.getLong("p") + "/" + q.getLong("need");
        int pw = Math.round(v.font.width(pr) * 0.65f);
        progress(v, g, v.cx + 7, y + 29, v.cw - 18 - pw, q.getLong("p"), q.getLong("need"), done ? 0xFF22C55E : col);
        Draw.text(g, v.font, pr, v.cx + v.cw - 7 - pw, y + 28, v.DIM, 0.65f, false);
        return y + 44;
    }

    static void render(AppView v, GuiGraphics g) {
        int top = v.cy, bottom = v.cy + v.ch;
        String[][] tabs = {{"quests", "Quêtes"}, {"ach", "Succès"}, {"season", "Saison"}};
        int tw = (v.cw - 6) / 3;
        for (int i = 0; i < 3; i++) { String id = tabs[i][0]; v.chip(g, v.cx + i * (tw + 3), top, tw, tabs[i][1], tab.equals(id), () -> { tab = id; v.scroll = 0; v.click(); }); }
        int y = v.beginScroll(g, top + 18, bottom);
        if (data.isEmpty()) { Draw.text(g, v.font, "Chargement…", v.cx + 4, y + 4, v.DIM, 0.8f, false); v.endScroll(g, y + 20, top + 18, bottom); return; }
        switch (tab) {
            case "ach" -> y = achievements(v, g, y);
            case "season" -> y = season(v, g, y);
            default -> y = quests(v, g, y);
        }
        v.endScroll(g, y + 6, top + 18, bottom);
    }

    static int quests(AppView v, GuiGraphics g, int y) {
        if (data.contains("tuto")) {
            y = v.section(g, v.cx, y, "Tutoriel  " + (data.getInt("tutoStep") + 1) + " / " + data.getInt("tutoN"));
            y = quest(v, g, data.getCompound("tuto"), y, 0xFF8B5CF6);
        }
        y = v.section(g, v.cx, y, "Quêtes du jour");
        for (Tag t : data.getList("dq", Tag.TAG_COMPOUND)) y = quest(v, g, (CompoundTag) t, y, 0xFF0A84FF);
        y = v.section(g, v.cx, y, "Quêtes de la semaine");
        for (Tag t : data.getList("wq", Tag.TAG_COMPOUND)) y = quest(v, g, (CompoundTag) t, y, 0xFFFF9F0A);
        Draw.text(g, v.font, "Nouvelles quêtes chaque jour à minuit et chaque lundi.", v.cx + 2, y + 2, v.DIM, 0.7f, false);
        return y + 14;
    }

    static int achievements(AppView v, GuiGraphics g, int y) {
        ListTag l = data.getList("ach", Tag.TAG_COMPOUND);
        int got = 0;
        for (Tag t : l) if (((CompoundTag) t).getBoolean("ok")) got++;
        Draw.round(g, v.cx, y, v.cw, 26, 8, v.CARD);
        Draw.text(g, v.font, "🏆 " + got + " / " + l.size() + " succès", v.cx + 8, y + 5, 0xFFFFD34D, 1f, false);
        progress(v, g, v.cx + 8, y + 17, v.cw - 16, got, l.size(), 0xFFFFD34D);
        y += 30;
        // d'abord ceux qu'on est en train de faire, puis les debloques
        for (int pass = 0; pass < 2; pass++) for (Tag t : l) {
            CompoundTag a = (CompoundTag) t;
            boolean ok = a.getBoolean("ok");
            if ((pass == 0) == ok) continue;
            Draw.round(g, v.cx, y, v.cw, 34, 8, ok ? Draw.mix(v.CARD, 0xFFFFD34D, 0.12f) : v.CARD);
            Draw.text(g, v.font, (ok ? "🏆 " : "") + Draw.cut(v.font, a.getString("n"), Math.round((v.cw - 16) / 0.85f) - 12), v.cx + 7, y + 4, ok ? 0xFFFFE08A : v.TXT, 0.85f, false);
            Draw.text(g, v.font, Draw.cut(v.font, a.getString("d"), Math.round((v.cw - 14) / 0.7f)), v.cx + 7, y + 14, v.DIM, 0.7f, false);
            if (!ok) progress(v, g, v.cx + 7, y + 25, v.cw - 14, a.getLong("p"), a.getLong("need"), 0xFFFFD34D);
            else Draw.text(g, v.font, Draw.cut(v.font, a.getString("r"), Math.round((v.cw - 14) / 0.65f)), v.cx + 7, y + 24, 0xFFC69BFF, 0.65f, false);
            y += 37;
        }
        return y;
    }

    static int season(AppView v, GuiGraphics g, int y) {
        int tier = data.getInt("tier"), tiers = data.getInt("tiers"), per = data.getInt("per");
        long sxp = data.getLong("sxp");
        Draw.roundGradient(g, v.cx, y, v.cw, 52, 10, 0xFF7C3AED, 0xFF1E1B4B);
        Draw.text(g, v.font, v.cw < 200 ? "SAISON 1" : "PASSE DE SAISON 1", v.cx + 9, y + 6, 0xFFE9D5FF, 0.65f, false);
        Draw.text(g, v.font, "Palier " + tier + " / " + tiers, v.cx + 9, y + 16, 0xFFFFFFFF, 1.2f, false);
        long into = sxp - (long) tier * per;
        String dl = data.getLong("daysLeft") + " j restants";
        if (tier < tiers) {
            progress(v, g, v.cx + 9, y + 33, v.cw - 18, into, per, 0xFFFDE047);
            Draw.text(g, v.font, into + " / " + per + " XP", v.cx + 9, y + 42, 0xFFE9D5FF, 0.65f, false);
        } else Draw.text(g, v.font, "Saison terminée, bravo !", v.cx + 9, y + 36, 0xFFFDE047, 0.8f, false);
        Draw.text(g, v.font, dl, v.cx + v.cw - 9 - Math.round(v.font.width(dl) * 0.65f), y + 6, 0xFFE9D5FF, 0.65f, false);
        y += 58;
        Draw.text(g, v.font, "+1 XP par minute de jeu,", v.cx + 2, y, v.DIM, 0.65f, false);
        Draw.text(g, v.font, "+ quêtes et succès.", v.cx + 2, y + 8, v.DIM, 0.65f, false);
        y += 20;
        ListTag rw = data.getList("rewards", Tag.TAG_STRING);
        for (int i = 0; i < rw.size(); i++) {
            int t = i + 1;
            boolean ok = t <= tier, special = t % 5 == 0;
            Draw.round(g, v.cx, y, v.cw, 18, 6, ok ? Draw.mix(v.CARD, 0xFF8B5CF6, 0.25f) : v.CARD);
            Draw.round(g, v.cx + 4, y + 3, 22, 12, 4, special ? 0xFFFBBF24 : ok ? 0xFF8B5CF6 : 0xFF3F3F46);
            Draw.centered(g, v.font, String.valueOf(t), v.cx + 15, y + 5, 0xFFFFFFFF, 0.75f, false);
            Draw.text(g, v.font, Draw.cut(v.font, rw.getString(i), Math.round((v.cw - 50) / 0.8f)), v.cx + 31, y + 5, special ? 0xFFFDE68A : v.TXT, 0.8f, false);
            if (ok) Draw.text(g, v.font, "✔", v.cx + v.cw - 12, y + 5, 0xFF22C55E, 0.8f, false);
            y += 20;
        }
        return y;
    }
}
