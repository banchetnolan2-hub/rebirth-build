package rebirth.tech.logic;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.registries.ForgeRegistries;
import rebirth.tech.Reg;
import rebirth.tech.item.ConcentrateItem;

import java.util.*;

/** Recettes des machines (calculees a partir des tags : marche avec les minerais de tous les mods). */
public final class Recipes {
    private Recipes() {}

    private static TagKey<Item> tag(String ns, String path) { return TagKey.create(Registries.ITEM, new ResourceLocation(ns, path)); }

    private static ItemStack firstOf(TagKey<Item> t) {
        var tags = ForgeRegistries.ITEMS.tags();
        if (tags == null) return ItemStack.EMPTY;
        return tags.getTag(t).stream().findFirst().map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    public static ItemStack smelt(Level level, ItemStack in) {
        if (in.isEmpty()) return ItemStack.EMPTY;
        ItemStack one = in.copyWithCount(1);
        return level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SimpleContainer(one), level)
                .map(r -> r.getResultItem(level.registryAccess()).copy()).orElse(ItemStack.EMPTY);
    }

    // ------------------------------------------------------------------ Broyeur
    private static final Map<Item, ItemStack> CRUSH_EXTRA = new HashMap<>();
    static {
        CRUSH_EXTRA.put(Items.COBBLESTONE, new ItemStack(Items.GRAVEL));
        CRUSH_EXTRA.put(Items.STONE, new ItemStack(Items.COBBLESTONE));
        CRUSH_EXTRA.put(Items.GRAVEL, new ItemStack(Items.SAND));
        CRUSH_EXTRA.put(Items.BLAZE_ROD, new ItemStack(Items.BLAZE_POWDER, 4));
        CRUSH_EXTRA.put(Items.BONE, new ItemStack(Items.BONE_MEAL, 6));
        CRUSH_EXTRA.put(Items.WHITE_WOOL, new ItemStack(Items.STRING, 4));
        CRUSH_EXTRA.put(Items.GLOWSTONE, new ItemStack(Items.GLOWSTONE_DUST, 4));
        CRUSH_EXTRA.put(Items.SANDSTONE, new ItemStack(Items.SAND, 4));
        CRUSH_EXTRA.put(Items.NETHERRACK, new ItemStack(Items.GRAVEL));
        CRUSH_EXTRA.put(Items.QUARTZ_BLOCK, new ItemStack(Items.QUARTZ, 4));
        // v7 : plus de recettes
        CRUSH_EXTRA.put(Items.COBBLED_DEEPSLATE, new ItemStack(Items.GRAVEL));
        CRUSH_EXTRA.put(Items.DEEPSLATE, new ItemStack(Items.COBBLED_DEEPSLATE));
        CRUSH_EXTRA.put(Items.RED_SANDSTONE, new ItemStack(Items.RED_SAND, 4));
        CRUSH_EXTRA.put(Items.BRICKS, new ItemStack(Items.BRICK, 4));
        CRUSH_EXTRA.put(Items.TERRACOTTA, new ItemStack(Items.RED_SAND, 2));
        CRUSH_EXTRA.put(Items.AMETHYST_BLOCK, new ItemStack(Items.AMETHYST_SHARD, 4));
        CRUSH_EXTRA.put(Items.PRISMARINE, new ItemStack(Items.PRISMARINE_SHARD, 4));
        CRUSH_EXTRA.put(Items.SEA_LANTERN, new ItemStack(Items.PRISMARINE_CRYSTALS, 5));
        CRUSH_EXTRA.put(Items.SUGAR_CANE, new ItemStack(Items.SUGAR, 2));
        CRUSH_EXTRA.put(Items.WHEAT, new ItemStack(Items.WHEAT_SEEDS, 3));
        CRUSH_EXTRA.put(Items.CLAY, new ItemStack(Items.CLAY_BALL, 4));
        CRUSH_EXTRA.put(Items.BASALT, new ItemStack(Items.BLACKSTONE));
        CRUSH_EXTRA.put(Items.ANDESITE, new ItemStack(Items.GRAVEL));
        CRUSH_EXTRA.put(Items.DIORITE, new ItemStack(Items.QUARTZ));
        CRUSH_EXTRA.put(Items.GRANITE, new ItemStack(Items.RED_SAND));
        CRUSH_EXTRA.put(Items.SNOW_BLOCK, new ItemStack(Items.SNOWBALL, 4));
        CRUSH_EXTRA.put(Items.ICE, new ItemStack(Items.SNOWBALL, 4));
    }

