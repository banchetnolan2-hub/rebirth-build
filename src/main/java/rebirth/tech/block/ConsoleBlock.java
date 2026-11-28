package rebirth.tech.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import rebirth.tech.Reg;
import rebirth.tech.be.ConsoleBE;
import rebirth.tech.games.ConsoleManager;

/** La Console de jeux : on y insere une cartouche, puis clic droit pour ouvrir le salon de jeu. */
public class ConsoleBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final VoxelShape SHAPE = Block.box(2, 0, 3, 14, 5, 13);

    public ConsoleBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite()); }

    @Override public BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }

    @Override public BlockState mirror(BlockState s, Mirror m) { return s.rotate(m.getRotation(s.getValue(FACING))); }

    @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }

    @Nullable @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new ConsoleBE(p, s); }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof ConsoleBE be) || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        if (held.is(Reg.GAMEPAD.get())) {
            if (be.pads >= 4) { sp.displayClientMessage(Component.literal("La console a déjà 4 manettes").withStyle(ChatFormatting.YELLOW), true); return InteractionResult.CONSUME; }
            be.pads++;
            if (!player.isCreative()) held.shrink(1);
            be.setChanged();
            sp.displayClientMessage(Component.literal("🎮 Manette rangée dans la console (" + be.pads + " / 4)").withStyle(ChatFormatting.AQUA), true);
            return InteractionResult.CONSUME;
        }
        if (held.is(Reg.CARTRIDGE.get())) {
            if (ConsoleManager.busy(level, pos)) { sp.displayClientMessage(Component.literal("✖ Une partie est en cours").withStyle(ChatFormatting.RED), true); return InteractionResult.CONSUME; }
            ItemStack old = be.cart;
            be.cart = held.split(1);
            if (!old.isEmpty() && !player.getInventory().add(old)) player.drop(old, false);
            be.setChanged();
            ConsoleManager.close(level, pos);
            sp.displayClientMessage(Component.literal("▶ Cartouche insérée : ").append(be.cart.getHoverName()).withStyle(ChatFormatting.AQUA), true);
            return InteractionResult.CONSUME;
        }
        if (player.isShiftKeyDown() && held.isEmpty() && !be.cart.isEmpty()) {
            if (ConsoleManager.busy(level, pos)) { sp.displayClientMessage(Component.literal("✖ Une partie est en cours").withStyle(ChatFormatting.RED), true); return InteractionResult.CONSUME; }
            player.setItemInHand(hand, be.cart);
            be.cart = ItemStack.EMPTY;
            be.setChanged();
            ConsoleManager.close(level, pos);
            return InteractionResult.CONSUME;
        }
        ConsoleManager.open(sp, pos);
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState s, Level level, BlockPos pos, BlockState ns, boolean moving) {
        if (!s.is(ns.getBlock())) {
            if (level.getBlockEntity(pos) instanceof ConsoleBE be && !be.cart.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, be.cart);
            if (!level.isClientSide) ConsoleManager.close(level, pos);
        }
        super.onRemove(s, level, pos, ns, moving);
    }
}
