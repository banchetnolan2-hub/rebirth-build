package rebirth.plus.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import rebirth.plus.Styles;
import rebirth.plus.client.apps.AppView;

import java.util.*;

/** Le telephone REBIRTH : coque, ecran d'accueil personnalisable et applis (dessinees par AppView). */
public class PhoneScreen extends Screen {
    private record Hit(int x, int y, int w, int h, Runnable run) {}

    private final List<Hit> hits = new ArrayList<>();
    private final long opened = System.currentTimeMillis();
    private long homeOpened = System.currentTimeMillis();
    private String app = "home";
    private AppView view;
    private int mouseX, mouseY;
    private boolean warned = false;
    // glisser une icone sur une autre pour les echanger
    private String dragId = null;
    private int dragFromX, dragFromY;
    private boolean dragging = false;
    private final Map<String, int[]> iconPos = new HashMap<>();

    private int px, py, pw, ph, sx, sy, sw, sh;

    /** telephone admin (dore) : applis d'administration a la place des applis normales */
    private final boolean admin;

    public PhoneScreen() { this(false); }

    public PhoneScreen(boolean admin) {
        super(Component.literal(admin ? "Téléphone ADMIN" : "Téléphone REBIRTH"));
        this.admin = admin;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    /** v6 : fond « verre depoli » facon iPhone au lieu du simple voile gris */
    @Override
    public void renderBackground(GuiGraphics g) {
        g.fillGradient(0, 0, width, height, 0x9A0B0B14, 0xC8050509);
        int cx = width / 2, r = Math.min(width, height) / 2;
        Draw.round(g, cx - r, height / 2 - r / 2, r * 2, r, r / 2, 0x0AFFFFFF);
    }

    private long appOpened = System.currentTimeMillis();
    static final List<String> DOCK = List.of("msgs", "phone", "photo", "map");

    @Override
    public void removed() {
        WearClient.preview = null;
        super.removed();
        com.mojang.blaze3d.systems.RenderSystem.disableScissor();
    }

    @Override
    protected void init() {
        int zoom = admin ? 120 : ClientStyle.of("phone").getInt("zoom");
        ph = Math.min(Math.round(300 * zoom / 100f), height - 16);
        // le telephone admin est un grand modele (plus large) : ses applis ont beaucoup de boutons
        pw = Math.min(width - 16, Math.round(ph * (admin ? 0.8f : 0.56f)));
        px = width / 2 - pw / 2;
        py = height / 2 - ph / 2;
        sx = px + 7; sy = py + 7; sw = pw - 14; sh = ph - 14;
        // on m'appelle : le telephone s'ouvre directement sur l'appel
        if (!admin && CallClient.state().equals("in") && !"phone".equals(app)) open("phone");
    }

    public void openApp(String id) { open(id); }

    // ------------------------------------------------------------------ navigation
    /** applis utilisables sans reseau / en 4G */
    public static final Set<String> OFFLINE = Set.of("settings", "style", "photo", "wardrobe", "notes");
    public static final Set<String> FOUR_G = Set.of("settings", "style", "photo", "msgs", "phone", "wardrobe", "cosmetics", "map", "store", "net", "shop", "shop_deco");

    /** 0 = ok, 4 = il faut au moins la 4G, 5 = il faut la 5G */
    static int needs(String id, int net) {
        if (true) return 0; // v6 : toutes les applis marchent partout
        if (OFFLINE.contains(id)) return 0;
        if (net == 0) return FOUR_G.contains(id) ? 4 : 5;
        if (net == 4 && !FOUR_G.contains(id)) return 5;
        return 0;
    }

    void open(String id) {
        if (id.equals("home")) { home(); return; }
        int n = ClientState.net();
        // telephone admin : seuls les outils admin marchent sans reseau
        int need = admin && id.startsWith("a_") ? 0 : needs(id, n);
        if (need > 0) {
            Toasts.push("toast", n == 0 ? "Pas de réseau" : "5G nécessaire",
                    n == 0 ? "Rapproche-toi d'une antenne" : "Cette appli demande un téléphone 5G", 0xFF5A6E, "✖");
            return;
        }
        app = id;
        appOpened = System.currentTimeMillis();
        view = new AppView("phone", id);
        view.admin = admin;
        // en 4G, chaque appli met 3 secondes a s'ouvrir
        if (!id.startsWith("a_") && n == 4 && !OFFLINE.contains(id)) view.loadingUntil = System.currentTimeMillis() + 3000;
        click();
    }

    private void home() {
        if (view != null && view.back()) return;
        app = "home"; view = null; homeOpened = System.currentTimeMillis();
        click();
    }

    private void click() {
        if (Settings.sounds && ClientStyle.sounds("phone"))
            Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 1.6f, 0.25f));
    }

    // ------------------------------------------------------------------ entrees
    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (view != null && view.keyPressed(key, scan, mods)) return true;
        if (key == 256) { if (app.equals("home")) onClose(); else home(); return true; }
        if (Minecraft.getInstance().options.keyInventory.matches(key, scan) || ClientEvents.OPEN.matches(key, scan)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (view != null && view.charTyped(c, mods)) return true;
        return super.charTyped(c, mods);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return view != null && view.mouseClicked(mx, my, button);
        // icones de l'accueil : on retient laquelle est attrapee (clic = ouvrir, glisser = deplacer)
        if (app.equals("home")) {
            for (Map.Entry<String, int[]> e : iconPos.entrySet()) {
                int[] r = e.getValue();
                if (mx >= r[0] && my >= r[1] && mx < r[0] + r[2] && my < r[1] + r[2]) {
                    dragId = e.getKey(); dragFromX = (int) mx; dragFromY = (int) my; dragging = false;
                    return true;
                }
            }
        }
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (mx >= h.x && my >= h.y && mx < h.x + h.w && my < h.y + h.h) { h.run.run(); return true; }
        }
        return view != null && view.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragId != null && (Math.abs(mx - dragFromX) > 4 || Math.abs(my - dragFromY) > 4)) dragging = true;
        if (dragId == null && view != null && view.mouseDragged(mx, my, button)) return true;
        return dragId != null || super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (dragId != null) {
            String id = dragId;
            dragId = null;
            if (!dragging || admin) { dragging = false; open(id); return true; }
            dragging = false;
            for (Map.Entry<String, int[]> e : iconPos.entrySet()) {
                int[] r = e.getValue();
                if (!e.getKey().equals(id) && mx >= r[0] - 4 && my >= r[1] - 4 && mx < r[0] + r[2] + 4 && my < r[1] + r[2] + 4) {
                    CompoundTag st = ClientStyle.of("phone");
                    List<String> order = Styles.appOrder("phone", st, allIds(), false);
                    Collections.swap(order, order.indexOf(id), order.indexOf(e.getKey()));
                    CompoundTag s = st.copy();
                    s.put("order", AppView.strList(order));
                    ClientStyle.save("phone", s);
                    click();
                    break;
                }
            }
            return true;
        }
        if (view != null && view.mouseReleased(mx, my, button)) return true;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        return view != null && view.mouseScrolled(mx, my, delta);
    }

    private List<String> allIds() {
        List<String> l = new ArrayList<>();
        CompoundTag st = ClientStyle.of("phone");
        for (AppView.App a : admin ? Arrays.asList(AppView.ADMIN_APPS) : AppView.all()) if (admin || Styles.installed(st, a.id())) l.add(a.id());
        return l;
    }

    private void hit(int x, int y, int w, int h, Runnable r) { hits.add(new Hit(x, y, w, h, r)); }

    private boolean hover(int x, int y, int w, int h) { return mouseX >= x && mouseY >= y && mouseX < x + w && mouseY < y + h; }

    // ------------------------------------------------------------------ rendu
    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        mouseX = mx; mouseY = my;
        hits.clear();
        renderBackground(g);
        CompoundTag st = ClientStyle.of("phone");
        boolean anim = st.getBoolean("anim");
        long now = System.currentTimeMillis();
        float open = anim ? Draw.ease((now - opened) / 320f) : 1f;
        g.pose().pushPose();
        g.pose().translate(0, (1 - open) * (height - py), 0);

        // coque (couleur achetee ou d'origine)
        Styles.Skin skin = ClientStyle.skin("phone");
        int c1 = skin == null ? 0xFF3A3346 : skin.c1(), c2 = skin == null ? 0xFF17141F : skin.c2();
        if (admin) { c1 = 0xFFFDE68A; c2 = 0xFF92400E; }
        Draw.round(g, px - 2, py - 2, pw + 4, ph + 4, 30, Draw.mix(c1, 0xFFFFFFFF, 0.22f));
        Draw.roundGradient(g, px, py, pw, ph, 28, c1, c2);
        Draw.round(g, px + 1, py + 1, pw - 2, ph - 2, 27, Draw.alpha(0xFFFFFFFF, 0.04f));
        Draw.round(g, px - 3, py + 60, 2, 22, 1, Draw.mix(c1, 0xFF000000, 0.2f));
        Draw.round(g, pw + px + 1, py + 50, 2, 34, 1, Draw.mix(c1, 0xFF000000, 0.2f));
        // ecran
        boolean light = st.getBoolean("light");
        Draw.round(g, sx, sy, sw, sh, 22, 0xFF000000);
        g.enableScissor(sx, sy, sx + sw, sy + sh);
        try {
            if (app.equals("home")) { if (admin) g.fillGradient(sx, sy, sx + sw, sy + sh, 0xFF3B2A06, 0xFF0C0802); else Wallpapers.draw(g, st.getString("wp"), sx, sy, sw, sh, now, anim); }
            else g.fill(sx, sy, sx + sw, sy + sh, light ? 0xFFF2F3F7 : 0xFF0E0E13);
            statusBar(g, !app.equals("home") && light);
            if (app.equals("home")) homeScreen(g, st, anim ? Draw.ease((now - homeOpened) / 220f) : 1f);
            else appFrame(g, light);
        } catch (RuntimeException e) {
            if (!warned) { warned = true; org.slf4j.LoggerFactory.getLogger("rebirthplus").error("Erreur d'affichage du telephone (appli " + app + ")", e); }
        } finally {
            g.disableScissor();
        }
        // coins arrondis de l'ecran par-dessus le fond
        int nw = Math.min(52, sw / 4 + 8);
        Draw.round(g, px + pw / 2 - nw / 2, sy + 3, nw, 10, 5, 0xFF000000);
        Draw.round(g, px + pw / 2 + nw / 2 - 10, sy + 6, 4, 4, 2, 0xFF1D2433);
        int hbw = 54, hbx = px + pw / 2 - hbw / 2, hby = sy + sh - 6;
        int hbc = !app.equals("home") && light ? 0xFF15161C : 0xFFFFFFFF;
        Draw.round(g, hbx, hby, hbw, 3, 1, hover(hbx - 10, hby - 6, hbw + 20, 12) ? hbc : Draw.alpha(hbc, 0.8f));
        hit(hbx - 10, hby - 6, hbw + 20, 12, () -> { if (app.equals("home")) onClose(); else { app = "home"; view = null; homeOpened = System.currentTimeMillis(); click(); } });
        super.render(g, mx, my, partial);
        g.pose().popPose();
        Toasts.render(g, width, height);
    }

    private void statusBar(GuiGraphics g, boolean dark) {
        Font f = ClientStyle.font("phone");
        int c = dark ? 0xFF15161C : 0xFFFFFFFF;
        String time = McTime.hhmm() + " " + McTime.icon();
        boolean small = sw < 150;
        if (small) Draw.text(g, f, time, sx + 10, sy + 5, c, 0.75f, false);
        else g.drawString(f, time, sx + 14, sy + 4, c, false);
        // reseau : barres + 4G/5G, ou "Pas de réseau"
        int n = admin ? 5 : ClientState.net();
        int rx = sx + sw - (sw < 150 ? 12 : 26);
        if (n == 0) {
            String nr = small ? "✖" : "Pas de réseau";
            Draw.text(g, f, nr, rx - Math.round(f.width(nr) * 0.75f), sy + 5, 0xFFFF5A6E, 0.75f, false);
        } else {
            int bars = 4;
            for (int i = 0; i < 4; i++) {
                int bh = 2 + i * 2;
                g.fill(rx - 16 + i * 4, sy + 12 - bh, rx - 13 + i * 4, sy + 12, i < bars ? c : Draw.alpha(c, 0.3f));
            }
            String lbl = n == 5 ? "5G" : "4G";
            if (!small) Draw.text(g, f, lbl, rx - 20 - Math.round(f.width(lbl) * 0.75f), sy + 5, c, 0.75f, false);
            // batterie facon iOS
            if (!small) {
                int bx = rx + 2, by = sy + 5;
                Draw.outline(g, bx, by, 13, 7, 2, Draw.alpha(c, 0.6f));
                g.fill(bx + 13, by + 2, bx + 14, by + 5, Draw.alpha(c, 0.6f));
                g.fill(bx + 2, by + 2, bx + 10, by + 5, c);
            }
        }
    }

    // ------------------------------------------------------------------ ecran d'accueil
    private void homeScreen(GuiGraphics g, CompoundTag st, float t) {
        Font f = ClientStyle.font("phone");
        CompoundTag me = ClientState.me;
        List<String> widgets = admin ? List.of("clock") : Styles.strings(st, "widgets");
        int y = sy + 18;
        if (widgets.contains("clock")) {
            Draw.centered(g, f, McTime.hhmm(), sx + sw / 2, y + 4, 0xFFFFFFFF, 3f, true);
            String sub = admin ? "MODE ADMIN" : McTime.dayLabel() + (me.contains("level") ? "  •  Niv. " + me.getInt("level") + "  •  " + AppView.fmt(me.getLong("coins")) + " ◎" : "");
            Draw.centered(g, f, sub, sx + sw / 2, y + 32, 0xFFE0D8F0, 1f, true);
            y += 46;
        }
        // petits widgets en pastilles (2 par ligne)
        List<String[]> pills = new ArrayList<>();
        Minecraft mc = Minecraft.getInstance();
        for (String w : widgets) {
            switch (w) {
                case "coins" -> pills.add(new String[]{"PIÈCES", AppView.fmt(me.getLong("coins")) + " ◎"});
                case "level" -> pills.add(new String[]{"NIVEAU " + me.getInt("level"), me.getInt("xp") + " / " + me.getInt("need") + " XP"});
                case "msgs" -> pills.add(new String[]{"MESSAGES", me.getInt("unread") + " non lu" + (me.getInt("unread") > 1 ? "s" : "")});
                case "radio" -> pills.add(new String[]{"RADIO", Radio.playing == null ? "En pause" : Radio.playing});
                case "pos" -> { if (mc.player != null) pills.add(new String[]{"POSITION", mc.player.getBlockX() + " / " + mc.player.getBlockZ()}); }
                case "daytime" -> {
                    if (mc.level != null) {
                        long dt = (mc.level.getDayTime() + 6000) % 24000;
                        pills.add(new String[]{"HEURE DU JEU", String.format("%02d:%02d", dt / 1000, (dt % 1000) * 60 / 1000)});
                    }
                }
                default -> {}
            }
        }
        int pw2 = (sw - 26) / 2;
        for (int i = 0; i < pills.size(); i++) {
            int x = sx + 10 + (i % 2) * (pw2 + 6), yy = y + (i / 2) * 24;
            Draw.round(g, x, yy, pw2, 20, 7, 0x88000000);
            Draw.text(g, f, pills.get(i)[0], x + 5, yy + 3, 0xFFB8B0D0, 0.6f, false);
            Draw.text(g, f, Draw.cut(f, pills.get(i)[1], Math.round((pw2 - 8) / 0.8f)), x + 5, yy + 10, 0xFFFFFFFF, 0.8f, false);
        }
        y += ((pills.size() + 1) / 2) * 24 + (pills.isEmpty() ? 8 : 4);

        // icones
        List<String> order = new ArrayList<>(admin ? allIds() : Styles.appOrder("phone", st, allIds(), true));
        List<String> dock = new ArrayList<>();
        if (!admin) for (String d : DOCK) if (order.contains(d)) dock.add(d);
        order.removeAll(dock);
        // 3 colonnes si ca tient, sinon 4 colonnes et des icones plus petites
        int avail0 = sy + sh - 14 - y - (Radio.playing != null && !widgets.contains("radio") ? 24 : 0);
        int cols = 3, icon = Math.min(34, (sw - 30) / 3 - 8);
        int rows = (order.size() + cols - 1) / cols;
        while (rows * (icon + 11) > avail0 - (dock.isEmpty() ? 0 : icon + 14) && icon > 12) {
            if (cols == 3) { cols = 4; icon = Math.min(icon, (sw - 30) / 4 - 6); }
            else if (cols == 4 && icon <= 18) { cols = 5; icon = Math.min(icon, (sw - 24) / 5 - 4); }
            else icon -= 2;
            rows = (order.size() + cols - 1) / cols;
        }
        int dockH = dock.isEmpty() ? 0 : icon + 14;
        int avail = avail0 - dockH;
        int gapX = (sw - cols * icon) / (cols + 1);
        int rowH = Math.max(icon + 11, Math.min(icon + 20, rows == 0 ? 0 : avail / rows));
        float labelScale = 0.75f;
        for (String id : order) labelScale = Math.min(labelScale, Math.max(0.5f, (icon + gapX - 4) / (float) Math.max(1, f.width(AppView.app(id).name()))));
        iconPos.clear();
        for (int i = 0; i < order.size(); i++) {
            AppView.App a = AppView.app(order.get(i));
            int c = i % cols, r = i / cols;
            float d = Draw.back(Math.min(1, t * 1.3f - i * 0.04f));
            int x = sx + gapX + c * (icon + gapX), yy = y + r * rowH;
            boolean drag = dragging && a.id().equals(dragId);
            if (drag) { x = mouseX - icon / 2; yy = mouseY - icon / 2; }
            else iconPos.put(a.id(), new int[]{x, yy, icon});
            boolean hv = hover(x, yy, icon, icon);
            g.pose().pushPose();
            g.pose().translate(x + icon / 2f, yy + icon / 2f, drag ? 50 : 0);
            float s = Math.max(0.01f, d) * (hv || drag ? 1.08f : 1f);
            g.pose().scale(s, s, 1);
            AppView.icon(g, f, a, -icon / 2, -icon / 2, icon);
            if (!(admin && a.id().startsWith("a_")) && needs(a.id(), ClientState.net()) > 0) {
                Draw.round(g, -icon / 2, -icon / 2, icon, icon, Math.max(4, icon / 4), 0xAA000000);
                Draw.centered(g, f, ClientState.net() == 0 ? "✖" : "5G", 0, -4, 0xFFFFFFFF, 0.8f, false);
            }
            g.pose().popPose();
            if (!drag) Draw.centered(g, f, Draw.cut(f, a.name(), Math.round((icon + gapX - 2) / labelScale)), x + icon / 2, yy + icon + 2, 0xFFFFFFFF, labelScale, true);
            if (a.id().equals("msgs") && me.getInt("unread") > 0) {
                String u = String.valueOf(me.getInt("unread"));
                int bw = Math.max(11, f.width(u) + 5);
                Draw.round(g, x + icon - bw + 4, yy - 4, bw, 11, 5, 0xFFFF3B30);
                g.drawCenteredString(f, u, x + icon - bw / 2 + 4, yy - 2, 0xFFFFFFFF);
            }
        }
        if (!dock.isEmpty()) {
            int dh = dockH - 4, dy = sy + sh - 10 - dh, dw = sw - 16;
            Draw.round(g, sx + 8, dy, dw, dh, 12, 0x55FFFFFF);
            Draw.round(g, sx + 8, dy, dw, dh, 12, 0x66101018);
            int di = icon, dgap = (dw - dock.size() * di) / (dock.size() + 1);
            for (int i = 0; i < dock.size(); i++) {
                AppView.App a = AppView.app(dock.get(i));
                int x = sx + 8 + dgap + i * (di + dgap), yy = dy + (dh - di) / 2;
                boolean drag = dragging && a.id().equals(dragId);
                if (drag) continue;
                iconPos.put(a.id(), new int[]{x, yy, di});
                boolean hv = hover(x, yy, di, di);
                g.pose().pushPose();
                g.pose().translate(x + di / 2f, yy + di / 2f, 0);
                float s2 = hv ? 1.08f : 1f;
                g.pose().scale(s2, s2, 1);
                AppView.icon(g, f, a, -di / 2, -di / 2, di);
                g.pose().popPose();
                if (a.id().equals("msgs") && me.getInt("unread") > 0) {
                    String u = String.valueOf(me.getInt("unread"));
                    int bw = Math.max(11, f.width(u) + 5);
                    Draw.round(g, x + di - bw + 4, yy - 4, bw, 11, 5, 0xFFFF3B30);
                    g.drawCenteredString(f, u, x + di - bw / 2 + 4, yy - 2, 0xFFFFFFFF);
                }
            }
        }
        if (Radio.playing != null && !widgets.contains("radio")) {
            int yy = sy + sh - 34 - dockH;
            Draw.round(g, sx + 10, yy, sw - 20, 20, 10, 0xCC1C1A24);
            g.drawString(f, Draw.cut(f, "♫ " + Radio.playing, sw - 60), sx + 18, yy + 6, 0xFFFFFFFF, false);
            int bx = sx + sw - 34;
            Draw.round(g, bx, yy + 3, 20, 14, 6, hover(bx, yy + 3, 20, 14) ? 0xFFFF6B85 : 0xFFFF375F);
            g.drawCenteredString(f, "■", bx + 10, yy + 6, 0xFFFFFFFF);
            hit(bx, yy + 3, 20, 14, Radio::stop);
        }
    }

    // ------------------------------------------------------------------ cadre commun des applis
    private void appFrame(GuiGraphics g, boolean light) {
        Font f = ClientStyle.font("phone");
        int hy = sy + 15;
        int col = view.color();
        int blue = light ? 0xFF007AFF : 0xFF0A84FF;
        boolean hv = hover(sx + 4, hy, 44, 16);
        g.drawString(f, "‹", sx + 9, hy + 3, hv ? Draw.mix(blue, 0xFFFFFFFF, 0.3f) : blue, false);
        if (sw >= 150) Draw.text(g, f, "Retour", sx + 16, hy + 4, hv ? Draw.mix(blue, 0xFFFFFFFF, 0.3f) : blue, 0.8f, false);
        hit(sx + 4, hy, 44, 16, this::home);
        String title = view.title();
        int room = sw >= 150 ? sw - 100 : sw - 44;
        float ts = f.width(title) > room ? Math.max(0.7f, room / (float) f.width(title)) : 1f;
        Draw.centered(g, f, Draw.cut(f, title, Math.round(room / ts)), sx + sw / 2, hy + 3, light ? 0xFF15161C : 0xFFFFFFFF, ts, false);
        Draw.round(g, sx + sw - 18, hy + 4, 8, 8, 4, Draw.opaque(col));
        g.fill(sx, hy + 16, sx + sw, hy + 17, light ? 0x1A000000 : 0x1AFFFFFF);
        int cy = hy + 20;
        float a = Draw.ease(Math.min(1f, (System.currentTimeMillis() - appOpened) / 220f));
        g.pose().pushPose();
        float sc = 0.94f + 0.06f * a;
        g.pose().translate(sx + sw / 2f, cy + (sy + sh - cy) / 2f, 0);
        g.pose().scale(sc, sc, 1);
        g.pose().translate(-(sx + sw / 2f), -(cy + (sy + sh - cy) / 2f), 0);
        view.render(g, sx + 8, cy, sw - 16, sy + sh - 12 - cy, mouseX, mouseY);
        g.pose().popPose();
    }
}
