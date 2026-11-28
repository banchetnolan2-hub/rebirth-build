package rebirth.tech.client.games;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

/** Toile de jeu dessinee dans un ecran (ox, oy = coin haut-gauche, k = echelle). */
public class GuiPainter implements Painter {
    private final GuiGraphics g;
    private final float ox, oy, k;

    public GuiPainter(GuiGraphics g, float ox, float oy, float k) { this.g = g; this.ox = ox; this.oy = oy; this.k = k; }

    @Override
    public void rect(float x, float y, float w, float h, int c) {
        if (w <= 0 || h <= 0) return;
        Matrix4f m = g.pose().last().pose();
        VertexConsumer v = g.bufferSource().getBuffer(RenderType.gui());
        float x0 = ox + x * k, y0 = oy + y * k, x1 = ox + (x + w) * k, y1 = oy + (y + h) * k;
        int a = c >>> 24, r = (c >> 16) & 255, gg = (c >> 8) & 255, b = c & 255;
        v.vertex(m, x0, y0, 0).color(r, gg, b, a).endVertex();
        v.vertex(m, x0, y1, 0).color(r, gg, b, a).endVertex();
        v.vertex(m, x1, y1, 0).color(r, gg, b, a).endVertex();
        v.vertex(m, x1, y0, 0).color(r, gg, b, a).endVertex();
    }

    @Override
    public void text(String s, float x, float y, int c, float scale) {
        g.flush();
        g.pose().pushPose();
        g.pose().translate(ox + x * k, oy + y * k, 0);
        g.pose().scale(scale * k / 2f, scale * k / 2f, 1);
        g.drawString(font(), s, 0, 0, c, false);
        g.pose().popPose();
    }

    /** a appeler a la fin pour tout afficher */
    public void done() { g.flush(); }
}
