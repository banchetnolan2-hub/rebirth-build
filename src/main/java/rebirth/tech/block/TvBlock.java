package rebirth.tech.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import rebirth.tech.be.TvBE;

import java.util.EnumMap;
import java.util.Map;

/**
 * Bloc de TV : un panneau fin contre le mur. Plusieurs blocs TV colles (meme orientation) forment un grand ecran.
 * FACING = cote ou l'on regarde l'ecran.
 */
public class TvBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        SHAPES.put(Direction.NORTH, Block.box(0, 0, 13, 16, 16, 16));
        SHAPES.put(Direction.SOUTH, Block.box(0, 0, 0, 16, 16, 3));
        SHAPES.put(Direction.EAST, Block.box(0, 0, 0, 3, 16, 16));
        SHAPES.put(Direction.WEST, Block.box(13, 0, 0, 16, 16, 16));
    }

    public TvBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite()); }

    @Override public BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }

    @Override public BlockState mirror(BlockState s, Mirror m) { return s.rotate(m.getRotation(s.getValue(FACING))); }

    @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPES.get(s.getValue(FACING)); }

    @Nullable @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new TvBE(p, s); }

    /** vers la gauche de l'ecran vu de face */
    public static Direction left(Direction facing) { return facing.getClockWise(); }

    public static Direction right(Direction facing) { return facing.getCounterClockWise(); }

    /** taille max d'une TV */
    public static final int MAX_W = 8, MAX_H = 6;

    /** renvoie {largeur, hauteur} si pos est le coin bas-gauche d'une TV rectangulaire, sinon null */
    public static int[] rect(BlockGetter l, BlockPos pos) {
        BlockState s = l.getBlockState(pos);
        if (!(s.getBlock() instanceof TvBlock)) return null;
        Direction f = s.getValue(FACING);
        if (same(l, pos.relative(left(f)), f) || same(l, pos.below(), f)) return null;
        int w = 1, h = 1;
        while (w < MAX_W && same(l, pos.relative(right(f), w), f)) w++;
        while (h < MAX_H && same(l, pos.above(h), f)) h++;
        for (int x = 0; x < w; x++) for (int y = 0; y < h; y++) if (!same(l, pos.relative(right(f), x).above(y), f)) return new int[]{1, 1};
        return new int[]{w, h};
    }

    /** trouve le coin bas-gauche de la TV qui contient pos */
    public static BlockPos master(BlockGetter l, BlockPos pos) {
        BlockState s = l.getBlockState(pos);
        if (!(s.getBlock() instanceof TvBlock)) return null;
        Direction f = s.getValue(FACING);
        BlockPos p = pos;
        for (int i = 0; i < MAX_W && same(l, p.relative(left(f)), f); i++) p = p.relative(left(f));
        for (int i = 0; i < MAX_H && same(l, p.below(), f); i++) p = p.below();
        return p;
    }

    private static boolean same(BlockGetter l, BlockPos p, Direction f) {
        BlockState s = l.getBlockState(p);
        return s.getBlock() instanceof TvBlock && s.getValue(FACING) == f;
    }
}
