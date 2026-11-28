package rebirth.plus.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.network.NetworkHooks;
import rebirth.plus.RebirthPlus;

import javax.annotation.Nullable;

/** Tableau accroche au mur : affiche une photo ou un dessin Paint du joueur. */
public class PhotoPainting extends HangingEntity implements IEntityAdditionalSpawnData {
    public String photo = "";
    public int bw = 2, bh = 1;

    public PhotoPainting(EntityType<? extends PhotoPainting> type, Level level) { super(type, level); }

    public PhotoPainting(Level level, BlockPos pos, Direction dir, String photo, int w, int h) {
        super(RebirthPlus.PAINTING_ENTITY.get(), level, pos);
        this.photo = photo; this.bw = clamp(w); this.bh = clamp(h);
        setDirection(dir);
    }

    private static int clamp(int v) { return Math.max(1, Math.min(4, v)); }

    @Override public int getWidth() { return bw * 16; }
    @Override public int getHeight() { return bh * 16; }

    @Override
    public void dropItem(@Nullable Entity breaker) {
        if (!level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) return;
        playSound(SoundEvents.PAINTING_BREAK, 1f, 1f);
        if (breaker instanceof Player p && p.getAbilities().instabuild) return;
        spawnAtLocation(item());
    }

    public ItemStack item() {
        ItemStack s = new ItemStack(RebirthPlus.PAINTING.get());
        CompoundTag t = s.getOrCreateTag();
        t.putString("photo", photo); t.putInt("w", bw); t.putInt("h", bh);
        return s;
    }

    @Override
    public ItemStack getPickResult() { return item(); }

    @Override
    public void playPlacementSound() { playSound(SoundEvents.PAINTING_PLACE, 1f, 1f); }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        t.putString("photo", photo); t.putInt("bw", bw); t.putInt("bh", bh);
        t.putByte("facing", (byte) direction.get2DDataValue());
        super.addAdditionalSaveData(t);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        photo = t.getString("photo"); bw = clamp(t.getInt("bw")); bh = clamp(t.getInt("bh"));
        direction = Direction.from2DDataValue(t.getByte("facing"));
        super.readAdditionalSaveData(t);
        setDirection(direction);
    }

    @Override
    public void writeSpawnData(FriendlyByteBuf b) {
        b.writeBlockPos(pos); b.writeByte(direction.get2DDataValue()); b.writeUtf(photo); b.writeByte(bw); b.writeByte(bh);
    }

    @Override
    public void readSpawnData(FriendlyByteBuf b) {
        pos = b.readBlockPos();
        Direction d = Direction.from2DDataValue(b.readByte());
        photo = b.readUtf(32); bw = clamp(b.readByte()); bh = clamp(b.readByte());
        setDirection(d);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
}
