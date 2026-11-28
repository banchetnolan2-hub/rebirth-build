package rebirth.tech.client.games;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import rebirth.tech.be.TvBE;
import rebirth.tech.block.TvBlock;
import rebirth.tech.games.ConsoleManager;
import rebirth.tech.games.GameInfo;

/** Dessine l'ecran de la TV (seulement depuis le bloc en bas a gauche, pour toute la surface). */
public class TvRenderer implements BlockEntityRenderer<TvBE> {
    public TvRenderer(BlockEntityRendererProvider.Context c) {}

    @Override
    public void render(TvBE be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        var level = be.getLevel();
        if (level == null) return;
        int[] r = TvBlock.rect(level, be.getBlockPos());
        if (r == null) return;
        Direction f = be.getBlockState().getValue(TvBlock.FACING);
        float W = r[0], H = r[1], m = 1.5f / 16;
        float aw = W - 2 * m, ah = H - 2 * m, s = Math.min(aw / 160f, ah / 100f);
        float padx = (aw - 160 * s) / 2, pady = (ah - 100 * s) / 2;
        float angle = switch (f) { case EAST -> 90; case SOUTH -> 180; case WEST -> 270; default -> 0; };
        ps.pushPose();
        ps.translate(0.5, 0, 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(-angle));
        ps.translate(-0.5, 0, -0.5);
        ps.translate(1 - m - padx, H - m - pady, 13 / 16f - 0.004f);
        ps.mulPose(Axis.YP.rotationDegrees(180));
        ps.scale(s, -s, s);
        WorldPainter p = new WorldPainter(ps, buf, s);
        p.rect(-padx / s, -pady / s, aw / s, ah / s, 0xFF000000);
        CompoundTag t = ClientConsole.forTv(be.getBlockPos());
        long now = System.currentTimeMillis();
        if (t == null) MultiRender.idle(p, now, null, null);
        else {
            GameInfo info = GameInfo.get(t.getString("game"));
            String name = info == null ? "" : info.name();
            if (t.getInt("status") == ConsoleManager.LOBBY) MultiRender.idle(p, now, name, "Salon : " + t.getList("names", 8).size() + " joueur(s)");
            else {
                CompoundTag spectator = t.copy();
                spectator.putInt("me", -1);
                MultiRender.render(spectator, p, now, -1);
            }
        }
        ps.popPose();
    }

    @Override public boolean shouldRenderOffScreen(TvBE be) { return true; }

    @Override public int getViewDistance() { return 96; }

    @Override public boolean shouldRender(TvBE be, Vec3 cam) { return Vec3.atCenterOf(be.getBlockPos()).closerThan(cam, getViewDistance()); }
}
