package rebirth.tech;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import rebirth.tech.net.TNet;

@Mod(RebirthTech.MODID)
public class RebirthTech {
    public static final String MODID = "rebirthtech";

    public static ResourceLocation rl(String p) { return new ResourceLocation(MODID, p); }

    public static boolean plus() { return ModList.get().isLoaded("rebirthplus"); }

    public RebirthTech() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        Reg.register(bus);
        bus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(TNet::register));
    }
}
