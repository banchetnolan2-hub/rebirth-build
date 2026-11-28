package rebirth.tech.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import rebirth.tech.menu.TerminalMenu;
import rebirth.tech.net.TNet;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Terminal de stockage : tous les objets du reseau, avec recherche. */
public class TerminalScreen extends AbstractContainerScreen<TerminalMenu> {
    private record Entry(ItemStack stack, long count) {}

    private static final List<Entry> ITEMS = new ArrayList<>();
    private static final int COLS = 9, ROWS = 6, ACCENT = 0xFF22D3EE;
    private EditBox search;
    private int scroll;
    private final List<Entry> view = new ArrayList<>();
    private Entry hovered;

    public TerminalScreen(TerminalMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = 232;
        inventoryLabelY = TerminalMenu.INV_Y - 11;
    }

    public static void onSync(CompoundTag t) {
        ITEMS.clear();
        ListTag l = t.getList("items", Tag.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) {
            CompoundTag x = l.getCompound(i);
            ITEMS.add(new Entry(ItemStack.of(x.getCompound("i")), x.getLong("n")));
        }
        ITEMS.sort((a, b) -> Long.compare(b.count, a.count));
    }

    @Override
    protected void init() {
        super.init();
        search = new EditBox(font, leftPos + 82, topPos + 6, 84, 10, Component.literal("Recherche"));
        search.setBordered(false);
        search.setTextColor(0xFFFFFFFF);
        search.setHint(Component.literal("Rechercher…").withStyle(ChatFormatting.DARK_GRAY));
        addRenderableWidget(search);
    }

    private void filter() {
        view.clear();
        String q = search == null ? "" : search.getValue().toLowerCase(Locale.ROOT).trim();
        for (Entry e : ITEMS) if (q.isEmpty() || e.stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(q)) view.add(e);
        int maxScroll = Math.max(0, (view.size() + COLS - 1) / COLS - ROWS);
        scroll = Math.max(0, Math.min(scroll, maxScroll));
    }

    private static String compact(long n) {
        if (n >= 1_000_000) return String.format(Locale.ROOT, "%.1fM", n / 1e6);
        if (n >= 10_000) return (n / 1000) + "k";
        if (n >= 1000) return String.format(Locale.ROOT, "%.1fk", n / 1000.0);
        return Long.toString(n);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        filter();
        renderBackground(g);
        super.render(g, mx, my, pt);
        if (hovered != null && menu.getCarried().isEmpty()) {
            List<Component> tip = new ArrayList<>(Screen.getTooltipFromItem(minecraft, hovered.stack));
            tip.add(Component.literal(Ui.num(hovered.count) + " en stock").withStyle(ChatFormatting.AQUA));
            tip.add(Component.literal("Clic : une pile • Clic droit : 1 • Molette : défiler").withStyle(ChatFormatting.DARK_GRAY));
            g.renderComponentTooltip(font, tip, mx, my);
        } else renderTooltip(g, mx, my);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos;
        long now = System.currentTimeMillis();
        Ui.frame(g, x, y, imageWidth, imageHeight, 7, Ui.mix(ACCENT, 0xFF000000, 0.45f), 0xF0161A22, 0xF00B0D12);
        g.fill(x + 7, y + 19, x + imageWidth - 7, y + 20, Ui.alpha(ACCENT, 0.55f));
        int sweep = (int) ((now / 12) % (imageWidth + 60)) - 30;
        g.fill(x + Math.max(7, sweep - 20), y + 19, x + Math.min(imageWidth - 7, sweep + 20), y + 20, 0xCCFFFFFF);
        Ui.round(g, x + 78, y + 4, 92, 13, 6, search != null && search.isFocused() ? Ui.mix(ACCENT, 0xFF000000, 0.5f) : 0xFF22252E);
        g.fill(x + 79, y + 5, x + 169, y + 16, 0xFF0B0D12);

        hovered = null;
        int gy = y + TerminalMenu.GRID_Y - 4;
        for (int r = 0; r < ROWS; r++) for (int c = 0; c < COLS; c++) {
            int sx = x + 8 + c * 18, sy = gy + r * 18;
            Ui.round(g, sx - 1, sy - 1, 18, 18, 3, 0xFF1C2230);
            g.fill(sx, sy, sx + 16, sy + 16, 0xFF0B0D12);
            int idx = (scroll + r) * COLS + c;
            if (idx >= view.size()) continue;
            Entry e = view.get(idx);
            g.renderItem(e.stack, sx, sy);
            String n = compact(e.count);
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            Ui.text(g, font, n, sx + 17 - Math.round(font.width(n) * 0.6f), sy + 11, 0xFFFFFFFF, 0.6f);
            g.pose().popPose();
            if (mx >= sx && my >= sy && mx < sx + 16 && my < sy + 16) { hovered = e; g.fill(sx, sy, sx + 16, sy + 16, 0x55FFFFFF); }
        }
        int rows = Math.max(1, (view.size() + COLS - 1) / COLS);
        if (rows > ROWS) {
            int track = ROWS * 18, bar = Math.max(10, track * ROWS / rows);
            int by = gy + (track - bar) * scroll / Math.max(1, rows - ROWS);
            g.fill(x + 170, gy, x + 172, gy + track, 0xFF1C2230);
            g.fill(x + 170, by, x + 172, by + bar, ACCENT);
        }
        for (Slot s : menu.slots) {
            Ui.round(g, x + s.x - 1, y + s.y - 1, 18, 18, 3, 0xFF1C1B26);
            g.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, 0xFF121119);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, "▦ Stockage", 8, 6, 0xFFFFFFFF, false);
        g.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0xFF8E8BA0, false);
        long total = ITEMS.stream().mapToLong(e -> e.count).sum();
        String s = ITEMS.size() + " types • " + compact(total) + " objets";
        Ui.text(g, font, s, imageWidth - 8 - Math.round(font.width(s) * 0.7f), inventoryLabelY + 1, 0xFF6B7A90, 0.7f);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        int gx = leftPos + 8, gy = topPos + TerminalMenu.GRID_Y - 4;
        if (mx >= gx && mx < gx + COLS * 18 && my >= gy && my < gy + ROWS * 18) {
            if (!menu.getCarried().isEmpty()) { TNet.server(new TNet.TermAction(2, ItemStack.EMPTY)); return true; }
            int c = (int) ((mx - gx) / 18), r = (int) ((my - gy) / 18);
            int idx = (scroll + r) * COLS + c;
            if (idx < view.size()) TNet.server(new TNet.TermAction(b == 1 ? 1 : Screen.hasShiftDown() ? 0 : 3, view.get(idx).stack));
            return true;
        }
        return super.mouseClicked(mx, my, b);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double d) {
        scroll = Math.max(0, scroll - (int) Math.signum(d));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int sc, int mods) {
        if (search != null && search.isFocused()) {
            if (key == 256) { onClose(); return true; }
            search.keyPressed(key, sc, mods);
            return true;
        }
        return super.keyPressed(key, sc, mods);
    }

    @Override
    public void removed() {
        super.removed();
        ITEMS.clear();
    }
}
