package rebirth.tech.server;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import rebirth.tech.RebirthTech;
import rebirth.tech.Reg;
import rebirth.tech.item.ElectricTools;
import rebirth.tech.item.Powered;

import java.util.*;

/** Outils electriques : foreuse 3x3 et tronconneuse. */
@Mod.EventBusSubscriber(modid = RebirthTech.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Gear {
    private static final UUID SPEED_ID = UUID.fromString("6b1c0f4e-4a77-4b1e-9e0c-2f7b0f1d5e01");
    private static final Set<UUID> BREAKING = new HashSet<>();

    private Gear() {}

    // ------------------------------------------------------------------ foreuse 3x3 et tronconneuse
    @SubscribeEvent
    public static void breakBlock(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || p.isShiftKeyDown() || BREAKING.contains(p.getUUID())) return;
        ItemStack tool = p.getMainHandItem();
        ServerLevel l = p.serverLevel();
        if (tool.is(Reg.ELECTRIC_DRILL.get())) {
            HitResult hr = p.pick(6, 0, false);
            if (!(hr instanceof BlockHitResult bh) || !bh.getBlockPos().equals(e.getPos())) return;
            Direction face = bh.getDirection();
            float hardness = e.getState().getDestroySpeed(l, e.getPos());
            BREAKING.add(p.getUUID());
            try {
                for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
                    if (a == 0 && b == 0) continue;
                    BlockPos q = switch (face.getAxis()) {
                        case X -> e.getPos().offset(0, a, b);
                        case Y -> e.getPos().offset(a, 0, b);
                        case Z -> e.getPos().offset(a, b, 0);
                    };
                    BlockState s = l.getBlockState(q);
                    float h = s.getDestroySpeed(l, q);
                    if (s.isAir() || h < 0 || h > hardness * 3 + 1 || !tool.isCorrectToolForDrops(s)) continue;
                    if (!p.isCreative() && Powered.get(tool) < ElectricTools.COST) break;
                    p.gameMode.destroyBlock(q);
                }
            } finally { BREAKING.remove(p.getUUID()); }
        } else if (tool.is(Reg.CHAINSAW.get()) && e.getState().is(BlockTags.LOGS)) {
            BREAKING.add(p.getUUID());
            try {
                Deque<BlockPos> q = new ArrayDeque<>();
                Set<BlockPos> seen = new HashSet<>();
                q.add(e.getPos()); seen.add(e.getPos());
                int broken = 0;
                while (!q.isEmpty() && broken < 192) {
                    BlockPos c = q.poll();
                    for (int dx = -1; dx <= 1; dx++) for (int dy = 0; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                        BlockPos n = c.offset(dx, dy, dz);
                        if (!seen.add(n) || !l.getBlockState(n).is(BlockTags.LOGS)) continue;
                        if (!p.isCreative() && Powered.get(tool) < ElectricTools.COST) return;
                        q.add(n);
                        p.gameMode.destroyBlock(n);
                        broken++;
                    }
                }
            } finally { BREAKING.remove(p.getUUID()); }
        }
    }
}
