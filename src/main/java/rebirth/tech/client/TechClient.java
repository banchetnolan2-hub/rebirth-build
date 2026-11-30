package rebirth.tech.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;
import rebirth.tech.RebirthTech;
import rebirth.tech.Reg;
import rebirth.tech.item.ConcentrateItem;

public final class TechClient {
    public static final KeyMapping TREE = new KeyMapping("key.rebirthtech.tree", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.rebirthtech");

    private TechClient() {}

    @Mod.EventBusSubscriber(modid = RebirthTech.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBus {
        @SubscribeEvent
        public static void setup(FMLClientSetupEvent e) {
            e.enqueueWork(() -> {
                MenuScreens.register(Reg.MENU.get(), MachineScreen::new);
                MenuScreens.register(Reg.TERMINAL_MENU.get(), TerminalScreen::new);
                if (RebirthTech.plus()) PlusClientHook.install();
                rebirth.tech.be.MachineBE.CLIENT_SOUND = SoundClient::update;
            });
        }

        @SubscribeEvent
        public static void colors(RegisterColorHandlersEvent.Item e) {
            e.register((stack, tint) -> tint == 0 ? 0xFF000000 | ConcentrateItem.color(stack) : -1, Reg.CONCENTRATE.get());
            e.register((stack, tint) -> tint == 1 ? 0xFF000000 | rebirth.tech.item.CartridgeItem.color(stack) : -1, Reg.CARTRIDGE.get());
            // coque de la tablette : couleur achetee (NBT "skinc", ecrite par REBIRTH+)
            e.register((stack, tint) -> tint != 1 ? -1 : stack.hasTag() && stack.getTag().contains("skinc") ? 0xFF000000 | stack.getTag().getInt("skinc") : 0xFF5C6680, Reg.TABLET.get());
            e.register((stack, tint) -> tint == 0 ? 0xFF546186 : -1, Reg.COMPUTER.get());
        }

        /** boitier du PC : couleur de PC achetee */
        @SubscribeEvent
        public static void blockColors(RegisterColorHandlersEvent.Block e) {
            e.register((state, level, pos, tint) -> {
                if (tint != 0) return -1;
                if (level != null && pos != null && level.getBlockEntity(pos) instanceof rebirth.tech.be.ComputerBE be && be.color != 0) return 0xFF000000 | be.color;
                return 0xFF546186;
            }, Reg.COMPUTER.get());
            // v9 : kits de peinture des machines
            Block[] machines = Reg.MACHINES.values().stream().map(net.minecraftforge.registries.RegistryObject::get).toArray(Block[]::new);
            e.register((state, level, pos, tint) -> {
                if (tint != 0 || level == null || pos == null) return -1;
                if (level.getBlockEntity(pos) instanceof rebirth.tech.be.MachineBE be && !be.skin.isEmpty()) {
                    int c = rebirth.tech.item.SkinKit.color(be.skin);
                    return c < 0 ? -1 : 0xFF000000 | c;
                }
                return -1;
            }, machines);
        }

        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) { e.register(TREE); }

        @SubscribeEvent
        public static void renderers(net.minecraftforge.client.event.EntityRenderersEvent.RegisterRenderers e) {
            for (rebirth.tech.MachineType t : rebirth.tech.MachineType.values()) e.registerBlockEntityRenderer(Reg.MACHINE_BE.get(t).get(), TechBER::new);
            e.registerBlockEntityRenderer(Reg.TV_BE.get(), rebirth.tech.client.games.TvRenderer::new);
            e.registerBlockEntityRenderer(Reg.CONNECTOR_BE.get(), WireRenderer::new);
        }

        @SubscribeEvent
        public static void models(net.minecraftforge.client.event.ModelEvent.RegisterAdditional e) {
            for (var id : TechBER.PARTS) e.register(id);
        }
    }

    @Mod.EventBusSubscriber(modid = RebirthTech.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static final class ForgeBus {
        @SubscribeEvent
        public static void logout(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) { SoundClient.releaseAll(); }

        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            while (TREE.consumeClick()) if (mc.player != null && mc.screen == null) ClientResearch.openTree();
            SoundClient.tick();
        }
    }
}
