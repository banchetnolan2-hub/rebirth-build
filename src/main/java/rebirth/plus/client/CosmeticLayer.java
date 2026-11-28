package rebirth.plus.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import rebirth.plus.Catalog;
import rebirth.plus.RebirthPlus;

/**
 * Chapeaux 3D (sur la tete) et compagnons (qui flottent pres de l'epaule et reagissent).
 * Les modeles sont dans assets/rebirthplus/models/hat/ et models/pet/ (format Blockbench « bloc »).
 */
public class CosmeticLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    /** apercu de la garde-robe (joueur local seulement, pendant que l'ecran est ouvert) */
    public static String previewHat = null, previewPet = null;
    public static long previewUntil = 0;

    public CosmeticLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> p) { super(p); }

    public static ResourceLocation model(String kind, String id) { return RebirthPlus.rl(kind + "/" + id); }

    @Mod.EventBusSubscriber(modid = RebirthPlus.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBus {
        @SubscribeEvent
        public static void models(ModelEvent.RegisterAdditional e) {
            for (Catalog.Cosmetic c : Catalog.COSMETICS.values()) {
                if (c.slot() == Catalog.Slot.HAT) e.register(model("hat", c.id()));
                if (c.slot() == Catalog.Slot.PET) e.register(model("pet", c.id()));
            }
        }

        @SubscribeEvent
        @SuppressWarnings("unchecked")
        public static void layers(EntityRenderersEvent.AddLayers e) {
            for (String skin : e.getSkins()) {
                var r = e.getSkin(skin);
                if (r instanceof PlayerRenderer pr) pr.addLayer(new CosmeticLayer(pr));
            }
        }
    }

    private static String equipped(AbstractClientPlayer p, String key, String preview) {
        Minecraft mc = Minecraft.getInstance();
        if (p == mc.player && preview != null && System.currentTimeMillis() < previewUntil) return preview;
        if (!rebirth.plus.Catalog.COSMETICS_ON || !Settings.cosmetics) return "";
        CompoundTag t = ClientState.players.get(p.getUUID());
        return t == null ? "" : t.getString(key);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, float limb, float limbAmt, float pt, float age, float headYaw, float headPitch) {
        if (p.isInvisible()) return;
        Minecraft mc = Minecraft.getInstance();
        String hat = equipped(p, "h", previewHat);
        if (!hat.isEmpty()) {
            BakedModel m = mc.getModelManager().getModel(model("hat", hat));
            ps.pushPose();
            getParentModel().head.translateAndRotate(ps);
            // 1 unite du modele = 1 pixel du joueur ; la tete occupe x 4..12, y 0..8, z 4..12 (le dessus de la tete est a y = 8)
            ps.scale(1f, -1f, -1f);
            ps.translate(-0.5, 0, -0.5);
            draw(mc, m, ps, buf, hat.equals("hat_aureole") ? LightTexture.FULL_BRIGHT : light);
            ps.popPose();
        }
        String pet = equipped(p, "p", previewPet);
        if (!pet.isEmpty()) {
            BakedModel m = mc.getModelManager().getModel(model("pet", pet));
            float t = age;
            // il reagit : saute quand le joueur frappe, tourne vite quand il court
            float hop = p.swingTime > 0 ? (float) Math.sin(p.swingTime * 0.5) * 0.25f : 0;
            float spin = p.isSprinting() ? t * 12 : (float) Math.sin(t * 0.05) * 25;
            ps.pushPose();
            ps.translate(0.75, -0.35 + Math.sin(t * 0.12) * 0.08 - hop, 0.15);
            ps.mulPose(Axis.YP.rotationDegrees(spin));
            ps.scale(0.4f, -0.4f, -0.4f);
            ps.translate(-0.5, -0.5, -0.5);
            draw(mc, m, ps, buf, pet.equals("pet_cube") || pet.equals("pet_etoile") || pet.equals("pet_fantome") ? LightTexture.FULL_BRIGHT : light);
            ps.popPose();
        }
    }

    private static void draw(Minecraft mc, BakedModel m, PoseStack ps, MultiBufferSource buf, int light) {
        mc.getBlockRenderer().getModelRenderer().renderModel(ps.last(), buf.getBuffer(RenderType.cutout()), null, m, 1f, 1f, 1f, light,
                OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.cutout());
    }
}
