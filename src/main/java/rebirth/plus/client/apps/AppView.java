package rebirth.plus.client.apps;

import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import rebirth.plus.Catalog;
import rebirth.plus.Styles;
import rebirth.plus.client.*;

import java.nio.file.Path;
import java.util.*;

/**
 * Les applis du telephone REBIRTH+, dessinees dans n'importe quel rectangle :
 * le telephone (petit ecran) ou une fenetre du PC REBIRTH (grand ecran, mise en page large).
 * Chaque fenetre a sa propre AppView (son appli, sa conversation, son defilement...).
 */
public class AppView {
    public record App(String id, String name, String icon, int color) {}

    public static final App[] APPS = {
            new App("msgs", "Messages", "✉", 0xFF34C759),
            new App("map", "Carte", "⌖", 0xFF0A84FF),
            new App("profile", "Profil", "☺", 0xFFAF52DE),
            new App("goals", "Objectifs", "🏆", 0xFFFFB800),
            new App("events", "Events", "⚑", 0xFFFF9F0A),
            new App("lb", "Classement", "♔", 0xFFFFCC00),
            new App("bank", "Banque", "◎", 0xFF30B47A),
            new App("radio", "Radio", "♫", 0xFFFF375F),
            new App("photo", "Photo", "◉", 0xFFF97316),
            new App("wardrobe", "Garde-robe", "✦", 0xFFFF6FB5),
            new App("cosmetics", "Cosmétiques", "♛", 0xFFDB2777),
            new App("phone", "Téléphone", "✆", 0xFF30D158),
            new App("visio", "Visio", "▶", 0xFFFF375F),
            new App("notes", "Notes", "✎", 0xFFFFD60A),
            new App("market", "Leboncoin", "⚑", 0xFFFF6E14),
            new App("garage", "Garage", "✈", 0xFF0EA5E9),
            new App("meteo", "Météo", "☀", 0xFF38BDF8),
            new App("courses", "Courses", "⚑", 0xFF22C55E),
            new App("social", "Rézo", "✎", 0xFF1DA1F2),
            new App("bourse", "Bourse", "▲", 0xFF34D399),
            new App("explo", "Explo", "✧", 0xFF3B82F6),
            new App("nature", "Nature", "❀", 0xFF22C55E),
            new App("style", "Personnaliser", "✎", 0xFF5E5CE6),
            new App("shop", "Boutique", "◎", 0xFF7C3AED),
            new App("contest", "Concours", "♛", 0xFFF59E0B),
            new App("shop_deco", "Boutique Déco", "⌂", 0xFFB45309),
            new App("materiaux", "Matériaux", "▦", 0xFF0F766E),
            new App("store", "Store", "⬇", 0xFF2563EB),
            new App("settings", "Réglages", "⚙", 0xFF8E8E93),
    };

    /** applis ajoutees par d'autres mods REBIRTH (ex. Bourse) : id -> rendu */
    public interface Extra { void render(AppView v, GuiGraphics g); }
    public static final Map<String, App> EXTRA_APPS = new LinkedHashMap<>();
    public static final Map<String, Extra> EXTRA = new HashMap<>();

    static {
        for (App a : APPS) Styles.APPS.get("phone").put(a.id(), a.name());
    }

    /** applis du telephone admin */
    public static final App[] ADMIN_APPS = {
            new App("a_events", "Îles d'events", "⚑", 0xFFFF9F0A),
            new App("a_players", "Joueurs", "☺", 0xFF0A84FF),
            new App("a_give", "Donner", "✚", 0xFF30B47A),
            new App("a_bourse", "Bourse admin", "▲", 0xFF34D399),
            new App("a_server", "Serveur", "⚙", 0xFF8E8E93),
            new App("a_mod", "Modération", "⚐", 0xFFFF375F),
            new App("a_log", "Journal", "☰", 0xFFFFCC00),
            new App("a_music", "Musiques", "♫", 0xFFFF375F),
    };

    /** applis du PC seulement (pas sur le telephone) */
    public static final App[] PC_ONLY = {new App("paint", "Paint", "✐", 0xFFE11D48), new App("casino", "Casino", "♦", 0xFFB91C1C)};

    /** applis "pro" de REBIRTH+ (tablette et PC) */
    public static final App[] PRO = {new App("metier", "Métier", "★", 0xFFF59E0B), new App("shop_explo", "Boutique Explo", "✧", 0xFF2563EB), new App("shop_nature", "Boutique Nature", "❀", 0xFF16A34A)};

    /** ouvre une autre appli de l'appareil (rempli par la tablette / le PC) */
    public java.util.function.Consumer<String> opener = null;

    public static App app(String id) {
        for (App a : APPS) if (a.id.equals(id)) return a;
        for (App a : PC_ONLY) if (a.id.equals(id)) return a;
        for (App a : PRO) if (a.id.equals(id)) return a;
        for (App a : ADMIN_APPS) if (a.id.equals(id)) return a;
        App e = EXTRA_APPS.get(id);
        return e != null ? e : APPS[0];
    }

    public static List<App> all() {
        List<App> l = new ArrayList<>(Arrays.asList(APPS));
        l.addAll(EXTRA_APPS.values());
        return l;
    }

    private record Hit(int x, int y, int w, int h, Runnable run) {}

    /** appareil qui affiche (phone, tablet, pc) : decide du style utilise */
    public final String device;
    public String app;
    public String conv = null, tab = "", styleDev;
    public int scroll = 0, maxScroll = 0;
    private int payTarget = 0;
    private long appOpened = System.currentTimeMillis();
    /** en 4G, l'appli "charge" jusqu'a ce moment */
    public long loadingUntil = 0;
    private final List<Hit> hits = new ArrayList<>();
    public int mouseX, mouseY;
    public Font font;
    private EditBox box;
    private String boxKind = "";
    private List<Path> localFiles = null;
    // Photo / Rezo / Paint
    public String photoView = null, socTab = "feed", socPost = null, socProfile = null, composePhoto = "", printSize = "2x1";
    public boolean composing = false, picking = false;
    public Object paint;
    public boolean admin = false;
    public String curSel = "tech", selPlayer = null, giveKind = "coins", giveId = "", islandSel = null;

    // palette (sombre ou claire selon le style)
    public int BG, CARD, CARD2, TXT, DIM, FAINT, LINE, ACC;
    public boolean light, wide;
    // zone de contenu
    public int cx, cy, cw, ch;
    public int ox, oy, ow, oh;

    public AppView(String device, String app) {
        this.device = device;
        this.styleDev = device;
        open(app);
    }

    // ------------------------------------------------------------------ navigation
    public void open(String id) {
        app = id; conv = null; tab = ""; scroll = 0; payTarget = 0;
        appOpened = System.currentTimeMillis();
        rebirth.plus.client.WearClient.preview = null;
        { CompoundTag ao = new CompoundTag(); ao.putString("app", id); ClientHooks.action("app_open", ao); }
        switch (id) {
            case "goals" -> ClientHooks.action("sync", "what", "goals");
            case "msgs" -> ClientHooks.action("sync", "what", "inbox");
            case "profile", "wardrobe", "settings" -> ClientHooks.action("sync", "what", "me");
            case "style" -> { ClientHooks.action("sync", "what", "me"); ClientHooks.action("wp_list", new CompoundTag()); localFiles = null; }
            case "events" -> ClientHooks.action("sync", "what", "events");
            case "lb" -> { tab = "level"; ClientHooks.action("sync", "what", "lb"); }
            case "bank" -> ClientHooks.action("sync", "what", "bank");
            case "radio" -> ClientHooks.action("sync", "what", "radio");
            case "map" -> { MapTex.update(true); ClientHooks.action("explo_sync", new CompoundTag()); ClientHooks.action("sync", "what", "events"); }
            case "photo", "paint" -> ClientHooks.action("photo_list", new CompoundTag());
            case "bourse", "a_bourse" -> { ClientHooks.action("bourse_sync", new CompoundTag()); if (id.startsWith("a_")) ClientHooks.action("adm_sync", new CompoundTag()); }
            case "a_players", "a_give", "a_server", "a_mod", "a_events" -> { ClientHooks.action("adm_sync", new CompoundTag()); ClientHooks.action("contest_sync", new CompoundTag()); }
            case "a_log" -> ClientHooks.action("adm_log", new CompoundTag());
            case "net", "a_net" -> ClientHooks.action("net_sync", new CompoundTag());
            case "a_music" -> ClientHooks.action("sync", "what", "radio");
            case "metier" -> { ClientHooks.action("jobs_sync", new CompoundTag()); tab = "tech"; }
            case "contest" -> ClientHooks.action("contest_sync", new CompoundTag());
            case "market" -> { ClientHooks.action("mk_sync", new CompoundTag()); MarketApp.detail = null; }
            case "casino" -> { ClientHooks.action("cs_sync", new CompoundTag()); CasinoApp.game = ""; }
            case "meteo" -> ClientHooks.action("agenda_sync", new CompoundTag());
            case "courses" -> ClientHooks.action("race_sync", new CompoundTag());
            case "explo" -> { ClientHooks.action("explo_sync", new CompoundTag()); ClientHooks.action("exp_sync", new CompoundTag()); ClientHooks.action("skill_sync", new CompoundTag()); ClientHooks.action("ec_sync", new CompoundTag()); }
            case "nature" -> { ClientHooks.action("nature_sync", new CompoundTag()); ClientHooks.action("skill_sync", new CompoundTag()); }
            case "shop_explo", "shop_nature", "shop", "shop_deco" -> ClientHooks.action("shop_sync", new CompoundTag());
            case "social" -> { ClientHooks.action("soc_sync", new CompoundTag()); ClientHooks.action("photo_list", new CompoundTag()); }
            default -> {}
        }
        if (id.equals("wardrobe")) tab = "head";
    }

    /** retour en arriere a l'interieur de l'appli ; false s'il faut quitter l'appli */
    public boolean back() {
        if (app.equals("msgs") && conv != null && !wide) { conv = null; scroll = 0; click(); return true; }
        if (app.equals("photo") && photoView != null) { photoView = null; click(); return true; }
        if (app.equals("a_events") && islandSel != null) { islandSel = null; scroll = 0; click(); return true; }
        if (app.equals("social") && (socPost != null || socProfile != null || composing)) { socPost = null; socProfile = null; composing = false; picking = false; scroll = 0; click(); return true; }
        return false;
    }

    public String title() { return app.equals("msgs") && conv != null && !wide ? (GROUP.equals(conv) ? "# Serveur" : conv) : app(app).name(); }

    public int color() { return app(app).color(); }

