package rebirth.tech.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashMap;
import java.util.Map;

/** Proprietes de connexion 6 directions + formes calculees (cables et tuyaux). */
public final class Shapes6 {
    public static final BooleanProperty NORTH = BooleanProperty.create("north"), SOUTH = BooleanProperty.create("south"),
            EAST = BooleanProperty.create("east"), WEST = BooleanProperty.create("west"),
            UP = BooleanProperty.create("up"), DOWN = BooleanProperty.create("down");
    public static final BooleanProperty[] PROPS = {DOWN, UP, NORTH, SOUTH, WEST, EAST};
    private static final Map<Integer, VoxelShape> CACHE = new HashMap<>();

    private Shapes6() {}

    public static BooleanProperty prop(Direction d) { return PROPS[d.get3DDataValue()]; }

    public static VoxelShape shape(BlockState s, int min) {
        int key = min << 6;
        for (Direction d : Direction.values()) if (s.getValue(prop(d))) key |= 1 << d.get3DDataValue();
        return CACHE.computeIfAbsent(key, k -> {
            double a = min / 16.0, b = 1 - a;
            VoxelShape v = Shapes.box(a, a, a, b, b, b);
            for (Direction d : Direction.values()) {
                if ((k & (1 << d.get3DDataValue())) == 0) continue;
                VoxelShape arm = switch (d) {
                    case DOWN -> Shapes.box(a, 0, a, b, a, b);
                    case UP -> Shapes.box(a, b, a, b, 1, b);
                    case NORTH -> Shapes.box(a, a, 0, b, b, a);
                    case SOUTH -> Shapes.box(a, a, b, b, b, 1);
                    case WEST -> Shapes.box(0, a, a, a, b, b);
                    case EAST -> Shapes.box(b, a, a, 1, b, b);
                };
                v = Shapes.or(v, arm);
            }
            return v;
        });
    }
}
