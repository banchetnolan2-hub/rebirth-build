package rebirth.tech.client.os;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import rebirth.tech.RebirthTech;

import java.util.*;

/**
 * Style de la tablette et du PC (fond, couleurs, icones, widgets, coque...).
 * Tout est enregistre par REBIRTH+ ; sans REBIRTH+, on garde un style par defaut en memoire.
 */
public final class OsStyle {
    private static final Map<String, CompoundTag> LOCAL = new HashMap<>();

    private OsStyle() {}

    public static CompoundTag of(String dev) {
        if (RebirthTech.plus()) return Impl.of(dev);
        return LOCAL.computeIfAbsent(dev, d -> {
            CompoundTag t = new CompoundTag();
            t.putString("wp", "b:6"); t.putInt("acc", 0x06B6D4); t.putInt("zoom", 100); t.putBoolean("anim", true); t.putBoolean("snd", true);
            ListTag w = new ListTag();
            for (String s : new String[]{"clock", "tcoins", "energy", "machines"}) w.add(StringTag.valueOf(s));
            t.put("widgets", w);
            return t;
        });
    }

    public static void save(String dev, CompoundTag st) {
        if (RebirthTech.plus()) Impl.save(dev, st); else LOCAL.put(dev, st);
    }

    public static List<String> strings(CompoundTag t, String key) {
        List<String> out = new ArrayList<>();
        for (Tag x : t.getList(key, Tag.TAG_STRING)) out.add(x.getAsString());
        return out;
    }

    public static ListTag list(List<String> l) {
        ListTag t = new ListTag();
        for (String s : l) t.add(StringTag.valueOf(s));
        return t;
    }

    /** applis dans l'ordre choisi (les nouvelles a la fin), sans les cachees si hide */
    public static List<String> order(CompoundTag st, Collection<String> all, boolean hide) {
        List<String> o = new ArrayList<>();
        for (String s : strings(st, "order")) if (all.contains(s) && !o.contains(s)) o.add(s);
        for (String s : all) if (!o.contains(s)) o.add(s);
        if (hide) o.removeAll(strings(st, "hidden"));
        return o;
    }

    public static Font font(String dev) {
        return RebirthTech.plus() ? Impl.font(dev) : Minecraft.getInstance().font;
    }

    /** couleurs de la coque achetee, ou null */
    public static int[] skin(String dev) { return RebirthTech.plus() ? Impl.skin(dev) : null; }

    public static void wallpaper(GuiGraphics g, String dev, int x, int y, int w, int h, long now) {
        CompoundTag st = of(dev);
        if (RebirthTech.plus()) { Impl.wallpaper(g, st.getString("wp"), x, y, w, h, now, st.getBoolean("anim")); return; }
        g.fillGradient(x, y, x + w, y + h, 0xFF0B1022, 0xFF05060B);
    }

    /** fait connaitre a REBIRTH+ les applis de cet appareil (pour l'appli Personnaliser) */
    public static void registerApps(String dev, Map<String, String> apps) {
        if (RebirthTech.plus()) Impl.register(dev, apps);
    }

    private static final class Impl {
        static CompoundTag of(String dev) { return rebirth.plus.client.ClientStyle.of(dev); }

        static void save(String dev, CompoundTag st) { rebirth.plus.client.ClientStyle.save(dev, st); }

        static Font font(String dev) { return rebirth.plus.client.ClientStyle.font(dev); }

        static int[] skin(String dev) {
            var s = rebirth.plus.client.ClientStyle.skin(dev);
            return s == null ? null : new int[]{s.c1(), s.c2()};
        }

        static void wallpaper(GuiGraphics g, String wp, int x, int y, int w, int h, long now, boolean anim) {
            rebirth.plus.client.Wallpapers.draw(g, wp, x, y, w, h, now, anim);
        }

        static void register(String dev, Map<String, String> apps) {
            var m = rebirth.plus.Styles.APPS.get(dev);
            m.clear();
            m.putAll(apps);
        }
    }
}
