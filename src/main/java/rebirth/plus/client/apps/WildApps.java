package rebirth.plus.client.apps;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ItemStack;
import rebirth.plus.Wild;
import rebirth.plus.client.ClientHooks;
import rebirth.plus.client.ClientState;
import rebirth.plus.client.Draw;

import java.util.*;

/** Applis Explo et Nature (telephone, PC) et Boutiques Explo / Nature (tablette, PC). */
final class WildApps {
    private WildApps() {}

    static String pretty(String id) {
        String p = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
        p = p.replace('_', ' ').replace('/', ' ');
        return p.isEmpty() ? id : Character.toUpperCase(p.charAt(0)) + p.substring(1);
    }

    private static List<String> list(CompoundTag t, String k) {
        List<String> l = new ArrayList<>();
        for (Tag x : t.getList(k, Tag.TAG_STRING)) l.add(x.getAsString());
        return l;
    }

    private static int card(AppView v, GuiGraphics g, int x, int y, int w, String label, String value, int col) {
        Draw.round(g, x, y, w, 26, 7, v.CARD);
        Draw.round(g, x + 4, y + 5, 2, 16, 1, col);
        Draw.text(g, v.font, label, x + 10, y + 4, v.DIM, 0.65f, false);
        g.drawString(v.font, Draw.cut(v.font, value, w - 14), x + 10, y + 13, v.TXT, false);
        return y + 30;
    }

    /** v9 : carte « Arbre » (progression + bouton) en tete des applis Explo et Nature */
    static int treeCard(AppView v, GuiGraphics g, int y, int top, String tree) {
        boolean nat = tree.equals("nature");
        int total = rebirth.plus.skill.SkillTree.of(tree).size();
        int done = rebirth.plus.client.SkillTreeScreen.doneCount(tree);
        Draw.roundGradient(g, v.cx, y, v.cw, 36, 8, nat ? 0xFF15803D : 0xFF1D4ED8, nat ? 0xFF052E16 : 0xFF172554);
        Draw.text(g, v.font, nat ? "ARBRE NATURE" : "ARBRE EXPLO", v.cx + 8, y + 4, 0xCCFFFFFF, 0.65f, false);
        String prog = done + " / " + total + (v.cw - 74 > v.font.width("00 / 00 compétences") ? " compétences" : "");
        g.drawString(v.font, Draw.cut(v.font, prog, v.cw - 74), v.cx + 8, y + 14, 0xFFFFFFFF, true);
        Draw.round(g, v.cx + 8, y + 27, v.cw - 74, 3, 1, 0x55000000);
        Draw.round(g, v.cx + 8, y + 27, Math.max(2, (v.cw - 74) * done / Math.max(1, total)), 3, 1, nat ? 0xFF86EFAC : 0xFF93C5FD);
        if (y + 10 >= top) v.button(g, v.cx + v.cw - 58, y + 10, 52, 16, "Ouvrir", 0xCC000000, () -> {
            v.click();
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            mc.setScreen(new rebirth.plus.client.SkillTreeScreen(tree, mc.screen));
        });
        return y + 42;
    }

    /** v9 : contrats d'explorateur */
    static int contracts(AppView v, GuiGraphics g, int y, int top) {
        CompoundTag t = ClientState.ec;
        if (!t.getBoolean("on")) {
            Draw.round(g, v.cx, y, v.cw, 22, 7, v.CARD);
            Draw.text(g, v.font, Draw.cut(v.font, "Débloque « Vagabond » dans l'arbre : contrats d'explorateur !", Math.round((v.cw - 12) / 0.75f)), v.cx + 6, y + 7, v.DIM, 0.75f, false);
            return y + 26;
        }
        boolean rr = t.getBoolean("rr");
        g.drawString(v.font, "Contrats", v.cx + 2, y, v.TXT, false);
        String sub = t.getInt("done") + " réussis" + (rr ? " · 1 changement dispo" : "");
        Draw.text(g, v.font, sub, v.cx + v.cw - 2 - Math.round(v.font.width(sub) * 0.7f), y + 1, v.DIM, 0.7f, false);
        y += 12;
        var l = t.getList("list", Tag.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) {
            CompoundTag c = l.getCompound(i);
            final int slot = i;
            Draw.round(g, v.cx, y, v.cw, 30, 7, v.CARD);
            Draw.round(g, v.cx + 4, y + 5, 2, 20, 1, 0xFF34D399);
            int tw = v.cw - (rr ? 64 : 20);
            g.drawString(v.font, Draw.cut(v.font, c.getString("title"), tw), v.cx + 10, y + 4, v.TXT, false);
            int n = Math.max(1, c.getInt("n")), h = c.getInt("h");
            Draw.round(g, v.cx + 10, y + 16, tw - 4, 3, 1, v.CARD2);
            Draw.round(g, v.cx + 10, y + 16, Math.max(2, (tw - 4) * h / n), 3, 1, 0xFF34D399);
            Draw.text(g, v.font, c.getString("prog") + "  ·  +" + c.getInt("r") + " ✧", v.cx + 10, y + 21, v.DIM, 0.65f, false);
            if (rr && y + 8 >= top) v.button(g, v.cx + v.cw - 50, y + 7, 44, 16, "Changer", 0xFF1D4ED8, () -> {
                CompoundTag a = new CompoundTag(); a.putInt("slot", slot);
                ClientHooks.action("ec_reroll", a); v.click();
            });
            y += 34;
        }
        return y + 2;
    }

