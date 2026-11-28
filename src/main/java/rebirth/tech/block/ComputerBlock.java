package rebirth.tech.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import java.util.EnumMap;
import java.util.Map;

/** Le PC REBIRTH : un ecran + clavier a poser sur une table. Clic droit = bureau avec les applis pro. */
public class ComputerBlock extends HorizontalDirectionalBlock implements net.minecraft.world.level.block.EntityBlock {
    @Override public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new rebirth.tech.be.ComputerBE(p, s); }

    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        // boites decrites pour FACING = NORTH (l'ecran regarde vers le nord, clavier devant lui)
        double[][] boxes = {
                {1, 3, 8, 15, 13.5, 10.5},   // ecran
                {5, 0, 8, 11, 1, 11},        // pied
                {7, 1, 9, 9, 3.5, 10},       // cou
                {2, 0, 2, 12, 1, 6},         // clavier
                {13, 0, 3, 14.5, 0.8, 5},    // souris
        };
        for (Direction d : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            VoxelShape s = Shapes.empty();
            for (double[] b : boxes) s = Shapes.or(s, rot(b, d));
            SHAPES.put(d, s.optimize());
        }
    }

    /** tourne une boite (coordonnees 0..16, face nord) vers la direction voulue */
    private static VoxelShape rot(double[] b, Direction d) {
        double x1 = b[0], y1 = b[1], z1 = b[2], x2 = b[3], y2 = b[4], z2 = b[5];
        double[] r = switch (d) {
            case SOUTH -> new double[]{16 - x2, 16 - z2, 16 - x1, 16 - z1};
            case EAST -> new double[]{16 - z2, x1, 16 - z1, x2};
            case WEST -> new double[]{z1, 16 - x2, z2, 16 - x1};
            default -> new double[]{x1, z1, x2, z2};
        };
        return Block.box(r[0], y1, r[1], r[2], y2, r[3]);
    }

    public ComputerBlock(Properties p) {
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
    public BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }

    @Override
    public BlockState mirror(BlockState s, Mirror m) { return s.rotate(m.getRotation(s.getValue(FACING))); }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPES.get(s.getValue(FACING)); }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> rebirth.tech.client.os.OsClient.open(true, pos));
        else if (player instanceof net.minecraft.server.level.ServerPlayer sp && level.getBlockEntity(pos) instanceof rebirth.tech.be.ComputerBE be)
            be.setColor(rebirth.tech.compat.PlusBridge.skinColor(sp, "pc"));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
