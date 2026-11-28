package rebirth.plus.client.apps;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import rebirth.plus.Catalog;
import rebirth.plus.client.*;

import java.util.*;

/** Applis Photo (galerie, photo, selfie, tableaux) et Rezo (le reseau social du serveur). */
final class SocialApps {
    private SocialApps() {}

    static final String[] SIZES = {"1x1", "2x1", "2x2", "3x2", "4x2", "4x3"};

    // ================================================================== PHOTO
    static void photo(AppView v, GuiGraphics g) {
        if (v.photoView != null) { viewer(v, g); return; }
        Screen back = Minecraft.getInstance().screen;
        v.button(g, v.cx, v.cy, v.cw, 20, "◉  Ouvrir l'appareil photo", 0xFFF97316, () -> { v.click(); rebirth.plus.client.Camera.open(() -> Minecraft.getInstance().setScreen(back)); });
        List<String> ids = Photos.galleryIds();
        int max = Photos.gallery.contains("max") ? Photos.gallery.getInt("max") : 50;
        Draw.text(g, v.font, ids.size() + " / " + max + " photos  •  gardées sur le serveur", v.cx + 2, v.cy + 25, v.DIM, 0.75f, false);
        int top = v.cy + 36, bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        if (ids.isEmpty()) Draw.wrap(g, v.font, "Aucune photo. Ouvre l'appareil photo : clic gauche pour la photo, clic droit pour passer en vidéo (5 s).", v.cx + 2, y + 4, v.cw - 4, v.DIM, 4);
        int cols = v.wide ? Math.max(4, v.cw / 90) : 2, tw = (v.cw - 4 * (cols - 1)) / cols, th = tw * 9 / 16;
        for (int i = 0; i < ids.size(); i++) {
            int x = v.cx + (i % cols) * (tw + 4), yy = y + (i / cols) * (th + 4);
            if (yy + th < top || yy > bottom) continue;
            String id = ids.get(i);
            boolean hv = v.hover(x, yy, tw, th) && v.mouseY >= top && v.mouseY < bottom;
            Draw.round(g, x - 1, yy - 1, tw + 2, th + 2, 4, hv ? v.ACC : v.LINE);
            image(g, id, x, yy, tw, th, v.CARD);
            if (Photos.isVideo(id)) { Draw.round(g, x + 3, yy + 3, 14, 10, 3, 0xAA000000); Draw.text(g, v.font, "▶", x + 7, yy + 4, 0xFFFFFFFF, 0.7f, false); }
            if (yy >= top && yy + th <= bottom) v.hit(x, yy, tw, th, () -> { v.photoView = id; v.click(); });
        }
        y += ((ids.size() + cols - 1) / cols) * (th + 4);
        v.endScroll(g, y, top, bottom);
    }

    private static void viewer(AppView v, GuiGraphics g) {
        String id = v.photoView;
        int iw = v.wide ? Math.min(v.cw * 2 / 3, (v.ch - 4) * 16 / 9) : v.cw, ih = iw * 9 / 16;
        image(g, id, v.cx, v.cy, iw, ih, v.CARD, 2);
        int x = v.wide ? v.cx + iw + 8 : v.cx, w = v.wide ? v.cw - iw - 8 : v.cw, y = v.wide ? v.cy : v.cy + ih + 6;
        v.soft(g, x, y, w, 15, "‹ Galerie", () -> { v.photoView = null; v.click(); });
        y += 19;
        v.button(g, x, y, w, 15, "✎ Publier", 0xFF1DA1F2, () -> {
            v.open("social"); v.composing = true; v.composePhoto = id;
        });
        y += 19;
        v.button(g, x, y, w, 15, "▣ En fond d'écran", 0xFF5E5CE6, () -> {
            Photos.Tex t = Photos.get(id);
            if (t != null) {
                String err = Wallpapers.uploadImage(t.img(), "Photo");
                Toasts.push("toast", err == null ? "Fond envoyé" : "Fond non envoyé", err == null ? "Choisis-le dans Personnaliser" : err, 0x5E5CE6, "▣");
            }
            v.click();
        });
        y += 19;
        if (v.device.equals("pc")) {
            v.button(g, x, y, w, 15, "✐ Ouvrir dans Paint", 0xFFE11D48, () -> { v.open("paint"); PaintApp.openPhoto(v, id); });
            y += 19;
        }
        // tableau
        Draw.text(g, v.font, "IMPRIMER EN TABLEAU", x + 2, y + 1, v.DIM, 0.7f, false);
        y += 10;
        int cw2 = (w - 10) / 3;
        for (int i = 0; i < SIZES.length; i++) {
            String sz = SIZES[i];
            v.chip(g, x + (i % 3) * (cw2 + 5), y + (i / 3) * 17, cw2, sz.replace('x', '×'), sz.equals(v.printSize), () -> { v.printSize = sz; v.click(); });
        }
        y += 36;
        v.button(g, x, y, w, 15, "▣ Imprimer " + v.printSize.replace('x', '×'), 0xFFF97316, () -> {
            CompoundTag t = new CompoundTag(); t.putString("id", id); t.putString("size", v.printSize);
            ClientHooks.action("print", t); v.click();
        });
        y += 19;
        v.button(g, x, y, w, 15, "🗑 Supprimer", 0xFF991B1B, () -> { ClientHooks.action("photo_del", "id", id); v.photoView = null; v.click(); });
    }