    // ================================================================== EXPLO
    static void explo(AppView v, GuiGraphics g) {
        CompoundTag e = ClientState.explo;
        int top = v.cy, bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        Draw.roundGradient(g, v.cx, y, v.cw, 34, 9, 0xFF2563EB, 0xFF1E3A8A);
        g.drawString(v.font, "✧ " + AppView.fmt(e.getLong("coins")) + " Explo coins", v.cx + 8, y + 6, 0xFFFFFFFF, true);
        Draw.text(g, v.font, "Gagnés au total : " + AppView.fmt(e.getLong("earned")), v.cx + 8, y + 20, 0xCCFFFFFF, 0.7f, false);
        y += 40;
        y = treeCard(v, g, y, top, "explo");
        y = contracts(v, g, y, top);
        int cols = v.wide ? 4 : 2, cw = (v.cw - 4 * (cols - 1)) / cols;
        String[][] stats = {
                {"BIOMES", list(e, "biomes").size() + " / " + Math.max(1, e.getInt("biomesTotal"))},
                {"STRUCTURES", list(e, "structs").size() + " / " + Math.max(1, e.getInt("structsTotal"))},
                {"DIMENSIONS", String.valueOf(list(e, "dims").size())},
                {"À PIED / CHEVAL", String.format(Locale.FRANCE, "%.1f km", e.getLong("dist") / 100_000.0)}};
        int[] colr = {0xFF4ADE80, 0xFFF59E0B, 0xFFA78BFA, 0xFF38BDF8};
        for (int i = 0; i < stats.length; i++) card(v, g, v.cx + (i % cols) * (cw + 4), y + (i / cols) * 30, cw, stats[i][0], stats[i][1], colr[i]);
        y += ((stats.length + cols - 1) / cols) * 30 + 4;
        // v7 : destination du jour
        CompoundTag ds = e.getCompound("dest");
        if (ds.contains("x")) {
            boolean done = ds.getBoolean("done");
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            double dx = ds.getInt("x") - (mc.player == null ? 0 : mc.player.getX()), dz = ds.getInt("z") - (mc.player == null ? 0 : mc.player.getZ());
            Draw.roundGradient(g, v.cx, y, v.cw, 40, 8, done ? 0xFF15803D : 0xFFD97706, done ? 0xFF14532D : 0xFF7C2D12);
            boolean nar = v.cw < 220;
            int tw2 = done ? v.cw - 16 : v.cw - 58;
            Draw.text(g, v.font, nar ? "DESTINATION · +40 ✧" : "DESTINATION DU JOUR  ·  +40 ✧", v.cx + 8, y + 4, 0xCCFFFFFF, 0.65f, false);
            String main = done ? "✔ Atteinte ! Nouvelle demain" : "⚑ " + Math.round(Math.hypot(dx, dz)) + " blocs" + (nar ? "" : " " + dir(dx, dz));
            g.drawString(v.font, Draw.cut(v.font, main, tw2), v.cx + 8, y + 14, 0xFFFFFFFF, true);
            String sub = nar && !done ? dir(dx, dz) : "X " + ds.getInt("x") + "  Z " + ds.getInt("z") + "  ·  " + e.getInt("destN") + " atteinte(s)";
            Draw.text(g, v.font, Draw.cut(v.font, sub, Math.round(tw2 / 0.65f)), v.cx + 8, y + 27, 0xCCFFFFFF, 0.65f, false);
            if (!done && y + 12 >= top) v.button(g, v.cx + v.cw - 46, y + 12, 40, 16, "GPS", 0xCC000000, () -> { ClientHooks.action("dest_gps", new CompoundTag()); v.click(); });
            y += 46;
        }
        // balises
        int found = e.getInt("foundCount");
        Draw.round(g, v.cx, y, v.cw, 44, 8, v.CARD);
        g.drawString(v.font, "Balises cachées : " + found + " / " + Wild.BEACONS, v.cx + 7, y + 5, v.TXT, false);
        Draw.round(g, v.cx + 7, y + 17, v.cw - 14, 4, 2, v.CARD2);
        Draw.round(g, v.cx + 7, y + 17, Math.max(2, (v.cw - 14) * found / Wild.BEACONS), 4, 2, 0xFF38BDF8);
        int near = ClientState.beacons.getList("near", Tag.TAG_COMPOUND).size();
        Draw.text(g, v.font, near > 0 ? "Le radar en voit " + near + " près d'ici (Carte) !" : "Aucune balise sur le radar ici.", v.cx + 7, y + 26, near > 0 ? 0xFF38BDF8 : v.DIM, 0.7f, false);
        if (y + 30 >= top) v.button(g, v.cx + v.cw - 96, y + 26, 90, 14, "Indice · " + Wild.HINT_PRICE + " ✧", 0xFF2563EB, () -> { ClientHooks.action("explo_hint", new CompoundTag()); v.click(); });
        y += 50;
        // listes
        String[][] tabs = {{"exp", "Expéditions"}, {"leg", "Légendes"}, {"biomes", "Biomes"}, {"structs", "Structures"}, {"dims", "Dimensions"}};
        if (v.tab.isEmpty() || !List.of("exp", "leg", "biomes", "structs", "dims").contains(v.tab)) v.tab = "exp";
        int tw = (v.cw - 4 * (tabs.length - 1)) / tabs.length;
        for (int i = 0; i < tabs.length; i++) { String id = tabs[i][0]; v.chip(g, v.cx + i * (tw + 4), y, tw, tabs[i][1], v.tab.equals(id), () -> { v.tab = id; v.click(); }); }
        y += 18;
        if (v.tab.equals("exp")) { y = expeditions(v, g, y, top, bottom); v.endScroll(g, y, top, bottom); return; }
        if (v.tab.equals("leg")) { y = legends(v, g, y); v.endScroll(g, y, top, bottom); return; }
        List<String> l = list(e, v.tab);
        // v7 : carnet complet des biomes et structures (trouves en clair, les autres en gris)
        if (v.tab.equals("biomes") || v.tab.equals("structs")) {
            List<String> all = list(e, v.tab.equals("biomes") ? "allB" : "allS");
            if (!all.isEmpty()) { y = carnet(v, g, y, top, bottom, all, new HashSet<>(l)); v.endScroll(g, y, top, bottom); return; }
        }
        if (l.isEmpty()) { Draw.text(g, v.font, "Rien pour l'instant : pars à l'aventure !", v.cx + 4, y + 2, v.FAINT, 0.8f, false); y += 14; }
        int lc = v.wide ? 3 : 2, lw = (v.cw - 3 * (lc - 1)) / lc;
        for (int i = 0; i < l.size(); i++) {
            int x = v.cx + (i % lc) * (lw + 3), yy = y + (i / lc) * 14;
            Draw.round(g, x, yy, lw, 12, 4, v.CARD);
            String id = l.get(i);
            String mod = id.startsWith("minecraft:") ? "" : "  [" + id.substring(0, Math.max(0, id.indexOf(':'))) + "]";
            Draw.text(g, v.font, Draw.cut(v.font, pretty(id) + mod, Math.round((lw - 6) / 0.75f)), x + 4, yy + 3, v.TXT, 0.75f, false);
        }
        y += ((l.size() + lc - 1) / lc) * 14 + 4;
        v.endScroll(g, y, top, bottom);
    }

