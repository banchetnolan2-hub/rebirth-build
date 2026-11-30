package rebirth.tech.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.items.IItemHandler;
import rebirth.tech.MachineType;
import rebirth.tech.Reg;

import java.util.*;

/** v9 : recettes des machines de la grande toile. node = recherche du proprietaire qui debloque la recette (null = toujours). */
public final class Recipes9 {
    private Recipes9() {}

    public record Single(Item in, int need, List<ItemStack> out, String node) {}
    public record Combo(MachineType machine, List<Recipes.Req> in, ItemStack out, int ticks, int rf, String node, int water) {}

    private static final Map<MachineType, List<Single>> SINGLE = new EnumMap<>(MachineType.class);
    public static final List<Combo> COMBOS = new ArrayList<>();

    private static Item it(String id) { return BuiltInRegistries.ITEM.getOptional(new ResourceLocation(id)).orElse(Items.AIR); }

    private static void s(MachineType m, Item in, int need, String node, ItemStack... out) {
        if (in == Items.AIR) return;
        SINGLE.computeIfAbsent(m, k -> new ArrayList<>()).add(new Single(in, need, List.of(out), node));
    }

    private static Recipes.Req q(Item i, int n) { return new Recipes.Req(Ingredient.of(i), n); }

    private static void c(MachineType m, ItemStack out, int ticks, int rf, String node, int water, Recipes.Req... in) {
        COMBOS.add(new Combo(m, List.of(in), out, ticks, rf, node, water));
    }

    private static ItemStack st(Item i, int n) { return new ItemStack(i, n); }

