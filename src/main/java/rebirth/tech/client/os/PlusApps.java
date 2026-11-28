package rebirth.tech.client.os;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import rebirth.tech.RebirthTech;

import java.util.ArrayList;
import java.util.List;

/** Les applis de REBIRTH+ (telephone) ouvertes dans une fenetre du PC ou sur la tablette. Ne sert que si REBIRTH+ est la. */
public final class PlusApps {
    public record Info(String id, String name, int color) {}

    private PlusApps() {}

    /** applis du telephone qu'on propose sur le PC (Reglages du telephone exclus) */
    public static List<Info> phoneApps() {
        List<Info> l = new ArrayList<>();
        if (RebirthTech.plus()) Impl.list(l);
        return l;
    }

    /** applis REBIRTH+ de la tablette : Bourse + boutiques Explo et Nature */
    public static List<Info> tabletApps() {
        List<Info> l = new ArrayList<>();
        if (RebirthTech.plus()) Impl.tablet(l);
        return l;
    }

    public static Object create(String device, String app) { return Impl.create(device, app); }

    /** nom et couleur d'une appli REBIRTH+ (null si inconnue) */
    public static Info info(String id) { return exists(id) ? Impl.info(id) : null; }

    /** l'appli existe dans REBIRTH+ (telephone, PC ou applis pro) */
    public static boolean exists(String id) { return RebirthTech.plus() && Impl.exists(id); }

    /** permet a une appli REBIRTH+ (ex. Metier) d'ouvrir une autre appli de l'appareil */
    public static void opener(Object view, java.util.function.Consumer<String> open) { if (RebirthTech.plus() && view != null) Impl.opener(view, open); }

    /** Wi-Fi a cette position (sans REBIRTH+ : toujours oui) */
    public static boolean wifi(String dim, double x, double y, double z) { return !RebirthTech.plus() || Impl.wifi(dim, x, y, z); }

    /** appli installee depuis le Store (sans REBIRTH+ : tout est installe) */
    public static boolean installed(String dev, String app) { return !RebirthTech.plus() || Impl.installed(dev, app); }

    public static void render(Object v, GuiGraphics g, int x, int y, int w, int h, int mx, int my) { ((rebirth.plus.client.apps.AppView) v).render(g, x, y, w, h, mx, my); }

    public static boolean click(Object v, double x, double y, int b) { return ((rebirth.plus.client.apps.AppView) v).mouseClicked(x, y, b); }

    public static boolean drag(Object v, double x, double y, int b) { return ((rebirth.plus.client.apps.AppView) v).mouseDragged(x, y, b); }

    public static boolean release(Object v, double x, double y, int b) { return ((rebirth.plus.client.apps.AppView) v).mouseReleased(x, y, b); }

    public static boolean scroll(Object v, double x, double y, double d) { return ((rebirth.plus.client.apps.AppView) v).mouseScrolled(x, y, d); }

    public static boolean key(Object v, int k, int s, int m) { return ((rebirth.plus.client.apps.AppView) v).keyPressed(k, s, m); }

    public static boolean chr(Object v, char c, int m) { return ((rebirth.plus.client.apps.AppView) v).charTyped(c, m); }

    public static boolean back(Object v) { return ((rebirth.plus.client.apps.AppView) v).back(); }

    public static String title(Object v) { return ((rebirth.plus.client.apps.AppView) v).title(); }

    public static void icon(GuiGraphics g, Font f, String app, int x, int y, int size) {
        rebirth.plus.client.apps.AppView.icon(g, f, rebirth.plus.client.apps.AppView.app(app), x, y, size);
    }

    /** donnees du joueur cote REBIRTH+ (pieces, niveau...) */
    public static CompoundTag me() { return RebirthTech.plus() ? Impl.me() : new CompoundTag(); }

    private static final class Impl {
        static void list(List<Info> l) {
            for (var a : rebirth.plus.client.apps.AppView.all())
                if (!a.id().equals("settings") && !a.id().equals("style")) l.add(new Info(a.id(), a.name(), a.color()));
            for (var a : rebirth.plus.client.apps.AppView.PC_ONLY) l.add(new Info(a.id(), a.name(), a.color()));
            for (var a : rebirth.plus.client.apps.AppView.PRO) l.add(new Info(a.id(), a.name(), a.color()));
        }

        static void tablet(List<Info> l) {
            for (String id : new String[]{"store", "bourse"}) {
                var b = rebirth.plus.client.apps.AppView.app(id);
                l.add(new Info(b.id(), b.name(), b.color()));
            }
            for (var a : rebirth.plus.client.apps.AppView.PRO) l.add(new Info(a.id(), a.name(), a.color()));
        }

        static Object create(String device, String app) { return new rebirth.plus.client.apps.AppView(device, app); }

        static Info info(String id) { var a = rebirth.plus.client.apps.AppView.app(id); return new Info(a.id(), a.name(), a.color()); }

        static boolean exists(String id) { return rebirth.plus.client.apps.AppView.app(id).id().equals(id); }

        static void opener(Object view, java.util.function.Consumer<String> open) { ((rebirth.plus.client.apps.AppView) view).opener = open; }

        static boolean wifi(String dim, double x, double y, double z) { return rebirth.plus.client.ClientState.wifiAt(dim, x, y, z); }

        static boolean installed(String dev, String app) { return rebirth.plus.Styles.installed(rebirth.plus.client.ClientStyle.of(dev), app); }

        static CompoundTag me() { return rebirth.plus.client.ClientState.me; }
    }
}
