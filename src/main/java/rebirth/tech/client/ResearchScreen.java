package rebirth.tech.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import rebirth.tech.Research;
import rebirth.tech.net.TNet;

import java.util.ArrayList;
import net.minecraft.world.item.ItemStack;
import java.util.List;

/** Arbre de recherche : glisser pour se deplacer, molette pour zoomer, clic pour debloquer. */
public class ResearchScreen extends Screen {
    private static final int NW = 96, NH = 34, GX = 124, GY = 52;
    private static double panX = Double.NaN, panY = 0, zoom = 1;
    private final long opened = System.currentTimeMillis();
    private boolean dragging;
    private double dragDist;

    private final Screen back;

    public ResearchScreen() { this(null); }

    /** back : ecran ou revenir en fermant l'arbre (la tablette ou le PC) */
    public ResearchScreen(Screen back) { super(Component.literal("Arbre de recherche")); this.back = back; }

    @Override
    public void onClose() {
        if (back != null) Minecraft.getInstance().setScreen(back);
        else super.onClose();
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        if (Double.isNaN(panX)) {
            // v9 : la toile entiere, centree sur la zone deja debloquee
            int minX = 99, maxX = -99, minY = 99, maxY = -99;
            for (Research.Node n : Research.NODES.values()) { minX = Math.min(minX, n.x()); maxX = Math.max(maxX, n.x()); minY = Math.min(minY, n.y()); maxY = Math.max(maxY, n.y()); }
            panX = -(minX + maxX) / 2.0 * GX; panY = -(minY + maxY) / 2.0 * GY;
            double fit = Math.min((width - 24) / ((maxX - minX) * (double) GX + NW), (height - 56) / ((maxY - minY) * (double) GY + NH));
            zoom = Math.max(0.12, Math.min(1.0, fit));
        }
    }

    private int nodeX(Research.Node n) { return (int) Math.round(width / 2.0 + (n.x() * GX + panX) * zoom); }
    private int nodeY(Research.Node n) { return (int) Math.round(height / 2.0 + 12 + (n.y() * GY + panY) * zoom); }

    private enum State { DONE, AVAILABLE, LOCKED }

    private static final java.util.Map<String, ItemStack> ICONS = new java.util.HashMap<>();
    private static final java.util.Map<String, String> ITEM_ICON = java.util.Map.of("speed1", "speed_module", "speed2", "speed_module",
            "efficiency", "efficiency_module", "generation", "yield_module", "modules", "yield_module", "mastery", "fusion_cell");

    private static ItemStack icon(Research.Node n) {
        return ICONS.computeIfAbsent(n.id(), k -> {
            String id = ITEM_ICON.getOrDefault(k, n.unlocks().isEmpty() ? null : n.unlocks().get(0));
            if (id == null && !n.items().isEmpty()) {
                String[] c = Research.cost(n.items().get(0));
                var it = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(new net.minecraft.resources.ResourceLocation(c[0]));
                return new ItemStack(it);
            }
            if (k.equals("tools")) id = "electric_drill";
            var ro = id == null ? null : rebirth.tech.Reg.ALL.get(id);
            return ro == null ? ItemStack.EMPTY : new ItemStack(ro.get());
        });
    }

    private static int have(net.minecraft.world.item.Item item) {
        var p = Minecraft.getInstance().player;
        if (p == null) return 0;
        if (p.isCreative()) return 9999;
        return p.getInventory().countItem(item);
    }

    /** assez de points ET tous les objets dans l'inventaire */
    private static boolean affordable(Research.Node n) {
        if (ClientResearch.points < n.cost()) return false;
        for (String c : n.items()) {
            String[] k = Research.cost(c);
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(new net.minecraft.resources.ResourceLocation(k[0]));
            if (have(item) < Integer.parseInt(k[1])) return false;
        }
        return true;
    }