    public static ItemStack crush(Level level, ItemStack in) {
        if (in.isEmpty()) return ItemStack.EMPTY;
        ItemStack extra = CRUSH_EXTRA.get(in.getItem());
        if (extra != null) return extra.copy();
        Optional<String> ore = in.getTags().map(TagKey::location)
                .filter(l -> l.getNamespace().equals("forge") && l.getPath().startsWith("ores/")).map(l -> l.getPath().substring(5)).findFirst();
        if (ore.isEmpty()) return ItemStack.EMPTY;
        String m = ore.get();
        ItemStack raw = firstOf(tag("forge", "raw_materials/" + m));
        if (!raw.isEmpty()) { raw.setCount(2); return raw; }
        switch (m) {
            case "redstone" -> { return new ItemStack(Items.REDSTONE, 12); }
            case "lapis" -> { return new ItemStack(Items.LAPIS_LAZULI, 12); }
            case "quartz" -> { return new ItemStack(Items.QUARTZ, 3); }
            case "coal" -> { return new ItemStack(Items.COAL, 3); }
            default -> {}
        }
        ItemStack gem = firstOf(tag("forge", "gems/" + m));
        if (!gem.isEmpty()) { gem.setCount(2); return gem; }
        ItemStack s = smelt(level, in);
        if (!s.isEmpty()) s.setCount(s.getCount() * 2);
        return s;
    }

    // ------------------------------------------------------------------ Laveur : minerai brut -> 2 concentres
    public static ItemStack wash(Level level, ItemStack in) {
        if (in.isEmpty() || !in.is(tag("forge", "raw_materials"))) return ItemStack.EMPTY;
        ItemStack ingot = smelt(level, in);
        if (ingot.isEmpty()) return ItemStack.EMPTY;
        return ConcentrateItem.of(ingot.getItem(), 2);
    }

    // ------------------------------------------------------------------ Fonderie
    public static ItemStack foundry(Level level, ItemStack in) {
        if (in.is(Reg.CONCENTRATE.get())) {
            Item ingot = ConcentrateItem.ingot(in);
            return ingot == null ? ItemStack.EMPTY : new ItemStack(ingot);
        }
        return smelt(level, in);
    }

    // ------------------------------------------------------------------ Assembleur
    public record Req(Ingredient ing, int count) {}
    public record Assembly(List<Req> in, ItemStack out, int ticks, int rf, String node) {
        Assembly(List<Req> in, ItemStack out, int ticks, int rf) { this(in, out, ticks, rf, null); }
    }

    public static final List<Assembly> ASSEMBLY = new ArrayList<>();

    private static Req r(Item i, int n) { return new Req(Ingredient.of(i), n); }

