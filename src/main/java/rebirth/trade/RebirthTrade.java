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
    public static final DeferredRegister<net.minecraft.world.level.block.entity.BlockEntityType<?>> BES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    /** valeurs des billets, en RD */
    public static final int[] DENOMS = {10, 50, 100, 500, 1000};
    public static final Map<Integer, RegistryObject<Item>> BILLETS = new LinkedHashMap<>();

    public static final RegistryObject<Block> STATION = BLOCKS.register("trading_station",
            () -> new StationBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(2.5f).sound(SoundType.METAL).lightLevel(s -> 7).noOcclusion()));
    public static final RegistryObject<Item> STATION_ITEM = ITEMS.register("trading_station", () -> new BlockItem(STATION.get(), new Item.Properties()));

    public static final RegistryObject<Block> SCREEN = BLOCKS.register("market_screen",
            () -> new rebirth.trade.block.ScreenBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.5f).sound(SoundType.GLASS).lightLevel(s -> 10).noOcclusion()));
    public static final RegistryObject<Item> SCREEN_ITEM = ITEMS.register("market_screen", () -> new BlockItem(SCREEN.get(), new Item.Properties()));
    public static final RegistryObject<net.minecraft.world.level.block.entity.BlockEntityType<rebirth.trade.block.ScreenBE>> SCREEN_BE = BES.register("market_screen",
            () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(rebirth.trade.block.ScreenBE::new, RebirthTrade.SCREEN.get(), RebirthTrade.TICKER.get()).build(null));

    /** deco et accessoires : id, boite (nord, en pixels), lumiere, action (genere par tools/gen_deco.py) */
    static final Object[][] DECO = {
            {"trader_desk", 0, 0, 0, 16, 15, 16, 0, ""},
            {"trader_chair", 3, 0, 3, 13, 16, 13, 0, ""},
            {"desk_monitors", 0, 0, 6, 16, 11, 12, 7, "station"},
            {"desk_lamp", 5, 0, 5, 11, 12, 11, 13, ""},
            {"desk_phone", 3, 0, 4, 13, 5, 12, 0, ""},
            {"filing_cabinet", 2, 0, 2, 14, 16, 14, 0, ""},
            {"whiteboard", 0, 0, 13, 16, 15, 16, 0, ""},
            {"bull_statue", 1, 0, 2, 15, 13, 14, 0, ""},
            {"bear_statue", 2, 0, 2, 14, 12, 14, 0, ""},
            {"opening_bell", 3, 0, 3, 13, 14, 13, 0, "bell"},
            {"trade_globe", 3, 0, 3, 13, 14, 13, 0, ""},
            {"market_clocks", 0, 5, 15, 16, 11, 16, 0, ""},
            {"bourse_sign", 0, 5, 14, 16, 11, 16, 15, ""},
            {"cash_stack", 3, 0, 3, 13, 5, 12, 0, ""},
            {"gold_bars", 2, 0, 3, 13, 4, 13, 0, ""},
            {"safe", 1, 0, 1, 15, 16, 15, 0, ""},
            {"briefcase", 2, 0, 5, 14, 10, 11, 0, ""},
            {"cash_counter", 3, 0, 4, 13, 7, 12, 0, ""},
            {"payment_terminal", 5, 0, 4, 11, 6, 12, 0, "bank"},
            {"atm", 1, 0, 2, 15, 16, 16, 8, "bank"},
            {"price_alarm", 5, 0, 5, 11, 8, 11, 6, "alarm"}
    };
    public static final Map<String, RegistryObject<Block>> DECO_BLOCKS = new LinkedHashMap<>();
    public static final RegistryObject<Block> TICKER = BLOCKS.register("ticker_wall",
            () -> new rebirth.trade.block.ScreenBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.5f).sound(SoundType.GLASS).lightLevel(s -> 10).noOcclusion()));
    public static final RegistryObject<Item> TICKER_ITEM = ITEMS.register("ticker_wall", () -> new BlockItem(TICKER.get(), new Item.Properties()));

    static {
        for (Object[] d : DECO) {
            String id = (String) d[0];
            double[] b = new double[6];
            for (int i = 0; i < 6; i++) b[i] = ((Number) d[1 + i]).doubleValue();
            int light = (Integer) d[7];
            String action = (String) d[8];
            RegistryObject<Block> blk = BLOCKS.register(id, () -> new rebirth.trade.block.DecoBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.5f)
                    .sound(SoundType.METAL).noOcclusion().lightLevel(s -> light), b[0], b[1], b[2], b[3], b[4], b[5], action));
            DECO_BLOCKS.put(id, blk);
            ITEMS.register(id, () -> new BlockItem(blk.get(), new Item.Properties()));
        }
    }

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
                out.accept(SCREEN_ITEM.get());
                out.accept(TICKER_ITEM.get());
                for (RegistryObject<Block> d : DECO_BLOCKS.values()) out.accept(d.get());
                for (RegistryObject<Item> b : BILLETS.values()) out.accept(b.get());
            })
            .build());

    public RebirthTrade() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        BLOCKS.register(bus);
        BES.register(bus);
        TABS.register(bus);
        bus.addListener(this::setup);
        MinecraftForge.EVENT_BUS.register(TradeServer.class);
    }

    private void setup(FMLCommonSetupEvent e) {
        e.enqueueWork(TNet::register);
    }
}
