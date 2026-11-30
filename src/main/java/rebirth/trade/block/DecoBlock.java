package rebirth.trade.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import rebirth.trade.market.TradeData;
import rebirth.trade.server.TradeServer;

/**
 * Deco et accessoires de la Bourse (bureau, statues, billets, coffre...).
 * action : "" (deco), "bank" (ouvre la Banque : distributeur, terminal de paiement), "station" (ouvre l'OS),
 * "alarm" (sonne a chaque grosse actualite), "bell" (cloche d'ouverture : sonne au clic).
 */
public class DecoBlock extends HorizontalDirectionalBlock {
    private final VoxelShape[] shapes = new VoxelShape[4];
    public final String action;

    /** box en pixels pour un bloc tourne vers le nord */
    public DecoBlock(Properties p, double x0, double y0, double z0, double x1, double y1, double z1, String action) {
        super(p);
        this.action = action;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        // nord, est, sud, ouest (rotation dans le sens des aiguilles d'une montre vue du dessus)
        shapes[0] = Block.box(x0, y0, z0, x1, y1, z1);
        shapes[1] = Block.box(16 - z1, y0, x0, 16 - z0, y1, x1);
        shapes[2] = Block.box(16 - x1, y0, 16 - z1, 16 - x0, y1, 16 - z0);
        shapes[3] = Block.box(z0, y0, 16 - x1, z1, y1, 16 - x0);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return switch (s.getValue(FACING)) { case EAST -> shapes[1]; case SOUTH -> shapes[2]; case WEST -> shapes[3]; default -> shapes[0]; };
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (action.isEmpty() || action.equals("alarm")) return InteractionResult.PASS;
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            switch (action) {
                case "bank" -> TradeServer.open(sp, "bank");
                case "station" -> sp.displayClientMessage(net.minecraft.network.chat.Component.literal("La Bourse se trouve maintenant sur le PC REBIRTH (appli Bourse)").withStyle(net.minecraft.ChatFormatting.AQUA), true);
                case "bell" -> level.playSound(null, pos, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2f, 1f);
                default -> {}
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (action.equals("alarm") && level instanceof ServerLevel sl && sl.dimension() == Level.OVERWORLD) {
            TradeData d = TradeData.get();
            if (!d.alarms.contains(pos.asLong())) { d.alarms.add(pos.asLong()); d.setDirty(); }
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        if (action.equals("alarm") && !state.is(now.getBlock()) && level instanceof ServerLevel sl && sl.dimension() == Level.OVERWORLD) {
            TradeData d = TradeData.get();
            if (d.alarms.remove(pos.asLong())) d.setDirty();
        }
        super.onRemove(state, level, pos, now, moving);
    }
}