    public static void initAssembly() {
        if (!ASSEMBLY.isEmpty()) return;
        ASSEMBLY.add(new Assembly(List.of(r(Reg.CIRCUIT.get(), 2), r(Items.GOLD_INGOT, 4), r(Items.LAPIS_LAZULI, 4), r(Items.QUARTZ, 2)),
                new ItemStack(Reg.ADVANCED_CIRCUIT.get()), 200, 120));
        ASSEMBLY.add(new Assembly(List.of(r(Reg.ADVANCED_CIRCUIT.get(), 2), r(Items.DIAMOND, 2), r(Items.ENDER_PEARL, 1), r(Items.REDSTONE, 8)),
                new ItemStack(Reg.ELITE_CIRCUIT.get()), 400, 250));
        ASSEMBLY.add(new Assembly(List.of(r(Reg.ADVANCED_CIRCUIT.get(), 1), r(Items.GLOWSTONE_DUST, 4), r(Items.BLAZE_POWDER, 2), r(Items.PRISMARINE_CRYSTALS, 2)),
                new ItemStack(Reg.FUSION_CELL.get(), 2), 300, 200));
        ASSEMBLY.add(new Assembly(List.of(r(Reg.ELITE_CIRCUIT.get(), 4), r(Items.NETHERITE_INGOT, 1), r(Items.DIAMOND_BLOCK, 4), r(Reg.FUSION_CELL.get(), 4)),
                new ItemStack(Reg.FUSION_CORE.get()), 1200, 500));
        ASSEMBLY.add(new Assembly(List.of(r(Reg.CIRCUIT.get(), 2), r(Reg.MOTOR.get(), 2), r(Items.DIAMOND_PICKAXE, 1), r(Items.IRON_BLOCK, 2)),
                new ItemStack(Reg.MACHINES.get(rebirth.tech.MachineType.QUARRY).get()), 600, 200));
        ASSEMBLY.add(new Assembly(List.of(r(Reg.ADVANCED_CIRCUIT.get(), 2), r(Items.DAYLIGHT_DETECTOR, 3), r(Items.GOLD_BLOCK, 1), r(Items.GLASS, 3)),
                new ItemStack(Reg.MACHINES.get(rebirth.tech.MachineType.SOLAR_ADV).get()), 400, 150));
        // ---------------- v2 (chaque recette demande sa recherche au proprietaire de l'assembleur)
        ASSEMBLY.add(new Assembly(List.of(r(Reg.ADVANCED_CIRCUIT.get(), 1), r(Items.REDSTONE_BLOCK, 2), r(Items.SUGAR, 8), r(Reg.MOTOR.get(), 1)),
                new ItemStack(Reg.SPEED_MODULE.get()), 300, 150, "modules"));
        ASSEMBLY.add(new Assembly(List.of(r(Reg.ADVANCED_CIRCUIT.get(), 1), r(Items.LAPIS_BLOCK, 2), r(Items.EMERALD, 2), r(Reg.COPPER_COIL.get(), 2)),
                new ItemStack(Reg.EFFICIENCY_MODULE.get()), 300, 150, "modules"));
        ASSEMBLY.add(new Assembly(List.of(r(Reg.ELITE_CIRCUIT.get(), 1), r(Items.DIAMOND, 2), r(Items.GOLD_BLOCK, 1), r(Items.EXPERIENCE_BOTTLE, 4)),
                new ItemStack(Reg.YIELD_MODULE.get()), 500, 250, "modules"));
        ASSEMBLY.add(new Assembly(List.of(r(Reg.ELITE_CIRCUIT.get(), 2), r(Items.NETHER_STAR, 1), r(Items.END_CRYSTAL, 2), r(Reg.FUSION_CELL.get(), 4)),
                new ItemStack(Reg.ANTIMATTER_CELL.get(), 4), 1600, 1000, "antimatter"));
        ASSEMBLY.add(new Assembly(List.of(r(Reg.ELITE_CIRCUIT.get(), 4), r(Items.NETHER_STAR, 1), r(Reg.FUSION_CORE.get().asItem(), 1), r(Items.NETHERITE_INGOT, 2)),
                new ItemStack(Reg.ANTIMATTER_CORE.get()), 2400, 1000, "antimatter"));
        ASSEMBLY.add(new Assembly(List.of(r(Reg.ADVANCED_CIRCUIT.get(), 2), r(Reg.MOTOR.get(), 2), r(Items.DIAMOND_PICKAXE, 1), r(Items.DIAMOND_SHOVEL, 1)),
                new ItemStack(Reg.ELECTRIC_DRILL.get()), 600, 200, "tools"));
        ASSEMBLY.add(new Assembly(List.of(r(Reg.ADVANCED_CIRCUIT.get(), 2), r(Reg.MOTOR.get(), 2), r(Items.DIAMOND_AXE, 1), r(Items.IRON_BLOCK, 1)),
                new ItemStack(Reg.CHAINSAW.get()), 600, 200, "tools"));
        ASSEMBLY.add(new Assembly(List.of(r(Reg.ELITE_CIRCUIT.get(), 2), r(Items.ENDER_EYE, 4), r(Items.OBSIDIAN, 4), r(Reg.FUSION_CELL.get(), 1)),
                new ItemStack(Reg.MACHINES.get(rebirth.tech.MachineType.TELEPORTER).get(), 2), 800, 300, "teleport"));
        ASSEMBLY.add(new Assembly(List.of(r(Reg.ELITE_CIRCUIT.get(), 4), r(Reg.COPPER_COIL.get(), 16), r(Items.LIGHTNING_ROD, 4), r(Items.NETHERITE_INGOT, 1)),
                new ItemStack(Reg.MACHINES.get(rebirth.tech.MachineType.TESLA).get()), 1200, 600, "tesla"));
        ASSEMBLY.add(new Assembly(List.of(r(Reg.ELITE_CIRCUIT.get(), 8), r(Reg.ANTIMATTER_CELL.get(), 4), r(Items.NETHER_STAR, 2), r(Items.BEACON, 1)),
                new ItemStack(Reg.MACHINES.get(rebirth.tech.MachineType.REPLICATOR).get()), 3000, 1500, "replication"));
    }

