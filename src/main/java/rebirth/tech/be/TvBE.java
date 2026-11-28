package rebirth.tech.be;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import rebirth.tech.Reg;

/** Bloc de TV : sert seulement a dessiner l'ecran (le bloc en bas a gauche dessine toute la TV). */
public class TvBE extends BlockEntity {
    public TvBE(BlockPos p, BlockState s) { super(Reg.TV_BE.get(), p, s); }

    @Override
    public AABB getRenderBoundingBox() { return new AABB(worldPosition).inflate(9); }
}
