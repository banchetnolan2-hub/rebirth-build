package rebirth.tech.client.os;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import rebirth.tech.RebirthTech;
import rebirth.tech.Research;
import rebirth.tech.client.ClientResearch;
import rebirth.tech.client.MachineScreen;
import rebirth.tech.client.Ui;

import java.util.*;

/**
 * REBIRTH OS : le systeme de la tablette (pc = false) et du PC (pc = true).
 * Tablette : applis pro en plein ecran. PC : bureau avec fenetres multiples (deplacer, reduire, agrandir,
 * redimensionner), toutes les applis du telephone en grand, les applis pro, le Guide et les jeux.
 * Tout est personnalisable (appli Personnaliser) : fond, couleurs, mode clair, police, taille, widgets, icones, coque.
 */
public class OsScreen extends Screen {
    // ------------------------------------------------------------------ palette (sombre ou claire selon le style)
    public static int BG0 = 0xFF07080D, BG1 = 0xFF0C0F18, CARD = 0xFF121725, CARD2 = 0xFF171D2E, LINE = 0xFF232B40,
            TXT = 0xFFE8ECF6, DIM = 0xFF8A93AB, FAINT = 0xFF4B5470, ACC = 0xFF22D3EE, ROW_A = 0xFF0F131D, ROW_B = 0xFF0C1019, TRACK = 0xFF1F2638, BTN = 0xFF263049;
    public static final int CYAN = 0xFF22D3EE, PINK = 0xFFFF2E88, LIME = 0xFF84F06A, AMBER = 0xFFFFB020, RED = 0xFFFF5A6E, VIOLET = 0xFFA78BFA;
    static boolean LIGHT = false;

    static void palette(boolean light, int acc) {
        LIGHT = light;
        ACC = 0xFF000000 | acc;
        if (light) {
            BG0 = 0xFFE9ECF2; BG1 = 0xFFF3F5F9; CARD = 0xFFFFFFFF; CARD2 = 0xFFEDEFF5; LINE = 0xFFD7DBE5;
            TXT = 0xFF151821; DIM = 0xFF5A6275; FAINT = 0xFF9AA1B2; ROW_A = 0xFFFFFFFF; ROW_B = 0xFFF5F6FA; TRACK = 0xFFDDE1EA; BTN = 0xFF6B7488;
        } else {
            BG0 = 0xFF07080D; BG1 = 0xFF0C0F18; CARD = 0xFF121725; CARD2 = 0xFF171D2E; LINE = 0xFF232B40;
            TXT = 0xFFE8ECF6; DIM = 0xFF8A93AB; FAINT = 0xFF4B5470; ROW_A = 0xFF0F131D; ROW_B = 0xFF0C1019; TRACK = 0xFF1F2638; BTN = 0xFF263049;
        }
    }

    record App(String id, String name, int color, String icon, boolean phone) {}

    static final App[] PRO = {
            new App("usine", "Usine", CYAN, "app_usine", false),
            new App("recherche", "Recherche", VIOLET, "app_recherche", false),
            new App("contrats", "Contrats", LIME, "app_contrats", false),
            new App("boutique", "Boutique Tech", AMBER, "app_boutique", false),
            new App("guide", "Guide", 0xFF38BDF8, "app_guide", false),
            new App("jeux", "Store de jeux", PINK, "app_jeux", false),
            new App("style", "Personnaliser", 0xFF5E5CE6, "app_style", false),
    };

    /** toutes les applis de cet appareil (applis pro, puis applis du telephone sur le PC) */
    private List<App> allApps() {
        List<App> l = new ArrayList<>();
        for (App a : PRO) {
            if (a.id.equals("jeux") && !pc) continue;
            if (a.id.equals("style") && !RebirthTech.plus()) continue;
            l.add(a);
        }
        l.addAll(EXTRA);
        // v9 : la Bourse (REBIRTH TRADE) se trouve sur le PC
        if (pc && net.minecraftforge.fml.ModList.get().isLoaded("rebirthtrade")) l.add(new App("bourse", "Bourse", 0xFF22C55E, "app_bourse", false));
        if (!pc) for (PlusApps.Info i : PlusApps.tabletApps()) l.add(new App(i.id(), i.name(), i.color(), null, true));
        if (pc) for (PlusApps.Info i : PlusApps.phoneApps()) l.add(new App(i.id(), i.name(), i.color(), null, true));
        return l;
    }

    /** applis ajoutees plus tard (Bourse...) : id, nom, couleur, texture d'icone ; rendu par EXTRA_RENDER */
    public static final List<App> EXTRA = new ArrayList<>();

    private App app(String id) {
        for (App a : allApps()) if (a.id.equals(id)) return a;
        for (App a : PRO) if (a.id.equals(id)) return a;
        PlusApps.Info i = PlusApps.info(id);
        if (i != null) return new App(i.id(), i.name(), i.color(), null, true);
        return PRO[0];
    }

    // ------------------------------------------------------------------ fenetres
    static final class Win {
        final String app;
        int x, y, w, h, px, py, pw, ph;
        boolean min, max;
        int scroll, maxScroll;
        String filter = "all", cat = "Tout";
        long opened = System.currentTimeMillis();
        Object view;      // AppView (applis REBIRTH+)
        GuideView guide;  // appli Guide

        Win(String app) { this.app = app; }
    }

    private final List<Win> wins = new ArrayList<>();   // ordre d'affichage : la derniere est devant
    private Win tabletWin;                              // tablette : appli ouverte (plein ecran)

    // jeu solo en cours (fenetre Store de jeux)
    private rebirth.tech.client.games.SoloGame playing;
    private int gameMask;
    private boolean scoreSent;
    private float gx, gy, gk;

    private record Hit(int x, int y, int w, int h, Runnable run) {}

    private final boolean pc;
    private final String dev;
    private final List<Hit> hits = new ArrayList<>();
    private final long opened = System.currentTimeMillis();
    private long homeOpened = System.currentTimeMillis();
    private boolean startMenu = false;
    // etat "lie" de la fenetre en cours de dessin (les applis pro utilisent ces champs)
    private long appOpened = 0;
    private String app = null;
    private String filter = "all", cat = "Tout";
    private int scroll = 0, maxScroll = 0;
    private int mx, my;
    private double clickX, clickY;
    // geometrie
    private int dx, dy, dw, dh;      // appareil
    private int sx, sy, sw, sh;      // ecran
    private int cx, cy, cw, ch;      // zone de contenu de l'appli
    // glisser : fenetre (deplacer / redimensionner) ou icone
    private Win dragWin;
    private boolean resizing;
    private int dragOffX, dragOffY;
    private String dragIcon;
    private boolean iconMoved;
    private int iconFromX, iconFromY;
    private final Map<String, int[]> iconPos = new LinkedHashMap<>();

    /** position du PC dans le monde (null pour la tablette) : sert au Wi-Fi */
    private final net.minecraft.core.BlockPos at;

    public OsScreen(boolean pc) { this(pc, null); }

    public OsScreen(boolean pc, net.minecraft.core.BlockPos at) {
        super(Component.literal(pc ? "PC REBIRTH" : "Tablette REBIRTH"));
        this.pc = pc;
        this.dev = pc ? "pc" : "tablet";
        this.at = at;
    }

