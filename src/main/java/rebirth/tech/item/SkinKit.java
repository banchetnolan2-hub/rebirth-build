package rebirth.tech.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** v9 : kit de peinture. Clic droit sur une de tes machines = elle change d'apparence. */
public class SkinKit extends Item {
    public record Skin(String id, String name, int color, String node) {}

    public static final Map<String, Skin> SKINS = new LinkedHashMap<>();

    static {
        SKINS.put("gold", new Skin("gold", "Doré", 0xFFD36B, "skin_gold"));
        SKINS.put("carbon", new Skin("carbon", "Carbone", 0x5A5F6E, "skin_carbon"));
        SKINS.put("retro", new Skin("retro", "Rétro", 0xD8B48A, "skin_retro"));
        SKINS.put("ice", new Skin("ice", "Glace", 0xA8E6FF, "skin_ice"));
        SKINS.put("rose", new Skin("rose", "Rose bonbon", 0xFF9EC8, "skin_rose"));
    }

    /** "" = kit de nettoyage (rend l'apparence d'origine) */
    public final String skin;

    public SkinKit(String skin, Properties p) { super(p); this.skin = skin; }

    public static int color(String skin) {
        Skin s = SKINS.get(skin);
        return s == null ? -1 : s.color();
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        Skin s = SKINS.get(skin);
        tip.add(Component.literal(s == null ? "Rend l'apparence d'origine à une machine" : "Apparence « " + s.name() + " » pour une machine").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Clic droit sur une de tes machines").withStyle(ChatFormatting.DARK_GRAY));
    }
}
