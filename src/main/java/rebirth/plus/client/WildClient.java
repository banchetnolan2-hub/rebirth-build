package rebirth.plus.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import rebirth.plus.RebirthPlus;
import rebirth.plus.wild.WildBlocks;

/** Cote client de l'exploration et de la nature : jumelles, cannes, balises (bip + colonne de lumiere), aquarium. */
public final class WildClient {
    private WildClient() {}

    @Mod.EventBusSubscriber(modid = RebirthPlus.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBus {
        @SubscribeEvent
        public static void setup(FMLClientSetupEvent e) {
            e.enqueueWork(() -> {
                for (var rod : new net.minecraft.world.item.Item[]{RebirthPlus.IRON_ROD.get(), RebirthPlus.CARBON_ROD.get(), RebirthPlus.LEGENDARY_ROD.get()})
                    ItemProperties.register(rod, new ResourceLocation("cast"), (s, l, ent, seed) -> {
                        if (ent == null) return 0f;
                        boolean main = ent.getMainHandItem() == s, off = ent.getOffhandItem() == s;
                        if (ent.getMainHandItem().getItem() instanceof net.minecraft.world.item.FishingRodItem) off = false;
                        return (main || off) && ent instanceof Player p && p.fishing != null ? 1f : 0f;
                    });
            });
        }

        /** coque des telephones : couleur achetee (NBT "skinc") sur le calque 1 */
        @SubscribeEvent
        public static void colors(net.minecraftforge.client.event.RegisterColorHandlersEvent.Item e) {
            e.register((stack, layer) -> layer != 1 ? -1 : stack.hasTag() && stack.getTag().contains("skinc") ? 0xFF000000 | stack.getTag().getInt("skinc") : 0xFF4A4258,
                    RebirthPlus.PHONE.get(), RebirthPlus.PHONE_5G.get());
            for (var o : RebirthPlus.OUTFITS)
                e.register((stack, layer) -> layer != 0 ? -1 : 0xFF000000 | ((rebirth.plus.wear.Outfits.Piece) stack.getItem()).getColor(stack), o.get());
        }

        @SubscribeEvent
        public static void models(net.minecraftforge.client.event.ModelEvent.RegisterAdditional e) {
            e.register(AntennaRenderer.MAST); e.register(AntennaRenderer.TOP); e.register(AntennaRenderer.LAMP);
        }

        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
            e.registerEntityRenderer(RebirthPlus.PAINTING_ENTITY.get(), PaintingRenderer::new);
            e.registerBlockEntityRenderer(RebirthPlus.ANTENNA_BE.get(), AntennaRenderer::new);
            e.registerBlockEntityRenderer(RebirthPlus.AQUARIUM_BE.get(), AquariumRenderer::new);
            e.registerBlockEntityRenderer(RebirthPlus.EVENT_SCREEN_BE.get(), EventScreenRenderer::new);
            RebirthPlus.LOG.info("[REBIRTH+] rendus enregistres (tableaux, aquarium)");
        }
    }

    @Mod.EventBusSubscriber(modid = RebirthPlus.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static final class ForgeBus {
        private static int beep = 0;

        @SubscribeEvent
        public static void fov(ComputeFovModifierEvent e) {
            Player p = e.getPlayer();
            if (p.isUsingItem() && p.getUseItem().is(RebirthPlus.BINOCULARS.get())) e.setNewFovModifier(0.06f);
        }

        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null || mc.isPaused()) return;
            ListTag near = ClientState.beacons.getList("near", Tag.TAG_COMPOUND);
            double best = 1e9;
            for (int i = 0; i < near.size(); i++) {
                CompoundTag b = near.getCompound(i);
                double d = Math.hypot(b.getInt("x") + 0.5 - mc.player.getX(), b.getInt("z") + 0.5 - mc.player.getZ());
                best = Math.min(best, d);
                // colonne de lumiere visible a 32 blocs
                if (d < 32 && mc.level.getGameTime() % 3 == 0) {
                    int y = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, b.getInt("x"), b.getInt("z"));
                    for (int k = 0; k < 6; k++)
                        mc.level.addParticle(ParticleTypes.END_ROD, b.getInt("x") + 0.5, y + 0.2 + Math.random() * 14, b.getInt("z") + 0.5, 0, 0.04, 0);
                }
            }
            // v5 : plus de bip sonore pres des balises (demande de l'admin) ; le radar et la colonne de lumiere restent
        }
    }

    /** aquarium : les poissons nagent en rond dans le verre */
    public static class AquariumRenderer implements BlockEntityRenderer<WildBlocks.AquariumBE> {
        public AquariumRenderer(BlockEntityRendererProvider.Context c) {}

        @Override
        public void render(WildBlocks.AquariumBE be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
            if (be.getLevel() == null) return;
            float t = (be.getLevel().getGameTime() + pt) / 20f;
            for (int i = 0; i < be.fish.size(); i++) {
                ItemStack s = be.fish.get(i);
                if (s.isEmpty()) continue;
                float a = t * 0.8f + i * 2.1f;
                ps.pushPose();
                ps.translate(0.5 + Math.cos(a) * 0.22, 0.35 + i * 0.17 + Math.sin(t * 2 + i) * 0.03, 0.5 + Math.sin(a) * 0.22);
                ps.mulPose(com.mojang.math.Axis.YP.rotation((float) -a));
                ps.scale(0.45f, 0.45f, 0.45f);
                Minecraft.getInstance().getItemRenderer().renderStatic(s, ItemDisplayContext.FIXED, light, overlay, ps, buf, be.getLevel(), i);
                ps.popPose();
            }
        }
    }
}