    /** image d'une photo, decoupee pour remplir le rectangle */
    static void image(GuiGraphics g, String id, int x, int y, int w, int h, int bg) { image(g, id, x, y, w, h, bg, 0); }

    /** hd : 0 = miniature, 1 = photo HD (videos en petit), 2 = tout en HD (visionneuse) */
    static void image(GuiGraphics g, String id, int x, int y, int w, int h, int bg, int hd) {
        Photos.Tex t = hd == 2 ? Photos.best(id) : hd == 1 && !Photos.isVideo(id) ? Photos.bestStill(id) : Photos.get(id);
        if (t == null) {
            Draw.round(g, x, y, w, h, 3, bg);
            g.drawCenteredString(Minecraft.getInstance().font, "…", x + w / 2, y + h / 2 - 4, 0xFF8E8E98);
            return;
        }
        float k = Math.max(w / (float) t.w(), h / (float) t.h());
        float uw = w / k, vh = h / k;
        g.blit(t.id(), x, y, w, h, (t.w() - uw) / 2f, (t.h() - vh) / 2f, Math.round(uw), Math.round(vh), t.w(), t.h());
    }

    // ================================================================== REZO
    private static CompoundTag soc() { return ClientState.social; }

    private static CompoundTag profile(String uuid) { return soc().getCompound("profiles").getCompound(uuid); }

    private static List<CompoundTag> posts() {
        List<CompoundTag> l = new ArrayList<>();
        ListTag pl = soc().getList("posts", Tag.TAG_COMPOUND);
        for (int i = 0; i < pl.size(); i++) if (!pl.getCompound(i).getBoolean("st")) l.add(pl.getCompound(i));
        return l;
    }

    // ------------------------------------------------------------------ v7 : stories (24 h)
    static String storyAuthor = null;
    static int storyIdx = 0;
    static long storyStart = 0;
    static boolean storyCompose = false;
    private static final Set<String> VIEWED = new HashSet<>();
    private static final long STORY_MS = 6000;

    /** stories par auteur (la plus ancienne d'abord), auteurs tries : non vues d'abord */
    private static LinkedHashMap<String, List<CompoundTag>> stories(String me) {
        Map<String, List<CompoundTag>> by = new HashMap<>();
        ListTag pl = soc().getList("posts", Tag.TAG_COMPOUND);
        for (int i = 0; i < pl.size(); i++) {
            CompoundTag p = pl.getCompound(i);
            if (p.getBoolean("st")) by.computeIfAbsent(p.getString("a"), k -> new ArrayList<>()).add(p);
        }
        for (List<CompoundTag> l : by.values()) l.sort(Comparator.comparingLong(x -> x.getLong("t")));
        List<String> keys = new ArrayList<>(by.keySet());
        keys.sort(Comparator.comparing((String k) -> !k.equals(me)).thenComparing(k -> allSeen(by.get(k), me)).thenComparing(k -> -by.get(k).get(by.get(k).size() - 1).getLong("t")));
        LinkedHashMap<String, List<CompoundTag>> out = new LinkedHashMap<>();
        for (String k : keys) out.put(k, by.get(k));
        return out;
    }

