package rebirth.plus.server;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import rebirth.plus.RebirthPlus;

/**
 * Potager soigne : l'arrosoir (terre humide) et l'engrais rendent les recoltes meilleures.
 * Recolte d'une culture mure : 1 etoile de base, +1 si arrosee, +1 si engraissee -> un bonus "de qualite" (★★, ★★★).
 */
public final class Garden {
    private Garden() {}

    private static CompoundTag g() { CompoundTag t = Logic.data().adventure.getCompound("garden"); Logic.data().adventure.put("garden", t); return t; }

    private static String key(ServerLevel l, BlockPos p) { return l.dimension().location().getPath() + "," + p.getX() + "," + p.getY() + "," + p.getZ(); }

    private static void mark(ServerLevel l, BlockPos crop, String flag) {
        CompoundTag t = g();
        if (t.size() > 20000) t.getAllKeys().stream().limit(5000).toList().forEach(t::remove);
        String k = key(l, crop);
        CompoundTag c = t.getCompound(k);
        c.putBoolean(flag, true);
        t.put(k, c);
        Logic.dirty();
    }

    /** clic droit avec l'arrosoir ou l'engrais */
    static void rightClick(ServerPlayer p, PlayerInteractEvent.RightClickBlock e) {
        ItemStack s = e.getItemStack();
        ServerLevel l = p.serverLevel();
        BlockPos pos = e.getPos();
        BlockState st = l.getBlockState(pos);
        if (s.is(RebirthPlus.WATERING_CAN.get())) {
            // arrose une zone de 3x3 (terre labouree ou cultures)
            int n = 0;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                BlockPos q = pos.offset(dx, 0, dz);
                BlockPos soil = l.getBlockState(q).getBlock() instanceof CropBlock ? q.below() : q;
                BlockState ss = l.getBlockState(soil);
                if (ss.getBlock() instanceof FarmBlock) {
                    l.setBlock(soil, ss.setValue(FarmBlock.MOISTURE, 7), 2);
                    if (l.getBlockState(soil.above()).getBlock() instanceof CropBlock) mark(l, soil.above(), "w");
                    l.sendParticles(ParticleTypes.SPLASH, soil.getX() + 0.5, soil.getY() + 1.1, soil.getZ() + 0.5, 8, 0.3, 0.1, 0.3, 0.1);
                    n++;
                }
            }
            if (n > 0) { l.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 0.5f, 1.6f); e.setCanceled(true); }
        } else if (s.is(RebirthPlus.FERTILIZER.get()) && st.getBlock() instanceof CropBlock crop) {
            mark(l, pos, "f");
            if (!crop.isMaxAge(st)) crop.performBonemeal(l, l.random, pos, st);
            l.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0);
            if (!p.isCreative()) s.shrink(1);
            e.setCanceled(true);
        }
    }

    /** une culture mure vient d'etre recoltee : bonus de qualite */
    public static void harvest(ServerPlayer p, BlockPos pos, BlockState st) {
        if (!(st.getBlock() instanceof CropBlock crop) || !crop.isMaxAge(st)) return;
        ServerLevel l = p.serverLevel();
        String k = key(l, pos);
        CompoundTag c = g().getCompound(k);
        g().remove(k);
        int stars = 1 + (c.getBoolean("w") ? 1 : 0) + (c.getBoolean("f") ? 1 : 0);
        // v9 : serre (arbre Nature) : ★★★ des qu'elle est arrosee OU engraissee
        if (stars == 2 && rebirth.plus.skill.Skills.on(p, "nature", "serre")) stars = 3;
        if (stars < 2) return;
        ItemStack food = new ItemStack(crop.getCloneItemStack(l, pos, st).getItem() == net.minecraft.world.item.Items.WHEAT_SEEDS ? net.minecraft.world.item.Items.WHEAT : crop.getCloneItemStack(l, pos, st).getItem(), stars - 1);
        quality(food, stars);
        if (!p.getInventory().add(food)) p.drop(food, false);
        Logic.pd(p).jobs.putInt("harvest" + stars, Logic.pd(p).jobs.getInt("harvest" + stars) + 1);
        if (stars == 3) {
            Nature.gain(p, 2, "Récolte ★★★");
            p.displayClientMessage(Component.literal("★★★ Récolte parfaite !").withStyle(ChatFormatting.GOLD), true);
        }
    }

    /** marque un objet comme recolte de qualite (1 a 3 etoiles) */
    public static void quality(ItemStack s, int stars) {
        s.getOrCreateTag().putInt("rbq", stars);
        s.setHoverName(Component.literal("★".repeat(stars) + " ").withStyle(ChatFormatting.GOLD).append(s.getItem().getDescription().copy().withStyle(ChatFormatting.WHITE)).withStyle(s1 -> s1.withItalic(false)));
    }

    /** manger un aliment de qualite : un peu plus rassasiant */
    public static void eaten(ServerPlayer p, ItemStack s) {
        if (!s.hasTag() || !s.getTag().contains("rbq")) return;
        int q = s.getTag().getInt("rbq");
        p.getFoodData().eat(q, 0.3f * q);
        if (q >= 3) p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 100, 0));
    }
}
