package rebirth.plus.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import javax.annotation.Nullable;
import java.util.List;

/** Telephone admin (dore) : reserve aux op, donne par /rbplus adminphone. Remplace le panneau F10. */
public class AdminPhoneItem extends Item {
    public AdminPhoneItem(Properties p) { super(p); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!player.hasPermissions(2)) {
            if (!level.isClientSide) player.displayClientMessage(Component.literal("Réservé aux admins").withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(player.getItemInHand(hand));
        }
        if (!level.isClientSide && player instanceof net.minecraft.server.level.ServerPlayer sp) rebirth.plus.server.Logic.syncMe(sp);
        if (level.isClientSide) DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> rebirth.plus.client.ClientHooks::openAdminPhone);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack s) { return true; }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Téléphone ADMIN").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        tip.add(Component.literal("Bourse, dons, joueurs, serveur, îles d'events, modération, journal").withStyle(ChatFormatting.GRAY));
    }
}
