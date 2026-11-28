package rebirth.plus.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import rebirth.plus.skill.SkillTree;

import java.util.*;

/** Arbre de competences Explo / Nature : glisser pour se deplacer, molette pour zoomer, clic pour debloquer. */
public class SkillTreeScreen extends Screen {
    private static final int NW = 104, NH = 34, GX = 128, GY = 50;
    private static final Map<String, double[]> VIEW = new HashMap<>();
    private final String tree;
    private final Screen back;
    private final long opened = System.currentTimeMillis();
    private double panX, panY, zoom;
    private boolean dragging;
    private double dragDist;
    private static final Map<String, ItemStack> ICONS = new HashMap<>();

    public SkillTreeScreen(String tree, Screen back) {
        super(Component.literal(tree.equals("nature") ? "Arbre Nature" : "Arbre Explo"));
        this.tree = tree;
        this.back = back;
        ClientHooks.action("skill_sync", new CompoundTag());
    }

    private Map<String, SkillTree.Node> nodes() { return SkillTree.of(tree); }
    private boolean nature() { return tree.equals("nature"); }
    private int accent() { return nature() ? 0xFF4ADE80 : 0xFF60A5FA; }

    @Override
    public void onClose() {
        VIEW.put(tree, new double[]{panX, panY, zoom});
        if (back != null) Minecraft.getInstance().setScreen(back);
        else super.onClose();
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        double[] v = VIEW.get(tree);
        if (v != null) { panX = v[0]; panY = v[1]; zoom = v[2]; return; }
        int minY = 0, maxY = 0;
        for (SkillTree.Node n : nodes().values()) { minY = Math.min(minY, n.y()); maxY = Math.max(maxY, n.y()); }
        panX = -2.5 * GX;
        panY = -(minY + maxY) / 2.0 * GY;
        double fit = Math.min((width - 16) / (5.0 * GX + NW), (height - 44) / ((maxY - minY) * (double) GY + NH));
        zoom = Math.max(0.4, Math.min(1.0, fit));
    }

    // ------------------------------------------------------------------ etat client
    static Set<String> done(String tree) {
        Set<String> s = new HashSet<>();
        for (Tag t : ClientState.skills.getList(tree, Tag.TAG_STRING)) s.add(t.getAsString());
        return s;
    }

    public static int doneCount(String tree) { return ClientState.skills.getList(tree, Tag.TAG_STRING).size(); }

    static boolean off(String tree, String id) {
        for (Tag t : ClientState.skills.getList(tree + "_off", Tag.TAG_STRING)) if (t.getAsString().equals(id)) return true;
        return false;
    }

    static long coins(String tree) { return ClientState.me.getLong(tree); }

    private enum St { DONE, AVAILABLE, LOCKED, OFF }

    private St state(SkillTree.Node n, Set<String> done) {
        if (done.contains(n.id())) return St.DONE;
        if (n.soon() || off(tree, n.id())) return St.OFF;
        return done.containsAll(n.requires()) ? St.AVAILABLE : St.LOCKED;
    }

    private static ItemStack icon(SkillTree.Node n) {
        return ICONS.computeIfAbsent(n.icon(), k -> {
            ResourceLocation rl = ResourceLocation.tryParse(k);
            var it = rl == null ? null : BuiltInRegistries.ITEM.getOptional(rl).orElse(null);
            return it == null ? ItemStack.EMPTY : new ItemStack(it);
        });
    }

