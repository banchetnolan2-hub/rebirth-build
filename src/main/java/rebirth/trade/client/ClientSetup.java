package rebirth.trade.client;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import rebirth.trade.RebirthTrade;

/** Enregistrement cote client : le rendu des ecrans geants. */
@Mod.EventBusSubscriber(modid = RebirthTrade.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(RebirthTrade.SCREEN_BE.get(), ScreenRenderer::new);
    }
}
