package rebirth.plus.photo;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import rebirth.plus.RebirthPlus;

import javax.annotation.Nullable;
import java.util.UUID;

/** Sonnette + interphone : se pose sur un mur ; un clic droit fait sonner le telephone du proprietaire, qui peut repondre. */
public final class Doorbell {
    private Doorbell() {}

    public static class BellBlock extends BaseEntityBlock {
        public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
        private static final VoxelShape N = Block.box(5, 4, 14, 11, 12, 16), S = Block.box(5, 4, 0, 11, 12, 2), E = Block.box(0, 4, 5, 2, 12, 11), W = Block.box(14, 4, 5, 16, 12, 11);

        public BellBlock(Properties p) { super(p); registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)); }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
        @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
            Direction d = c.getClickedFace().getAxis().isHorizontal() ? c.getClickedFace() : c.getHorizontalDirection().getOpposite();
            return defaultBlockState().setValue(FACING, d);
        }
        @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }
        @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return switch (s.getValue(FACING)) { case SOUTH -> S; case EAST -> E; case WEST -> W; default -> N; };
        }
        @Nullable @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new BellBE(p, s); }

        @Override
        public void setPlacedBy(Level l, BlockPos pos, BlockState s, @Nullable LivingEntity by, ItemStack st) {
            if (!l.isClientSide && by instanceof Player p && l.getBlockEntity(pos) instanceof BellBE be) {
                be.owner = p.getStringUUID(); be.ownerName = p.getGameProfile().getName(); be.setChanged();
            }
        }

        @Override
        public InteractionResult use(BlockState s, Level l, BlockPos pos, Player p, InteractionHand h, BlockHitResult hit) {
            if (h != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (l.isClientSide) return InteractionResult.SUCCESS;
            l.playSound(null, pos, net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value(), net.minecraft.sounds.SoundSource.BLOCKS, 1f, 1.2f);
            if (l.getBlockEntity(pos) instanceof BellBE be && p instanceof ServerPlayer sp && !be.owner.isEmpty())
                rebirth.plus.server.Calls.intercom(sp, UUID.fromString(be.owner), be.ownerName, pos);
            return InteractionResult.CONSUME;
        }
    }

    public static class BellBE extends BlockEntity {
        public String owner = "", ownerName = "";
        public BellBE(BlockPos p, BlockState s) { super(RebirthPlus.DOORBELL_BE.get(), p, s); }
        @Override protected void saveAdditional(CompoundTag t) { super.saveAdditional(t); t.putString("owner", owner); t.putString("on", ownerName); }
        @Override public void load(CompoundTag t) { super.load(t); owner = t.getString("owner"); ownerName = t.getString("on"); }
    }
}
