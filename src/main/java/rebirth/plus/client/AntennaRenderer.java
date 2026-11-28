package rebirth.plus.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraftforge.client.model.data.ModelData;
import rebirth.plus.RebirthPlus;
import rebirth.plus.netblocks.NetBlocks;

/** Pylone de l'antenne : 10 troncons au-dessus du socle, les paraboles et la lampe rouge qui clignote. */
public class AntennaRenderer implements BlockEntityRenderer<NetBlocks.AntennaBE> {
    public static final ResourceLocation MAST = RebirthPlus.rl("block/antenna_mast"), TOP = RebirthPlus.rl("block/antenna_top"), LAMP = RebirthPlus.rl("block/antenna_lamp");

    public AntennaRenderer(BlockEntityRendererProvider.Context c) {}

    private static void draw(PoseStack ps, MultiBufferSource buf, ResourceLocation id, int light) {
        BakedModel m = Minecraft.getInstance().getModelManager().getModel(id);
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(ps.last(), buf.getBuffer(RenderType.cutout()), null, m, 1f, 1f, 1f, light,
                OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.cutout());
    }

    @Override
    public void render(NetBlocks.AntennaBE be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        ps.pushPose();
        for (int i = 1; i <= 10; i++) {
            ps.translate(0, 1, 0);
            draw(ps, buf, MAST, light);
        }
        ps.translate(0, 1, 0);
        draw(ps, buf, TOP, light);
        long t = be.getLevel() == null ? 0 : be.getLevel().getGameTime();
        boolean on = (t / 15) % 2 == 0;
        draw(ps, buf, LAMP, on ? 0xF000F0 : light);
        ps.popPose();
    }

    @Override public boolean shouldRenderOffScreen(NetBlocks.AntennaBE be) { return true; }

    @Override public int getViewDistance() { return 256; }
}
