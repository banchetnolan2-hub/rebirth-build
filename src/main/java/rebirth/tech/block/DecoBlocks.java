package rebirth.tech.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** v9 : blocs de deco (tubes neon, poutres, tuyaux, lampes cage, blocs orientes). */
public final class DecoBlocks {
    private DecoBlocks() {}

    /** pilier fin oriente selon l'axe (tube neon, tuyau) ; r = demi-epaisseur en pixels */
    public static class Rod extends RotatedPillarBlock {
        private final VoxelShape x, y, z;

        public Rod(Properties p, double r) {
            super(p);
            double a = 8 - r, b = 8 + r;
            x = Block.box(0, a, a, 16, b, b);
            y = Block.box(a, 0, a, b, 16, b);
            z = Block.box(a, a, 0, b, b, 16);
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return switch (s.getValue(AXIS)) { case X -> x; case Z -> z; default -> y; };
        }

        @Override
        public boolean propagatesSkylightDown(BlockState s, BlockGetter l, BlockPos p) { return true; }
    }

    /** lampe cage : petite, accrochee au sol ou au plafond */
    public static class CageLamp extends Block {
        private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 10, 12);

        public CageLamp(Properties p) { super(p); }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }

        @Override
        public boolean propagatesSkylightDown(BlockState s, BlockGetter l, BlockPos p) { return true; }
    }

    /** bloc oriente horizontalement (marquage au sol, panneau) */
    public static class Facing extends HorizontalDirectionalBlock {
        public Facing(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection()); }
    }

    /** grille / echafaudage : on voit au travers */
    public static class SeeThrough extends Block {
        public SeeThrough(Properties p) { super(p); }

        @Override
        public boolean propagatesSkylightDown(BlockState s, BlockGetter l, BlockPos p) { return true; }

        @Override
        public float getShadeBrightness(BlockState s, BlockGetter l, BlockPos p) { return 1.0f; }

        @Override
        public boolean skipRendering(BlockState s, BlockState o, Direction d) { return o.is(this) || super.skipRendering(s, o, d); }

        @Override
        public VoxelShape getVisualShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return Shapes.empty(); }
    }

    public static BlockBehaviour.Properties seeThrough(BlockBehaviour.Properties p) {
        return p.noOcclusion().isViewBlocking((s, l, q) -> false).isSuffocating((s, l, q) -> false).isRedstoneConductor((s, l, q) -> false);
    }
}
