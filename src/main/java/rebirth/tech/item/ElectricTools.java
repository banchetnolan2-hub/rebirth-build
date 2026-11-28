package rebirth.tech.item;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import net.minecraftforge.common.TierSortingRegistry;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Foreuse electrique (pioche + pelle, mine en 3x3) et tronconneuse (abat l'arbre entier). */
public final class ElectricTools {
    public static final int COST = 60;

    private ElectricTools() {}

    public static class Drill extends PickaxeItem implements Powered {
        public Drill(Properties p) { super(TechTiers.ELECTRIC, 2, -2.6f, p); }
        @Override public int capacity() { return 600_000; }
        private static boolean mineable(BlockState s) { return s.is(BlockTags.MINEABLE_WITH_PICKAXE) || s.is(BlockTags.MINEABLE_WITH_SHOVEL); }
        @Override public float getDestroySpeed(ItemStack st, BlockState s) { return Powered.get(st) >= COST && mineable(s) ? 18f : 1f; }
        @Override public boolean isCorrectToolForDrops(ItemStack st, BlockState s) { return mineable(s) && TierSortingRegistry.isCorrectTierForDrops(TechTiers.ELECTRIC, s); }
        @Override public boolean mineBlock(ItemStack st, Level l, BlockState s, BlockPos p, LivingEntity e) {
            if (!l.isClientSide && !(e instanceof Player pl && pl.isCreative())) Powered.use(st, COST);
            return true;
        }
        @Override public boolean hurtEnemy(ItemStack st, LivingEntity t, LivingEntity a) { return true; }
        @Override public boolean isBarVisible(ItemStack s) { return true; }
        @Override public int getBarWidth(ItemStack s) { return Powered.barWidth(s); }
        @Override public int getBarColor(ItemStack s) { return Powered.barColor(s); }
        @Override public ICapabilityProvider initCapabilities(ItemStack s, @Nullable CompoundTag nbt) { return Powered.provider(s, nbt); }
        @Override public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> tip, TooltipFlag f) {
            Powered.tooltip(s, tip);
            tip.add(Component.literal("Mine en 3×3 (accroupi : 1 bloc)").withStyle(ChatFormatting.GRAY));
        }
    }

    public static class Chainsaw extends AxeItem implements Powered {
        public Chainsaw(Properties p) { super(TechTiers.ELECTRIC, 6f, -3.0f, p); }
        @Override public int capacity() { return 600_000; }
        @Override public float getDestroySpeed(ItemStack st, BlockState s) { return Powered.get(st) >= COST && s.is(BlockTags.MINEABLE_WITH_AXE) ? 18f : 1f; }
        @Override public boolean mineBlock(ItemStack st, Level l, BlockState s, BlockPos p, LivingEntity e) {
            if (!l.isClientSide && !(e instanceof Player pl && pl.isCreative())) Powered.use(st, COST);
            return true;
        }
        @Override public boolean hurtEnemy(ItemStack st, LivingEntity t, LivingEntity a) { return true; }
        @Override public boolean isBarVisible(ItemStack s) { return true; }
        @Override public int getBarWidth(ItemStack s) { return Powered.barWidth(s); }
        @Override public int getBarColor(ItemStack s) { return Powered.barColor(s); }
        @Override public ICapabilityProvider initCapabilities(ItemStack s, @Nullable CompoundTag nbt) { return Powered.provider(s, nbt); }
        @Override public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> tip, TooltipFlag f) {
            Powered.tooltip(s, tip);
            tip.add(Component.literal("Abat l'arbre entier (accroupi : 1 bloc)").withStyle(ChatFormatting.GRAY));
        }
    }
}
