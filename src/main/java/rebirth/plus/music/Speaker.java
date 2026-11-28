package rebirth.plus.music;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import rebirth.plus.RebirthPlus;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** Enceinte : son propre ecran (playlist, aleatoire, boucle, volume / portee, canal pour synchroniser plusieurs enceintes). */
public final class Speaker {
    private Speaker() {}

    public static class SpeakerBlock extends BaseEntityBlock {
        public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
        private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 15, 13);

        public SpeakerBlock(Properties p) { super(p); registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH)); }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
        @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite()); }
        @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }
        @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }
        @Nullable @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new SpeakerBE(p, s); }

        @Override
        public InteractionResult use(BlockState s, Level l, BlockPos pos, Player p, InteractionHand h, BlockHitResult hit) {
            if (l.isClientSide) net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> rebirth.plus.client.SpeakerClient.open(pos));
            return InteractionResult.sidedSuccess(l.isClientSide);
        }

        @Nullable @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
            if (!l.isClientSide || t != RebirthPlus.SPEAKER_BE.get()) return null;
            return (lvl, pos, st, be) -> rebirth.plus.client.SpeakerClient.tick((SpeakerBE) be);
        }

        @Override
        public void onRemove(BlockState s, Level l, BlockPos pos, BlockState ns, boolean moving) {
            if (!ns.is(this) && l.isClientSide) rebirth.plus.client.SpeakerClient.removed(pos);
            super.onRemove(s, l, pos, ns, moving);
        }
    }

    public static class SpeakerBE extends BlockEntity {
        public final List<String> list = new ArrayList<>();
        public int idx = 0, mode = 0, range = 24, channel = 0;
        public boolean playing = false;
        public long start = 0;

        public SpeakerBE(BlockPos p, BlockState s) { super(RebirthPlus.SPEAKER_BE.get(), p, s); }

        public String current() { return list.isEmpty() ? "" : list.get(Math.floorMod(idx, list.size())); }

        public CompoundTag state() {
            CompoundTag t = new CompoundTag();
            ListTag l = new ListTag();
            for (String s : list) l.add(StringTag.valueOf(s));
            t.put("list", l);
            t.putInt("idx", idx); t.putInt("mode", mode); t.putInt("range", range); t.putInt("ch", channel);
            t.putBoolean("on", playing); t.putLong("start", start);
            return t;
        }

        public void apply(CompoundTag t) {
            list.clear();
            for (Tag x : t.getList("list", Tag.TAG_STRING)) list.add(x.getAsString());
            idx = t.getInt("idx"); mode = t.getInt("mode"); range = t.contains("range") ? t.getInt("range") : 24; channel = t.getInt("ch");
            playing = t.getBoolean("on"); start = t.getLong("start");
        }

        public void changed() {
            setChanged();
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }

        @Override
        public void onLoad() {
            super.onLoad();
            if (level instanceof net.minecraft.server.level.ServerLevel sl) rebirth.plus.server.Speakers.loaded(sl, worldPosition);
        }

        @Override protected void saveAdditional(CompoundTag t) { super.saveAdditional(t); t.put("spk", state()); }
        @Override public void load(CompoundTag t) { super.load(t); apply(t.getCompound("spk")); }
        @Override public CompoundTag getUpdateTag() { CompoundTag t = new CompoundTag(); t.put("spk", state()); return t; }
        @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    }
}
