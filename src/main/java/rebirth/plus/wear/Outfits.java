package rebirth.plus.wear;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.DyeableArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

import java.util.List;

/** v4 : tenues de deco teignables (aucune protection, aucun bonus). A porter seules ou dans les emplacements Cosmetic Armor. */
public final class Outfits {
    private Outfits() {}

    public record Mat(String name) implements ArmorMaterial {
        public int getDurabilityForType(ArmorItem.Type t) { return 0; }
        public int getDefenseForType(ArmorItem.Type t) { return 0; }
        public int getEnchantmentValue() { return 0; }
        public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_LEATHER; }
        public Ingredient getRepairIngredient() { return Ingredient.EMPTY; }
        public String getName() { return "rebirthplus:" + name; }
        public float getToughness() { return 0; }
        public float getKnockbackResistance() { return 0; }
    }

    public static final Mat CASUAL = new Mat("tenue_casual");
    public static final Mat CHIC = new Mat("tenue_chic");
    public static final Mat SPORT = new Mat("tenue_sport");

    public static class Piece extends DyeableArmorItem {
        final int def;
        public Piece(Mat m, ArmorItem.Type t, int def) { super(m, t, new Item.Properties().stacksTo(1)); this.def = def; }
        @Override public int getColor(ItemStack s) {
            var tag = s.getTagElement("display");
            return tag != null && tag.contains("color", 99) ? tag.getInt("color") : def;
        }
        @Override public boolean isDamageable(ItemStack s) { return false; }
        @Override public void appendHoverText(ItemStack s, Level l, List<Component> tip, TooltipFlag f) {
            tip.add(Component.literal("Tenue de déco — aucune protection").withStyle(ChatFormatting.GRAY));
            tip.add(Component.literal("Teins-la avec des colorants (table de craft)").withStyle(ChatFormatting.DARK_AQUA));
        }
    }
}
