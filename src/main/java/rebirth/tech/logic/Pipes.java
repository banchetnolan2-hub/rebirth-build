package rebirth.tech.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import rebirth.tech.block.PipeBlock;

import java.util.*;

/** Reseau de tuyaux : un objet entre dans le reseau et va directement a l'inventaire le plus proche qui l'accepte. */
public final class Pipes {
    private Pipes() {}

    public static boolean isPipe(Level level, BlockPos p) { return level.getBlockState(p).getBlock() instanceof PipeBlock; }

    public static IItemHandler handler(Level level, BlockPos p, Direction side) {
        BlockEntity be = level.getBlockEntity(p);
        if (be == null) return null;
        return be.getCapability(ForgeCapabilities.ITEM_HANDLER, side).orElse(null);
    }

    /** Envoie la pile dans le reseau qui part de start ; renvoie ce qui n'a pas pu etre livre. */
    public static ItemStack route(Level level, BlockPos start, ItemStack stack, BlockPos exclude) {
        if (stack.isEmpty() || !isPipe(level, start)) return stack;
        Deque<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> seen = new HashSet<>();
        queue.add(start); seen.add(start);
        ItemStack left = stack;
        int guard = 0;
        while (!queue.isEmpty() && guard++ < 512) {
            BlockPos p = queue.poll();
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (seen.contains(n)) continue;
                if (isPipe(level, n)) { seen.add(n); queue.add(n); continue; }
                if (n.equals(exclude)) continue;
                IItemHandler h = handler(level, n, d.getOpposite());
                if (h == null) continue;
                left = ItemHandlerHelper.insertItemStacked(h, left, false);
                if (left.isEmpty()) return ItemStack.EMPTY;
            }
        }
        return left;
    }
}