    public static void init() {
        if (!COMBOS.isEmpty()) return;
        // ---------------- laminoir : lingots -> tiges
        s(MachineType.ROLLING_MILL, Items.IRON_INGOT, 1, null, st(Reg.IRON_ROD.get(), 2));
        s(MachineType.ROLLING_MILL, Items.COPPER_INGOT, 1, "copper_rods", st(Reg.COPPER_ROD.get(), 2));
        s(MachineType.ROLLING_MILL, Items.GOLD_INGOT, 1, "gold_rods", st(Reg.GOLD_ROD.get(), 2));
        s(MachineType.ROLLING_MILL, Items.IRON_BLOCK, 1, "steel_shaping", st(Reg.DECO.get("steel_block").get().asItem(), 1), st(Reg.IRON_ROD.get(), 2));
        // ---------------- trefilerie : tiges -> fils
        s(MachineType.WIRE_DRAWER, Reg.COPPER_ROD.get(), 1, null, st(Reg.COPPER_WIRE.get(), 3));
        s(MachineType.WIRE_DRAWER, Reg.GOLD_ROD.get(), 1, "gold_wire", st(Reg.GOLD_WIRE.get(), 3));
        s(MachineType.WIRE_DRAWER, Reg.IRON_ROD.get(), 1, "fencing", st(Items.IRON_BARS, 4));
        s(MachineType.WIRE_DRAWER, Items.IRON_NUGGET, 3, "fencing", st(Items.CHAIN, 1));
        s(MachineType.WIRE_DRAWER, Items.WHITE_WOOL, 1, null, st(Items.STRING, 4));
        // ---------------- raffinerie : charbon / petrole / biomasse -> goudron
        s(MachineType.REFINERY, Items.COAL, 1, null, st(Reg.TAR.get(), 2));
        s(MachineType.REFINERY, Items.CHARCOAL, 1, null, st(Reg.TAR.get(), 2));
        s(MachineType.REFINERY, Items.COAL_BLOCK, 1, null, st(Reg.TAR.get(), 18));
        s(MachineType.REFINERY, it("immersivepetroleum:oil_bucket"), 1, "oil", st(Reg.TAR.get(), 8), st(Items.BUCKET, 1));
        s(MachineType.REFINERY, Items.DRIED_KELP_BLOCK, 1, "biomass", st(Reg.TAR.get(), 3));
        s(MachineType.REFINERY, Items.SUGAR_CANE, 4, "biomass", st(Reg.TAR.get(), 1));
        s(MachineType.REFINERY, Items.ROTTEN_FLESH, 4, "biomass", st(Reg.TAR.get(), 1));
        s(MachineType.REFINERY, Items.GRAVEL, 1, "asphalt", st(Reg.DECO.get("asphalt").get().asItem(), 2));
        // ---------------- usine de circuits (2 entrees)
        c(MachineType.CIRCUIT_FACTORY, st(Reg.CIRCUIT_BOARD.get(), 2), 80, 40, null, 0, q(Reg.COPPER_PLATE.get(), 1), q(Reg.COPPER_WIRE.get(), 2));
        c(MachineType.CIRCUIT_FACTORY, st(Reg.CIRCUIT.get(), 3), 80, 40, "cheap_circuits", 0, q(Reg.CIRCUIT_BOARD.get(), 1), q(Items.REDSTONE, 2));
        c(MachineType.CIRCUIT_FACTORY, st(Reg.PROCESSOR.get(), 1), 140, 80, "processors", 0, q(Reg.CIRCUIT_BOARD.get(), 2), q(Reg.GOLD_WIRE.get(), 2));
        c(MachineType.CIRCUIT_FACTORY, st(Reg.ADVANCED_CIRCUIT.get(), 2), 160, 100, "adv_route", 0, q(Reg.PROCESSOR.get(), 1), q(Reg.CIRCUIT.get(), 2));
        c(MachineType.CIRCUIT_FACTORY, st(Reg.CHIP.get(), 1), 200, 140, "chips", 0, q(Reg.PROCESSOR.get(), 1), q(Reg.PLASTIC.get(), 2));
        c(MachineType.CIRCUIT_FACTORY, st(Reg.ELITE_CIRCUIT.get(), 1), 300, 200, "elite_route", 0, q(Reg.CHIP.get(), 2), q(Items.DIAMOND, 1));
        c(MachineType.CIRCUIT_FACTORY, st(Reg.GAMEPAD.get(), 1), 120, 60, "gamepads", 0, q(Reg.PLASTIC.get(), 3), q(Reg.CIRCUIT.get(), 1));
        // ---------------- usine chimique (2 entrees + eau)
        c(MachineType.CHEM_PLANT, st(Reg.PLASTIC.get(), 2), 100, 50, null, 250, q(Reg.TAR.get(), 2), q(Items.SAND, 1));
        c(MachineType.CHEM_PLANT, st(Reg.RUBBER.get(), 2), 100, 50, "rubber", 250, q(Reg.TAR.get(), 1), q(Items.SLIME_BALL, 1));
        c(MachineType.CHEM_PLANT, st(Reg.PLASTIC.get(), 3), 100, 50, "resins", 250, q(Reg.TAR.get(), 2), q(Items.BONE_MEAL, 2));
        c(MachineType.CHEM_PLANT, st(Items.BONE_MEAL, 8), 80, 40, "fertilizer", 250, q(Reg.TAR.get(), 1), q(Items.BONE, 1));
        c(MachineType.CHEM_PLANT, st(Reg.DECO.get("plastic_white").get().asItem(), 4), 80, 40, "plastic_blocks", 250, q(Reg.PLASTIC.get(), 4), q(Items.WHITE_DYE, 1));
        c(MachineType.CHEM_PLANT, st(Reg.DECO.get("plastic_black").get().asItem(), 4), 80, 40, "plastic_blocks", 250, q(Reg.PLASTIC.get(), 4), q(Items.BLACK_DYE, 1));
        c(MachineType.CHEM_PLANT, st(Reg.DECO.get("plastic_red").get().asItem(), 4), 80, 40, "plastic_blocks", 250, q(Reg.PLASTIC.get(), 4), q(Items.RED_DYE, 1));
        c(MachineType.CHEM_PLANT, st(Reg.DECO.get("plastic_blue").get().asItem(), 4), 80, 40, "plastic_blocks", 250, q(Reg.PLASTIC.get(), 4), q(Items.BLUE_DYE, 1));
        c(MachineType.CHEM_PLANT, st(Reg.DECO.get("asphalt_line").get().asItem(), 4), 60, 30, "road_lines", 0, q(Reg.DECO.get("asphalt").get().asItem(), 4), q(Items.WHITE_DYE, 1));
        c(MachineType.CHEM_PLANT, st(Reg.DECO.get("asphalt_line_yellow").get().asItem(), 4), 60, 30, "road_lines", 0, q(Reg.DECO.get("asphalt").get().asItem(), 4), q(Items.YELLOW_DYE, 1));
        // ---------------- chaine de montage (3 entrees)
        c(MachineType.ASSEMBLY_LINE, st(Reg.ROBOT_ARM.get(), 1), 200, 120, null, 0, q(Reg.IRON_PLATE.get(), 2), q(Reg.MOTOR.get(), 1), q(Reg.PROCESSOR.get(), 1));
        c(MachineType.ASSEMBLY_LINE, st(Reg.MACHINE_FRAME.get().asItem(), 4), 160, 80, "frames_line", 0, q(Reg.IRON_ROD.get(), 4), q(Reg.IRON_PLATE.get(), 2), q(Reg.CIRCUIT.get(), 1));
        c(MachineType.ASSEMBLY_LINE, st(Reg.MOTOR.get(), 2), 160, 80, "motors_line", 0, q(Reg.IRON_ROD.get(), 2), q(Reg.COPPER_WIRE.get(), 2), q(Reg.RUBBER.get(), 1));
        c(MachineType.ASSEMBLY_LINE, st(Reg.COPPER_COIL.get(), 2), 120, 60, "coils_line", 0, q(Reg.IRON_ROD.get(), 1), q(Reg.COPPER_WIRE.get(), 4), q(Reg.RUBBER.get(), 1));
        c(MachineType.ASSEMBLY_LINE, st(Reg.SPEED_MODULE.get(), 1), 300, 150, "modules_line", 0, q(Reg.CHIP.get(), 1), q(Items.REDSTONE, 4), q(Items.SUGAR, 8));
        c(MachineType.ASSEMBLY_LINE, st(Reg.EFFICIENCY_MODULE.get(), 1), 300, 150, "modules_line", 0, q(Reg.CHIP.get(), 1), q(Items.LAPIS_LAZULI, 4), q(Items.EMERALD, 1));
        c(MachineType.ASSEMBLY_LINE, st(Reg.FUSION_CELL.get(), 3), 300, 200, "cells_line", 0, q(Reg.CHIP.get(), 1), q(Items.GLOWSTONE_DUST, 4), q(Items.BLAZE_POWDER, 2));
        c(MachineType.ASSEMBLY_LINE, st(Reg.CABLE.get().asItem(), 16), 80, 40, "cables_line", 0, q(Reg.COPPER_WIRE.get(), 4), q(Reg.RUBBER.get(), 1), q(Reg.IRON_ROD.get(), 1));
        c(MachineType.ASSEMBLY_LINE, st(Reg.CONVEYOR.get().asItem(), 8), 80, 40, "belts_line", 0, q(Reg.RUBBER.get(), 2), q(Reg.IRON_ROD.get(), 2), q(Reg.MOTOR.get(), 1));
        c(MachineType.ASSEMBLY_LINE, st(Reg.MACHINES.get(MachineType.SOLAR).get().asItem(), 2), 200, 100, "solar_line", 0, q(Items.GLASS, 3), q(Reg.CIRCUIT.get(), 1), q(Reg.IRON_PLATE.get(), 2));
        c(MachineType.ASSEMBLY_LINE, st(Reg.MACHINES.get(MachineType.BATTERY).get().asItem(), 1), 240, 120, "battery_line", 0, q(Reg.COPPER_COIL.get(), 2), q(Items.REDSTONE_BLOCK, 2), q(Reg.PLASTIC.get(), 4));
        c(MachineType.ASSEMBLY_LINE, st(Reg.MACHINES.get(MachineType.DRONE).get().asItem(), 1), 300, 150, "drone_line", 0, q(Reg.ROBOT_ARM.get(), 1), q(Reg.PROCESSOR.get(), 1), q(Reg.PLASTIC.get(), 4));
        c(MachineType.ASSEMBLY_LINE, st(Reg.MACHINES.get(MachineType.TELEPORTER).get().asItem(), 2), 600, 300, "teleport_line", 0, q(Reg.CHIP.get(), 2), q(Items.ENDER_PEARL, 4), q(Reg.ROBOT_ARM.get(), 1));
    }