    private static boolean seen(CompoundTag p, String me) {
        if (p.getString("a").equals(me) || VIEWED.contains(p.getString("id"))) return true;
        for (Tag t : p.getList("vw", Tag.TAG_STRING)) if (t.getAsString().equals(me)) return true;
        return false;
    }

    private static boolean allSeen(List<CompoundTag> l, String me) {
        for (CompoundTag p : l) if (!seen(p, me)) return false;
        return true;
    }

    private static int storyRow(AppView v, GuiGraphics g, String me, int y, int top, int bottom) {
        var st = stories(me);
        int h = 46;
        if (y + h > top && y < bottom) {
            int x = v.cx + 2;
            boolean mineHas = st.containsKey(me);
            // ta story
            int r = 15;
            if (mineHas) ringed(v, g, x, y + 2, r, false, me, AppView.myName());
            else {
                Draw.round(g, x + 2, y + 4, r * 2 - 4, r * 2 - 4, r - 2, v.CARD2);
                g.drawCenteredString(v.font, "+", x + r, y + r - 2, v.ACC);
            }
            Draw.centered(g, v.font, "Ta story", x + r, y + 36, v.DIM, 0.6f, false);
            if (y + 2 >= top) v.hit(x, y + 2, r * 2, r * 2, () -> {
                if (mineHas) { storyAuthor = me; storyIdx = 0; storyStart = System.currentTimeMillis(); }
                else { v.composing = true; storyCompose = true; v.composePhoto = ""; }
                v.click();
            });
            x += r * 2 + 10;
            for (var e : st.entrySet()) {
                if (e.getKey().equals(me)) continue;
                if (x + r * 2 > v.cx + v.cw) break;
                String au = e.getKey(), an = e.getValue().get(0).getString("an");
                boolean all = allSeen(e.getValue(), me);
                ringed(v, g, x, y + 2, r, all, au, an);
                Draw.centered(g, v.font, Draw.cut(v.font, an, 46), x + r, y + 36, all ? v.DIM : v.TXT, 0.6f, false);
                if (y + 2 >= top) v.hit(x, y + 2, r * 2, r * 2, () -> {
                    storyAuthor = au; storyStart = System.currentTimeMillis();
                    List<CompoundTag> l = stories(me).get(au);
                    storyIdx = 0;
                    if (l != null) for (int i = 0; i < l.size(); i++) if (!seen(l.get(i), me)) { storyIdx = i; break; }
                    v.click();
                });
                x += r * 2 + 10;
            }
        }
        return y + h;
    }

