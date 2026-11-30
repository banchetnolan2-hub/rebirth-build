package rebirth.tech.compat;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URI;

/**
 * v9 : lien avec WaterFrames (ecrans) et WaterMedia (lecteur audio), par reflexion :
 * si les mods ne sont pas la, rien ne plante, la sono reste juste muette / les ecrans ne bougent pas.
 */
public final class WaterCompat {
    private WaterCompat() {}

    /** serveur : met un lien sur un ecran WaterFrames (url null = on l'arrete) ; true si c'etait bien un ecran */
    public static boolean setScreen(BlockEntity be, String url, boolean on) {
        var id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType());
        if (id == null || !id.getNamespace().equals("waterframes")) return false;
        try {
            Field df = be.getClass().getField("data");
            Object data = df.get(be);
            Class<?> dc = data.getClass();
            if (url != null) dc.getField("uri").set(data, new URI(url));
            dc.getField("active").setBoolean(data, on);
            dc.getField("paused").setBoolean(data, false);
            dc.getField("tick").setInt(data, 0);
            try { dc.getField("loop").setBoolean(data, false); } catch (NoSuchFieldException ignored) {}
            try {
                Method m = be.getClass().getMethod("setDirty");
                m.invoke(be);
            } catch (NoSuchMethodException e) {
                be.setChanged();
            }
            if (be.getLevel() != null) be.getLevel().sendBlockUpdated(be.getBlockPos(), be.getBlockState(), be.getBlockState(), 3);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
