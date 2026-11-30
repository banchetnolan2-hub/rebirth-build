package rebirth.tech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.client.model.data.ModelData;
import org.joml.Matrix4f;
import rebirth.tech.MachineType;
import rebirth.tech.RebirthTech;
import rebirth.tech.be.MachineBE;
import rebirth.tech.block.MachineBlock;

import java.util.HashMap;
import java.util.Map;

/** Rendu anime des machines : pieces qui tournent, anneaux des reacteurs, objets et ames, sans hologramme. */
public class TechBER implements BlockEntityRenderer<MachineBE> {
    public static final ResourceLocation GEAR = RebirthTech.rl("block/part/gear"), FAN = RebirthTech.rl("block/part/fan"),
            DRILL = RebirthTech.rl("block/part/drill"), RING = RebirthTech.rl("block/part/ring"), ORB = RebirthTech.rl("block/part/orb"),
            RING_PINK = RebirthTech.rl("block/part/ring_pink"), ORB_BLUE = RebirthTech.rl("block/part/orb_blue");
    public static final ResourceLocation[] PARTS = {GEAR, FAN, DRILL, RING, ORB, RING_PINK, ORB_BLUE};
    private static final Map<String, Entity> SOULS = new HashMap<>();
    private static final int FULL = LightTexture.FULL_BRIGHT;

