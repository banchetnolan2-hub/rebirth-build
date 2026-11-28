package rebirth.tech.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import rebirth.tech.logic.Pipes;

/** Tapis roulant : transporte joueurs, mobs et objets ; depose les objets dans l'inventaire au bout. */
public class ConveyorBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 3, 16);

    public ConveyorBlock() {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(1.5f).sound(SoundType.METAL).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) { return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection()); }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }

    @Override
    public BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity e) {
        if (e.getY() > pos.getY() + 0.5 || (e instanceof Player p && p.isShiftKeyDown())) return;
        Direction d = state.getValue(FACING);
        double speed = 0.11;
        Vec3 v = e.getDeltaMovement();
        // recentre sur l'axe du tapis
        double cx = pos.getX() + 0.5 - e.getX(), cz = pos.getZ() + 0.5 - e.getZ();
        double side = d.getAxis() == Direction.Axis.X ? cz * 0.15 : cx * 0.15;
        double nx = d.getStepX() * speed + (d.getAxis() == Direction.Axis.Z ? side : 0);
        double nz = d.getStepZ() * speed + (d.getAxis() == Direction.Axis.X ? side : 0);
        e.setDeltaMovement(nx, v.y, nz);
        if (!level.isClientSide && e instanceof ItemEntity it && it.isAlive()) {
            double along = (e.getX() - pos.getX() - 0.5) * d.getStepX() + (e.getZ() - pos.getZ() - 0.5) * d.getStepZ();
            BlockPos next = pos.relative(d);
            if (along > 0.3 && !(level.getBlockState(next).getBlock() instanceof ConveyorBlock)) {
                ItemStack s = it.getItem();
                ItemStack left;
                if (Pipes.isPipe(level, next)) left = Pipes.route(level, next, s.copy(), pos);
                else {
                    IItemHandler h = Pipes.handler(level, next, d.getOpposite());
                    if (h == null) return;
                    left = ItemHandlerHelper.insertItemStacked(h, s.copy(), false);
                }
                if (left.isEmpty()) it.discard(); else it.setItem(left);
            }
        }
    }
}