    /** Wi-Fi : repeteur actif a 20 blocs du PC (ou du joueur pour la tablette) */
    private boolean wifi() {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null) return true;
        double x = at != null ? at.getX() + 0.5 : mc.player.getX(), y = at != null ? at.getY() + 0.5 : mc.player.getY(), z = at != null ? at.getZ() + 0.5 : mc.player.getZ();
        return PlusApps.wifi(mc.player.level().dimension().location().toString(), x, y, z);
    }

    private void noWifi(GuiGraphics g) {
        g.fill(sx, sy, sx + sw, sy + sh, 0xF00B0E16);
        int cxx = sx + sw / 2, cyy = sy + sh / 2;
        ctext(g, "Pas de Wi-Fi", cxx, cyy - 18, 0xFFFF5A6E, 1.6f);
        ctext(g, "Pose un répéteur Wi-Fi à moins de 20 blocs", cxx, cyy + 2, DIM, 0.8f);
        ctext(g, "(le répéteur doit être à 500 blocs max d'une antenne)", cxx, cyy + 12, FAINT, 0.7f);
        ctext(g, "Il s'achète dans l'appli Boutique du téléphone.", cxx, cyy + 22, FAINT, 0.7f);
    }

    private void ctext(GuiGraphics g, String t, int x, int y, int c, float k) {
        Ui.text(g, font, t, x - Math.round(font.width(t) * k / 2f), y, c, k);
    }

    /** applis installees (Store) */
    private boolean installed(String id) { return PlusApps.installed(dev, id); }

    public static ResourceLocation tex(String name) { return RebirthTech.rl("textures/gui/os/" + name + ".png"); }

    @Override
    public boolean isPauseScreen() { return false; }

    /** v7 : fond « verre depoli » comme le telephone */
    @Override
    public void renderBackground(GuiGraphics g) {
        g.fillGradient(0, 0, width, height, 0x9A0B0B14, 0xC8050509);
        int cx = width / 2, r = Math.min(width, height) / 2;
        Ui.round(g, cx - r, height / 2 - r / 2, r * 2, r, r / 2, 0x0AFFFFFF);
    }

    private CompoundTag style() { return OsStyle.of(dev); }

    @Override
    protected void init() {
        float z = style().getInt("zoom") / 100f;
        if (z <= 0) z = 1;
        if (pc) {
            dw = Math.min(width - 16, Math.round(620 * z));
            dh = Math.min(height - 12, Math.round(dw * 0.62f));
            dw = Math.min(dw, Math.round(dh / 0.6f));
            dx = (width - dw) / 2; dy = (height - dh) / 2;
            sx = dx + 7; sy = dy + 7; sw = dw - 14; sh = dh - 22;
        } else {
            dw = Math.min(width - 24, Math.round(470 * z));
            dh = Math.min(height - 16, Math.round(dw * 0.68f));
            dw = Math.min(dw, Math.round(dh / 0.62f));
            dx = (width - dw) / 2; dy = (height - dh) / 2;
            sx = dx + 9; sy = dy + 9; sw = dw - 18; sh = dh - 18;
        }
        // REBIRTH+ connait ainsi les applis de cet appareil (ordre / icones cachees dans Personnaliser)
        Map<String, String> names = new LinkedHashMap<>();
        for (App a : allApps()) names.put(a.id, a.name);
        OsStyle.registerApps(dev, names);
        for (Win w : wins) clamp(w);
        OsClient.send("open", null);
    }

    @Override
    public void removed() {
        super.removed();
        com.mojang.blaze3d.systems.RenderSystem.disableScissor();
        OsClient.send("close", null);
    }

    // ------------------------------------------------------------------ navigation
    private int deskBottom() { return sy + sh - 16; }

    private void openApp(String id) {
        startMenu = false;
        if (id.equals("bourse")) {
            click();
            try {
                Class<?> c = Class.forName("rebirth.trade.client.BourseScreen");
                Minecraft.getInstance().setScreen((net.minecraft.client.gui.screens.Screen) c.getConstructor(net.minecraft.client.gui.screens.Screen.class).newInstance(this));
            } catch (Throwable t) {
                org.slf4j.LoggerFactory.getLogger("rebirthtech").warn("Bourse introuvable", t);
            }
            return;
        }
        if (id.equals("recherche_arbre")) {
            click();
            ClientResearch.openTreeFrom(this);
            return;
        }
        if (!pc) {
            tabletWin = newWin(id);
            playing = null;
            click();
            return;
        }
        for (Win w : wins) if (w.app.equals(id)) { w.min = false; focus(w); click(); return; }
        Win w = newWin(id);
        int dwid = sw - 20, dhei = deskBottom() - sy - 12;
        boolean ph = plusApp(id);
        w.w = Math.min(dwid, ph ? 380 : id.equals("guide") ? 470 : 470);
        w.h = Math.min(dhei, ph ? 270 : 290);
        int n = wins.size() % 6;
        w.x = sx + 64 + n * 16 + Math.max(0, (sw - 70 - w.w) / 2 - 40);
        w.y = sy + 8 + n * 12;
        clamp(w);
        w.x = Math.max(sx + 2, Math.min(w.x, sx + sw - w.w - 2));
        w.y = Math.max(sy + 2, Math.min(w.y, deskBottom() - w.h - 2));
        wins.add(w);
        click();
    }

    /** appli REBIRTH+ (dessinee par AppView) : connue de cet appareil ou ouverte depuis l'appli Metier */
    private boolean plusApp(String id) {
        for (App a : allApps()) if (a.id.equals(id)) return a.phone || id.equals("style");
        for (App a : PRO) if (a.id.equals(id)) return false;
        return PlusApps.exists(id);
    }

    private Win newWin(String id) {
        Win w = new Win(id);
        if (plusApp(id)) { w.view = PlusApps.create(dev, id); PlusApps.opener(w.view, this::openApp); }
        if (id.equals("guide")) w.guide = new GuideView();
        return w;
    }

    private void focus(Win w) { wins.remove(w); wins.add(w); }

    private Win top() {
        for (int i = wins.size() - 1; i >= 0; i--) if (!wins.get(i).min) return wins.get(i);
        return null;
    }

    private void close(Win w) {
        wins.remove(w);
        if (w.app.equals("jeux")) playing = null;
        click();
    }

    private void toggleMax(Win w) {
        if (w.max) { w.x = w.px; w.y = w.py; w.w = w.pw; w.h = w.ph; w.max = false; }
        else { w.px = w.x; w.py = w.y; w.pw = w.w; w.ph = w.h; w.x = sx + 2; w.y = sy + 2; w.w = sw - 4; w.h = deskBottom() - sy - 4; w.max = true; }
        click();
    }

    private void clamp(Win w) {
        w.w = Math.max(200, Math.min(w.w, sw - 4));
        w.h = Math.max(120, Math.min(w.h, deskBottom() - sy - 4));
        w.x = Math.max(sx - w.w + 60, Math.min(w.x, sx + sw - 60));
        w.y = Math.max(sy, Math.min(w.y, deskBottom() - 20));
    }

    private void home() {
        if (pc) { Win t = top(); if (t != null) close(t); return; }
        if (tabletWin != null && tabletWin.view != null && PlusApps.back(tabletWin.view)) return;
        tabletWin = null; playing = null; homeOpened = System.currentTimeMillis(); click();
    }

    private static void click() { uiClick(); }

    static void uiClick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof OsScreen o && !o.style().getBoolean("snd")) return;
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.5f, 0.2f));
    }

    private Win focused() { return pc ? top() : tabletWin; }

    // ------------------------------------------------------------------ entrees
    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        Win f = focused();
        if (f != null && f.view != null && PlusApps.key(f.view, key, scan, mods)) return true;
        if (f != null && f.guide != null && f.guide.keyPressed(key, scan, mods)) return true;
        if (playing != null && f != null && f.app.equals("jeux")) {
            if (key == 256) { stopGame(); return true; }
            if (key == 77) { rebirth.tech.client.games.GameSounds.toggle(); return true; }
            int b = rebirth.tech.client.games.ConsoleScreen.bit(key);
            if (b != 0) { gameMask |= b; playing.press(b); return true; }
        }
        if (key == 256) {
            if (startMenu) { startMenu = false; return true; }
            if (f != null) { home(); return true; }
            onClose();
            return true;
        }
        if (Minecraft.getInstance().options.keyInventory.matches(key, scan)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        Win f = focused();
        if (f != null && f.view != null && PlusApps.chr(f.view, c, mods)) return true;
        if (f != null && f.guide != null && f.guide.charTyped(c, mods)) return true;
        return super.charTyped(c, mods);
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        int b = rebirth.tech.client.games.ConsoleScreen.bit(key);
        if (b != 0) gameMask &= ~b;
        return super.keyReleased(key, scan, mods);
    }

    @Override
    public void tick() {
        Win f = focused();
        if (playing == null || f == null || !f.app.equals("jeux")) return;
        playing.held = gameMask;
        playing.step();
        if (playing.over && !scoreSent) {
            scoreSent = true;
            if (playing.score > 0) {
                CompoundTag t = new CompoundTag();
                t.putString("game", playing.id); t.putInt("score", playing.score);
                OsClient.send("score", t);
            }
        }
    }

    private void startGame(String id) {
        if (pc) { boolean has = false; for (Win w : wins) if (w.app.equals("jeux")) { has = true; focus(w); w.min = false; } if (!has) openApp("jeux"); }
        playing = rebirth.tech.client.games.SoloGame.create(id);
        gameMask = 0; scoreSent = false;
        click();
    }

    private void stopGame() { playing = null; click(); }

    private Win winAt(double x, double y) {
        for (int i = wins.size() - 1; i >= 0; i--) {
            Win w = wins.get(i);
            if (!w.min && x >= w.x && y >= w.y && x < w.x + w.w && y < w.y + w.h) return w;
        }
        return null;
    }

    @Override
    public boolean mouseClicked(double x, double y, int b) {
        clickX = x; clickY = y;
        Win f = focused();
        if (playing != null && !playing.over && f != null && f.app.equals("jeux") && gk > 0 && x >= gx && y >= gy && x < gx + 160 * gk && y < gy + 100 * gk
                && (!pc || winAt(x, y) == f)) {
            playing.click((float) ((x - gx) / gk), (float) ((y - gy) / gk), b);
            if (b != 0) return true;
        }
        if (pc && !startMenu && b == 0) {
            Win w = winAt(x, y);
            if (w != null) {
                if (w != top()) focus(w);
                if (y < w.y + 16 && x < w.x + w.w - 52) {
                    dragWin = w; resizing = false; dragOffX = (int) x - w.x; dragOffY = (int) y - w.y;
                    return true;
                }
                if (x >= w.x + w.w - 8 && y >= w.y + w.h - 8 && !w.max) {
                    dragWin = w; resizing = true; dragOffX = w.x + w.w - (int) x; dragOffY = w.y + w.h - (int) y;
                    return true;
                }
            } else if (y < deskBottom()) {
                for (Map.Entry<String, int[]> e : iconPos.entrySet()) {
                    int[] r = e.getValue();
                    if (x >= r[0] && y >= r[1] && x < r[0] + r[2] && y < r[1] + r[3]) {
                        dragIcon = e.getKey(); iconMoved = false; iconFromX = (int) x; iconFromY = (int) y;
                        return true;
                    }
                }
            }
        }
        if (!pc && tabletWin == null && !startMenu && b == 0) {
            for (Map.Entry<String, int[]> e : iconPos.entrySet()) {
                int[] r = e.getValue();
                if (x >= r[0] && y >= r[1] && x < r[0] + r[2] && y < r[1] + r[3]) {
                    dragIcon = e.getKey(); iconMoved = false; iconFromX = (int) x; iconFromY = (int) y;
                    return true;
                }
            }
        }
        if (b != 0) {
            Win w = pc ? winAt(x, y) : tabletWin;
            if (w != null && w.view != null) return PlusApps.click(w.view, x, y, b);
            return super.mouseClicked(x, y, b);
        }
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (x >= h.x && y >= h.y && x < h.x + h.w && y < h.y + h.h) { h.run.run(); return true; }
        }
        return super.mouseClicked(x, y, b);
    }

    @Override
    public boolean mouseDragged(double x, double y, int b, double ddx, double ddy) {
        if (dragWin != null) {
            if (resizing) { dragWin.w = (int) x + dragOffX - dragWin.x; dragWin.h = (int) y + dragOffY - dragWin.y; }
            else { dragWin.x = (int) x - dragOffX; dragWin.y = (int) y - dragOffY; dragWin.max = false; }
            clamp(dragWin);
            return true;
        }
        if (dragIcon != null) {
            if (Math.abs(x - iconFromX) > 4 || Math.abs(y - iconFromY) > 4) iconMoved = true;
            return true;
        }
        Win f = focused();
        if (f != null && f.view != null && PlusApps.drag(f.view, x, y, b)) return true;
        return super.mouseDragged(x, y, b, ddx, ddy);
    }

    @Override
    public boolean mouseReleased(double x, double y, int b) {
        if (dragWin != null) { dragWin = null; return true; }
        Win fw = focused();
        if (fw != null && fw.view != null && PlusApps.release(fw.view, x, y, b)) return true;
        if (dragIcon != null) {
            String id = dragIcon;
            dragIcon = null;
            if (!iconMoved) { openApp(id); return true; }
            for (Map.Entry<String, int[]> e : iconPos.entrySet()) {
                int[] r = e.getValue();
                if (!e.getKey().equals(id) && x >= r[0] - 4 && y >= r[1] - 4 && x < r[0] + r[2] + 4 && y < r[1] + r[3] + 4) {
                    CompoundTag st = style();
                    List<String> ids = new ArrayList<>();
                    for (App a : allApps()) ids.add(a.id);
                    List<String> order = OsStyle.order(st, ids, false);
                    Collections.swap(order, order.indexOf(id), order.indexOf(e.getKey()));
                    CompoundTag s = st.copy();
                    s.put("order", OsStyle.list(order));
                    OsStyle.save(dev, s);
                    click();
                    break;
                }
            }
            return true;
        }
        return super.mouseReleased(x, y, b);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double d) {
        Win w = pc ? winAt(x, y) : tabletWin;
        if (w == null) return true;
        if (w.view != null) return PlusApps.scroll(w.view, x, y, d);
        if (w.guide != null) return w.guide.mouseScrolled(x, y, d);
        w.scroll = Math.max(0, Math.min(w.maxScroll, w.scroll - (int) (d * 20)));
        return true;
    }

    private boolean hover(int x, int y, int w, int h) { return mx >= x && my >= y && mx < x + w && my < y + h; }

    private void hit(int x, int y, int w, int h, Runnable r) { hits.add(new Hit(x, y, w, h, r)); }

    // ------------------------------------------------------------------ rendu
    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        mx = mouseX; my = mouseY;
        hits.clear();
        CompoundTag st = style();
        palette(st.getBoolean("light"), st.getInt("acc"));
        font = OsStyle.font(dev);
        renderBackground(g);
        long now = System.currentTimeMillis();
        float in = st.getBoolean("anim") ? Ui.ease((now - opened) / 260f) : 1f;
        g.pose().pushPose();
        g.pose().translate(0, (1 - in) * 18, 0);
        if (pc) monitor(g, now); else tablet(g, now);
        g.pose().popPose();
    }

    // ---------------------------------------------------------------- coques
    private void tablet(GuiGraphics g, long now) {
        int[] sk = OsStyle.skin(dev);
        int c1 = sk == null ? 0xFF3A4258 : sk[0], c2 = sk == null ? 0xFF1A1F2C : sk[1];
        // v7 : facon iPad (coque plus arrondie, liseré clair)
        Ui.round(g, dx - 2, dy - 2, dw + 4, dh + 4, 22, Ui.mix(c1, 0xFFFFFFFF, 0.22f));
        Ui.gradient(g, dx, dy, dw, dh, 20, c1, c2);
        Ui.round(g, dx + dw / 2 - 2, dy + 3, 4, 4, 2, 0xFF05070B);
        Ui.round(g, dx + dw / 2 - 1, dy + 4, 2, 2, 1, 0xFF1C3A5A);
        screen(g, now);
    }

    private void monitor(GuiGraphics g, long now) {
        int[] sk = OsStyle.skin(dev);
        int c1 = sk == null ? 0xFF3A4258 : sk[0], c2 = sk == null ? 0xFF1C2130 : sk[1];
        int nx = dx + dw / 2;
        Ui.gradient(g, nx - 14, dy + dh - 4, 28, 10, 2, Ui.mix(c1, 0xFF000000, 0.3f), Ui.mix(c2, 0xFF000000, 0.3f));
        Ui.round(g, nx - 34, dy + dh + 4, 68, 4, 2, Ui.mix(c1, 0xFF000000, 0.3f));
        Ui.round(g, dx - 1, dy - 1, dw + 2, dh + 2, 7, Ui.mix(c1, 0xFFFFFFFF, 0.1f));
        Ui.gradient(g, dx, dy, dw, dh, 6, c1, c2);
        Ui.text(g, font, "REBIRTH", nx - Math.round(font.width("REBIRTH") * 0.75f) / 2, dy + dh - 11, Ui.mix(c1, 0xFFFFFFFF, 0.35f), 0.75f);
        Ui.round(g, dx + dw - 16, dy + dh - 10, 4, 4, 2, OsClient.lastSync > 0 ? 0xFF34D399 : AMBER);
        screen(g, now);
    }

    private void screen(GuiGraphics g, long now) {
        OsStyle.wallpaper(g, dev, sx, sy, sw, sh, now);
        g.enableScissor(sx, sy, sx + sw, sy + sh);
        try {
            if (!wifi()) { noWifi(g); return; }
            if (pc) desktop(g, now);
            else {
                if (tabletWin == null) homeTablet(g, now);
                else { g.fill(sx, sy, sx + sw, sy + sh, Ui.alpha(BG0, 0.94f)); appTablet(g, now); }
                statusBar(g);
            }
        } finally {
            g.disableScissor();
        }
    }

    private void statusBar(GuiGraphics g) {
        // v7 : barre d'etat facon iPad (transparente, heure a gauche, batterie a droite)
        g.fillGradient(sx, sy, sx + sw, sy + 13, 0x55000000, 0x00000000);
        g.drawString(font, rebirth.tech.client.GameClock.hhmm() + " " + rebirth.tech.client.GameClock.icon(), sx + 8, sy + 2, 0xFFFFFFFF, false);
        int bx = sx + sw - 20, by = sy + 3;
        Ui.round(g, bx, by, 13, 7, 2, 0x99FFFFFF);
        Ui.round(g, bx + 1, by + 1, 11, 5, 1, 0xFF111111);
        g.fill(bx + 2, by + 2, bx + 10, by + 5, 0xFFFFFFFF);
        g.fill(bx + 13, by + 2, bx + 14, by + 5, 0x99FFFFFF);
        coinPill(g, sx + sw - 26, sy + 1, false);
    }

    private int coinPill(GuiGraphics g, int right, int y, boolean big) {
        String s = Ui.num(coins());
        int w = font.width(s) + 18;
        int x = right - w;
        Ui.round(g, x, y, w, 10, 5, 0xCC0E2A33);
        g.blit(tex("coin"), x + 2, y + 1, 8, 8, 0, 0, 32, 32, 32, 32);
        g.drawString(font, s, x + 13, y + 1, CYAN, false);
        return w;
    }

    private void appIcon(GuiGraphics g, App a, int x, int y, int size) {
        if (a.phone) { PlusApps.icon(g, font, a.id, x, y, size); return; }
        g.blit(tex(a.icon), x, y, size, size, 0, 0, 32, 32, 32, 32);
    }

    // ---------------------------------------------------------------- widgets (tablette et bureau du PC)
    private int widgets(GuiGraphics g, int x, int y, int w) { return widgets(g, x, y, w, Integer.MAX_VALUE); }

    /** widgets en colonne ; ceux qui depasseraient maxBottom ne sont pas dessines */
    private int widgets(GuiGraphics g, int x, int y, int w, int maxBottom) {
        List<String> list = OsStyle.strings(widgetsOverride != null ? widgetsOverride : style(), "widgets");
        CompoundTag me = PlusApps.me();
        for (String id : list) {
            if (y + (id.equals("clock") ? 34 : 30) > maxBottom) break;
            switch (id) {
                case "clock" -> {
                    Ui.text(g, font, rebirth.tech.client.GameClock.hhmm(), x, y, 0xFFFFFFFF, 2.6f);
                    String who = Minecraft.getInstance().player == null ? "" : Minecraft.getInstance().player.getGameProfile().getName();
                    Ui.text(g, font, "Bonjour " + who, x + 1, y + 24, 0xFFD0D6E4, 0.8f);
                    y += 36;
                }
                case "tcoins" -> { widget(g, x, y, w, 30, "TECH COINS", Ui.num(coins()) + " ✦", CYAN, coinsSub()); y += 34; }
                case "energy" -> { widget(g, x, y, w, 30, "ÉNERGIE PRODUITE", rf(d().getLong("produced")), AMBER, tierSub()); y += 34; }
                case "machines" -> { widget(g, x, y, w, 30, "MACHINES", d().getInt("active") + " en marche / " + d().getInt("machineCount"), LIME, null); y += 34; }
                case "contracts" -> { widget(g, x, y, w, 30, "CONTRATS", readyContracts() + " à récupérer", LIME, "Appli Contrats"); y += 34; }
                case "coins" -> { if (RebirthTech.plus()) { widget(g, x, y, w, 30, "PIÈCES REBIRTH+", Ui.num(me.getLong("coins")) + " ◎", 0xFFFFD34D, null); y += 34; } }
                case "level" -> { if (RebirthTech.plus()) { widget(g, x, y, w, 30, "NIVEAU", "Niveau " + me.getInt("level"), VIOLET, me.getInt("xp") + " / " + me.getInt("need") + " XP"); y += 34; } }
                default -> {}
            }
        }
        return y;
    }

    // ---------------------------------------------------------------- tablette : accueil
    private void homeTablet(GuiGraphics g, long now) {
        float t = style().getBoolean("anim") ? Ui.ease((now - homeOpened) / 240f) : 1f;
        int top = sy + 18;
        int ww = Math.min(170, sw / 2 - 20), wx = sx + sw - ww - 12;
        List<App> list = orderedApps();
        int per = Math.max(1, Math.min(list.size(), 6));
        int rows = (list.size() + per - 1) / per;
        int icon = Math.min(42, (sw - 40) / per - 22);
        int gap = (sw - per * icon) / (per + 1);
        int rowH = icon + 18;
        int iy0 = sy + sh - rows * rowH - 14;
        // horloge a gauche, autres widgets en colonne a droite, au-dessus du dock
        List<String> wl = OsStyle.strings(style(), "widgets");
        if (wl.contains("clock")) {
            Ui.text(g, font, rebirth.tech.client.GameClock.hhmm(), sx + 14, top, 0xFFFFFFFF, 2.6f);
            String who = Minecraft.getInstance().player == null ? "" : Minecraft.getInstance().player.getGameProfile().getName();
            Ui.text(g, font, "Bonjour " + who, sx + 15, top + 24, 0xFFD0D6E4, 0.8f);
        }
        drawWidgetsExceptClock(g, wx, top, ww, iy0 - 12);
        Ui.round(g, sx + 10, iy0 - 8, sw - 20, rows * rowH + 10, 12, 0x33FFFFFF);
        iconPos.clear();
        for (int i = 0; i < list.size(); i++) {
            App a = list.get(i);
            float d = Ui.back(Math.min(1, t * 1.4f - i * 0.08f));
            int x = sx + gap + (i % per) * (icon + gap), iy = iy0 + (i / per) * rowH;
            boolean drag = dragIcon != null && iconMoved && a.id.equals(dragIcon);
            if (drag) { x = mx - icon / 2; iy = my - icon / 2; } else iconPos.put(a.id, new int[]{x, iy, icon, icon + 12});
            boolean hv = hover(x, iy, icon, icon + 12);
            g.pose().pushPose();
            g.pose().translate(x + icon / 2f, iy + icon / 2f, drag ? 50 : 0);
            float s = Math.max(0.01f, d) * (hv || drag ? 1.07f : 1f);
            g.pose().scale(s, s, 1);
            if (hv) Ui.round(g, -icon / 2 - 2, -icon / 2 - 2, icon + 4, icon + 4, icon / 4 + 2, Ui.alpha(a.color, 0.35f));
            appIcon(g, a, -icon / 2, -icon / 2, icon);
            g.pose().popPose();
            float sc = Math.min(0.85f, (icon + gap - 4) / (float) Math.max(1, font.width(a.name)));
            if (!drag) Ui.text(g, font, a.name, x + icon / 2 - Math.round(font.width(a.name) * sc) / 2, iy + icon + 4, 0xFFFFFFFF, sc);
            if (a.id.equals("contrats") && readyContracts() > 0) badge(g, x + icon - 4, iy - 3, String.valueOf(readyContracts()));
        }
    }

    private void drawWidgetsExceptClock(GuiGraphics g, int x, int y, int w, int maxBottom) {
        CompoundTag st = style();
        List<String> l = OsStyle.strings(st, "widgets");
        l.remove("clock");
        CompoundTag copy = st.copy();
        copy.put("widgets", OsStyle.list(l));
        widgetsOverride = copy;
        try { widgets(g, x, y, w, maxBottom); } finally { widgetsOverride = null; }
    }

    private CompoundTag widgetsOverride = null;

    private List<App> installedApps() {
        List<App> l = new ArrayList<>();
        for (App a : allApps()) if (installed(a.id)) l.add(a);
        return l;
    }

    private List<App> orderedApps() {
        List<App> all = installedApps();
        List<String> ids = new ArrayList<>();
        for (App a : all) ids.add(a.id);
        List<App> out = new ArrayList<>();
        for (String id : OsStyle.order(style(), ids, true)) out.add(app(id));
        return out;
    }

    private void badge(GuiGraphics g, int x, int y, String s) {
        int w = Math.max(10, font.width(s) + 5);
        Ui.round(g, x - w / 2, y, w, 10, 5, PINK);
        g.drawCenteredString(font, s, x, y + 1, 0xFFFFFFFF);
    }

    private void widget(GuiGraphics g, int x, int y, int w, int h, String title, String value, int col, String sub) {
        Ui.round(g, x, y, w, h, 7, LIGHT ? 0xDDFFFFFF : 0xAA0E1220);
        Ui.outline(g, x, y, w, h, 7, Ui.alpha(col, 0.35f));
        Ui.round(g, x + 6, y + 6, 2, h - 12, 1, col);
        Ui.text(g, font, title, x + 13, y + 5, DIM, 0.7f);
        g.drawString(font, Ui.cut(font, value, w - 20), x + 13, y + 13, TXT, false);
        if (sub != null) Ui.text(g, font, Ui.cut(font, sub, Math.round((w - 20) / 0.65f)), x + 13, y + 23, Ui.alpha(col, 0.85f), 0.65f);
    }

    // ---------------------------------------------------------------- tablette : appli plein ecran
    private void appTablet(GuiGraphics g, long now) {
        Win w = tabletWin;
        App a = app(w.app);
        int hy = sy + 12;
        g.fill(sx, hy, sx + sw, hy + 18, LIGHT ? 0xEEFFFFFF : 0xAA0A0D16);
        g.fill(sx, hy + 18, sx + sw, hy + 19, Ui.alpha(a.color, 0.6f));
        boolean hv = hover(sx + 2, hy, 46, 18);
        g.drawString(font, "‹ Accueil", sx + 7, hy + 5, hv ? TXT : a.color, false);
        hit(sx + 2, hy, 50, 18, this::home);
        String title = w.view != null ? PlusApps.title(w.view) : a.name;
        appIcon(g, a, sx + sw / 2 - font.width(title) / 2 - 15, hy + 3, 12);
        g.drawString(font, title, sx + sw / 2 - font.width(title) / 2, hy + 5, TXT, false);
        content(g, now, w, sx + 8, hy + 24, sw - 16, sy + sh - 6 - (hy + 24));
    }

    // ---------------------------------------------------------------- PC : bureau + fenetres
    private void desktop(GuiGraphics g, long now) {
        int tb = 16;
        // icones du bureau (en colonnes, ordre personnalisable : glisser une icone sur une autre)
        List<App> list = orderedApps();
        int cellW = 52, isz = 22, cellH = isz + 18;
        int perCol = Math.max(1, (deskBottom() - sy - 8) / cellH);
        iconPos.clear();
        for (int i = 0; i < list.size(); i++) {
            App a = list.get(i);
            int ix = sx + 6 + (i / perCol) * cellW, iy = sy + 6 + (i % perCol) * cellH;
            boolean drag = dragIcon != null && iconMoved && a.id.equals(dragIcon);
            if (drag) continue;
            iconPos.put(a.id, new int[]{ix, iy, cellW - 4, cellH - 2});
            boolean hv = hover(ix, iy, cellW - 4, cellH - 2) && winAt(mx, my) == null;
            if (hv) Ui.round(g, ix, iy, cellW - 4, cellH - 2, 6, 0x33FFFFFF);
            appIcon(g, a, ix + (cellW - 4) / 2 - isz / 2, iy + 2, isz);
            float sc = Math.min(0.65f, (cellW - 6) / (float) Math.max(1, font.width(a.name)));
            int lw = Math.round(font.width(a.name) * sc);
            Ui.round(g, ix + (cellW - 4) / 2 - lw / 2 - 2, iy + isz + 3, lw + 4, Math.round(9 * sc) + 3, 3, 0x66000000);
            Ui.text(g, font, a.name, ix + (cellW - 4) / 2 - lw / 2, iy + isz + 5, 0xFFFFFFFF, sc);
            if (a.id.equals("contrats") && readyContracts() > 0) badge(g, ix + cellW - 12, iy, String.valueOf(readyContracts()));
        }
        // v4.1 : plus de widgets a droite sur le PC (ils cachaient des applis) ; l'heure reste dans la barre des taches
        if (wins.isEmpty()) {
            String tip = "Double-clic inutile : un clic sur une icône ouvre l'appli  •  ◆ = toutes les applis";
            Ui.text(g, font, Ui.cut(font, tip, Math.round((sw - 20) / 0.65f)), sx + sw / 2 - Math.min(sw - 20, Math.round(font.width(tip) * 0.65f)) / 2, deskBottom() - 11, 0xCCFFFFFF, 0.65f);
        }
        // fenetres (de l'arriere vers l'avant) : chaque fenetre sur sa propre couche de profondeur,
        // sinon le texte (dessine un peu "en avant") d'une fenetre du fond passe a travers celle de devant
        int layer = 0;
        for (Win w : new ArrayList<>(wins)) {
            if (w.min) continue;
            layer++;
            g.pose().pushPose();
            g.pose().translate(0, 0, Math.min(6000, layer * 300));
            window(g, now, w, w == top());
            g.pose().popPose();
        }

        // barre des taches (au-dessus de toutes les fenetres)
        g.pose().pushPose();
        g.pose().translate(0, 0, 6500);
        int ty = sy + sh - tb;
        g.fill(sx, ty, sx + sw, sy + sh, LIGHT ? 0xF0F3F5F9 : 0xEE0A0D16);
        g.fill(sx, ty, sx + sw, ty + 1, Ui.alpha(ACC, 0.45f));
        boolean hs = hover(sx + 2, ty + 2, 58, tb - 4);
        Ui.round(g, sx + 3, ty + 2, 56, tb - 4, 4, startMenu ? Ui.alpha(ACC, 0.45f) : hs ? Ui.alpha(ACC, 0.3f) : Ui.alpha(ACC, 0.15f));
        g.drawString(font, "◆ REBIRTH", sx + 7, ty + 4, ACC, false);
        hit(sx + 2, ty + 2, 58, tb - 4, () -> { startMenu = !startMenu; click(); });
        int bx = sx + 66;
        String clock = rebirth.tech.client.GameClock.hhmm() + " " + rebirth.tech.client.GameClock.icon();
        int right = sx + sw - 14 - font.width(clock) - font.width(Ui.num(coins())) - 18;
        Win topW = top();
        for (Win w : wins) {
            App a = app(w.app);
            String n = a.name;
            int bw = Math.min(90, Math.max(18, (right - bx) / Math.max(1, wins.size()) - 3));
            boolean on = w == topW;
            boolean hv = hover(bx, ty + 2, bw, tb - 4);
            Ui.round(g, bx, ty + 2, bw, tb - 4, 3, on ? Ui.alpha(a.color, 0.35f) : hv ? 0x33FFFFFF : 0x18FFFFFF);
            appIcon(g, a, bx + 2, ty + 2, 12);
            if (bw > 30) Ui.text(g, font, Ui.cut(font, n, Math.round((bw - 18) / 0.75f)), bx + 16, ty + 5, w.min ? DIM : TXT, 0.75f);
            if (on && !w.min) g.fill(bx + 4, ty + tb - 2, bx + bw - 4, ty + tb - 1, a.color);
            hit(bx, ty + 2, bw, tb - 4, () -> {
                if (w.min) { w.min = false; focus(w); }
                else if (w == top()) w.min = true;
                else focus(w);
                click();
            });
            bx += bw + 3;
        }
        g.drawString(font, clock, sx + sw - 6 - font.width(clock), ty + 4, TXT, false);
        coinPill(g, sx + sw - 12 - font.width(clock), ty + 3, false);

        if (startMenu) startMenu(g, ty);
        // icone qu'on deplace, par-dessus tout
        if (dragIcon != null && iconMoved) {
            App a = app(dragIcon);
            g.pose().pushPose();
            g.pose().translate(0, 0, 400);
            appIcon(g, a, mx - 11, my - 11, 22);
            g.pose().popPose();
        }
        g.pose().popPose();
    }

    private void startMenu(GuiGraphics g, int ty) {
        // clic en dehors du menu = fermer
        hit(sx, sy, sw, sh, () -> startMenu = false);
        List<App> list = installedApps();
        int cols = 2, iw = 112, rh = 16;
        int mw = cols * iw + 12, mh = ((list.size() + cols - 1) / cols) * rh + 26;
        int x = sx + 3, y = ty - mh - 2;
        g.pose().pushPose();
        g.pose().translate(0, 0, 150);
        Ui.round(g, x + 2, y + 3, mw, mh, 7, 0x66000000);
        Ui.round(g, x, y, mw, mh, 7, LIGHT ? 0xF8FFFFFF : 0xF20B0E17);
        Ui.outline(g, x, y, mw, mh, 7, Ui.alpha(ACC, 0.5f));
        g.drawString(font, "Toutes les applis", x + 8, y + 6, TXT, false);
        hit(x, y, mw, mh, () -> {});
        for (int i = 0; i < list.size(); i++) {
            App a = list.get(i);
            int ix = x + 6 + (i % cols) * iw, iy = y + 20 + (i / cols) * rh;
            boolean hv = hover(ix, iy, iw - 4, rh - 2);
            if (hv) Ui.round(g, ix, iy, iw - 4, rh - 2, 4, Ui.alpha(a.color, 0.25f));
            appIcon(g, a, ix + 2, iy + 1, 12);
            g.drawString(font, Ui.cut(font, a.name, iw - 24), ix + 18, iy + 3, TXT, false);
            hit(ix, iy, iw - 4, rh - 2, () -> openApp(a.id));
        }
        g.pose().popPose();
    }

    private void window(GuiGraphics g, long now, Win w, boolean active) {
        App a = app(w.app);
        float t = style().getBoolean("anim") ? Ui.ease((now - w.opened) / 180f) : 1f;
        int ww = Math.round(w.w * (0.94f + 0.06f * t)), wh = Math.round(w.h * (0.94f + 0.06f * t));
        int wx = w.x + (w.w - ww) / 2, wy = w.y + (w.h - wh) / 2;
        // tout ce qui est sous la fenetre ne doit pas recevoir le clic
        hit(w.x, w.y, w.w, w.h, () -> {});
        Ui.round(g, wx + 3, wy + 4, ww, wh, 6, 0x66000000);
        Ui.round(g, wx - 1, wy - 1, ww + 2, wh + 2, 6, Ui.alpha(active ? a.color : LINE, active ? 0.6f : 1f));
        Ui.round(g, wx, wy, ww, wh, 5, LIGHT ? 0xFFF7F8FB : 0xF20B0E17);
        // barre de titre
        Ui.gradient(g, wx, wy, ww, 16, 5, LIGHT ? 0xFFFFFFFF : 0xFF161C2B, LIGHT ? 0xFFEEF0F5 : 0xFF10141F);
        g.fill(wx, wy + 15, wx + ww, wy + 16, LINE);
        appIcon(g, a, wx + 4, wy + 2, 12);
        String title = w.view != null ? PlusApps.title(w.view) : a.name;
        g.drawString(font, Ui.cut(font, title, ww - 80), wx + 20, wy + 4, active ? TXT : DIM, false);
        int bxx = wx + ww - 18;
        titleButton(g, bxx, wy + 2, "✕", 0xFFE5484D, () -> close(w));
        titleButton(g, bxx - 16, wy + 2, w.max ? "❐" : "□", 0x44FFFFFF, () -> toggleMax(w));
        titleButton(g, bxx - 32, wy + 2, "—", 0x44FFFFFF, () -> { w.min = true; click(); });
        if (t < 0.99f) return;
        content(g, now, w, wx + 6, wy + 20, ww - 12, wh - 26);
        // poignee de redimensionnement
        if (!w.max) {
            int rc = hover(wx + ww - 8, wy + wh - 8, 8, 8) ? ACC : FAINT;
            for (int i = 0; i < 3; i++) g.fill(wx + ww - 3 - i * 2, wy + wh - 3, wx + ww - 2 - i * 2, wy + wh - 2, rc);
            g.fill(wx + ww - 3, wy + wh - 7, wx + ww - 2, wy + wh - 3, rc);
        }
    }

    private void titleButton(GuiGraphics g, int x, int y, String s, int hoverCol, Runnable r) {
        boolean hv = hover(x, y, 14, 12);
        Ui.round(g, x, y, 14, 12, 3, hv ? hoverCol : (LIGHT ? 0x14000000 : 0x22FFFFFF));
        g.drawCenteredString(font, s, x + 7, y + 2, hv && hoverCol == 0xFFE5484D ? 0xFFFFFFFF : TXT);
        hit(x, y, 14, 12, () -> r.run());
    }

    // ------------------------------------------------------------------ contenu d'une fenetre
    /** applis ajoutees par un autre module (Bourse...) */
    public interface ExtraRender { void render(OsScreen s, GuiGraphics g, int x, int y, int w, int h); }
    public static final Map<String, ExtraRender> EXTRA_RENDER = new HashMap<>();

    private void content(GuiGraphics g, long now, Win w, int x, int y, int wdt, int hgt) {
        g.enableScissor(x, y, x + wdt, y + hgt);
        try {
            if (w.view != null) {
                // les clics de cette zone vont a l'appli du telephone
                hit(x, y, wdt, hgt, () -> PlusApps.click(w.view, clickX, clickY, 0));
                PlusApps.render(w.view, g, x, y, wdt, hgt, mx, my);
                return;
            }
            if (w.guide != null) {
                hit(x, y, wdt, hgt, () -> w.guide.mouseClicked(clickX, clickY, 0));
                w.guide.render(g, font, x, y, wdt, hgt, mx, my);
                return;
            }
            if (OsClient.lastSync == 0) {
                String s = "Connexion au serveur…";
                Ui.text(g, font, s, x + wdt / 2 - Math.round(font.width(s) * 0.9f) / 2, y + hgt / 2 - 4, DIM, 0.9f);
                return;
            }
            // on "lie" la fenetre : les applis pro lisent ces champs
            app = w.app; scroll = w.scroll; maxScroll = w.maxScroll; filter = w.filter; cat = w.cat; appOpened = w.opened;
            cx = x; cy = y; cw = wdt; ch = hgt;
            float t = style().getBoolean("anim") ? Ui.ease((now - appOpened) / 220f) : 1f;
            g.pose().pushPose();
            g.pose().translate((1 - t) * 14, 0, 0);
            switch (w.app) {
                case "usine" -> usine(g, now);
                case "recherche" -> recherche(g, now);
                case "contrats" -> contrats(g, now);
                case "boutique" -> boutique(g, now);
                case "jeux" -> jeux(g, now);
                default -> { ExtraRender e = EXTRA_RENDER.get(w.app); if (e != null) e.render(this, g, x, y, wdt, hgt); }
            }
            g.pose().popPose();
            w.scroll = scroll; w.maxScroll = maxScroll; w.filter = filter; w.cat = cat;
        } finally {
            g.disableScissor();
        }
    }

    /** outil de captures (developpement) : ouvre une appli, une page du guide, en grand ou non */
    public void shotOpen(String id, String guidePage, boolean max) {
        openApp(id);
        Win w = pc ? top() : tabletWin;
        if (w == null) return;
        if (guidePage != null && w.guide != null) w.guide.open(guidePage);
        if (pc && max && !w.max) toggleMax(w);
    }

    public Object shotView(String id) {
        for (Win w : wins) if (w.app.equals(id)) return w.view;
        return tabletWin != null && tabletWin.app.equals(id) ? tabletWin.view : null;
    }

    /** pour les applis EXTRA : souris, defilement et clics */
    public int mouseX() { return mx; }
    public int mouseY() { return my; }
    public void addHit(int x, int y, int w, int h, Runnable r) { hit(x, y, w, h, r); }
    public Font font() { return font; }

    // ================================================================== USINE
    private void usine(GuiGraphics g, long now) {
        CompoundTag d = d();
        int n = 4, gap = 5, kw = (cw - gap * (n - 1)) / n, kh = 34;
        long stored = d.getLong("stored"), cap = Math.max(1, d.getLong("capacity"));
        kpi(g, cx, cy, kw, kh, "STOCK", rf(stored), AMBER, stored / (float) cap);
        kpi(g, cx + (kw + gap), cy, kw, kh, "PRODUCTION", rf(d.getLong("produced")), PINK, -1);
        int count = Math.max(1, d.getInt("machineCount"));
        kpi(g, cx + 2 * (kw + gap), cy, kw, kh, "EN MARCHE", d.getInt("active") + " / " + d.getInt("machineCount"), LIME, d.getInt("active") / (float) count);
        kpi(g, cx + 3 * (kw + gap), cy, kw, kh, "TECH COINS", Ui.num(coins()), CYAN, -1);

        int y = cy + kh + 6;
        String[][] f = {{"all", "Toutes"}, {"run", "En marche"}, {"idle", "À l'arrêt"}, {"bad", "Problèmes"}};
        int fx = cx;
        for (String[] fi : f) {
            int w = font.width(fi[1]) + 12;
            chip(g, fx, y, w, fi[1], filter.equals(fi[0]), () -> { filter = fi[0]; scroll = 0; click(); });
            fx += w + 4;
        }
        y += 16;
        // en-tete du tableau
        boolean wide = cw >= 430;
        int c1 = cx + 22, c2 = cx + Math.round(cw * 0.42f), c3 = cx + Math.round(cw * (wide ? 0.64f : 0.5f)), c4 = cx + cw - 64;
        g.fill(cx, y, cx + cw, y + 12, CARD2);
        Ui.text(g, font, "MACHINE", c1, y + 3, FAINT, 0.7f);
        if (wide) Ui.text(g, font, "POSITION", c2, y + 3, FAINT, 0.7f);
        Ui.text(g, font, "STATUT", c3, y + 3, FAINT, 0.7f);
        Ui.text(g, font, "ÉNERGIE", c4, y + 3, FAINT, 0.7f);
        y += 13;
        int top = y, bottom = cy + ch;
        List<CompoundTag> rows = new ArrayList<>();
        ListTag ml = d.getList("machines", Tag.TAG_COMPOUND);
        for (int i = 0; i < ml.size(); i++) {
            CompoundTag m = ml.getCompound(i);
            int s = m.getInt("s");
            boolean run = s == 2, unloaded = s == -1, bad = !run && !unloaded && s >= 3 && s != 7;
            boolean keep = switch (filter) { case "run" -> run; case "idle" -> !run && !bad; case "bad" -> bad; default -> true; };
            if (keep) rows.add(m);
        }
        if (rows.isEmpty()) {
            String msg = ml.isEmpty() ? "Aucune machine posée pour l'instant." : "Aucune machine dans ce filtre.";
            Ui.text(g, font, msg, cx + 6, top + 8, DIM, 0.85f);
            maxScroll = 0;
            return;
        }
        int rh = 16;
        g.enableScissor(cx, top, cx + cw, bottom);
        int ry = top - scroll;
        for (int i = 0; i < rows.size(); i++, ry += rh) {
            if (ry + rh < top || ry > bottom) continue;
            CompoundTag m = rows.get(i);
            int s = m.getInt("s");
            boolean hv = hover(cx, ry, cw, rh) && my >= top && my < bottom;
            g.fill(cx, ry, cx + cw, ry + rh - 1, hv ? CARD2 : (i % 2 == 0 ? ROW_A : ROW_B));
            String id = m.getString("id");
            item(g, "rebirthtech:" + id, cx + 3, ry + 1, 0.85f);
            String name = Component.translatable("block.rebirthtech." + id).getString();
            g.drawString(font, Ui.cut(font, name, (wide ? c2 : c3) - c1 - 6), c1, ry + 4, TXT, false);
            String pos = m.getString("p") + (m.getString("d").equals("overworld") ? "" : "  (" + m.getString("d") + ")");
            if (wide) Ui.text(g, font, Ui.cut(font, pos, Math.round((c3 - c2 - 6) / 0.75f)), c2, ry + 5, DIM, 0.75f);
            String st = s == -1 ? "Zone non chargée" : MachineScreen.status(s);
            int sc = s == -1 ? FAINT : MachineScreen.statusColor(s);
            Ui.round(g, c3, ry + 6, 4, 4, 2, sc);
            Ui.text(g, font, Ui.cut(font, st, Math.round((c4 - c3 - 12) / 0.75f)), c3 + 7, ry + 5, sc, 0.75f);
            int e = m.getInt("e");
            if (e >= 0) {
                int bw = 40;
                Ui.round(g, c4, ry + 6, bw, 4, 2, TRACK);
                if (e > 0) Ui.round(g, c4, ry + 6, Math.max(2, bw * e / 100), 4, 2, e > 60 ? LIME : e > 20 ? AMBER : RED);
                Ui.text(g, font, e + "%", c4 + bw + 4, ry + 5, DIM, 0.7f);
            } else Ui.text(g, font, "—", c4, ry + 5, FAINT, 0.75f);
        }
        g.disableScissor();
        scrollbar(g, rows.size() * rh, top, bottom);
    }

    private void kpi(GuiGraphics g, int x, int y, int w, int h, String label, String value, int col, float bar) {
        Ui.round(g, x, y, w, h, 6, CARD);
        Ui.outline(g, x, y, w, h, 6, LINE);
        g.fill(x + 6, y, x + w - 6, y + 1, Ui.alpha(col, 0.9f));
        Ui.text(g, font, Ui.cut(font, label, Math.round((w - 12) / 0.62f)), x + 6, y + 5, DIM, 0.62f);
        float vs = font.width(value) > w - 12 ? 0.8f : 1f;
        Ui.text(g, font, Ui.cut(font, value, Math.round((w - 12) / vs)), x + 6, y + 14, TXT, vs);
        if (bar >= 0) {
            Ui.round(g, x + 6, y + h - 7, w - 12, 3, 1, TRACK);
            Ui.round(g, x + 6, y + h - 7, Math.max(2, Math.round((w - 12) * Math.min(1, bar))), 3, 1, col);
        }
    }

    // ================================================================== RECHERCHE
    private void recherche(GuiGraphics g, long now) {
        CompoundTag d = d();
        int half = cw * 5 / 11;
        // carte des points
        Ui.gradient(g, cx, cy, half, 70, 8, 0xFF2A1F5C, 0xFF120E2A);
        Ui.outline(g, cx, cy, half, 70, 8, 0x55A78BFA);
        Ui.text(g, font, "POINTS DE RECHERCHE", cx + 8, cy + 7, 0xFFC4B5FD, 0.7f);
        Ui.text(g, font, String.format(Locale.FRANCE, "%.1f", ClientResearch.points), cx + 8, cy + 17, 0xFFFFFFFF, 2.2f);
        int un = ClientResearch.done.size(), tot = Research.NODES.size();
        Ui.text(g, font, un + " / " + tot + " recherches terminées", cx + 8, cy + 42, 0xFFC4B5FD, 0.75f);
        Ui.round(g, cx + 8, cy + 53, half - 16, 5, 2, 0x55000000);
        Ui.round(g, cx + 8, cy + 53, Math.max(3, (half - 16) * un / Math.max(1, tot)), 5, 2, VIOLET);
        int by = cy + 76;
        button(g, cx, by, half, 18, "✦  Ouvrir l'arbre", VIOLET, () -> openApp("recherche_arbre"));
        Ui.text(g, font, "Astuce : la touche K ouvre aussi l'arbre.", cx + 2, by + 24, FAINT, 0.7f);
        Ui.text(g, font, "Chaque recherche terminée rapporte", cx + 2, by + 36, DIM, 0.7f);
        Ui.text(g, font, "des tech coins (coût ÷ 5, min. 5 ✦).", cx + 2, by + 45, CYAN, 0.7f);

        // recherches disponibles
        int lx = cx + half + 8, lw = cw - half - 8;
        g.drawString(font, "Disponibles maintenant", lx, cy, TXT, false);
        List<Research.Node> av = new ArrayList<>();
        for (Research.Node n : Research.NODES.values()) if (Research.available(n, ClientResearch.done)) av.add(n);
        av.sort(Comparator.comparingInt(Research.Node::cost));
        int top = cy + 12, bottom = cy + ch, rh = 26;
        if (av.isEmpty()) { Ui.text(g, font, "Tout est débloqué, bravo !", lx, top + 4, LIME, 0.85f); maxScroll = 0; return; }
        g.enableScissor(lx, top, lx + lw, bottom);
        int y = top - scroll;
        for (Research.Node n : av) {
            if (y + rh >= top && y <= bottom) {
                boolean ok = ClientResearch.points >= n.cost();
                boolean hv = hover(lx, y, lw, rh - 3) && my >= top && my < bottom;
                Ui.round(g, lx, y, lw, rh - 3, 6, hv ? CARD2 : CARD);
                Ui.round(g, lx, y + 4, 2, rh - 11, 1, n.color() | 0xFF000000);
                g.drawString(font, Ui.cut(font, n.name(), lw - 60), lx + 7, y + 3, TXT, false);
                Ui.text(g, font, Ui.cut(font, n.desc(), Math.round((lw - 14) / 0.65f)), lx + 7, y + 13, DIM, 0.65f);
                String c = n.cost() + " pts";
                g.drawString(font, c, lx + lw - 6 - font.width(c), y + 3, ok ? LIME : RED, false);
                if (y >= top && y + rh <= bottom) hit(lx, y, lw, rh - 3, () -> openApp("recherche_arbre"));
            }
            y += rh;
        }
        g.disableScissor();
        scrollbar(g, av.size() * rh, top, bottom, lx + lw - 2);
    }

    // ================================================================== CONTRATS
    private void contrats(GuiGraphics g, long now) {
        CompoundTag d = d();
        Ui.text(g, font, "Gagne des tech coins avec ton usine, sans rien vendre.", cx, cy, DIM, 0.8f);
        ListTag cl = d.getList("contracts", Tag.TAG_COMPOUND);
        int top = cy + 11, bottom = cy + ch, rh = 34;
        g.enableScissor(cx, top, cx + cw, bottom);
        int y = top - scroll;
        int bw = Math.max(80, Math.min(108, cw / 3)), right = cx + cw - 6;
        for (int i = 0; i < cl.size(); i++, y += rh + 4) {
            CompoundTag c = cl.getCompound(i);
            int target = Math.max(1, c.getInt("t")), prog = Math.min(c.getInt("p"), target);
            boolean done = prog >= target;
            float pulse = done ? 0.5f + 0.5f * (float) Math.sin(now / 220.0) : 0;
            Ui.round(g, cx, y, cw, rh, 7, done ? Ui.mix(CARD, 0xFF0E3B2A, 0.6f) : CARD);
            Ui.outline(g, cx, y, cw, rh, 7, done ? Ui.alpha(LIME, 0.5f + 0.4f * pulse) : LINE);
            Ui.round(g, cx + 5, y + 5, 24, 24, 6, BG1);
            item(g, "rebirthtech:" + c.getString("i"), cx + 9, y + 9, 1f);
            int tx = cx + 35, tw = right - bw - 8 - tx;
            String rw = "+" + c.getInt("r") + " ✦";
            g.drawString(font, rw, right - bw - 8 - font.width(rw), y + 5, CYAN, false);
            g.drawString(font, Ui.cut(font, c.getString("l"), tw - font.width(rw) - 6), tx, y + 5, TXT, false);
            String unit = c.getString("k").equals("energy") ? " k RF" : "";
            Ui.text(g, font, Ui.num(prog) + " / " + Ui.num(target) + unit, tx, y + 16, done ? LIME : DIM, 0.7f);
            Ui.round(g, tx, y + 25, tw, 4, 2, TRACK);
            Ui.round(g, tx, y + 25, Math.max(3, tw * prog / target), 4, 2, done ? LIME : CYAN);
            final int slot = i;
            boolean vis = y >= top && y + rh <= bottom;
            if (done) { if (vis) button(g, right - bw, y + 9, bw, 16, "✔ Récupérer", 0xFF16A34A, () -> act("claim", slot)); }
            else {
                boolean afford = coins() >= d.getInt("reroll");
                if (vis) button(g, right - bw, y + 9, bw, 16, "↻ Changer · " + d.getInt("reroll") + " ✦", afford ? BTN : BTN, () -> act("reroll", slot));
            }
        }
        // palier d'energie
        long next = d.getLong("nextTier"), prev = d.getLong("prevTier"), prod = d.getLong("produced");
        int py = y + 2;
        Ui.round(g, cx, py, cw, 34, 7, CARD);
        Ui.outline(g, cx, py, cw, 34, 7, LINE);
        g.blit(tex("app_usine"), cx + 5, py + 5, 24, 24, 0, 0, 32, 32, 32, 32);
        g.drawString(font, Ui.cut(font, "Paliers d'énergie — palier " + d.getInt("tier"), cw - 90), cx + 35, py + 5, TXT, false);
        if (next > 0) {
            float f = (prod - prev) / (float) Math.max(1, next - prev);
            int tw = cw - 35 - 8;
            Ui.text(g, font, rf(prod) + " / " + rf(next), cx + 35, py + 16, DIM, 0.7f);
            Ui.round(g, cx + 35, py + 25, tw, 4, 2, TRACK);
            Ui.round(g, cx + 35, py + 25, Math.max(3, Math.round(tw * Math.min(1, f))), 4, 2, AMBER);
            String rw = "+" + d.getInt("tierReward") + " ✦";
            g.drawString(font, rw, cx + cw - 8 - font.width(rw), py + 5, CYAN, false);
        } else Ui.text(g, font, "Tous les paliers sont atteints. Respect !", cx + 35, py + 18, LIME, 0.8f);
        g.disableScissor();
        scrollbar(g, cl.size() * (rh + 4) + 36, top, bottom);
    }

    // ================================================================== BOUTIQUE
    private void boutique(GuiGraphics g, long now) {
        CompoundTag d = d();
        // categories
        List<String> cats = new ArrayList<>(List.of("Tout"));
        ListTag sl = d.getList("shop", Tag.TAG_COMPOUND);
        for (int i = 0; i < sl.size(); i++) { String c = sl.getCompound(i).getString("c"); if (!cats.contains(c) && !c.equals("Jeux")) cats.add(c); }
        int fx = cx, fy = cy;
        for (String c : cats) {
            int w = font.width(c) + 12;
            if (fx + w > cx + cw) { fx = cx; fy += 16; }
            chip(g, fx, fy, w, c, cat.equals(c), () -> { cat = c; scroll = 0; click(); });
            fx += w + 4;
        }
        List<CompoundTag> items = new ArrayList<>();
        for (int i = 0; i < sl.size(); i++) { CompoundTag o = sl.getCompound(i); if (!o.getString("c").equals("Jeux") && (cat.equals("Tout") || o.getString("c").equals(cat))) items.add(o); }
        int top = fy + 18, bottom = cy + ch;
        int cols = Math.max(2, cw / 128), gap = 5;
        int iw = (cw - gap * (cols - 1)) / cols, ih = 58;
        g.enableScissor(cx, top, cx + cw, bottom);
        int rows = (items.size() + cols - 1) / cols;
        for (int i = 0; i < items.size(); i++) {
            CompoundTag o = items.get(i);
            int x = cx + (i % cols) * (iw + gap), y = top + (i / cols) * (ih + gap) - scroll;
            if (y + ih < top || y > bottom) continue;
            boolean hv = hover(x, y, iw, ih) && my >= top && my < bottom;
            int st = o.getInt("st"), price = o.getInt("pr");
            Ui.round(g, x, y, iw, ih, 7, hv ? CARD2 : CARD);
            Ui.outline(g, x, y, iw, ih, 7, hv ? Ui.alpha(AMBER, 0.6f) : LINE);
            // vignette
            Ui.round(g, x + 5, y + 5, 26, 26, 6, BG1);
            String ic = o.getString("ic");
            if (ic.startsWith("title:")) Ui.text(g, font, "♔", x + 11, y + 10, AMBER, 1.6f);
            else if (ic.startsWith("cosmetic:")) {
                for (int k = 0; k < 5; k++) {
                    double a = now / 380.0 + k * 1.2566;
                    int px = x + 18 + (int) Math.round(Math.cos(a) * 7), py2 = y + 18 + (int) Math.round(Math.sin(a * 1.3) * 7);
                    g.fill(px - 1, py2 - 1, px + 1, py2 + 1, ic.contains("aura") ? CYAN : PINK);
                }
            } else item(g, ic, x + 10, y + 10, 1f);
            g.drawString(font, Ui.cut(font, o.getString("n"), iw - 40), x + 35, y + 6, TXT, false);
            var dl = font.split(Component.literal(o.getString("ds")), Math.round((iw - 40) / 0.65f));
            for (int k = 0; k < Math.min(2, dl.size()); k++) {
                g.pose().pushPose();
                g.pose().translate(x + 35, y + 17 + k * 7, 0);
                g.pose().scale(0.65f, 0.65f, 1);
                g.drawString(font, dl.get(k), 0, 0, DIM, false);
                g.pose().popPose();
            }
            // prix + bouton
            String pr = Ui.num(price);
            int pw = font.width(pr) + 16;
            Ui.round(g, x + 5, y + ih - 18, pw, 13, 6, 0xFF0E2A33);
            boolean pcs = o.getBoolean("pc");
            if (pcs) g.drawString(font, "◎", x + 8, y + ih - 15, 0xFFFACC15, false);
            else g.blit(tex("coin"), x + 8, y + ih - 16, 9, 9, 0, 0, 32, 32, 32, 32);
            g.drawString(font, pr, x + 19, y + ih - 15, pcs ? 0xFFFACC15 : CYAN, false);
            long wallet = pcs ? PlusApps.me().getLong("coins") : coins();
            boolean afford = wallet >= price;
            int bw = iw - pw - 15, bx = x + iw - bw - 5;
            boolean vis = y >= top && y + ih <= bottom;
            if (st == 1) disabledButton(g, bx, y + ih - 18, bw, 13, "✔ Possédé", LIME);
            else if (st == 2) disabledButton(g, bx, y + ih - 18, bw, 13, "REBIRTH+ requis", FAINT);
            else if (vis) button(g, bx, y + ih - 18, bw, 13, afford ? "Acheter" : "Trop cher", afford ? 0xFFD97706 : BTN, () -> {
                if (wallet >= price) act("buy", o.getString("id")); else Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6f, 0.5f));
            });
        }
        g.disableScissor();
        scrollbar(g, rows * (ih + gap) - gap, top, bottom);
    }

    // ================================================================== STORE DE JEUX (PC)
    private void jeux(GuiGraphics g, long now) {
        if (playing != null) { gameView(g); return; }
        CompoundTag d = d();
        ListTag gl = d.getList("games", Tag.TAG_COMPOUND);
        Ui.text(g, font, Ui.cut(font, "Achète un jeu une fois, il est à toi pour toujours. Records envoyés au serveur.", Math.round(cw / 0.8f)), cx, cy, DIM, 0.8f);
        int top = cy + 12, bottom = cy + ch;
        int cols = Math.max(2, cw / 150), gap = 6;
        int iw = (cw - gap * (cols - 1)) / cols, ih = 64;
        g.enableScissor(cx, top, cx + cw, bottom);
        for (int i = 0; i < gl.size(); i++) {
            CompoundTag x = gl.getCompound(i);
            var info = rebirth.tech.games.GameInfo.get(x.getString("id"));
            if (info == null) continue;
            int px = cx + (i % cols) * (iw + gap), py = top + (i / cols) * (ih + gap) - scroll;
            if (py + ih < top || py > bottom) continue;
            boolean hv = hover(px, py, iw, ih) && my >= top && my < bottom;
            Ui.round(g, px, py, iw, ih, 7, hv ? CARD2 : CARD);
            Ui.outline(g, px, py, iw, ih, 7, hv ? Ui.alpha(info.color(), 0.7f) : LINE);
            Ui.gradient(g, px + 1, py + 1, iw - 2, 18, 6, Ui.mix(info.color(), 0xFF000000, 0.25f), Ui.mix(info.color(), 0xFF000000, 0.7f));
            g.drawString(font, info.name(), px + 7, py + 6, 0xFFFFFFFF, true);
            Ui.text(g, font, Ui.cut(font, info.desc(), Math.round((iw - 14) / 0.7f)), px + 7, py + 23, DIM, 0.7f);
            String rec = "Ton record : " + Ui.num(x.getInt("me")) + (x.getInt("best") > 0 ? "   •   Serveur : " + Ui.num(x.getInt("best")) + " (" + x.getString("bestN") + ")" : "");
            Ui.text(g, font, Ui.cut(font, rec, Math.round((iw - 14) / 0.65f)), px + 7, py + 32, Ui.alpha(info.color(), 0.9f), 0.65f);
            boolean vis = py >= top && py + ih <= bottom;
            if (x.getBoolean("own")) { if (vis) button(g, px + 7, py + ih - 20, iw - 14, 14, "\u25B6 Jouer", 0xFF16A34A, () -> startGame(info.id())); }
            else if (vis) {
                var off = rebirth.tech.logic.TechShop.OFFERS.get("game_" + info.id());
                int gp = off == null ? info.price() : off.price();
                boolean pcs = off != null && rebirth.tech.logic.TechShop.inCoins(off);
                long wal = pcs ? PlusApps.me().getLong("coins") : coins();
                boolean afford = wal >= gp;
                button(g, px + 7, py + ih - 20, iw - 14, 14, (afford ? "Acheter \u00b7 " : "Trop cher \u00b7 ") + gp + (pcs ? " ◎" : " \u2726"), afford ? 0xFFD97706 : BTN,
                        () -> { if (wal >= gp) act("buy", "game_" + info.id()); });
            }
        }
        g.disableScissor();
        scrollbar(g, ((gl.size() + cols - 1) / cols) * (ih + gap), top, bottom);
    }

    private void gameView(GuiGraphics g) {
        var info = rebirth.tech.games.GameInfo.get(playing.id);
        gk = Math.min(cw / 160f, (ch - 14) / 100f);
        gx = cx + (cw - 160 * gk) / 2f; gy = cy;
        g.fill((int) gx - 1, (int) gy - 1, (int) (gx + 160 * gk) + 1, (int) (gy + 100 * gk) + 1, Ui.alpha(info == null ? CYAN : info.color(), 0.6f));
        var p = new rebirth.tech.client.games.GuiPainter(g, gx, gy, gk);
        g.enableScissor((int) gx, (int) gy, (int) (gx + 160 * gk), (int) (gy + 100 * gk));
        try {
            playing.render(p, 0);
            if (playing.over) {
                p.rect(0, 30, 160, 40, 0xDD000000);
                p.center(playing.won ? "GAGN\u00c9 !" : "PARTIE TERMIN\u00c9E", 80, 34, playing.won ? LIME : PINK, 2.2f);
                p.center("Score : " + playing.score, 80, 48, TXT, 1.4f);
            }
            p.done();
        } finally {
            g.disableScissor();
        }
        int by = (int) (gy + 100 * gk) + 3;
        String help = playing.help() + "  \u2022  M : son " + (rebirth.tech.client.games.GameSounds.muted() ? "coup\u00e9" : "on") + "  \u2022  \u00c9chap : quitter";
        Ui.text(g, font, Ui.cut(font, help, Math.round((cw - (playing.over ? 136 : 0)) / 0.7f)), cx, by + 2, DIM, 0.7f);
        if (playing.over) {
            String id = playing.id;
            button(g, cx + cw - 128, by, 64, 11, "\u21BB Rejouer", 0xFF16A34A, () -> startGame(id));
            button(g, cx + cw - 60, by, 60, 11, "Retour", BTN, this::stopGame);
        }
    }

    // ------------------------------------------------------------------ petits composants
    private void chip(GuiGraphics g, int x, int y, int w, String label, boolean on, Runnable r) {
        boolean hv = hover(x, y, w, 13);
        Ui.round(g, x, y, w, 13, 6, on ? Ui.mix(ACC, 0xFF000000, 0.3f) : hv ? CARD2 : CARD);
        g.drawCenteredString(font, label, x + w / 2, y + 3, on ? 0xFFFFFFFF : DIM);
        hit(x, y, w, 13, r);
    }

    private void button(GuiGraphics g, int x, int y, int w, int h, String label, int col, Runnable r) {
        boolean hv = hover(x, y, w, h);
        Ui.round(g, x, y, w, h, Math.min(6, h / 2), hv ? Ui.mix(col, 0xFFFFFFFF, 0.15f) : col);
        g.drawCenteredString(font, Ui.cut(font, label, w - 6), x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF);
        hit(x, y, w, h, r);
    }

    private void disabledButton(GuiGraphics g, int x, int y, int w, int h, String label, int col) {
        Ui.round(g, x, y, w, h, Math.min(6, h / 2), CARD2);
        g.drawCenteredString(font, Ui.cut(font, label, w - 6), x + w / 2, y + (h - 8) / 2, col);
    }

    private void scrollbar(GuiGraphics g, int content, int top, int bottom) { scrollbar(g, content, top, bottom, cx + cw - 2); }

    private void scrollbar(GuiGraphics g, int content, int top, int bottom, int x) {
        int view = bottom - top;
        maxScroll = Math.max(0, content - view);
        if (scroll > maxScroll) scroll = maxScroll;
        if (maxScroll <= 0) return;
        int bar = Math.max(14, view * view / Math.max(1, content));
        int by = top + Math.round((view - bar) * (scroll / (float) maxScroll));
        Ui.round(g, x, by, 2, bar, 1, LIGHT ? 0x55000000 : 0x88FFFFFF);
    }

    private static final Map<String, ItemStack> STACKS = new HashMap<>();

    private void item(GuiGraphics g, String id, int x, int y, float scale) {
        ItemStack s = STACKS.computeIfAbsent(id, k -> {
            Item it = ForgeRegistries.ITEMS.getValue(new ResourceLocation(k));
            return it == null ? ItemStack.EMPTY : new ItemStack(it);
        });
        if (s.isEmpty()) return;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.renderItem(s, 0, 0);
        g.pose().popPose();
    }

    // ------------------------------------------------------------------ donnees
    /** defilement de la fenetre en cours de dessin (pour les applis EXTRA) */
    public int scroll() { return scroll; }

    public void scrollbarFor(GuiGraphics g, int content, int top, int bottom) { scrollbar(g, content, top, bottom); }


    private static CompoundTag d() { return OsClient.data; }

    private static long coins() { return OsClient.data.getLong("coins"); }

    private static int readyContracts() {
        int n = 0;
        ListTag cl = OsClient.data.getList("contracts", Tag.TAG_COMPOUND);
        for (int i = 0; i < cl.size(); i++) if (cl.getCompound(i).getInt("p") >= cl.getCompound(i).getInt("t")) n++;
        return n;
    }

    private static String coinsSub() {
        int r = readyContracts();
        return r > 0 ? r + " contrat(s) à récupérer !" : "Gagnés au total : " + Ui.num(OsClient.data.getLong("earned"));
    }

    private static String tierSub() {
        long next = OsClient.data.getLong("nextTier");
        return next > 0 ? "Prochain palier : " + rf(next) + " (+" + OsClient.data.getInt("tierReward") + " ✦)" : "Tous les paliers atteints";
    }


    private void act(String action, Object arg) {
        CompoundTag t = new CompoundTag();
        if (arg instanceof Integer i) t.putInt("slot", i);
        else t.putString("id", String.valueOf(arg));
        OsClient.send(action, t);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(
                action.equals("buy") ? SoundEvents.EXPERIENCE_ORB_PICKUP : action.equals("claim") ? SoundEvents.PLAYER_LEVELUP : SoundEvents.UI_BUTTON_CLICK.value(),
                action.equals("claim") ? 1.6f : 1.2f, 0.35f));
    }

    public static String rf(long v) {
        if (v >= 1_000_000_000L) return String.format(Locale.FRANCE, "%.2f G RF", v / 1e9);
        if (v >= 1_000_000L) return String.format(Locale.FRANCE, "%.2f M RF", v / 1e6);
        if (v >= 10_000L) return String.format(Locale.FRANCE, "%.1f k RF", v / 1e3);
        return Ui.num(v) + " RF";
    }
}
