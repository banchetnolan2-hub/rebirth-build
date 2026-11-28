package rebirth.tech.be;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.items.IItemHandler;
import rebirth.tech.Reg;
import rebirth.tech.logic.Pipes;

/** Extracteur : aspire jusqu'a 16 objets toutes les demi-secondes et les envoie dans le reseau de tuyaux. */
public class ExtractorBE extends BlockEntity {
    private int timer;

    public ExtractorBE(BlockPos pos, BlockState state) { super(Reg.EXTRACTOR_BE.get(), pos, state); }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ExtractorBE be) {
        if (++be.timer % 10 != 0) return;
        for (Direction d : Direction.values()) {
            BlockPos src = pos.relative(d);
            if (Pipes.isPipe(level, src)) continue;
            IItemHandler h = Pipes.handler(level, src, d.getOpposite());
            if (h == null) continue;
            for (int i = 0; i < h.getSlots(); i++) {
                ItemStack sim = h.extractItem(i, 16, true);
                if (sim.isEmpty()) continue;
                ItemStack left = Pipes.route(level, pos, sim.copy(), src);
                int moved = sim.getCount() - left.getCount();
                if (moved > 0) { h.extractItem(i, moved, false); return; }
            }
        }
    }
}