    public static Assembly findAssembly(IItemHandler inv, int from, int count) { return findAssembly(inv, from, count, null); }

    public static Assembly findAssembly(IItemHandler inv, int from, int count, java.util.Set<String> done) {
        initAssembly();
        for (Assembly a : ASSEMBLY) if ((a.node() == null || done == null || done.contains(a.node())) && matches(a, inv, from, count)) return a;
        return null;
    }

    private static boolean matches(Assembly a, IItemHandler inv, int from, int count) {
        for (Req q : a.in()) {
            int have = 0;
            for (int i = from; i < from + count; i++) { ItemStack s = inv.getStackInSlot(i); if (q.ing().test(s)) have += s.getCount(); }
            if (have < q.count()) return false;
        }
        return true;
    }

    public static void consume(Assembly a, IItemHandler inv, int from, int count) {
        for (Req q : a.in()) {
            int left = q.count();
            for (int i = from; i < from + count && left > 0; i++) {
                ItemStack s = inv.getStackInSlot(i);
                if (q.ing().test(s)) left -= inv.extractItem(i, left, false).getCount();
            }
        }
    }

    public static boolean assemblyInput(ItemStack s) {
        initAssembly();
        for (Assembly a : ASSEMBLY) for (Req q : a.in()) if (q.ing().test(s)) return true;
        return false;
    }

    // ------------------------------------------------------------------ Terminal de commerce (prix en pieces REBIRTH+)
    private static final Map<Item, Double> PRICES = new HashMap<>();
    static {
        Object[][] p = {
                {Items.IRON_INGOT, 2.0}, {Items.GOLD_INGOT, 4.0}, {Items.COPPER_INGOT, 1.0}, {Items.NETHERITE_INGOT, 300.0}, {Items.NETHERITE_SCRAP, 60.0},
                {Items.DIAMOND, 25.0}, {Items.EMERALD, 12.0}, {Items.COAL, 0.5}, {Items.REDSTONE, 0.3}, {Items.LAPIS_LAZULI, 0.4}, {Items.QUARTZ, 0.6},
                {Items.IRON_BLOCK, 18.0}, {Items.GOLD_BLOCK, 36.0}, {Items.DIAMOND_BLOCK, 225.0}, {Items.EMERALD_BLOCK, 108.0}, {Items.COPPER_BLOCK, 9.0},
                {Items.ANCIENT_DEBRIS, 60.0}, {Items.ENDER_PEARL, 3.0}, {Items.BLAZE_ROD, 3.0}, {Items.GHAST_TEAR, 8.0}, {Items.SLIME_BALL, 1.0},
                {Items.NETHER_STAR, 1000.0}, {Items.TOTEM_OF_UNDYING, 150.0}, {Items.ELYTRA, 500.0},
                {Items.WHEAT, 0.2}, {Items.CARROT, 0.2}, {Items.POTATO, 0.2}, {Items.BEETROOT, 0.2}, {Items.MELON_SLICE, 0.05}, {Items.PUMPKIN, 0.5},
                {Items.SUGAR_CANE, 0.1}, {Items.BREAD, 0.6}, {Items.COOKED_BEEF, 1.0}, {Items.COOKED_PORKCHOP, 1.0}, {Items.NETHER_WART, 0.2},
                {Items.STRING, 0.1}, {Items.BONE, 0.1}, {Items.GUNPOWDER, 0.3}, {Items.ROTTEN_FLESH, 0.02}, {Items.LEATHER, 0.4},
        };
        for (Object[] o : p) PRICES.put((Item) o[0], (Double) o[1]);
    }