    // ------------------------------------------------------------------ recettes simples (1 entree)
    public static Single single(MachineType m, ItemStack in, Set<String> done) {
        init();
        if (in.isEmpty()) return null;
        for (Single s : SINGLE.getOrDefault(m, List.of()))
            if (in.is(s.in()) && (done == null || s.node() == null || done.contains(s.node()))) return s;
        return null;
    }

    public static boolean singleInput(MachineType m, ItemStack in) { return single(m, in, null) != null; }

    public static List<Single> singles(MachineType m) { init(); return SINGLE.getOrDefault(m, List.of()); }

    // ------------------------------------------------------------------ recettes a plusieurs entrees
    public static Combo combo(MachineType m, IItemHandler inv, int inputs, Set<String> done) {
        init();
        for (Combo c : COMBOS) {
            if (c.machine() != m || (done != null && c.node() != null && !done.contains(c.node()))) continue;
            if (matches(c, inv, inputs)) return c;
        }
        return null;
    }

    private static boolean matches(Combo c, IItemHandler inv, int inputs) {
        for (Recipes.Req q : c.in()) {
            int have = 0;
            for (int i = 0; i < inputs; i++) { ItemStack s = inv.getStackInSlot(i); if (q.ing().test(s)) have += s.getCount(); }
            if (have < q.count()) return false;
        }
        return true;
    }

