package rebirth.plus.server;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.*;
import net.minecraftforge.common.Tags;
import rebirth.plus.data.PlayerData;

import java.util.List;
import java.util.Locale;

/**
 * Appli « Materiaux » : tous les blocs de construction du jeu et des mods, achetables en pieces.
 * Jamais de minerai, de bloc precieux (fer, or, diamant...), de machine ni de bloc avec un inventaire.
 * Prix selon la rarete (par bloc ; vendus par 1, 16 ou 64).
 */
public final class Materials {
    private Materials() {}

    public static final String[] CATS = {"Pierre", "Terre & sable", "Bois", "Verre", "Couleurs", "Briques", "Nature", "Lumières", "Nether", "End & océan", "Mods"};

    /** mots qui excluent un bloc (minerais, blocs precieux, blocs techniques ou interdits) */
    private static final List<String> BANNED = List.of("ore", "raw_", "spawner", "command", "barrier", "structure", "jigsaw", "bedrock", "portal",
            "dragon", "infested", "budding", "reinforced", "debris", "netherite", "gilded", "petrified", "frogspawn", "tnt", "egg",
            "diamond", "emerald", "gold_block", "iron_block", "lapis_block", "redstone_block", "coal_block", "copper_block",
            "amethyst_cluster", "bud", "sculk_sensor", "sculk_shrieker", "sculk_catalyst", "beacon", "conduit", "sponge", "skull", "head",
            "spawn", "crying_obsidian", "respawn", "lodestone", "end_crystal", "chorus_flower", "sapling_", "cake", "piston", "observer",
            "dispenser", "dropper", "hopper", "rail", "lever", "button", "pressure_plate", "repeater", "comparator", "daylight", "target", "note_block", "jukebox");

    public static boolean sold(Item it) {
        if (!(it instanceof BlockItem bi)) return false;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(it);
        if (id == null) return false;
        String ns = id.getNamespace(), p = id.getPath();
        if (ns.startsWith("rebirth") || Deco.sold(id) || Garage.vehicle(id)) return false;
        Block b = bi.getBlock();
        if (b instanceof EntityBlock || b instanceof CropBlock || b instanceof StemBlock || b instanceof FireBlock) return false;
        if (it.builtInRegistryHolder().is(Tags.Items.ORES) || it.builtInRegistryHolder().is(Tags.Items.STORAGE_BLOCKS)) return false;
        if (ns.equals("minecraft") && p.equals("light")) return false;
        for (String w : BANNED) if (p.contains(w)) return false;
        return true;
    }

    public static String category(ResourceLocation id) {
        String p = id.getPath();
        if (!id.getNamespace().equals("minecraft")) return "Mods";
        if (has(p, "nether", "basalt", "blackstone", "crimson", "warped", "soul", "magma", "glowstone", "shroomlight", "wart")) return "Nether";
        if (has(p, "end_", "purpur", "prismarine", "sea_", "coral", "chorus")) return "End & océan";
        if (has(p, "glass")) return "Verre";
        if (has(p, "lantern", "torch", "lamp", "candle", "froglight", "sea_lantern")) return "Lumières";
        if (has(p, "wool", "carpet", "concrete", "terracotta", "banner", "bed")) return "Couleurs";
        if (has(p, "brick", "tile")) return "Briques";
        if (has(p, "planks", "log", "wood", "stem", "hyphae", "fence", "door", "sign", "bamboo", "slab", "stairs") && has(p, "oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "bamboo", "crimson", "warped"))
            return "Bois";
        if (has(p, "dirt", "grass_block", "sand", "gravel", "clay", "mud", "podzol", "mycelium", "farmland", "path", "snow", "ice")) return "Terre & sable";
        if (has(p, "leaves", "flower", "tulip", "orchid", "allium", "bluet", "daisy", "poppy", "dandelion", "lily", "rose", "fern", "grass", "vine", "moss", "azalea", "mushroom", "dripleaf", "kelp", "cactus", "sugar_cane", "pumpkin", "melon", "hay", "dead_bush", "sapling", "propagule", "petals", "spore"))
            return "Nature";
        return "Pierre";
    }

    /** prix d'UN bloc, en pieces */
    public static int price(ResourceLocation id) {
        String p = id.getPath();
        int base;
        if (has(p, "dirt", "cobblestone", "gravel", "sand", "netherrack", "cobbled_deepslate", "grass_block", "snow")) base = 1;
        else if (has(p, "stone", "andesite", "diorite", "granite", "deepslate", "tuff", "calcite", "clay", "mud", "planks", "log", "wood", "stem", "hyphae", "leaves", "basalt"))
            base = 2;
        else if (has(p, "glass", "wool", "carpet", "terracotta", "concrete", "brick", "sandstone", "blackstone", "hay", "ice")) base = 3;
        else if (has(p, "prismarine", "purpur", "end_stone", "quartz", "obsidian", "sea_lantern", "glowstone", "shroomlight", "froglight", "amethyst", "copper", "dripstone", "moss", "coral"))
            base = 12;
        else base = 5;
        if (has(p, "slab")) base = Math.max(1, base / 2);
        if (has(p, "lantern", "lamp", "torch", "candle")) base = Math.max(base, 6);
        return base;
    }

    private static boolean has(String p, String... words) {
        for (String w : words) if (p.contains(w)) return true;
        return false;
    }

    static void buy(ServerPlayer p, PlayerData d, CompoundTag a) {
        ResourceLocation id = ResourceLocation.tryParse(a.getString("id"));
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return;
        Item it = BuiltInRegistries.ITEM.get(id);
        if (!sold(it)) return;
        int n = a.getInt("n");
        if (n != 1 && n != 16 && n != 64) return;
        long cost = (long) price(id) * n;
        if (d.coins < cost) { Logic.notify(p, "toast", "Pas assez de pièces", "Il te faut " + Logic.coins(cost), 0xFF5A5A, "✖"); return; }
        d.coins -= cost;
        d.addBank("-" + cost + "  Matériaux : " + n + " × " + id.getPath());
        ItemStack s = new ItemStack(it, n);
        String name = s.getHoverName().getString();
        while (!s.isEmpty()) {
            ItemStack part = s.split(Math.min(s.getMaxStackSize(), s.getCount()));
            if (!p.getInventory().add(part)) p.drop(part, false);
        }
        Logic.dirty();
        Logic.syncMe(p);
        Logic.notify(p, "toast", "Matériaux livrés", n + " × " + name + " (-" + cost + " ◎)", 0xFFD34D, "◎");
    }

    public static String lower(String s) { return s.toLowerCase(Locale.ROOT); }
}
