package rebirth.tech;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.GlassBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import rebirth.tech.be.CableBE;
import rebirth.tech.be.ExtractorBE;
import rebirth.tech.be.MachineBE;
import rebirth.tech.block.*;
import rebirth.tech.item.*;
import rebirth.tech.item.TabletItem;
import rebirth.tech.menu.MachineMenu;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

public final class Reg {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, RebirthTech.MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, RebirthTech.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, RebirthTech.MODID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, RebirthTech.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, RebirthTech.MODID);

    public static final Map<MachineType, RegistryObject<Block>> MACHINES = new EnumMap<>(MachineType.class);
    public static final Map<MachineType, RegistryObject<BlockEntityType<MachineBE>>> MACHINE_BE = new EnumMap<>(MachineType.class);
    /** tous les objets dans l'ordre de l'onglet creatif */
    public static final Map<String, RegistryObject<? extends Item>> ALL = new LinkedHashMap<>();

    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f, 8f).sound(SoundType.METAL).requiresCorrectToolForDrops();
    }

    // ------------------------------------------------------------------ blocs simples
    public static final RegistryObject<Block> CABLE = block("cable", () -> new CableBlock(1000));
    public static final RegistryObject<Block> REINFORCED_CABLE = block("reinforced_cable", () -> new CableBlock(16000));
    public static final RegistryObject<Block> SUPER_CABLE = block("superconductor_cable", () -> new CableBlock(1_000_000));
    public static final RegistryObject<Block> CABLE_CONNECTOR = block("cable_connector", rebirth.tech.block.ConnectorBlock::new);
    public static final RegistryObject<Block> BATTERY_CASING = block("battery_casing", () -> new Block(metal()));
    public static final RegistryObject<Block> ITEM_PIPE = block("item_pipe", () -> new PipeBlock(false));
    public static final RegistryObject<Block> EXTRACTOR = block("extractor", () -> new PipeBlock(true));
    public static final RegistryObject<Block> CONVEYOR = block("conveyor", ConveyorBlock::new);
    public static final RegistryObject<Block> MACHINE_FRAME = block("machine_frame", () -> new Block(metal().noOcclusion()));
    public static final RegistryObject<Block> ASSEMBLER_CASING = block("assembler_casing", () -> new Block(metal()));
    public static final RegistryObject<Block> FUSION_CASING = block("fusion_casing", () -> new Block(metal().strength(6f, 20f)));
    public static final RegistryObject<Block> FUSION_GLASS = block("fusion_glass", () -> new GlassBlock(metal().strength(3f, 20f).sound(SoundType.GLASS).noOcclusion()
            .isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false).isRedstoneConductor((s, l, p) -> false)));
    public static final RegistryObject<Block> FUSION_CORE = block("fusion_core", () -> new Block(metal().strength(8f, 30f).lightLevel(s -> 15)));
    public static final RegistryObject<Block> ANTIMATTER_CASING = block("antimatter_casing", () -> new Block(metal().strength(10f, 60f).lightLevel(s -> 4)));
    public static final RegistryObject<Block> ANTIMATTER_GLASS = block("antimatter_glass", () -> new GlassBlock(metal().strength(5f, 60f).sound(SoundType.GLASS).noOcclusion().lightLevel(s -> 6)
            .isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false).isRedstoneConductor((s, l, p) -> false)));
    public static final RegistryObject<Block> ANTIMATTER_CORE = block("antimatter_core", () -> new Block(metal().strength(12f, 100f).lightLevel(s -> 15)));

    // ---------------- v2.1 : PC et neons decoratifs
    public static final RegistryObject<Block> COMPUTER = block("computer", () -> new ComputerBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
            .strength(2f, 6f).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 7)));
    public static final Map<String, RegistryObject<Block>> NEON = new LinkedHashMap<>();
    // ---------------- v3 : console de jeux + TV
    public static final RegistryObject<Block> CONSOLE = block("game_console", () -> new ConsoleBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
            .strength(1.5f, 6f).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 5)));
    public static final RegistryObject<Block> TV = block("tv", () -> new TvBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
            .strength(1.5f, 6f).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 6)));

    static {
        for (String c : new String[]{"cyan", "pink", "lime", "amber"})
            NEON.put(c, block("neon_" + c, () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(0.8f).sound(SoundType.GLASS).lightLevel(s -> 15))));
    }

    // ---------------- v9 : deco de la grande toile
    /** les 16 couleurs de neon (les 4 premieres existaient deja) */
    public static final String[] NEON_COLORS = {"cyan", "pink", "lime", "amber", "white", "red", "orange", "yellow", "green", "blue", "sky", "teal", "purple", "magenta", "rose", "violet"};
    public static final Map<String, RegistryObject<Block>> NEON_TUBE = new LinkedHashMap<>();
    public static final Map<String, RegistryObject<Block>> DECO = new LinkedHashMap<>();

    private static BlockBehaviour.Properties neonProps() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(0.8f).sound(SoundType.GLASS).lightLevel(s -> 15);
    }

    private static void deco(String id, Supplier<Block> s) { DECO.put(id, block(id, s)); }

    static {
        for (int i = 4; i < NEON_COLORS.length; i++) {
            String c = NEON_COLORS[i];
            NEON.put(c, block("neon_" + c, () -> new Block(neonProps())));
        }
        for (String c : NEON_COLORS) NEON_TUBE.put(c, block("neon_tube_" + c, () -> new DecoBlocks.Rod(neonProps().noOcclusion(), 2)));
        deco("metal_grate", () -> new DecoBlocks.SeeThrough(DecoBlocks.seeThrough(metal())));
        deco("catwalk", () -> new net.minecraft.world.level.block.SlabBlock(DecoBlocks.seeThrough(metal())));
        deco("steel_sheet", () -> new Block(metal()));
        deco("rusty_sheet", () -> new Block(metal()));
        deco("riveted_plate", () -> new Block(metal()));
        deco("hazard_block", () -> new Block(metal()));
        deco("vent_block", () -> new Block(metal()));
        deco("industrial_beam", () -> new net.minecraft.world.level.block.RotatedPillarBlock(metal()));
        deco("deco_pipe", () -> new DecoBlocks.Rod(metal().noOcclusion(), 4));
        deco("cage_lamp", () -> new DecoBlocks.CageLamp(metal().noOcclusion().lightLevel(s -> 15)));
        deco("led_panel", () -> new Block(metal().lightLevel(s -> 15)));
        deco("reinforced_glass", () -> new GlassBlock(DecoBlocks.seeThrough(metal().strength(4f, 30f).sound(SoundType.GLASS))));
        deco("steel_block", () -> new Block(metal()));
        deco("steel_stairs", () -> new net.minecraft.world.level.block.StairBlock(() -> DECO.get("steel_block").get().defaultBlockState(), metal()));
        deco("steel_slab", () -> new net.minecraft.world.level.block.SlabBlock(metal()));
        deco("metal_fence", () -> new net.minecraft.world.level.block.FenceBlock(metal().noOcclusion()));
        deco("scaffold_frame", () -> new DecoBlocks.SeeThrough(DecoBlocks.seeThrough(metal())));
        deco("asphalt", () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.5f, 6f).sound(SoundType.STONE)));
        deco("asphalt_line", () -> new DecoBlocks.Facing(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.5f, 6f).sound(SoundType.STONE)));
        deco("asphalt_line_yellow", () -> new DecoBlocks.Facing(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.5f, 6f).sound(SoundType.STONE)));
        for (String c : new String[]{"white", "black", "red", "blue"})
            deco("plastic_" + c, () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(1f, 3f).sound(SoundType.BAMBOO_WOOD)));
    }

    public static final RegistryObject<Block> ARCADE = block("arcade_cabinet", () -> new ArcadeBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
            .strength(2f, 6f).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 8)));

    static {
        for (MachineType t : MachineType.values()) {
            RegistryObject<Block> b = block(t.id, () -> new MachineBlock(t));
            MACHINES.put(t, b);
            MACHINE_BE.put(t, BES.register(t.id, () -> BlockEntityType.Builder.of((p, s) -> new MachineBE(t, p, s), b.get()).build(null)));
        }
    }

    public static final RegistryObject<BlockEntityType<rebirth.tech.be.ConsoleBE>> CONSOLE_BE = BES.register("game_console",
            () -> BlockEntityType.Builder.of(rebirth.tech.be.ConsoleBE::new, CONSOLE.get()).build(null));
    public static final RegistryObject<BlockEntityType<rebirth.tech.be.ComputerBE>> COMPUTER_BE = BES.register("computer",
            () -> BlockEntityType.Builder.of(rebirth.tech.be.ComputerBE::new, COMPUTER.get()).build(null));
    public static final RegistryObject<BlockEntityType<rebirth.tech.be.TvBE>> TV_BE = BES.register("tv",
            () -> BlockEntityType.Builder.of(rebirth.tech.be.TvBE::new, TV.get()).build(null));
    public static final RegistryObject<BlockEntityType<CableBE>> CABLE_BE = BES.register("cable",
            () -> BlockEntityType.Builder.of(CableBE::new, CABLE.get(), REINFORCED_CABLE.get(), SUPER_CABLE.get()).build(null));
    public static final RegistryObject<BlockEntityType<rebirth.tech.be.ConnectorBE>> CONNECTOR_BE = BES.register("cable_connector",
            () -> BlockEntityType.Builder.of(rebirth.tech.be.ConnectorBE::new, CABLE_CONNECTOR.get()).build(null));
    public static final RegistryObject<BlockEntityType<ExtractorBE>> EXTRACTOR_BE = BES.register("extractor",
            () -> BlockEntityType.Builder.of(ExtractorBE::new, EXTRACTOR.get()).build(null));

    // ------------------------------------------------------------------ objets
    public static final RegistryObject<Item> GAMEPAD = item("gamepad", () -> new Item(new Item.Properties().stacksTo(4)));
    public static final RegistryObject<Item> CIRCUIT = item("circuit", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ADVANCED_CIRCUIT = item("advanced_circuit", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> ELITE_CIRCUIT = item("elite_circuit", () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> COPPER_COIL = item("copper_coil", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> MOTOR = item("motor", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> FUSION_CELL = item("fusion_cell", () -> new Item(new Item.Properties().rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> CONCENTRATE = item("concentrate", () -> new ConcentrateItem(new Item.Properties()));
    public static final RegistryObject<Item> TABLET = item("tablet", () -> new TabletItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    // ---------------- v2
    public static final RegistryObject<Item> SPEED_MODULE = item("speed_module", () -> new SimpleItems.Module(SimpleItems.ModuleKind.SPEED, new Item.Properties().stacksTo(8).rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> EFFICIENCY_MODULE = item("efficiency_module", () -> new SimpleItems.Module(SimpleItems.ModuleKind.EFFICIENCY, new Item.Properties().stacksTo(8).rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> YIELD_MODULE = item("yield_module", () -> new SimpleItems.Module(SimpleItems.ModuleKind.YIELD, new Item.Properties().stacksTo(8).rarity(Rarity.RARE)));
    public static final RegistryObject<Item> ANTIMATTER_CELL = item("antimatter_cell", () -> new Item(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> LINK_CARD = item("link_card", () -> new SimpleItems.LinkCard(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> SOUL_TRAP = item("soul_trap", () -> new SimpleItems.SoulTrap(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> SOUL_CRYSTAL = item("soul_crystal", () -> new SimpleItems.Soul(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final RegistryObject<Item> ELECTRIC_DRILL = item("electric_drill", () -> new ElectricTools.Drill(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final RegistryObject<Item> CHAINSAW = item("chainsaw", () -> new ElectricTools.Chainsaw(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    public static final RegistryObject<Item> IRON_PLATE = item("iron_plate", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> COPPER_PLATE = item("copper_plate", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> GOLD_PLATE = item("gold_plate", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> CABLE_COIL = item("cable_coil", () -> new rebirth.tech.item.CoilItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> CARTRIDGE = item("cartridge", () -> new CartridgeItem(new Item.Properties().stacksTo(1)));
    // ---------------- v9 : composants de la grande toile
    public static final RegistryObject<Item> IRON_ROD = item("iron_rod", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> COPPER_ROD = item("copper_rod", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> GOLD_ROD = item("gold_rod", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> COPPER_WIRE = item("copper_wire", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> GOLD_WIRE = item("gold_wire", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> CIRCUIT_BOARD = item("circuit_board", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> PROCESSOR = item("processor", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> CHIP = item("chip", () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> TAR = item("tar", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> PLASTIC = item("plastic", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> RUBBER = item("rubber", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ROBOT_ARM = item("robot_arm", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final Map<String, RegistryObject<Item>> SKIN_KITS = new LinkedHashMap<>();

    static {
        for (String s : SkinKit.SKINS.keySet()) SKIN_KITS.put(s, item("skin_kit_" + s, () -> new SkinKit(s, new Item.Properties().stacksTo(16))));
        SKIN_KITS.put("", item("skin_kit_reset", () -> new SkinKit("", new Item.Properties().stacksTo(16))));
    }

    public static final DeferredRegister<net.minecraft.sounds.SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, RebirthTech.MODID);
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_HUM = sound("hum");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_GRIND = sound("grind");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_ZAP = sound("zap");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_TELEPORT = sound("teleport");

    /** sons retro des mini-jeux */
    public static final Map<String, RegistryObject<net.minecraft.sounds.SoundEvent>> GAME_SOUNDS = new LinkedHashMap<>();

    static {
        for (String n : new String[]{"blip", "point", "over", "win", "jump", "shoot", "boom", "line"}) GAME_SOUNDS.put(n, sound("game_" + n));
    }

    private static RegistryObject<net.minecraft.sounds.SoundEvent> sound(String id) {
        return SOUNDS.register(id, () -> net.minecraft.sounds.SoundEvent.createVariableRangeEvent(RebirthTech.rl(id)));
    }

    public static final RegistryObject<MenuType<MachineMenu>> MENU = MENUS.register("machine", () -> IForgeMenuType.create(MachineMenu::client));
    public static final RegistryObject<MenuType<rebirth.tech.menu.TerminalMenu>> TERMINAL_MENU = MENUS.register("terminal", () -> IForgeMenuType.create(rebirth.tech.menu.TerminalMenu::client));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.literal("REBIRTH TECH"))
            .icon(() -> new ItemStack(MACHINES.get(MachineType.FUSION).get()))
            .displayItems((params, out) -> ALL.values().forEach(r -> {
                if (r == CARTRIDGE) { for (var g : rebirth.tech.games.GameInfo.ALL.values()) if (g.multi()) out.accept(CartridgeItem.of(g.id())); }
                else out.accept(r.get());
            }))
            .build());

    private Reg() {}

    private static RegistryObject<Block> block(String id, Supplier<Block> sup) {
        RegistryObject<Block> b = BLOCKS.register(id, sup);
        ALL.put(id, ITEMS.register(id, () -> new BlockItem(b.get(), new Item.Properties())));
        return b;
    }

    private static RegistryObject<Item> item(String id, Supplier<Item> sup) {
        RegistryObject<Item> r = ITEMS.register(id, sup);
        ALL.put(id, r);
        return r;
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus); ITEMS.register(bus); SOUNDS.register(bus); BES.register(bus); MENUS.register(bus); TABS.register(bus);
    }
}