    public static void consume(Combo c, IItemHandler inv, int inputs) {
        for (Recipes.Req q : c.in()) {
            int left = q.count();
            for (int i = 0; i < inputs && left > 0; i++) if (q.ing().test(inv.getStackInSlot(i))) left -= inv.extractItem(i, left, false).getCount();
        }
    }

    public static boolean comboInput(MachineType m, ItemStack s) {
        init();
        for (Combo c : COMBOS) if (c.machine() == m) for (Recipes.Req q : c.in()) if (q.ing().test(s)) return true;
        return false;
    }

    // ------------------------------------------------------------------ serre : ce que donne une graine
    /** la plante adulte d'une graine (null si la serre ne sait pas la faire pousser) ; level = pour les recoltes */
    public static BlockState plant(ItemStack seed, Set<String> done) {
        if (seed.isEmpty()) return null;
        boolean exotic = done == null || done.contains("exotic_crops"), nether = done == null || done.contains("nether_crops");
        boolean mods = done == null || done.contains("mod_crops");
        Item i = seed.getItem();
        if (i == Items.SUGAR_CANE) return exotic ? Blocks.SUGAR_CANE.defaultBlockState() : null;
        if (i == Items.CACTUS) return exotic ? Blocks.CACTUS.defaultBlockState() : null;
        if (i == Items.BAMBOO) return exotic ? Blocks.BAMBOO.defaultBlockState() : null;
        if (i == Items.RED_MUSHROOM || i == Items.BROWN_MUSHROOM) return exotic ? ((BlockItem) i).getBlock().defaultBlockState() : null;
        if (i == Items.MELON_SEEDS) return Blocks.MELON.defaultBlockState();
        if (i == Items.PUMPKIN_SEEDS) return Blocks.PUMPKIN.defaultBlockState();
        if (i == Items.SWEET_BERRIES) return Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 3);
        if (i == Items.NETHER_WART) return nether ? Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, 3) : null;
        if (i == Items.CRIMSON_FUNGUS || i == Items.WARPED_FUNGUS) return nether ? ((BlockItem) i).getBlock().defaultBlockState() : null;
        if (seed.is(ItemTags.SAPLINGS)) return exotic ? ((BlockItem) i).getBlock().defaultBlockState() : null;
        if (i instanceof BlockItem bi && bi.getBlock() instanceof CropBlock cb) {
            boolean vanilla = BuiltInRegistries.ITEM.getKey(i).getNamespace().equals("minecraft");
            if (!vanilla && !mods) return null;
            return cb.getStateForAge(cb.getMaxAge());
        }
        return null;
    }

    /** la recolte d'une plante adulte (sans la graine) */
    public static List<ItemStack> harvest(ServerLevel lvl, BlockPos pos, ItemStack seed, BlockState plant) {
        List<ItemStack> out = new ArrayList<>();
        Block b = plant.getBlock();
        if (b instanceof SaplingBlock) {
            // une petite recolte d'arbre : buches du meme bois + pommes de temps en temps
            var id = BuiltInRegistries.ITEM.getKey(seed.getItem());
            String wood = id.getPath().replace("_sapling", "").replace("_propagule", "");
            var log = BuiltInRegistries.ITEM.getOptional(new ResourceLocation(id.getNamespace(), wood + "_log"));
            out.add(new ItemStack(log.orElse(Items.OAK_LOG), 4));
            out.add(new ItemStack(Items.STICK, 2));
            if (lvl.random.nextInt(4) == 0) out.add(new ItemStack(Items.APPLE));
            return out;
        }
        if (b == Blocks.CRIMSON_FUNGUS) { out.add(new ItemStack(Items.CRIMSON_STEM, 4)); out.add(new ItemStack(Items.NETHER_WART_BLOCK, 1)); out.add(new ItemStack(Items.SHROOMLIGHT)); return out; }
        if (b == Blocks.WARPED_FUNGUS) { out.add(new ItemStack(Items.WARPED_STEM, 4)); out.add(new ItemStack(Items.WARPED_WART_BLOCK, 1)); out.add(new ItemStack(Items.SHROOMLIGHT)); return out; }
        if (b == Blocks.SUGAR_CANE || b == Blocks.CACTUS || b == Blocks.BAMBOO || b instanceof MushroomBlock) { out.add(new ItemStack(seed.getItem(), 2)); return out; }
        if (b == Blocks.SWEET_BERRY_BUSH) { out.add(new ItemStack(Items.SWEET_BERRIES, 3)); return out; }
        if (b == Blocks.MELON) { out.add(new ItemStack(Items.MELON_SLICE, 6)); return out; }
        if (b == Blocks.PUMPKIN) { out.add(new ItemStack(Items.PUMPKIN)); return out; }
        out.addAll(Block.getDrops(plant, lvl, pos, null));
        // on garde la graine dans la serre : on en retire une de la recolte
        for (int k = 0; k < out.size(); k++) {
            ItemStack d = out.get(k);
            if (ItemStack.isSameItem(d, seed)) { d.shrink(1); if (d.isEmpty()) out.remove(k); break; }
        }
        return out;
    }

    // ------------------------------------------------------------------ distributeur
    public record Product(String item, String name, int price, String node) {}

    public static final List<Product> PRODUCTS = List.of(
            new Product("minecraft:cookie", "Cookie", 8, null),
            new Product("minecraft:pumpkin_pie", "Tarte à la citrouille", 15, null),
            new Product("minecraft:golden_carrot", "Carotte dorée", 30, null),
            new Product("minecraft:honey_bottle", "Miel", 12, "vending_drinks"),
            new Product("minecraft:milk_bucket", "Lait", 10, "vending_drinks"),
            new Product("farmersdelight:hot_cocoa", "Chocolat chaud", 18, "vending_drinks"),
            new Product("farmersdelight:apple_cider", "Cidre de pomme", 18, "vending_drinks"),
            new Product("farmersdelight:melon_juice", "Jus de melon", 15, "vending_drinks"),
            new Product("farmersdelight:hamburger", "Hamburger", 35, "vending_delight"),
            new Product("farmersdelight:bacon_sandwich", "Sandwich au bacon", 30, "vending_delight"),
            new Product("farmersdelight:fruit_salad", "Salade de fruits", 25, "vending_delight"),
            new Product("farmersdelight:dumplings", "Raviolis", 30, "vending_delight"));

    /** les produits qui existent vraiment (mods installes) */
    public static List<Product> products() {
        List<Product> l = new ArrayList<>();
        for (Product p : PRODUCTS) if (it(p.item()) != Items.AIR) l.add(p);
        return l;
    }

    public static Item item(String id) { return it(id); }
}