    public static double price(ItemStack s) {
        if (s.isEmpty()) return 0;
        Double d = PRICES.get(s.getItem());
        if (d != null) return d;
        if (s.is(Reg.CIRCUIT.get())) return 8;
        if (s.is(Reg.ADVANCED_CIRCUIT.get())) return 40;
        if (s.is(Reg.ELITE_CIRCUIT.get())) return 200;
        if (s.is(Reg.FUSION_CELL.get())) return 60;
        if (s.is(Reg.CONCENTRATE.get())) return 1.5;
        if (s.is(tag("forge", "ingots"))) return 2;
        if (s.is(tag("forge", "gems"))) return 6;
        if (s.is(tag("forge", "storage_blocks"))) return 15;
        if (s.is(tag("forge", "raw_materials"))) return 1;
        if (s.is(tag("forge", "dusts"))) return 0.5;
        if (s.is(tag("forge", "nuggets"))) return 0.2;
        if (s.is(tag("forge", "crops"))) return 0.2;
        return 0;
    }

    // ------------------------------------------------------------------ Recycleur : on retrouve la recette et on rend 75 % des ingredients
    private static Map<Item, net.minecraft.world.item.crafting.CraftingRecipe> REVERSE;

    public static net.minecraft.world.item.crafting.CraftingRecipe recycle(Level level, ItemStack in) {
        if (in.isEmpty()) return null;
        if (REVERSE == null) {
            REVERSE = new HashMap<>();
            for (var r : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
                ItemStack out = r.getResultItem(level.registryAccess());
                if (out.isEmpty() || r.getIngredients().isEmpty() || r.getIngredients().stream().allMatch(Ingredient::isEmpty)) continue;
                if (out.is(Reg.CONCENTRATE.get())) continue;
                REVERSE.putIfAbsent(out.getItem(), r);
            }
        }
        var r = REVERSE.get(in.getItem());
        if (r == null) return null;
        return in.getCount() >= r.getResultItem(level.registryAccess()).getCount() ? r : null;
    }

    public static boolean recyclable(Level level, ItemStack in) {
        if (in.isEmpty()) return false;
        if (REVERSE == null) recycle(level, in.copyWithCount(64));
        return REVERSE.containsKey(in.getItem());
    }

    // ------------------------------------------------------------------ Replicateur : prix en RF d'une copie
    public static long replicateCost(ItemStack s) {
        if (s.isEmpty() || s.hasTag() && (s.getTag().contains("BlockEntityTag") || s.getTag().contains("Items"))) return -1;
        Item i = s.getItem();
        if (i == Reg.FUSION_CELL.get() || i == Reg.ANTIMATTER_CELL.get() || i == Items.NETHER_STAR || i == Items.BUNDLE
                || i.toString().contains("shulker_box") || i == Reg.MACHINES.get(rebirth.tech.MachineType.REPLICATOR).get().asItem()
                || i == Reg.ANTIMATTER_CORE.get().asItem() || i == Reg.SOUL_CRYSTAL.get()) return -1;
        long base = switch (s.getRarity()) { case COMMON -> 100_000L; case UNCOMMON -> 400_000L; case RARE -> 1_500_000L; case EPIC -> 6_000_000L; };
        return Math.max(base, (long) (price(s) * 40_000));
    }

