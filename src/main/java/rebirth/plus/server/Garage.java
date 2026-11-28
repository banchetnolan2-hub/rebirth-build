package rebirth.plus.server;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import rebirth.plus.data.PlayerData;

import java.util.List;
import java.util.Map;

/** v5 : appli Garage — bateaux et avions des mods (Small Ships, Simple Planes, Immersive Aircraft) : plus de craft, achat en pieces. */
public final class Garage {
    private Garage() {}

    public static final List<String> MODS = List.of("smallships", "simpleplanes", "immersive_aircraft");
    public static final Map<String, String> NAMES = Map.of("smallships", "Bateaux (Small Ships)", "simpleplanes", "Avions (Simple Planes)", "immersive_aircraft", "Aéronefs (Immersive Aircraft)");

    public static boolean vehicle(ResourceLocation id) {
        if (id == null || !MODS.contains(id.getNamespace())) return false;
        String p = id.getPath();
        return switch (id.getNamespace()) {
            case "smallships" -> p.endsWith("_cog") || p.endsWith("_brigg") || p.endsWith("_galley") || p.endsWith("_drakkar");
            case "simpleplanes" -> (p.endsWith("plane") || p.endsWith("helicopter") || p.endsWith("copter")) && !p.contains("workbench");
            default -> List.of("airship", "cargo_airship", "warship", "biplane", "gyrodyne", "quadrocopter", "bamboo_hopper").contains(p);
        };
    }

    /** v6 : -30 % sur tous les vehicules */
    public static int price(ResourceLocation id) { return (int) (Math.round(basePrice(id) * 0.7 / 10.0) * 10); }

    static int basePrice(ResourceLocation id) {
        String p = id.getPath();
        if (p.endsWith("_cog")) return 200;
        if (p.endsWith("_brigg")) return 800;
        if (p.endsWith("_galley")) return 1200;
        if (p.endsWith("_drakkar")) return 1500;
        return switch (p) {
            case "bamboo_hopper" -> 1500;
            case "quadrocopter" -> 2000;
            case "gyrodyne" -> 2500;
            case "biplane" -> 3000;
            case "airship" -> 3500;
            case "cargo_airship" -> 4500;
            case "warship" -> 5000;
            default -> p.contains("large") || p.contains("cargo") ? 4000 : p.contains("helicopter") ? 3500 : 2500;
        };
    }

    static void buy(ServerPlayer p, PlayerData d, CompoundTag a) {
        ResourceLocation id = ResourceLocation.tryParse(a.getString("id"));
        if (!vehicle(id) || !BuiltInRegistries.ITEM.containsKey(id)) return;
        int cost = price(id);
        if (d.coins < cost) { Logic.notify(p, "toast", "Pas assez de pièces", "Il te faut " + Logic.coins(cost), 0xFF5A5A, "✖"); return; }
        d.coins -= cost;
        ItemStack s = new ItemStack(BuiltInRegistries.ITEM.get(id));
        d.addBank("-" + cost + "  Garage : " + s.getHoverName().getString());
        if (!p.getInventory().add(s)) p.drop(s, false);
        Logic.notify(p, "big", "Nouveau véhicule !", s.getHoverName().getString() + " est dans ton inventaire", 0x0EA5E9, "✈");
        AdminLog.log(d.name + " achete au Garage : " + id);
        Logic.dirty();
        Logic.syncMe(p);
    }
}