    static String friend = "";

    static String dir(double dx, double dz) {
        String[] n = {"au sud", "au sud-ouest", "à l'ouest", "au nord-ouest", "au nord", "au nord-est", "à l'est", "au sud-est"};
        double a = Math.toDegrees(Math.atan2(-dx, dz));
        return n[(int) Math.round(((a % 360) + 360) % 360 / 45.0) % 8];
    }

    /** carnet : un bloc par mod (Minecraft, Terralith…) avec sa progression */
    private static int carnet(AppView v, GuiGraphics g, int y, int top, int bottom, List<String> all, Set<String> got) {
        Map<String, List<String>> by = new TreeMap<>((a, b) -> a.equals(b) ? 0 : a.equals("minecraft") ? -1 : b.equals("minecraft") ? 1 : a.compareTo(b));
        for (String id : all) by.computeIfAbsent(id.substring(0, Math.max(0, id.indexOf(':'))), k -> new ArrayList<>()).add(id);
        int lc = v.wide ? 3 : 2, lw = (v.cw - 3 * (lc - 1)) / lc;
        for (var en : by.entrySet()) {
            List<String> ids = en.getValue();
            ids.sort(Comparator.comparing((String i) -> !got.contains(i)).thenComparing(WildApps::pretty));
            int n = 0;
            for (String i : ids) if (got.contains(i)) n++;
            String mod = en.getKey().equals("minecraft") ? "Minecraft" : pretty(en.getKey());
            Draw.round(g, v.cx, y, v.cw, 16, 6, v.CARD2);
            g.drawString(v.font, Draw.cut(v.font, mod, v.cw - 70), v.cx + 6, y + 4, v.TXT, false);
            String c = n + " / " + ids.size();
            g.drawString(v.font, c, v.cx + v.cw - 6 - v.font.width(c), y + 4, n == ids.size() ? 0xFF22C55E : v.DIM, false);
            Draw.round(g, v.cx + 6, y + 13, Math.max(2, (v.cw - 12) * n / Math.max(1, ids.size())), 2, 1, 0xFF22C55E);
            y += 19;
            for (int i = 0; i < ids.size(); i++) {
                int x = v.cx + (i % lc) * (lw + 3), yy = y + (i / lc) * 14;
                if (yy + 12 < top || yy > bottom) continue;
                boolean ok = got.contains(ids.get(i));
                Draw.round(g, x, yy, lw, 12, 4, ok ? v.CARD : Draw.mix(v.CARD, v.BG, 0.5f));
                Draw.text(g, v.font, Draw.cut(v.font, (ok ? "✔ " : "") + pretty(ids.get(i)), Math.round((lw - 6) / 0.75f)), x + 4, yy + 3, ok ? v.TXT : v.FAINT, 0.75f, false);
            }
            y += ((ids.size() + lc - 1) / lc) * 14 + 6;
        }
        return y;
    }

