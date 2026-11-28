package rebirth.plus.server.ev;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Ile 12 : le Roi Dechu, boss final en 3 phases. */
final class Boss extends Game {
    static final AABB ARENA = new AABB(-11291, 881, -11291, -11236, 903, -11236);
    static final int[][] ADDS = {{-11264, -11280}, {-11248, -11264}, {-11280, -11264}, {-11264, -11251}};
    WitherSkeleton boss;
    int phase;
    final ServerBossEvent bar = new ServerBossEvent(Component.literal("☠ Le Roi Déchu"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);

    Boss() { super(12, 106, new int[][]{{-11276, 872, -11276}, {-11276, 868, -11276}}); }

    @Override public List<Opt> opts() {
        return List.of(Opt.pick("diff", "Difficulté", 1, DIFF), Opt.pick("kit", "Kit de départ", 4, KITS));
    }

    @Override public String how() { return "Battez le Roi Déchu, tous ensemble !"; }

    void gate(boolean closed) {
        Ev.fill(-11266, 882, -11237, -11262, 885, -11236, closed ? Blocks.IRON_BARS.defaultBlockState().setValue(IronBarsBlock.EAST, true).setValue(IronBarsBlock.WEST, true) : Blocks.AIR.defaultBlockState());
    }

    void clearMobs() { for (Entity e : level().getEntities((Entity) null, ARENA, e -> e instanceof Mob)) e.discard(); }

    @Override protected void prepare(List<ServerPlayer> ps) {
        clearMobs();
        phase = 1;
        int i = 0;
        for (ServerPlayer p : ps) { Ev.tp(p, -11264.5 + (i % 7) - 3, 882, -11242.5, 180); i++; }
        gate(true);
        boss = new WitherSkeleton(EntityType.WITHER_SKELETON, level());
        boss.moveTo(-11263.5, 882, -11263.5, 0, 0);
        boss.setCustomName(Component.literal("Le Roi Déchu").withStyle(s -> s.withColor(0xAA0000).withBold(true)));
        boss.setCustomNameVisible(true);
        boss.setPersistenceRequired();
        boss.addTag("rb_boss");
        boss.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
        boss.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
        boss.setDropChance(EquipmentSlot.MAINHAND, 0); boss.setDropChance(EquipmentSlot.HEAD, 0);
        double hp = Math.min(1000, ps.size() * 150 + 250) * new double[]{0.6, 1.0, 1.6}[opt("diff")];
        boss.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
        boss.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.8);
        boss.setHealth((float) hp);
        boss.setNoAi(true);
        level().addFreshEntity(boss);
        bar.removeAllPlayers();
        for (ServerPlayer p : ps) bar.addPlayer(p);
        bar.setProgress(1f);
    }

    @Override protected void go(List<ServerPlayer> ps) {
        if (boss != null) boss.setNoAi(false);
        if (boss != null) { var lb = EntityType.LIGHTNING_BOLT.create(level()); if (lb != null) { lb.moveTo(boss.getX(), boss.getY(), boss.getZ() + 5); lb.setVisualOnly(true); level().addFreshEntity(lb); } }
    }

    void adds(EntityType<?>... types) {
        int n = opt("diff") == 0 ? 1 : opt("diff") == 2 ? 3 : 2;
        int i = 0;
        for (EntityType<?> ty : types) for (int k = 0; k < Math.max(1, n / 2 + (k == 0 ? 1 : 0)); k++) {
            int[] s = ADDS[i++ % ADDS.length];
            Entity e = ty.create(level());
            if (!(e instanceof Mob m)) continue;
            m.moveTo(s[0] + 0.5, 882, s[1] + 0.5, 0, 0);
            m.finalizeSpawn(level(), level().getCurrentDifficultyAt(new BlockPos(s[0], 882, s[1])), MobSpawnType.COMMAND, null, null);
            m.setPersistenceRequired();
            level().addFreshEntity(m);
        }
    }

    @Override protected void tick(List<ServerPlayer> ps) {
        for (ServerPlayer p : ps) if (!ARENA.contains(p.position())) eliminate(p, "Sorti de l'arène");
        if (boss == null || !boss.isAlive()) {
            List<ServerPlayer> w = live();
            for (ServerPlayer p : w) { p.getInventory().add(new ItemStack(Items.EXPERIENCE_BOTTLE, 16)); p.getInventory().add(new ItemStack(Items.DIAMOND, 4)); Ev.addPoints(p, 2); }
            finish(w, w.isEmpty() ? "Tout le monde" : null);
            return;
        }
        if (in.isEmpty()) { finish(List.of(), "Le Roi Déchu"); return; }
        if (!ARENA.contains(boss.position())) boss.teleportTo(-11263.5, 882, -11263.5);
        float frac = boss.getHealth() / boss.getMaxHealth();
        bar.setProgress(Math.max(0, Math.min(1, frac)));
        if (phase == 1 && frac <= 0.66f) {
            phase = 2;
            Ev.title(live(), "PHASE 2", "Le Roi appelle sa garde !", 0xFF5555);
            adds(EntityType.SKELETON, EntityType.VINDICATOR);
        }
        if (phase == 2 && frac <= 0.33f) {
            phase = 3;
            Ev.title(live(), "PHASE 3", "Le Roi entre dans une rage folle !", 0xAA0000);
            boss.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 99999, 1, false, false));
            boss.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 99999, 0, false, false));
            adds(EntityType.BLAZE, EntityType.WITHER_SKELETON);
        }
        if (t % 160 == 0 && phase >= 2) {
            // onde de choc : repousse tout le monde
            for (ServerPlayer p : ps) {
                Vec3 d = p.position().subtract(boss.position());
                if (d.lengthSqr() < 64) { Vec3 v = d.normalize().scale(1.6); p.setDeltaMovement(v.x, 0.6, v.z); p.hurtMarked = true; }
            }
            Ev.sound(ps, "minecraft:entity.wither.break_block", 0.8f);
        }
        if (t % 200 == 100 && phase == 3 && !ps.isEmpty()) {
            ServerPlayer target = ps.get(level().random.nextInt(ps.size()));
            var lb = EntityType.LIGHTNING_BOLT.create(level());
            if (lb != null) { lb.moveTo(target.getX(), target.getY(), target.getZ()); level().addFreshEntity(lb); }
        }
    }

    @Override protected void died(ServerPlayer p) { eliminate(p, "Vaincu par le Roi"); bar.removePlayer(p); }

    @Override protected void cleanup() {
        clearMobs();
        if (boss != null) boss.discard();
        for (Entity e : level().getEntities(EntityType.WITHER_SKELETON, e -> e.getTags().contains("rb_boss"))) e.discard();
        boss = null;
        bar.removeAllPlayers();
        gate(false);
    }

    @Override public List<String[]> board() {
        List<String[]> r = new ArrayList<>();
        if (boss != null && boss.isAlive()) r.add(new String[]{"Le Roi Déchu", Math.round(boss.getHealth()) + " PV (phase " + phase + ")"});
        for (UUID u : names.keySet()) r.add(new String[]{names.get(u), in.contains(u) ? "en vie" : "vaincu"});
        return r;
    }

    @Override protected String[] hud(ServerPlayer p) {
        int hp = boss == null ? 0 : Math.round(boss.getHealth());
        return new String[]{"☠ Le Roi Déchu : " + hp + " PV  •  phase " + phase + "/3", "Encore debout : " + in.size() + " / " + names.size()};
    }
}