    public TechBER(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public boolean shouldRenderOffScreen(MachineBE be) { return be.type.multiblock(); }

    @Override
    public int getViewDistance() { return 96; }

    @Override
    public void render(MachineBE be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        Minecraft mc = Minecraft.getInstance();
        if (be.getLevel() == null) return;
        boolean on = be.getBlockState().hasProperty(MachineBlock.LIT) && be.getBlockState().getValue(MachineBlock.LIT);
        float t = be.getLevel().getGameTime() + pt;
        float spin = on ? t : 0;
        switch (be.type) {
            case CRUSHER, RECYCLER -> {
                part(mc, GEAR, ps, buf, light, 0.30, 1.0, 0.5, spin * 9, 0, 0.55f);
                part(mc, GEAR, ps, buf, light, 0.70, 1.0, 0.5, -spin * 9 + 22, 0, 0.55f);
            }
            case COMBUSTION, MAGMA -> part(mc, FAN, ps, buf, light, 0.5, 1.0, 0.5, spin * 24, 0, 0.7f);
            case WASHER, FARM, CHARGER -> part(mc, FAN, ps, buf, light, 0.5, 1.0, 0.5, spin * 14, 0, 0.5f);
            case QUARRY -> {
                double bob = on ? Math.sin(t * 0.3) * 0.05 : 0;
                part(mc, DRILL, ps, buf, light, 0.5, -0.5 + bob, 0.5, spin * 30, 0, 1f);
            }
            case RESEARCH -> part(mc, ORB_BLUE, ps, buf, FULL, 0.5, 1.3 + Math.sin(t * 0.08) * 0.05, 0.5, t * 2, t * 1.3f, 0.45f);
            case TESLA -> {
                float s = 0.5f + (on ? 0.06f * (float) Math.sin(t * 0.6) : 0);
                part(mc, ORB_BLUE, ps, buf, FULL, 0.5, 1.72, 0.5, t * 4, t * 3, s);
                if (on) part(mc, RING, ps, buf, FULL, 0.5, 1.72, 0.5, t * 6, 90 + t * 2, 0.9f);
            }
            case TELEPORTER -> {
                if (be.linkPos() != null) {
                    part(mc, RING, ps, buf, FULL, 0.5, 0.45 + Math.sin(t * 0.1) * 0.08, 0.5, t * 3, 0, 0.9f);
                    part(mc, RING, ps, buf, FULL, 0.5, 0.85 + Math.sin(t * 0.1 + 2) * 0.08, 0.5, -t * 4, 0, 0.6f);
                }
            }
            case FUSION, ANTIMATTER -> {
                if (be.formed()) {
                    int r = be.type.radius();
                    Direction back = be.front().getOpposite();
                    double cx = 0.5 + back.getStepX() * r, cy = 0.5, cz = 0.5 + back.getStepZ() * r;
                    boolean anti = be.type == MachineType.ANTIMATTER;
                    ResourceLocation ring = anti ? RING_PINK : RING;
                    float k = on ? 1 : 0.15f;
                    part(mc, ring, ps, buf, FULL, cx, cy, cz, t * 3 * k, t * 1.7f * k + 45, anti ? 4.2f : 2.6f);
                    part(mc, ring, ps, buf, FULL, cx, cy, cz, -t * 2.2f * k + 90, -t * 2.5f * k, anti ? 3.4f : 2.0f);
                    if (anti) part(mc, ring, ps, buf, FULL, cx, cy, cz, t * 4 * k, 90 + t * 3 * k, 2.4f);
                    part(mc, anti ? ORB : ORB_BLUE, ps, buf, FULL, cx, cy, cz, t * 5, t * 4, (anti ? 1.4f : 1.0f) + (on ? 0.08f * (float) Math.sin(t * 0.5) : 0));
                }
            }
            case MOB_FARM -> soul(mc, be, ps, buf, t);
            // ---------------- v3 (bloc 6)
            case WIND -> rotor(mc, be, ps, buf, light, 0.5, 2.05, 0.5, spin * 6, 2.2f);
            case HYDRO -> part(mc, FAN, ps, buf, light, 0.5, 1.0, 0.5, spin * 20, 0, 0.7f);
            case SAWMILL -> part(mc, GEAR, ps, buf, light, 0.5, 1.0, 0.5, spin * 16, 90, 0.7f);
            case PRESS -> part(mc, GEAR, ps, buf, light, 0.5, 1.0 - (on ? Math.abs(Math.sin(t * 0.25)) * 0.12 : 0), 0.5, 0, 0, 0.75f);
            case CENTRIFUGE -> {
                part(mc, RING_PINK, ps, buf, FULL, 0.5, 0.95, 0.5, spin * 25, 0, 0.7f);
                part(mc, ORB, ps, buf, FULL, 0.5, 0.95, 0.5, spin * 9, spin * 7, 0.3f);
            }
            case COMPACTOR -> part(mc, GEAR, ps, buf, light, 0.5, 1.0 - (on ? Math.abs(Math.sin(t * 0.18)) * 0.16 : 0), 0.5, 0, 0, 0.8f);
            case ARC_FURNACE -> {
                part(mc, RING, ps, buf, FULL, 0.5, 1.0, 0.5, spin * 14, 0, 0.6f);
                if (on) part(mc, ORB_BLUE, ps, buf, FULL, 0.5, 1.12 + Math.sin(t * 0.6) * 0.03, 0.5, t * 9, t * 7, 0.22f + (float) Math.abs(Math.sin(t * 0.9)) * 0.08f);
            }
            case MIXER -> part(mc, FAN, ps, buf, light, 0.5, 1.0, 0.5, spin * 12, 0, 0.7f);
            case VACUUM -> part(mc, ORB_BLUE, ps, buf, FULL, 0.5, 1.15 + Math.sin(t * 0.15) * 0.04, 0.5, t * 4, t * 3, on ? 0.45f : 0.3f);
            case DRONE -> {
                double hover = 0.75 + Math.sin(t * 0.12) * 0.08;
                part(mc, ORB, ps, buf, FULL, 0.5, hover, 0.5, t * 2, 0, 0.32f);
                for (int k = 0; k < 4; k++) {
                    double a = Math.toRadians(45 + k * 90);
                    part(mc, FAN, ps, buf, light, 0.5 + Math.cos(a) * 0.22, hover + 0.08, 0.5 + Math.sin(a) * 0.22, t * 40, 0, 0.22f);
                }
            }
            case PRINTER -> {
                ItemStack model = be.clientTemplate;
                if (!model.isEmpty()) {
                    ps.pushPose();
                    ps.translate(0.5, 1.2 + Math.sin(t * 0.1) * 0.04, 0.5);
                    ps.mulPose(Axis.YP.rotationDegrees(t * 2));
                    ps.scale(0.45f, 0.45f, 0.45f);
                    mc.getItemRenderer().renderStatic(model, ItemDisplayContext.FIXED, FULL, OverlayTexture.NO_OVERLAY, ps, buf, be.getLevel(), 0);
                    ps.popPose();
                }
            }
            case GIANT_BATTERY -> {
                if (be.formed()) {
                    Direction back = be.front().getOpposite();
                    part(mc, RING, ps, buf, FULL, 0.5 + back.getStepX(), 1.6, 0.5 + back.getStepZ(), t * 2, 90, 1.6f);
                }
            }
            // ---------------- v9
            case ROLLING_MILL -> {
                part(mc, GEAR, ps, buf, light, 0.5, 1.0, 0.32, spin * 12, 90, 0.5f);
                part(mc, GEAR, ps, buf, light, 0.5, 1.0, 0.68, -spin * 12 + 20, 90, 0.5f);
            }
            case WIRE_DRAWER -> part(mc, FAN, ps, buf, light, 0.5, 1.0, 0.5, spin * 30, 0, 0.5f);
            case CIRCUIT_FACTORY -> part(mc, ORB_BLUE, ps, buf, FULL, 0.5, 1.08 + (on ? Math.sin(t * 0.4) * 0.03 : 0), 0.5, t * 3, 0, on ? 0.3f : 0.2f);
            case REFINERY -> part(mc, FAN, ps, buf, light, 0.5, 1.0, 0.5, spin * 18, 0, 0.6f);
            case CHEM_PLANT -> {
                part(mc, RING_PINK, ps, buf, FULL, 0.5, 1.0, 0.5, spin * 8, 0, 0.6f);
                if (on) part(mc, ORB, ps, buf, FULL, 0.5, 1.15 + Math.sin(t * 0.3) * 0.05, 0.5, t * 5, t * 3, 0.2f);
            }
            case ASSEMBLY_LINE -> {
                // l'objet avance sur les 3 tapis derriere la machine jusqu'a elle
                ItemStack it = be.clientTemplate;
                if (!it.isEmpty() && be.formed()) {
                    Direction back = be.front().getOpposite();
                    float f = be.maxProgress <= 0 ? 0 : Math.min(1f, (be.progress + (on ? pt : 0)) / (float) be.maxProgress);
                    double dist = 3.0 * (1 - f);
                    ps.pushPose();
                    ps.translate(0.5 + back.getStepX() * dist, 0.32, 0.5 + back.getStepZ() * dist);
                    ps.mulPose(Axis.YP.rotationDegrees(-be.front().toYRot()));
                    ps.mulPose(Axis.XP.rotationDegrees(90));
                    ps.scale(0.4f, 0.4f, 0.4f);
                    mc.getItemRenderer().renderStatic(it, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, ps, buf, be.getLevel(), 0);
                    ps.popPose();
                }
                part(mc, GEAR, ps, buf, light, 0.5, 1.0, 0.5, spin * 10, 0, 0.6f);
            }
            case GREENHOUSE -> {
                // la plante pousse sous la verriere
                ItemStack seed = be.clientTemplate;
                if (!seed.isEmpty()) {
                    var plant = rebirth.tech.logic.Recipes9.plant(seed, null);
                    if (plant != null) {
                        float f = be.maxProgress <= 0 ? 1 : Math.max(0.15f, Math.min(1f, be.progress / (float) be.maxProgress));
                        if (plant.getBlock() instanceof net.minecraft.world.level.block.CropBlock cb) plant = cb.getStateForAge(Math.round(cb.getMaxAge() * f));
                        float sc = 0.55f * (0.5f + 0.5f * f);
                        ps.pushPose();
                        ps.translate(0.5 - sc / 2, 0.19, 0.5 - sc / 2);
                        ps.scale(sc, sc, sc);
                        mc.getBlockRenderer().renderSingleBlock(plant, ps, buf, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.cutout());
                        ps.popPose();
                    }
                }
            }
            case SOUND -> {
                if (be.playing) {
                    float beat = (float) Math.abs(Math.sin(t * 0.45));
                    part(mc, RING_PINK, ps, buf, FULL, 0.5, 1.02 + beat * 0.04, 0.5, t * 2, 0, 0.55f + beat * 0.12f);
                    if (((int) t) % 12 == 0 && pt < 0.2f) be.getLevel().addParticle(net.minecraft.core.particles.ParticleTypes.NOTE,
                            be.getBlockPos().getX() + 0.5, be.getBlockPos().getY() + 1.3, be.getBlockPos().getZ() + 0.5, (t % 24) / 24.0, 0, 0);
                }
            }
            case VENDING -> {
                // les produits derriere la vitre
                var l = rebirth.tech.logic.Recipes9.products();
                Direction f = be.front();
                for (int i = 0; i < Math.min(6, l.size()); i++) {
                    ItemStack st = new ItemStack(rebirth.tech.logic.Recipes9.item(l.get(i).item()));
                    int col = i % 2, row = i / 2;
                    ps.pushPose();
                    ps.translate(0.5, 0, 0.5);
                    ps.mulPose(Axis.YP.rotationDegrees(-f.toYRot() + 180));
                    ps.translate(-0.17 + col * 0.26, 0.74 - row * 0.24, -0.38);
                    ps.scale(0.18f, 0.18f, 0.18f);
                    mc.getItemRenderer().renderStatic(st, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, ps, buf, be.getLevel(), 0);
                    ps.popPose();
                }
            }
            default -> {}
        }
        // v2.1 : hologramme au-dessus des machines retire (les infos restent dans l'interface et l'appli Usine)
    }

    /** dessine une piece (modele JSON) centree en (x,y,z), tournee autour de Y puis X, a l'echelle s */
    private static void part(Minecraft mc, ResourceLocation id, PoseStack ps, MultiBufferSource buf, int light, double x, double y, double z, float yaw, float pitch, float s) {
        BakedModel m = mc.getModelManager().getModel(id);
        ps.pushPose();
        ps.translate(x, y, z);
        ps.mulPose(Axis.YP.rotationDegrees(yaw));
        if (pitch != 0) ps.mulPose(Axis.XP.rotationDegrees(pitch));
        ps.scale(s, s, s);
        ps.translate(-0.5, -0.5, -0.5);
        mc.getBlockRenderer().getModelRenderer().renderModel(ps.last(), buf.getBuffer(RenderType.translucent()), null, m, 1f, 1f, 1f, light,
                OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.translucent());
        ps.popPose();
    }

    /** pales d'eolienne : helice verticale face a l'avant de la machine, qui tourne autour de l'axe avant */
    private static void rotor(Minecraft mc, MachineBE be, PoseStack ps, MultiBufferSource buf, int light, double x, double y, double z, float spin, float s) {
        BakedModel m = mc.getModelManager().getModel(FAN);
        Direction f = be.front();
        ps.pushPose();
        ps.translate(x + f.getStepX() * 0.45, y, z + f.getStepZ() * 0.45);
        ps.mulPose(Axis.YP.rotationDegrees(-f.toYRot()));
        ps.mulPose(Axis.XP.rotationDegrees(90));
        ps.mulPose(Axis.YP.rotationDegrees(spin));
        ps.scale(s, s, s);
        ps.translate(-0.5, -0.5, -0.5);
        mc.getBlockRenderer().getModelRenderer().renderModel(ps.last(), buf.getBuffer(RenderType.translucent()), null, m, 1f, 1f, 1f, light,
                OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.translucent());
        ps.popPose();
    }

    private static void soul(Minecraft mc, MachineBE be, PoseStack ps, MultiBufferSource buf, float t) {
        if (be.clientSoul.isEmpty()) return;
        Entity e = SOULS.computeIfAbsent(be.clientSoul, id -> EntityType.byString(id).map(et -> et.create(be.getLevel())).orElse(null));
        if (e == null) return;
        float size = Math.max(e.getBbHeight(), e.getBbWidth());
        float s = 0.5f / Math.max(0.5f, size);
        ps.pushPose();
        ps.translate(0.5, 1.02 + Math.sin(t * 0.07) * 0.04, 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(t * 1.5f));
        ps.scale(s, s, s);
        mc.getEntityRenderDispatcher().render(e, 0, 0, 0, 0, 0, ps, buf, FULL);
        ps.popPose();
    }
}
