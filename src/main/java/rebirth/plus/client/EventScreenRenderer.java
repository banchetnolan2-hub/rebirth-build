package rebirth.plus.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import rebirth.plus.evscreen.EventScreen;

/** Dessine le panneau de l'ecran geant : nom de l'ile, chrono, classement, vainqueur ou annonce. */
public class EventScreenRenderer implements BlockEntityRenderer<EventScreen.ScreenBE> {
    static final float W = 7f, H = 4f;
    private final Font font;

    public EventScreenRenderer(BlockEntityRendererProvider.Context c) { this.font = c.getFont(); }

    @Override public boolean shouldRenderOffScreen(EventScreen.ScreenBE be) { return true; }
    @Override public int getViewDistance() { return 128; }

    static CompoundTag nearest(double x, double z) {
        CompoundTag best = new CompoundTag();
        double bd = Double.MAX_VALUE;
        for (Tag t : EvClient.isles()) {
            CompoundTag c = (CompoundTag) t;
            double d = Math.pow(c.getInt("x") - x, 2) + Math.pow(c.getInt("z") - z, 2);
            if (d < bd) { bd = d; best = c; }
        }
        return best;
    }

    static void quad(VertexConsumer vc, Matrix4f m, float x1, float y1, float x2, float y2, float z, int argb) {
        int a = argb >>> 24, r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255, light = 0xF000F0;
        vc.vertex(m, x1, y1, z).color(r, g, b, a).uv2(light).endVertex();
        vc.vertex(m, x1, y2, z).color(r, g, b, a).uv2(light).endVertex();
        vc.vertex(m, x2, y2, z).color(r, g, b, a).uv2(light).endVertex();
        vc.vertex(m, x2, y1, z).color(r, g, b, a).uv2(light).endVertex();
        // et dans l'autre sens (visible des deux cotes)
        vc.vertex(m, x2, y1, z).color(r, g, b, a).uv2(light).endVertex();
        vc.vertex(m, x2, y2, z).color(r, g, b, a).uv2(light).endVertex();
        vc.vertex(m, x1, y2, z).color(r, g, b, a).uv2(light).endVertex();
        vc.vertex(m, x1, y1, z).color(r, g, b, a).uv2(light).endVertex();
    }

    void text(PoseStack ps, MultiBufferSource buf, String s, float x, float y, float scale, int color, boolean center, float maxW) {
        float w = font.width(s) * scale;
        if (w > maxW) { scale *= maxW / w; w = maxW; }
        ps.pushPose();
        ps.translate(center ? x - w / 2 : x, y, 0.01f);
        ps.scale(scale, scale, scale);
        font.drawInBatch(Component.literal(s), 0, 0, color, false, ps.last().pose(), buf, Font.DisplayMode.POLYGON_OFFSET, 0, 0xF000F0);
        ps.popPose();
    }

    @Override
    public void render(EventScreen.ScreenBE be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        CompoundTag is = nearest(be.getBlockPos().getX(), be.getBlockPos().getZ());
        var facing = be.getBlockState().getValue(EventScreen.ScreenBlock.FACING);
        ps.pushPose();
        ps.translate(0.5, 1.0, 0.5);
        // comme les panneaux de Minecraft : apres la rotation, +z = vers celui qui regarde
        ps.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        // origine en haut a gauche du panneau, x vers la droite, y vers le bas
        ps.translate(-W / 2, H, 0.1);
        ps.scale(1, -1, 1);
        Matrix4f m = ps.last().pose();
        VertexConsumer vc = buf.getBuffer(RenderType.textBackground());
        quad(vc, m, -0.12f, -0.12f, W + 0.12f, H + 0.12f, -0.02f, 0xFF2A1F3D);
        quad(vc, m, 0, 0, W, H, -0.01f, 0xF20B0B12);
        quad(vc, m, 0, 0, W, 0.55f, -0.005f, 0xFF6D28D9);
        String st = is.getString("state");
        if (is.isEmpty()) { text(ps, buf, "REBIRTH", W / 2, 1.6f, 0.06f, 0xFFFFFFFF, true, W - 0.4f); ps.popPose(); return; }
        text(ps, buf, is.getString("name").toUpperCase(java.util.Locale.ROOT), 0.25f, 0.12f, 0.04f, 0xFFFFFFFF, false, W - 2.4f);
        String badge = switch (st) { case "RUNNING" -> "EN COURS"; case "COUNTDOWN" -> "DÉPART"; case "PAUSED" -> "PAUSE"; case "ENDED" -> "TERMINÉ"; default -> "LIBRE"; };
        text(ps, buf, badge, W - 1.1f, 0.14f, 0.035f, st.equals("RUNNING") ? 0xFF4ADE80 : st.equals("IDLE") ? 0xFFB0B0C0 : 0xFFFDE047, true, 1.8f);
        int mode = is.getInt("screen");
        String ann = is.getString("ann"), win = is.getString("winner");
        if (mode == 0) mode = st.equals("ENDED") ? 2 : (!ann.isEmpty() && st.equals("IDLE")) ? 3 : 1;
        if (mode == 2 && !win.isEmpty()) {
            text(ps, buf, "★ VAINQUEUR ★", W / 2, 1.0f, 0.04f, 0xFFFDE047, true, W - 0.5f);
            text(ps, buf, win, W / 2, 1.8f, 0.075f, 0xFFFFFFFF, true, W - 0.5f);
            text(ps, buf, "Bravo !", W / 2, 3.1f, 0.03f, 0xFFC4B5FD, true, W - 0.5f);
        } else if (mode == 3 && !ann.isEmpty()) {
            text(ps, buf, "ANNONCE", W / 2, 0.9f, 0.04f, 0xFFC4B5FD, true, W - 0.5f);
            text(ps, buf, ann, W / 2, 1.8f, 0.08f, 0xFFFFFFFF, true, W - 0.4f);
        } else {
            String timer = is.getString("timer");
            if (!timer.isEmpty()) text(ps, buf, timer, W / 2, 0.7f, 0.07f, 0xFFFFFFFF, true, W - 0.5f);
            ListTag b = is.getList("board", Tag.TAG_COMPOUND);
            float y = timer.isEmpty() ? 0.8f : 1.45f;
            if (b.isEmpty()) text(ps, buf, st.equals("IDLE") ? "Prochain event bientôt !" : "", W / 2, 1.8f, 0.035f, 0xFFB0B0C0, true, W - 0.5f);
            for (int i = 0; i < Math.min(b.size(), timer.isEmpty() ? 6 : 5); i++) {
                CompoundTag r = b.getCompound(i);
                int col = r.contains("t") ? (r.getInt("t") == 0 ? 0xFFF87171 : r.getInt("t") == 1 ? 0xFF60A5FA : 0xFFFFFFFF) : (i == 0 ? 0xFFFDE047 : 0xFFFFFFFF);
                text(ps, buf, r.getString("n"), 0.35f, y, 0.04f, col, false, W * 0.58f);
                String v = r.getString("v");
                float vw = Math.min(W * 0.32f, font.width(v) * 0.04f);
                text(ps, buf, v, W - 0.35f - vw, y, 0.04f, 0xFFD0D0E0, false, W * 0.32f);
                y += 0.5f;
            }
        }
        ps.popPose();
    }
}
