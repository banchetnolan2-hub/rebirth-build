package rebirth.tech.client.os;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraftforge.registries.ForgeRegistries;
import rebirth.tech.MachineType;
import rebirth.tech.Research;
import rebirth.tech.client.ClientResearch;
import rebirth.tech.client.Ui;

import java.util.*;

/** Appli Guide : sommaire a gauche, page a droite, recherche integree. */
public class GuideView {
    private record Hit(int x, int y, int w, int h, Runnable run) {}

    private final List<Hit> hits = new ArrayList<>();
    private String page = "bienvenue";
    private String section = "Premiers pas";
    private int scroll = 0, maxScroll = 0, navScroll = 0, navMax = 0;
    private EditBox search;
    private int mx, my, x, y, w, h, navW;
    private Font font;
    private final Deque<String> history = new ArrayDeque<>();
    private boolean showNav = false;

    public void open(String id) {
        if (!GuideData.BY_ID.containsKey(id)) return;
        if (!id.equals(page)) history.push(page);
        page = id;
        section = GuideData.BY_ID.get(id).section();
        scroll = 0;
    }

    // ------------------------------------------------------------------ entrees
    public boolean mouseClicked(double px, double py, int b) {
        if (search != null) {
            boolean in = px >= search.getX() - 4 && py >= search.getY() - 3 && px < search.getX() + search.getWidth() && py < search.getY() + 12;
            search.setFocused(in);
            if (in) return true;
        }
        if (b != 0) return false;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hh = hits.get(i);
            if (px >= hh.x && py >= hh.y && px < hh.x + hh.w && py < hh.y + hh.h) { hh.run.run(); return true; }
        }
        return false;
    }

    public boolean mouseScrolled(double px, double py, double d) {
        if (px < x + navW) navScroll = Math.max(0, Math.min(navMax, navScroll - (int) (d * 18)));
        else scroll = Math.max(0, Math.min(maxScroll, scroll - (int) (d * 20)));
        return true;
    }

    public boolean keyPressed(int key, int scan, int mods) {
        if (search != null && search.isFocused()) {
            if (key == 256) { search.setFocused(false); return true; }
            search.keyPressed(key, scan, mods);
            return true;
        }
        if (key == 259 && !history.isEmpty()) { page = history.pop(); scroll = 0; return true; }
        return false;
    }

    public boolean charTyped(char c, int mods) {
        if (search != null && search.isFocused()) { search.charTyped(c, mods); return true; }
        return false;
    }

    public boolean typing() { return search != null && search.isFocused(); }

    private boolean hover(int ax, int ay, int aw, int ah) { return mx >= ax && my >= ay && mx < ax + aw && my < ay + ah; }

    private void hit(int ax, int ay, int aw, int ah, Runnable r) { hits.add(new Hit(ax, ay, aw, ah, r)); }

    // ------------------------------------------------------------------ rendu
    public void render(GuiGraphics g, Font font, int x, int y, int w, int h, int mx, int my) {
        this.font = font; this.x = x; this.y = y; this.w = w; this.h = h; this.mx = mx; this.my = my;
        hits.clear();
        navW = w >= 330 ? Math.min(150, w / 3) : 0;
        if (search == null) {
            search = new EditBox(font, 0, 0, 100, 12, Component.literal("Recherche"));
            search.setBordered(false);
            search.setMaxLength(40);
            search.setHint(Component.literal("Rechercher dans le guide…").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        }
        int sw = navW > 0 ? navW - 4 : w - 22;
        if (navW == 0) {
            boolean hv = hover(x + w - 18, y, 18, 16);
            Ui.round(g, x + w - 18, y, 18, 16, 6, showNav ? OsScreen.ACC : hv ? OsScreen.CARD2 : OsScreen.CARD);
            g.drawCenteredString(font, "☰", x + w - 9, y + 4, showNav ? 0xFFFFFFFF : OsScreen.TXT);
            hit(x + w - 18, y, 18, 16, () -> { showNav = !showNav; navScroll = 0; OsScreen.uiClick(); });
        }
        Ui.round(g, x, y, sw, 16, 8, OsScreen.CARD);
        Ui.outline(g, x, y, sw, 16, 8, search.isFocused() ? OsScreen.ACC : OsScreen.LINE);
        g.drawString(font, "⌕", x + 5, y + 4, OsScreen.DIM, false);
        search.setX(x + 15); search.setY(y + 4); search.setWidth(sw - 20);
        search.setTextColor(OsScreen.TXT);
        search.render(g, mx, my, 0);

        String q = search.getValue();
        if (navW > 0) {
            nav(g, x, y + 20, navW - 4, h - 20, q);
            page(g, x + navW + 4, y, w - navW - 4, h);
        } else if (!q.isBlank() || showNav) {
            nav(g, x, y + 20, w, h - 20, q);
        } else {
            // petit ecran : chips de sections + page
            page(g, x, y + 20, w, h - 20);
        }
    }

    private void nav(GuiGraphics g, int nx, int ny, int nw, int nh, String q) {
        g.enableScissor(nx, ny, nx + nw, ny + nh);
        int yy = ny - navScroll;
        if (!q.isBlank()) {
            List<GuideData.Page> res = GuideData.search(q);
            Ui.text(g, font, res.size() + " résultat" + (res.size() > 1 ? "s" : ""), nx + 2, yy, OsScreen.DIM, 0.7f);
            yy += 10;
            for (GuideData.Page p : res) { yy = navItem(g, p, nx, yy, nw, ny, nh); }
        } else {
            for (String sec : GuideData.SECTIONS) {
                boolean open = sec.equals(section);
                boolean hv = hover(nx, yy, nw, 13) && my >= ny && my < ny + nh;
                Ui.round(g, nx, yy, nw, 13, 4, open ? Ui.alpha(OsScreen.ACC, 0.25f) : hv ? OsScreen.CARD2 : 0);
                g.drawString(font, (open ? "▾ " : "▸ ") + sec, nx + 4, yy + 3, open ? OsScreen.TXT : OsScreen.DIM, false);
                final String s = sec;
                if (yy >= ny && yy + 13 <= ny + nh) hit(nx, yy, nw, 13, () -> { section = s.equals(section) ? "" : s; OsScreen.uiClick(); });
                yy += 15;
                if (open) for (GuideData.Page p : GuideData.PAGES) if (p.section().equals(sec)) yy = navItem(g, p, nx + 6, yy, nw - 6, ny, nh);
            }
        }
        g.disableScissor();
        navMax = Math.max(0, yy + navScroll - (ny + nh));
        if (navScroll > navMax) navScroll = navMax;
    }

    private int navItem(GuiGraphics g, GuideData.Page p, int nx, int yy, int nw, int ny, int nh) {
        boolean cur = p.id().equals(page);
        boolean hv = hover(nx, yy, nw, 12) && my >= ny && my < ny + nh;
        if (cur || hv) Ui.round(g, nx, yy, nw, 12, 4, cur ? Ui.alpha(p.color(), 0.3f) : OsScreen.CARD2);
        Ui.round(g, nx + 3, yy + 4, 3, 4, 1, p.color() | 0xFF000000);
        Ui.text(g, font, Ui.cut(font, p.title(), Math.round((nw - 14) / 0.8f)), nx + 10, yy + 3, cur ? OsScreen.TXT : OsScreen.DIM, 0.8f);
        if (yy >= ny && yy + 12 <= ny + nh) hit(nx, yy, nw, 12, () -> { open(p.id()); search.setValue(""); showNav = false; OsScreen.uiClick(); });
        return yy + 13;
    }

    private void page(GuiGraphics g, int px, int py, int pw, int ph) {
        GuideData.Page p = GuideData.BY_ID.getOrDefault(page, GuideData.PAGES.get(0));
        g.enableScissor(px, py, px + pw, py + ph);
        int yy = py - scroll;
        // en-tete
        Ui.gradient(g, px, yy, pw, 40, 8, Ui.mix(p.color(), 0xFF000000, 0.15f), Ui.mix(p.color(), 0xFF000000, 0.65f));
        Ui.round(g, px + 6, yy + 6, 28, 28, 7, 0x55000000);
        item(g, p.icon(), px + 12, yy + 12, 1f);
        Ui.text(g, font, p.section().toUpperCase(Locale.ROOT), px + 40, yy + 8, 0xCCFFFFFF, 0.7f);
        g.drawString(font, Ui.cut(font, p.title(), pw - 50), px + 40, yy + 19, 0xFFFFFFFF, true);
        if (!history.isEmpty()) {
            boolean hv = hover(px + pw - 40, yy + 4, 36, 12);
            Ui.round(g, px + pw - 40, yy + 4, 36, 12, 5, hv ? 0x66000000 : 0x33000000);
            g.drawCenteredString(font, "‹ Retour", px + pw - 22, yy + 6, 0xFFFFFFFF);
            hit(px + pw - 40, yy + 4, 36, 12, () -> { page = history.pop(); scroll = 0; OsScreen.uiClick(); });
        }
        yy += 46;

        MachineType m = p.machine();
        if (m != null) yy = machineInfo(g, m, px, yy, pw);

        // texte
        for (int i = 0; i < p.text().size(); i++) {
            String line = p.text().get(i);
            boolean tip = m != null && i > 0;
            List<FormattedCharSequence> lines = font.split(Component.literal(line), pw - (tip ? 22 : 8));
            int bh = lines.size() * 10 + 6;
            if (tip) {
                Ui.round(g, px, yy, pw, bh, 6, OsScreen.CARD);
                g.drawString(font, "★", px + 4, yy + 3, OsScreen.AMBER, false);
            }
            for (int k = 0; k < lines.size(); k++) g.drawString(font, lines.get(k), px + (tip ? 18 : 2), yy + 3 + k * 10, tip ? OsScreen.TXT : (i == 0 && m != null ? OsScreen.TXT : OsScreen.DIM), false);
            yy += bh + 3;
        }

        // recette de fabrication
        if (m != null) yy = recipe(g, "rebirthtech:" + m.id, px, yy + 4, pw);

        // pages de la meme section
        yy += 6;
        Ui.text(g, font, "DANS LA MÊME SECTION", px + 2, yy, OsScreen.FAINT, 0.7f);
        yy += 10;
        int bx = px;
        for (GuideData.Page o : GuideData.PAGES) {
            if (!o.section().equals(p.section()) || o == p) continue;
            int bw = Math.min(pw, font.width(o.title()) + 14);
            if (bx + bw > px + pw) { bx = px; yy += 16; }
            boolean hv = hover(bx, yy, bw, 13) && my >= py && my < py + ph;
            Ui.round(g, bx, yy, bw, 13, 6, hv ? OsScreen.CARD2 : OsScreen.CARD);
            g.drawString(font, Ui.cut(font, o.title(), bw - 10), bx + 7, yy + 3, OsScreen.TXT, false);
            if (yy >= py && yy + 13 <= py + ph) hit(bx, yy, bw, 13, () -> { open(o.id()); OsScreen.uiClick(); });
            bx += bw + 4;
        }
        yy += 18;
        g.disableScissor();
        maxScroll = Math.max(0, yy + scroll - (py + ph));
        if (scroll > maxScroll) scroll = maxScroll;
        if (maxScroll > 0) {
            int view = ph, bar = Math.max(14, view * view / (view + maxScroll));
            int by = py + Math.round((view - bar) * (scroll / (float) maxScroll));
            Ui.round(g, px + pw - 2, by, 2, bar, 1, 0x88FFFFFF);
        }
    }

    private int machineInfo(GuiGraphics g, MachineType m, int px, int yy, int pw) {
        List<String[]> stats = new ArrayList<>();
        switch (m.kind) {
            case GENERATOR -> stats.add(new String[]{"Rôle", "Générateur"});
            case BATTERY -> stats.add(new String[]{"Rôle", "Stockage"});
            case PROCESSOR -> stats.add(new String[]{"Rôle", "Transformation"});
            default -> stats.add(new String[]{"Rôle", "Machine spéciale"});
        }
        if (m.capacity > 0) stats.add(new String[]{"Stock d'énergie", OsScreen.rf(m.capacity)});
        if (m.maxIn > 0) stats.add(new String[]{"Entrée max", Ui.num(m.maxIn) + " RF/t"});
        if (m.maxOut > 0) stats.add(new String[]{"Sortie max", Ui.num(m.maxOut) + " RF/t"});
        if (m.slots() > 0) stats.add(new String[]{"Emplacements", m.inputs + " entrée" + (m.inputs > 1 ? "s" : "") + " / " + m.outputs + " sortie" + (m.outputs > 1 ? "s" : "")});
        if (m.multiblock()) stats.add(new String[]{"Structure", (m.radius() * 2 + 1) + "×" + (m.radius() * 2 + 1) + "×" + (m.radius() * 2 + 1)});
        if (m.upgradable()) stats.add(new String[]{"Modules", "Oui"});
        int cols = Math.max(2, Math.min(4, pw / 92)), cw = (pw - 4 * (cols - 1)) / cols;
        for (int i = 0; i < stats.size(); i++) {
            int sx = px + (i % cols) * (cw + 4), sy = yy + (i / cols) * 24;
            Ui.round(g, sx, sy, cw, 21, 6, OsScreen.CARD);
            Ui.text(g, font, stats.get(i)[0], sx + 5, sy + 3, OsScreen.DIM, 0.65f);
            g.drawString(font, Ui.cut(font, stats.get(i)[1], cw - 8), sx + 5, sy + 11, OsScreen.TXT, false);
        }
        yy += ((stats.size() + cols - 1) / cols) * 24 + 2;
        Research.Node n = GuideData.unlockedBy(m.id);
        if (n != null) {
            boolean done = ClientResearch.done.contains(n.id());
            Ui.round(g, px, yy, pw, 16, 6, Ui.alpha(n.color(), 0.18f));
            Ui.round(g, px + 4, yy + 4, 3, 8, 1, n.color() | 0xFF000000);
            String s = (done ? "✔ Débloquée : " : "🔒 Débloquée par la recherche ") + "« " + n.name() + " »" + (done ? "" : " (" + n.cost() + " pts)");
            g.drawString(font, Ui.cut(font, s, pw - 14), px + 11, yy + 4, done ? OsScreen.LIME : OsScreen.TXT, false);
            yy += 20;
        }
        return yy;
    }

    private int recipe(GuiGraphics g, String itemId, int px, int yy, int pw) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return yy;
        ResourceLocation rl = new ResourceLocation(itemId);
        Optional<? extends Recipe<?>> opt = mc.level.getRecipeManager().byKey(rl);
        if (opt.isEmpty()) return yy;
        Recipe<?> r = opt.get();
        Ui.text(g, font, "FABRICATION", px + 2, yy, OsScreen.FAINT, 0.7f);
        yy += 10;
        int cell = 20, gx = px + 4, gy = yy;
        Ui.round(g, px, yy - 4, 3 * cell + 74, 3 * cell + 8, 7, OsScreen.CARD);
        int rw = r instanceof ShapedRecipe s ? s.getWidth() : 3;
        List<Ingredient> ings = r.getIngredients();
        long t = System.currentTimeMillis() / 1000;
        for (int i = 0; i < 9; i++) {
            int cxp = gx + (i % 3) * cell, cyp = gy + (i / 3) * cell;
            Ui.round(g, cxp, cyp, cell - 2, cell - 2, 3, OsScreen.BG1);
            int idx = r instanceof ShapedRecipe ? ((i % 3) < rw ? (i / 3) * rw + (i % 3) : -1) : i;
            if (idx >= 0 && idx < ings.size()) {
                ItemStack[] items = ings.get(idx).getItems();
                if (items.length > 0) renderStack(g, items[(int) (t % items.length)], cxp + 1, cyp + 1);
            }
        }
        g.drawString(font, "→", gx + 3 * cell + 6, gy + cell + 5, OsScreen.DIM, false);
        ItemStack out = r.getResultItem(mc.level.registryAccess());
        Ui.round(g, gx + 3 * cell + 18, gy + cell - 3, 24, 24, 5, OsScreen.BG1);
        renderStack(g, out, gx + 3 * cell + 22, gy + cell + 1);
        if (out.getCount() > 1) g.drawString(font, "×" + out.getCount(), gx + 3 * cell + 44, gy + cell + 5, OsScreen.TXT, false);
        return yy + 3 * cell + 8;
    }

    private static final Map<String, ItemStack> STACKS = new HashMap<>();

    private void item(GuiGraphics g, String id, int ix, int iy, float scale) {
        ItemStack s = STACKS.computeIfAbsent(id, k -> {
            Item it = ForgeRegistries.ITEMS.getValue(new ResourceLocation(k));
            return it == null ? ItemStack.EMPTY : new ItemStack(it);
        });
        if (s.isEmpty()) return;
        g.pose().pushPose();
        g.pose().translate(ix, iy, 0);
        g.pose().scale(scale, scale, 1);
        g.renderItem(s, 0, 0);
        g.pose().popPose();
    }

    private static void renderStack(GuiGraphics g, ItemStack s, int ix, int iy) {
        if (s.isEmpty()) return;
        g.renderItem(s, ix, iy);
    }
}
