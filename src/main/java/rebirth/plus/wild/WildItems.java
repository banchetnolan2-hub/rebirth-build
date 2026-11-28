package rebirth.plus.wild;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import rebirth.plus.Wild;
import rebirth.plus.server.Fishing;
import rebirth.plus.server.Logic;
import rebirth.plus.server.Nature;

import javax.annotation.Nullable;
import java.util.List;

/** Objets de l'exploration et de la nature. */
public final class WildItems {
    private WildItems() {}

    /** objet simple avec une ligne d'aide */
    public static class Info extends Item {
        private final String tip;
        public Info(Properties p, String tip) { super(p); this.tip = tip; }
        @Override
        public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> t, TooltipFlag f) { t.add(Component.literal(tip).withStyle(ChatFormatting.GRAY)); }
    }

    /** jumelles : comme la longue-vue, avec un zoom bien plus fort (gere cote client) */
    public static class Binoculars extends Info {
        public Binoculars(Properties p) { super(p, "Maintiens clic droit pour zoomer"); }
        @Override public int getUseDuration(ItemStack s) { return 1200; }
        @Override public UseAnim getUseAnimation(ItemStack s) { return UseAnim.SPYGLASS; }
        @Override
        public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
            p.playSound(SoundEvents.SPYGLASS_USE, 1f, 1f);
            return ItemUtils.startUsingInstantly(l, p, h);
        }
        @Override public void releaseUsing(ItemStack s, Level l, LivingEntity e, int t) { e.playSound(SoundEvents.SPYGLASS_STOP_USING, 1f, 1f); }
    }

    /** boussole de la maison : direction et distance du lit + repere GPS */
    public static class HomeCompass extends Info {
        public HomeCompass(Properties p) { super(p, "Clic droit : où est ma maison ?"); }
        @Override
        public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
            if (p instanceof ServerPlayer sp) {
                BlockPos home = sp.getRespawnPosition();
                if (home == null || sp.getRespawnDimension() != l.dimension()) {
                    sp.displayClientMessage(Component.literal("Pas de maison dans ce monde : dors dans un lit pour la définir").withStyle(ChatFormatting.YELLOW), true);
                } else {
                    double dx = home.getX() + 0.5 - sp.getX(), dz = home.getZ() + 0.5 - sp.getZ();
                    sp.displayClientMessage(Component.literal("⌂ Maison : " + Math.round(Math.hypot(dx, dz)) + " blocs " + rebirth.plus.server.ExploreBridge.dir(dx, dz)).withStyle(ChatFormatting.AQUA), true);
                    var t = new net.minecraft.nbt.CompoundTag();
                    t.putString("name", "Maison"); t.putInt("x", home.getX()); t.putInt("z", home.getZ());
                    rebirth.plus.net.Net.to(sp, new rebirth.plus.net.Net.Sync("waypoint", t));
                }
                sp.getCooldowns().addCooldown(this, 40);
            }
            return InteractionResultHolder.sidedSuccess(p.getItemInHand(h), l.isClientSide);
        }
    }

    /** carnet de naturaliste : clic droit sur une plante */
    public static class Notebook extends Info {
        public Notebook(Properties p) { super(p, "Clic droit sur une plante : herbier"); }
        @Override
        public InteractionResult useOn(UseOnContext c) {
            if (c.getPlayer() instanceof ServerPlayer sp) Nature.herb(sp, c.getClickedPos(), c.getLevel().getBlockState(c.getClickedPos()));
            return InteractionResult.sidedSuccess(c.getLevel().isClientSide);
        }
    }

    /** sifflet : fait venir tes animaux apprivoises (meme dimension, 128 blocs) */
    public static class Whistle extends Info {
        public Whistle(Properties p) { super(p, "Clic droit : tes animaux arrivent"); }
        @Override
        public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
            l.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.PLAYERS, 1.2f, 1.8f);
            if (!l.isClientSide) {
                int n = 0;
                for (TamableAnimal a : l.getEntitiesOfClass(TamableAnimal.class, p.getBoundingBox().inflate(128), a -> p.getUUID().equals(a.getOwnerUUID()) && !a.isOrderedToSit())) {
                    a.teleportTo(p.getX() + (l.random.nextDouble() - 0.5) * 2, p.getY(), p.getZ() + (l.random.nextDouble() - 0.5) * 2);
                    n++;
                }
                p.displayClientMessage(Component.literal(n == 0 ? "Aucun animal ne t'a entendu" : n + " animal(aux) arrive(nt) !").withStyle(ChatFormatting.GREEN), true);
                p.getCooldowns().addCooldown(this, 60);
            }
            return InteractionResultHolder.sidedSuccess(p.getItemInHand(h), l.isClientSide);
        }
    }

    /** collier colore : change la couleur du collier de ton chien ou chat */
    public static class Collar extends Info {
        public Collar(Properties p) { super(p, "Clic droit sur ton chien ou ton chat"); }
        @Override
        public InteractionResult interactLivingEntity(ItemStack s, Player p, LivingEntity e, InteractionHand h) {
            if (!(e instanceof TamableAnimal t) || !p.getUUID().equals(t.getOwnerUUID())) return InteractionResult.PASS;
            if (!p.level().isClientSide) {
                if (e instanceof Wolf w) w.setCollarColor(DyeColor.byId((w.getCollarColor().getId() + 1) % 16));
                else if (e instanceof Cat c) c.setCollarColor(DyeColor.byId((c.getCollarColor().getId() + 1) % 16));
                else return InteractionResult.PASS;
                p.level().playSound(null, e.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.PLAYERS, 1f, 1.3f);
            }
            return InteractionResult.sidedSuccess(p.level().isClientSide);
        }
    }

    /** cannes de la nouvelle peche */
    public static class Rod extends FishingRodItem {
        private final String tip;
        public Rod(Properties p, String tip) { super(p); this.tip = tip; }
        @Override
        public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> t, TooltipFlag f) { t.add(Component.literal(tip).withStyle(ChatFormatting.AQUA)); }
    }

    /** poisson : mangeable, avec sa taille */
    public static class FishItem extends Item {
        public final Wild.Fish fish;
        public FishItem(Properties p, Wild.Fish f) { super(p); this.fish = f; }

        @Override
        public Component getName(ItemStack s) {
            Component n = super.getName(s);
            if (s.hasTag() && s.getTag().getInt("size") > 0) return Component.literal(n.getString() + " (" + Fishing.size(s.getTag().getInt("size")) + ")");
            return n;
        }

        @Override
        public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> t, TooltipFlag f) {
            t.add(Component.literal(Wild.RARITY[fish.rarity()]).withStyle(Style(fish.rarity())));
            if (s.hasTag() && !s.getTag().getString("by").isEmpty()) t.add(Component.literal("Pêché par " + s.getTag().getString("by")).withStyle(ChatFormatting.DARK_GRAY));
        }

        private static ChatFormatting Style(int r) {
            return switch (r) { case 1 -> ChatFormatting.GREEN; case 2 -> ChatFormatting.BLUE; case 3 -> ChatFormatting.LIGHT_PURPLE; case 4 -> ChatFormatting.GOLD; default -> ChatFormatting.GRAY; };
        }
    }
}
