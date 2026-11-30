package rebirth.tech.compat.jei;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import rebirth.tech.MachineType;
import rebirth.tech.RebirthTech;
import rebirth.tech.Reg;
import rebirth.tech.logic.Recipes;

import java.util.*;

/** Compatibilite JEI : une categorie par machine de transformation (broyeur, laveur, fonderie, assembleur, presse...). */
@JeiPlugin
public class TechJei implements IModPlugin {
    /** une recette : entrees (chaque entree = liste d'objets possibles) -> sorties, + infos */
    public record R(List<List<ItemStack>> in, List<ItemStack> out, String note) {}

    record Cat(MachineType machine, RecipeType<R> type, String title) {}

    static final List<Cat> CATS = new ArrayList<>();
    public static IJeiRuntime runtime;

    static {
        for (MachineType m : new MachineType[]{MachineType.CRUSHER, MachineType.WASHER, MachineType.FOUNDRY, MachineType.ASSEMBLER, MachineType.PRESS,
                MachineType.SAWMILL, MachineType.CENTRIFUGE, MachineType.PRINTER, MachineType.RECYCLER,
                MachineType.COMPACTOR, MachineType.ARC_FURNACE, MachineType.MIXER,
                MachineType.ROLLING_MILL, MachineType.WIRE_DRAWER, MachineType.REFINERY, MachineType.CIRCUIT_FACTORY, MachineType.CHEM_PLANT,
                MachineType.ASSEMBLY_LINE, MachineType.GREENHOUSE})
            CATS.add(new Cat(m, RecipeType.create(RebirthTech.MODID, m.id, R.class), m.name));
    }

    @Override
    public ResourceLocation getPluginUid() { return RebirthTech.rl("jei"); }

    @Override
    public void registerCategories(IRecipeCategoryRegistration reg) {
        IGuiHelper gh = reg.getJeiHelpers().getGuiHelper();
        for (Cat c : CATS) reg.addRecipeCategories(new Category(c, gh));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration reg) {
        for (Cat c : CATS) reg.addRecipeCatalyst(new ItemStack(Reg.MACHINES.get(c.machine).get()), c.type);
    }

