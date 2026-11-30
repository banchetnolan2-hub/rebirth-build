package rebirth.tech.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import rebirth.tech.MachineType;
import rebirth.tech.be.MachineBE;
import rebirth.tech.item.SimpleItems;
import rebirth.tech.logic.Multiblock;
import rebirth.tech.logic.Recipes;
import rebirth.tech.menu.MachineMenu;

import java.util.ArrayList;
import java.util.List;

/** Interface commune des machines, dessinee entierement en code (style neon REBIRTH, v2 animee). */
public class MachineScreen extends AbstractContainerScreen<MachineMenu> {
    private final MachineType type;
    private final int accent;
    private final long opened = System.currentTimeMillis();
    private boolean schema;
    private int layer;

    public MachineScreen(MachineMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.type = menu.type;
        this.accent = type.color | 0xFF000000;
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = imageHeight - 94;
        layer = type.radius();
    }

    private net.minecraft.client.gui.components.EditBox urlBox;

    @Override
    protected void init() {
        super.init();
        if (type.upgradable()) leftPos -= 14;
        if (type == MachineType.SOUND) {
            urlBox = new net.minecraft.client.gui.components.EditBox(font, leftPos + 26, topPos + 18, 114, 12, Component.literal("Lien"));
            urlBox.setMaxLength(300);
            urlBox.setHint(Component.literal("Lien YouTube / MP3"));
            addRenderableWidget(urlBox);
        }
    }

    // ------------------------------------------------------------------ v9 : boutons (sono, lance-feux, distributeur)
    private void cfg(String action, net.minecraft.nbt.CompoundTag t) {
        rebirth.tech.net.TNet.server(new rebirth.tech.net.TNet.MachineCfg(menu.be.getBlockPos(), action, t));
        click();
    }

    private void cfg(String action) { cfg(action, new net.minecraft.nbt.CompoundTag()); }

    private void cfgInt(String action, String k, int v) { var t = new net.minecraft.nbt.CompoundTag(); t.putInt(k, v); cfg(action, t); }

    private void addUrl() {
        if (urlBox == null || urlBox.getValue().isBlank()) return;
        var t = new net.minecraft.nbt.CompoundTag();
        t.putString("url", urlBox.getValue().trim());
        cfg("add", t);
        urlBox.setValue("");
    }

    @Override
    public boolean keyPressed(int k, int s, int m) {
        if (urlBox != null && urlBox.isFocused()) {
            if (k == 256) { urlBox.setFocused(false); return true; }
            if (k == 257 || k == 335) { addUrl(); return true; }
            urlBox.keyPressed(k, s, m);
            return true;
        }
        return super.keyPressed(k, s, m);
    }

    /** zones cliquables des machines v9 (coordonnees relatives a l'interface) */
    private boolean v9Click(int mx, int my, int b) {
        MachineBE be = menu.be;
        switch (type) {
            case LAUNCHER -> {
                for (int i = 0; i < 4; i++) if (in(mx, my, 26 + i * 36, 18, 34, 12)) { cfgInt("mode", "v", i); return true; }
                if (in(mx, my, 80, 46, 70, 20)) { cfg("fire"); return true; }
            }
            case SOUND -> {
                if (in(mx, my, 142, 18, 26, 12)) { addUrl(); return true; }
                for (int i = 0; i < Math.min(4, be.urls.size()); i++) {
                    int idx = soundFirst() + i;
                    if (idx >= be.urls.size()) break;
                    if (in(mx, my, 158, 33 + i * 8, 10, 8)) { cfgInt("remove", "i", idx); return true; }
                    if (in(mx, my, 26, 33 + i * 8, 130, 8)) { cfgInt("play", "i", idx); return true; }
                }
                int[][] btn = soundButtons();
                String[] act = {"prev", be.playing ? "stop" : "play", "next", "shuffle", "screens", "voldown", "volup"};
                for (int i = 0; i < btn.length; i++) if (in(mx, my, btn[i][0], 64, btn[i][1], 9)) {
                    if (act[i].equals("voldown")) cfgInt("volume", "v", be.volume - 10);
                    else if (act[i].equals("volup")) cfgInt("volume", "v", be.volume + 10);
                    else cfg(act[i]);
                    return true;
                }
            }
            case VENDING -> {
                var l = rebirth.tech.logic.Recipes9.products();
                for (int i = 0; i < Math.min(12, l.size()); i++) {
                    int cx = 26 + (i % 3) * 48, cy = 18 + (i / 3) * 13;
                    if (in(mx, my, cx, cy, 46, 12)) { cfgInt("buy", "i", i); return true; }
                }
            }
            default -> {}
        }
        return false;
    }

