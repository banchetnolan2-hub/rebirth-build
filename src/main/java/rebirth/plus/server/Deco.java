package rebirth.plus.server;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import rebirth.plus.data.PlayerData;

import java.util.*;

/**
 * Boutique Deco : les meubles et la deco de Macaw's, Handcrafted et Another Furniture ne se fabriquent plus,
 * ils s'achetent en pieces (appli Boutique Deco). Les recettes sont retirees au chargement des donnees.
 */
public final class Deco {
    /** mods dont la deco est vendue (et plus fabricable) */
    public static final List<String> MODS = List.of("mcwfurnitures", "mcwroofs", "mcwwindows", "mcwdoors", "mcwbridges", "mcwfences", "mcwtrpdoors", "mcwlights", "mcwpaths", "mcwstairs", "handcrafted", "another_furniture", "supplementaries", "chipped", "farmersdelight");
    public static final Map<String, String> NAMES = Map.ofEntries(
            Map.entry("mcwfurnitures", "Meubles (Macaw's)"), Map.entry("mcwroofs", "Toits"), Map.entry("mcwwindows", "Fenêtres"),
            Map.entry("mcwdoors", "Portes"), Map.entry("mcwbridges", "Ponts"), Map.entry("mcwfences", "Barrières"), Map.entry("mcwtrpdoors", "Trappes"),
            Map.entry("mcwlights", "Lumières"), Map.entry("mcwpaths", "Chemins"), Map.entry("mcwstairs", "Escaliers"),
            Map.entry("handcrafted", "Handcrafted"), Map.entry("another_furniture", "Another Furniture"),
            Map.entry("supplementaries", "Supplementaries"), Map.entry("chipped", "Chipped"), Map.entry("farmersdelight", "Cuisine (Farmer's Delight)"));

    /** Supplementaries : seulement la deco (les objets utiles comme la corde ou le sac restent fabricables) */
    static final List<String> SUPP = List.of("jar", "globe", "clock_block", "sconce", "candle_holder", "flower_box", "pedestal", "notice_board", "planter", "urn",
            "statue", "item_shelf", "blackboard", "doormat", "flag_", "goblet", "hourglass", "bunting", "awning", "sign_post", "wind_vane", "timber_", "daub", "checker", "lapis_bricks", "ash_brick", "stone_tile", "blackstone_tile", "stone_lamp", "end_stone_lamp", "deepslate_lamp", "blackstone_lamp");
    /** Farmer's Delight : seulement les meubles de cuisine */
    static final List<String> FD = List.of("_cabinet", "canvas_sign", "hanging_canvas_sign", "wall_canvas_sign");

    private Deco() {}

    public static boolean sold(ResourceLocation id) {
        if (id == null || !MODS.contains(id.getNamespace())) return false;
        String p = id.getPath();
        return switch (id.getNamespace()) {
            case "supplementaries" -> SUPP.stream().anyMatch(p::contains);
            case "farmersdelight" -> FD.stream().anyMatch(p::contains);
            default -> true;
        };
    }

    /** prix d'un objet de deco : selon le type (les gros meubles coutent plus) */
    public static int price(ResourceLocation id) {
        String p = id.getPath();
        if (p.contains("bed") || p.contains("wardrobe") || p.contains("cupboard") || p.contains("desk") || p.contains("sofa") || p.contains("couch") || p.contains("bridge")) return 40;
        if (p.contains("table") || p.contains("chair") || p.contains("cabinet") || p.contains("shelf") || p.contains("drawer") || p.contains("counter") || p.contains("door")) return 25;
        if (p.contains("roof") || p.contains("path") || p.contains("stairs") || p.contains("fence") || p.contains("window") || p.contains("pane")) return 8;
        return 15;
    }

    /** retire les recettes qui fabriquent de la deco vendue */
    public static class RecipeFilter extends SimplePreparableReloadListener<Void> {
        private final RecipeManager recipes;

        public RecipeFilter(RecipeManager recipes) { this.recipes = recipes; }

        @Override protected Void prepare(ResourceManager rm, ProfilerFiller p) { return null; }

        @Override
        protected void apply(Void v, ResourceManager rm, ProfilerFiller p) {
            if (Logic.server() == null && recipes == null) return;
            List<Recipe<?>> keep = new ArrayList<>();
            int removed = 0;
            for (Recipe<?> r : recipes.getRecipes()) {
                ItemStack out;
                try { out = r.getResultItem(net.minecraft.core.RegistryAccess.EMPTY); } catch (Exception e) { out = ItemStack.EMPTY; }
                if (!out.isEmpty() && (sold(BuiltInRegistries.ITEM.getKey(out.getItem())) || Garage.vehicle(BuiltInRegistries.ITEM.getKey(out.getItem())))) { removed++; continue; }
                keep.add(r);
            }
            if (removed > 0) {
                recipes.replaceRecipes(keep);
                rebirth.plus.RebirthPlus.LOG.info("[REBIRTH+] Boutique Déco : " + removed + " recettes de déco retirées (achat en pièces)");
            }
        }
    }

    static void buy(ServerPlayer p, PlayerData d, CompoundTag a) {
        ResourceLocation id = ResourceLocation.tryParse(a.getString("id"));
        if (!sold(id) || !BuiltInRegistries.ITEM.containsKey(id)) return;
        int n = Math.max(1, Math.min(64, a.getInt("n")));
        long cost = (long) price(id) * n;
        if (d.coins < cost) { Logic.notify(p, "toast", "Pas assez de pièces", "Il te faut " + Logic.coins(cost), 0xFF5A5A, "✖"); return; }
        d.coins -= cost;
        d.addBank("-" + cost + "  Déco : " + n + " × " + id.getPath());
        ItemStack s = new ItemStack(BuiltInRegistries.ITEM.get(id), n);
        while (!s.isEmpty()) {
            ItemStack part = s.split(Math.min(s.getMaxStackSize(), s.getCount()));
            if (!p.getInventory().add(part)) p.drop(part, false);
        }
        Logic.dirty();
        Logic.syncMe(p);
        Logic.notify(p, "toast", "Achat réussi", n + " × " + s.getHoverName().getString() + " (-" + cost + " ◎)", 0xFFD34D, "◎");
    }
}
