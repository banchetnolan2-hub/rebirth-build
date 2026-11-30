package rebirth.tech.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import rebirth.tech.MachineType;
import rebirth.tech.Reg;
import rebirth.tech.be.MachineBE;
import rebirth.tech.data.TechData;
import rebirth.tech.logic.Multiblock;

import java.util.List;

public class MachineBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public final MachineType type;

    public MachineBlock(MachineType type) {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f, 10f).sound(SoundType.METAL)
                .requiresCorrectToolForDrops().noOcclusion().lightLevel(s -> s.getValue(LIT) ? 9 : 4));
        this.type = type;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, LIT); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }

    @Override
    public BlockState mirror(BlockState s, Mirror m) { return s.rotate(m.getRotation(s.getValue(FACING))); }

    @Override
    public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

    private static final net.minecraft.world.phys.shapes.VoxelShape PAD = Block.box(0, 0, 0, 16, 4, 16);
    private static final net.minecraft.world.phys.shapes.VoxelShape SOLAR = Block.box(0, 0, 0, 16, 8, 16);
    private static final net.minecraft.world.phys.shapes.VoxelShape TESLA = net.minecraft.world.phys.shapes.Shapes.or(Block.box(1, 0, 1, 15, 6, 15), Block.box(5, 6, 5, 11, 16, 11));

    @Override
    public net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, net.minecraft.world.phys.shapes.CollisionContext c) {
        return switch (type) {
            case TELEPORTER, DRONE, ELEVATOR -> PAD;
            case FLOAT_SOLAR -> SOLAR;
            case SOLAR, SOLAR_ADV -> SOLAR;
            case TESLA -> TESLA;
            default -> net.minecraft.world.phys.shapes.Shapes.block();
        };
    }

    @Override
    public boolean propagatesSkylightDown(BlockState s, BlockGetter l, BlockPos p) { return type == MachineType.TELEPORTER || type == MachineType.TESLA || type == MachineType.WIND || type == MachineType.DRONE || type == MachineType.ELEVATOR; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new MachineBE(type, pos, state); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> t) {
        return level.isClientSide ? null : createTickerHelper(t, Reg.MACHINE_BE.get(type).get(), MachineBE::serverTick);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        if (level.isClientSide || !(by instanceof Player p)) return;
        if (level.getBlockEntity(pos) instanceof MachineBE be) {
            be.setOwner(p);
            TechData d = TechData.get();
            d.of(p.getUUID()).name = p.getGameProfile().getName();
            d.addMachine(p.getUUID(), type.id, level.dimension().location().toString(), pos);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock())) {
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof MachineBE be) {
                be.dropContents(level);
                TechData.get().removeMachine(level.dimension().location().toString(), pos);
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof MachineBE be) || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        if ((type == MachineType.TELEPORTER || type == MachineType.DRONE) && held.is(Reg.LINK_CARD.get())) {
            String dim = level.dimension().location().toString();
            var tag = held.getOrCreateTag();
            if (!tag.contains("pos")) {
                tag.putLong("pos", pos.asLong()); tag.putString("dim", dim);
                sp.displayClientMessage(Component.literal("\u2714 T\u00e9l\u00e9porteur m\u00e9moris\u00e9 \u2014 clic droit sur le 2e pour les relier").withStyle(ChatFormatting.AQUA), true);
            } else {
                BlockPos other = BlockPos.of(tag.getLong("pos"));
                String odim = tag.getString("dim");
                var olvl = sp.server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, new net.minecraft.resources.ResourceLocation(odim)));
                if (other.equals(pos) && odim.equals(dim)) return InteractionResult.CONSUME;
                if (olvl != null && olvl.getBlockEntity(other) instanceof MachineBE ob && ob.type == type) {
                    be.link(odim, other);
                    ob.link(dim, pos);
                    held.setTag(null);
                    sp.displayClientMessage(Component.literal("\u26A1 T\u00e9l\u00e9porteurs reli\u00e9s !").withStyle(ChatFormatting.GREEN), true);
                    level.playSound(null, pos, Reg.SND_TELEPORT.get(), net.minecraft.sounds.SoundSource.BLOCKS, 0.6f, 1.6f);
                } else {
                    held.setTag(null);
                    sp.displayClientMessage(Component.literal("\u2716 Le t\u00e9l\u00e9porteur m\u00e9moris\u00e9 n'existe plus").withStyle(ChatFormatting.RED), true);
                }
            }
            return InteractionResult.CONSUME;
        }
        if (held.getItem() instanceof rebirth.tech.item.SkinKit kit) {
            boolean mine = be.owner() == null || be.owner().equals(sp.getUUID()) || sp.hasPermissions(2);
            if (!mine) { sp.displayClientMessage(Component.literal("\u2716 Ce n'est pas ta machine").withStyle(ChatFormatting.RED), true); return InteractionResult.CONSUME; }
            var sk = rebirth.tech.item.SkinKit.SKINS.get(kit.skin);
            if (sk != null && !TechData.get().of(sp.getUUID()).done.contains(sk.node()) && !sp.isCreative()) {
                sp.displayClientMessage(Component.literal("\u2716 Recherche requise : apparence " + sk.name()).withStyle(ChatFormatting.RED), true);
                return InteractionResult.CONSUME;
            }
            if (be.skin.equals(kit.skin)) return InteractionResult.CONSUME;
            be.setSkin(kit.skin);
            if (!sp.isCreative()) held.shrink(1);
            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.DYE_USE, net.minecraft.sounds.SoundSource.BLOCKS, 1f, 1f);
            sp.displayClientMessage(Component.literal(sk == null ? "\u2714 Apparence d'origine" : "\u2714 Nouvelle apparence : " + sk.name()).withStyle(ChatFormatting.AQUA), true);
            return InteractionResult.CONSUME;
        }
        if (type == MachineType.ASSEMBLY_LINE && !be.lineFormed(level))
            sp.displayClientMessage(Component.literal("La cha\u00eene de montage a besoin de 3 tapis roulants align\u00e9s derri\u00e8re elle").withStyle(ChatFormatting.GOLD), true);
        if (type.multiblock()) {
            List<Multiblock.Missing> miss = Multiblock.check(level, pos, state.getValue(FACING), type);
            if (!miss.isEmpty()) {
                hologram((ServerLevel) level, sp, miss);
                Multiblock.Missing m = miss.get(0);
                String what = m.expected() == null ? "de l'air (vide)" : m.expected().getName().getString();
                sp.displayClientMessage(Component.literal("Structure incomplète : " + miss.size() + " bloc(s) à corriger. Il manque par ex. " + what
                        + " en " + m.pos().getX() + " " + m.pos().getY() + " " + m.pos().getZ()).withStyle(ChatFormatting.GOLD), false);
                if (player.isShiftKeyDown()) return InteractionResult.CONSUME;
            }
        }
        NetworkHooks.openScreen(sp, be, pos);
        return InteractionResult.CONSUME;
    }

    private static final DustParticleOptions WRONG = new DustParticleOptions(new Vector3f(1f, 0.2f, 0.2f), 1.2f);

    private static void hologram(ServerLevel lvl, ServerPlayer p, List<Multiblock.Missing> miss) {
        for (Multiblock.Missing m : miss) {
            double x = m.pos().getX() + 0.5, y = m.pos().getY() + 0.5, z = m.pos().getZ() + 0.5;
            if (m.wrong()) lvl.sendParticles(p, WRONG, true, x, y, z, 6, 0.25, 0.25, 0.25, 0);
            else if (m.expected() != null) lvl.sendParticles(p, ParticleTypes.END_ROD, true, x, y, z, 2, 0.2, 0.2, 0.2, 0);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.rebirthtech." + type.id).withStyle(ChatFormatting.GRAY));
    }
}
