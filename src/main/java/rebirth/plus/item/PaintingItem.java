package rebirth.plus.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import rebirth.plus.entity.PhotoPainting;

import javax.annotation.Nullable;
import java.util.List;

/** Tableau imprime depuis Photo ou Paint : clic droit sur un mur pour l'accrocher. */
public class PaintingItem extends Item {
    public PaintingItem(Properties p) { super(p); }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Direction dir = ctx.getClickedFace();
        if (dir.getAxis().isVertical()) return InteractionResult.FAIL;
        ItemStack st = ctx.getItemInHand();
        var t = st.getTag();
        if (t == null || t.getString("photo").isEmpty()) return InteractionResult.FAIL;
        BlockPos at = ctx.getClickedPos().relative(dir);
        Level level = ctx.getLevel();
        PhotoPainting e = new PhotoPainting(level, at, dir, t.getString("photo"), t.getInt("w"), t.getInt("h"));
        if (!e.survives()) {
            if (ctx.getPlayer() != null && !level.isClientSide)
                ctx.getPlayer().displayClientMessage(Component.literal("Pas assez de place sur ce mur pour un tableau " + e.bw + "×" + e.bh).withStyle(ChatFormatting.RED), true);
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            e.playPlacementSound();
            level.addFreshEntity(e);
        }
        if (ctx.getPlayer() == null || !ctx.getPlayer().getAbilities().instabuild) st.shrink(1);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        var t = stack.getTag();
        if (t != null) tip.add(Component.literal("Taille " + t.getInt("w") + "×" + t.getInt("h")).withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Clic droit sur un mur pour l'accrocher").withStyle(ChatFormatting.DARK_GRAY));
    }
}
