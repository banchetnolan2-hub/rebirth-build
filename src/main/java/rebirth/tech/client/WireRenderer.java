package rebirth.tech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import rebirth.tech.RebirthTech;
import rebirth.tech.be.ConnectorBE;

/** Les cables aeriens : un fil gaine qui pend un peu entre deux connecteurs. */
public class WireRenderer implements BlockEntityRenderer<ConnectorBE> {
    private static final ResourceLocation TEX = RebirthTech.rl("textures/block/aerial_wire.png");

    public WireRenderer(BlockEntityRendererProvider.Context c) {}

    @Override public boolean shouldRenderOffScreen(ConnectorBE be) { return true; }

    @Override public int getViewDistance() { return 96; }

    @Override
    public void render(ConnectorBE be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        if (be.getLevel() == null) return;
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(TEX));
        Vec3 origin = Vec3.atLowerCornerOf(be.getBlockPos());
        for (BlockPos p : be.links) {
            if (p.asLong() < be.getBlockPos().asLong()) continue; // chaque fil n'est dessine qu'une fois
            if (!(be.getLevel().getBlockEntity(p) instanceof ConnectorBE o)) continue;
            Vec3 a = be.tip().subtract(origin), b = o.tip().subtract(origin);
            int n = 16;
            Vec3 prev = a;
            for (int i = 1; i <= n; i++) {
                Vec3 q = ConnectorBE.sag(a, b, i / (double) n);
                ribbon(ps, vc, prev, q, light, i);
                prev = q;
            }
        }
    }

    private static void ribbon(PoseStack ps, VertexConsumer vc, Vec3 a, Vec3 b, int light, int i) {
        Matrix4f m = ps.last().pose();
        Matrix3f nm = ps.last().normal();
        double w = 0.035;
        Vec3 d = b.subtract(a).normalize();
        Vec3 side = d.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() < 1e-4) side = new Vec3(1, 0, 0);
        side = side.normalize().scale(w);
        Vec3 up = side.cross(d).normalize().scale(w);
        float u0 = (i % 2) * 0.5f, u1 = u0 + 0.5f;
        quad(vc, m, nm, a.add(side), a.subtract(side), b.subtract(side), b.add(side), u0, u1, light);
        quad(vc, m, nm, a.add(up), a.subtract(up), b.subtract(up), b.add(up), u0, u1, light);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 p1, Vec3 p2, Vec3 p3, Vec3 p4, float u0, float u1, int light) {
        v(vc, m, n, p1, u0, 0, light); v(vc, m, n, p2, u0, 1, light); v(vc, m, n, p3, u1, 1, light); v(vc, m, n, p4, u1, 0, light);
    }

    private static void v(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 p, float u, float v, int light) {
        vc.vertex(m, (float) p.x, (float) p.y, (float) p.z).color(255, 255, 255, 255).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 1, 0).endVertex();
    }
}
