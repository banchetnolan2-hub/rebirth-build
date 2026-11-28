package rebirth.tech.be;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import rebirth.tech.Reg;
import rebirth.tech.block.CableBlock;

/** Cable : petit tampon qui alimente les machines voisines et s'equilibre avec les cables voisins. */
public class CableBE extends BlockEntity {
    private final int rate;
    private final Energy buffer;
    private final LazyOptional<IEnergyStorage> cap;

    public CableBE(BlockPos pos, BlockState state) {
        super(Reg.CABLE_BE.get(), pos, state);
        rate = state.getBlock() instanceof CableBlock c ? c.throughput : 1000;
        buffer = new Energy(rate * 2, this::setChanged);
        IEnergyStorage view = buffer.view(rate, 0);
        cap = LazyOptional.of(() -> view);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CableBE be) { be.tick(level); }

    private void tick(Level level) {
        if (buffer.stored() <= 0) return;
        // 1) machines et appareils voisins
        for (Direction d : Direction.values()) {
            if (buffer.stored() <= 0) return;
            BlockEntity n = level.getBlockEntity(worldPosition.relative(d));
            if (n == null || n instanceof CableBE) continue;
            n.getCapability(ForgeCapabilities.ENERGY, d.getOpposite()).ifPresent(c -> {
                if (!c.canReceive()) return;
                int sent = c.receiveEnergy(Math.min(buffer.stored(), rate), false);
                if (sent > 0) buffer.extractEnergy(sent, false);
            });
        }
        // 2) equilibrage avec les cables voisins
        for (Direction d : Direction.values()) {
            if (level.getBlockEntity(worldPosition.relative(d)) instanceof CableBE o) {
                int diff = buffer.stored() - o.buffer.stored();
                if (diff > 1) {
                    int move = Math.min(diff / 2, Math.min(rate, o.rate));
                    move = o.buffer.add(move);
                    buffer.extractEnergy(move, false);
                }
            }
        }
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> c, @Nullable Direction side) {
        if (c == ForgeCapabilities.ENERGY) return cap.cast();
        return super.getCapability(c, side);
    }

    @Override
    public void invalidateCaps() { super.invalidateCaps(); cap.invalidate(); }

    @Override
    protected void saveAdditional(CompoundTag t) { super.saveAdditional(t); t.putInt("e", buffer.stored()); }

    @Override
    public void load(CompoundTag t) { super.load(t); buffer.set(t.getInt("e")); }
}
