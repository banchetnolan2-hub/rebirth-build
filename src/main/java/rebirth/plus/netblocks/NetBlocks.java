package rebirth.plus.netblocks;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import rebirth.plus.RebirthPlus;
import rebirth.plus.server.Network;

import javax.annotation.Nullable;
import java.util.List;

/** Blocs du reseau : antenne (admins) et repeteur Wi-Fi (joueurs). */
public final class NetBlocks {
    private NetBlocks() {}

    // ------------------------------------------------------------------ antenne
    public static class Antenna extends BaseEntityBlock {
        private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

        public Antenna(Properties p) { super(p); }

        @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }
        @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }
        @Nullable @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new AntennaBE(pos, s); }

        @Override
        public void onPlace(BlockState s, Level l, BlockPos pos, BlockState old, boolean moving) {
            super.onPlace(s, l, pos, old, moving);
            if (!old.is(this)) Network.setAntenna(l, pos, true);
        }

        @Override
        public void onRemove(BlockState s, Level l, BlockPos pos, BlockState ns, boolean moving) {
            if (!ns.is(this)) Network.setAntenna(l, pos, false);
            super.onRemove(s, l, pos, ns, moving);
        }
    }

    public static class AntennaBE extends BlockEntity {
        public AntennaBE(BlockPos pos, BlockState s) { super(RebirthPlus.ANTENNA_BE.get(), pos, s); }

        @Override
        public AABB getRenderBoundingBox() {
            BlockPos p = getBlockPos();
            return new AABB(p.getX() - 2, p.getY(), p.getZ() - 2, p.getX() + 3, p.getY() + 14, p.getZ() + 3);
        }
    }

    /** objet de l'antenne : seuls les admins peuvent la poser */
    public static class AntennaItem extends BlockItem {
        public AntennaItem(Block b, Properties p) { super(b, p); }

        @Override
        public InteractionResult place(BlockPlaceContext ctx) {
            if (ctx.getPlayer() != null && !ctx.getPlayer().hasPermissions(2)) {
                if (!ctx.getLevel().isClientSide) ctx.getPlayer().displayClientMessage(Component.literal("Seul un admin peut installer une antenne").withStyle(ChatFormatting.RED), true);
                return InteractionResult.FAIL;
            }
            for (int i = 1; i <= 13; i++) if (!ctx.getLevel().isEmptyBlock(ctx.getClickedPos().above(i)) && !ctx.getLevel().getBlockState(ctx.getClickedPos().above(i)).canBeReplaced()) {
                if (!ctx.getLevel().isClientSide && ctx.getPlayer() != null) ctx.getPlayer().displayClientMessage(Component.literal("Il faut 13 blocs libres au-dessus").withStyle(ChatFormatting.RED), true);
                return InteractionResult.FAIL;
            }
            return super.place(ctx);
        }

        @Override
        public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> tip, TooltipFlag f) {
            tip.add(Component.literal("Réservée aux admins").withStyle(ChatFormatting.GOLD));
            tip.add(Component.literal("4G : 100 blocs • 5G : 1000 blocs").withStyle(ChatFormatting.GRAY));
        }
    }

    // ------------------------------------------------------------------ repeteur Wi-Fi
    public static class Repeater extends Block {
        private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 7, 12);

        public Repeater(Properties p) { super(p); }

        @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }

        @Override
        public void onPlace(BlockState s, Level l, BlockPos pos, BlockState old, boolean moving) {
            super.onPlace(s, l, pos, old, moving);
            if (!old.is(this)) Network.setRepeater(l, pos, true);
        }

        @Override
        public void onRemove(BlockState s, Level l, BlockPos pos, BlockState ns, boolean moving) {
            if (!ns.is(this)) Network.setRepeater(l, pos, false);
            super.onRemove(s, l, pos, ns, moving);
        }

        @Override
        public net.minecraft.world.InteractionResult use(BlockState s, Level l, BlockPos pos, net.minecraft.world.entity.player.Player p, net.minecraft.world.InteractionHand h, net.minecraft.world.phys.BlockHitResult hit) {
            if (h != net.minecraft.world.InteractionHand.MAIN_HAND) return net.minecraft.world.InteractionResult.PASS;
            if (!l.isClientSide && p instanceof net.minecraft.server.level.ServerPlayer sp) Network.openRepeater(sp, pos);
            return net.minecraft.world.InteractionResult.sidedSuccess(l.isClientSide);
        }

        @Override
        public void setPlacedBy(Level l, BlockPos pos, BlockState s, @Nullable net.minecraft.world.entity.LivingEntity by, ItemStack st) {
            if (!l.isClientSide && by instanceof net.minecraft.world.entity.player.Player p) Network.repeaterOwner(l, pos, p.getGameProfile().getName());
        }

        @Override
        public void appendHoverText(ItemStack s, @Nullable BlockGetter l, List<Component> tip, TooltipFlag f) {
            tip.add(Component.literal("Clic droit : réglages et état du Wi-Fi").withStyle(ChatFormatting.YELLOW));
            tip.add(Component.literal("Wi-Fi pour PC, tablette et console (20 blocs)").withStyle(ChatFormatting.AQUA));
            tip.add(Component.literal("Doit être à 500 blocs max d'une antenne posée (celle du spawn ne compte pas)").withStyle(ChatFormatting.GRAY));
        }
    }
}
