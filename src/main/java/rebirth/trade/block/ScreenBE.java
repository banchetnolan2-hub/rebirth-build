package rebirth.trade.block;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import rebirth.trade.RebirthTrade;

import javax.annotation.Nullable;
import java.util.UUID;

/** Un bloc d'ecran geant. Seul le maitre (en bas a gauche) utilise ses reglages. */
public class ScreenBE extends BlockEntity {
    @Nullable public UUID owner;
    /** reglages : pages [{lay:1|2|4, z:[{w, a, tf, txt}]}], acc, dur, spd, bar, size */
    public CompoundTag cfg = defaults();

    public ScreenBE(BlockPos pos, BlockState state) { super(RebirthTrade.SCREEN_BE.get(), pos, state); }

    public static CompoundTag zone(String w, String a) {
        CompoundTag z = new CompoundTag();
        z.putString("w", w); z.putString("a", a); z.putString("tf", "m"); z.putString("txt", "BOURSE REBIRTH");
        return z;
    }

    public static CompoundTag defaults() {
        CompoundTag c = new CompoundTag();
        ListTag pages = new ListTag();
        CompoundTag p1 = new CompoundTag();
        p1.putInt("lay", 2);
        ListTag z1 = new ListTag();
        z1.add(zone("chart", "MINR")); z1.add(zone("movers", "MINR")); z1.add(zone("news", "MINR")); z1.add(zone("clock", "MINR"));
        p1.put("z", z1);
        pages.add(p1);
        CompoundTag p2 = new CompoundTag();
        p2.putInt("lay", 1);
        ListTag z2 = new ListTag();
        z2.add(zone("grid", "MINR")); z2.add(zone("news", "MINR")); z2.add(zone("rank", "MINR")); z2.add(zone("clock", "MINR"));
        p2.put("z", z2);
        pages.add(p2);
        c.put("pages", pages);
        c.putInt("acc", 0); c.putInt("dur", 15); c.putInt("spd", 1); c.putBoolean("bar", true); c.putInt("size", 1);
        return c;
    }

    /** bandeau mural : rien que les cours qui defilent */
    public static CompoundTag tickerDefaults() {
        CompoundTag c = new CompoundTag();
        ListTag pages = new ListTag();
        CompoundTag p = new CompoundTag();
        p.putInt("lay", 1);
        ListTag z = new ListTag();
        z.add(zone("ticker", "MINR"));
        p.put("z", z);
        pages.add(p);
        c.put("pages", pages);
        c.putInt("acc", 2); c.putInt("dur", 15); c.putInt("spd", 1); c.putBoolean("bar", false); c.putInt("size", 1);
        return c;
    }

    public void setCfg(CompoundTag c) {
        cfg = c;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.put("cfg", cfg);
        if (owner != null) t.putUUID("owner", owner);
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        if (t.contains("cfg")) cfg = t.getCompound("cfg");
        owner = t.hasUUID("owner") ? t.getUUID("owner") : null;
    }

    @Override
    public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    public AABB getRenderBoundingBox() { return INFINITE_EXTENT_AABB; }
}
