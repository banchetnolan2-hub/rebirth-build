package rebirth.trade.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import rebirth.trade.block.ScreenBE;

import java.util.ArrayList;
import java.util.List;

/**
 * Reglages d'un ecran geant : modeles en un clic, pages (jusqu'a 4), disposition (1, 2 ou 4 zones),
 * contenu de chaque zone, couleur, taille du texte, duree des pages, bandeau des cours.
 */
public class ScreenConfigScreen extends Screen {
    static final String[][] WIDGETS = {{"chart", "Graphique d'une valeur"}, {"grid", "Toutes les valeurs"}, {"movers", "Hausses et baisses"},
            {"news", "Actualités"}, {"rank", "Classement"}, {"clock", "Horloge"}, {"text", "Texte libre"}, {"ticker", "Bandeau défilant"}};
    static final String[] COLORS = {"Bleu", "Vert", "Or", "Violet", "Rouge", "Turquoise", "Orange", "Rose"};

    private final long pos;
    private final int sw, sh;
    private final List<String> ids = new ArrayList<>();
    private CompoundTag cfg;
    private int page = 0;
    private final List<EditBox> texts = new ArrayList<>();

    public ScreenConfigScreen(CompoundTag t) {
        super(Component.literal("Écran géant"));
        pos = t.getLong("pos");
        sw = t.getInt("w"); sh = t.getInt("h");
        cfg = t.getCompound("cfg").copy();
        for (Tag x : t.getList("ids", Tag.TAG_STRING)) ids.add(x.getAsString());
        if (ids.isEmpty()) ids.add("MINR");
        if (pages().isEmpty()) cfg = ScreenBE.defaults();
    }

    private ListTag pages() { return cfg.getList("pages", Tag.TAG_COMPOUND); }

    private CompoundTag pg() { return pages().getCompound(Math.min(page, pages().size() - 1)); }

    private ListTag zones() {
        CompoundTag p = pg();
        ListTag z = p.getList("z", Tag.TAG_COMPOUND);
        while (z.size() < 4) z.add(ScreenBE.zone("chart", ids.get(0)));
        p.put("z", z);
        return z;
    }

    @Override
    protected void init() { rebuild(); }

