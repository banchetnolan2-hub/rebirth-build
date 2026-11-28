package rebirth.plus.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import rebirth.plus.Styles;

import java.lang.reflect.Field;
import java.util.List;
import java.util.function.Function;

/** Le style de chaque appareil vu du client (copie de ce que le serveur a enregistre). */
public final class ClientStyle {
    private ClientStyle() {}

    public static CompoundTag of(String dev) {
        return Styles.clean(dev, ClientState.me.getCompound("styles").getCompound(dev));
    }

    /** enregistre le style (tout de suite en local, puis sur le serveur) */
    public static void save(String dev, CompoundTag style) {
        CompoundTag st = ClientState.me.getCompound("styles");
        st.put(dev, Styles.clean(dev, style));
        ClientState.me.put("styles", st);
        CompoundTag t = new CompoundTag();
        t.putString("dev", dev); t.put("s", style);
        ClientHooks.action("style", t);
    }

    public static int accent(String dev) { return 0xFF000000 | of(dev).getInt("acc"); }

    public static boolean light(String dev) { return of(dev).getBoolean("light"); }

    public static boolean anim(String dev) { return of(dev).getBoolean("anim"); }

    public static boolean sounds(String dev) { return of(dev).getBoolean("snd"); }

    public static List<String> widgets(String dev) { return Styles.strings(of(dev), "widgets"); }

    public static Styles.Skin skin(String dev) { return Styles.SKINS.get(of(dev).getString("skin")); }

    // ------------------------------------------------------------------ police
    private static Font uniform;
    private static boolean tried;

    /** police choisie : 0 = Minecraft, 1 = Unicode (plus fine) */
    public static Font font(String dev) {
        Font base = Minecraft.getInstance().font;
        if (of(dev).getInt("font") != 1) return base;
        if (!tried) {
            tried = true;
            try {
                // la police "uniform" de Minecraft : on reprend la fonction interne de la police normale
                for (Field f : Font.class.getDeclaredFields()) {
                    if (f.getType() == Function.class) {
                        f.setAccessible(true);
                        @SuppressWarnings("unchecked")
                        Function<ResourceLocation, Object> fn = (Function<ResourceLocation, Object>) f.get(base);
                        ResourceLocation u = new ResourceLocation("minecraft", "uniform");
                        uniform = newFont(fn, u);
                        break;
                    }
                }
            } catch (Throwable ignored) { uniform = null; }
        }
        return uniform == null ? base : uniform;
    }

    private static Font newFont(Function<ResourceLocation, Object> fn, ResourceLocation u) {
        return new Font(id -> (net.minecraft.client.gui.font.FontSet) fn.apply(u), false);
    }
}