    private int soundFirst() {
        int n = menu.be.urls.size();
        return Math.max(0, Math.min(n - 4, menu.be.songIndex - 1));
    }

    /** x et largeur des boutons de la sono */
    private static int[][] soundButtons() {
        return new int[][]{{26, 16}, {44, 16}, {62, 16}, {82, 22}, {106, 26}, {136, 12}, {156, 12}};
    }

    private void button(GuiGraphics g, int x, int y, int w, int h, String label, boolean on, boolean enabled, int mx, int my) {
        boolean hv = enabled && in(mx, my, x, y, w, h);
        int bg = !enabled ? 0xFF1A1922 : on ? Ui.mix(accent, 0xFF000000, 0.35f) : hv ? 0xFF3A3846 : 0xFF24222E;
        Ui.round(g, x, y, w, h, 3, bg);
        if (on) Ui.round(g, x, y + h - 1, w, 1, 0, accent);
        float sc = h >= 14 ? 1f : 0.7f;
        int tw = Math.round(font.width(label) * sc);
        Ui.text(g, font, label, x + (w - tw) / 2, y + (h - Math.round(8 * sc)) / 2 + 1, enabled ? 0xFFFFFFFF : 0xFF55525F, sc);
    }

    private void v9Labels(GuiGraphics g, int mx, int my) {
        MachineBE be = menu.be;
        switch (type) {
            case LAUNCHER -> {
                for (int i = 0; i < 4; i++) {
                    boolean unl = (be.clientUnlocked & (1 << i)) != 0;
                    button(g, 26 + i * 36, 18, 34, 12, MachineBE.FW_SHORT[i], be.fwMode == i, unl, mx, my);
                }
                button(g, 80, 46, 70, 20, "✦ LANCER", false, true, mx, my);
                Ui.text(g, font, (be.fwMode == 0 ? "Papier" : "Poudre") + " + colorant", 25, 44, 0xFF8E8BA0, 0.55f);
                Ui.text(g, font, "ou un signal redstone", 82, 36, 0xFF6B6880, 0.6f);
                String info = be.fwMode == 0 ? "1 papier par spectacle" : be.fwMode == 1 ? "1 poudre = 1 fusée" : be.fwMode == 2 ? "5 poudres" : "16 poudres";
                Ui.text(g, font, info, 82, 68 - 1, 0xFF6B6880, 0.55f);
            }
            case SOUND -> {
                button(g, 142, 18, 26, 12, "+", false, true, mx, my);
                if (be.urls.isEmpty()) Ui.text(g, font, "Aucune musique : colle un lien puis +", 26, 36, 0xFF6B6880, 0.65f);
                for (int i = 0; i < Math.min(4, be.urls.size()); i++) {
                    int idx = soundFirst() + i;
                    if (idx >= be.urls.size()) break;
                    boolean cur = idx == be.songIndex;
                    int ly = 33 + i * 8;
                    if (cur) Ui.round(g, 25, ly - 1, 132, 8, 2, Ui.alpha(accent, 0.25f));
                    String u = be.urls.get(idx).replace("https://", "").replace("http://", "").replace("www.", "");
                    Ui.text(g, font, Ui.cut(font, (cur && be.playing ? "♪ " : (idx + 1) + ". ") + u, 180), 27, ly, cur ? 0xFFFFFFFF : 0xFFB8B5C8, 0.65f);
                    Ui.text(g, font, "✖", 160, ly, in(mx, my, 158, ly, 10, 8) ? 0xFFF87171 : 0xFF6B6880, 0.65f);
                }
                int[][] b = soundButtons();
                boolean pl = (be.clientUnlocked & 1) != 0, sc = (be.clientUnlocked & 2) != 0;
                button(g, b[0][0], 64, b[0][1], 9, "◀◀", false, be.urls.size() > 1, mx, my);
                button(g, b[1][0], 64, b[1][1], 9, be.playing ? "■" : "▶", be.playing, !be.urls.isEmpty(), mx, my);
                button(g, b[2][0], 64, b[2][1], 9, "▶▶", false, be.urls.size() > 1, mx, my);
                button(g, b[3][0], 64, b[3][1], 9, "Aléa", be.shuffle, pl, mx, my);
                button(g, b[4][0], 64, b[4][1], 9, "Écrans", be.screens && sc, sc, mx, my);
                button(g, b[5][0], 64, b[5][1], 9, "-", false, true, mx, my);
                Ui.text(g, font, be.volume + "", 149 - Math.round(font.width(be.volume + "") * 0.6f) / 2, 66, 0xFFFFFFFF, 0.6f);
                button(g, b[6][0], 64, b[6][1], 9, "+", false, true, mx, my);
                Ui.text(g, font, be.urls.size() + " / " + (pl ? 10 : 1) + " liens  •  rayon " + be.clientRadius + " blocs", 26, 56, 0xFF6B6880, 0.6f);
            }
            case VENDING -> {
                var l = rebirth.tech.logic.Recipes9.products();
                net.minecraft.world.item.ItemStack hoverItem = null;
                String hoverTxt = null;
                for (int i = 0; i < Math.min(12, l.size()); i++) {
                    var p = l.get(i);
                    int cx = 26 + (i % 3) * 48, cy = 18 + (i / 3) * 13;
                    boolean unl = (be.clientUnlocked & (1 << i)) != 0, hv = in(mx, my, cx, cy, 46, 12);
                    Ui.round(g, cx, cy, 46, 12, 3, !unl ? 0xFF15141C : hv ? 0xFF3A3846 : 0xFF24222E);
                    var st = new net.minecraft.world.item.ItemStack(rebirth.tech.logic.Recipes9.item(p.item()));
                    g.pose().pushPose();
                    g.pose().translate(cx + 1, cy + 1, 0);
                    g.pose().scale(0.62f, 0.62f, 1);
                    g.renderItem(st, 0, 0);
                    g.pose().popPose();
                    Ui.text(g, font, unl ? p.price() + " p" : "—", cx + 14, cy + 3, unl ? 0xFFFACC15 : 0xFF55525F, 0.65f);
                    if (hv) { hoverItem = st; hoverTxt = p.name() + (unl ? "  —  " + p.price() + " pièces" : "  (recherche requise)"); }
                }
                if (hoverTxt != null) Ui.text(g, font, hoverTxt, 26, 63, 0xFFFFFFFF, 0.62f);
                else Ui.text(g, font, "Clic = acheter avec tes pièces REBIRTH+", 26, 63, 0xFF6B6880, 0.62f);
            }
            case GREENHOUSE -> {
                Ui.text(g, font, "Graine", 22, 20, 0xFF8E8BA0, 0.6f);
                Ui.text(g, font, "Engrais", 22, 44, 0xFF8E8BA0, 0.6f);
                if (menu.rate() > 0) Ui.text(g, font, "-" + Ui.num(menu.rate()) + " RF/t", 64, 48, 0xFF6B6880, 0.7f);
            }
            default -> {}
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        if (schema) renderSchema(g, mx, my);
        renderTooltip(g, mx, my);
        if (type.capacity > 0 && in(mx, my, 8, 17, 12, 52)) {
            List<Component> tip = new ArrayList<>();
            tip.add(Component.literal(Ui.num(menu.energy()) + " / " + Ui.num(menu.capacity()) + " RF"));
            if (menu.rate() != 0) tip.add(Component.literal((type.kind == MachineType.Kind.GENERATOR ? "+" : "-") + Ui.num(menu.rate()) + " RF/t").withStyle(ChatFormatting.GRAY));
            g.renderComponentTooltip(font, tip, mx, my);
        }
        if (type.tank && in(mx, my, 158, 17, 10, 52)) g.renderTooltip(font, Component.literal("Eau : " + Ui.num(menu.tank()) + " / " + Ui.num(MachineBE.TANK_MAX) + " mB"), mx, my);
        if (type.upgradable() && in(mx, my, 178, 8, 26, 74) && hoveredSlot == null)
            g.renderComponentTooltip(font, List.of(Component.literal("Modules d'amélioration").withStyle(ChatFormatting.GOLD),
                    Component.literal("Vitesse, efficacité, rendement").withStyle(ChatFormatting.GRAY),
                    Component.literal("Jusqu'à 8 par case").withStyle(ChatFormatting.DARK_GRAY)), mx, my);
    }

    private boolean in(int mx, int my, int x, int y, int w, int h) {
        int ax = leftPos + x, ay = topPos + y;
        return mx >= ax && my >= ay && mx < ax + w && my < ay + h;
    }

    @Override
    protected boolean hasClickedOutside(double mx, double my, int l, int t, int b) {
        return super.hasClickedOutside(mx, my, l, t, b) && !(type.upgradable() && in((int) mx, (int) my, 176, 4, 32, 82));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (b == 0 && v9Click((int) mx, (int) my, b)) return true;
        if (type.multiblock()) {
            if (in((int) mx, (int) my, imageWidth - 46, 3, 40, 10)) { schema = !schema; click(); return true; }
            if (schema) {
                if (in((int) mx, (int) my, 26, 18, 12, 12)) { layer = Math.max(0, layer - 1); click(); return true; }
                if (in((int) mx, (int) my, 120, 18, 12, 12)) { layer = Math.min(type.radius() * 2, layer + 1); click(); return true; }
            }
        }
        return super.mouseClicked(mx, my, b);
    }

    private void click() { Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.4f, 0.3f)); }

    // ------------------------------------------------------------------ fond
    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos;
        long now = System.currentTimeMillis();
        float intro = Math.min(1, (now - opened) / 250f);
        float pulse = 0.55f + 0.25f * (float) Math.sin(now / 400.0);
        for (int i = 3; i >= 1; i--) Ui.round(g, x - i * 2, y - i * 2, imageWidth + i * 4, imageHeight + i * 4, 9 + i * 2, Ui.alpha(accent, 0.05f * pulse * intro));
        Ui.frame(g, x, y, imageWidth, imageHeight, 7, Ui.mix(accent, 0xFF000000, 0.5f - 0.2f * pulse), 0xF0181622, 0xF00C0B12);
        for (int gx = x + 8; gx < x + imageWidth - 6; gx += 8) g.fill(gx, y + 17, gx + 1, y + 78, 0x08FFFFFF);
        g.fill(x + 7, y + 15, x + imageWidth - 7, y + 16, Ui.alpha(accent, 0.55f));
        int sweep = (int) ((now / 12) % (imageWidth + 60)) - 30;
        g.fill(x + Math.max(7, sweep - 20), y + 15, x + Math.min(imageWidth - 7, sweep + 20), y + 16, 0xCCFFFFFF);
        int scan = (int) ((now / 25) % 64);
        g.fill(x + 7, y + 16 + scan, x + imageWidth - 7, y + 17 + scan, Ui.alpha(accent, 0.07f));

        if (type.upgradable()) {
            Ui.frame(g, x + 176, y + 6, 30, 76, 6, Ui.mix(0xFFFACC15, 0xFF000000, 0.5f), 0xF01A1824, 0xF00E0D15);
            Ui.text(g, font, "MOD", x + 183, y + 10, 0xFFFACC15, 0.75f);
        }

        for (Slot s : menu.slots) {
            boolean machine = s.index < type.slots();
            boolean upgrade = s.x >= 180;
            int sx = x + s.x - 1, sy = y + s.y - 1;
            int border = upgrade ? 0xFF6B5A1E : machine ? Ui.mix(accent, 0xFF0A0A10, 0.75f) : 0xFF1C1B26;
            Ui.round(g, sx, sy, 18, 18, 3, border);
            g.fill(sx + 1, sy + 1, sx + 17, sy + 17, machine || upgrade ? 0xFF0B0B12 : 0xFF121119);
        }
        ghost(g, x, y);

        if (type.capacity > 0) {
            int ex = x + 8, ey = y + 17, eh = 52;
            Ui.round(g, ex - 1, ey - 1, 14, eh + 2, 3, 0xFF2A2838);
            g.fill(ex, ey, ex + 12, ey + eh, 0xFF07070B);
            int cap = Math.max(1, menu.capacity());
            int fill = (int) ((long) eh * menu.energy() / cap);
            for (int i = 0; i < fill; i++) {
                float t = i / (float) eh;
                g.fill(ex + 1, ey + eh - 1 - i, ex + 11, ey + eh - i, Ui.mix(0xFFE11D48, 0xFF22D3EE, t));
            }
            if (fill > 0) {
                int glow = (int) ((now / 40) % Math.max(1, fill));
                g.fill(ex + 1, ey + eh - 1 - glow, ex + 11, ey + eh - glow, 0x88FFFFFF);
                if (menu.rate() > 0 && type.kind == MachineType.Kind.GENERATOR) {
                    int b = (int) ((now / 30) % eh);
                    g.fill(ex + 4, ey + eh - b - 4, ex + 8, ey + eh - b, 0x66FFFFFF);
                }
            }
            for (int i = 1; i < 6; i++) g.fill(ex, ey + i * eh / 6, ex + 3, ey + i * eh / 6 + 1, 0x55FFFFFF);
        }

        if (type.tank) {
            int tx = x + 158, ty = y + 17, th = 52;
            Ui.round(g, tx - 1, ty - 1, 12, th + 2, 3, 0xFF2A2838);
            g.fill(tx, ty, tx + 10, ty + th, 0xFF07070B);
            int f = th * menu.tank() / MachineBE.TANK_MAX;
            if (f > 0) g.fill(tx + 1, ty + th - f, tx + 9, ty + th, 0xFF2563EB);
            if (f > 2) {
                int wave = (int) (now / 120 % 8);
                for (int i = 0; i < 8; i++) g.fill(tx + 1 + i, ty + th - f - ((i + wave) % 4 == 0 ? 1 : 0), tx + 2 + i, ty + th - f + 1, 0xFF93C5FD);
            }
        }

        int prog = menu.progress(), max = Math.max(1, menu.maxProgress());
        switch (type.kind) {
            case PROCESSOR, RESEARCH, MOBFARM, GREENHOUSE -> {
                int ax = switch (type) { case ASSEMBLER -> 86; case RESEARCH -> 62; case RECYCLER, MOB_FARM, GREENHOUSE -> 64; case ASSEMBLY_LINE -> 84; default -> 79; };
                int ay = type == MachineType.RESEARCH ? 30 : 35;
                int aw = switch (type) { case ASSEMBLER -> 40; case RESEARCH -> 52; case RECYCLER, MOB_FARM, GREENHOUSE -> 26; case ASSEMBLY_LINE -> 26; default -> 28; };
                arrow(g, x + ax, y + ay + 4, aw, prog / (float) max, now);
            }
            case GENERATOR -> {
                if (type.inputs > 0) {
                    float f = prog / (float) max;
                    int fx = x + 144, fy = y + 34, fh = 14;
                    Ui.round(g, fx, fy, 16, fh, 3, 0xFF15141D);
                    int h = Math.round(fh * f);
                    boolean big = type == MachineType.FUSION || type == MachineType.ANTIMATTER;
                    if (h > 0) Ui.gradient(g, fx + 2, fy + fh - h, 12, h, 2, big ? 0xFFE879F9 : 0xFFFFD34D, big ? 0xFF7C3AED : 0xFFE11D48);
                }
            }
            case PAD, TESLA -> {
                int cx = x + 130, cy = y + 40;
                for (int i = 0; i < 12; i++) {
                    double a = now / 300.0 + i * Math.PI / 6;
                    int px = cx + (int) Math.round(Math.cos(a) * 14), py = cy + (int) Math.round(Math.sin(a) * 6);
                    g.fill(px, py, px + 2, py + 2, Ui.alpha(accent, menu.status() == MachineBE.WORKING ? 0.9f : 0.3f));
                }
            }
            default -> {}
        }
    }

    /** objet fantome dans la sortie : ce que la machine va produire */
    private void ghost(GuiGraphics g, int x, int y) {
        if (type.kind != MachineType.Kind.PROCESSOR || type == MachineType.ASSEMBLER || type == MachineType.RECYCLER) return;
        var lvl = Minecraft.getInstance().level;
        if (lvl == null) return;
        ItemStack in = menu.be.inv.getStackInSlot(0);
        if (in.isEmpty() || !menu.be.inv.getStackInSlot(type.inputs).isEmpty()) return;
        ItemStack out = switch (type) {
            case CRUSHER -> Recipes.crush(lvl, in);
            case WASHER -> Recipes.wash(lvl, in);
            case FOUNDRY -> Recipes.foundry(lvl, in);
            default -> ItemStack.EMPTY;
        };
        if (out.isEmpty()) return;
        int[] p = MachineMenu.outputPos(type, 0);
        g.renderFakeItem(out, x + p[0], y + p[1]);
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.fill(x + p[0], y + p[1], x + p[0] + 16, y + p[1] + 16, 0xAA0B0B12);
        g.pose().popPose();
    }

    private void arrow(GuiGraphics g, int x, int y, int w, float f, long now) {
        Ui.round(g, x, y, w, 8, 4, 0xFF1C1B26);
        int fw = Math.round((w - 2) * Math.min(1, f));
        if (fw > 0) {
            Ui.gradient(g, x + 1, y + 1, fw, 6, 3, Ui.mix(accent, 0xFFFFFFFF, 0.3f), accent);
            int sh = (int) (now / 20 % Math.max(1, fw));
            g.fill(x + 1 + sh, y + 2, x + 3 + sh, y + 6, 0x88FFFFFF);
        }
        for (int i = 0; i < 5; i++) g.fill(x + w + i, y - 1 + i, x + w + i + 1, y + 9 - i, f >= 1 ? accent : 0xFF1C1B26);
    }

    // ------------------------------------------------------------------ schema des multiblocs
    private void renderSchema(GuiGraphics g, int mx, int my) {
        int x = leftPos + 22, y = topPos + 16, w = 150, h = 64;
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        Ui.frame(g, x, y, w, h, 5, accent, 0xF50E0D15, 0xF5090810);
        int r = type.radius(), n = r * 2 + 1;
        g.drawString(font, "◀", x + 6, y + 4, 0xFFFFFFFF, false);
        g.drawString(font, "▶", x + 100, y + 4, 0xFFFFFFFF, false);
        g.drawString(font, "Couche " + (layer + 1) + "/" + n, x + 18, y + 4, 0xFFFFFFFF, false);
        int cell = Math.max(5, Math.min(8, 46 / n));
        int gx = x + 8, gy = y + 15;
        var lvl = Minecraft.getInstance().level;
        BlockPos ctrl = menu.be.getBlockPos();
        BlockPos center = ctrl.relative(menu.be.front().getOpposite(), r);
        int dy = layer - r, missing = 0;
        for (int a = -r; a <= r; a++) for (int b = -r; b <= r; b++) {
            BlockPos p = center.offset(a, dy, b);
            int e = Multiblock.expect(type, a, dy, b);
            boolean isCtrl = p.equals(ctrl);
            int col = isCtrl ? 0xFFFFFFFF : switch (e) { case 1 -> Ui.mix(accent, 0xFF000000, 0.35f); case 2 -> Ui.mix(accent, 0xFFFFFFFF, 0.45f); case 3 -> 0xFFFDE68A; default -> 0xFF15141D; };
            boolean ok = true;
            if (lvl != null && !isCtrl) {
                BlockState s = lvl.getBlockState(p);
                ok = switch (e) {
                    case 1 -> s.is(Multiblock.casing(type));
                    case 2 -> s.is(Multiblock.casing(type)) || s.is(Multiblock.glass(type));
                    case 3 -> s.is(Multiblock.core(type));
                    default -> s.isAir();
                };
            }
            int cx = gx + (a + r) * cell, cy = gy + (b + r) * cell;
            g.fill(cx, cy, cx + cell - 1, cy + cell - 1, col);
            if (!ok) { missing++; Ui.round(g, cx, cy, cell - 1, cell - 1, 1, (System.currentTimeMillis() / 300) % 2 == 0 ? 0xFFEF4444 : 0x88EF4444); }
        }
        int lx = x + 70;
        Ui.text(g, font, "■ Boîtier", lx, y + 18, Ui.mix(accent, 0xFF000000, 0.2f), 0.75f);
        if (type != MachineType.ASSEMBLER) Ui.text(g, font, "■ Boîtier ou verre", lx, y + 27, Ui.mix(accent, 0xFFFFFFFF, 0.45f), 0.75f);
        Ui.text(g, font, "■ " + (type == MachineType.ASSEMBLER ? "Cadre de machine" : "Noyau"), lx, y + 36, 0xFFFDE68A, 0.75f);
        Ui.text(g, font, "■ Contrôleur", lx, y + 45, 0xFFFFFFFF, 0.75f);
        Ui.text(g, font, missing == 0 ? "✔ Couche correcte" : "✖ " + missing + " erreur(s)", lx, y + 54, missing == 0 ? 0xFF4ADE80 : 0xFFF87171, 0.75f);
        g.pose().popPose();
    }

    // ------------------------------------------------------------------ textes
    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, Ui.cut(font, title.getString(), type.multiblock() ? 118 : 160), 8, 5, 0xFFFFFFFF, false);
        if (type.multiblock()) {
            boolean hv = in(mx, my, imageWidth - 46, 3, 40, 10);
            Ui.round(g, imageWidth - 46, 3, 40, 10, 5, schema ? accent : hv ? 0xFF3A3846 : 0xFF24222E);
            Ui.text(g, font, "Schéma", imageWidth - 40, 5, 0xFFFFFFFF, 0.75f);
        }
        g.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0xFF8E8BA0, false);
        String st = status(menu.status());
        int sc = statusColor(menu.status());
        g.drawString(font, st, imageWidth - 8 - font.width(st), inventoryLabelY, sc, false);
        Ui.round(g, imageWidth - 12 - font.width(st), inventoryLabelY + 2, 3, 3, 1, sc);
        if (schema) return;

        int ix = 26;
        v9Labels(g, mx, my);
        if (type == MachineType.ASSEMBLY_LINE) Ui.text(g, font, menu.extra() == 1 ? "✔ 3 tapis" : "✖ 3 tapis derrière", 26, 22, menu.extra() == 1 ? 0xFF4ADE80 : 0xFFF87171, 0.7f);
        switch (type.kind) {
            case GENERATOR, BATTERY -> {
                boolean fuel = type.inputs > 0;
                if (fuel) {
                    String fl = switch (type) { case FUSION, ANTIMATTER -> "Cellule"; case MAGMA -> "Magma"; default -> "Combustible"; };
                    Ui.text(g, font, fl, 152 - Math.round(font.width(fl) * 0.75f) / 2, 22, 0xFF8E8BA0, 0.75f);
                    if (type.multiblock()) Ui.text(g, font, menu.extra() == 1 ? "✔ Structure formée" : "✖ Structure incomplète", ix, 22, menu.extra() == 1 ? 0xFF4ADE80 : 0xFFF87171, 0.75f);
                }
                int ty = fuel ? 32 : 26;
                Ui.text(g, font, type.kind == MachineType.Kind.BATTERY ? "Stock" : "Production", ix, fuel ? 32 : 24, 0xFF8E8BA0, 0.75f);
                String big = type.kind == MachineType.Kind.BATTERY ? pct() + " %" : Ui.num(menu.rate()) + " RF/t";
                Ui.text(g, font, big, ix, ty + (fuel ? 9 : 8), 0xFFFFFFFF, fuel ? 1f : 1.6f);
                Ui.text(g, font, Ui.num(menu.energy()) + " / " + Ui.num(menu.capacity()) + " RF", ix, 62, 0xFF6B6880, 0.7f);
                if (type.kind == MachineType.Kind.BATTERY) Ui.text(g, font, "Sortie : face avant  •  Entrées : autres faces", ix, 52, 0xFF6B6880, 0.7f);
                if (type == MachineType.GEOTHERMAL) Ui.text(g, font, "30 RF/t par source de lave collée", ix, 52, 0xFF6B6880, 0.7f);
                if (type == MachineType.SOLAR || type == MachineType.SOLAR_ADV) Ui.text(g, font, "Le jour, ciel dégagé au-dessus", ix, 52, 0xFF6B6880, 0.7f);
            }
            case PROCESSOR -> {
                if (menu.rate() > 0) Ui.text(g, font, "-" + Ui.num(menu.rate()) + " RF/t", type == MachineType.ASSEMBLER ? 88 : type == MachineType.RECYCLER ? 26 : 80, type == MachineType.RECYCLER ? 58 : 48, 0xFF6B6880, 0.7f);
                if (type == MachineType.ASSEMBLER) Ui.text(g, font, menu.extra() == 1 ? "✔ Formé" : "✖ Incomplet", 88, 22, menu.extra() == 1 ? 0xFF4ADE80 : 0xFFF87171, 0.75f);
                if (type == MachineType.WASHER) Ui.text(g, font, "Eau", 157, 70, 0xFF6B6880, 0.6f);
                if (type == MachineType.RECYCLER) Ui.text(g, font, "Rend 75 %", 26, 22, 0xFF8E8BA0, 0.75f);
            }
            case RESEARCH -> {
                Ui.text(g, font, "Points de recherche", 62, 20, 0xFF8E8BA0, 0.75f);
                Ui.text(g, font, String.format("%.1f", ClientResearch.points), 120, 32, 0xFFFFFFFF, 1f);
                Ui.text(g, font, "Redstone = x2", 100, 57, 0xFF6B6880, 0.7f);
            }
            case QUARRY -> {
                Ui.text(g, font, "Zone 17×17", ix, 20, 0xFF8E8BA0, 0.75f);
                Ui.text(g, font, "Couche Y " + menu.extra(), ix, 32, 0xFFFFFFFF, 1f);
                int max = Math.max(1, menu.maxProgress());
                Ui.round(g, ix, 46, 64, 5, 2, 0xFF1C1B26);
                Ui.round(g, ix, 46, Math.max(2, 64 * menu.progress() / max), 5, 2, accent);
                Ui.text(g, font, "400 RF / bloc", ix, 56, 0xFF6B6880, 0.7f);
            }
            case FARM -> {
                Ui.text(g, font, "Zone 9×9", ix, 20, 0xFF8E8BA0, 0.75f);
                Ui.text(g, font, "Récolte", ix, 31, 0xFFFFFFFF, 1f);
                Ui.text(g, font, "+ replante", ix, 41, 0xFFFFFFFF, 0.75f);
                Ui.text(g, font, "Engrais", 64, 57, 0xFF6B6880, 0.7f);
            }
            case MOBFARM -> {
                EntityType<?> et = SimpleItems.Soul.type(menu.be.inv.getStackInSlot(0));
                Ui.text(g, font, "Âme", 44, 24, 0xFF8E8BA0, 0.7f);
                Ui.text(g, font, et == null ? "Aucune âme" : Ui.cut(font, et.getDescription().getString(), 90), ix, 58, et == null ? 0xFF6B6880 : 0xFFFCA5A5, 0.75f);
            }
            case TESLA -> {
                Ui.text(g, font, "Énergie sans fil", ix, 22, 0xFF8E8BA0, 0.75f);
                Ui.text(g, font, Ui.num(menu.rate()) + " RF/t", ix, 32, 0xFFFFFFFF, 1.4f);
                Ui.text(g, font, "Rayon 32 blocs • tes machines", ix, 52, 0xFF6B6880, 0.7f);
                Ui.text(g, font, Ui.num(menu.energy()) + " / " + Ui.num(menu.capacity()) + " RF", ix, 62, 0xFF6B6880, 0.7f);
            }
            case PAD -> {
                BlockPos lp = menu.be.linkPos();
                Ui.text(g, font, "Téléporteur", ix, 22, 0xFF8E8BA0, 0.75f);
                Ui.text(g, font, lp == null ? "Non relié" : "→ " + lp.getX() + " " + lp.getY() + " " + lp.getZ(), ix, 32, lp == null ? 0xFFF87171 : 0xFFFFFFFF, 1f);
                Ui.text(g, font, lp == null ? "Utilise une carte de liaison" : "Reste 2 s dessus pour partir", ix, 52, 0xFF6B6880, 0.7f);
                Ui.text(g, font, Ui.num(menu.energy()) + " / " + Ui.num(menu.capacity()) + " RF", ix, 62, 0xFF6B6880, 0.7f);
            }
            case CHARGER -> {
                Ui.text(g, font, "Recharge outils et armure", ix, 22, 0xFF8E8BA0, 0.75f);
                if (menu.rate() > 0) Ui.text(g, font, "+" + Ui.num(menu.rate()) + " RF/t", 60, 58, 0xFF4ADE80, 0.75f);
            }
            default -> {}
        }
    }

    private int pct() { return menu.capacity() <= 0 ? 0 : (int) (100L * menu.energy() / menu.capacity()); }

    public static String status(int s) {
        return switch (s) {
            case MachineBE.WORKING -> "En marche";
            case MachineBE.NO_ENERGY -> "Pas d'énergie";
            case MachineBE.FULL -> "Sortie pleine";
            case MachineBE.NO_INPUT -> "Objet invalide";
            case MachineBE.STRUCTURE -> "Structure incomplète";
            case MachineBE.NO_FUEL -> "Pas de combustible";
            case MachineBE.NIGHT -> "Pas de soleil";
            case MachineBE.DONE -> "Terminé";
            case MachineBE.NO_WATER -> "Pas d'eau";
            case MachineBE.NO_PLUS -> "REBIRTH+ absent";
            case MachineBE.NO_LAVA -> "Pas de lave";
            case MachineBE.NO_LINK -> "Non relié";
            case MachineBE.NO_TARGET -> "Aucune machine";
            case MachineBE.LOCKED -> "Recherche requise";
            default -> "En attente";
        };
    }

    public static int statusColor(int s) {
        return switch (s) {
            case MachineBE.WORKING -> 0xFF4ADE80;
            case MachineBE.IDLE, MachineBE.NIGHT, MachineBE.DONE -> 0xFFFACC15;
            default -> 0xFFF87171;
        };
    }
}
