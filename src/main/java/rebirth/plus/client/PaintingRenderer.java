package rebirth.plus.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import rebirth.plus.RebirthPlus;
import rebirth.plus.entity.PhotoPainting;

/** Dessine un tableau photo : cadre en bois sombre + l'image (decoupee pour remplir le tableau). */
public class PaintingRenderer extends EntityRenderer<PhotoPainting> {
    private static final ResourceLocation FRAME = RebirthPlus.rl("textures/entity/photo_frame.png");

    public PaintingRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    @Override
    public ResourceLocation getTextureLocation(PhotoPainting e) { return FRAME; }

    @Override
    public void render(PhotoPainting e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(180f - e.getYRot()));
        float w = e.bw, h = e.bh;
        float x0 = -w / 2f, x1 = w / 2f, y0 = -h / 2f, y1 = h / 2f;
        // cadre (plaque un peu plus grande, derriere)
        VertexConsumer fr = buf.getBuffer(RenderType.entitySolid(FRAME));
        quad(ps, fr, x0, y0, x1, y1, -0.025f, 0, 0, 1, 1, light);
        // image
        Photos.Tex t = Photos.bestStill(e.photo);
        float b = 0.0625f;
        if (t != null) {
            float k = Math.max(w / t.w(), h / t.h());
            float uw = (w / k) / t.w(), vh = (h / k) / t.h();
            float u0 = (1 - uw) / 2f, v0 = (1 - vh) / 2f;
            VertexConsumer im = buf.getBuffer(RenderType.entityCutoutNoCull(t.id()));
            quad(ps, im, x0 + b, y0 + b, x1 - b, y1 - b, -0.032f, u0, v0, u0 + uw, v0 + vh, light);
        }
        ps.popPose();
        super.render(e, yaw, pt, ps, buf, light);
    }

    /** quad tourne vers -z (face avant du tableau) ; u inverse car on le regarde de face */
    private static void quad(PoseStack ps, VertexConsumer c, float x0, float y0, float x1, float y1, float z, float u0, float v0, float u1, float v1, int light) {
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        v(c, m, n, x1, y0, z, u0, v1, light);
        v(c, m, n, x0, y0, z, u1, v1, light);
        v(c, m, n, x0, y1, z, u1, v0, light);
        v(c, m, n, x1, y1, z, u0, v0, light);
    }

    private static void v(VertexConsumer c, Matrix4f m, Matrix3f n, float x, float y, float z, float u, float vv, int light) {
        c.vertex(m, x, y, z).color(255, 255, 255, 255).uv(u, vv).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 0, -1).endVertex();
    }
}
