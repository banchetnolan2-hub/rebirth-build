package rebirth.tech.item;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;

/** Materiaux "electriques" : jamais uses (l'energie remplace la durabilite). */
public final class TechTiers {
    private TechTiers() {}

    public static final Tier ELECTRIC = new Tier() {
        @Override public int getUses() { return 0; }
        @Override public float getSpeed() { return 16f; }
        @Override public float getAttackDamageBonus() { return 4f; }
        @Override public int getLevel() { return 4; }
        @Override public int getEnchantmentValue() { return 15; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.EMPTY; }
    };
}
