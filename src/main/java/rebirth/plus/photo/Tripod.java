package rebirth.plus.photo;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import rebirth.plus.RebirthPlus;
import rebirth.plus.item.PhoneItem;
import rebirth.plus.net.Net;

import javax.annotation.Nullable;

/**
 * Trepied (Boutique) : on y pose son telephone (clic droit avec le telephone en main).
 * Clic droit du proprietaire : photo dans 3 s, prise depuis le trepied (compte a rebours visible par lui seul).
 * Accroupi + clic droit : reprendre le telephone.
 */
public final class Tripod {
    private Tripod() {}

    public static class TripodBlock extends BaseEntityBlock {
        public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
        public static final BooleanProperty PHONE = BooleanProperty.create("phone");
        private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 16, 13);

        public TripodBlock(Properties p) { super(p); registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PHONE, false)); }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, PHONE); }
        /** l'objectif regarde dans la direction ou regardait le joueur en le posant */
        @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection()); }
        @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }
        @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }
        @Nullable @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new TripodBE(p, s); }

        @Override
        public InteractionResult use(BlockState s, Level l, BlockPos pos, Player p, InteractionHand h, BlockHitResult hit) {
            if (h != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (l.isClientSide) return InteractionResult.SUCCESS;
            if (!(l.getBlockEntity(pos) instanceof TripodBE be) || !(p instanceof ServerPlayer sp)) return InteractionResult.PASS;
            ItemStack held = p.getItemInHand(h);
            if (be.phone.isEmpty()) {
                if (!(held.getItem() instanceof PhoneItem)) { sp.displayClientMessage(Component.literal("Pose ton téléphone dessus (clic droit avec le téléphone en main)"), true); return InteractionResult.CONSUME; }
                be.phone = held.split(1);
                be.owner = p.getStringUUID(); be.ownerName = p.getGameProfile().getName();
                be.setChanged();
                l.setBlock(pos, s.setValue(PHONE, true), 3);
                sp.displayClientMessage(Component.literal("Téléphone posé : clic droit = photo dans 3 s, accroupi + clic droit = le reprendre"), true);
                return InteractionResult.CONSUME;
            }
            if (!be.owner.equals(p.getStringUUID())) { sp.displayClientMessage(Component.literal("C'est le téléphone de " + be.ownerName), true); return InteractionResult.CONSUME; }
            if (p.isShiftKeyDown()) {
                if (!p.getInventory().add(be.phone)) p.drop(be.phone, false);
                be.phone = ItemStack.EMPTY; be.owner = ""; be.ownerName = "";
                be.setChanged();
                l.setBlock(pos, s.setValue(PHONE, false), 3);
                return InteractionResult.CONSUME;
            }
            Direction f = s.getValue(FACING);
            CompoundTag t = new CompoundTag();
            t.putDouble("x", pos.getX() + 0.5 + f.getStepX() * 0.3); t.putDouble("y", pos.getY() + 0.92); t.putDouble("z", pos.getZ() + 0.5 + f.getStepZ() * 0.3);
            t.putFloat("yaw", f.toYRot()); t.putFloat("pitch", 0f);
            Net.to(sp, new Net.Sync("tripod", t));
            return InteractionResult.CONSUME;
        }

        @Override
        public void onRemove(BlockState s, Level l, BlockPos pos, BlockState ns, boolean moving) {
            if (!ns.is(this) && l.getBlockEntity(pos) instanceof TripodBE be && !be.phone.isEmpty())
                Containers.dropItemStack(l, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, be.phone);
            super.onRemove(s, l, pos, ns, moving);
        }
    }

    public static class TripodBE extends BlockEntity {
        public ItemStack phone = ItemStack.EMPTY;
        public String owner = "", ownerName = "";

        public TripodBE(BlockPos p, BlockState s) { super(RebirthPlus.TRIPOD_BE.get(), p, s); }

        @Override protected void saveAdditional(CompoundTag t) {
            super.saveAdditional(t);
            if (!phone.isEmpty()) t.put("phone", phone.save(new CompoundTag()));
            t.putString("owner", owner); t.putString("on", ownerName);
        }

        @Override public void load(CompoundTag t) {
            super.load(t);
            phone = t.contains("phone") ? ItemStack.of(t.getCompound("phone")) : ItemStack.EMPTY;
            owner = t.getString("owner"); ownerName = t.getString("on");
        }
    }
}