    private static int expeditions(AppView v, GuiGraphics g, int y, int top, int bottom) {
        CompoundTag a = ClientState.adv;
        var exps = a.getList("exps", Tag.TAG_COMPOUND);
        Draw.wrap(g, v.font, "Les tours flottantes ne s'ouvrent qu'en expédition. Le chef crée l'expédition (3 h) et invite ses amis. Allez au point de montée sous la tour : le rayon vous emmène.", v.cx + 2, y, v.cw - 4, v.DIM, 4);
        y += 30;
        for (int i = 0; i < exps.size(); i++) {
            CompoundTag e = exps.getCompound(i);
            boolean mine = e.getBoolean("mine"), chef = e.getBoolean("chef");
            int h = mine && chef ? 58 : 44;
            Draw.round(g, v.cx, y, v.cw, h, 8, v.CARD);
            Draw.round(g, v.cx + 4, y + 5, 2, h - 10, 1, 0xFFA78BFA);
            g.drawString(v.font, Draw.cut(v.font, "Expédition de " + e.getString("chefName") + " • " + e.getLong("left") / 60000 + " min", v.cw - 16), v.cx + 10, y + 4, v.TXT, false);
            List<String> names = list(e, "names");
            Draw.text(g, v.font, Draw.cut(v.font, "Membres : " + String.join(", ", names), Math.round((v.cw - 20) / 0.7f)), v.cx + 10, y + 15, v.DIM, 0.7f, false);
            String id = e.getString("id");
            for (int k = 0; k < a.getList("towers", Tag.TAG_COMPOUND).size(); k++) {
                CompoundTag t = a.getList("towers", Tag.TAG_COMPOUND).getCompound(k);
                if (t.getString("id").equals(e.getString("tower"))) Draw.text(g, v.font, "Montée : X " + t.getInt("bx") + " / Z " + t.getInt("bz") + "  (tour Y " + t.getInt("y") + ")", v.cx + 10, y + 24, 0xFFA78BFA, 0.7f, false);
            }
            if (y + 30 >= top && y + 44 <= bottom) {
                if (!mine) v.button(g, v.cx + 10, y + 30, 80, 12, "Rejoindre", 0xFF7C3AED, () -> { ClientHooks.action("exp_join", "id", id); v.click(); });
                else v.soft(g, v.cx + v.cw - 70, y + 30, 64, 12, chef ? "Annuler" : "Quitter", () -> { ClientHooks.action("exp_leave", "id", id); v.click(); });
            }
            if (mine && chef && y + 44 >= top && y + 56 <= bottom) {
                List<String> friends = new ArrayList<>();
                for (CompoundTag p : ClientState.players.values()) if (!p.getString("n").equalsIgnoreCase(AppView.myName())) friends.add(p.getString("n"));
                if (!friends.isEmpty()) {
                    if (!friends.contains(friend)) friend = friends.get(0);
                    v.chip(g, v.cx + 10, y + 44, v.cw - 110, "Inviter : " + friend + " ⇄", false, () -> { friend = friends.get((friends.indexOf(friend) + 1) % friends.size()); v.click(); });
                    v.button(g, v.cx + v.cw - 94, y + 44, 88, 12, "Envoyer l'invitation", 0xFF7C3AED, () -> {
                        CompoundTag t = new CompoundTag(); t.putString("id", id); t.putString("to", friend);
                        ClientHooks.action("exp_invite", t); v.click();
                    });
                }
            }
            y += h + 4;
        }
        y = v.section(g, v.cx, y + 2, "Tours repérées");
        var towers = a.getList("towers", Tag.TAG_COMPOUND);
        if (towers.isEmpty()) { Draw.text(g, v.font, "Aucune : regarde le ciel en voyageant (Y 180-250) !", v.cx + 4, y + 2, v.FAINT, 0.75f, false); y += 14; }
        for (int i = 0; i < towers.size(); i++) {
            CompoundTag t = towers.getCompound(i);
            boolean done = t.getBoolean("done");
            Draw.round(g, v.cx, y, v.cw, 22, 7, v.CARD);
            g.drawString(v.font, Draw.cut(v.font, "Tour X " + t.getInt("x") + " / Z " + t.getInt("z") + (done ? "  ✔ conquise par " + t.getString("by") : ""), v.cw - 100), v.cx + 6, y + 7, done ? 0xFF4ADE80 : v.TXT, false);
            String id = t.getString("id");
            if (!done && y >= top && y + 22 <= bottom) v.button(g, v.cx + v.cw - 92, y + 4, 88, 14, "Créer l'expédition", 0xFF7C3AED, () -> { ClientHooks.action("exp_create", "tower", id); v.click(); });
            y += 25;
        }
        return y;
    }