    public static String name(Item i) { return BuiltInRegistries.ITEM.getKey(i).toString(); }

    // ------------------------------------------------------------------ v3 (bloc 6) : atelier
    /** presse a plaques : lingot -> plaque */
    public static ItemStack press(ItemStack in) {
        if (in.is(Items.IRON_INGOT)) return new ItemStack(rebirth.tech.Reg.IRON_PLATE.get());
        if (in.is(Items.COPPER_INGOT)) return new ItemStack(rebirth.tech.Reg.COPPER_PLATE.get());
        if (in.is(Items.GOLD_INGOT)) return new ItemStack(rebirth.tech.Reg.GOLD_PLATE.get());
        return ItemStack.EMPTY;
    }

    /** scierie : buche -> 6 planches + 2 batons (au lieu de 4 planches a la main) */
    public static java.util.List<ItemStack> saw(ItemStack in) {
        if (in.isEmpty() || !in.is(net.minecraft.tags.ItemTags.LOGS)) return java.util.List.of();
        var id = BuiltInRegistries.ITEM.getKey(in.getItem());
        String p = id.getPath().replace("stripped_", "");
        for (String suf : new String[]{"_log", "_wood", "_stem", "_hyphae"}) {
            if (!p.endsWith(suf)) continue;
            var planks = BuiltInRegistries.ITEM.getOptional(new ResourceLocation(id.getNamespace(), p.substring(0, p.length() - suf.length()) + "_planks"));
            if (planks.isPresent()) return java.util.List.of(new ItemStack(planks.get(), 6), new ItemStack(Items.STICK, 2));
        }
        return java.util.List.of();
    }

    /** centrifugeuse : separe des melanges (jamais de minerai) */
    public static java.util.List<ItemStack> spin(ItemStack in) {
        if (in.is(Items.GRAVEL)) return java.util.List.of(new ItemStack(Items.FLINT), new ItemStack(Items.SAND));
        if (in.is(Items.DIRT)) return java.util.List.of(new ItemStack(Items.CLAY_BALL, 2), new ItemStack(Items.SAND));
        if (in.is(Items.MUD)) return java.util.List.of(new ItemStack(Items.CLAY_BALL, 3), new ItemStack(Items.DIRT));
        if (in.is(Items.MAGMA_BLOCK)) return java.util.List.of(new ItemStack(Items.MAGMA_CREAM, 2), new ItemStack(Items.NETHERRACK));
        if (in.is(Items.SOUL_SAND)) return java.util.List.of(new ItemStack(Items.SOUL_SOIL), new ItemStack(Items.SAND));
        if (in.is(Items.RED_SAND)) return java.util.List.of(new ItemStack(Items.SAND));
        if (in.is(Items.MELON)) return java.util.List.of(new ItemStack(Items.MELON_SLICE, 9), new ItemStack(Items.MELON_SEEDS, 2));
        if (in.is(Items.SUGAR_CANE)) return java.util.List.of(new ItemStack(Items.SUGAR, 2), new ItemStack(Items.PAPER));
        // v7
        if (in.is(Items.ROOTED_DIRT)) return java.util.List.of(new ItemStack(Items.DIRT), new ItemStack(Items.HANGING_ROOTS));
        if (in.is(Items.MOSS_BLOCK)) return java.util.List.of(new ItemStack(Items.MOSS_CARPET, 2), new ItemStack(Items.DIRT));
        if (in.is(Items.PUMPKIN)) return java.util.List.of(new ItemStack(Items.PUMPKIN_SEEDS, 4));
        if (in.is(Items.HONEYCOMB_BLOCK)) return java.util.List.of(new ItemStack(Items.HONEYCOMB, 4));
        return java.util.List.of();
    }

