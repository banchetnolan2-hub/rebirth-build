package rebirth.trade.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import rebirth.trade.server.TradeServer;

import javax.annotation.Nullable;

/**
 * Ecran geant : des blocs qui se collent (meme orientation, en rectangle) pour former un seul grand ecran.
 * Le bloc en bas a gauche (vu de face) est le « maitre » : il garde les reglages et dessine tout l'ecran.
 */
public class ScreenBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final VoxelShape N = Block.box(0, 0, 14, 16, 16, 16), S = Block.box(0, 0, 0, 16, 16, 2),
            E = Block.box(0, 0, 0, 2, 16, 16), W = Block.box(14, 0, 0, 16, 16, 16);
    public static final int MAX = 32;

    public ScreenBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return switch (s.getValue(FACING)) { case SOUTH -> S; case EAST -> E; case WEST -> W; default -> N; };
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ScreenBE(pos, state); }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        if (!level.isClientSide && by instanceof Player p && level.getBlockEntity(pos) instanceof ScreenBE be) {
            be.owner = p.getUUID();
            if (state.is(rebirth.trade.RebirthTrade.TICKER.get())) be.cfg = ScreenBE.tickerDefaults();
            be.setChanged();
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) TradeServer.openScreenConfig(sp, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    // ------------------------------------------------------------------ assemblage
    static boolean same(BlockGetter l, BlockPos p, Direction f, Block kind) {
        BlockState s = l.getBlockState(p);
        return s.getBlock() == kind && s.getValue(FACING) == f;
    }

    /** a droite pour quelqu'un qui regarde l'ecran de face */
    public static Direction right(Direction f) { return f.getCounterClockWise(); }

    /** le bloc maitre (en bas a gauche) de l'ecran qui contient pos */
    public static BlockPos master(BlockGetter l, BlockPos pos) {
        BlockState s = l.getBlockState(pos);
        if (!(s.getBlock() instanceof ScreenBlock)) return pos;
        Direction f = s.getValue(FACING), left = right(f).getOpposite();
        BlockPos m = pos;
        for (int i = 0; i < MAX && same(l, m.relative(left), f, s.getBlock()); i++) m = m.relative(left);
        for (int i = 0; i < MAX && same(l, m.below(), f, s.getBlock()); i++) m = m.below();
        return m;
    }

    /** taille {largeur, hauteur} de l'ecran dont m est le maitre */
    public static int[] size(BlockGetter l, BlockPos m) {
        BlockState s = l.getBlockState(m);
        if (!(s.getBlock() instanceof ScreenBlock)) return new int[]{1, 1};
        Direction f = s.getValue(FACING), r = right(f);
        int w = 1, h = 1;
        while (w < MAX && same(l, m.relative(r, w), f, s.getBlock())) w++;
        while (h < MAX && same(l, m.above(h), f, s.getBlock())) h++;
        return new int[]{w, h};
    }
}