    @Override
    public void registerRecipes(IRecipeRegistration reg) {
        var level = Minecraft.getInstance().level;
        Recipes.initAssembly();
        Map<MachineType, List<R>> map = new EnumMap<>(MachineType.class);
        for (Cat c : CATS) map.put(c.machine, new ArrayList<>());
        for (Item it : BuiltInRegistries.ITEM) {
            ItemStack s = new ItemStack(it);
            if (s.isEmpty()) continue;
            try {
                if (level != null) {
                    ItemStack a = Recipes.crush(level, s);
                    if (!a.isEmpty()) map.get(MachineType.CRUSHER).add(new R(List.of(List.of(s)), List.of(a), "x2 minerais bruts"));
                    ItemStack b = Recipes.wash(level, s);
                    if (!b.isEmpty()) map.get(MachineType.WASHER).add(new R(List.of(List.of(s)), List.of(b), "Besoin d'eau (250 mB)"));
                    ItemStack f = Recipes.foundry(level, s);
                    if (!f.isEmpty() && !BuiltInRegistries.ITEM.getKey(it).getPath().contains("_ore") ) map.get(MachineType.FOUNDRY).add(new R(List.of(List.of(s)), List.of(f), null));
                }
                ItemStack pr = Recipes.press(s);
                if (!pr.isEmpty()) map.get(MachineType.PRESS).add(new R(List.of(List.of(s)), List.of(pr), null));
                List<ItemStack> sw = Recipes.saw(s);
                if (!sw.isEmpty()) map.get(MachineType.SAWMILL).add(new R(List.of(List.of(s)), sw, null));
                List<ItemStack> sp = Recipes.spin(s);
                if (!sp.isEmpty()) map.get(MachineType.CENTRIFUGE).add(new R(List.of(List.of(s)), sp, null));
                int cn = Recipes.compactNeed(s);
                if (cn > 0) map.get(MachineType.COMPACTOR).add(new R(List.of(List.of(s.copyWithCount(cn))), List.of(Recipes.compact(s)), null));
                ItemStack ar = Recipes.arc(s);
                if (!ar.isEmpty()) map.get(MachineType.ARC_FURNACE).add(new R(List.of(List.of(s)), List.of(ar), "2 s"));
                List<ItemStack> mx = Recipes.mix(s);
                if (!mx.isEmpty()) map.get(MachineType.MIXER).add(new R(List.of(List.of(s)), mx, null));
                if (Recipes.printable(s)) map.get(MachineType.PRINTER).add(new R(List.of(List.of(new ItemStack(Items.CLAY_BALL, 2)), List.of(s)), List.of(s), "Le modèle n'est pas consommé"));
            } catch (Exception ignored) {}
        }
        for (Recipes.Assembly a : Recipes.ASSEMBLY) {
            List<List<ItemStack>> in = new ArrayList<>();
            for (Recipes.Req q : a.in()) {
                List<ItemStack> opts = new ArrayList<>();
                for (ItemStack o : q.ing().getItems()) opts.add(o.copyWithCount(q.count()));
                in.add(opts);
            }
            map.get(MachineType.ASSEMBLER).add(new R(in, List.of(a.out()), a.ticks() / 20 + " s"));
        }
        // ---------------- v9
        rebirth.tech.logic.Recipes9.init();
        for (MachineType m : new MachineType[]{MachineType.ROLLING_MILL, MachineType.WIRE_DRAWER, MachineType.REFINERY})
            for (var sr : rebirth.tech.logic.Recipes9.singles(m))
                map.get(m).add(new R(List.of(List.of(new ItemStack(sr.in(), sr.need()))), sr.out(), sr.node() == null ? null : "Recherche : " + nodeName(sr.node())));
        for (var c : rebirth.tech.logic.Recipes9.COMBOS) {
            List<List<ItemStack>> in = new ArrayList<>();
            for (Recipes.Req q : c.in()) {
                List<ItemStack> opts = new ArrayList<>();
                for (ItemStack o : q.ing().getItems()) opts.add(o.copyWithCount(q.count()));
                in.add(opts);
            }
            String note = (c.water() > 0 ? "Eau " + c.water() + " mB  " : "") + (c.node() == null ? "" : "Recherche : " + nodeName(c.node()));
            map.get(c.machine()).add(new R(in, List.of(c.out()), note.isBlank() ? null : note));
        }
        for (Item it : new Item[]{Items.WHEAT_SEEDS, Items.CARROT, Items.POTATO, Items.BEETROOT_SEEDS, Items.MELON_SEEDS, Items.PUMPKIN_SEEDS, Items.SUGAR_CANE, Items.OAK_SAPLING, Items.NETHER_WART})
            map.get(MachineType.GREENHOUSE).add(new R(List.of(List.of(new ItemStack(it)), List.of(new ItemStack(Items.BONE_MEAL))), List.of(), "La graine reste ; engrais = récolte x2"));
        map.get(MachineType.RECYCLER).add(new R(List.of(List.of(new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.PISTON))),
                List.of(new ItemStack(Items.IRON_INGOT, 6), new ItemStack(Items.DIAMOND, 2), new ItemStack(Items.COBBLESTONE, 3)), "Rend 75 % des ingrédients d'un objet fabriqué"));
        for (Cat c : CATS) reg.addRecipes(c.type, map.get(c.machine));
    }

    private static String nodeName(String id) {
        var n = rebirth.tech.Research.NODES.get(id);
        return n == null ? id : n.name();
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime r) { runtime = r; }

    /** ouvre JEI sur la categorie d'une machine (outil de captures) */
    public static void show(String machineId) {
        if (runtime == null) return;
        for (Cat c : CATS) if (c.machine.id.equals(machineId)) runtime.getRecipesGui().showTypes(List.of(c.type));
    }

    // ------------------------------------------------------------------ categorie generique
    static class Category implements IRecipeCategory<R> {
        private final Cat cat;
        private final IDrawable bg, icon;

        Category(Cat c, IGuiHelper gh) {
            this.cat = c;
            this.bg = gh.createBlankDrawable(150, 58);
            this.icon = gh.createDrawableIngredient(VanillaTypes.ITEM_STACK, new ItemStack(Reg.MACHINES.get(c.machine).get()));
        }

        @Override public RecipeType<R> getRecipeType() { return cat.type; }
        @Override public Component getTitle() { return Component.literal(cat.title); }
        @Override public IDrawable getBackground() { return bg; }
        @Override public IDrawable getIcon() { return icon; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder b, R r, IFocusGroup f) {
            int n = r.in().size();
            for (int i = 0; i < n; i++) {
                int x = n > 3 ? 4 + (i % 3) * 18 : 20 + i * 18 - (n - 1) * 9, y = n > 3 ? 4 + (i / 3) * 18 : 14;
                b.addSlot(RecipeIngredientRole.INPUT, x, y).addItemStacks(r.in().get(i));
            }
            for (int i = 0; i < r.out().size(); i++) b.addSlot(RecipeIngredientRole.OUTPUT, 96 + i * 18, 14).addItemStack(r.out().get(i));
        }

        @Override
        public void draw(R r, IRecipeSlotsView v, GuiGraphics g, double mx, double my) {
            var font = Minecraft.getInstance().font;
            // fleche + petit cadre aux couleurs de la machine
            int c = cat.machine.color | 0xFF000000;
            g.fill(70, 21, 88, 23, c);
            g.fill(86, 18, 88, 26, c);
            g.fill(88, 20, 90, 24, c);
            if (r.note() != null) g.drawString(font, r.note(), 2, 46, 0xFF606060, false);
        }
    }
}
