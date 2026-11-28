package rebirth.trade.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import rebirth.trade.server.TradeServer;

import javax.annotation.Nullable;
import java.util.List;

/** Un billet de RD (la monnaie de la Bourse). Clic droit : deposer sur son compte (accroupi : toute la pile). */
public class BilletItem extends Item {
    public final int value;

    public BilletItem(int value, Properties p) {
        super(p);
        this.value = value;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.literal("Billet de " + value + " RD");
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            int n = player.isShiftKeyDown() ? s.getCount() : 1;
            TradeServer.deposit(sp, (long) value * n);
            s.shrink(n);
        }
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Monnaie de la Bourse REBIRTH").withStyle(ChatFormatting.GOLD));
        tip.add(Component.literal("Clic droit : déposer sur ton compte").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Accroupi + clic droit : toute la pile").withStyle(ChatFormatting.GRAY));
    }
}
