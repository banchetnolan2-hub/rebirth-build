package rebirth.tech.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import rebirth.tech.be.ConnectorBE;

import javax.annotation.Nullable;
import java.util.List;

/** Bobine de cable : clic droit sur un connecteur, puis sur un 2e (16 blocs max) pour tendre un fil. */
public class CoilItem extends Item {
    public CoilItem(Properties p) { super(p); }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        Level l = c.getLevel();
        BlockPos pos = c.getClickedPos();
        if (!(l.getBlockEntity(pos) instanceof ConnectorBE be)) return InteractionResult.PASS;
        if (l.isClientSide) return InteractionResult.SUCCESS;
        ItemStack st = c.getItemInHand();
        var tag = st.getOrCreateTag();
        var p = c.getPlayer();
        if (!tag.contains("from")) {
            tag.putLong("from", pos.asLong());
            if (p != null) p.displayClientMessage(Component.literal("Fil accroché : clique sur un 2e connecteur (16 blocs max)").withStyle(ChatFormatting.AQUA), true);
            return InteractionResult.CONSUME;
        }
        BlockPos from = BlockPos.of(tag.getLong("from"));
        tag.remove("from");
        if (from.equals(pos)) return InteractionResult.CONSUME;
        if (!(l.getBlockEntity(from) instanceof ConnectorBE a)) { if (p != null) p.displayClientMessage(Component.literal("Le 1er connecteur n'existe plus").withStyle(ChatFormatting.RED), true); return InteractionResult.CONSUME; }
        if (from.distSqr(pos) > ConnectorBE.RANGE * ConnectorBE.RANGE) { if (p != null) p.displayClientMessage(Component.literal("Trop loin : 16 blocs maximum").withStyle(ChatFormatting.RED), true); return InteractionResult.CONSUME; }
        boolean ok = a.link(pos) & be.link(from);
        if (p != null) p.displayClientMessage(Component.literal(ok ? "⚡ Câble aérien tendu !" : "Déjà relié (ou 6 fils maximum)").withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.YELLOW), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> t, TooltipFlag f) {
        t.add(Component.literal("Clic droit sur un connecteur, puis sur un autre").withStyle(ChatFormatting.GRAY));
        t.add(Component.literal("Attention : un fil sous tension pique !").withStyle(ChatFormatting.RED));
    }
}