    private static State state(Research.Node n) {
        if (ClientResearch.done.contains(n.id())) return State.DONE;
        return Research.available(n, ClientResearch.done) ? State.AVAILABLE : State.LOCKED;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        long now = System.currentTimeMillis();
        float intro = Math.min(1, (now - opened) / 300f);
        g.fill(0, 0, width, height, 0xF0080710);
        // grille qui suit le deplacement
        int step = Math.max(8, (int) (24 * zoom));
        int ox = (int) Math.floorMod((long) (width / 2.0 + panX * zoom), (long) step), oy = (int) Math.floorMod((long) (height / 2.0 + panY * zoom), (long) step);
        for (int x = ox; x < width; x += step) g.fill(x, 0, x + 1, height, 0x0C8B5CF6);
        for (int y = oy; y < height; y += step) g.fill(0, y, width, y + 1, 0x0C22D3EE);

        g.pose().pushPose();
        // liens
        for (Research.Node n : Research.NODES.values()) {
            for (String r : n.requires()) {
                Research.Node p = Research.NODES.get(r);
                if (p == null) continue;
                boolean lit = ClientResearch.done.contains(p.id());
                int col = ClientResearch.done.contains(n.id()) ? 0xFF22D3EE : lit ? 0xCCFFFFFF : 0x55FFFFFF;
                link(g, p, n, col, lit && !ClientResearch.done.contains(n.id()), now);
            }
        }
        // noeuds
        Research.Node hover = null;
        for (Research.Node n : Research.NODES.values()) {
            int cx = nodeX(n), cy = nodeY(n);
            int w = (int) (NW * zoom * intro), h = (int) (NH * zoom * intro);
            int x = cx - w / 2, y = cy - h / 2;
            if (x > width || y > height || x + w < 0 || y + h < 0) continue;
            State s = state(n);
            boolean hv = mx >= x && my >= y && mx < x + w && my < y + h && my > 28;
            if (hv) hover = n;
            int col = n.color() | 0xFF000000;
            int border = switch (s) {
                case DONE -> col;
                case AVAILABLE -> Ui.mix(col, 0xFFFFFFFF, 0.35f + 0.25f * (float) Math.sin(now / 250.0));
                case LOCKED -> 0xFF34323F;
            };
            if (s == State.AVAILABLE) Ui.round(g, x - 3, y - 3, w + 6, h + 6, 8, Ui.alpha(col, 0.18f + 0.1f * (float) Math.sin(now / 250.0)));
            Ui.frame(g, x, y, w, h, 6, hv ? 0xFFFFFFFF : border,
                    s == State.DONE ? Ui.mix(col, 0xFF0C0B12, 0.62f) : 0xFF1A1824, s == State.DONE ? Ui.mix(col, 0xFF0C0B12, 0.85f) : 0xFF0E0D15);
            if (zoom * intro > 0.45) {
                g.pose().pushPose();
                g.pose().translate(x + 5 * zoom, y + 5 * zoom, 0);
                float sc = (float) Math.min(1, zoom);
                g.pose().scale(sc, sc, 1);
                int tw = (int) ((w - 30 * zoom) / sc);
                g.drawString(font, Ui.cut(font, n.name(), tw), 0, 0, s == State.LOCKED ? 0xFF6B6880 : 0xFFFFFFFF, false);
                String sub = s == State.DONE ? "✔ Débloqué" : n.cost() + " pts" + (n.items().isEmpty() ? "" : " + objets") + (n.title().isEmpty() ? "" : " ♔");
                int sc2 = s == State.DONE ? 0xFF4ADE80 : s == State.AVAILABLE ? (affordable(n) ? 0xFFFACC15 : 0xFFF87171) : 0xFF4A4858;
                g.drawString(font, sub, 0, 13, sc2, false);
                g.pose().popPose();
                ItemStack icon = icon(n);
                if (!icon.isEmpty() && zoom >= 0.5) {
                    g.pose().pushPose();
                    float is = (float) Math.min(1, zoom) * 0.9f;
                    g.pose().translate(x + w - 18 * is - 4 * zoom, y + (h - 16 * is) / 2f, 0);
                    g.pose().scale(is, is, 1);
                    g.renderItem(icon, 0, 0);
                    g.pose().popPose();
                }
            }
        }
        g.pose().popPose();

        // barre du haut
        Ui.gradient(g, 0, 0, width, 28, 0, 0xF01E1B4B, 0xF00E0D18);
        g.fill(0, 28, width, 29, 0xFF22D3EE);
        g.drawString(font, "⚡ ARBRE DE RECHERCHE", 10, 6, 0xFFFFFFFF, true);
        Ui.text(g, font, "Glisser : se déplacer  •  Molette : zoom  •  Clic : débloquer", 10, 17, 0xFF8E8BA0, 0.75f);
        String pts = String.format("%.1f points", ClientResearch.points);
        int pw = font.width(pts) + 20;
        Ui.round(g, width - pw - 10, 6, pw, 16, 8, 0xFF0E7490);
        g.drawString(font, pts, width - pw, 10, 0xFFFFFFFF, false);
        String prog = ClientResearch.done.size() + " / " + Research.NODES.size();
        g.drawString(font, prog, width - pw - 18 - font.width(prog), 10, 0xFF8E8BA0, false);

        if (hover != null) tooltip(g, hover, mx, my);
    }

    /** v9 : la toile : liens droits d'un noeud a l'autre */
    private void link(GuiGraphics g, Research.Node a, Research.Node b, int col, boolean flow, long now) {
        double x1 = nodeX(a), y1 = nodeY(a), x2 = nodeX(b), y2 = nodeY(b);
        double dx = x2 - x1, dy = y2 - y1, len = Math.sqrt(dx * dx + dy * dy);
        if (len < 1) return;
        float t = (float) Math.max(1, 1.6 * zoom);
        g.pose().pushPose();
        g.pose().translate(x1, y1, 0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotation((float) Math.atan2(dy, dx)));
        g.fill(0, (int) Math.floor(-t / 2), (int) Math.round(len), (int) Math.ceil(t / 2), col);
        if (flow) {
            float f = (now % 1400) / 1400f;
            int px = (int) (f * len);
            g.fill(px - 3, (int) Math.floor(-t / 2) - 1, px + 3, (int) Math.ceil(t / 2) + 1, 0xFFFFFFFF);
        }
        g.pose().popPose();
    }