    /** objets de deco que l'imprimante 3D sait copier */
    public static boolean printable(ItemStack s) {
        if (s.isEmpty()) return false;
        var id = BuiltInRegistries.ITEM.getKey(s.getItem());
        if (id.getNamespace().equals("rebirthtech") && id.getPath().startsWith("neon_")) return true;
        if (id.getNamespace().equals("rebirthplus")) return java.util.Set.of("planter", "birdhouse", "feeder", "pet_basket").contains(id.getPath());
        return s.is(Items.FLOWER_POT) || s.is(Items.LANTERN) || s.is(Items.SOUL_LANTERN) || s.is(Items.CHAIN) || s.is(Items.CANDLE) || s.is(Items.DECORATED_POT)
                || s.is(Items.ITEM_FRAME) || s.is(Items.ARMOR_STAND) || s.is(Items.PAINTING) || s.is(Items.BELL) || s.is(net.minecraft.tags.ItemTags.CANDLES)
                || s.is(net.minecraft.tags.ItemTags.BANNERS) || s.is(Items.END_ROD) || s.is(Items.SEA_LANTERN) || s.is(Items.GLOWSTONE);
    }

    // ------------------------------------------------------------------ v7 : compacteur, four a arc, malaxeur
    private static java.util.Map<Item, Object[]> COMPACT;
    private static java.util.Map<Item, Item> ARC;

    private static void initV7() {
        if (COMPACT != null) return;
        COMPACT = new java.util.LinkedHashMap<>();
        Object[][] c = {
            {Items.IRON_INGOT, 9, Items.IRON_BLOCK}, {Items.GOLD_INGOT, 9, Items.GOLD_BLOCK}, {Items.COPPER_INGOT, 9, Items.COPPER_BLOCK},
            {Items.DIAMOND, 9, Items.DIAMOND_BLOCK}, {Items.EMERALD, 9, Items.EMERALD_BLOCK}, {Items.REDSTONE, 9, Items.REDSTONE_BLOCK},
            {Items.LAPIS_LAZULI, 9, Items.LAPIS_BLOCK}, {Items.COAL, 9, Items.COAL_BLOCK}, {Items.IRON_NUGGET, 9, Items.IRON_INGOT},
            {Items.GOLD_NUGGET, 9, Items.GOLD_INGOT}, {Items.WHEAT, 9, Items.HAY_BLOCK}, {Items.SLIME_BALL, 9, Items.SLIME_BLOCK},
            {Items.BONE_MEAL, 9, Items.BONE_BLOCK}, {Items.DRIED_KELP, 9, Items.DRIED_KELP_BLOCK}, {Items.MELON_SLICE, 9, Items.MELON},
            {Items.ICE, 9, Items.PACKED_ICE}, {Items.PACKED_ICE, 9, Items.BLUE_ICE}, {Items.SNOWBALL, 4, Items.SNOW_BLOCK},
            {Items.CLAY_BALL, 4, Items.CLAY}, {Items.SAND, 4, Items.SANDSTONE}, {Items.RED_SAND, 4, Items.RED_SANDSTONE},
            {Items.QUARTZ, 4, Items.QUARTZ_BLOCK}, {Items.AMETHYST_SHARD, 4, Items.AMETHYST_BLOCK}, {Items.HONEYCOMB, 4, Items.HONEYCOMB_BLOCK},
            {Items.GLOWSTONE_DUST, 4, Items.GLOWSTONE}, {Items.NETHER_WART, 9, Items.NETHER_WART_BLOCK}, {Items.STRING, 4, Items.WHITE_WOOL}};
        for (Object[] r : c) COMPACT.put((Item) r[0], new Object[]{r[1], r[2]});
        ARC = new java.util.LinkedHashMap<>();
        Item[][] a = {
            {Items.SAND, Items.GLASS}, {Items.RED_SAND, Items.GLASS}, {Items.COBBLESTONE, Items.STONE}, {Items.STONE, Items.SMOOTH_STONE},
            {Items.COBBLED_DEEPSLATE, Items.DEEPSLATE}, {Items.CLAY_BALL, Items.BRICK}, {Items.CLAY, Items.TERRACOTTA},
            {Items.NETHERRACK, Items.NETHER_BRICK}, {Items.CACTUS, Items.GREEN_DYE}, {Items.KELP, Items.DRIED_KELP},
            {Items.WET_SPONGE, Items.SPONGE}, {Items.SANDSTONE, Items.SMOOTH_SANDSTONE}, {Items.RED_SANDSTONE, Items.SMOOTH_RED_SANDSTONE},
            {Items.QUARTZ_BLOCK, Items.SMOOTH_QUARTZ}, {Items.STONE_BRICKS, Items.CRACKED_STONE_BRICKS}, {Items.CHORUS_FRUIT, Items.POPPED_CHORUS_FRUIT},
            {Items.BASALT, Items.SMOOTH_BASALT}, {Items.SEA_PICKLE, Items.LIME_DYE}, {Items.POTATO, Items.BAKED_POTATO}};
        for (Item[] r : a) ARC.put(r[0], r[1]);
    }

