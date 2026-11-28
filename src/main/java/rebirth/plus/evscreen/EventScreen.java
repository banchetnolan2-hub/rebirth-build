package rebirth.plus.evscreen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import rebirth.plus.RebirthPlus;

import javax.annotation.Nullable;

/** v6 : ecran geant d'event. Le panneau (7 x 4 blocs) est dessine au-dessus du socle et montre l'ile la plus proche. */
public final class EventScreen {
    private EventScreen() {}

    public static class ScreenBlock extends BaseEntityBlock {
        public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
        private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 16, 16);

        public ScreenBlock(Properties p) { super(p); registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)); }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
        @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite()); }
        @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }
        @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }
        @Nullable @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new ScreenBE(p, s); }
    }

    public static class ScreenBE extends BlockEntity {
        public ScreenBE(BlockPos p, BlockState s) { super(RebirthPlus.EVENT_SCREEN_BE.get(), p, s); }
        @Override public AABB getRenderBoundingBox() { return new AABB(worldPosition).inflate(5, 6, 5); }
    }
}
