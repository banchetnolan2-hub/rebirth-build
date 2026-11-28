package rebirth.plus.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import rebirth.plus.RebirthPlus;

import java.util.HashMap;
import java.util.Map;

/** Cote client des animaux : teinte des variantes rares et fiche de l'animal (jumelles / carnet). */
@Mod.EventBusSubscriber(modid = RebirthPlus.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class PetClient {
    private PetClient() {}

    /** id d'entite -> variante */
    public static final Map<Integer, String> VARIANTS = new HashMap<>();
    public static CompoundTag info = null;
    public static long infoAt = 0;
    private static boolean inside = false;

    private static final String[] IDS = {"dore", "albinos", "sombre", "rose"};
    private static final String[] NAMES = {"doré", "albinos", "sombre", "rose"};
    private static final int[] TINT = {0xFFE6A8, 0xFFFFFF, 0x8A8FA6, 0xFFB8DA};

    static int tint(String v) { for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(v)) return TINT[i]; return 0xFFFFFF; }

    public static String variantName(String v) { for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(v)) return NAMES[i]; return ""; }

    /** re-dessine l'animal avec une legere teinte (les sommets passent par un filtre de couleur) */
    @SuppressWarnings({"unchecked", "rawtypes"})
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void render(RenderLivingEvent.Pre e) {
        if (inside) return;
        String v = VARIANTS.get(e.getEntity().getId());
        if (v == null || v.isEmpty()) return;
        int c = tint(v);
        float r = ((c >> 16) & 255) / 255f, g = ((c >> 8) & 255) / 255f, b = (c & 255) / 255f;
        MultiBufferSource src = e.getMultiBufferSource();
        MultiBufferSource wrapped = type -> new Tinted(src.getBuffer(type), r, g, b);
        e.setCanceled(true);
        inside = true;
        try {
            LivingEntity ent = e.getEntity();
            ((net.minecraft.client.renderer.entity.LivingEntityRenderer) e.getRenderer()).render(ent, ent.getYRot(), e.getPartialTick(), e.getPoseStack(), wrapped, e.getPackedLight());
        } finally {
            inside = false;
        }
    }

    /** VertexConsumer qui multiplie la couleur */
    record Tinted(VertexConsumer d, float r, float g, float b) implements VertexConsumer {
        @Override public VertexConsumer vertex(double x, double y, double z) { d.vertex(x, y, z); return this; }
        @Override public VertexConsumer color(int cr, int cg, int cb, int ca) { d.color((int) (cr * r), (int) (cg * g), (int) (cb * b), ca); return this; }
        @Override public VertexConsumer uv(float u, float v) { d.uv(u, v); return this; }
        @Override public VertexConsumer overlayCoords(int u, int v) { d.overlayCoords(u, v); return this; }
        @Override public VertexConsumer uv2(int u, int v) { d.uv2(u, v); return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { d.normal(x, y, z); return this; }
        @Override public void endVertex() { d.endVertex(); }
        @Override public void defaultColor(int cr, int cg, int cb, int ca) { d.defaultColor(cr, cg, cb, ca); }
        @Override public void unsetDefaultColor() { d.unsetDefaultColor(); }
        @Override
        public void vertex(float x, float y, float z, float cr, float cg, float cb, float ca, float u, float v, int overlay, int light, float nx, float ny, float nz) {
            d.vertex(x, y, z, cr * r, cg * g, cb * b, ca, u, v, overlay, light, nx, ny, nz);
        }
    }

    /** fiche de l'animal, en haut a droite pendant 7 secondes */
    public static void hud(GuiGraphics g, int w) {
        if (info == null || System.currentTimeMillis() - infoAt > 7000) return;
        var f = Minecraft.getInstance().font;
        int x = w - 150, y = 34, cw = 142, h = info.getBoolean("owned") ? 70 : 44;
        Draw.round(g, x, y, cw, h, 8, 0xE0101018);
        String v = info.getString("v");
        String title = info.getString("n");
        g.drawString(f, Draw.cut(f, "❀ " + title, cw - 10), x + 6, y + 5, v.isEmpty() ? 0xFFFFFFFF : 0xFF000000 | tint(v), true);
        String sub = WildTypeName.of(info.getString("type")) + (info.getBoolean("baby") ? " (bébé)" : "") + (v.isEmpty() ? "" : " • variante rare !");
        Draw.text(g, f, Draw.cut(f, sub, Math.round((cw - 10) / 0.7f)), x + 6, y + 16, 0xFFB8B0D0, 0.7f, false);
        Draw.text(g, f, "Vie " + Math.round(info.getFloat("hp")) + " / " + Math.round(info.getFloat("mhp")), x + 6, y + 26, 0xFFFF8A8A, 0.7f, false);
        if (info.getBoolean("owned")) {
            bar(g, f, x + 6, y + 37, cw - 12, "Faim", info.getInt("h"), 0xFFF59E0B);
            bar(g, f, x + 6, y + 49, cw - 12, "Bonheur", info.getInt("j"), 0xFFEC4899);
            Draw.text(g, f, "Niveau " + info.getInt("l") + (info.getBoolean("mine") ? " • ton animal" : ""), x + 6, y + 60, 0xFF8BE36B, 0.7f, false);
        } else Draw.text(g, f, "Nourris-le pour t'en occuper", x + 6, y + 35, 0xFF8E8E98, 0.7f, false);
    }

    private static void bar(GuiGraphics g, net.minecraft.client.gui.Font f, int x, int y, int w, String label, int v, int col) {
        Draw.text(g, f, label, x, y, 0xFFB8B0D0, 0.65f, false);
        Draw.round(g, x + 40, y + 1, w - 40, 5, 2, 0x55FFFFFF);
        Draw.round(g, x + 40, y + 1, Math.max(2, (w - 40) * v / 100), 5, 2, col);
    }

    /** nom lisible d'un type d'entite */
    static final class WildTypeName {
        static String of(String id) {
            var t = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(new net.minecraft.resources.ResourceLocation(id));
            return t.getDescription().getString();
        }
    }
}