    /** compacteur : combien il en faut (0 = rien) */
    public static int compactNeed(ItemStack in) {
        initV7();
        Object[] r = in.isEmpty() ? null : COMPACT.get(in.getItem());
        return r == null ? 0 : (int) r[0];
    }

    public static ItemStack compact(ItemStack in) {
        initV7();
        Object[] r = in.isEmpty() ? null : COMPACT.get(in.getItem());
        return r == null ? ItemStack.EMPTY : new ItemStack((Item) r[1]);
    }

    /** four a arc : cuisson rapide des blocs (jamais de minerai), buches -> charbon de bois */
    public static ItemStack arc(ItemStack in) {
        initV7();
        if (in.isEmpty()) return ItemStack.EMPTY;
        if (in.is(net.minecraft.tags.ItemTags.LOGS_THAT_BURN)) return new ItemStack(Items.CHARCOAL);
        Item o = ARC.get(in.getItem());
        return o == null ? ItemStack.EMPTY : new ItemStack(o);
    }

    /** malaxeur : beton, mousse, boue, colorants */
    public static java.util.List<ItemStack> mix(ItemStack in) {
        if (in.isEmpty()) return java.util.List.of();
        var id = BuiltInRegistries.ITEM.getKey(in.getItem());
        if (id.getPath().endsWith("_concrete_powder")) {
            var c = BuiltInRegistries.ITEM.getOptional(new ResourceLocation(id.getNamespace(), id.getPath().replace("_powder", "")));
            if (c.isPresent()) return java.util.List.of(new ItemStack(c.get()));
        }
        if (in.is(Items.COBBLESTONE)) return java.util.List.of(new ItemStack(Items.MOSSY_COBBLESTONE));
        if (in.is(Items.STONE_BRICKS)) return java.util.List.of(new ItemStack(Items.MOSSY_STONE_BRICKS));
        if (in.is(Items.DIRT)) return java.util.List.of(new ItemStack(Items.MUD));
        if (in.is(Items.COARSE_DIRT)) return java.util.List.of(new ItemStack(Items.DIRT), new ItemStack(Items.WHEAT_SEEDS));
        if (in.is(Items.BONE)) return java.util.List.of(new ItemStack(Items.BONE_MEAL, 4));
        if (in.is(Items.COCOA_BEANS)) return java.util.List.of(new ItemStack(Items.BROWN_DYE, 2));
        if (in.is(Items.INK_SAC)) return java.util.List.of(new ItemStack(Items.BLACK_DYE, 2));
        if (in.is(Items.LAPIS_LAZULI)) return java.util.List.of(new ItemStack(Items.BLUE_DYE, 2));
        if (in.is(Items.BEETROOT)) return java.util.List.of(new ItemStack(Items.RED_DYE, 2));
        if (in.is(Items.SUGAR_CANE)) return java.util.List.of(new ItemStack(Items.PAPER, 2));
        if (in.is(Items.WHEAT)) return java.util.List.of(new ItemStack(Items.BREAD));
        return java.util.List.of();
    }
}