    private int nodeX(SkillTree.Node n) { return (int) Math.round(width / 2.0 + (n.x() * GX + panX) * zoom); }
    private int nodeY(SkillTree.Node n) { return (int) Math.round(height / 2.0 + 12 + (n.y() * GY + panY) * zoom); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        long now = System.currentTimeMillis();
        float intro = Math.min(1, (now - opened) / 300f);
        Set<String> done = done(tree);
        int acc = accent();
        g.fill(0, 0, width, height, nature() ? 0xF0060E09 : 0xF006080F);
        int step = Math.max(8, (int) (24 * zoom));
        int ox = (int) Math.floorMod((long) (width / 2.0 + panX * zoom), (long) step), oy = (int) Math.floorMod((long) (height / 2.0 + panY * zoom), (long) step);
        for (int x = ox; x < width; x += step) g.fill(x, 0, x + 1, height, Draw.alpha(acc, 0.05f));
        for (int y = oy; y < height; y += step) g.fill(0, y, width, y + 1, Draw.alpha(acc, 0.05f));

        for (SkillTree.Node n : nodes().values()) {
            for (String r : n.requires()) {
                SkillTree.Node p = nodes().get(r);
                if (p == null) continue;
                boolean lit = done.contains(p.id());
                int col = done.contains(n.id()) ? acc : lit ? 0xCCFFFFFF : 0x55FFFFFF;
                link(g, p, n, col, lit && !done.contains(n.id()), now);
            }
        }
        SkillTree.Node hover = null;
        long have = coins(tree);
        for (SkillTree.Node n : nodes().values()) {
            int cx = nodeX(n), cy = nodeY(n);
            int w = (int) (NW * zoom * intro), h = (int) (NH * zoom * intro);
            int x = cx - w / 2, y = cy - h / 2;
            if (x > width || y > height || x + w < 0 || y + h < 0) continue;
            St s = state(n, done);
            boolean hv = mx >= x && my >= y && mx < x + w && my < y + h && my > 28;
            if (hv) hover = n;
            int col = n.color() | 0xFF000000;
            float pulse = (float) Math.sin(now / 250.0);
            int border = switch (s) {
                case DONE -> col;
                case AVAILABLE -> Draw.mix(col, 0xFFFFFFFF, 0.35f + 0.25f * pulse);
                default -> 0xFF34323F;
            };
            if (s == St.AVAILABLE) Draw.round(g, x - 3, y - 3, w + 6, h + 6, 8, Draw.alpha(col, 0.18f + 0.1f * pulse));
            Draw.round(g, x, y, w, h, 6, hv ? 0xFFFFFFFF : border);
            Draw.round(g, x + 1, y + 1, w - 2, h - 2, 5, s == St.DONE ? Draw.mix(col, 0xFF0C0B12, 0.7f) : 0xFF15141D);
            if (zoom * intro > 0.45) {
                g.pose().pushPose();
                g.pose().translate(x + 5 * zoom, y + 5 * zoom, 0);
                float sc = (float) Math.min(1, zoom);
                g.pose().scale(sc, sc, 1);
                int tw = (int) ((w - 30 * zoom) / sc);
                g.drawString(font, Draw.cut(font, n.name(), tw), 0, 0, s == St.LOCKED || s == St.OFF ? 0xFF6B6880 : 0xFFFFFFFF, false);
                String sub = switch (s) {
                    case DONE -> "✔ Débloqué";
                    case OFF -> n.soon() ? "Bientôt" : "Indisponible";
                    default -> n.cost() == 0 ? "Gratuit" : n.cost() + " " + (nature() ? "❀" : "✧");
                };
                int sc2 = switch (s) {
                    case DONE -> 0xFF4ADE80;
                    case AVAILABLE -> have >= n.cost() ? 0xFFFACC15 : 0xFFF87171;
                    default -> 0xFF4A4858;
                };
                g.drawString(font, sub, 0, 13, sc2, false);
                g.pose().popPose();
                ItemStack ic = icon(n);
                if (!ic.isEmpty() && zoom >= 0.5) {
                    g.pose().pushPose();
                    float is = (float) Math.min(1, zoom) * 0.9f;
                    g.pose().translate(x + w - 18 * is - 4 * zoom, y + (h - 16 * is) / 2f, 0);
                    g.pose().scale(is, is, 1);
                    g.renderItem(ic, 0, 0);
                    g.pose().popPose();
                }
            }
        }

        Draw.roundGradient(g, 0, 0, width, 28, 0, nature() ? 0xF0123A22 : 0xF0142A4E, 0xF00A0C12);
        g.fill(0, 28, width, 29, acc);
        g.drawString(font, nature() ? "❀ ARBRE NATURE" : "✧ ARBRE EXPLO", 8, 6, 0xFFFFFFFF, true);
        Draw.text(g, font, "Glisser • Molette : zoom • Clic : débloquer", 8, 17, 0xFF8E8BA0, 0.7f, false);
        String c = have + (nature() ? " ❀" : " ✧");
        int pw = font.width(c) + 14;
        Draw.round(g, width - pw - 8, 6, pw, 16, 8, Draw.mix(acc, 0xFF000000, 0.45f));
        g.drawString(font, c, width - pw - 1, 10, 0xFFFFFFFF, false);
        String prog = done.size() + "/" + nodes().size();
        g.drawString(font, prog, width - pw - 14 - font.width(prog), 10, 0xFF8E8BA0, false);
        if (!ClientState.skills.getBoolean("active") && ClientState.skills.contains("active"))
            Draw.centered(g, font, "Pouvoirs coupés pendant l'event", width / 2, height - 12, 0xFFF87171, 0.8f, true);
        if (hover != null) tooltip(g, hover, done, mx, my);
    }

