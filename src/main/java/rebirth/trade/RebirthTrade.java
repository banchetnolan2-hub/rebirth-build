package rebirth.trade;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import rebirth.trade.block.StationBlock;
import rebirth.trade.item.BilletItem;
import rebirth.trade.net.TNet;
import rebirth.trade.server.TradeServer;

import java.util.LinkedHashMap;
import java.util.Map;

@Mod(RebirthTrade.MODID)
public class RebirthTrade {
    public static final String MODID = "rebirthtrade";

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    /** valeurs des billets, en RD */
    public static final int[] DENOMS = {10, 50, 100, 500, 1000};
    public static final Map<Integer, RegistryObject<Item>> BILLETS = new LinkedHashMap<>();

    public static final RegistryObject<Block> STATION = BLOCKS.register("trading_station",
            () -> new StationBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(2.5f).sound(SoundType.METAL).lightLevel(s -> 7).noOcclusion()));
    public static final RegistryObject<Item> STATION_ITEM = ITEMS.register("trading_station", () -> new BlockItem(STATION.get(), new Item.Properties()));

    static {
        for (int v : DENOMS) {
            Rarity r = v >= 1000 ? Rarity.EPIC : v >= 500 ? Rarity.RARE : v >= 100 ? Rarity.UNCOMMON : Rarity.COMMON;
            BILLETS.put(v, ITEMS.register("billet_" + v, () -> new BilletItem(v, new Item.Properties().rarity(r).stacksTo(64))));
        }
    }

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.literal("REBIRTH TRADE"))
            .icon(() -> new ItemStack(BILLETS.get(100).get()))
            .displayItems((params, out) -> {
                out.accept(STATION_ITEM.get());
                for (RegistryObject<Item> b : BILLETS.values()) out.accept(b.get());
            })
            .build());

    public RebirthTrade() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        BLOCKS.register(bus);
        TABS.register(bus);
        bus.addListener(this::setup);
        MinecraftForge.EVENT_BUS.register(TradeServer.class);
    }

    private void setup(FMLCommonSetupEvent e) {
        e.enqueueWork(TNet::register);
    }
}
