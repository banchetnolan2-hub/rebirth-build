package rebirth.tech.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import rebirth.tech.Reg;
import rebirth.tech.be.ConnectorBE;

import javax.annotation.Nullable;

/** Connecteur de cable aerien : se pose sur une machine, un cable ou un mur ; relie a d'autres avec la bobine. */
public class ConnectorBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    public ConnectorBlock() {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(1.5f).sound(SoundType.METAL).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getClickedFace()); }

    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

    private static final VoxelShape[] SHAPES = new VoxelShape[6];
    static {
        SHAPES[Direction.UP.ordinal()] = Block.box(5, 0, 5, 11, 10, 11);
        SHAPES[Direction.DOWN.ordinal()] = Block.box(5, 6, 5, 11, 16, 11);
        SHAPES[Direction.NORTH.ordinal()] = Block.box(5, 5, 6, 11, 11, 16);
        SHAPES[Direction.SOUTH.ordinal()] = Block.box(5, 5, 0, 11, 11, 10);
        SHAPES[Direction.WEST.ordinal()] = Block.box(6, 5, 5, 16, 11, 11);
        SHAPES[Direction.EAST.ordinal()] = Block.box(0, 5, 5, 10, 11, 11);
    }

    @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPES[s.getValue(FACING).ordinal()]; }

    @Nullable @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new ConnectorBE(pos, s); }

    @Nullable @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> t) {
        return level.isClientSide ? null : createTickerHelper(t, Reg.CONNECTOR_BE.get(), (l, p, st, be) -> be.serverTick());
    }

    @Override
    public void onRemove(BlockState s, Level l, BlockPos p, BlockState ns, boolean moved) {
        if (!s.is(ns.getBlock()) && l.getBlockEntity(p) instanceof ConnectorBE be) be.unlinkAll();
        super.onRemove(s, l, p, ns, moved);
    }
}
