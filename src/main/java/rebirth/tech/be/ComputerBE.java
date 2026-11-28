package rebirth.tech.be;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import rebirth.tech.Reg;

/** PC REBIRTH : retient la couleur du boitier (couleur de PC achetee par le dernier joueur qui l'a utilise). */
public class ComputerBE extends BlockEntity {
    /** 0 = couleur d'origine */
    public int color = 0;

    public ComputerBE(BlockPos p, BlockState s) { super(Reg.COMPUTER_BE.get(), p, s); }

    public void setColor(int c) {
        if (c == color || level == null) return;
        color = c;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override protected void saveAdditional(CompoundTag t) { super.saveAdditional(t); t.putInt("color", color); }

    @Override public void load(CompoundTag t) {
        super.load(t);
        int old = color;
        color = t.getInt("color");
        if (old != color && level != null && level.isClientSide) requestRedraw();
    }

    private void requestRedraw() {
        net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () ->
                net.minecraft.client.Minecraft.getInstance().levelRenderer.setBlocksDirty(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), worldPosition.getX(), worldPosition.getY(), worldPosition.getZ()));
    }

    @Override public CompoundTag getUpdateTag() { CompoundTag t = new CompoundTag(); t.putInt("color", color); return t; }

    @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