    private void link(GuiGraphics g, SkillTree.Node a, SkillTree.Node b, int col, boolean flow, long now) {
        int x1 = nodeX(a) + (int) (NW * zoom / 2), y1 = nodeY(a);
        int x2 = nodeX(b) - (int) (NW * zoom / 2), y2 = nodeY(b);
        if (x2 < x1) { x1 = nodeX(a); x2 = nodeX(b); }
        int mid = (x1 + x2) / 2;
        int t = Math.max(1, (int) Math.round(2 * zoom));
        g.fill(Math.min(x1, mid), y1, Math.max(x1, mid), y1 + t, col);
        g.fill(mid, Math.min(y1, y2), mid + t, Math.max(y1, y2) + t, col);
        g.fill(Math.min(mid, x2), y2, Math.max(mid, x2), y2 + t, col);
        if (flow) {
            float f = (now % 1400) / 1400f;
            int total = Math.abs(mid - x1) + Math.abs(y2 - y1) + Math.abs(x2 - mid);
            int d = (int) (f * total), px, py;
            if (d < Math.abs(mid - x1)) { px = x1 + Integer.signum(mid - x1) * d; py = y1; }
            else if (d < Math.abs(mid - x1) + Math.abs(y2 - y1)) { px = mid; py = y1 + Integer.signum(y2 - y1) * (d - Math.abs(mid - x1)); }
            else { px = mid + Integer.signum(x2 - mid) * (d - Math.abs(mid - x1) - Math.abs(y2 - y1)); py = y2; }
            Draw.round(g, px - 2, py - 1, 4 + t, 2 + t, 2, 0xFFFFFFFF);
        }
    }

    private void tooltip(GuiGraphics g, SkillTree.Node n, Set<String> done, int mx, int my) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.add(Component.literal(n.name()).withStyle(ChatFormatting.BOLD).getVisualOrderText());
        lines.addAll(font.split(Component.literal(n.desc()).withStyle(ChatFormatting.GRAY), Math.min(200, width - 40)));
        St s = state(n, done);
        if (s == St.LOCKED) {
            List<String> miss = new ArrayList<>();
            for (String r : n.requires()) if (!done.contains(r) && nodes().containsKey(r)) miss.add(nodes().get(r).name());
            lines.addAll(font.split(Component.literal("Il faut d'abord : " + String.join(", ", miss)).withStyle(ChatFormatting.RED), Math.min(200, width - 40)));
        } else if (s == St.AVAILABLE) {
            boolean ok = coins(tree) >= n.cost();
            String cur = nature() ? "Nature coins" : "Explo coins";
            lines.add(Component.literal(ok ? "Clic pour débloquer (" + n.cost() + ")" : "Il te faut " + n.cost() + " " + cur).withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED).getVisualOrderText());
        } else if (s == St.OFF) {
            lines.add(Component.literal(n.soon() ? "Bientôt disponible" : "Indisponible sur ce serveur").withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
        } else {
            lines.add(Component.literal("✔ Débloqué").withStyle(ChatFormatting.GREEN).getVisualOrderText());
            if (rebirth.plus.wild.ExploGear.recoverable(n.id()))
                lines.add(Component.literal("Clic : récupérer l'objet perdu (1 fois / heure)").withStyle(ChatFormatting.YELLOW).getVisualOrderText());
        }
        g.renderTooltip(font, lines, mx, my);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) { dragging = true; dragDist = 0; return true; }

    @Override
    public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        panX += dx / zoom; panY += dy / zoom;
        dragDist += Math.abs(dx) + Math.abs(dy);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int b) {
        if (dragging && dragDist < 4 && b == 0 && my > 28) {
            Set<String> done = done(tree);
            for (SkillTree.Node n : nodes().values()) {
                int w = (int) (NW * zoom), h = (int) (NH * zoom);
                int x = nodeX(n) - w / 2, y = nodeY(n) - h / 2;
                if (mx >= x && my >= y && mx < x + w && my < y + h) {
                    if (state(n, done) == St.AVAILABLE && coins(tree) >= n.cost()) {
                        CompoundTag t = new CompoundTag();
                        t.putString("tree", tree); t.putString("id", n.id());
                        ClientHooks.action("skill_buy", t);
                        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_LEVELUP, 1.4f, 0.6f));
                    } else if (state(n, done) == St.DONE && rebirth.plus.wild.ExploGear.recoverable(n.id())) {
                        CompoundTag t = new CompoundTag();
                        t.putString("id", n.id());
                        ClientHooks.action("skill_recover", t);
                        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ITEM_PICKUP, 1f, 0.8f));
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
        zoom = Math.max(0.4, Math.min(2.0, zoom * (delta > 0 ? 1.12 : 1 / 1.12)));
        double wx = (mx - width / 2.0) / before - panX, wy = (my - height / 2.0 - 12) / before - panY;
        panX = (mx - width / 2.0) / zoom - wx;
        panY = (my - height / 2.0 - 12) / zoom - wy;
        return true;
    }
}
