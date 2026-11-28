package rebirth.tech.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import org.jetbrains.annotations.Nullable;
import rebirth.tech.Reg;
import rebirth.tech.be.ExtractorBE;

/** Tuyau d'objets (passif) ou extracteur (aspire les inventaires voisins). */
public class PipeBlock extends BaseEntityBlock {
    public final boolean extractor;

    public PipeBlock(boolean extractor) {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(0.8f).sound(SoundType.METAL).noOcclusion());
        this.extractor = extractor;
        BlockState s = stateDefinition.any();
        for (BooleanProperty p : Shapes6.PROPS) s = s.setValue(p, false);
        registerDefaultState(s);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(Shapes6.PROPS); }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return Shapes6.shape(s, extractor ? 4 : 5); }

    @Override
    public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

    public static boolean connects(LevelAccessor level, BlockPos pos, Direction d) {
        BlockPos n = pos.relative(d);
        if (level.getBlockState(n).getBlock() instanceof PipeBlock) return true;
        BlockEntity be = level.getBlockEntity(n);
        return be != null && be.getCapability(ForgeCapabilities.ITEM_HANDLER, d.getOpposite()).isPresent();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = defaultBlockState();
        for (Direction d : Direction.values()) s = s.setValue(Shapes6.prop(d), connects(ctx.getLevel(), ctx.getClickedPos(), d));
        return s;
    }

    @Override
    public BlockState updateShape(BlockState s, Direction d, BlockState ns, LevelAccessor l, BlockPos p, BlockPos np) {
        return s.setValue(Shapes6.prop(d), connects(l, p, d));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return extractor ? new ExtractorBE(pos, state) : null; }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> t) {
        return level.isClientSide || !extractor ? null : createTickerHelper(t, Reg.EXTRACTOR_BE.get(), ExtractorBE::serverTick);
    }
}