    private void rebuild() {
        clearWidgets();
        texts.clear();
        int cx = width / 2, y = 30;
        // modeles prets a l'emploi
        String[][] presets = {{"salle", "Salle des marchés"}, {"bandeau", "Bandeau des cours"}, {"valeur", "Une valeur en grand"}, {"actus", "Actus + classement"}};
        int pw = 120, px = cx - (presets.length * (pw + 4)) / 2;
        for (String[] p : presets) {
            addRenderableWidget(Button.builder(Component.literal(p[1]), b -> { preset(p[0]); rebuild(); })
                    .bounds(px, y, pw, 18).tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Remplace tous les réglages par ce modèle"))).build());
            px += pw + 4;
        }
        y += 30;
        // pages
        int n = pages().size();
        int bx = cx - 160;
        for (int i = 0; i < n; i++) {
            int pi = i;
            addRenderableWidget(Button.builder(Component.literal((pi == page ? "▶ " : "") + "Page " + (pi + 1)), b -> { page = pi; rebuild(); }).bounds(bx + i * 66, y, 62, 18).build());
        }
        if (n < 4) addRenderableWidget(Button.builder(Component.literal("+ Page"), b -> { ListTag p = pages(); p.add(pg().copy()); cfg.put("pages", p); page = p.size() - 1; rebuild(); }).bounds(bx + n * 66, y, 50, 18).build());
        if (n > 1) addRenderableWidget(Button.builder(Component.literal("Supprimer la page"), b -> { ListTag p = pages(); p.remove(page); cfg.put("pages", p); page = Math.max(0, page - 1); rebuild(); }).bounds(cx + 60, y, 100, 18).build());
        y += 26;
        // disposition
        int lay = Math.max(1, pg().getInt("lay"));
        String[][] lays = {{"1", "1 zone"}, {"2", "2 zones"}, {"4", "4 zones"}};
        for (int i = 0; i < 3; i++) {
            int l = Integer.parseInt(lays[i][0]);
            addRenderableWidget(Button.builder(Component.literal((lay == l ? "● " : "") + lays[i][1]), b -> { pg().putInt("lay", l); rebuild(); }).bounds(cx - 160 + i * 70, y, 66, 18).build());
        }
        y += 26;
        // zones
        ListTag z = zones();
        for (int i = 0; i < lay; i++) {
            CompoundTag zn = z.getCompound(i);
            int zi = i, zy = y + i * 24;
            addRenderableWidget(Button.builder(Component.literal("Zone " + (i + 1) + " : " + widgetName(zn.getString("w"))), b -> { cycleWidget(zn); rebuild(); }).bounds(cx - 160, zy, 170, 20).build());
            switch (zn.getString("w")) {
                case "chart" -> {
                    addRenderableWidget(Button.builder(Component.literal("◀"), b -> { cycleAsset(zn, -1); rebuild(); }).bounds(cx + 14, zy, 16, 20).build());
                    addRenderableWidget(Button.builder(Component.literal(zn.getString("a")), b -> { cycleAsset(zn, 1); rebuild(); }).bounds(cx + 32, zy, 54, 20).build());
                    addRenderableWidget(Button.builder(Component.literal("▶"), b -> { cycleAsset(zn, 1); rebuild(); }).bounds(cx + 88, zy, 16, 20).build());
                    addRenderableWidget(Button.builder(Component.literal(zn.getString("tf").equals("h") ? "48 h" : "60 min"), b -> { zn.putString("tf", zn.getString("tf").equals("h") ? "m" : "h"); rebuild(); }).bounds(cx + 108, zy, 52, 20).build());
                }
                case "text" -> {
                    EditBox e = new EditBox(font, cx + 14, zy, 146, 20, Component.literal("Texte"));
                    e.setMaxLength(40);
                    e.setValue(zn.getString("txt"));
                    e.setResponder(s -> zn.putString("txt", s));
                    addRenderableWidget(e);
                    texts.add(e);
                }
                default -> {}
            }
        }
        y += 4 * 24 + 4;
        // reglages generaux
        int acc = Math.floorMod(cfg.getInt("acc"), COLORS.length), size = Math.max(1, Math.min(4, cfg.getInt("size"))), dur = Math.max(3, cfg.getInt("dur")), spd = cfg.getInt("spd");
        addRenderableWidget(Button.builder(Component.literal("Couleur : " + COLORS[acc]), b -> { cfg.putInt("acc", (acc + 1) % COLORS.length); rebuild(); }).bounds(cx - 160, y, 104, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Texte : x" + size), b -> { cfg.putInt("size", size % 4 + 1); rebuild(); })
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Agrandis le texte sur les très grands écrans"))).bounds(cx - 52, y, 104, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Pages : " + dur + " s"), b -> { int[] d = {5, 10, 15, 30, 60}; int k = 0; for (int i = 0; i < d.length; i++) if (d[i] == dur) k = i; cfg.putInt("dur", d[(k + 1) % d.length]); rebuild(); })
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Temps avant de passer à la page suivante"))).bounds(cx + 56, y, 104, 20).build());
        y += 24;
        addRenderableWidget(Button.builder(Component.literal("Bandeau en bas : " + (cfg.getBoolean("bar") ? "oui" : "non")), b -> { cfg.putBoolean("bar", !cfg.getBoolean("bar")); rebuild(); }).bounds(cx - 160, y, 156, 20).build());
        String[] sp = {"lent", "normal", "rapide"};
        addRenderableWidget(Button.builder(Component.literal("Défilement : " + sp[Math.max(0, Math.min(2, spd))]), b -> { cfg.putInt("spd", (spd + 1) % 3); rebuild(); }).bounds(cx + 4, y, 156, 20).build());
        y += 30;
        addRenderableWidget(Button.builder(Component.literal("✔ Enregistrer"), b -> save()).bounds(cx - 160, y, 156, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Annuler"), b -> onClose()).bounds(cx + 4, y, 156, 20).build());
    }

    private String widgetName(String w) { for (String[] x : WIDGETS) if (x[0].equals(w)) return x[1]; return w; }

    private void cycleWidget(CompoundTag zn) {
        int k = 0;
        for (int i = 0; i < WIDGETS.length; i++) if (WIDGETS[i][0].equals(zn.getString("w"))) k = i;
        zn.putString("w", WIDGETS[(k + 1) % WIDGETS.length][0]);
    }

    private void cycleAsset(CompoundTag zn, int d) {
        int k = Math.max(0, ids.indexOf(zn.getString("a")));
        zn.putString("a", ids.get(Math.floorMod(k + d, ids.size())));
    }

    private void preset(String id) {
        CompoundTag c = new CompoundTag();
        ListTag pages = new ListTag();
        switch (id) {
            case "bandeau" -> { pages.add(page(1, "ticker", "text")); c.putBoolean("bar", false); c.putInt("spd", 1); }
            case "valeur" -> { pages.add(page(1, "chart")); c.putBoolean("bar", true); }
            case "actus" -> { pages.add(page(2, "news", "rank")); c.putBoolean("bar", true); }
            default -> { pages.add(page(4, "chart", "movers", "news", "clock")); pages.add(page(1, "grid")); pages.add(page(2, "rank", "news")); c.putBoolean("bar", true); }
        }
        c.put("pages", pages);
        c.putInt("acc", cfg.getInt("acc")); c.putInt("dur", 15); c.putInt("size", sw * sh >= 24 ? 2 : 1);
        if (!c.contains("spd")) c.putInt("spd", 1);
        cfg = c;
        page = 0;
    }

    private CompoundTag page(int lay, String... w) {
        CompoundTag p = new CompoundTag();
        p.putInt("lay", lay);
        ListTag z = new ListTag();
        for (int i = 0; i < 4; i++) z.add(ScreenBE.zone(i < w.length ? w[i] : "chart", ids.get(Math.min(i, ids.size() - 1))));
        p.put("z", z);
        return p;
    }

    private void save() {
        CompoundTag a = new CompoundTag();
        a.putLong("pos", pos);
        a.put("cfg", cfg);
        TradeClient.act("screen_cfg", a);
        onClose();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        g.drawCenteredString(font, "Écran géant " + sw + " × " + sh + " blocs", width / 2, 8, 0xFFFACC15);
        g.drawCenteredString(font, "Choisis un modèle, ou règle chaque page et chaque zone toi-même", width / 2, 18, 0xFF8A93AB);
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    static ListTag strings(List<String> l) { ListTag t = new ListTag(); for (String s : l) t.add(StringTag.valueOf(s)); return t; }
}
