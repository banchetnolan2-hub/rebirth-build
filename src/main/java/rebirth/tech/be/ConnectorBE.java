package rebirth.tech.be;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import rebirth.tech.Reg;
import rebirth.tech.block.ConnectorBlock;

import java.util.ArrayList;
import java.util.List;

/**
 * Connecteur de cable aerien : recoit l'energie du bloc sur lequel il est pose, la partage avec les connecteurs relies
 * (16 blocs max) et la donne au bloc sur lequel ceux-ci sont poses. Haute tension : toucher le fil pique !
 */
public class ConnectorBE extends BlockEntity {
    public static final int RATE = 20_000, RANGE = 16;
    private final Energy buffer = new Energy(RATE * 2, this::setChanged);
    private final LazyOptional<IEnergyStorage> cap = LazyOptional.of(() -> buffer.view(RATE, RATE));
    public final List<BlockPos> links = new ArrayList<>();
    private int timer;

    public ConnectorBE(BlockPos pos, BlockState s) { super(Reg.CONNECTOR_BE.get(), pos, s); }

    public Direction mount() { return getBlockState().getValue(ConnectorBlock.FACING).getOpposite(); }

    /** point d'attache du fil (au bout de l'isolateur) */
    public Vec3 tip() {
        Direction f = getBlockState().getValue(ConnectorBlock.FACING);
        return Vec3.atCenterOf(worldPosition).add(f.getStepX() * 0.15, f.getStepY() * 0.15, f.getStepZ() * 0.15);
    }

    public boolean link(BlockPos other) {
        if (other.equals(worldPosition) || links.contains(other) || links.size() >= 6) return false;
        links.add(other);
        changed();
        return true;
    }

    public void unlink(BlockPos other) { if (links.remove(other)) changed(); }

    public void unlinkAll() {
        if (level == null) return;
        for (BlockPos p : new ArrayList<>(links)) if (level.getBlockEntity(p) instanceof ConnectorBE o) o.unlink(worldPosition);
        links.clear();
    }

    private void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel sl)) return;
        timer++;
        Direction m = mount();
        // 1) prendre l'energie du bloc support (generateur, batterie, cable...)
        BlockEntity src = level.getBlockEntity(worldPosition.relative(m));
        if (src != null && !(src instanceof ConnectorBE)) src.getCapability(ForgeCapabilities.ENERGY, m.getOpposite()).ifPresent(c -> {
            if (c.canExtract() && buffer.space() > 0) buffer.add(c.extractEnergy(Math.min(RATE, buffer.space()), false));
        });
        // 2) equilibrer avec les connecteurs relies
        for (BlockPos p : links) {
            if (!level.isLoaded(p) || !(level.getBlockEntity(p) instanceof ConnectorBE o)) continue;
            int diff = buffer.stored() - o.buffer.stored();
            if (diff > 1) buffer.extractEnergy(o.buffer.add(Math.min(diff / 2, RATE)), false);
        }
        // 3) donner au bloc support s'il en veut (machine, batterie...)
        if (src != null && !(src instanceof ConnectorBE) && buffer.stored() > 0) src.getCapability(ForgeCapabilities.ENERGY, m.getOpposite()).ifPresent(c -> {
            if (c.canReceive()) buffer.extractEnergy(c.receiveEnergy(Math.min(buffer.stored(), RATE), false), false);
        });
        // 4) le fil sous tension pique (2 fois par seconde)
        if (timer % 10 == 0 && buffer.stored() > 0) for (BlockPos p : links) {
            if (p.asLong() < worldPosition.asLong() || !(level.getBlockEntity(p) instanceof ConnectorBE o)) continue;
            Vec3 a = tip(), b = o.tip();
            AABB box = new AABB(a, b).inflate(1);
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, box)) {
                Vec3 c = e.position().add(0, e.getBbHeight() / 2, 0);
                if (distToWire(c, a, b) < e.getBbWidth() / 2 + 0.25) {
                    e.hurt(sl.damageSources().lightningBolt(), 1f);
                    sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 12, 0.2, 0.3, 0.2, 0.15);
                    sl.playSound(null, e.blockPosition(), SoundEvents.BEEHIVE_SHEAR, SoundSource.BLOCKS, 0.6f, 2f);
                }
            }
        }
    }

    /** distance du point au fil (on suit la courbe qui pend, en 8 morceaux) */
    public static double distToWire(Vec3 p, Vec3 a, Vec3 b) {
        double best = 1e9;
        Vec3 prev = a;
        for (int i = 1; i <= 8; i++) {
            Vec3 q = sag(a, b, i / 8.0);
            Vec3 d = q.subtract(prev);
            double t = Math.max(0, Math.min(1, p.subtract(prev).dot(d) / Math.max(1e-6, d.lengthSqr())));
            best = Math.min(best, prev.add(d.scale(t)).distanceTo(p));
            prev = q;
        }
        return best;
    }

    /** point du fil a t (0..1) : il pend un peu au milieu */
    public static Vec3 sag(Vec3 a, Vec3 b, double t) {
        double len = a.distanceTo(b);
        return new Vec3(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t - Math.sin(t * Math.PI) * len * 0.08, a.z + (b.z - a.z) * t);
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> c, @Nullable Direction side) {
        return c == ForgeCapabilities.ENERGY ? cap.cast() : super.getCapability(c, side);
    }

    @Override public void invalidateCaps() { super.invalidateCaps(); cap.invalidate(); }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putInt("e", buffer.stored());
        t.put("links", new LongArrayTag(links.stream().mapToLong(BlockPos::asLong).toArray()));
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        buffer.set(t.getInt("e"));
        links.clear();
        for (long l : t.getLongArray("links")) links.add(BlockPos.of(l));
    }

    @Override public CompoundTag getUpdateTag() { CompoundTag t = new CompoundTag(); t.put("links", new LongArrayTag(links.stream().mapToLong(BlockPos::asLong).toArray())); return t; }

    @Override public void handleUpdateTag(CompoundTag t) { links.clear(); for (long l : t.getLongArray("links")) links.add(BlockPos.of(l)); }

    @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override public AABB getRenderBoundingBox() { return new AABB(worldPosition).inflate(RANGE); }
}
