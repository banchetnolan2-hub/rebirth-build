package rebirth.plus;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import rebirth.plus.item.PhoneItem;
import rebirth.plus.net.Net;

@Mod(RebirthPlus.MODID)
public class RebirthPlus {
    public static final String MODID = "rebirthplus";

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MODID);
    public static final DeferredRegister<net.minecraft.world.entity.EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final DeferredRegister<net.minecraft.world.level.block.Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
    public static final DeferredRegister<net.minecraft.world.level.block.entity.BlockEntityType<?>> BES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MODID);
    public static final DeferredRegister<net.minecraft.world.item.CreativeModeTab> TABS = DeferredRegister.create(net.minecraft.core.registries.Registries.CREATIVE_MODE_TAB, MODID);
    public static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();

    public static final RegistryObject<Item> PHONE = ITEMS.register("phone", () -> new PhoneItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> PHONE_5G = ITEMS.register("phone_5g", () -> new PhoneItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC), true));
    public static final RegistryObject<Item> ADMIN_PHONE = ITEMS.register("admin_phone", () -> new rebirth.plus.item.AdminPhoneItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> PAINTING = ITEMS.register("photo_painting", () -> new rebirth.plus.item.PaintingItem(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<net.minecraft.world.entity.EntityType<rebirth.plus.entity.PhotoPainting>> PAINTING_ENTITY = ENTITIES.register("photo_painting",
            () -> net.minecraft.world.entity.EntityType.Builder.<rebirth.plus.entity.PhotoPainting>of(rebirth.plus.entity.PhotoPainting::new, net.minecraft.world.entity.MobCategory.MISC)
                    .sized(0.5f, 0.5f).clientTrackingRange(10).updateInterval(Integer.MAX_VALUE).build("photo_painting"));
    // ---------------- v3 : exploration et nature
    public static final java.util.List<RegistryObject<Item>> WILD = new java.util.ArrayList<>();

    private static RegistryObject<Item> wild(String id, java.util.function.Supplier<Item> s) {
        RegistryObject<Item> r = ITEMS.register(id, s);
        WILD.add(r);
        return r;
    }

    private static Item.Properties one() { return new Item.Properties().stacksTo(1); }

    public static final RegistryObject<Item> BINOCULARS = wild("binoculars", () -> new rebirth.plus.wild.WildItems.Binoculars(one()));
    public static final RegistryObject<Item> HOME_COMPASS = wild("home_compass", () -> new rebirth.plus.wild.WildItems.HomeCompass(one()));
    public static final RegistryObject<Item> BETTER_MAP = wild("better_map", () -> new rebirth.plus.wild.WildItems.Info(one(), "Dans ton inventaire : radar des balises plus puissant"));
    public static final RegistryObject<Item> NOTEBOOK = wild("naturalist_notebook", () -> new rebirth.plus.wild.WildItems.Notebook(one()));
    public static final RegistryObject<Item> BAIT = wild("bait", () -> new rebirth.plus.wild.WildItems.Info(new Item.Properties(), "Dans ton inventaire : utilisé quand ça mord"));
    public static final RegistryObject<Item> GOLDEN_BAIT = wild("golden_bait", () -> new rebirth.plus.wild.WildItems.Info(new Item.Properties().rarity(Rarity.UNCOMMON), "Les poissons rares adorent ça"));
    public static final RegistryObject<Item> IRON_ROD = wild("iron_rod", () -> new rebirth.plus.wild.WildItems.Rod(new Item.Properties().durability(256), "Mini-jeu plus facile, poissons plus rares"));
    // v9 : equipement des arbres Explo / Nature
    public static final RegistryObject<Item> GRAPPLE = wild("grapple", () -> new rebirth.plus.wild.ExploGear.Grapple(one().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> SPEED_BOOTS = wild("speed_boots", () -> new rebirth.plus.wild.ExploGear.SpeedBoots(one().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> STRUCTURE_COMPASS = wild("structure_compass", () -> new rebirth.plus.wild.ExploGear.StructureCompass(one().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> LEGENDARY_ROD = wild("legendary_rod", () -> new rebirth.plus.wild.ExploGear.LegendaryRod(new Item.Properties().durability(2000).rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> CARBON_ROD = wild("carbon_rod", () -> new rebirth.plus.wild.WildItems.Rod(new Item.Properties().durability(640).rarity(Rarity.RARE), "La meilleure canne du serveur"));
    public static final RegistryObject<Item> WHISTLE = wild("whistle", () -> new rebirth.plus.wild.WildItems.Whistle(one()));
    public static final RegistryObject<Item> TREASURE_MAP = wild("treasure_map", () -> new rebirth.plus.wild.TreasureMap(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> WATERING_CAN = wild("watering_can", () -> new rebirth.plus.wild.WildItems.Info(one(), "Clic droit sur la terre : arrose 3x3 (récoltes de meilleure qualité)"));
    public static final RegistryObject<Item> FERTILIZER = wild("fertilizer", () -> new rebirth.plus.wild.WildItems.Info(new Item.Properties(), "Clic droit sur une culture : elle pousse et donnera une récolte ★"));
    public static final RegistryObject<Item> BRUSH = wild("pet_brush", () -> new rebirth.plus.wild.WildItems.Info(one(), "Clic droit sur ton animal : +bonheur (1 fois par jour)"));
    public static final java.util.List<RegistryObject<Item>> OUTFITS = new java.util.ArrayList<>();
    static {
        Object[][] sets = {{rebirth.plus.wear.Outfits.CASUAL, "casual", 0x3A6EA5}, {rebirth.plus.wear.Outfits.CHIC, "chic", 0x2B2B33}, {rebirth.plus.wear.Outfits.SPORT, "sport", 0xD94A4A}};
        String[][] parts = {{"veste", "CHESTPLATE"}, {"pantalon", "LEGGINGS"}, {"chaussures", "BOOTS"}};
        for (Object[] set : sets) for (String[] pt : parts) {
            rebirth.plus.wear.Outfits.Mat m = (rebirth.plus.wear.Outfits.Mat) set[0]; int c = (Integer) set[2];
            net.minecraft.world.item.ArmorItem.Type ty = net.minecraft.world.item.ArmorItem.Type.valueOf(pt[1]);
            OUTFITS.add(wild("tenue_" + set[1] + "_" + pt[0], () -> new rebirth.plus.wear.Outfits.Piece(m, ty, c)));
        }
    }
    public static final RegistryObject<Item> TREAT = wild("pet_treat", () -> new rebirth.plus.wild.WildItems.Info(new Item.Properties(), "Une friandise : gros bonus de bonheur"));
    public static final RegistryObject<Item> COLLAR = wild("collar", () -> new rebirth.plus.wild.WildItems.Collar(one()));
    public static final java.util.Map<String, RegistryObject<Item>> FISH = new java.util.LinkedHashMap<>();

    static {
        for (Wild.Fish f : Wild.FISH.values()) {
            int food = 2 + f.rarity();
            FISH.put(f.id(), wild("fish_" + f.id(), () -> new rebirth.plus.wild.WildItems.FishItem(new Item.Properties()
                    .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(food).saturationMod(0.3f + 0.1f * f.rarity()).build())
                    .rarity(f.rarity() >= 4 ? Rarity.EPIC : f.rarity() >= 3 ? Rarity.RARE : f.rarity() >= 2 ? Rarity.UNCOMMON : Rarity.COMMON), f)));
        }
    }

    private static net.minecraft.world.level.block.state.BlockBehaviour.Properties wood() {
        return net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().strength(1.5f).sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion();
    }

    private static RegistryObject<net.minecraft.world.level.block.Block> block(String id, java.util.function.Supplier<net.minecraft.world.level.block.Block> s) {
        RegistryObject<net.minecraft.world.level.block.Block> b = BLOCKS.register(id, s);
        wild(id, () -> new net.minecraft.world.item.BlockItem(b.get(), new Item.Properties()));
        return b;
    }

    private static net.minecraft.world.phys.shapes.VoxelShape box(double x1, double y1, double z1, double x2, double y2, double z2) {
        return net.minecraft.world.level.block.Block.box(x1, y1, z1, x2, y2, z2);
    }

    public static final RegistryObject<net.minecraft.world.level.block.Block> PLANTER = block("planter", () -> new rebirth.plus.wild.WildBlocks.Deco(wood(), box(1, 0, 4, 15, 8, 12)));
    public static final RegistryObject<net.minecraft.world.level.block.Block> BIRDHOUSE = block("birdhouse", () -> new rebirth.plus.wild.WildBlocks.Deco(wood(), box(4, 0, 4, 12, 14, 12)));
    public static final RegistryObject<net.minecraft.world.level.block.Block> FEEDER = block("feeder", () -> new rebirth.plus.wild.WildBlocks.Deco(wood(), box(3, 0, 3, 13, 12, 13)));
    public static final RegistryObject<net.minecraft.world.level.block.Block> DOGHOUSE = block("doghouse", () -> new rebirth.plus.wild.WildBlocks.Deco(wood(), box(0, 0, 0, 16, 16, 16)));
    public static final RegistryObject<net.minecraft.world.level.block.Block> PET_BASKET = block("pet_basket", () -> new rebirth.plus.wild.WildBlocks.Deco(wood().sound(net.minecraft.world.level.block.SoundType.WOOL), box(1, 0, 1, 15, 5, 15)));
    public static final RegistryObject<net.minecraft.world.level.block.Block> ADVENTURE_LANTERN = block("adventure_lantern", () -> new net.minecraft.world.level.block.LanternBlock(
            net.minecraft.world.level.block.state.BlockBehaviour.Properties.copy(net.minecraft.world.level.block.Blocks.LANTERN).lightLevel(s -> 15)));
    public static final RegistryObject<net.minecraft.world.level.block.Block> AQUARIUM = block("aquarium", () -> new rebirth.plus.wild.WildBlocks.Aquarium(
            net.minecraft.world.level.block.state.BlockBehaviour.Properties.copy(net.minecraft.world.level.block.Blocks.GLASS).strength(1f).lightLevel(s -> 6)));
    public static final RegistryObject<net.minecraft.world.level.block.Block> FISH_BASKET = block("fish_basket", () -> new rebirth.plus.wild.WildBlocks.Basket(wood()));

    public static final RegistryObject<net.minecraft.world.level.block.entity.BlockEntityType<rebirth.plus.wild.WildBlocks.AquariumBE>> AQUARIUM_BE = BES.register("aquarium",
            () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(rebirth.plus.wild.WildBlocks.AquariumBE::new, AQUARIUM.get()).build(null));
    public static final RegistryObject<net.minecraft.world.level.block.entity.BlockEntityType<rebirth.plus.wild.WildBlocks.BasketBE>> BASKET_BE = BES.register("fish_basket",
            () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(rebirth.plus.wild.WildBlocks.BasketBE::new, FISH_BASKET.get()).build(null));

    // ---------------- v4 : 20 plantes rares (herbier)
    public static final java.util.Map<String, RegistryObject<net.minecraft.world.level.block.Block>> RARE_PLANTS = new java.util.LinkedHashMap<>();
    static {
        rare("edelweiss", false);
        rare("lotus_bleu", false);
        rare("fleur_de_lune", true);
        rare("orchidee_sauvage", false);
        rare("fleur_de_cactus", false);
        rare("lys_des_neiges", false);
        rare("bruyere", false);
        rare("coquelicot_dore", false);
        rare("champignon_lumineux", true);
        rare("fougere_argent", false);
        rare("rose_des_sables", false);
        rare("lavande", false);
        rare("tulipe_noire", false);
        rare("clochette_bleue", false);
        rare("chardon_marin", false);
        rare("pivoine_sauvage", false);
        rare("glycine", false);
        rare("feu_des_marais", true);
        rare("etoile_des_cimes", true);
        rare("fleur_de_cendre", true);
    }

    // v9 : herbes rares (plantes posables) + chaudron d'herboriste + tisane
    public static final java.util.Map<String, RegistryObject<net.minecraft.world.level.block.Block>> HERB_BLOCKS = new java.util.LinkedHashMap<>();
    static {
        for (String id : new String[]{"sauge_desert", "menthe_glaces", "mousse_grottes", "lys_lune", "fleur_cimes", "racine_braise"}) {
            RegistryObject<net.minecraft.world.level.block.Block> b = BLOCKS.register("herb_" + id, () -> new rebirth.plus.wild.WildBlocks.RarePlant(
                    net.minecraft.world.level.block.state.BlockBehaviour.Properties.copy(net.minecraft.world.level.block.Blocks.POPPY)));
            wild("herb_" + id, () -> new net.minecraft.world.item.BlockItem(b.get(), new Item.Properties().rarity(Rarity.UNCOMMON)));
            HERB_BLOCKS.put(id, b);
        }
    }
    public static final RegistryObject<net.minecraft.world.level.block.Block> HERBALIST_CAULDRON = block("herbalist_cauldron", () -> new rebirth.plus.wild.Tisanes.Cauldron(
            net.minecraft.world.level.block.state.BlockBehaviour.Properties.copy(net.minecraft.world.level.block.Blocks.CAULDRON).noOcclusion()));
    public static final RegistryObject<Item> TISANE = wild("tisane", () -> new rebirth.plus.wild.Tisanes.TisaneItem(new Item.Properties().stacksTo(16)));

    private static void rare(String id, boolean glow) {
        RegistryObject<net.minecraft.world.level.block.Block> b = BLOCKS.register("rare_" + id, () -> new rebirth.plus.wild.WildBlocks.RarePlant(
                net.minecraft.world.level.block.state.BlockBehaviour.Properties.copy(net.minecraft.world.level.block.Blocks.POPPY).lightLevel(s -> glow ? 10 : 0)));
        wild("rare_" + id, () -> new net.minecraft.world.item.BlockItem(b.get(), new Item.Properties().rarity(Rarity.UNCOMMON)));
        RARE_PLANTS.put(id, b);
    }

    // ---------------- v4 : enceinte
    public static final RegistryObject<net.minecraft.world.level.block.Block> SPEAKER = BLOCKS.register("speaker", () -> new rebirth.plus.music.Speaker.SpeakerBlock(
            net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().strength(1.5f).sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().lightLevel(s -> 4)));
    public static final RegistryObject<Item> SPEAKER_ITEM = wild("speaker", () -> new net.minecraft.world.item.BlockItem(SPEAKER.get(), new Item.Properties()));
    public static final RegistryObject<net.minecraft.world.level.block.entity.BlockEntityType<rebirth.plus.music.Speaker.SpeakerBE>> SPEAKER_BE = BES.register("speaker",
            () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(rebirth.plus.music.Speaker.SpeakerBE::new, SPEAKER.get()).build(null));

    // ---------------- v4.1 : trepied photo
    public static final RegistryObject<net.minecraft.world.level.block.Block> TRIPOD = BLOCKS.register("phone_tripod", () -> new rebirth.plus.photo.Tripod.TripodBlock(
            net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().strength(0.8f).sound(net.minecraft.world.level.block.SoundType.METAL).noOcclusion()));
    public static final RegistryObject<Item> TRIPOD_ITEM = wild("phone_tripod", () -> new net.minecraft.world.item.BlockItem(TRIPOD.get(), new Item.Properties()));
    public static final RegistryObject<net.minecraft.world.level.block.entity.BlockEntityType<rebirth.plus.photo.Tripod.TripodBE>> TRIPOD_BE = BES.register("phone_tripod",
            () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(rebirth.plus.photo.Tripod.TripodBE::new, TRIPOD.get()).build(null));

    // ---------------- v5 : sonnette + interphone
    public static final RegistryObject<net.minecraft.world.level.block.Block> DOORBELL = BLOCKS.register("doorbell", () -> new rebirth.plus.photo.Doorbell.BellBlock(
            net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().strength(0.8f).sound(net.minecraft.world.level.block.SoundType.METAL).noOcclusion().noCollission().lightLevel(s -> 3)));
    public static final RegistryObject<Item> DOORBELL_ITEM = wild("doorbell", () -> new net.minecraft.world.item.BlockItem(DOORBELL.get(), new Item.Properties()));
    public static final RegistryObject<net.minecraft.world.level.block.entity.BlockEntityType<rebirth.plus.photo.Doorbell.BellBE>> DOORBELL_BE = BES.register("doorbell",
            () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(rebirth.plus.photo.Doorbell.BellBE::new, DOORBELL.get()).build(null));

    // ---------------- v6 : ecran geant d'event
    public static final RegistryObject<net.minecraft.world.level.block.Block> EVENT_SCREEN = BLOCKS.register("event_screen", () -> new rebirth.plus.evscreen.EventScreen.ScreenBlock(
            net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().strength(2f).sound(net.minecraft.world.level.block.SoundType.METAL).noOcclusion().lightLevel(s -> 8)));
    public static final RegistryObject<Item> EVENT_SCREEN_ITEM = ITEMS.register("event_screen", () -> new net.minecraft.world.item.BlockItem(EVENT_SCREEN.get(), new Item.Properties().rarity(Rarity.EPIC)));
    public static final RegistryObject<net.minecraft.world.level.block.entity.BlockEntityType<rebirth.plus.evscreen.EventScreen.ScreenBE>> EVENT_SCREEN_BE = BES.register("event_screen",
            () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(rebirth.plus.evscreen.EventScreen.ScreenBE::new, EVENT_SCREEN.get()).build(null));

    // ---------------- v4 : reseau
    public static final RegistryObject<net.minecraft.world.level.block.Block> ANTENNA = BLOCKS.register("antenna", () -> new rebirth.plus.netblocks.NetBlocks.Antenna(
            net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().strength(-1f, 3600000f).sound(net.minecraft.world.level.block.SoundType.METAL).noOcclusion().lightLevel(s -> 7)));
    public static final RegistryObject<Item> ANTENNA_ITEM = ITEMS.register("antenna", () -> new rebirth.plus.netblocks.NetBlocks.AntennaItem(ANTENNA.get(), new Item.Properties().rarity(Rarity.EPIC)));
    public static final RegistryObject<net.minecraft.world.level.block.Block> WIFI_REPEATER = BLOCKS.register("wifi_repeater", () -> new rebirth.plus.netblocks.NetBlocks.Repeater(
            net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().strength(1.5f).sound(net.minecraft.world.level.block.SoundType.METAL).noOcclusion().lightLevel(s -> 5)));
    public static final RegistryObject<Item> WIFI_REPEATER_ITEM = ITEMS.register("wifi_repeater", () -> new net.minecraft.world.item.BlockItem(WIFI_REPEATER.get(), new Item.Properties()));
    public static final RegistryObject<net.minecraft.world.level.block.entity.BlockEntityType<rebirth.plus.netblocks.NetBlocks.AntennaBE>> ANTENNA_BE = BES.register("antenna",
            () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(rebirth.plus.netblocks.NetBlocks.AntennaBE::new, ANTENNA.get()).build(null));

    public static final RegistryObject<net.minecraft.world.item.CreativeModeTab> TAB = TABS.register("main", () -> net.minecraft.world.item.CreativeModeTab.builder()
            .title(net.minecraft.network.chat.Component.literal("REBIRTH+"))
            .icon(() -> new net.minecraft.world.item.ItemStack(PHONE.get()))
            .displayItems((params, out) -> {
                out.accept(PHONE.get());
                out.accept(PHONE_5G.get());
                out.accept(EVENT_SCREEN_ITEM.get());
                out.accept(PAINTING.get());
                for (RegistryObject<Item> r : WILD) out.accept(r.get());
            }).build());

    public static final RegistryObject<SoundEvent> RADIO = SOUNDS.register("radio", () -> SoundEvent.createVariableRangeEvent(rl("radio")));

    public static ResourceLocation rl(String path) { return new ResourceLocation(MODID, path); }

    public RebirthPlus() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        SOUNDS.register(bus);
        ENTITIES.register(bus);
        BLOCKS.register(bus);
        BES.register(bus);
        TABS.register(bus);
        bus.addListener(this::setup);
        bus.addListener(this::tabs);
    }

    private void setup(FMLCommonSetupEvent e) { e.enqueueWork(Net::register); }

    private void tabs(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(PHONE);
    }
}