    private static void ringed(AppView v, GuiGraphics g, int x, int y, int r, boolean seen, String uuid, String name) {
        if (seen) Draw.round(g, x, y, r * 2, r * 2, r, 0xFF5A5A66);
        else Draw.roundGradient(g, x, y, r * 2, r * 2, r, 0xFFFFB800, 0xFFE1306C);
        Draw.round(g, x + 2, y + 2, r * 2 - 4, r * 2 - 4, r - 2, v.BG);
        Draw.round(g, x + 3, y + 3, r * 2 - 6, r * 2 - 6, r - 3, Draw.mix(AppView.nameColor(name), 0xFF000000, 0.2f));
        g.drawCenteredString(v.font, name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT), x + r, y + r - 4, 0xFFFFFFFF);
    }

    /** lecteur de story plein ecran : clic a droite = suivante, a gauche = precedente */
    private static void storyViewer(AppView v, GuiGraphics g, String me) {
        var all = stories(me);
        List<CompoundTag> l = all.get(storyAuthor);
        if (l == null || l.isEmpty()) { storyAuthor = null; return; }
        if (storyIdx >= l.size()) { next(all, me); return; }
        CompoundTag p = l.get(Math.max(0, storyIdx));
        long el = System.currentTimeMillis() - storyStart;
        if (el > STORY_MS) { storyIdx++; storyStart = System.currentTimeMillis(); if (storyIdx >= l.size()) next(all, me); return; }
        String id = p.getString("id");
        if (!p.getString("a").equals(me) && VIEWED.add(id)) ClientHooks.action("soc_view", "id", id);
        int x = v.cx, y = v.cy, w = v.cw, h = v.ch;
        int c = AppView.nameColor(p.getString("an"));
        Draw.roundGradient(g, x, y, w, h, 10, Draw.mix(c, 0xFF000000, 0.35f), 0xFF0B0B12);
        boolean ph = !p.getString("ph").isEmpty();
        if (ph) {
            int iw = w - 8, ih = Math.min(h - 60, iw * 9 / 16);
            iw = ih * 16 / 9;
            image(g, p.getString("ph"), x + (w - iw) / 2, y + (h - ih) / 2 - 4, iw, ih, 0xFF000000, 1);
        }
        // barres de progression
        int n = l.size(), gap = 3, bw = (w - 12 - gap * (n - 1)) / n;
        for (int i = 0; i < n; i++) {
            int bx = x + 6 + i * (bw + gap);
            Draw.round(g, bx, y + 5, bw, 3, 1, 0x55FFFFFF);
            float f = i < storyIdx ? 1 : i == storyIdx ? Math.min(1f, el / (float) STORY_MS) : 0;
            if (f > 0) Draw.round(g, bx, y + 5, Math.max(2, (int) (bw * f)), 3, 1, 0xFFFFFFFF);
        }
        Draw.round(g, x + 6, y + 12, 16, 16, 8, Draw.mix(c, 0xFF000000, 0.2f));
        g.drawCenteredString(v.font, p.getString("an").substring(0, 1).toUpperCase(Locale.ROOT), x + 14, y + 16, 0xFFFFFFFF);
        g.drawString(v.font, p.getString("an"), x + 26, y + 13, 0xFFFFFFFF, true);
        Draw.text(g, v.font, ago(p.getLong("t")), x + 26, y + 22, 0xCCFFFFFF, 0.65f, false);
        String text = p.getString("x");
        if (!text.isEmpty()) {
            if (ph) {
                int tw = Math.min(w - 20, v.font.width(text) + 12);
                Draw.round(g, x + (w - tw) / 2, y + h - 40, tw, 16, 8, 0xAA000000);
                Draw.centered(g, v.font, Draw.cut(v.font, text, tw - 10), x + w / 2, y + h - 36, 0xFFFFFFFF, 1f, false);
            } else {
                float sc = w >= 220 ? 1.6f : 1.15f;
                List<FormattedCharSequence> ls = v.font.split(Component.literal(text), (int) ((w - 20) / sc));
                int lh = Math.round(10 * sc);
                int ty = y + h / 2 - ls.size() * lh / 2;
                for (FormattedCharSequence s2 : ls) {
                    int lw = (int) (v.font.width(s2) * sc);
                    g.pose().pushPose(); g.pose().translate(x + (w - lw) / 2f, ty, 0); g.pose().scale(sc, sc, 1);
                    g.drawString(v.font, s2, 0, 0, 0xFFFFFFFF, true);
                    g.pose().popPose();
                    ty += lh;
                }
            }
        }
        if (p.getString("a").equals(me)) {
            int nv = p.getList("vw", Tag.TAG_STRING).size();
            Draw.text(g, v.font, (w < 200 ? "Vue : " : "Vue par ") + nv + (w < 200 ? "" : " joueur" + (nv > 1 ? "s" : "")), x + 8, y + h - 14, 0xDDFFFFFF, 0.75f, false);
            v.soft(g, x + w - 22, y + h - 18, 16, 13, "🗑", () -> { ClientHooks.action("soc_del", "id", id); storyStart = System.currentTimeMillis(); v.click(); });
        } else {
            boolean liked = false;
            for (Tag t : p.getList("likes", Tag.TAG_STRING)) if (t.getAsString().equals(me)) liked = true;
            boolean lk = liked;
            v.soft(g, x + w - 34, y + h - 18, 28, 13, lk ? "♥" : "♡", () -> { ClientHooks.action("soc_like", "id", id); v.click(); });
        }
        v.hit(x, y + 30, w / 3, h - 52, () -> { storyIdx = Math.max(0, storyIdx - 1); storyStart = System.currentTimeMillis(); v.click(); });
        v.hit(x + w / 3, y + 30, w - w / 3, h - 52, () -> { storyIdx++; storyStart = System.currentTimeMillis(); });
        v.button(g, x + w - 18, y + 13, 14, 13, "✕", 0x66000000, () -> { storyAuthor = null; v.click(); });
    }

    private static void next(LinkedHashMap<String, List<CompoundTag>> all, String me) {
        List<String> ks = new ArrayList<>(all.keySet());
        int i = ks.indexOf(storyAuthor);
        storyAuthor = null;
        for (int k = i + 1; k < ks.size(); k++) if (!ks.get(k).equals(me) && !allSeen(all.get(ks.get(k)), me)) { storyAuthor = ks.get(k); break; }
        storyIdx = 0; storyStart = System.currentTimeMillis();
    }

    private static Set<String> following() {
        Set<String> s = new HashSet<>();
        for (Tag t : soc().getList("following", Tag.TAG_STRING)) s.add(t.getAsString());
        return s;
    }

    static void social(AppView v, GuiGraphics g) {
        String me = soc().getString("me");
        boolean side = v.cw >= 420;
        int fw = side ? Math.min(380, v.cw - 150) : v.cw, fx = v.cx;
        int saveCx = v.cx, saveCw = v.cw;
        if (side) {
            sidebar(v, g, v.cx + fw + 8, v.cw - fw - 8, me);
            v.cw = fw;
        }
        try {
            if (storyAuthor != null && !v.composing) storyViewer(v, g, me);
            else if (v.composing) compose(v, g);
            else if (v.socPost != null) detail(v, g, me);
            else if (v.socProfile != null) profileView(v, g, me);
            else feed(v, g, me);
        } finally {
            v.cx = saveCx; v.cw = saveCw;
        }
    }

    private static void sidebar(AppView v, GuiGraphics g, int x, int w, String me) {
        Draw.round(g, x, v.cy, w, v.ch, 8, v.CARD);
        Draw.text(g, v.font, "JOUEURS", x + 7, v.cy + 6, v.DIM, 0.75f, false);
        CompoundTag pr = soc().getCompound("profiles");
        Set<String> fol = following();
        int y = v.cy + 18;
        for (String u : pr.getAllKeys()) {
            if (y + 20 > v.cy + v.ch) break;
            CompoundTag p = pr.getCompound(u);
            String n = p.getString("n");
            Draw.round(g, x + 6, y + 2, 14, 14, 7, Draw.mix(AppView.nameColor(n), 0xFF000000, 0.2f));
            g.drawCenteredString(v.font, n.isEmpty() ? "?" : n.substring(0, 1).toUpperCase(Locale.ROOT), x + 13, y + 5, 0xFFFFFFFF);
            boolean hv = v.hover(x + 22, y, w - 70, 18);
            g.drawString(v.font, Draw.cut(v.font, n, w - 80), x + 24, y + 2, hv ? v.ACC : v.TXT, false);
            Draw.text(g, v.font, p.getInt("fr") + " abonné" + (p.getInt("fr") > 1 ? "s" : ""), x + 24, y + 11, v.DIM, 0.6f, false);
            v.hit(x + 22, y, w - 70, 18, () -> { v.socProfile = u; v.socPost = null; v.composing = false; v.scroll = 0; v.click(); });
            if (!u.equals(me)) {
                boolean f = fol.contains(u);
                v.button(g, x + w - 48, y + 2, 42, 13, f ? "Suivi ✔" : "Suivre", f ? 0xFF5A5A66 : 0xFF1DA1F2, () -> { ClientHooks.action("soc_follow", "uuid", u); v.click(); });
            }
            y += 21;
        }
    }

    private static void tabs(AppView v, GuiGraphics g, String me) {
        String[][] t = {{"feed", "Fil"}, {"follow", "Abonnements"}, {"me", "Mon profil"}};
        int bw = (v.cw - 4 - 52) / 3;
        for (int i = 0; i < 3; i++) {
            String id = t[i][0];
            v.chip(g, v.cx + i * (bw + 2), v.cy, bw, t[i][1], v.socTab.equals(id), () -> {
                if (id.equals("me")) { v.socProfile = me; v.scroll = 0; }
                else { v.socTab = id; v.scroll = 0; }
                v.click();
            });
        }
        v.button(g, v.cx + v.cw - 50, v.cy, 50, 14, "✎ Publier", 0xFF1DA1F2, () -> { v.composing = true; v.composePhoto = ""; v.click(); });
    }

    private static void feed(AppView v, GuiGraphics g, String me) {
        tabs(v, g, me);
        Set<String> fol = following();
        List<CompoundTag> list = new ArrayList<>();
        for (CompoundTag p : posts()) if (!v.socTab.equals("follow") || fol.contains(p.getString("a")) || p.getString("a").equals(me)) list.add(p);
        int top = v.cy + 18, bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        y = storyRow(v, g, me, y, top, bottom);
        if (list.isEmpty()) Draw.wrap(g, v.font, v.socTab.equals("follow") ? "Abonne-toi à des joueurs pour voir leurs publications ici." : "Rien pour l'instant. Sois le premier à publier !", v.cx + 2, y + 6, v.cw - 4, v.DIM, 4);
        for (CompoundTag p : list) y = postCard(v, g, p, me, y, top, bottom, false) + 6;
        v.endScroll(g, y, top, bottom);
    }

    private static int postCard(AppView v, GuiGraphics g, CompoundTag p, String me, int y, int top, int bottom, boolean detail) {
        int x = v.cx, w = v.cw;
        List<FormattedCharSequence> lines = v.font.split(Component.literal(p.getString("x")), w - 14);
        boolean ph = !p.getString("ph").isEmpty();
        int iw = w - 12, ih = ph ? iw * 9 / 16 : 0;
        int h = 22 + lines.size() * 10 + (ph ? ih + 6 : 0) + 20;
        if (y + h > top && y < bottom) {
            Draw.round(g, x, y, w, h, 8, v.CARD);
            String a = p.getString("an");
            Draw.round(g, x + 6, y + 5, 14, 14, 7, Draw.mix(AppView.nameColor(a), 0xFF000000, 0.2f));
            g.drawCenteredString(v.font, a.isEmpty() ? "?" : a.substring(0, 1).toUpperCase(Locale.ROOT), x + 13, y + 8, 0xFFFFFFFF);
            boolean hvn = v.hover(x + 22, y + 4, v.font.width(a) + 4, 10);
            g.drawString(v.font, a, x + 24, y + 5, hvn ? v.ACC : v.TXT, false);
            CompoundTag prof = profile(p.getString("a"));
            Catalog.Title ti = Catalog.TITLES.get(prof.getString("ti"));
            String sub = (ti == null ? "" : ti.name() + "  •  ") + ago(p.getLong("t"));
            Draw.text(g, v.font, sub, x + 24, y + 14, v.DIM, 0.65f, false);
            String author = p.getString("a");
            if (y >= top && y + 20 <= bottom) v.hit(x + 22, y + 4, v.font.width(a) + 4, 10, () -> { v.socProfile = author; v.socPost = null; v.scroll = 0; v.click(); });
            int yy = y + 22;
            for (FormattedCharSequence l : lines) { g.drawString(v.font, l, x + 7, yy, v.TXT, false); yy += 10; }
            if (ph) { image(g, p.getString("ph"), x + 6, yy + 2, iw, ih, v.CARD2, 1); yy += ih + 6; }
            // actions
            ListTag likes = p.getList("likes", Tag.TAG_STRING);
            boolean liked = false;
            for (Tag t : likes) if (t.getAsString().equals(me)) liked = true;
            int by = y + h - 17;
            boolean vis = by >= top && by + 14 <= bottom;
            String id = p.getString("id");
            if (vis) {
                v.soft(g, x + 6, by, 44, 13, (liked ? "♥ " : "♡ ") + likes.size(), () -> { ClientHooks.action("soc_like", "id", id); v.click(); });
                v.soft(g, x + 54, by, 44, 13, "💬 " + p.getList("com", Tag.TAG_COMPOUND).size(), () -> { v.socPost = id; v.scroll = 0; v.click(); });
                boolean mine = author.equals(me) || ClientState.me.getBoolean("op");
                if (mine) v.soft(g, x + w - 24, by, 18, 13, "🗑", () -> { ClientHooks.action("soc_del", "id", id); if (v.socPost != null) v.socPost = null; v.click(); });
                else v.soft(g, x + w - 24, by, 18, 13, "⚑", () -> { ClientHooks.action("soc_report", "id", id); v.click(); });
                if (ClientState.me.getBoolean("op") && p.getInt("rep") > 0)
                    Draw.text(g, v.font, "⚑ " + p.getInt("rep") + " signalement(s)", x + 104, by + 3, 0xFFFF9F0A, 0.7f, false);
            }
        }
        return y + h;
    }

    private static void detail(AppView v, GuiGraphics g, String me) {
        CompoundTag p = null;
        for (CompoundTag x : posts()) if (x.getString("id").equals(v.socPost)) p = x;
        v.soft(g, v.cx, v.cy, 60, 14, "‹ Retour", () -> { v.socPost = null; v.scroll = 0; v.click(); });
        if (p == null) { Draw.text(g, v.font, "Publication supprimée.", v.cx + 2, v.cy + 22, v.DIM, 0.9f, false); return; }
        int top = v.cy + 18, bottom = v.cy + v.ch - 22;
        int y = v.beginScroll(g, top, bottom);
        y = postCard(v, g, p, me, y, top, bottom, true) + 6;
        Draw.text(g, v.font, "COMMENTAIRES", v.cx + 2, y, v.DIM, 0.75f, false);
        y += 11;
        ListTag com = p.getList("com", Tag.TAG_COMPOUND);
        if (com.isEmpty()) { Draw.text(g, v.font, "Aucun commentaire.", v.cx + 4, y, v.FAINT, 0.8f, false); y += 12; }
        for (int i = 0; i < com.size(); i++) {
            CompoundTag c = com.getCompound(i);
            List<FormattedCharSequence> lines = v.font.split(Component.literal(c.getString("x")), v.cw - 16);
            int h = 13 + lines.size() * 10;
            Draw.round(g, v.cx, y, v.cw, h, 6, v.CARD);
            Draw.text(g, v.font, c.getString("n"), v.cx + 6, y + 3, Draw.opaque(AppView.nameColor(c.getString("n"))), 0.75f, false);
            int yy = y + 12;
            for (FormattedCharSequence l : lines) { g.drawString(v.font, l, v.cx + 6, yy, v.TXT, false); yy += 10; }
            y += h + 3;
        }
        v.endScroll(g, y, top, bottom);
        int fy = v.cy + v.ch - 18;
        Draw.round(g, v.cx, fy, v.cw, 18, 9, v.CARD2);
        String pid = p.getString("id");
        Runnable send = () -> {
            String t = v.boxValue().trim();
            if (t.isEmpty()) return;
            CompoundTag a = new CompoundTag(); a.putString("id", pid); a.putString("text", t);
            ClientHooks.action("soc_comment", a); v.clearBox(); v.click();
        };
        v.box("comment", v.cx + 8, fy + 5, v.cw - 34, 120, "Ton commentaire…", send);
        v.button(g, v.cx + v.cw - 22, fy + 2, 20, 14, "↑", 0xFF1DA1F2, send);
    }

    private static void profileView(AppView v, GuiGraphics g, String me) {
        String u = v.socProfile;
        CompoundTag pr = profile(u);
        v.soft(g, v.cx, v.cy, 60, 14, "‹ Fil", () -> { v.socProfile = null; v.scroll = 0; v.click(); });
        int top = v.cy + 18, bottom = v.cy + v.ch;
        int y = v.beginScroll(g, top, bottom);
        String n = pr.getString("n");
        Draw.roundGradient(g, v.cx, y, v.cw, 50, 10, Draw.mix(AppView.nameColor(n), 0xFF000000, 0.2f), Draw.mix(AppView.nameColor(n), 0xFF000000, 0.7f));
        Draw.round(g, v.cx + 8, y + 8, 26, 26, 13, 0x55000000);
        g.drawCenteredString(v.font, n.isEmpty() ? "?" : n.substring(0, 1).toUpperCase(Locale.ROOT), v.cx + 21, y + 17, 0xFFFFFFFF);
        g.drawString(v.font, n, v.cx + 40, y + 9, 0xFFFFFFFF, true);
        Catalog.Title ti = Catalog.TITLES.get(pr.getString("ti"));
        Draw.text(g, v.font, "Niv. " + pr.getInt("lv") + (ti == null ? "" : "  •  " + ti.name()), v.cx + 40, y + 20, 0xDDFFFFFF, 0.75f, false);
        Draw.text(g, v.font, pr.getInt("fr") + " abonnés   •   " + pr.getInt("fg") + " abonnements", v.cx + 8, y + 39, 0xEEFFFFFF, 0.75f, false);
        if (!u.equals(me) && y + 8 >= top) {
            boolean f = following().contains(u);
            v.button(g, v.cx + v.cw - 58, y + 8, 50, 14, f ? "Suivi ✔" : "Suivre", f ? 0x66000000 : 0xFF1DA1F2, () -> { ClientHooks.action("soc_follow", "uuid", u); v.click(); });
        }
        y += 56;
        int count = 0;
        for (CompoundTag p : posts()) if (p.getString("a").equals(u)) { y = postCard(v, g, p, me, y, top, bottom, false) + 6; count++; }
        if (count == 0) { Draw.text(g, v.font, "Aucune publication.", v.cx + 4, y, v.FAINT, 0.85f, false); y += 14; }
        v.endScroll(g, y, top, bottom);
    }

    private static void compose(AppView v, GuiGraphics g) {
        v.soft(g, v.cx, v.cy, 60, 14, "‹ Annuler", () -> { v.composing = false; v.picking = false; storyCompose = false; v.click(); });
        v.chip(g, v.cx + v.cw - 150, v.cy, 72, "Publication", !storyCompose, () -> { storyCompose = false; v.click(); });
        v.chip(g, v.cx + v.cw - 74, v.cy, 74, "Story 24 h", storyCompose, () -> { storyCompose = true; v.click(); });
        int y = v.cy + 20;
        Draw.round(g, v.cx, y, v.cw, 20, 8, v.CARD);
        Runnable publish = () -> {
            String t = v.boxValue().trim();
            if (t.isEmpty() && v.composePhoto.isEmpty()) return;
            CompoundTag a = new CompoundTag(); a.putString("text", t); a.putString("photo", v.composePhoto); a.putBoolean("story", storyCompose);
            ClientHooks.action("soc_post", a);
            storyCompose = false;
            v.clearBox(); v.composing = false; v.composePhoto = ""; v.picking = false; v.socTab = "feed"; v.scroll = 0; v.click();
        };
        v.box("post", v.cx + 8, y + 6, v.cw - 16, 200, "Quoi de neuf sur le serveur ?", publish);
        y += 24;
        Draw.text(g, v.font, v.boxValue().length() + " / 200", v.cx + v.cw - 40, y, v.FAINT, 0.7f, false);
        if (!v.composePhoto.isEmpty()) {
            int iw = Math.min(v.cw, 200), ih = iw * 9 / 16;
            image(g, v.composePhoto, v.cx, y + 10, iw, ih, v.CARD);
            v.button(g, v.cx + iw - 16, y + 12, 14, 12, "✕", 0xFF991B1B, () -> { v.composePhoto = ""; v.click(); });
            y += ih + 14;
        } else y += 10;
        v.soft(g, v.cx, y, (v.cw - 4) / 2, 16, v.picking ? "▾ Mes photos" : "◉ Ajouter une photo", () -> { v.picking = !v.picking; v.click(); });
        v.button(g, v.cx + (v.cw + 4) / 2, y, (v.cw - 4) / 2, 16, storyCompose ? "Partager la story" : "Publier", storyCompose ? 0xFFE1306C : 0xFF1DA1F2, publish);
        y += 20;
        if (v.picking) {
            List<String> ids = Photos.galleryIds();
            if (ids.isEmpty()) Draw.text(g, v.font, "Ta galerie est vide : prends une photo dans l'appli Photo.", v.cx + 2, y + 2, v.DIM, 0.75f, false);
            int cols = v.wide ? 5 : 3, tw = (v.cw - 4 * (cols - 1)) / cols, th = tw * 9 / 16;
            for (int i = 0; i < ids.size(); i++) {
                int x = v.cx + (i % cols) * (tw + 4), yy = y + (i / cols) * (th + 4);
                if (yy + th > v.cy + v.ch) break;
                String id = ids.get(i);
                Draw.round(g, x - 1, yy - 1, tw + 2, th + 2, 3, id.equals(v.composePhoto) ? v.ACC : v.LINE);
                image(g, id, x, yy, tw, th, v.CARD);
                v.hit(x, yy, tw, th, () -> { v.composePhoto = id; v.picking = false; v.click(); });
            }
        }
    }

    static String ago(long t) {
        long s = Math.max(0, (System.currentTimeMillis() - t) / 1000);
        if (s < 60) return "à l'instant";
        if (s < 3600) return "il y a " + s / 60 + " min";
        if (s < 86400) return "il y a " + s / 3600 + " h";
        return "il y a " + s / 86400 + " j";
    }
}
