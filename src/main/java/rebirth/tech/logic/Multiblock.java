package rebirth.tech.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import rebirth.tech.MachineType;
import rebirth.tech.Reg;

import java.util.ArrayList;
import java.util.List;

/**
 * Structures multiblocs. Le controleur est au centre d'une face, sa face avant tournee vers l'exterieur.
 *  - Reacteur a fusion : cube 5x5x5. Aretes = boitier de fusion, faces = boitier ou verre, centre = noyau de fusion, reste vide.
 *  - Assembleur : cube 3x3x3 de boitiers d'assembleur avec un cadre de machine au centre.
 */
public final class Multiblock {
    public record Missing(BlockPos pos, Block expected, boolean wrong) {}

    private Multiblock() {}

    public static Block casing(MachineType t) { return t == MachineType.GIANT_BATTERY ? Reg.BATTERY_CASING.get() : t == MachineType.ANTIMATTER ? Reg.ANTIMATTER_CASING.get() : t == MachineType.ASSEMBLER ? Reg.ASSEMBLER_CASING.get() : Reg.FUSION_CASING.get(); }
    public static Block glass(MachineType t) { return t == MachineType.ANTIMATTER ? Reg.ANTIMATTER_GLASS.get() : Reg.FUSION_GLASS.get(); }
    public static Block core(MachineType t) { return t == MachineType.GIANT_BATTERY ? Reg.MACHINES.get(MachineType.BATTERY).get() : t == MachineType.ANTIMATTER ? Reg.ANTIMATTER_CORE.get() : t == MachineType.ASSEMBLER ? Reg.MACHINE_FRAME.get() : Reg.FUSION_CORE.get(); }

    /** Ce qui est attendu a un decalage (dx,dy,dz) du centre : 0 = air, 1 = boitier, 2 = boitier ou verre, 3 = coeur. */
    public static int expect(MachineType type, int dx, int dy, int dz) {
        int r = type.radius();
        int n = (Math.abs(dx) == r ? 1 : 0) + (Math.abs(dy) == r ? 1 : 0) + (Math.abs(dz) == r ? 1 : 0);
        if (type == MachineType.ASSEMBLER || type == MachineType.GIANT_BATTERY) return n == 0 ? 3 : 1;
        if (n >= 2) return 1;
        if (n == 1) return 2;
        return dx == 0 && dy == 0 && dz == 0 ? 3 : 0;
    }

    public static List<Missing> check(Level level, BlockPos ctrl, Direction front, MachineType type) {
        List<Missing> out = new ArrayList<>();
        int r = type.radius();
        BlockPos center = ctrl.relative(front.getOpposite(), r);
        for (int dx = -r; dx <= r; dx++) for (int dy = -r; dy <= r; dy++) for (int dz = -r; dz <= r; dz++) {
            BlockPos p = center.offset(dx, dy, dz);
            if (p.equals(ctrl)) continue;
            int n = (Math.abs(dx) == r ? 1 : 0) + (Math.abs(dy) == r ? 1 : 0) + (Math.abs(dz) == r ? 1 : 0);
            BlockState s = level.getBlockState(p);
            Block expected;
            boolean ok;
            if (type == MachineType.ASSEMBLER || type == MachineType.GIANT_BATTERY) {
                expected = n == 0 ? core(type) : casing(type);
                ok = s.is(expected);
            } else if (n >= 2) {
                expected = casing(type); ok = s.is(expected);
            } else if (n == 1) {
                expected = casing(type); ok = s.is(expected) || s.is(glass(type));
            } else if (dx == 0 && dy == 0 && dz == 0) {
                expected = core(type); ok = s.is(expected);
            } else {
                expected = null; ok = s.isAir();
            }
            if (!ok) out.add(new Missing(p, expected, !s.isAir()));
        }
        return out;
    }
}
