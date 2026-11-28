package rebirth.plus.wild;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import rebirth.plus.RebirthPlus;

import javax.annotation.Nullable;

/** Blocs de deco et de nature : jardiniere, nichoir, mangeoire, niche, panier, lanterne, aquarium, bourriche. */
public final class WildBlocks {
    private WildBlocks() {}

    /** bloc de deco oriente avec une forme sur mesure */
    public static class Deco extends HorizontalDirectionalBlock {
        private final VoxelShape shape;

        public Deco(Properties p, VoxelShape shape) {
            super(p);
            this.shape = shape;
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite()); }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return shape; }
    }

    // ------------------------------------------------------------------ aquarium
    public static class Aquarium extends BaseEntityBlock {
        public Aquarium(Properties p) { super(p); }

        @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

        @Nullable @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new AquariumBE(pos, s); }

        @Override
        public InteractionResult use(BlockState s, Level l, BlockPos pos, Player p, InteractionHand h, BlockHitResult hit) {
            if (!(l.getBlockEntity(pos) instanceof AquariumBE be)) return InteractionResult.PASS;
            ItemStack held = p.getItemInHand(h);
            if (held.getItem() instanceof WildItems.FishItem) {
                for (int i = 0; i < be.fish.size(); i++) if (be.fish.get(i).isEmpty()) {
                    if (!l.isClientSide) {
                        be.fish.set(i, held.split(1));
                        be.changed();
                        l.playSound(null, pos, SoundEvents.BUCKET_EMPTY_FISH, SoundSource.BLOCKS, 1f, 1f);
                    }
                    return InteractionResult.sidedSuccess(l.isClientSide);
                }
                if (!l.isClientSide) p.displayClientMessage(Component.literal("L'aquarium est plein (3 poissons)"), true);
                return InteractionResult.CONSUME;
            }
            if (held.isEmpty() && p.isShiftKeyDown()) {
                for (int i = be.fish.size() - 1; i >= 0; i--) if (!be.fish.get(i).isEmpty()) {
                    if (!l.isClientSide) { p.setItemInHand(h, be.fish.get(i)); be.fish.set(i, ItemStack.EMPTY); be.changed(); }
                    return InteractionResult.sidedSuccess(l.isClientSide);
                }
            }
            return InteractionResult.PASS;
        }

        @Override
        public void onRemove(BlockState s, Level l, BlockPos pos, BlockState ns, boolean moved) {
            if (!s.is(ns.getBlock()) && l.getBlockEntity(pos) instanceof AquariumBE be)
                for (ItemStack f : be.fish) Containers.dropItemStack(l, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, f);
            super.onRemove(s, l, pos, ns, moved);
        }

        @Override public boolean propagatesSkylightDown(BlockState s, BlockGetter l, BlockPos p) { return true; }
    }

    public static class AquariumBE extends BlockEntity {
        public final NonNullList<ItemStack> fish = NonNullList.withSize(3, ItemStack.EMPTY);

        public AquariumBE(BlockPos pos, BlockState s) { super(RebirthPlus.AQUARIUM_BE.get(), pos, s); }

        void changed() {
            setChanged();
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }

        @Override protected void saveAdditional(CompoundTag t) { super.saveAdditional(t); ContainerHelper.saveAllItems(t, fish, true); }

        @Override public void load(CompoundTag t) { super.load(t); fish.replaceAll(x -> ItemStack.EMPTY); ContainerHelper.loadAllItems(t, fish); }

        @Override public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }

        @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    }

    // ------------------------------------------------------------------ bourriche (27 places)
    public static class Basket extends BaseEntityBlock {
        public Basket(Properties p) { super(p); }

        @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

        @Nullable @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new BasketBE(pos, s); }

        @Override
        public InteractionResult use(BlockState s, Level l, BlockPos pos, Player p, InteractionHand h, BlockHitResult hit) {
            if (!l.isClientSide && l.getBlockEntity(pos) instanceof BasketBE be) {
                p.openMenu(be);
                l.playSound(null, pos, SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 0.6f, 1.3f);
            }
            return InteractionResult.sidedSuccess(l.isClientSide);
        }

        @Override
        public void onRemove(BlockState s, Level l, BlockPos pos, BlockState ns, boolean moved) {
            if (!s.is(ns.getBlock()) && l.getBlockEntity(pos) instanceof BasketBE be) Containers.dropContents(l, pos, be);
            super.onRemove(s, l, pos, ns, moved);
        }
    }

    public static class BasketBE extends RandomizableContainerBlockEntity {
        private NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);

        public BasketBE(BlockPos pos, BlockState s) { super(RebirthPlus.BASKET_BE.get(), pos, s); }

        @Override protected NonNullList<ItemStack> getItems() { return items; }
        @Override protected void setItems(NonNullList<ItemStack> l) { items = l; }
        @Override protected Component getDefaultName() { return Component.literal("Bourriche"); }
        @Override protected AbstractContainerMenu createMenu(int id, Inventory inv) { return ChestMenu.threeRows(id, inv, this); }
        @Override public int getContainerSize() { return 27; }

        @Override protected void saveAdditional(CompoundTag t) { super.saveAdditional(t); if (!trySaveLootTable(t)) ContainerHelper.saveAllItems(t, items); }

        @Override public void load(CompoundTag t) {
            super.load(t);
            items = NonNullList.withSize(27, ItemStack.EMPTY);
            if (!tryLoadLootTable(t)) ContainerHelper.loadAllItems(t, items);
        }
    }

    public static DirectionProperty facing() { return BlockStateProperties.HORIZONTAL_FACING; }

    /** plante rare : pousse aussi sur le sable, la terre cuite et le netherrack */
    public static class RarePlant extends net.minecraft.world.level.block.FlowerBlock {
        public RarePlant(Properties p) { super(() -> net.minecraft.world.effect.MobEffects.NIGHT_VISION, 5, p); }

        @Override
        protected boolean mayPlaceOn(BlockState s, net.minecraft.world.level.BlockGetter l, BlockPos p) {
            return super.mayPlaceOn(s, l, p) || s.is(net.minecraft.tags.BlockTags.SAND) || s.is(net.minecraft.tags.BlockTags.TERRACOTTA)
                    || s.is(net.minecraft.world.level.block.Blocks.NETHERRACK) || s.is(net.minecraft.tags.BlockTags.NYLIUM) || s.is(net.minecraft.world.level.block.Blocks.SOUL_SOIL)
                    || s.is(net.minecraft.world.level.block.Blocks.SNOW_BLOCK) || s.is(net.minecraft.world.level.block.Blocks.STONE) || s.is(net.minecraft.world.level.block.Blocks.CALCITE);
        }
    }
}