    private static int legends(AppView v, GuiGraphics g, int y) {
        var l = ClientState.adv.getList("legends", Tag.TAG_COMPOUND);
        Draw.wrap(g, v.font, "4 lieux uniques sont cachés loin du spawn. Le premier qui en trouve un est annoncé à tout le serveur !", v.cx + 2, y, v.cw - 4, v.DIM, 3);
        y += 22;
        String[] icons = {"🌳", "💎", "🚀", "🗿"};
        for (int i = 0; i < l.size(); i++) {
            CompoundTag o = l.getCompound(i);
            boolean seen = o.getBoolean("seen");
            Draw.round(g, v.cx, y, v.cw, 30, 8, v.CARD);
            g.drawString(v.font, (seen ? icons[i % 4] + " " + o.getString("n") : "??? Lieu légendaire " + (i + 1)), v.cx + 8, y + 5, seen ? 0xFFFBBF24 : v.FAINT, false);
            String sub = !o.getString("first").isEmpty() ? "Découvert par " + o.getString("first") : "Personne ne l'a encore trouvé";
            if (seen) sub += "  •  X " + o.getInt("x") + " / Z " + o.getInt("z");
            Draw.text(g, v.font, sub, v.cx + 8, y + 17, v.DIM, 0.7f, false);
            y += 33;
        }
        return y;
    }

    private static void bar(AppView v, GuiGraphics g, int x, int y, int w, String label, int val, int col) {
        Draw.text(g, v.font, label, x, y, v.DIM, 0.6f, false);
        Draw.round(g, x + 38, y + 1, w - 38, 4, 2, v.CARD2);
        Draw.round(g, x + 38, y + 1, Math.max(2, (w - 38) * val / 100), 4, 2, col);
    }

    // ================================================================== NATURE
    private static List<EntityType<?>> creatures;

    private static List<EntityType<?>> creatures() {
        if (creatures == null) {
            creatures = new ArrayList<>();
            for (EntityType<?> t : BuiltInRegistries.ENTITY_TYPE) {
                MobCategory c = t.getCategory();
                if (c == MobCategory.MONSTER || c == MobCategory.MISC) continue;
                creatures.add(t);
            }
            creatures.sort(Comparator.comparing(t -> t.getDescription().getString()));
        }
        return creatures;
    }