    public void click() {
        if (ClientStyle.sounds(device) && Settings.sounds)
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.6f, 0.25f));
    }

    /** icone ronde de l'appli (utilisee par le telephone et le bureau du PC) */
    public static void icon(GuiGraphics g, Font font, App a, int x, int y, int size) {
        Draw.roundGradient(g, x, y, size, size, Math.max(3, size / 4), Draw.mix(a.color(), 0xFFFFFFFF, 0.2f), Draw.mix(a.color(), 0xFF000000, 0.25f));
        float s = size / 21f;
        Draw.centered(g, font, a.icon(), x + size / 2, y + size / 2 - Math.round(4 * s), 0xFFFFFFFF, s, true);
    }

    // ------------------------------------------------------------------ entrees
    public boolean mouseClicked(double mx, double my, int button) {
        if (noteBox != null && noteBox.visible) {
            boolean in = mx >= noteBox.getX() && my >= noteBox.getY() && mx < noteBox.getX() + noteBox.getWidth() && my < noteBox.getY() + noteBox.getHeight();
            noteBox.setFocused(in);
            if (in) { noteBox.mouseClicked(mx, my, button); return true; }
        }
        if (box != null && box.visible) {
            boolean in = mx >= box.getX() - 4 && my >= box.getY() - 4 && mx < box.getX() + box.getWidth() + 4 && my < box.getY() + box.getHeight() + 4;
            box.setFocused(in);
            if (in) { box.mouseClicked(mx, my, button); return true; }
        }
        if (button != 0) return false;
        if (app.equals("paint") && PaintApp.press(this, mx, my)) return true;
        if (mapPress(mx, my)) return true;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (mx >= h.x && my >= h.y && mx < h.x + h.w && my < h.y + h.h) { h.run.run(); return true; }
        }
        return false;
    }

    public boolean mouseDragged(double mx, double my, int b) {
        if (app.equals("paint")) return PaintApp.drag(this, mx, my);
        if (mapDrag(mx, my)) return true;
        return false;
    }

    public boolean mouseReleased(double mx, double my, int b) {
        if (app.equals("paint")) return PaintApp.release(this, mx, my);
        if (mapRelease(mx, my)) return true;
        return false;
    }

    public boolean mouseScrolled(double mx, double my, double delta) {
        if (noteBox != null && noteBox.visible && noteBox.isMouseOver(mx, my)) return noteBox.mouseScrolled(mx, my, delta);
        if (mx < ox || my < oy || mx >= ox + ow || my >= oy + oh) return false;
        scroll = Math.max(0, Math.min(maxScroll, scroll - (int) (delta * 18)));
        return true;
    }

    /** true si la touche a ete prise (champ de texte actif) */
    public boolean keyPressed(int key, int scan, int mods) {
        if (noteBox != null && noteBox.visible && noteBox.isFocused()) {
            if (key == 256) { noteBox.setFocused(false); return true; }
            noteBox.keyPressed(key, scan, mods);
            return true;
        }
        if (box != null && box.isFocused()) {
            if (key == 257 || key == 335) { submit(); return true; }
            if (key == 256) { box.setFocused(false); return true; }
            box.keyPressed(key, scan, mods);
            return true;
        }
        return false;
    }

    public boolean charTyped(char c, int mods) {
        if (noteBox != null && noteBox.visible && noteBox.isFocused()) { noteBox.charTyped(c, mods); return true; }
        if (box != null && box.isFocused()) { box.charTyped(c, mods); return true; }
        return false;
    }

    public boolean typing() { return (box != null && box.isFocused()) || (noteBox != null && noteBox.visible && noteBox.isFocused()); }

    private void submit() {
        if (box == null) return;
        Runnable r = submits.get(boxKind);
        if (r != null && !boxKind.equals("msg") && !boxKind.equals("bank")) { r.run(); return; }
        String v = box.getValue().trim();
        if (v.isEmpty()) return;
        if (boxKind.equals("msg") && conv != null) {
            CompoundTag t = new CompoundTag();
            t.putString("to", conv); t.putString("text", v);
            ClientHooks.action("msg", t);
            box.setValue("");
            scroll = 0;
            if (Settings.sounds) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), 2f, 0.4f));
        } else if (boxKind.equals("bank")) {
            List<String> names = ClientState.strings(ClientState.bank, "names");
            if (names.isEmpty()) return;
            CompoundTag t = new CompoundTag();
            t.putString("to", names.get(Math.floorMod(payTarget, names.size())));
            try { t.putLong("amount", Long.parseLong(v)); } catch (NumberFormatException e) { return; }
            ClientHooks.action("pay", t);
            box.setValue("");
        }
    }

    private final Map<String, Runnable> submits = new HashMap<>();

    private EditBox box(String kind, int x, int y, int w) {
        return box(kind, x, y, w, kind.equals("msg") ? 200 : 9, kind.equals("msg") ? "Message…" : "Montant", null);
    }

    /** champ de texte de l'appli (un seul a la fois) ; submit = action de la touche Entree */
    public EditBox box(String kind, int x, int y, int w, int max, String hint, Runnable submit) {
        if (box == null || !boxKind.equals(kind)) {
            boxKind = kind;
            box = new EditBox(font, x, y, w, 12, Component.literal(kind));
            box.setBordered(false);
            box.setMaxLength(max);
            box.setHint(Component.literal(hint).withStyle(ChatFormatting.DARK_GRAY));
            if (kind.equals("bank") || kind.equals("bourse") || kind.startsWith("num")) box.setFilter(v -> v.chars().allMatch(Character::isDigit));
            if (kind.equals("msg") || kind.equals("post") || kind.equals("comment")) box.setFocused(true);
        }
        if (submit != null) submits.put(kind, submit);
        box.setX(x); box.setY(y); box.setWidth(w);
        box.setTextColor(TXT);
        box.visible = true;
        return box;
    }

    public String boxValue() { return box == null ? "" : box.getValue(); }

    public void clearBox() { if (box != null) box.setValue(""); }

    // ------------------------------------------------------------------ petits composants
    public boolean hover(int x, int y, int w, int h) { return mouseX >= x && mouseY >= y && mouseX < x + w && mouseY < y + h; }

    public void hit(int x, int y, int w, int h, Runnable r) { hits.add(new Hit(x, y, w, h, r)); }

    public void button(GuiGraphics g, int x, int y, int w, int h, String label, int color, Runnable r) {
        boolean hv = hover(x, y, w, h);
        Draw.round(g, x, y, w, h, Math.min(6, h / 2), hv ? Draw.mix(color, 0xFFFFFFFF, 0.18f) : color);
        fitLabel(g, label, x, y, w, h, 0xFFFFFFFF, true);
        hit(x, y, w, h, r);
    }

    /** texte centre : on le reduit (jusqu'a 65 %) avant de le couper avec « … » */
    public void fitLabel(GuiGraphics g, String label, int x, int y, int w, int h, int color, boolean shadow) {
        int tw = font.width(label);
        float sc = tw <= w - 6 ? 1f : Math.max(0.65f, (w - 6) / (float) tw);
        String l = font.width(label) * sc <= w - 6 ? label : Draw.cut(font, label, Math.round((w - 6) / sc));
        Draw.centered(g, font, l, x + w / 2, y + Math.round((h - 8 * sc) / 2f), color, sc, shadow);
    }

    /** bouton discret (couleur de carte) */
    public void soft(GuiGraphics g, int x, int y, int w, int h, String label, Runnable r) {
        boolean hv = hover(x, y, w, h);
        Draw.round(g, x, y, w, h, Math.min(6, h / 2), hv ? CARD2 : Draw.mix(CARD, light ? 0xFF000000 : 0xFFFFFFFF, 0.06f));
        int c = TXT;
        String l = Draw.cut(font, label, w - 6);
        g.drawString(font, l, x + w / 2 - font.width(l) / 2, y + (h - 8) / 2, c, false);
        hit(x, y, w, h, r);
    }

    public void chip(GuiGraphics g, int x, int y, int w, String label, boolean on, Runnable r) {
        int col = on ? ACC : (light ? 0xFFE3E5EC : 0xFF2C2C35);
        Draw.round(g, x, y, w, 14, 7, hover(x, y, w, 14) && !on ? (light ? 0xFFD5D8E2 : 0xFF3A3A45) : col);
        fitLabel(g, label, x, y, w + 2, 14, on ? 0xFFFFFFFF : (light ? 0xFF3C4150 : 0xFFB0B0BC), false);
        hit(x, y, w, 14, r);
    }

    public int toggle(GuiGraphics g, int x, int y, int w, String label, boolean on, Runnable r) {
        Draw.round(g, x, y, w, 22, 7, CARD);
        g.drawString(font, Draw.cut(font, label, w - 40), x + 7, y + 7, TXT, false);
        int tx = x + w - 30;
        Draw.round(g, tx, y + 5, 24, 12, 6, on ? 0xFF34C759 : (light ? 0xFFC9CDD6 : 0xFF3A3A45));
        Draw.round(g, on ? tx + 13 : tx + 1, y + 6, 10, 10, 5, 0xFFFFFFFF);
        hit(x, y, w, 22, () -> { r.run(); click(); });
        return y + 26;
    }

    public int section(GuiGraphics g, int x, int y, String title) {
        Draw.text(g, font, title.toUpperCase(Locale.ROOT), x + 2, y, DIM, 0.75f, false);
        return y + 10;
    }

    // ------------------------------------------------------------------ rendu
    public void render(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        mouseX = mx; mouseY = my;
        ox = x; oy = y; ow = w; oh = h;
        hits.clear();
        if (box != null) box.visible = false;
        CompoundTag st = ClientStyle.of(device);
        light = st.getBoolean("light");
        ACC = 0xFF000000 | st.getInt("acc");
        font = ClientStyle.font(device);
        BG = light ? 0xFFF2F3F7 : 0xFF0E0E13;
        CARD = light ? 0xFFFFFFFF : 0xFF17171E;
        CARD2 = light ? 0xFFE7E9F0 : 0xFF22222B;
        TXT = light ? 0xFF15161C : 0xFFFFFFFF;
        DIM = light ? 0xFF5F6472 : 0xFF8E8E98;
        FAINT = light ? 0xFF9AA0AE : 0xFF5E5E68;
        LINE = light ? 0x22000000 : 0x22FFFFFF;
        wide = w >= 300;
        cx = x; cy = y; cw = w; ch = h;
        float t = st.getBoolean("anim") ? Draw.ease((System.currentTimeMillis() - appOpened) / 220f) : 1f;
        g.enableScissor(x, y, x + w, y + h);
        try {
            g.pose().pushPose();
            g.pose().translate((1 - t) * 24, 0, 0);
            long now = System.currentTimeMillis();
            if (now < loadingUntil) {
                int cxx = cx + cw / 2, cyy = cy + ch / 2 - 10;
                for (int i = 0; i < 8; i++) {
                    double ang = (now / 90 + i) % 8 * Math.PI / 4;
                    int px = cxx + (int) Math.round(Math.cos(ang) * 9), py = cyy + (int) Math.round(Math.sin(ang) * 9);
                    Draw.round(g, px - 2, py - 2, 4, 4, 2, Draw.alpha(TXT, 0.15f + i * 0.1f));
                }
                Draw.centered(g, font, "Chargement… (4G)", cxx, cyy + 18, DIM, 0.8f, false);
                g.pose().popPose();
                return;
            }
            switch (app) {
                case "msgs" -> { if (wide) messagesWide(g); else if (conv == null) messagesList(g, cx, cw); else conversation(g, cx, cw); }
                case "map" -> map(g);
                case "profile" -> profile(g);
                case "wardrobe" -> wardrobe(g);
                case "phone" -> calls(g);
                case "visio" -> VisioApp.render(this, g);
                case "notes" -> notes(g);
                case "market" -> MarketApp.render(this, g);
                case "garage" -> GarageApp.render(this, g);
                case "cosmetics" -> CosmeticsApp.render(this, g);
                case "casino" -> CasinoApp.render(this, g);
                case "goals" -> GoalsApp.render(this, g);
                case "meteo" -> AgendaApps.meteo(this, g);
                case "courses" -> AgendaApps.courses(this, g);
                case "events" -> events(g);
                case "lb" -> leaderboard(g);
                case "bank" -> bank(g);
                case "radio" -> radio(g);
                case "style" -> style(g);
                case "photo" -> SocialApps.photo(this, g);
                case "social" -> SocialApps.social(this, g);
                case "paint" -> PaintApp.render(this, g);
                case "bourse" -> BourseApp.render(this, g);
                case "explo" -> WildApps.explo(this, g);
                case "nature" -> WildApps.nature(this, g);
                case "shop_explo" -> WildApps.shop(this, g, "explo");
                case "shop_nature" -> WildApps.shop(this, g, "nature");
                case "shop" -> WildApps.shop(this, g, "boutique");
                case "shop_deco" -> DecoApp.render(this, g);
                case "materiaux" -> MaterialsApp.render(this, g);
                case "a_events", "a_players", "a_give", "a_bourse", "a_server", "a_mod", "a_log" -> AdminApps.render(this, g);
                case "store" -> StoreApp.render(this, g);
                case "metier" -> JobsApp.render(this, g);
                case "contest" -> ContestApp.render(this, g);
                case "net" -> NetApps.player(this, g);
                case "a_net" -> NetApps.admin(this, g);
                case "a_music" -> adminMusic(g);
                case "settings" -> settings(g);
                default -> { Extra e = EXTRA.get(app); if (e != null) e.render(this, g); }
            }
            g.pose().popPose();
            if (box != null && box.visible) box.render(g, mx, my, 0);
        } finally {
            g.disableScissor();
        }
    }

    /** Debut d'une zone defilante ; renvoie le y de depart. */
    public int beginScroll(GuiGraphics g, int x, int top, int w, int bottom) {
        g.enableScissor(x - 2, top, x + w + 2, bottom);
        return top - scroll;
    }

    public int beginScroll(GuiGraphics g, int top, int bottom) { return beginScroll(g, cx, top, cw, bottom); }

    public void endScroll(GuiGraphics g, int contentBottom, int top, int bottom) { endScroll(g, contentBottom, top, bottom, cx + cw); }

    public void endScroll(GuiGraphics g, int contentBottom, int top, int bottom, int barX) {
        g.disableScissor();
        maxScroll = Math.max(0, contentBottom + scroll - bottom);
        if (scroll > maxScroll) scroll = maxScroll;
        if (maxScroll > 0) {
            int track = bottom - top, bar = Math.max(12, track * track / (track + maxScroll));
            int by = top + Math.round((track - bar) * (scroll / (float) maxScroll));
            Draw.round(g, barX, by, 2, bar, 1, light ? 0x55000000 : 0x66FFFFFF);
        }
    }

    private boolean visibleHit(int y, int h, int top, int bottom) { return y + h > top && y < bottom; }

    // ------------------------------------------------------------------ Messages
    private void messagesWide(GuiGraphics g) {
        int lw = Math.max(120, Math.round(cw * 0.36f));
        messagesList(g, cx, lw);
        g.fill(cx + lw + 4, cy, cx + lw + 5, cy + ch, LINE);
        int rx = cx + lw + 10, rw = cw - lw - 10;
        if (conv == null) {
            Draw.centered(g, font, "Choisis une conversation à gauche", rx + rw / 2, cy + ch / 2 - 4, DIM, 1f, false);
            return;
        }
        avatar(g, conv, rx, cy, 18);
        boolean grpH = GROUP.equals(conv);
        g.drawString(font, grpH ? "# Serveur" : conv, rx + 24, cy + 1, TXT, false);
        String sub = grpH ? ClientState.strings(ClientState.inbox, "online").size() + " en ligne" : online(conv) ? "En ligne" : "Hors ligne";
        Draw.centered(g, font, sub, rx + 24 + (int) (font.width(sub) * 0.75f) / 2, cy + 11, online(conv) || grpH ? 0xFF34C759 : DIM, 0.75f, false);
        int saveY = cy;
        cy += 22; ch -= 22;
        conversation(g, rx, rw);
        cy = saveY; ch += 22;
    }

    /** v7 : la discussion de groupe de tout le serveur */
    public static final String GROUP = "#serveur";
    private String reactKey = null;
    private long greadSent = 0;
    private static final String[] REACTS = {"\u2764", "\u263a", "\u2605", "\u2714", "\u2639", "\u26a1"};
    private static final String[] QUICK = {"Salut !", "GG", "On se rejoint ?", "J'arrive", "Merci !", "\u2764"};

    private static String hhmm(long t) {
        var c = java.time.Instant.ofEpochMilli(t).atZone(java.time.ZoneId.of("Europe/Paris"));
        return String.format(Locale.ROOT, "%02d:%02d", c.getHour(), c.getMinute());
    }

    private static String dayLabel(long t) {
        var z = java.time.ZoneId.of("Europe/Paris");
        var d = java.time.Instant.ofEpochMilli(t).atZone(z).toLocalDate();
        var today = java.time.LocalDate.now(z);
        if (d.equals(today)) return "Aujourd'hui";
        if (d.equals(today.minusDays(1))) return "Hier";
        String[] mo = {"janv.", "févr.", "mars", "avril", "mai", "juin", "juil.", "août", "sept.", "oct.", "nov.", "déc."};
        return d.getDayOfMonth() + " " + mo[d.getMonthValue() - 1];
    }

    private boolean online(String n) {
        for (String o : ClientState.strings(ClientState.inbox, "online")) if (o.equalsIgnoreCase(n)) return true;
        return false;
    }

    private void avatar(GuiGraphics g, String n, int x, int y, int sz) {
        if (n.equals(GROUP)) {
            Draw.roundGradient(g, x, y, sz, sz, sz / 2, 0xFF34C759, 0xFF0A84FF);
            g.drawCenteredString(font, "#", x + sz / 2, y + sz / 2 - 4, 0xFFFFFFFF);
            return;
        }
        Draw.round(g, x, y, sz, sz, sz / 2, Draw.mix(nameColor(n), 0xFF000000, 0.2f));
        g.drawCenteredString(font, n.substring(0, 1).toUpperCase(Locale.ROOT), x + sz / 2, y + sz / 2 - 4, 0xFFFFFFFF);
        if (online(n)) {
            Draw.round(g, x + sz - 7, y + sz - 7, 8, 8, 4, BG);
            Draw.round(g, x + sz - 6, y + sz - 6, 6, 6, 3, 0xFF34C759);
        }
    }

    private void messagesList(GuiGraphics g, int x, int w) {
        List<String> names = ClientState.strings(ClientState.inbox, "names");
        ListTag msgs = ClientState.inbox.getList("msgs", Tag.TAG_COMPOUND);
        ListTag group = ClientState.inbox.getList("group", Tag.TAG_COMPOUND);
        String meName = myName();
        Map<String, CompoundTag> last = new HashMap<>();
        Map<String, Integer> unread = new HashMap<>();
        for (int i = 0; i < msgs.size(); i++) {
            CompoundTag m = msgs.getCompound(i);
            String other = m.getString("f").equalsIgnoreCase(meName) ? m.getString("t") : m.getString("f");
            last.put(other, m);
            if (!m.getBoolean("r")) unread.merge(other, 1, Integer::sum);
        }
        if (!group.isEmpty()) last.put(GROUP, group.getCompound(group.size() - 1));
        int gu = Math.max(0, group.size() - ClientState.inbox.getInt("gread"));
        if (gu > 0) unread.put(GROUP, gu);
        List<String> order = new ArrayList<>(names);
        order.sort((a, b) -> Long.compare(last.containsKey(b) ? last.get(b).getLong("d") : 0, last.containsKey(a) ? last.get(a).getLong("d") : 0));
        order.add(0, GROUP);
        int top = cy, bottom = cy + ch;
        // en ligne maintenant
        List<String> on = new ArrayList<>();
        for (String o : ClientState.strings(ClientState.inbox, "online")) if (!o.equalsIgnoreCase(meName)) on.add(o);
        int y = beginScroll(g, x, top, w, bottom);
        if (!on.isEmpty()) {
            if (visibleHit(y, 44, top, bottom)) {
                g.drawString(font, "En ligne · " + on.size(), x + 4, y, DIM, false);
                int ax = x + 4;
                for (String o : on) {
                    if (ax + 22 > x + w) break;
                    avatar(g, o, ax, y + 11, 20);
                    g.drawCenteredString(font, Draw.cut(font, o, 26), ax + 10, y + 33, TXT);
                    final String who = o;
                    if (y + 11 >= top && y + 31 < bottom) hit(ax, y + 11, 20, 20, () -> { conv = who; reactKey = null; if (!wide) scroll = 0; click(); ClientHooks.action("read", "with", who); });
                    ax += 30;
                }
            }
            y += 46;
        }
        for (String n : order) {
            int rh = 32;
            if (visibleHit(y, rh, top, bottom)) {
                boolean sel = wide && n.equals(conv);
                boolean hv = hover(x, y, w, rh - 2) && mouseY >= top && mouseY < bottom;
                Draw.round(g, x, y, w, rh - 2, 9, sel ? Draw.mix(ACC, BG, 0.55f) : hv ? CARD2 : CARD);
                avatar(g, n, x + 5, y + 4, 22);
                boolean grp = n.equals(GROUP);
                int u = unread.getOrDefault(n, 0);
                CompoundTag lm = last.get(n);
                int tmw = 0;
                if (lm != null) {
                    String tm = hhmm(lm.getLong("d"));
                    tmw = Math.round(font.width(tm) * 0.75f);
                    Draw.text(g, font, tm, x + w - 6 - tmw, y + 6, u > 0 ? 0xFF0A84FF : DIM, 0.75f, false);
                }
                g.drawString(font, Draw.cut(font, grp ? "# Serveur" : n, w - 33 - tmw - 10), x + 33, y + 5, TXT, false);
                String prev = lm == null ? (grp ? "Tout le serveur, ensemble" : "Nouvelle conversation")
                        : (lm.getString("f").equalsIgnoreCase(meName) ? "Toi : " : grp ? lm.getString("f") + " : " : "") + lm.getString("x");
                g.drawString(font, Draw.cut(font, prev, w - 56), x + 33, y + 17, u > 0 ? TXT : DIM, false);
                if (u > 0) {
                    String us = u > 99 ? "99+" : String.valueOf(u);
                    int bw = Math.max(11, font.width(us) + 6);
                    Draw.round(g, x + w - 6 - bw, y + 16, bw, 11, 5, 0xFF0A84FF);
                    g.drawCenteredString(font, us, x + w - 6 - bw / 2, y + 18, 0xFFFFFFFF);
                }
                final String who = n;
                if (y >= top - rh && y < bottom) hit(x, Math.max(y, top), w, Math.min(y + rh - 2, bottom) - Math.max(y, top), () -> {
                    conv = who; reactKey = null; if (!wide) scroll = 0; click();
                    if (who.equals(GROUP)) ClientHooks.action("msg_gread", new CompoundTag()); else ClientHooks.action("read", "with", who);
                });
            }
            y += rh;
        }
        if (names.isEmpty()) {
            Draw.wrap(g, font, "Personne d'autre n'est encore passé sur le serveur. Écris dans # Serveur !", x + 4, y + 6, w - 8, DIM, 5);
            y += 30;
        }
        endScroll(g, y, top, bottom, x + w);
    }

    private void conversation(GuiGraphics g, int x, int w) {
        String meName = myName();
        boolean grp = GROUP.equals(conv);
        List<CompoundTag> list = new ArrayList<>();
        if (grp) {
            ListTag gl = ClientState.inbox.getList("group", Tag.TAG_COMPOUND);
            for (int i = 0; i < gl.size(); i++) list.add(gl.getCompound(i));
        } else {
            ListTag msgs = ClientState.inbox.getList("msgs", Tag.TAG_COMPOUND);
            for (int i = 0; i < msgs.size(); i++) {
                CompoundTag m = msgs.getCompound(i);
                if ((m.getString("f").equalsIgnoreCase(conv) && m.getString("t").equalsIgnoreCase(meName))
                        || (m.getString("f").equalsIgnoreCase(meName) && m.getString("t").equalsIgnoreCase(conv))) list.add(m);
            }
        }
        if (grp && ClientState.inbox.getList("group", Tag.TAG_COMPOUND).size() > ClientState.inbox.getInt("gread") && System.currentTimeMillis() - greadSent > 3000) {
            greadSent = System.currentTimeMillis();
            ClientHooks.action("msg_gread", new CompoundTag());
        }
        if (!grp && System.currentTimeMillis() - greadSent > 3000) {
            ListTag mm = ClientState.inbox.getList("msgs", Tag.TAG_COMPOUND);
            for (int i = 0; i < mm.size(); i++) if (!mm.getCompound(i).getBoolean("r") && mm.getCompound(i).getString("f").equalsIgnoreCase(conv)) {
                greadSent = System.currentTimeMillis(); ClientHooks.action("read", "with", conv); break;
            }
        }
        Set<Long> seen = new HashSet<>();
        for (Tag t : ClientState.inbox.getList("seen", Tag.TAG_LONG)) seen.add(((net.minecraft.nbt.LongTag) t).getAsLong());
        CompoundTag reacts = ClientState.inbox.getCompound("react");
        int lastMine = -1;
        for (int i = 0; i < list.size(); i++) if (list.get(i).getString("f").equalsIgnoreCase(meName)) lastMine = i;
        int top = cy, bottom = cy + ch - 44;
        int maxW = Math.min(w - 40, 260);
        // hauteur de chaque message : separateur de jour, nom (groupe), bulle, reactions, heure / vu
        int total = 0;
        List<int[]> lay = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag m = list.get(i);
            boolean mine = m.getString("f").equalsIgnoreCase(meName);
            CompoundTag prev = i > 0 ? list.get(i - 1) : null;
            boolean day = prev == null || !dayLabel(prev.getLong("d")).equals(dayLabel(m.getLong("d")));
            boolean name = grp && !mine && (prev == null || day || !prev.getString("f").equalsIgnoreCase(m.getString("f")));
            CompoundTag next = i + 1 < list.size() ? list.get(i + 1) : null;
            boolean time = next == null || !next.getString("f").equalsIgnoreCase(m.getString("f")) || next.getLong("d") - m.getLong("d") > 180_000 || i == lastMine;
            boolean re = !reacts.getCompound(m.getString("f") + "|" + m.getLong("d")).isEmpty();
            int lines = font.split(Component.literal(m.getString("x")), maxW).size();
            int bh = lines * 10 + 8;
            int hh = (day ? 18 : 0) + (name ? 10 : 0) + bh + (re ? 9 : 0) + (time ? 10 : 0);
            lay.add(new int[]{day ? 1 : 0, name ? 1 : 0, bh, re ? 1 : 0, time ? 1 : 0, hh});
            total += hh + 3;
        }
        int ms = Math.max(0, total - (bottom - top));
        int sc = wide ? 0 : Math.min(scroll, ms);
        if (!wide) { maxScroll = ms; scroll = sc; }
        g.enableScissor(x - 2, top, x + w + 2, bottom);
        int y = bottom - total + sc;
        if (list.isEmpty()) Draw.centered(g, font, grp ? "Lance la discussion avec tout le serveur !" : "Dis bonjour à " + conv + " !", x + w / 2, top + 20, DIM, 1f, false);
        int pickX = 0, pickY = 0;
        for (int i = 0; i < list.size(); i++) {
            CompoundTag m = list.get(i);
            int[] L = lay.get(i);
            boolean mine = m.getString("f").equalsIgnoreCase(meName);
            String txt = m.getString("x");
            String key = m.getString("f") + "|" + m.getLong("d");
            int yy = y;
            if (yy + L[5] > top && yy < bottom) {
                if (L[0] == 1) { Draw.centered(g, font, dayLabel(m.getLong("d")), x + w / 2, yy + 5, DIM, 0.8f, false); yy += 18; }
                if (L[1] == 1) { g.drawString(font, m.getString("f"), x + 22, yy, nameColor(m.getString("f")), false); yy += 10; }
                int lines = font.split(Component.literal(txt), maxW).size();
                int bw = lines > 1 ? maxW + 10 : font.width(txt) + 12;
                int off = grp && !mine ? 20 : 0;
                int bx = mine ? x + w - bw : x + off;
                if (grp && !mine && L[1] == 1) avatar(g, m.getString("f"), x, yy, 16);
                boolean sel = key.equals(reactKey);
                Draw.round(g, bx, yy, bw, L[2], 8, sel ? Draw.mix(mine ? ACC : CARD2, 0xFFFFFFFF, 0.15f) : mine ? ACC : (light ? 0xFFE4E6EC : 0xFF26262E));
                Draw.wrap(g, font, txt, bx + 6, yy + 4, maxW, mine ? 0xFFFFFFFF : TXT, 20);
                final String k = key;
                if (yy >= top && yy + L[2] <= bottom) hit(bx, yy, bw, L[2], () -> { reactKey = k.equals(reactKey) ? null : k; click(); });
                if (sel) { pickX = mine ? Math.max(x, bx + bw - 128) : bx; pickY = yy - 20; }
                yy += L[2];
                if (L[3] == 1) {
                    CompoundTag rs = reacts.getCompound(key);
                    Map<String, Integer> cnt = new LinkedHashMap<>();
                    for (String who : rs.getAllKeys()) cnt.merge(rs.getString(who), 1, Integer::sum);
                    StringBuilder sb = new StringBuilder();
                    for (var e : cnt.entrySet()) sb.append(e.getKey()).append(e.getValue() > 1 ? String.valueOf(e.getValue()) : "").append(' ');
                    String rt = sb.toString().trim();
                    int rw = font.width(rt) + 8;
                    int rx = mine ? bx + bw - rw - 4 : bx + 4;
                    Draw.round(g, rx, yy - 3, rw, 11, 5, light ? 0xFFFFFFFF : 0xFF33333D);
                    g.drawString(font, rt, rx + 4, yy - 1, TXT, false);
                    yy += 9;
                }
                if (L[4] == 1) {
                    String tl = hhmm(m.getLong("d")) + (mine && !grp && i == lastMine ? (seen.contains(m.getLong("d")) ? " · Vu" : " · Distribué") : "");
                    int tw = (int) (font.width(tl) * 0.75f);
                    Draw.centered(g, font, tl, mine ? x + w - tw / 2 - 2 : bx + tw / 2 + 2, yy + 2, DIM, 0.75f, false);
                }
            }
            y += L[5] + 3;
        }
        // barre de reactions au-dessus du message choisi
        if (reactKey != null && pickY > top - 20) {
            int py = Math.max(top, pickY);
            Draw.round(g, pickX, py, 128, 18, 9, light ? 0xFFFFFFFF : 0xFF2C2C34);
            for (int r = 0; r < REACTS.length; r++) {
                int ex = pickX + 4 + r * 20;
                boolean hv = hover(ex, py + 1, 18, 16);
                if (hv) Draw.round(g, ex, py + 1, 18, 16, 8, light ? 0xFFE4E6EC : 0xFF3A3A44);
                g.drawCenteredString(font, REACTS[r], ex + 9, py + 5, 0xFFFFD60A);
                final String e = REACTS[r], k = reactKey;
                hit(ex, py + 1, 18, 16, () -> {
                    CompoundTag t = new CompoundTag(); t.putString("key", k); t.putString("e", e);
                    ClientHooks.action("msg_react", t); reactKey = null; click();
                });
            }
        }
        g.disableScissor();
        // reponses rapides
        int qy = cy + ch - 42, qx = x;
        for (String q : QUICK) {
            int qw = font.width(q) + 12;
            if (qx + qw > x + w) break;
            boolean hv = hover(qx, qy, qw, 16);
            Draw.round(g, qx, qy, qw, 16, 8, hv ? Draw.mix(ACC, BG, 0.5f) : (light ? 0xFFE4E6EC : 0xFF1E1E26));
            g.drawString(font, q, qx + 6, qy + 4, hv ? 0xFFFFFFFF : TXT, false);
            final String text = q;
            hit(qx, qy, qw, 16, () -> {
                CompoundTag t = new CompoundTag(); t.putString("to", conv); t.putString("text", text);
                ClientHooks.action("msg", t); scroll = 0; click();
            });
            qx += qw + 4;
        }
        int fy = cy + ch - 20;
        Draw.round(g, x, fy, w, 18, 9, light ? 0xFFE4E6EC : 0xFF1E1E26);
        box("msg", x + 8, fy + 5, w - 34);
        button(g, x + w - 22, fy + 2, 20, 14, "↑", ACC, this::submit);
    }

    // ------------------------------------------------------------------ Carte
    // carte : glisser pour se deplacer
    private int mapX, mapY, mapS;
    private double dragX = Double.NaN, dragY;
    private boolean dragMoved;
    private String wpTo = "";

    private boolean mapPress(double x, double y) {
        if (!app.equals("map") || mapS <= 0 || x < mapX || y < mapY || x >= mapX + mapS || y >= mapY + mapS) return false;
        // les petits boutons en haut a droite de la carte restent cliquables
        if (y < mapY + 18 && x > mapX + mapS - 50) return false;
        if (x < mapX + 18 && y < mapY + 64) return false;
        dragX = x; dragY = y; dragMoved = false;
        return true;
    }

    private boolean mapDrag(double x, double y) {
        if (Double.isNaN(dragX)) return false;
        double k = MapTex.SIZE / (double) Math.max(1, mapS);
        if (Math.abs(x - dragX) + Math.abs(y - dragY) > 1.5) dragMoved = true;
        if (dragMoved) { MapTex.pan((x - dragX) * k, (y - dragY) * k); dragX = x; dragY = y; }
        return true;
    }

    private boolean mapRelease(double x, double y) {
        if (Double.isNaN(dragX)) return false;
        boolean moved = dragMoved;
        dragX = Double.NaN;
        if (!moved) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                int[] w = MapTex.toWorld((float) ((x - mapX) / mapS), (float) ((y - mapY) / mapS));
                addWaypoint(w[0], mc.player.getBlockY(), w[1]);
            }
        }
        return true;
    }

    private void map(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        MapTex.update(false);
        boolean pcDev = device.equals("pc");
        int size, mx, my, lx, lw, listTop;
        if (wide) {
            size = Math.min(ch, Math.round(cw * 0.62f));
            mx = cx; my = cy;
            lx = cx + size + 8; lw = cw - size - 8; listTop = cy;
        } else {
            size = Math.min(cw, ch - 92);
            mx = cx + (cw - size) / 2; my = cy;
            lx = cx; lw = cw; listTop = my + size + 6;
        }
        mapX = mx; mapY = my; mapS = size;
        Draw.round(g, mx - 2, my - 2, size + 4, size + 4, 6, light ? 0xFFC9CDD6 : 0xFF2A2A33);
        g.blit(MapTex.ID, mx, my, size, size, 0, 0, MapTex.SIZE, MapTex.SIZE, MapTex.SIZE, MapTex.SIZE);
        String dim = mc.player.level().dimension().location().toString();
        // structures decouvertes
        if (mapLayers.contains("struct")) for (Tag tt : ClientState.explo.getList("spos", Tag.TAG_COMPOUND)) {
            CompoundTag s = (CompoundTag) tt;
            if (!s.getString("d").equals(dim)) continue;
            float[] uv = MapTex.toMap(s.getInt("x") + 0.5, s.getInt("z") + 0.5);
            if (uv == null) continue;
            int x = mx + Math.round(uv[0] * size), y = my + Math.round(uv[1] * size);
            Draw.round(g, x - 4, y - 4, 8, 8, 2, 0xCC111827);
            Draw.centered(g, font, "⌂", x, y - 3, 0xFFFBBF24, 0.75f, false);
            if (wide && hover(x - 4, y - 4, 8, 8)) Draw.centered(g, font, WildApps.pretty(s.getString("id")), x, y - 12, 0xFFFFFFFF, 0.6f, true);
        }
        // v7 : points d'interet (spawn, derniere mort, iles des events)
        if (mapLayers.contains("poi")) {
            var sp = mc.level.getSharedSpawnPos();
            if (dim.equals("minecraft:overworld")) poi(g, mx, my, size, sp.getX(), sp.getZ(), "★", 0xFFFFD60A, "Spawn");
            mc.player.getLastDeathLocation().ifPresent(gp -> {
                if (gp.dimension().location().toString().equals(dim)) poi(g, mx, my, size, gp.pos().getX(), gp.pos().getZ(), "✖", 0xFFFF453A, "Dernière mort");
            });
            CompoundTag dsx = ClientState.explo.getCompound("dest");
            if (dim.equals("minecraft:overworld") && dsx.contains("x") && !dsx.getBoolean("done"))
                poi(g, mx, my, size, dsx.getInt("x"), dsx.getInt("z"), "⚑", 0xFFF59E0B, "Destination du jour");
            if (dim.equals("minecraft:overworld")) {
                Set<Integer> rev = new HashSet<>();
                for (int i : ClientState.events.getIntArray("revealed")) rev.add(i);
                for (rebirth.plus.Catalog.Island is : rebirth.plus.Catalog.ISLANDS)
                    if (rev.contains(is.num())) poi(g, mx, my, size, is.x(), is.z(), "☁", 0xFF64D2FF, "Île " + is.num() + " · " + is.name());
            }
        }
        if (mapLayers.contains("wp")) for (int i = 0; i < Settings.waypoints.size(); i++) {
            Settings.Waypoint w = Settings.waypoints.get(i);
            if (!w.dim().equals(dim)) continue;
            float[] uv = MapTex.toMap(w.x() + 0.5, w.z() + 0.5);
            if (uv == null) continue;
            int x = mx + Math.round(uv[0] * size), y = my + Math.round(uv[1] * size);
            Draw.round(g, x - 3, y - 3, 6, 6, 1, 0xFF000000);
            Draw.round(g, x - 2, y - 2, 4, 4, 1, Draw.opaque(w.color()));
            if (wide) Draw.centered(g, font, w.name(), x, y - 10, 0xFFFFFFFF, 0.6f, true);
            if (i == Settings.target) Draw.round(g, x - 1, y - 9, 2, 5, 1, 0xFFFFFFFF);
        }
        // radar des balises cachees
        if (dim.equals("minecraft:overworld")) {
            ListTag bl = ClientState.beacons.getList("near", Tag.TAG_COMPOUND);
            float pulse = (float) (0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 250.0));
            for (int i = 0; i < bl.size(); i++) {
                CompoundTag b = bl.getCompound(i);
                float[] uv = MapTex.toMap(b.getInt("x") + 0.5, b.getInt("z") + 0.5);
                if (uv == null) continue;
                int x = mx + Math.round(uv[0] * size), y = my + Math.round(uv[1] * size);
                int r = 3 + Math.round(pulse * 3);
                Draw.outline(g, x - r, y - r, r * 2, r * 2, r, Draw.alpha(0xFF38BDF8, 1 - pulse * 0.6f));
                Draw.round(g, x - 2, y - 2, 4, 4, 2, 0xFF38BDF8);
            }
        }
        // amis qui partagent leur position
        if (mapLayers.contains("friends")) for (CompoundTag p : ClientState.positions) {
            if (!p.getString("d").equals(dim) || p.getString("n").equalsIgnoreCase(myName())) continue;
            float[] uv = MapTex.toMap(p.getInt("x") + 0.5, p.getInt("z") + 0.5);
            if (uv == null) continue;
            int x = mx + Math.round(uv[0] * size), y = my + Math.round(uv[1] * size);
            Draw.round(g, x - 3, y - 3, 6, 6, 3, 0xFFFFFFFF);
            Draw.round(g, x - 2, y - 2, 4, 4, 2, Draw.opaque(nameColor(p.getString("n"))));
            Draw.centered(g, font, p.getString("n"), x, y - 10, 0xFFFFFFFF, wide ? 0.8f : 0.6f, true);
        }
        float[] me = MapTex.toMap(mc.player.getX(), mc.player.getZ());
        if (me != null) {
            int x = mx + Math.round(me[0] * size), y = my + Math.round(me[1] * size);
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(mc.player.getYRot() + 180));
            Draw.round(g, -3, -3, 6, 6, 3, 0xFFFFFFFF);
            g.fill(-1, -7, 1, -2, 0xFFFFFFFF);
            g.pose().popPose();
            Draw.round(g, x - 2, y - 2, 4, 4, 2, ACC);
        }
        button(g, mx + size - 45, my + 3, 13, 13, "+", 0xCC1C1C24, () -> { Settings.mapScale = Math.max(1, Settings.mapScale / 2); Settings.save(); MapTex.update(true); });
        button(g, mx + size - 30, my + 3, 13, 13, "−", 0xCC1C1C24, () -> { Settings.mapScale = Math.min(32, Settings.mapScale * 2); Settings.save(); MapTex.update(true); });
        button(g, mx + size - 15, my + 3, 13, 13, "◎", MapTex.follow ? 0xCC2563EB : 0xCC1C1C24, () -> { MapTex.recenter(); MapTex.update(true); });
        // calques
        String[][] LAY = {{"poi", "★"}, {"struct", "⌂"}, {"wp", "◆"}, {"friends", "☺"}};
        for (int k = 0; k < LAY.length; k++) {
            String id = LAY[k][0];
            boolean on = mapLayers.contains(id);
            button(g, mx + 3, my + 3 + k * 15, 13, 13, LAY[k][1], on ? 0xCC2563EB : 0xCC1C1C24, () -> { if (!mapLayers.remove(id)) mapLayers.add(id); click(); });
        }
        if (wide) {
            String[] names = {"Lieux", "Structures", "Repères", "Amis"};
            for (int k = 0; k < LAY.length; k++) if (hover(mx + 3, my + 3 + k * 15, 13, 13)) Draw.text(g, font, names[k], mx + 19, my + 6 + k * 15, 0xFFFFFFFF, 0.7f, true);
        }
        int[] center = MapTex.toWorld(0.5f, 0.5f);
        Draw.text(g, font, (MapTex.follow ? "Toi : " + mc.player.getBlockX() + " / " + mc.player.getBlockZ() : "Vue : " + center[0] + " / " + center[1]) + "  •  1:" + Settings.mapScale, mx + 3, my + size - 9, 0xFFFFFFFF, 0.7f, true);
        if (MapTex.known() == 0) { Draw.centered(g, font, "Explore le monde :", mx + size / 2, my + size / 2 - 8, 0xFFB8B0D0, 0.7f, true); Draw.centered(g, font, "ta carte se dessine", mx + size / 2, my + size / 2, 0xFFB8B0D0, 0.7f, true); }

        int y0 = listTop;
        if (pcDev) {
            // PC : repere a des coordonnees precises
            int bw = (lw - 8) / 3;
            Draw.round(g, lx, y0, bw, 14, 5, CARD2);
            Draw.round(g, lx + bw + 4, y0, bw, 14, 5, CARD2);
            box("numwx", lx + 4, y0 + 3, bw - 8, 7, "X", () -> {});
            Draw.text(g, font, "X : " + wpX + "   Z : " + wpZ, lx + bw + 8, y0 + 4, DIM, 0.7f, false);
            soft(g, lx + bw + 4, y0, bw, 14, wpStep == 0 ? "→ Z" : "← X", () -> { wpStep = 1 - wpStep; click(); });
            String typed = boxValue();
            if (wpStep == 0) wpX = typed; else wpZ = typed;
            button(g, lx + 2 * bw + 8, y0, bw, 14, "✚ Ajouter", ACC, () -> {
                try { addWaypoint(Integer.parseInt(wpX.trim().isEmpty() ? "0" : wpX.trim()), mc.player.getBlockY(), Integer.parseInt(wpZ.trim().isEmpty() ? "0" : wpZ.trim())); } catch (NumberFormatException ignored) {}
                click();
            });
            y0 += 18;
        } else {
            button(g, lx, y0, lw, 14, "✚  Repère ici", ACC, () -> addWaypoint(mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ()));
            y0 += 18;
        }
        // destinataire pour partager un repere
        List<String> friends = new ArrayList<>();
        for (CompoundTag p : ClientState.players.values()) if (!p.getString("n").equalsIgnoreCase(myName())) friends.add(p.getString("n"));
        if (!friends.isEmpty()) {
            if (!friends.contains(wpTo)) wpTo = friends.get(0);
            chip(g, lx, y0, lw, "Partager avec : " + wpTo + " ⇄", false, () -> { wpTo = friends.get((friends.indexOf(wpTo) + 1) % friends.size()); click(); });
            y0 += 17;
        }
        int top = y0, bottom = cy + ch;
        int y = beginScroll(g, lx, top, lw, bottom);
        if (Settings.waypoints.isEmpty()) Draw.wrap(g, font, (pcDev ? "Tape des coordonnées ou clique" : "Clique") + " sur la carte pour poser un repère. Glisse la carte pour te déplacer.", lx + 2, y + 2, lw - 4, DIM, 6);
        for (int i = 0; i < Settings.waypoints.size(); i++) {
            Settings.Waypoint w = Settings.waypoints.get(i);
            final int idx = i;
            Draw.round(g, lx, y, lw, 16, 5, CARD);
            Draw.round(g, lx + 4, y + 5, 6, 6, 3, Draw.opaque(w.color()));
            g.drawString(font, Draw.cut(font, w.name() + "  " + w.x() + " " + w.z(), lw - 88), lx + 14, y + 4, TXT, false);
            if (visibleHit(y, 16, top, bottom) && y >= top && y + 16 <= bottom) {
                boolean on = Settings.target == i;
                if (!wpTo.isEmpty()) button(g, lx + lw - 70, y + 2, 16, 12, "➚", 0xFF6D28D9, () -> {
                    CompoundTag t = new CompoundTag();
                    t.putString("to", wpTo); t.putString("name", w.name()); t.putInt("x", w.x()); t.putInt("y", w.y()); t.putInt("z", w.z()); t.putString("d", w.dim());
                    ClientHooks.action("wp_share", t);
                    click();
                });
                button(g, lx + lw - 52, y + 2, 32, 12, on ? "GPS ✔" : "GPS", on ? 0xFF30B47A : (light ? 0xFF9AA0AE : 0xFF2C2C35), () -> {
                    Settings.target = Settings.target == idx ? -1 : idx; Settings.save(); click();
                });
                button(g, lx + lw - 17, y + 2, 15, 12, "✖", 0xFF5A2630, () -> {
                    Settings.waypoints.remove(idx);
                    if (Settings.target == idx) Settings.target = -1; else if (Settings.target > idx) Settings.target--;
                    Settings.save(); click();
                });
            }
            y += 18;
        }
        endScroll(g, y, top, bottom, lx + lw);
    }

    private static final Set<String> mapLayers = new HashSet<>(Set.of("poi", "struct", "wp", "friends"));

    private void poi(GuiGraphics g, int mx, int my, int size, int wx, int wz, String glyph, int color, String label) {
        float[] uv = MapTex.toMap(wx + 0.5, wz + 0.5);
        if (uv == null) return;
        int x = mx + Math.round(uv[0] * size), y = my + Math.round(uv[1] * size);
        Draw.round(g, x - 5, y - 5, 10, 10, 5, 0xDD0B0B12);
        Draw.outline(g, x - 5, y - 5, 10, 10, 5, color);
        Draw.centered(g, font, glyph, x, y - 3, color, 0.75f, false);
        if (hover(x - 5, y - 5, 10, 10)) Draw.centered(g, font, label, x, y - 14, 0xFFFFFFFF, 0.7f, true);
    }

    private String wpX = "", wpZ = "";
    private int wpStep = 0;

    private static final int[] WP_COLORS = {0xFF453A, 0x30D158, 0x0A84FF, 0xFFD60A, 0xBF5AF2, 0x64D2FF, 0xFF9F0A};

    private void addWaypoint(int x, int y, int z) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        int n = Settings.waypoints.size() + 1;
        Settings.waypoints.add(new Settings.Waypoint("Repère " + n, x, y, z, mc.player.level().dimension().location().toString(), WP_COLORS[(n - 1) % WP_COLORS.length]));
        Settings.target = Settings.waypoints.size() - 1;
        Settings.save();
        Toasts.push("toast", "Repère " + n + " ajouté", "GPS activé • " + x + " / " + z, 0x0A84FF, "⌖");
    }

    // ------------------------------------------------------------------ Profil
    private void profile(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        CompoundTag me = ClientState.me;
        int top = cy, bottom = cy + ch;
        int y = beginScroll(g, top, bottom);
        Draw.roundGradient(g, cx, y, cw, 64, 10, Draw.mix(ACC, 0xFF000000, 0.1f), Draw.mix(ACC, 0xFF000000, 0.6f));
        if (mc.player != null) {
            Draw.round(g, cx + 7, y + 7, 28, 28, 4, 0x66000000);
            PlayerFaceRenderer.draw(g, mc.player.getSkinTextureLocation(), cx + 9, y + 9, 24);
        }
        Catalog.Title title = Catalog.TITLES.get(me.getString("title"));
        g.drawString(font, Draw.cut(font, myName(), cw - 50), cx + 42, y + 9, 0xFFFFFFFF, true);
        if (title != null) g.drawString(font, Component.literal(title.name()).withStyle(title.color()), cx + 42, y + 21, 0xFFFFFFFF, true);
        int lvl = me.getInt("level"), xp = me.getInt("xp"), need = Math.max(1, me.getInt("need"));
        String lv = "Niveau " + lvl;
        String xs = lvl >= Catalog.MAX_LEVEL ? "MAX" : xp + " / " + need + " XP";
        float xsc = font.width(lv) + font.width(xs) + 14 > cw - 14 ? 0.7f : 1f;
        Draw.text(g, font, lv, cx + 7, y + 40, 0xFFFFFFFF, xsc, true);
        Draw.text(g, font, xs, cx + cw - 7 - Math.round(font.width(xs) * xsc), y + 41, 0xFFE0E0E8, xsc, false);
        Draw.round(g, cx + 7, y + 52, cw - 14, 5, 2, 0x55000000);
        int fill = lvl >= Catalog.MAX_LEVEL ? cw - 14 : Math.round((cw - 14) * Math.min(1f, xp / (float) need));
        if (fill > 0) Draw.round(g, cx + 7, y + 52, fill, 5, 2, 0xFFFFFFFF);
        y += 70;

        String[][] stats = {
                {"◎ Pièces", fmt(me.getLong("coins"))},
                {"⚑ Pts d'event", String.valueOf(me.getInt("evpts"))},
                {"⚔ Monstres", String.valueOf(me.getInt("kills"))},
                {"⛏ Minerais", String.valueOf(me.getInt("mined"))},
                {"⌚ Temps", (me.getInt("play") / 60) + " h " + (me.getInt("play") % 60)},
                {"✉ Messages", String.valueOf(me.getInt("sent"))},
        };
        int cols = wide ? 3 : 2;
        int cwid = (cw - 4 * (cols - 1)) / cols;
        for (int i = 0; i < stats.length; i++) {
            int x = cx + (i % cols) * (cwid + 4), yy = y + (i / cols) * 26;
            Draw.round(g, x, yy, cwid, 22, 6, CARD);
            Draw.text(g, font, stats[i][0], x + 5, yy + 3, DIM, 0.75f, false);
            g.drawString(font, Draw.cut(font, stats[i][1], cwid - 10), x + 5, yy + 11, TXT, false);
        }
        y += ((stats.length + cols - 1) / cols) * 26 + 4;
        g.drawString(font, "TITRES", cx + 2, y, DIM, false);
        y += 12;
        Set<String> owned = new HashSet<>(ClientState.strings(me, "titles"));
        int tc = wide ? 2 : 1, tw = (cw - 4 * (tc - 1)) / tc, k = 0;
        for (Catalog.Title tt : Catalog.TITLES.values()) {
            boolean has = owned.contains(tt.id()), cur = tt.id().equals(me.getString("title"));
            int rh = 22;
            int x = cx + (k % tc) * (tw + 4), yy = y + (k / tc) * rh;
            boolean inView = yy >= top && yy + rh <= bottom;
            boolean hv = has && inView && hover(x, yy, tw, rh - 2);
            Draw.round(g, x, yy, tw, rh - 2, 6, cur ? Draw.mix(ACC, 0xFF000000, 0.45f) : hv ? CARD2 : CARD);
            if (has) g.drawString(font, Component.literal(tt.name()).withStyle(tt.color()), x + 6, yy + 2, TXT, false);
            else g.drawString(font, "🔒 " + tt.name(), x + 6, yy + 2, FAINT, false);
            Draw.text(g, font, Draw.cut(font, cur ? "✔ équipé" : tt.how(), Math.round((tw - 12) / 0.7f)), x + 6, yy + 12, cur ? 0xFFFFFFFF : DIM, 0.7f, false);
            if (has && !cur && inView) hit(x, yy, tw, rh - 2, () -> { ClientHooks.action("title", "id", tt.id()); click(); });
            k++;
        }
        y += ((k + tc - 1) / tc) * 22;
        endScroll(g, y, top, bottom);
    }

    // ------------------------------------------------------------------ Garde-robe
    private void wardrobe(GuiGraphics g) {
        CompoundTag me = ClientState.me;
        CompoundTag wear = me.getCompound("wear");
        String[][] tabs = {{"head", "Tête"}, {"chest", "Haut"}, {"legs", "Bas"}, {"feet", "Pieds"}};
        if (!java.util.Arrays.asList("head", "chest", "legs", "feet").contains(tab)) tab = "head";
        int tper = wide ? 4 : 2, tw = (cw - 3 * (tper - 1)) / tper;
        for (int i = 0; i < tabs.length; i++) {
            String id = tabs[i][0];
            chip(g, cx + (i % tper) * (tw + 3), cy + (i / tper) * 16, tw, tabs[i][1], tab.equals(id), () -> { tab = id; scroll = 0; click(); });
        }
        int tabsH = (tabs.length + tper - 1) / tper * 16 + 2;
        int y0 = cy + tabsH;
        Minecraft mc = Minecraft.getInstance();
        int lx = cx, lw = cw;
        if (mc.player != null) {
            int pw = wide ? 110 : cw, ph = wide ? ch - tabsH : 84;
            Draw.roundGradient(g, cx, y0, pw, ph, 8, Draw.mix(ACC, BG, 0.6f), Draw.mix(ACC, BG, 0.9f));
            int sc = wide ? Math.min(46, ph / 3) : 34;
            int ex = cx + pw / 2, ey = y0 + ph - 8;
            net.minecraft.client.gui.screens.inventory.InventoryScreen.renderEntityInInventoryFollowsMouse(g, ex, ey, sc, ex - mouseX, ey - sc * 2 - mouseY, mc.player);
            Draw.text(g, font, "Ton skin", cx + 5, y0 + 4, TXT, 0.7f, false);
            if (wide) { lx = cx + pw + 6; lw = cw - pw - 6; } else y0 += ph + 4;
        }
        int top = wide ? cy + tabsH : y0, bottom = cy + ch;
        int y = beginScroll(g, lx, top, lw, bottom);
        // ce qui est porte
        Draw.text(g, font, "PORTÉ", lx + 2, y, DIM, 0.7f, false);
        y += 9;
        net.minecraft.world.item.ItemStack worn = wear.contains(tab) ? net.minecraft.world.item.ItemStack.of(wear.getCompound(tab)) : net.minecraft.world.item.ItemStack.EMPTY;
        Draw.round(g, lx, y, lw, 26, 8, CARD);
        if (worn.isEmpty()) Draw.text(g, font, "Rien : ton armure normale se voit", lx + 6, y + 9, DIM, 0.75f, false);
        else {
            g.renderItem(worn, lx + 5, y + 5);
            g.drawString(font, Draw.cut(font, worn.getHoverName().getString(), lw - 90), lx + 26, y + 9, TXT, false);
            if (y >= top && y + 26 <= bottom) button(g, lx + lw - 52, y + 6, 48, 14, "Retirer", 0xFF5A5A66, () -> { ClientHooks.action("unwear", "slot", tab); click(); });
        }
        y += 30;
        // couleurs (tenues teignables)
        if (worn.getItem() instanceof net.minecraft.world.item.DyeableLeatherItem) {
            Draw.text(g, font, "COULEUR", lx + 2, y, DIM, 0.7f, false);
            y += 9;
            int[] pal = {0xF5F5F5, 0x9CA3AF, 0x2B2B33, 0x7C3AED, 0x3A6EA5, 0x22D3EE, 0x16A34A, 0x84CC16, 0xFACC15, 0xF97316, 0xD94A4A, 0xEC4899, 0x8B5A2B, 0xE8C9A0};
            int sw = 14, per = Math.max(1, (lw - 4) / (sw + 3));
            for (int i = 0; i < pal.length; i++) {
                int px = lx + 2 + (i % per) * (sw + 3), py = y + (i / per) * (sw + 3);
                Draw.round(g, px, py, sw, sw, 4, 0xFF000000 | pal[i]);
                int c = pal[i];
                if (py >= top && py + sw <= bottom) hit(px, py, sw, sw, () -> {
                    CompoundTag t = new CompoundTag(); t.putString("slot", tab); t.putInt("color", c);
                    ClientHooks.action("wear_color", t); click();
                });
            }
            y += ((pal.length + per - 1) / per) * (sw + 3) + 2;
        }
        // collection (cosmetiques debloques pour toujours)
        Draw.text(g, font, "TA COLLECTION", lx + 2, y, DIM, 0.7f, false);
        y += 9;
        int k = 0;
        String wornId = worn.isEmpty() ? "" : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(worn.getItem()).toString();
        for (var t : me.getList("cosm", 8)) {
            String id = t.getAsString();
            var rl = net.minecraft.resources.ResourceLocation.tryParse(id);
            if (rl == null || !net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(rl)) continue;
            net.minecraft.world.item.ItemStack s = new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(rl));
            if (!rebirth.plus.server.Wardrobe.fits(tab, s)) continue;
            boolean on = id.equals(wornId);
            Draw.round(g, lx, y, lw, 24, 7, on ? Draw.mix(ACC, CARD, 0.7f) : CARD);
            g.renderItem(s, lx + 4, y + 4);
            g.drawString(font, Draw.cut(font, s.getHoverName().getString(), lw - 90), lx + 25, y + 8, TXT, false);
            if (y >= top && y + 24 <= bottom) {
                if (on) Draw.text(g, font, "Porté ✓", lx + lw - 44, y + 8, ACC, 0.75f, false);
                else button(g, lx + lw - 52, y + 5, 48, 14, "Porter", ACC, () -> {
                    CompoundTag c = new CompoundTag(); c.putString("slot", tab); c.putString("id", id);
                    ClientHooks.action("wear_c", c); click();
                });
            }
            y += 27; k++;
        }
        if (k == 0) {
            Draw.wrap(g, font, "Rien ici pour l'instant : achète des cosmétiques dans l'appli Cosmétiques" + (tab.equals("head") ? ", ou ajoute un chapeau sorti d'un sac." : "."), lx + 2, y, lw - 4, DIM, 3);
            y += 30;
        }
        // objets de l'inventaire a ajouter a la collection
        if (mc.player != null) {
            var inv = mc.player.getInventory();
            boolean title = false;
            for (int i = 0; i < inv.getContainerSize(); i++) {
                net.minecraft.world.item.ItemStack s = inv.getItem(i);
                if (!rebirth.plus.server.Wardrobe.fits(tab, s)) continue;
                if (!title) { Draw.text(g, font, "DANS TON INVENTAIRE", lx + 2, y + 2, DIM, 0.7f, false); y += 11; title = true; }
                int slot = i;
                Draw.round(g, lx, y, lw, 24, 7, CARD);
                g.renderItem(s, lx + 4, y + 4);
                g.drawString(font, Draw.cut(font, s.getHoverName().getString(), lw - 90), lx + 25, y + 8, TXT, false);
                if (y >= top && y + 24 <= bottom) button(g, lx + lw - 52, y + 5, 48, 14, "Ajouter", 0xFF22C55E, () -> {
                    CompoundTag c = new CompoundTag(); c.putInt("inv", slot); ClientHooks.action("cosm_add", c); click();
                });
                y += 27;
            }
        }
        Draw.wrap(g, font, "Ce que tu portes ici s'affiche par-dessus ton armure (qui protège toujours).", lx + 2, y + 2, lw - 4, FAINT, 3);
        y += 32;
        endScroll(g, y, top, bottom, lx + lw);
    }

    // ------------------------------------------------------------------ Notes
    private net.minecraft.client.gui.components.MultiLineEditBox noteBox;
    private int noteIdx = -2, nbx, nby, nbw, nbh;

    private void notes(GuiGraphics g) {
        net.minecraft.nbt.ListTag list = ClientState.me.getList("notes", 10);
        if (noteIdx == -2) {
            if (noteBox != null) noteBox.visible = false;
            button(g, cx, cy, cw, 18, "✚  Nouvelle note", 0xFFFFB800, () -> { openNote(-1, ""); click(); });
            int top = cy + 24, bottom = cy + ch;
            int y = beginScroll(g, top, bottom);
            if (list.isEmpty()) Draw.wrap(g, font, "Aucune note. Tes notes sont gardées sur le serveur : tu les retrouves sur ton téléphone, ta tablette et ton PC.", cx + 2, y + 2, cw - 4, DIM, 5);
            java.text.SimpleDateFormat df = new java.text.SimpleDateFormat("dd/MM HH:mm");
            for (int i = 0; i < list.size(); i++) {
                CompoundTag n = list.getCompound(i);
                String x = n.getString("x");
                String first = x.contains("\n") ? x.substring(0, x.indexOf('\n')) : x;
                String rest = x.contains("\n") ? x.substring(x.indexOf('\n') + 1).replace('\n', ' ') : "";
                boolean hv = hover(cx, y, cw, 34) && mouseY >= top && mouseY < bottom;
                Draw.round(g, cx, y, cw, 34, 8, hv ? CARD2 : CARD);
                g.drawString(font, Draw.cut(font, first, cw - 12), cx + 6, y + 5, TXT, false);
                Draw.text(g, font, df.format(new java.util.Date(n.getLong("d"))) + "  " + Draw.cut(font, rest, (int) ((cw - 70) / 0.7f)), cx + 6, y + 19, DIM, 0.7f, false);
                int idx = i;
                if (y >= top && y + 34 <= bottom) hit(cx, y, cw, 34, () -> { openNote(idx, x); click(); });
                y += 38;
            }
            endScroll(g, y, top, bottom);
            return;
        }
        int bw = (cw - 8) / 3;
        soft(g, cx, cy, bw, 16, "‹ Notes", () -> { saveNote(); noteIdx = -2; click(); });
        button(g, cx + bw + 4, cy, bw, 16, "✔ Enregistrer", 0xFF30D158, () -> { saveNote(); noteIdx = -2; click(); });
        button(g, cx + 2 * (bw + 4), cy, bw, 16, "🗑 Supprimer", 0xFFFF3B30, () -> {
            if (noteIdx >= 0) { CompoundTag t = new CompoundTag(); t.putInt("i", noteIdx); ClientHooks.action("note_del", t); }
            noteIdx = -2; if (noteBox != null) noteBox.visible = false; click();
        });
        int x = cx, y = cy + 22, w = cw, h = ch - 22;
        if (noteBox == null || nbx != x || nby != y || nbw != w || nbh != h) {
            String keep = noteBox == null ? "" : noteBox.getValue();
            noteBox = new net.minecraft.client.gui.components.MultiLineEditBox(font, x, y, w, h, Component.literal("Écris ta note… (la 1re ligne sert de titre)"), Component.literal("note"));
            noteBox.setCharacterLimit(2000);
            noteBox.setValue(pendingNote != null ? pendingNote : keep);
            pendingNote = null;
            noteBox.setFocused(true);
            nbx = x; nby = y; nbw = w; nbh = h;
        }
        noteBox.visible = true;
        noteBox.render(g, mouseX, mouseY, 0);
    }

    private void openNote(int i, String text) {
        noteIdx = i;
        noteBox = null;
        pendingNote = text;
    }

    private String pendingNote;

    private void saveNote() {
        if (noteBox == null) return;
        CompoundTag t = new CompoundTag();
        t.putInt("i", noteIdx); t.putString("x", noteBox.getValue());
        ClientHooks.action("note_save", t);
        noteBox.visible = false;
    }

    // ------------------------------------------------------------------ Telephone (appels)
    private void calls(GuiGraphics g) {
        String st = rebirth.plus.client.CallClient.state();
        String other = ClientState.call.getString("other");
        if (!st.equals("none")) {
            int mx2 = cx + cw / 2, y = cy + ch / 10;
            long now = System.currentTimeMillis();
            int pulse = st.equals("active") ? 0 : (int) (4 * Math.abs(Math.sin(now / 300.0)));
            Draw.round(g, mx2 - 26 - pulse, y - pulse, 52 + pulse * 2, 52 + pulse * 2, 26 + pulse, Draw.alpha(0xFF30D158, 0.25f));
            Draw.round(g, mx2 - 24, y + 2, 48, 48, 24, 0xFF30D158);
            Draw.centered(g, font, other.isEmpty() ? "?" : other.substring(0, 1).toUpperCase(), mx2, y + 16, 0xFFFFFFFF, 2.2f, false);
            Draw.centered(g, font, other, mx2, y + 60, TXT, 1.1f, false);
            String sub = switch (st) {
                case "in" -> "t'appelle…";
                case "out" -> "Ça sonne…";
                default -> "En ligne  " + rebirth.plus.client.CallClient.timer();
            };
            Draw.centered(g, font, sub, mx2, y + 74, DIM, 0.85f, false);
            if (st.equals("active") && !ClientState.call.getBoolean("voice")) {
                Draw.centered(g, font, "Pas de voix", mx2, y + 86, 0xFFFF9F0A, 0.75f, false);
                Draw.centered(g, font, "(Simple Voice Chat absent)", mx2, y + 95, 0xFFFF9F0A, 0.65f, false);
            }
            int bw = Math.min(140, cw - 10), bx = cx + cw / 2 - bw / 2;
            if (st.equals("in")) {
                button(g, bx, cy + ch - 52, bw, 20, "✆ Décrocher", 0xFF30D158, () -> { ClientHooks.action("call_accept", new CompoundTag()); click(); });
                button(g, bx, cy + ch - 28, bw, 20, "✖ Refuser", 0xFFFF3B30, () -> { ClientHooks.action("call_end", new CompoundTag()); click(); });
            } else button(g, bx, cy + ch - 28, bw, 20, "✖ Raccrocher", 0xFFFF3B30, () -> { ClientHooks.action("call_end", new CompoundTag()); click(); });
            return;
        }
        Draw.text(g, font, "JOUEURS CONNECTÉS", cx + 2, cy, DIM, 0.7f, false);
        int top = cy + 10, bottom = cy + ch - 22;
        int y = beginScroll(g, top, bottom);
        Minecraft mc = Minecraft.getInstance();
        int k = 0;
        java.util.List<String> names = new java.util.ArrayList<>();
        if (mc.getConnection() != null) for (var pi : mc.getConnection().getOnlinePlayers()) {
            String n = pi.getProfile().getName();
            if (mc.player != null && n.equals(mc.player.getGameProfile().getName())) continue;
            names.add(n);
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        for (String n : names) {
            Draw.round(g, cx, y, cw, 24, 7, CARD);
            Draw.round(g, cx + 4, y + 4, 16, 16, 8, Draw.mix(0xFF30D158, BG, 0.3f));
            Draw.centered(g, font, n.substring(0, 1).toUpperCase(), cx + 12, y + 8, 0xFFFFFFFF, 0.8f, false);
            g.drawString(font, Draw.cut(font, n, cw - 90), cx + 25, y + 8, TXT, false);
            if (y >= top && y + 24 <= bottom) button(g, cx + cw - 58, y + 5, 54, 14, "✆ Appeler", 0xFF30D158, () -> {
                CompoundTag t = new CompoundTag(); t.putString("to", n); ClientHooks.action("call_start", t); click();
            });
            y += 27; k++;
        }
        if (k == 0) { Draw.wrap(g, font, "Personne d'autre n'est connecté.", cx + 2, y + 2, cw - 4, DIM, 2); y += 14; }
        endScroll(g, y, top, bottom);
        Draw.wrap(g, font, "Avec Simple Voice Chat, vous vous entendez de partout, en privé.", cx + 2, cy + ch - 18, cw - 4, FAINT, 2);
    }

    private void equip(String id) {
        CompoundTag t = new CompoundTag();
        t.putString("slot", tab); t.putString("id", id);
        ClientHooks.action("equip", t);
        click();
    }

    // ------------------------------------------------------------------ Events
    private void events(GuiGraphics g) {
        CompoundTag ev = ClientState.events;
        Set<Integer> rev = new HashSet<>();
        for (int i : ev.getIntArray("revealed")) rev.add(i);
        int top = cy, bottom = cy + ch;
        int y = beginScroll(g, top, bottom);
        Draw.roundGradient(g, cx, y, cw, 34, 8, 0xFFFF9F0A, 0xFFB4501E);
        g.drawString(font, "Tes points d'event", cx + 7, y + 6, 0xFFFFF3E0, false);
        Draw.text(g, font, String.valueOf(ev.getInt("evpts")), cx + 7, y + 16, 0xFFFFFFFF, 1.5f, true);
        String d = rev.size() + " / " + Catalog.ISLANDS.length + " révélés";
        g.drawString(font, d, cx + cw - 7 - font.width(d), y + 20, 0xFFFFF3E0, false);
        y += 40;
        CompoundTag rec = ev.getCompound("records");
        int cols = wide ? 2 : 1, iw = (cw - 4 * (cols - 1)) / cols, k = 0;
        for (Catalog.Island is : Catalog.ISLANDS) {
            boolean open = rev.contains(is.num());
            int rh = 30;
            int x = cx + (k % cols) * (iw + 4), yy = y + (k / cols) * rh;
            k++;
            boolean inView = yy >= top && yy + rh - 2 <= bottom;
            Draw.round(g, x, yy, iw, rh - 2, 8, open ? CARD : Draw.mix(CARD, BG, 0.5f));
            Draw.round(g, x + 4, yy + 4, 20, 20, 6, open ? 0xFFFF9F0A : (light ? 0xFFC9CDD6 : 0xFF2A2A33));
            g.drawCenteredString(font, String.valueOf(is.num()), x + 14, yy + 10, 0xFFFFFFFF);
            if (open) {
                g.drawString(font, Draw.cut(font, is.name(), iw - 80), x + 29, yy + 4, TXT, false);
                Draw.text(g, font, record(is.key(), rec), x + 29, yy + 16, DIM, 0.75f, false);
                if (inView) button(g, x + iw - 46, yy + 7, 42, 14, "Y aller", 0xFFFF9F0A, () -> {
                    CompoundTag t = new CompoundTag(); t.putInt("island", is.num());
                    ClientHooks.action("join", t);
                    Minecraft.getInstance().setScreen(null);
                });
            } else {
                g.drawString(font, "? ? ?", x + 29, yy + 4, FAINT, false);
                Draw.text(g, font, "Bientôt révélé…", x + 29, yy + 16, FAINT, 0.75f, false);
            }
        }
        y += ((k + cols - 1) / cols) * 30;
        endScroll(g, y, top, bottom);
    }

    private static String record(String key, CompoundTag rec) {
        if (!rec.contains(key)) return "Event REBIRTH";
        int v = rec.getInt(key);
        if (v == Integer.MIN_VALUE || v <= 0) return "Pas encore de record";
        return switch (key) {
            case "vagues" -> "Record : vague " + v;
            case "tir" -> "Record : " + v + " cibles";
            case "boss" -> "Boss vaincu " + v + " fois";
            default -> "Record : " + time(v);
        };
    }

    private static String time(int ticks) {
        int s = ticks / 20;
        return s >= 60 ? (s / 60) + " min " + String.format("%02d", s % 60) + " s" : s + "," + ((ticks % 20) * 5 / 10) + " s";
    }

    // ------------------------------------------------------------------ Classement
    private void leaderboard(GuiGraphics g) {
        String[][] tabs = {{"level", "Niveau"}, {"coins", "Pièces"}, {"events", "Events"}, {"time", "Temps"}, {"explo", "Explo"}, {"games", "Jeux"}};
        int tw = (cw - 3 * (tabs.length - 1)) / tabs.length;
        for (int i = 0; i < tabs.length; i++) {
            String id = tabs[i][0];
            chip(g, cx + i * (tw + 3), cy, tw, tabs[i][1], tab.equals(id), () -> { tab = id; scroll = 0; click(); });
        }
        if (tab.equals("games")) { gamesBoard(g); return; }
        ListTag l = ClientState.lb.getList(tab, Tag.TAG_COMPOUND);
        int top = cy + 20, bottom = cy + ch;
        int y = beginScroll(g, top, bottom);
        int[] medal = {0xFFFFC21A, 0xFFB8C0CC, 0xFFE0955A};
        for (int i = 0; i < l.size(); i++) {
            CompoundTag e = l.getCompound(i);
            boolean mine = e.getString("n").equalsIgnoreCase(myName());
            int rh = i < 3 ? 28 : 22;
            Draw.round(g, cx, y, cw, rh - 3, 7, mine ? Draw.mix(ACC, BG, 0.5f) : i < 3 ? CARD2 : CARD);
            if (i < 3) {
                Draw.round(g, cx + 4, y + 4, 17, 17, 8, medal[i]);
                g.drawCenteredString(font, String.valueOf(i + 1), cx + 13, y + 9, 0xFF000000);
            } else g.drawCenteredString(font, String.valueOf(i + 1), cx + 12, y + 6, DIM);
            int ty = i < 3 ? y + 4 : y + 6;
            g.drawString(font, Draw.cut(font, e.getString("n"), cw - 90), cx + 26, ty, TXT, false);
            Catalog.Title t = Catalog.TITLES.get(e.getString("t"));
            if (t != null && i < 3) Draw.text(g, font, t.name(), cx + 26, y + 15, DIM, 0.7f, false);
            String v = e.getString("v");
            g.drawString(font, v, cx + cw - 6 - font.width(v), ty, i < 3 ? medal[i] : TXT, false);
            y += rh;
        }
        if (l.isEmpty()) Draw.centered(g, font, "Chargement…", cx + cw / 2, y + 10, DIM, 1f, false);
        endScroll(g, y, top, bottom);
    }

    private void gamesBoard(GuiGraphics g) {
        ListTag l = ClientState.lb.getList("games", Tag.TAG_COMPOUND);
        int top = cy + 20, bottom = cy + ch;
        int y = beginScroll(g, top, bottom);
        if (l.isEmpty()) Draw.wrap(g, font, "Aucun record pour l'instant. Joue sur un PC ou une Console REBIRTH !", cx + 2, y + 4, cw - 4, DIM, 4);
        int cols = wide ? 2 : 1, iw = (cw - 4 * (cols - 1)) / cols;
        for (int i = 0; i < l.size(); i++) {
            CompoundTag e = l.getCompound(i);
            int x = cx + (i % cols) * (iw + 4), yy = y + (i / cols) * 28;
            Draw.round(g, x, yy, iw, 25, 7, CARD);
            g.drawString(font, Draw.cut(font, e.getString("g"), iw - 60), x + 6, yy + 4, TXT, false);
            Draw.text(g, font, Draw.cut(font, e.getString("n"), Math.round((iw - 60) / 0.75f)), x + 6, yy + 14, DIM, 0.75f, false);
            String v = e.getString("v");
            g.drawString(font, v, x + iw - 6 - font.width(v), yy + 8, 0xFFFFB800, false);
        }
        y += ((l.size() + cols - 1) / cols) * 28;
        endScroll(g, y, top, bottom);
    }

    // ------------------------------------------------------------------ Banque
    private String bankFilter = "all";

    private static long amountOf(String a) {
        StringBuilder sb = new StringBuilder();
        for (char c : a.toCharArray()) if (Character.isDigit(c)) sb.append(c);
        try { return sb.length() == 0 ? 0 : Long.parseLong(sb.toString()); } catch (NumberFormatException e) { return 0; }
    }

    private void bank(GuiGraphics g) {
        CompoundTag b = ClientState.bank;
        long coins = b.contains("coins") ? b.getLong("coins") : ClientState.me.getLong("coins");
        long[] hist = b.getLongArray("hist");
        int lw = wide ? Math.min(250, cw / 2 - 4) : cw;
        boolean small = lw < 200;
        // telephone : toute la page defile
        int pageTop = cy, pageBottom = cy + ch, saveCy = cy;
        int hits0 = hits.size();
        if (!wide) cy = beginScroll(g, cx, pageTop, cw, pageBottom);
        // carte bancaire
        Draw.roundGradient(g, cx, cy, lw, 62, 10, 0xFF30B47A, 0xFF0F4D3A);
        for (int k = 0; k < 3; k++) Draw.round(g, cx + lw - 60 + k * 14, cy - 10 + k * 8, 70, 70, 35, 0x10FFFFFF);
        Draw.text(g, font, "REBIRTH BANK", cx + 8, cy + 7, 0xCCFFFFFF, small ? 0.7f : 1f, false);
        Draw.round(g, cx + lw - 26, cy + 6, 18, 12, 3, 0xFFE8C66A);
        g.fill(cx + lw - 26, cy + 11, cx + lw - 8, cy + 12, 0xFFB8963A);
        g.drawString(font, "Solde", cx + 8, cy + 24, 0xAAFFFFFF, false);
        Draw.text(g, font, fmt(coins) + " ◎", cx + 8, cy + 34, 0xFFFFFFFF, 1.8f, true);
        if (hist.length > 1) {
            long d = coins - hist[0];
            String ds = (d >= 0 ? "▲ +" : "▼ ") + fmt(d) + " sur 24 h";
            Draw.text(g, font, ds, cx + 8, cy + 52, d >= 0 ? 0xFFB6F7C8 : 0xFFFFB4B4, 0.7f, false);
        }
        String nm = myName().toUpperCase(Locale.ROOT);
        if (!small) Draw.text(g, font, nm, cx + lw - 8 - Math.round(font.width(nm) * 0.7f), cy + 52, 0xAAFFFFFF, 0.7f, false);
        int y = cy + 68;
        // courbe du solde
        int gh = wide ? 30 : 40;
        Draw.round(g, cx, y, lw, gh + 14, 8, CARD);
        Draw.text(g, font, small ? "SOLDE · 24 H" : "ÉVOLUTION DU SOLDE · 24 H", cx + 6, y + 4, DIM, 0.65f, false);
        if (hist.length >= 2) {
            long mn = Long.MAX_VALUE, mx = Long.MIN_VALUE;
            for (long v : hist) { mn = Math.min(mn, v); mx = Math.max(mx, v); }
            if (mx == mn) { mx++; mn = Math.max(0, mn - 1); }
            int gx = cx + 6, gw = lw - 12, gy = y + 12, ghh = gh - 2;
            int px = -1, py = -1;
            boolean up = hist[hist.length - 1] >= hist[0];
            int col = up ? 0xFF22C55E : 0xFFEF4444;
            for (int k = 0; k < hist.length; k++) {
                int xx = gx + (int) (k * (gw - 1) / (float) (hist.length - 1));
                int yy = gy + ghh - (int) ((hist[k] - mn) * (ghh - 1) / (double) (mx - mn));
                g.fill(xx, yy, xx + 1, gy + ghh, (col & 0x00FFFFFF) | 0x26000000);
                if (px >= 0) {
                    int a = Math.min(py, yy), c2 = Math.max(py, yy);
                    for (int xs = px; xs <= xx; xs++) g.fill(xs, a, xs + 1, c2 + 1, col);
                }
                px = xx; py = yy;
            }
            Draw.text(g, font, fmt(mx), cx + lw - 6 - Math.round(font.width(fmt(mx)) * 0.6f), y + 4, FAINT, 0.6f, false);
        } else Draw.centered(g, font, "La courbe se remplit en jouant (un point toutes les 10 min)", cx + lw / 2, y + 28, FAINT, 0.65f, false);
        y += gh + 18;
        // envoyer
        g.drawString(font, "ENVOYER DES PIÈCES", cx + 2, y, DIM, false);
        y += 11;
        List<String> names = ClientState.strings(b, "names");
        String who = names.isEmpty() ? "Aucun joueur" : names.get(Math.floorMod(payTarget, names.size()));
        Draw.round(g, cx, y, lw, 18, 6, CARD);
        soft(g, cx + 2, y + 3, 14, 12, "‹", () -> { payTarget--; click(); });
        soft(g, cx + lw - 16, y + 3, 14, 12, "›", () -> { payTarget++; click(); });
        if (!names.isEmpty()) {
            Draw.round(g, cx + lw / 2 - font.width(who) / 2 - 16, y + 3, 12, 12, 6, Draw.mix(nameColor(who), 0xFF000000, 0.2f));
            g.drawCenteredString(font, who.substring(0, 1).toUpperCase(Locale.ROOT), cx + lw / 2 - font.width(who) / 2 - 10, y + 5, 0xFFFFFFFF);
        }
        String wc = Draw.cut(font, who, lw - 60);
        g.drawString(font, wc, cx + lw / 2 - font.width(wc) / 2, y + 5, TXT, false);
        y += 21;
        int qx = cx;
        for (long q : new long[]{10, 50, 100, 500, 1000}) {
            String qs = fmt(q);
            int qw = (lw - 16) / 5;
            soft(g, qx, y, qw, 13, qs, () -> { if (box != null && boxKind.equals("bank")) box.setValue(String.valueOf(q)); click(); });
            qx += qw + 4;
        }
        y += 16;
        Draw.round(g, cx, y, lw - 52, 16, 6, CARD);
        if (wide || (y >= pageTop && y + 16 <= pageBottom)) box("bank", cx + 6, y + 4, lw - 62);
        button(g, cx + lw - 48, y, 48, 16, "Envoyer", 0xFF30B47A, this::submit);
        y += 22;
        // historique
        List<String> log = ClientState.strings(b, "log");
        Collections.reverse(log);
        long in = 0, out = 0;
        for (String line : log) { int sp = line.indexOf("  "); long a = amountOf(sp > 0 ? line.substring(0, sp) : line); if (line.startsWith("+")) in += a; else out += a; }
        int hx = cx, hw = cw, top;
        if (wide) { hx = cx + lw + 8; hw = cw - lw - 8; top = cy; }
        else top = y;
        int sw = (hw - 4) / 2;
        Draw.round(g, hx, top, sw, 24, 7, CARD);
        Draw.text(g, font, "ENTRÉES", hx + 6, top + 3, DIM, 0.6f, false);
        g.drawString(font, "+" + fmt(in) + " ◎", hx + 6, top + 12, 0xFF22C55E, false);
        Draw.round(g, hx + sw + 4, top, sw, 24, 7, CARD);
        Draw.text(g, font, "SORTIES", hx + sw + 10, top + 3, DIM, 0.6f, false);
        g.drawString(font, "-" + fmt(out) + " ◎", hx + sw + 10, top + 12, 0xFFEF4444, false);
        top += 28;
        String[][] fl = {{"all", "Tout"}, {"in", "Entrées"}, {"out", "Sorties"}};
        int fw = (hw - 4) / 3;
        for (int k = 0; k < 3; k++) {
            String id = fl[k][0];
            chip(g, hx + k * (fw + 2), top, fw, fl[k][1], bankFilter.equals(id), () -> { bankFilter = id; scroll = 0; click(); });
        }
        top += 17;
        int bottom = wide ? cy + ch : pageBottom;
        int yy = wide ? beginScroll(g, hx, top, hw, bottom) : top;
        int shown = 0;
        for (String line : log) {
            boolean plus = line.startsWith("+");
            if (bankFilter.equals("in") && !plus || bankFilter.equals("out") && plus) continue;
            shown++;
            int sp = line.indexOf("  ");
            String amt = sp > 0 ? line.substring(0, sp) : line, lab = sp > 0 ? line.substring(sp + 2) : "";
            if (visibleHit(yy, 20, top, bottom)) {
                Draw.round(g, hx, yy, hw, 18, 6, CARD);
                Draw.round(g, hx + 4, yy + 3, 12, 12, 6, plus ? 0x3322C55E : 0x33EF4444);
                g.drawCenteredString(font, plus ? "↓" : "↑", hx + 10, yy + 5, plus ? 0xFF22C55E : 0xFFEF4444);
                g.drawString(font, Draw.cut(font, lab, hw - 70), hx + 20, yy + 5, TXT, false);
                g.drawString(font, amt, hx + hw - 5 - font.width(amt), yy + 5, plus ? 0xFF22C55E : 0xFFEF4444, false);
            }
            yy += 20;
        }
        if (shown == 0) { g.drawString(font, "Aucune opération", hx + 2, yy + 2, FAINT, false); yy += 14; }
        if (wide) endScroll(g, yy, top, bottom, hx + hw);
        else {
            cy = saveCy; endScroll(g, yy, pageTop, pageBottom, cx + cw);
            // pas de clic sur ce qui est sorti de la zone visible
            for (int k = hits.size() - 1; k >= hits0; k--) { Hit h = hits.get(k); if (h.y() < pageTop || h.y() + h.h() > pageBottom) hits.remove(k); }
        }
    }

    // ------------------------------------------------------------------ Radio
    private static final Object[][] DISCS = {
            {"13", SoundEvents.MUSIC_DISC_13}, {"cat", SoundEvents.MUSIC_DISC_CAT}, {"blocks", SoundEvents.MUSIC_DISC_BLOCKS},
            {"chirp", SoundEvents.MUSIC_DISC_CHIRP}, {"far", SoundEvents.MUSIC_DISC_FAR}, {"mall", SoundEvents.MUSIC_DISC_MALL},
            {"mellohi", SoundEvents.MUSIC_DISC_MELLOHI}, {"stal", SoundEvents.MUSIC_DISC_STAL}, {"strad", SoundEvents.MUSIC_DISC_STRAD},
            {"ward", SoundEvents.MUSIC_DISC_WARD}, {"wait", SoundEvents.MUSIC_DISC_WAIT}, {"Pigstep", SoundEvents.MUSIC_DISC_PIGSTEP},
            {"otherside", SoundEvents.MUSIC_DISC_OTHERSIDE}, {"Relic", SoundEvents.MUSIC_DISC_RELIC}, {"5", SoundEvents.MUSIC_DISC_5},
    };

    private void radio(GuiGraphics g) {
        long now = System.currentTimeMillis();
        Draw.roundGradient(g, cx, cy, cw, 70, 10, 0xFFFF375F, 0xFF5A1030);
        String st = Radio.loading() != null ? "Téléchargement… " + Math.round(Radio.progress() * 100) + " %" : Radio.playing != null ? "EN LECTURE" : "RADIO REBIRTH";
        g.drawString(font, st, cx + 8, cy + 6, 0xCCFFFFFF, false);
        String title = Radio.loading() != null ? Radio.pretty(Radio.loading()) : Radio.playing != null ? Radio.playing : "Choisis un morceau";
        g.drawString(font, Draw.cut(font, title, cw - 16), cx + 8, cy + 18, 0xFFFFFFFF, true);
        boolean live = Radio.playing != null;
        int bars = wide ? 30 : 14;
        for (int i = 0; i < bars; i++) {
            float hgt = live ? (float) (0.3 + 0.7 * Math.abs(Math.sin(now / (180.0 + i * 23) + i * 1.7))) : 0.12f;
            int bh = Math.round(hgt * 20);
            g.fill(cx + 8 + i * 6, cy + 50 - bh, cx + 12 + i * 6, cy + 50, 0xCCFFFFFF);
        }
        if (Radio.loading() != null) {
            Draw.round(g, cx + 8, cy + 30, cw - 16, 3, 1, 0x55000000);
            Draw.round(g, cx + 8, cy + 30, Math.max(2, Math.round((cw - 16) * Radio.progress())), 3, 1, 0xFFFFFFFF);
        }
        button(g, cx + cw - 30, cy + 34, 22, 16, "■", 0x66000000, Radio::stop);
        g.drawString(font, "Vol. " + Settings.volume + " %", cx + 8, cy + 56, 0xEEFFFFFF, false);
        button(g, cx + cw - 46, cy + 54, 16, 12, "−", 0x66000000, () -> { Settings.volume = Math.max(0, Settings.volume - 10); Settings.save(); });
        button(g, cx + cw - 26, cy + 54, 16, 12, "+", 0x66000000, () -> { Settings.volume = Math.min(100, Settings.volume + 10); Settings.save(); });

        int top = cy + 76, bottom = cy + ch;
        int y = beginScroll(g, top, bottom);
        g.drawString(font, "MUSIQUES DU SERVEUR", cx + 2, y, DIM, false);
        y += 11;
        if (ClientState.tracks.isEmpty())
            y += 10 * Draw.wrap(g, font, "Aucune musique. L'admin peut en ajouter dans config/rebirthplus/radio (.ogg).", cx + 2, y, cw - 4, FAINT, 4) + 4;
        for (String tr : ClientState.tracks) {
            boolean inView = y >= top && y + 16 <= bottom;
            boolean on = Radio.pretty(tr).equals(Radio.playing);
            boolean hv = inView && hover(cx, y, cw, 16);
            Draw.round(g, cx, y, cw, 16, 5, on ? 0xFF5A1030 : hv ? CARD2 : CARD);
            g.drawString(font, Draw.cut(font, (on ? "♫ " : "▶ ") + Radio.pretty(tr), cw - 10), cx + 5, y + 4, on ? 0xFFFFFFFF : TXT, false);
            if (inView) hit(cx, y, cw, 16, () -> { Radio.play(tr); click(); });
            y += 18;
        }
        y += 4;
        g.drawString(font, "DISQUES", cx + 2, y, DIM, false);
        y += 11;
        int cols = wide ? 3 : 2, half = (cw - 4 * (cols - 1)) / cols;
        for (int i = 0; i < DISCS.length; i++) {
            String n = (String) DISCS[i][0];
            Object evo = DISCS[i][1];
            SoundEvent ev = evo instanceof SoundEvent s ? s : ((net.minecraft.core.Holder<?>) evo).value() instanceof SoundEvent s2 ? s2 : null;
            int x = cx + (i % cols) * (half + 4), yy = y + (i / cols) * 18;
            boolean inView = yy >= top && yy + 16 <= bottom;
            boolean hv = inView && hover(x, yy, half, 16);
            Draw.round(g, x, yy, half, 16, 5, hv ? CARD2 : CARD);
            g.drawString(font, "◉ " + n, x + 5, yy + 4, TXT, false);
            if (inView && ev != null) hit(x, yy, half, 16, () -> { Radio.playDisc(n, ev); click(); });
        }
        y += ((DISCS.length + cols - 1) / cols) * 18;
        // musiques du joueur (MP3)
        y += 6;
        g.drawString(font, "ENVOYER MA MUSIQUE (500 ◎)", cx + 2, y, DIM, false);
        y += 11;
        y += 9 * Draw.wrap(g, font, "Mets tes MP3 (8 Mo max) dans le dossier .minecraft/rebirth_musiques puis clique sur Envoyer. 10 musiques max.", cx + 2, y, cw - 4, FAINT, 4) + 4;
        if (rebirth.plus.client.Upload.busy()) {
            Draw.round(g, cx, y, cw, 6, 3, CARD2);
            Draw.round(g, cx, y, Math.max(3, Math.round(cw * rebirth.plus.client.Upload.progress())), 6, 3, 0xFFFF375F);
            y += 10;
        }
        for (java.nio.file.Path f : rebirth.plus.client.Upload.files()) {
            boolean inView = y >= top && y + 16 <= bottom;
            Draw.round(g, cx, y, cw, 16, 5, CARD);
            g.drawString(font, Draw.cut(font, "♪ " + f.getFileName(), cw - 60), cx + 5, y + 4, TXT, false);
            if (inView) button(g, cx + cw - 52, y + 2, 48, 12, "Envoyer", 0xFFFF375F, () -> {
                String err = rebirth.plus.client.Upload.start(f);
                if (err != null) Toasts.push("toast", "Envoi impossible", err, 0xFF5A5A, "✖");
                click();
            });
            y += 18;
        }
        y += 4;
        endScroll(g, y, top, bottom);
    }

    /** tel admin : musiques envoyees par les joueurs */
    private void adminMusic(GuiGraphics g) {
        int top = cy, bottom = cy + ch;
        int y = beginScroll(g, top, bottom);
        Draw.text(g, font, "Musiques des joueurs (500 ◎ chacune)", cx + 2, y, DIM, 0.75f, false);
        y += 12;
        boolean any = false;
        for (String tr : ClientState.tracks) {
            if (!tr.startsWith("joueurs/")) continue;
            any = true;
            Draw.round(g, cx, y, cw, 30, 6, CARD);
            g.drawString(font, Draw.cut(font, Radio.pretty(tr).replace("__", " — "), cw - 10), cx + 5, y + 3, TXT, false);
            boolean inView = y >= top && y + 30 <= bottom;
            int bw = (cw - 16) / 3;
            if (inView) {
                button(g, cx + 4, y + 15, bw, 12, "▶ Écouter", 0xFF2563EB, () -> { Radio.play(tr); click(); });
                button(g, cx + 8 + bw, y + 15, bw, 12, "Supprimer", 0xFFB91C1C, () -> { CompoundTag t = new CompoundTag(); t.putString("t", tr); ClientHooks.action("music_del", t); click(); });
                button(g, cx + 12 + 2 * bw, y + 15, bw, 12, "Suppr. + rembourser", 0xFF7C2D12, () -> { CompoundTag t = new CompoundTag(); t.putString("t", tr); t.putBoolean("refund", true); ClientHooks.action("music_del", t); click(); });
            }
            y += 33;
        }
        if (!any) Draw.text(g, font, "Aucune musique de joueur pour l'instant.", cx + 4, y + 2, FAINT, 0.8f, false);
        endScroll(g, y + 16, top, bottom);
    }

    // ------------------------------------------------------------------ Reglages
    private void settings(GuiGraphics g) {
        CompoundTag me = ClientState.me;
        int w = wide ? Math.min(cw, 360) : cw, x = cx + (cw - w) / 2;
        int y = cy;
        y = toggle(g, x, y, w, "Sons des notifications", Settings.sounds, () -> { Settings.sounds = !Settings.sounds; Settings.save(); });
        if (Settings.sounds) {
            Draw.round(g, x, y, w, 18, 6, CARD);
            Draw.text(g, font, "Volume notifs : " + Settings.notifVolume + " %", x + 6, y + 5, TXT, 0.75f, false);
            button(g, x + w - 40, y + 2, 17, 14, "−", 0xFF5A5A66, () -> { Settings.notifVolume = Math.max(0, Settings.notifVolume - 10); Settings.save(); rebirth.plus.client.Toasts.push("toast", "Test", "Volume " + Settings.notifVolume + " %", 0x30D158, "♪"); });
            button(g, x + w - 20, y + 2, 17, 14, "+", ACC, () -> { Settings.notifVolume = Math.min(100, Settings.notifVolume + 10); Settings.save(); rebirth.plus.client.Toasts.push("toast", "Test", "Volume " + Settings.notifVolume + " %", 0x30D158, "♪"); });
            y += 22;
        }
        y = toggle(g, x, y, w, "Voir les cosmétiques", Settings.cosmetics, () -> { Settings.cosmetics = !Settings.cosmetics; Settings.save(); });
        y = toggle(g, x, y, w, "GPS à l'écran", Settings.hud, () -> { Settings.hud = !Settings.hud; Settings.save(); });
        y = toggle(g, x, y, w, "Partager ma position", me.getBoolean("share"), () -> {
            CompoundTag t = new CompoundTag(); t.putBoolean("on", !me.getBoolean("share"));
            ClientHooks.action("share", t);
        });
        button(g, x, y, w, 20, "✎  Personnaliser (fond, couleurs, icônes, coque…)", ACC, () -> { open("style"); click(); });
        y += 26;
        Draw.wrap(g, font, "Le partage de position montre ton point sur la carte de tes potes.", x + 2, y, w - 4, FAINT, 3);
        y += 34;
        Draw.centered(g, font, "REBIRTH+ 1.2.0  •  THE LAST DANCE", x + w / 2, y, FAINT, 0.75f, false);
    }

    // ------------------------------------------------------------------ Personnaliser
    private void style(GuiGraphics g) {
        final String dev = styleDev;
        CompoundTag st = ClientStyle.of(dev);
        CompoundTag me = ClientState.me;
        int top = cy, bottom = cy + ch;
        int w = Math.min(cw, 420), x = cx + (cw - w) / 2;
        int y = beginScroll(g, x, top, w, bottom);

        // appareil a modifier
        y = section(g, x, y, "Appareil");
        String[][] devs = w < 200 ? new String[][]{{"phone", "Tél."}, {"tablet", "Tab."}, {"pc", "PC"}} : new String[][]{{"phone", "Téléphone"}, {"tablet", "Tablette"}, {"pc", "PC"}};
        int dw = (w - 8) / 3;
        for (int i = 0; i < 3; i++) {
            String d = devs[i][0];
            chip(g, x + i * (dw + 4), y, dw, devs[i][1], d.equals(dev), () -> { styleDev = d; click(); });
        }
        y += 20;

        // fonds d'ecran
        y = section(g, x, y, "Fond d'écran");
        boolean portrait = dev.equals("phone");
        int tw = portrait ? 22 : 56, th = portrait ? 38 : 34;
        if (!portrait && w < 200) { tw = 42; th = 26; }
        int cols = Math.max(1, (w + 4) / (tw + 4));
        List<String> ids = new ArrayList<>();
        Set<String> ownedWp = new HashSet<>(ClientState.strings(ClientState.me, "owned"));
        for (int i = 0; i < Styles.BUILTIN.length; i++) if (i < Styles.EXCLUSIVE_FROM || ownedWp.contains("wp:b:" + i)) ids.add("b:" + i);
        for (CompoundTag t : Wallpapers.gallery()) ids.add("u:" + t.getString("id"));
        String cur = st.getString("wp");
        long now = System.currentTimeMillis();
        for (int i = 0; i < ids.size(); i++) {
            String id = ids.get(i);
            int tx = x + (i % cols) * (tw + 4), ty = y + (i / cols) * (th + 4);
            if (ty + th < top || ty > bottom) continue;
            boolean sel = id.equals(cur);
            Draw.round(g, tx - 1, ty - 1, tw + 2, th + 2, 4, sel ? ACC : LINE);
            Wallpapers.draw(g, id, tx, ty, tw, th, now, false);
            if (hover(tx, ty, tw, th) && ty >= top && ty + th <= bottom) Draw.text(g, font, Draw.cut(font, Wallpapers.name(id), Math.round(tw / 0.6f)), tx + 2, ty + th - 7, 0xFFFFFFFF, 0.6f, true);
            if (ty >= top && ty + th <= bottom) {
                hit(tx, ty, tw, th, () -> { CompoundTag s = st.copy(); s.putString("wp", id); ClientStyle.save(dev, s); click(); });
                if (id.startsWith("u:")) {
                    CompoundTag info = null;
                    for (CompoundTag t : Wallpapers.gallery()) if (id.equals("u:" + t.getString("id"))) info = t;
                    boolean mine = info != null && (Minecraft.getInstance().player != null && info.getString("o").equals(Minecraft.getInstance().player.getStringUUID()) || me.getBoolean("op"));
                    if (mine && hover(tx, ty, tw, th)) {
                        String wid = id.substring(2);
                        button(g, tx + tw - 11, ty + 1, 10, 10, "✕", 0xFFB91C1C, () -> { ClientHooks.action("wp_del", "id", wid); click(); });
                    }
                }
            }
        }
        y += ((ids.size() + cols - 1) / cols) * (th + 4) + 4;
        // fichiers du joueur
        if (localFiles == null) localFiles = Wallpapers.localFiles();
        Draw.round(g, x, y, w, 30, 7, CARD);
        Draw.text(g, font, "Tes images : dossier config/rebirthplus/fonds (PNG)", x + 6, y + 4, TXT, 0.75f, false);
        Draw.text(g, font, "Elles sont réduites puis visibles par tout le serveur.", x + 6, y + 13, DIM, 0.7f, false);
        soft(g, x + 6, y + 20 - 1, 70, 10, "Ouvrir le dossier", () -> Util.getPlatform().openFile(Wallpapers.folder().toFile()));
        soft(g, x + 80, y + 20 - 1, 50, 10, "↻ Actualiser", () -> { localFiles = Wallpapers.localFiles(); click(); });
        y += 34;
        for (Path f : localFiles) {
            Draw.round(g, x, y, w, 16, 5, CARD);
            g.drawString(font, Draw.cut(font, "▣ " + f.getFileName(), w - 70), x + 5, y + 4, TXT, false);
            if (y >= top && y + 16 <= bottom) button(g, x + w - 58, y + 2, 54, 12, "Envoyer", ACC, () -> {
                String err = Wallpapers.upload(f);
                if (err != null) Toasts.push("toast", "Fond non envoyé", err, 0xFF5A5A, "✖");
                click();
            });
            y += 18;
        }
        y += 4;

        // couleurs
        y = section(g, x, y, "Couleurs");
        Draw.round(g, x, y, w, 22, 7, CARD);
        g.drawString(font, "Accent", x + 7, y + 7, TXT, false);
        for (int i = 0; i < Styles.ACCENTS.length; i++) {
            int col = Styles.ACCENTS[i];
            int sx = x + w - 8 - (Styles.ACCENTS.length - i) * 13;
            boolean on = (st.getInt("acc") & 0xFFFFFF) == col;
            Draw.round(g, sx, y + 5, 11, 11, 5, on ? TXT : 0x00000000);
            Draw.round(g, sx + 1, y + 6, 9, 9, 4, 0xFF000000 | col);
            hit(sx, y + 5, 11, 11, () -> { CompoundTag s = st.copy(); s.putInt("acc", col); ClientStyle.save(dev, s); click(); });
        }
        y += 26;
        y = toggle(g, x, y, w, "Mode clair", st.getBoolean("light"), () -> { CompoundTag s = st.copy(); s.putBoolean("light", !st.getBoolean("light")); ClientStyle.save(dev, s); });

        // texte et taille
        y = section(g, x, y, "Texte et taille");
        Draw.round(g, x, y, w, 22, 7, CARD);
        g.drawString(font, "Police", x + 7, y + 7, TXT, false);
        chip(g, x + w - 128, y + 4, 60, "Minecraft", st.getInt("font") == 0, () -> { CompoundTag s = st.copy(); s.putInt("font", 0); ClientStyle.save(dev, s); click(); });
        chip(g, x + w - 64, y + 4, 58, "Fine", st.getInt("font") == 1, () -> { CompoundTag s = st.copy(); s.putInt("font", 1); ClientStyle.save(dev, s); click(); });
        y += 26;
        Draw.round(g, x, y, w, 22, 7, CARD);
        g.drawString(font, "Taille de l'appareil", x + 7, y + 7, TXT, false);
        int z = st.getInt("zoom");
        String zs = z + " %";
        g.drawString(font, zs, x + w - 40 - font.width(zs) / 2, y + 7, TXT, false);
        soft(g, x + w - 72, y + 4, 14, 14, "−", () -> { CompoundTag s = st.copy(); s.putInt("zoom", Math.max(70, z - 10)); ClientStyle.save(dev, s); click(); });
        soft(g, x + w - 20, y + 4, 14, 14, "+", () -> { CompoundTag s = st.copy(); s.putInt("zoom", Math.min(130, z + 10)); ClientStyle.save(dev, s); click(); });
        y += 26;
        y = toggle(g, x, y, w, "Animations", st.getBoolean("anim"), () -> { CompoundTag s = st.copy(); s.putBoolean("anim", !st.getBoolean("anim")); ClientStyle.save(dev, s); });
        y = toggle(g, x, y, w, "Sons de l'interface", st.getBoolean("snd"), () -> { CompoundTag s = st.copy(); s.putBoolean("snd", !st.getBoolean("snd")); ClientStyle.save(dev, s); });

        // widgets
        y = section(g, x, y, "Widgets de l'écran d'accueil");
        List<String> wl = Styles.strings(st, "widgets");
        for (Map.Entry<String, String> e : Styles.WIDGETS.getOrDefault(dev, Map.of()).entrySet()) {
            boolean on = wl.contains(e.getKey());
            y = toggle(g, x, y, w, e.getValue(), on, () -> {
                CompoundTag s = st.copy();
                List<String> l = Styles.strings(s, "widgets");
                if (on) l.remove(e.getKey()); else l.add(e.getKey());
                s.put("widgets", strList(l));
                ClientStyle.save(dev, s);
            });
        }

        // icones
        y = section(g, x, y, "Icônes (ordre et applis cachées)");
        Map<String, String> appNames = Styles.APPS.getOrDefault(dev, Map.of());
        List<String> order = Styles.appOrder(dev, st, appNames.keySet(), false);
        List<String> hidden = Styles.strings(st, "hidden");
        for (int i = 0; i < order.size(); i++) {
            String id = order.get(i);
            boolean hid = hidden.contains(id);
            Draw.round(g, x, y, w, 16, 5, CARD);
            g.drawString(font, Draw.cut(font, appNames.getOrDefault(id, id), w - 80), x + 6, y + 4, hid ? FAINT : TXT, false);
            if (y >= top && y + 16 <= bottom) {
                final int idx = i;
                soft(g, x + w - 62, y + 2, 16, 12, "▲", () -> move(dev, st, order, idx, -1));
                soft(g, x + w - 44, y + 2, 16, 12, "▼", () -> move(dev, st, order, idx, 1));
                button(g, x + w - 26, y + 2, 22, 12, hid ? "＋" : "✕", hid ? 0xFF16A34A : 0xFF6B7280, () -> {
                    CompoundTag s = st.copy();
                    List<String> h = Styles.strings(s, "hidden");
                    if (hid) h.remove(id); else h.add(id);
                    s.put("hidden", strList(h));
                    ClientStyle.save(dev, s); click();
                });
            }
            y += 18;
        }
        if (order.isEmpty()) { Draw.text(g, font, "Ouvre cet appareil une fois pour voir ses applis ici.", x + 4, y, DIM, 0.75f, false); y += 12; }
        Draw.text(g, font, dev.equals("phone") ? "Astuce : sur l'accueil, glisse une icône sur une autre pour les échanger."
                : "Astuce : glisse les icônes du bureau pour les ranger.", x + 2, y + 2, FAINT, 0.7f, false);
        y += 14;

        // coques
        y = section(g, x, y, dev.equals("pc") ? "Couleur du PC" : "Coques");
        Set<String> owned = new HashSet<>(ClientState.strings(me, "owned"));
        String curSkin = st.getString("skin");
        Draw.round(g, x, y, w, 20, 6, CARD);
        g.drawString(font, "D'origine", x + 26, y + 6, TXT, false);
        Draw.round(g, x + 5, y + 4, 16, 12, 3, 0xFF3A3346);
        if (curSkin.isEmpty()) Draw.text(g, font, "✔ posée", x + w - 44, y + 6, 0xFF22C55E, 0.8f, false);
        else if (y >= top && y + 20 <= bottom) soft(g, x + w - 50, y + 3, 46, 14, "Poser", () -> { CompoundTag s = st.copy(); s.putString("skin", ""); ClientStyle.save(dev, s); click(); });
        y += 22;
        for (Styles.Skin sk : Styles.SKINS.values()) {
            if (!sk.device().equals(dev)) continue;
            boolean has = owned.contains(sk.id()), on = sk.id().equals(curSkin);
            Draw.round(g, x, y, w, 20, 6, CARD);
            Draw.roundGradient(g, x + 5, y + 4, 16, 12, 3, sk.c1(), sk.c2());
            g.drawString(font, Draw.cut(font, sk.name(), w - 120), x + 26, y + 6, TXT, false);
            boolean vis = y >= top && y + 20 <= bottom;
            if (on) Draw.text(g, font, "✔ posée", x + w - 44, y + 6, 0xFF22C55E, 0.8f, false);
            else if (has) { if (vis) button(g, x + w - 50, y + 3, 46, 14, "Poser", ACC, () -> { CompoundTag s = st.copy(); s.putString("skin", sk.id()); ClientStyle.save(dev, s); click(); }); }
            else if (sk.price() <= 0) Draw.text(g, font, "★ Passe / succès", x + w - 76, y + 7, 0xFFC69BFF, 0.7f, false);
            else {
                String pr = fmt(sk.price()) + " ◎";
                Draw.text(g, font, pr, x + w - 60 - Math.round(font.width(pr) * 0.8f), y + 7, 0xFFFFB800, 0.8f, false);
                boolean afford = me.getLong("coins") >= sk.price();
                if (vis) button(g, x + w - 54, y + 3, 50, 14, "Acheter", afford ? 0xFF30B47A : 0xFF5A5A66, () -> { ClientHooks.action("buy_skin", "id", sk.id()); click(); });
            }
            y += 22;
        }
        y += 6;
        endScroll(g, y, top, bottom, x + w);
    }

    private void move(String dev, CompoundTag st, List<String> order, int idx, int d) {
        int j = idx + d;
        if (j < 0 || j >= order.size()) return;
        List<String> o = new ArrayList<>(order);
        Collections.swap(o, idx, j);
        CompoundTag s = st.copy();
        s.put("order", strList(o));
        ClientStyle.save(dev, s);
        click();
    }

    static String shopOf(String cosmetic) {
        for (rebirth.plus.Wild.Offer o : rebirth.plus.Wild.OFFERS.values())
            if (o.ref().equals(cosmetic)) return o.shop().equals("explo") ? "Boutique Explo" : "Boutique Nature";
        return "Boutique Tech";
    }

    public static ListTag strList(List<String> l) {
        ListTag t = new ListTag();
        for (String s : l) t.add(StringTag.valueOf(s));
        return t;
    }

    /** outil de captures (developpement) : un petit dessin dans Paint */
    public void paintDemo() { PaintApp.demo(this); }

    // ------------------------------------------------------------------ utilitaires
    public static String myName() {
        String n = ClientState.me.getString("name");
        if (n.isEmpty() && Minecraft.getInstance().player != null) n = Minecraft.getInstance().player.getGameProfile().getName();
        return n;
    }

    public static int nameColor(String n) {
        float h = (n.toLowerCase(Locale.ROOT).hashCode() & 0xFFFF) / 65535f;
        return java.awt.Color.HSBtoRGB(h, 0.55f, 0.95f) | 0xFF000000;
    }

    public static String fmt(long n) {
        String s = Long.toString(Math.abs(n));
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            if (i > 0 && (s.length() - i) % 3 == 0) b.append(' ');
            b.append(s.charAt(i));
        }
        return (n < 0 ? "-" : "") + b;
    }
}
