package rebirth.plus.server.ev;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

import java.util.*;

/** Ile 10 : Tir a l'arc. Des cibles apparaissent au hasard ; 1 point, 3 en plein centre. */
final class Tir extends Game {
    static final List<BlockPos> SLOTS = new ArrayList<>();
    static {
        for (int y : new int[]{883, 887, 891, 895}) for (int x = -11278; x <= -11250; x += 4) SLOTS.add(new BlockPos(x, y, 11238));
    }
    final List<BlockPos> on = new ArrayList<>();
    final Set<BlockPos> hit = new HashSet<>();

    Tir() { super(10, 94, new int[][]{{-11276, 872, 11252}, {-11276, 868, 11252}}); }

    @Override public List<Opt> opts() {
        return List.of(Opt.num("sec", "Durée (secondes)", 30, 300, 30, 60),
                Opt.num("targets", "Cibles en même temps", 1, 8, 1, 4),
                Opt.pick("speed", "Les cibles changent", 1, "Lentement", "Normal", "Vite"));
    }

    @Override public String how() { return "Touche un maximum de cibles ! 1 point, 3 en plein centre"; }
    @Override protected int timeLimit() { return opt("sec") * 20; }
    int period() { return new int[]{60, 40, 24}[opt("speed")]; }

    @Override protected void prepare(List<ServerPlayer> ps) {
        reset();
        int i = 0;
        for (ServerPlayer p : ps) {
            Ev.tp(p, -11269.5 + (i % 12), 882, 11278.5 + (i / 12), 180);
            i++;
            ItemStack bow = Ev.named(Items.BOW, "Arc de compétition", 1);
            bow.enchant(Enchantments.INFINITY_ARROWS, 1);
            Ev.give(p, bow);
            Ev.give(p, new ItemStack(Items.ARROW));
            score.put(p.getUUID(), 0);
        }
    }

    void reset() {
        for (BlockPos b : SLOTS) level().setBlock(b, Blocks.WHITE_WOOL.defaultBlockState(), 3);
        on.clear(); hit.clear();
    }

    @Override protected void tick(List<ServerPlayer> ps) {
        if (t % period() == 1) {
            for (BlockPos b : on) level().setBlock(b, Blocks.WHITE_WOOL.defaultBlockState(), 3);
            on.clear(); hit.clear();
            if (timeLimit() - t > 20) {
                List<BlockPos> l = new ArrayList<>(SLOTS);
                Collections.shuffle(l);
                for (int i = 0; i < opt("targets"); i++) { on.add(l.get(i)); level().setBlock(l.get(i), Blocks.TARGET.defaultBlockState(), 3); }
            }
        }
        for (BlockPos b : on) {
            if (hit.contains(b) || !level().getBlockState(b).is(Blocks.TARGET)) continue;
            int pow = level().getBlockState(b).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWER);
            if (pow <= 0) continue;
            AbstractArrow arrow = null;
            double best = 9;
            for (Entity e : level().getEntities((Entity) null, new AABB(b).inflate(3), e -> e instanceof AbstractArrow)) {
                double d = e.distanceToSqr(b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5);
                if (d < best) { best = d; arrow = (AbstractArrow) e; }
            }
            if (arrow != null && arrow.getOwner() instanceof ServerPlayer sp && in.contains(sp.getUUID())) {
                hit.add(b);
                int pts = pow >= 13 ? 3 : 1;
                score.merge(sp.getUUID(), pts, Integer::sum);
                Ev.sound(List.of(sp), "minecraft:entity.arrow.hit_player", pts == 3 ? 2f : 1.4f);
                level().setBlock(b, Blocks.LIME_WOOL.defaultBlockState(), 3);
            }
        }
        if (t % 20 == 0) for (Entity e : level().getEntities((Entity) null, new AABB(-11304, 875, 11224, -11224, 920, 11304), e -> e instanceof AbstractArrow && e.getDeltaMovement().lengthSqr() < 0.0004 && e.tickCount > 20)) e.discard();
    }

    @Override protected void cleanup() { reset(); for (ServerPlayer p : live()) Ev.tp(p, -11263.5, 882, 11284.5, 180); }

    @Override protected String[] hud(ServerPlayer p) {
        int me = score.getOrDefault(p.getUUID(), 0), place = 1;
        for (var e : score.entrySet()) if (e.getValue() > me) place++;
        return new String[]{"🎯 Tes points : " + me, "Classement : " + place + (place == 1 ? "er" : "e") + " / " + names.size()};
    }
}
