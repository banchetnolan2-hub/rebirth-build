package rebirth.tech.client.games;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

/** Toile de jeu dessinee sur l'ecran d'une TV dans le monde (pleine lumiere, chaque forme un poil devant la precedente). */
public class WorldPainter implements Painter {
    private final PoseStack ps;
    private final MultiBufferSource buf;
    private final float zStep;
    private float z = 0;

    public WorldPainter(PoseStack ps, MultiBufferSource buf, float scale) { this.ps = ps; this.buf = buf; this.zStep = 0.0006f / scale; }

    @Override
    public void rect(float x, float y, float w, float h, int c) {
        if (w <= 0 || h <= 0) return;
        z += zStep;
        Matrix4f m = ps.last().pose();
        VertexConsumer v = buf.getBuffer(RenderType.debugQuads());
        int a = c >>> 24, r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        v.vertex(m, x, y, z).color(r, g, b, a).endVertex();
        v.vertex(m, x, y + h, z).color(r, g, b, a).endVertex();
        v.vertex(m, x + w, y + h, z).color(r, g, b, a).endVertex();
        v.vertex(m, x + w, y, z).color(r, g, b, a).endVertex();
    }

    @Override
    public void text(String s, float x, float y, int c, float scale) {
        z += zStep * 4;
        ps.pushPose();
        ps.translate(x, y, z);
        ps.scale(scale / 2f, scale / 2f, 1);
        font().drawInBatch(s, 0, 0, c, false, ps.last().pose(), buf, Font.DisplayMode.NORMAL, 0, 0xF000F0);
        ps.popPose();
    }
}
