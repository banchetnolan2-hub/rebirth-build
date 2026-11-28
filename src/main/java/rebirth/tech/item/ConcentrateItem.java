package rebirth.tech.item;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import rebirth.tech.Reg;

/** Concentre de minerai : se souvient du lingot qu'il donnera a la fonderie. */
public class ConcentrateItem extends Item {
    public ConcentrateItem(Properties p) { super(p); }

    public static ItemStack of(Item ingot, int count) {
        ItemStack s = new ItemStack(Reg.CONCENTRATE.get(), count);
        s.getOrCreateTag().putString("ingot", BuiltInRegistries.ITEM.getKey(ingot).toString());
        return s;
    }

    public static Item ingot(ItemStack s) {
        if (!s.hasTag() || !s.getTag().contains("ingot")) return null;
        ResourceLocation id = ResourceLocation.tryParse(s.getTag().getString("ingot"));
        if (id == null) return null;
        Item i = BuiltInRegistries.ITEM.get(id);
        return i == Items.AIR ? null : i;
    }

    @Override
    public Component getName(ItemStack s) {
        Item i = ingot(s);
        if (i == null) return super.getName(s);
        return Component.translatable("item.rebirthtech.concentrate_of", new ItemStack(i).getHoverName());
    }

    public static int color(ItemStack s) {
        Item i = ingot(s);
        if (i == null) return 0xFFFFFF;
        if (i == Items.IRON_INGOT) return 0xE3D5CC;
        if (i == Items.GOLD_INGOT) return 0xFFD84A;
        if (i == Items.COPPER_INGOT) return 0xE77C56;
        if (i == Items.NETHERITE_SCRAP) return 0x6B4A44;
        String p = BuiltInRegistries.ITEM.getKey(i).getPath();
        if (p.contains("tin")) return 0xCFE3EA;
        if (p.contains("lead")) return 0x7B7FB0;
        if (p.contains("silver")) return 0xE8F0F5;
        if (p.contains("nickel")) return 0xDCD9A8;
        if (p.contains("zinc")) return 0xB8C9BE;
        if (p.contains("osmium")) return 0x9EC3D6;
        if (p.contains("uranium")) return 0x8FD16A;
        if (p.contains("aluminum") || p.contains("aluminium")) return 0xE6E6EA;
        int h = p.hashCode();
        return 0x808080 | (h & 0x7F7F7F);
    }
}
