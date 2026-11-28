package rebirth.tech.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import rebirth.tech.Reg;
import rebirth.tech.games.GameInfo;

import java.util.List;

/** Cartouche de jeu pour la Console (le jeu est dans le NBT "game"). */
public class CartridgeItem extends Item {
    public CartridgeItem(Properties p) { super(p); }

    public static String game(ItemStack s) { return s.hasTag() ? s.getTag().getString("game") : ""; }

    public static ItemStack of(String game) {
        ItemStack s = new ItemStack(Reg.CARTRIDGE.get());
        s.getOrCreateTag().putString("game", game);
        return s;
    }

    public static int color(ItemStack s) {
        GameInfo g = GameInfo.get(game(s));
        return g == null ? 0x6B7280 : g.color() & 0xFFFFFF;
    }

    @Override
    public Component getName(ItemStack s) {
        GameInfo g = GameInfo.get(game(s));
        return Component.literal(g == null ? "Cartouche vierge" : "Cartouche : " + g.name());
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> tip, TooltipFlag f) {
        GameInfo g = GameInfo.get(game(s));
        if (g == null) return;
        tip.add(Component.literal(g.desc()).withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal(g.min() == g.max() ? g.min() + " joueurs" : g.min() + " à " + g.max() + " joueurs").withStyle(ChatFormatting.AQUA));
        tip.add(Component.literal("Clic droit sur une Console pour l'insérer").withStyle(ChatFormatting.DARK_GRAY));
    }
}