    private void linkOld(GuiGraphics g, Research.Node a, Research.Node b, int col, boolean flow, long now) {
        int x1 = nodeX(a) + (int) (NW * zoom / 2), y1 = nodeY(a);
        int x2 = nodeX(b) - (int) (NW * zoom / 2), y2 = nodeY(b);
        int mid = (x1 + x2) / 2;
        int t = Math.max(1, (int) Math.round(2 * zoom));
        g.fill(x1, y1, mid, y1 + t, col);
        g.fill(mid, Math.min(y1, y2), mid + t, Math.max(y1, y2) + t, col);
        g.fill(mid, y2, x2, y2 + t, col);
        if (flow) {
            // une petite impulsion lumineuse qui file le long du lien
            float f = (now % 1400) / 1400f;
            int total = (mid - x1) + Math.abs(y2 - y1) + (x2 - mid);
            int d = (int) (f * total), px, py;
            if (d < mid - x1) { px = x1 + d; py = y1; }
            else if (d < mid - x1 + Math.abs(y2 - y1)) { px = mid; py = y1 + Integer.signum(y2 - y1) * (d - (mid - x1)); }
            else { px = mid + (d - (mid - x1) - Math.abs(y2 - y1)); py = y2; }
            Ui.round(g, px - 2, py - 1, 4 + t, 2 + t, 2, 0xFFFFFFFF);
        }
    }

    private void tooltip(GuiGraphics g, Research.Node n, int mx, int my) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.add(Component.literal(n.name()).withStyle(ChatFormatting.BOLD).getVisualOrderText());
        lines.addAll(font.split(Component.literal(n.desc()).withStyle(ChatFormatting.GRAY), 200));
        if (!n.unlocks().isEmpty()) {
            lines.add(Component.literal("Débloque :").withStyle(ChatFormatting.AQUA).getVisualOrderText());
            for (String b : n.unlocks()) lines.add(Component.literal(" • ").append(Component.translatable("block.rebirthtech." + b)).withStyle(ChatFormatting.WHITE).getVisualOrderText());
        }
        if (!n.title().isEmpty()) lines.add(Component.literal("♔ Donne un titre REBIRTH+").withStyle(ChatFormatting.GOLD).getVisualOrderText());
        State s = state(n);
        if (s != State.DONE) {
            lines.add(Component.literal("Coût :").withStyle(ChatFormatting.AQUA).getVisualOrderText());
            boolean pok = ClientResearch.points >= n.cost();
            lines.add(Component.literal(" • " + n.cost() + " points (" + (int) ClientResearch.points + ")").withStyle(pok ? ChatFormatting.GREEN : ChatFormatting.RED).getVisualOrderText());
            for (String c : n.items()) {
                String[] k = Research.cost(c);
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(new net.minecraft.resources.ResourceLocation(k[0]));
                int need = Integer.parseInt(k[1]), have = have(item);
                lines.add(Component.literal(" • " + need + "× " + item.getDescription().getString() + " (" + have + ")").withStyle(have >= need ? ChatFormatting.GREEN : ChatFormatting.RED).getVisualOrderText());
            }
        }
        if (s == State.LOCKED) {
            List<String> miss = new ArrayList<>();
            for (String r : n.requires()) if (!ClientResearch.done.contains(r)) miss.add(Research.NODES.get(r).name());
            lines.add(Component.literal("Il faut d'abord : " + String.join(", ", miss)).withStyle(ChatFormatting.RED).getVisualOrderText());
        } else if (s == State.AVAILABLE) {
            boolean ok = affordable(n);
            lines.add(Component.literal(ok ? "Clic pour débloquer" : "Pas encore assez :").withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED).getVisualOrderText());
        } else lines.add(Component.literal("✔ Débloqué").withStyle(ChatFormatting.GREEN).getVisualOrderText());
        g.renderTooltip(font, lines, mx, my);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        dragging = true;
        dragDist = 0;
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        panX += dx / zoom;
        panY += dy / zoom;
        dragDist += Math.abs(dx) + Math.abs(dy);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int b) {
        if (dragging && dragDist < 4 && b == 0 && my > 28) {
            for (Research.Node n : Research.NODES.values()) {
                int w = (int) (NW * zoom), h = (int) (NH * zoom);
                int x = nodeX(n) - w / 2, y = nodeY(n) - h / 2;
                if (mx >= x && my >= y && mx < x + w && my < y + h) {
                    if (state(n) == State.AVAILABLE && affordable(n)) {
                        TNet.server(new TNet.Req(n.id()));
                        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BEACON_ACTIVATE, 1.4f, 0.6f));
                    } else Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6f, 0.5f));
                    break;
                }
            }
        }
        dragging = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        double before = zoom;
        zoom = Math.max(0.12, Math.min(2.0, zoom * (delta > 0 ? 1.12 : 1 / 1.12)));
        // zoom centre sur la souris
        double wx = (mx - width / 2.0) / before - panX, wy = (my - height / 2.0 - 12) / before - panY;
        panX = (mx - width / 2.0) / zoom - wx;
        panY = (my - height / 2.0 - 12) / zoom - wy;
        return true;
    }
}