    static void nature(AppView v, GuiGraphics g) {
        CompoundTag n = ClientState.nature;
        int top = v.cy, bottom = v.cy + v.ch;
        String[][] tabs = {{"best", "Bestiaire"}, {"pets", "Mes animaux"}, {"album", "Photos"}, {"herb", "Herbier"}, {"fish", "Pêche"}};
        if (!List.of("best", "pets", "album", "herb", "fish").contains(v.tab)) v.tab = "best";
        int tw = (v.cw - 4 * (tabs.length - 1)) / tabs.length;
        for (int i = 0; i < tabs.length; i++) { String id = tabs[i][0]; v.chip(g, v.cx + i * (tw + 4), v.cy, tw, tabs[i][1], v.tab.equals(id), () -> { v.tab = id; v.scroll = 0; v.click(); }); }
        int y0 = v.cy + 18;
        Draw.text(g, v.font, "❀ " + AppView.fmt(n.getLong("coins")) + " Nature coins", v.cx + 2, y0, 0xFF22C55E, 0.85f, false);
        if (n.getLong("contest") > System.currentTimeMillis()) {
            long s = (n.getLong("contest") - System.currentTimeMillis()) / 1000;
            Draw.text(g, v.font, "Concours de pêche : " + s / 60 + " min " + s % 60 + " s", v.cx + v.cw - 140, y0, 0xFF38BDF8, 0.75f, false);
        }
        top = y0 + 12;
        int y = v.beginScroll(g, top, bottom);
        y = treeCard(v, g, y, top, "nature");
        switch (v.tab) {
            case "pets" -> {
                var pets = n.getList("pets", Tag.TAG_COMPOUND);
                Draw.text(g, v.font, pets.size() + " animaux suivis  •  nourris, brosse, caresse (accroupi) tes animaux", v.cx + 2, y, v.DIM, 0.7f, false);
                y += 12;
                if (pets.isEmpty()) { Draw.wrap(g, v.font, "Donne à manger à un animal pour t'en occuper : il aura un nom, un niveau, de la faim et du bonheur. Un animal heureux donne plus et fait plus souvent des bébés rares.", v.cx + 2, y, v.cw - 4, v.FAINT, 4); y += 40; }
                int cols = v.wide ? 2 : 1, iw = (v.cw - 4 * (cols - 1)) / cols;
                for (int i = 0; i < pets.size(); i++) {
                    CompoundTag pt = pets.getCompound(i);
                    int x = v.cx + (i % cols) * (iw + 4), yy = y + (i / cols) * 34;
                    if (yy + 32 < top || yy > bottom) continue;
                    Draw.round(g, x, yy, iw, 31, 7, v.CARD);
                    String var = pt.getString("v");
                    g.drawString(v.font, Draw.cut(v.font, pt.getString("n") + "  •  niv. " + pt.getInt("l"), iw - 10), x + 6, yy + 3, var.isEmpty() ? v.TXT : 0xFFFBBF24, false);
                    bar(v, g, x + 6, yy + 14, iw - 12, "Faim", pt.getInt("h"), 0xFFF59E0B);
                    bar(v, g, x + 6, yy + 22, iw - 12, "Bonheur", pt.getInt("j"), 0xFFEC4899);
                }
                y += ((pets.size() + cols - 1) / cols) * 34;
            }
            case "album" -> {
                CompoundTag al = n.getCompound("album");
                List<String> keys = new ArrayList<>(al.getAllKeys());
                keys.sort((a, b) -> Integer.compare(al.getInt(b), al.getInt(a)));
                Draw.text(g, v.font, keys.size() + " espèces photographiées  •  appli Photo, vise bien l'animal !", v.cx + 2, y, v.DIM, 0.7f, false);
                y += 12;
                int cols = v.wide ? 3 : 2, iw = (v.cw - 3 * (cols - 1)) / cols;
                for (int i = 0; i < keys.size(); i++) {
                    String k = keys.get(i);
                    String type = k.contains("#") ? k.substring(0, k.indexOf('#')) : k, var = k.contains("#") ? k.substring(k.indexOf('#') + 1) : "";
                    int sc = al.getInt(k);
                    int x = v.cx + (i % cols) * (iw + 3), yy = y + (i / cols) * 24;
                    if (yy + 22 < top || yy > bottom) continue;
                    Draw.round(g, x, yy, iw, 21, 6, v.CARD);
                    var et = BuiltInRegistries.ENTITY_TYPE.get(new ResourceLocation(type));
                    g.drawString(v.font, Draw.cut(v.font, et.getDescription().getString() + (var.isEmpty() ? "" : " " + rebirth.plus.client.PetClient.variantName(var)), iw - 8), x + 5, yy + 2, var.isEmpty() ? v.TXT : 0xFFFBBF24, false);
                    Draw.round(g, x + 5, yy + 13, iw - 10, 4, 2, v.CARD2);
                    Draw.round(g, x + 5, yy + 13, Math.max(2, (iw - 10) * sc / 100), 4, 2, sc >= 80 ? 0xFF22C55E : sc >= 50 ? 0xFFF59E0B : 0xFF94A3B8);
                    Draw.text(g, v.font, sc + "/100", x + iw - 30, yy + 3, v.DIM, 0.6f, false);
                }
                y += ((keys.size() + cols - 1) / cols) * 24;
            }
            case "herb" -> {
                List<String> l = list(n, "herb");
                Draw.text(g, v.font, l.size() + " plantes  •  clic droit avec le Carnet de naturaliste", v.cx + 2, y, v.DIM, 0.75f, false);
                y += 12;
                int cols = v.wide ? 5 : 3, iw = (v.cw - 3 * (cols - 1)) / cols;
                for (int i = 0; i < l.size(); i++) {
                    int x = v.cx + (i % cols) * (iw + 3), yy = y + (i / cols) * 34;
                    Draw.round(g, x, yy, iw, 31, 6, v.CARD);
                    var item = BuiltInRegistries.ITEM.get(new ResourceLocation(l.get(i)));
                    g.renderItem(new ItemStack(item), x + iw / 2 - 8, yy + 2);
                    Draw.centered(g, v.font, Draw.cut(v.font, pretty(l.get(i)), Math.round((iw - 4) / 0.6f)), x + iw / 2, yy + 21, v.TXT, 0.6f, false);
                }
                y += ((l.size() + cols - 1) / cols) * 34;
            }
            case "fish" -> {
                CompoundTag best = n.getCompound("fish"), srv = n.getCompound("server");
                Draw.text(g, v.font, best.getAllKeys().size() + " / " + Wild.FISH.size() + " espèces (" + (100 * best.getAllKeys().size() / Math.max(1, Wild.FISH.size())) + " %)  •  " + n.getInt("caught") + " prises", v.cx + 2, y, v.DIM, 0.75f, false);
                y += 12;
                int cols = v.wide ? 2 : 1, iw = (v.cw - 4 * (cols - 1)) / cols, k = 0;
                for (Wild.Fish f : Wild.FISH.values()) {
                    int x = v.cx + (k % cols) * (iw + 4), yy = y + (k / cols) * 27;
                    k++;
                    boolean has = best.contains(f.id());
                    Draw.round(g, x, yy, iw, 24, 6, v.CARD);
                    Draw.round(g, x, yy + 4, 2, 16, 1, Wild.RARITY_COLOR[f.rarity()]);
                    if (has) g.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(rebirth.plus.RebirthPlus.rl("fish_" + f.id()))), x + 5, yy + 4);
                    else g.drawString(v.font, "?", x + 10, yy + 8, v.FAINT, false);
                    g.drawString(v.font, Draw.cut(v.font, has ? f.name() : "???", iw - 110), x + 25, yy + 3, has ? v.TXT : v.FAINT, false);
                    Draw.text(g, v.font, Wild.RARITY[f.rarity()] + (has ? "  •  record : " + rebirth.plus.server.Fishing.size(best.getInt(f.id())) : ""), x + 25, yy + 14, Wild.RARITY_COLOR[f.rarity()], 0.65f, false);
                    String r = srv.getString(f.id());
                    if (!r.isEmpty()) {
                        String rs = "♔ " + r.substring(0, r.indexOf('|')) + " " + rebirth.plus.server.Fishing.size(Integer.parseInt(r.substring(r.indexOf('|') + 1)));
                        Draw.text(g, v.font, Draw.cut(v.font, rs, Math.round(80 / 0.65f)), x + iw - 84, yy + 8, 0xFFFBBF24, 0.65f, false);
                    }
                }
                y += ((Wild.FISH.size() + cols - 1) / cols) * 27;
            }
            default -> {
                Set<String> seen = new HashSet<>(list(n, "seen")), bred = new HashSet<>(list(n, "bred")), tamed = new HashSet<>(list(n, "tamed"));
                List<EntityType<?>> all = creatures();
                // v7 : espece du jour
                String sotd = n.getString("sotd");
                if (!sotd.isEmpty()) {
                    var et = BuiltInRegistries.ENTITY_TYPE.getOptional(new ResourceLocation(sotd));
                    String nm = et.map(t -> t.getDescription().getString()).orElse(pretty(sotd));
                    Draw.roundGradient(g, v.cx, y, v.cw, 34, 8, 0xFF16A34A, 0xFF14532D);
                    Draw.text(g, v.font, "ESPÈCE DU JOUR  ·  ×3 Nature coins", v.cx + 8, y + 4, 0xCCFFFFFF, 0.65f, false);
                    g.drawString(v.font, "❀ " + nm, v.cx + 8, y + 14, 0xFFFFFFFF, true);
                    String fc = "Nourris aujourd'hui : " + n.getInt("fcount") + " / 15";
                    Draw.text(g, v.font, fc, v.cx + v.cw - 8 - Math.round(v.font.width(fc) * 0.6f), y + 25, 0xCCFFFFFF, 0.6f, false);
                    // v9 : la phrase d'aide seulement s'il reste la place (sinon elle chevauche le compteur sur telephone)
                    String help = "fais-la naître, apprivoise-la, nourris-la";
                    if (v.font.width(help) * 0.6f + v.font.width(fc) * 0.6f + 22 < v.cw)
                        Draw.text(g, v.font, help, v.cx + 8, y + 25, 0xAAFFFFFF, 0.6f, false);
                    y += 38;
                }
                Draw.text(g, v.font, seen.size() + " / " + all.size() + " espèces rencontrées  •  " + bred.size() + " nées  •  " + tamed.size() + " apprivoisées", v.cx + 2, y, v.DIM, 0.7f, false);
                y += 12;
                int cols = v.wide ? 3 : 2, iw = (v.cw - 3 * (cols - 1)) / cols, k = 0;
                for (EntityType<?> t : all) {
                    String id = BuiltInRegistries.ENTITY_TYPE.getKey(t).toString();
                    boolean s = seen.contains(id);
                    int x = v.cx + (k % cols) * (iw + 3), yy = y + (k / cols) * 22;
                    k++;
                    if (yy + 20 < top || yy > bottom) continue;
                    Draw.round(g, x, yy, iw, 20, 5, s ? v.CARD : Draw.mix(v.CARD, v.BG, 0.5f));
                    g.drawString(v.font, Draw.cut(v.font, s ? t.getDescription().getString() : "???", iw - 8), x + 5, yy + 2, s ? v.TXT : v.FAINT, false);
                    String st = (s ? "✔ vu" : "✖ vu") + "   " + (bred.contains(id) ? "✔ né" : "· né") + "   " + (tamed.contains(id) ? "✔ apprivoisé" : "");
                    Draw.text(g, v.font, st, x + 5, yy + 12, s ? 0xFF22C55E : v.FAINT, 0.6f, false);
                }
                y += ((all.size() + cols - 1) / cols) * 22;
            }
        }
        v.endScroll(g, y, top, bottom);
    }

    // ================================================================== BOUTIQUES EXPLO / NATURE
    static void shop(AppView v, GuiGraphics g, String shop) {
        CompoundTag s = ClientState.shops;
        boolean explo = shop.equals("explo"), nat = shop.equals("nature");
        String cur = Wild.currency(shop);
        int col = explo ? 0xFF2563EB : nat ? 0xFF16A34A : shop.equals("deco") ? 0xFFB45309 : 0xFF7C3AED;
        String sym = explo ? "✧" : nat ? "❀" : "◎";
        String title = explo ? "Boutique Explo" : nat ? "Boutique Nature" : shop.equals("deco") ? "Boutique Déco" : "Boutique";
        long coins = cur.equals("coins") ? ClientState.me.getLong("coins") : s.getLong(cur);
        Draw.roundGradient(g, v.cx, v.cy, v.cw, 26, 8, col, Draw.mix(col, 0xFF000000, 0.5f));
        g.drawString(v.font, title + "  •  " + sym + " " + AppView.fmt(coins), v.cx + 8, v.cy + 9, 0xFFFFFFFF, true);
        if (!s.getBoolean(shop + "_open") && s.contains(shop + "_open")) {
            Draw.centered(g, v.font, "Boutique fermée par l'admin pour l'instant", v.cx + v.cw / 2, v.cy + 50, 0xFFFF5A6E, 1f, false);
            return;
        }
        Set<String> owned = new HashSet<>(list(s, "owned"));
        int top = v.cy + 30, bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        int cols = Math.max(1, v.cw / 150), iw = (v.cw - 5 * (cols - 1)) / cols, ih = 50, k = 0;
        for (Wild.Offer o : Wild.OFFERS.values()) {
            if (!o.shop().equals(shop)) continue;
            if (o.kind().equals("item") && !BuiltInRegistries.ITEM.containsKey(new ResourceLocation(o.ref()))) continue;
            if (o.kind().equals("cosmetic") && !rebirth.plus.Catalog.COSMETICS_ON) continue;
            int x = v.cx + (k % cols) * (iw + 5), yy = y + (k / cols) * (ih + 5);
            k++;
            if (yy + ih < top || yy > bottom) continue;
            boolean has = owned.contains(o.id());
            Draw.round(g, x, yy, iw, ih, 7, v.hover(x, yy, iw, ih) ? v.CARD2 : v.CARD);
            Draw.round(g, x + 4, yy + 4, 22, 22, 5, v.BG);
            switch (o.kind()) {
                case "title" -> Draw.text(g, v.font, "♔", x + 10, yy + 9, 0xFFFBBF24, 1.4f, false);
                case "cosmetic" -> Draw.text(g, v.font, "✦", x + 10, yy + 9, 0xFFEC4899, 1.4f, false);
                case "treasure" -> g.renderItem(rebirth.plus.wild.TreasureMap.of(Integer.parseInt(o.ref())), x + 7, yy + 7);
                default -> g.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation(o.ref())), o.count()), x + 7, yy + 7);
            }
            g.drawString(v.font, Draw.cut(v.font, o.name(), iw - 34), x + 30, yy + 4, v.TXT, false);
            var lines = v.font.split(net.minecraft.network.chat.Component.literal(o.desc()), Math.round((iw - 34) / 0.62f));
            for (int i = 0; i < Math.min(2, lines.size()); i++) {
                g.pose().pushPose();
                g.pose().translate(x + 30, yy + 15 + i * 7, 0);
                g.pose().scale(0.62f, 0.62f, 1);
                g.drawString(v.font, lines.get(i), 0, 0, v.DIM, false);
                g.pose().popPose();
            }
            String pr = o.price() + " " + sym;
            Draw.text(g, v.font, pr, x + 6, yy + ih - 12, explo ? 0xFF60A5FA : nat ? 0xFF4ADE80 : 0xFFFACC15, 0.85f, false);
            boolean vis = yy >= top && yy + ih <= bottom;
            if (has) Draw.text(g, v.font, "✔ Possédé", x + iw - 50, yy + ih - 12, 0xFF22C55E, 0.8f, false);
            else if (vis) v.button(g, x + iw - 56, yy + ih - 16, 52, 13, coins >= o.price() ? "Acheter" : "Trop cher", coins >= o.price() ? col : 0xFF5A5A66,
                    () -> { if (coins >= o.price()) ClientHooks.action("shop_buy", "id", o.id()); v.click(); });
        }
        y += ((k + cols - 1) / cols) * (ih + 5);
        v.endScroll(g, y, top, bottom);
    }
}
