package rebirth.tech.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.Tags;
import org.jetbrains.annotations.Nullable;
import rebirth.tech.Reg;

import java.util.List;

/** Modules, carte de liaison, piege a ame, ame capturee. */
public final class SimpleItems {
    private SimpleItems() {}

    public enum ModuleKind { SPEED, EFFICIENCY, YIELD }

    public static class Module extends Item {
        public final ModuleKind kind;
        public Module(ModuleKind kind, Properties p) { super(p); this.kind = kind; }
        @Override public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> tip, TooltipFlag f) {
            String t = switch (kind) {
                case SPEED -> "+25 % de vitesse par module (consomme +40 % d'énergie)";
                case EFFICIENCY -> "-12 % d'énergie consommée par module";
                case YIELD -> "+10 % de chance de produit double / +12 % de RF par module";
            };
            tip.add(Component.literal(t).withStyle(ChatFormatting.GRAY));
            tip.add(Component.literal("Jusqu'à 8 par emplacement, 3 emplacements par machine").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    public static class LinkCard extends Item {
        public LinkCard(Properties p) { super(p); }
        @Override public boolean isFoil(ItemStack s) { return s.hasTag() && s.getTag().contains("pos"); }
        @Override public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> tip, TooltipFlag f) {
            if (s.hasTag() && s.getTag().contains("pos")) {
                BlockPos p = BlockPos.of(s.getTag().getLong("pos"));
                tip.add(Component.literal("Mémorise : " + p.getX() + " " + p.getY() + " " + p.getZ()).withStyle(ChatFormatting.AQUA));
                tip.add(Component.literal("Clic droit sur un 2e téléporteur pour les relier").withStyle(ChatFormatting.GRAY));
            } else tip.add(Component.literal("Clic droit sur un téléporteur pour le mémoriser").withStyle(ChatFormatting.GRAY));
        }
    }

    public static class SoulTrap extends Item {
        public SoulTrap(Properties p) { super(p); }

        @Override
        public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
            if (!(target instanceof Mob) || target.getType().is(Tags.EntityTypes.BOSSES)) return InteractionResult.PASS;
            if (player.level().isClientSide) return InteractionResult.SUCCESS;
            ItemStack soul = new ItemStack(Reg.SOUL_CRYSTAL.get());
            soul.getOrCreateTag().putString("entity", BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString());
            if (!player.getAbilities().instabuild) stack.shrink(1);
            if (!player.getInventory().add(soul)) player.drop(soul, false);
            ServerLevel sl = (ServerLevel) player.level();
            sl.sendParticles(ParticleTypes.SOUL, target.getX(), target.getY() + target.getBbHeight() / 2, target.getZ(), 30, 0.3, 0.5, 0.3, 0.05);
            sl.playSound(null, target.blockPosition(), SoundEvents.SOUL_ESCAPE, SoundSource.PLAYERS, 1f, 0.8f);
            target.discard();
            return InteractionResult.CONSUME;
        }

        @Override public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> tip, TooltipFlag f) {
            tip.add(Component.literal("Clic droit sur un monstre pour capturer son âme").withStyle(ChatFormatting.GRAY));
        }
    }

    public static class Soul extends Item {
        public Soul(Properties p) { super(p); }

        public static EntityType<?> type(ItemStack s) {
            if (!s.hasTag()) return null;
            ResourceLocation id = ResourceLocation.tryParse(s.getTag().getString("entity"));
            return id == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        }

        @Override public boolean isFoil(ItemStack s) { return true; }

        @Override public Component getName(ItemStack s) {
            EntityType<?> t = type(s);
            return t == null ? super.getName(s) : Component.translatable("item.rebirthtech.soul_of", t.getDescription());
        }
    }
}
