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

public class PhoneItem extends Item {
    public final boolean five;

    public PhoneItem(Properties p) { this(p, false); }

    public PhoneItem(Properties p, boolean five) { super(p); this.five = five; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> rebirth.plus.client.ClientHooks::openPhone);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Clic droit pour l'allumer").withStyle(ChatFormatting.GRAY));
        if (five) tip.add(Component.literal("5G : toutes les applis, antenne captée à 1000 blocs").withStyle(ChatFormatting.LIGHT_PURPLE));
        else {
            tip.add(Component.literal("4G : Carte et Messages, antenne captée à 100 blocs").withStyle(ChatFormatting.DARK_PURPLE));
            tip.add(Component.literal("Achète un téléphone 5G dans l'appli Boutique").withStyle(ChatFormatting.GRAY));
        }
    }
}
