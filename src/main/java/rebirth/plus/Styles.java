package rebirth.plus;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.*;

/**
 * Personnalisation des appareils (telephone, tablette, PC) : un style par appareil,
 * enregistre cote serveur dans les donnees du joueur.
 */
public final class Styles {
    private Styles() {}

    public static final String[] DEVICES = {"phone", "tablet", "pc"};

    /** couleurs d'accent proposees */
    public static final int[] ACCENTS = {0x8B5CF6, 0x3B82F6, 0x06B6D4, 0x10B981, 0x84CC16, 0xF59E0B, 0xF97316, 0xF43F5E, 0xEC4899, 0xE5E7EB};

    /** fonds integres (dessines par le code) : b:0 .. b:(n-1) */
    public static final String[] BUILTIN = {"Néon", "Aurore", "Coucher de soleil", "Océan", "Forêt", "Nuit étoilée", "Grille rétro", "Lave", "Bonbon", "Minimal",
            // v7 : fonds exclusifs (passe de saison et succes), visibles seulement quand on les a
            "Arène dorée", "Galaxie REBIRTH", "Combat", "Tour du monde", "Druide"};
    /** les fonds a partir de cet index se gagnent (passe / succes) */
    public static final int EXCLUSIVE_FROM = 10;

    /** widgets disponibles par appareil : id -> nom */
    public static final Map<String, Map<String, String>> WIDGETS = new LinkedHashMap<>();

    /** applis de chaque appareil (pour l'ordre et le masquage des icones) : id -> nom ; tablette/PC remplis par REBIRTH TECH */
    public static final Map<String, Map<String, String>> APPS = new LinkedHashMap<>();

    static {
        Map<String, String> ph = new LinkedHashMap<>();
        ph.put("clock", "Grande horloge"); ph.put("coins", "Mes pièces"); ph.put("level", "Mon niveau");
        ph.put("msgs", "Messages non lus"); ph.put("radio", "Radio en cours"); ph.put("pos", "Ma position"); ph.put("daytime", "Heure du jeu");
        WIDGETS.put("phone", ph);
        Map<String, String> os = new LinkedHashMap<>();
        os.put("clock", "Horloge"); os.put("tcoins", "Tech coins"); os.put("energy", "Énergie produite"); os.put("machines", "Machines");
        os.put("contracts", "Contrats"); os.put("coins", "Pièces REBIRTH+"); os.put("level", "Mon niveau");
        WIDGETS.put("tablet", os);
        WIDGETS.put("pc", new LinkedHashMap<>(os));
        for (String d : DEVICES) APPS.put(d, new LinkedHashMap<>());
    }

    // ------------------------------------------------------------------ coques et couleurs d'appareil (achetees en pieces)
    public record Skin(String id, String name, String device, int c1, int c2, int price) {}

    public static final Map<String, Skin> SKINS = new LinkedHashMap<>();

    private static void s(String id, String name, String dev, int c1, int c2, int price) { SKINS.put(id, new Skin(id, name, dev, c1, c2, price)); }

    static {
        s("skin_phone_carbone", "Coque carbone", "phone", 0xFF2E2E33, 0xFF0C0C0E, 150);
        s("skin_phone_menthe", "Coque menthe", "phone", 0xFF5EEAD4, 0xFF0F766E, 250);
        s("skin_phone_corail", "Coque corail", "phone", 0xFFFDA4AF, 0xFFBE123C, 250);
        s("skin_phone_neon", "Coque néon", "phone", 0xFF22D3EE, 0xFFFF2E88, 400);
        s("skin_phone_glace", "Coque glace", "phone", 0xFFE0F2FE, 0xFF7DD3FC, 400);
        s("skin_phone_lave", "Coque lave", "phone", 0xFFFB923C, 0xFF7F1D1D, 500);
        s("skin_phone_or", "Coque en or", "phone", 0xFFFDE68A, 0xFFB45309, 900);
        s("skin_tablet_carbone", "Coque carbone", "tablet", 0xFF2E2E33, 0xFF0C0C0E, 200);
        s("skin_tablet_ocean", "Coque océan", "tablet", 0xFF60A5FA, 0xFF1E3A8A, 300);
        s("skin_tablet_foret", "Coque forêt", "tablet", 0xFF86EFAC, 0xFF14532D, 300);
        s("skin_tablet_neon", "Coque néon", "tablet", 0xFF22D3EE, 0xFFFF2E88, 450);
        s("skin_tablet_or", "Coque en or", "tablet", 0xFFFDE68A, 0xFFB45309, 1000);
        s("skin_pc_blanc", "PC blanc", "pc", 0xFFF3F4F6, 0xFFB8BEC9, 250);
        s("skin_pc_violet", "PC violet néon", "pc", 0xFFA78BFA, 0xFF3B0764, 350);
        s("skin_pc_rouge", "PC rouge gamer", "pc", 0xFFF87171, 0xFF450A0A, 350);
        s("skin_pc_bois", "PC bois", "pc", 0xFFD6A46B, 0xFF6B3E1E, 450);
        s("skin_pc_or", "PC en or", "pc", 0xFFFDE68A, 0xFFB45309, 1200);
        // v7 : coques exclusives (passe de saison et succes) — prix 0 = pas en vente
        s("skin_phone_saison", "Coque Saison 1", "phone", 0xFFC084FC, 0xFF1E1B4B, 0);
        s("skin_phone_diamant", "Coque diamant", "phone", 0xFFA5F3FC, 0xFF0E7490, 0);
        s("skin_tablet_saison", "Coque Saison 1", "tablet", 0xFFC084FC, 0xFF1E1B4B, 0);
        s("skin_pc_saison", "PC Saison 1", "pc", 0xFFC084FC, 0xFF1E1B4B, 0);
    }

    // ------------------------------------------------------------------ valeurs par defaut et nettoyage
    public static CompoundTag defaults(String dev) {
        CompoundTag t = new CompoundTag();
        t.putString("wp", dev.equals("phone") ? "b:0" : dev.equals("tablet") ? "b:3" : "b:6");
        t.putInt("acc", dev.equals("phone") ? 0x8B5CF6 : 0x06B6D4);
        t.putBoolean("light", false);
        t.put("order", new ListTag());
        t.put("hidden", new ListTag());
        ListTag w = new ListTag();
        if (dev.equals("phone")) w.add(StringTag.valueOf("clock"));
        else { w.add(StringTag.valueOf("clock")); w.add(StringTag.valueOf("tcoins")); w.add(StringTag.valueOf("energy")); if (dev.equals("pc")) w.add(StringTag.valueOf("machines")); }
        t.put("widgets", w);
        t.putInt("zoom", 100);
        t.putBoolean("anim", true);
        t.putBoolean("snd", true);
        t.putInt("font", 0);
        t.putString("skin", "");
        ListTag inst = new ListTag();
        for (String a : DEFAULT_APPS.get(dev)) inst.add(StringTag.valueOf(a));
        t.put("inst", inst);
        return t;
    }

    /** applis installees d'office (le reste s'installe depuis le Store) */
    public static final Map<String, List<String>> DEFAULT_APPS = Map.of(
            "phone", List.of("store", "settings", "msgs", "map"),
            "tablet", List.of("store", "settings", "metier"),
            "pc", List.of("store", "settings", "msgs", "map", "metier"));

    /** toujours la : on ne peut pas les desinstaller */
    public static final Set<String> SYSTEM_APPS = Set.of("store", "settings", "style", "phone", "goals");

    public static boolean installed(CompoundTag style, String app) {
        return SYSTEM_APPS.contains(app) || app.startsWith("a_") || strings(style, "inst").contains(app);
    }

    /** fusionne un style recu avec les valeurs par defaut, en bornant tout (cote serveur et client) */
    public static CompoundTag clean(String dev, CompoundTag in) {
        CompoundTag t = defaults(dev);
        if (in == null) return t;
        if (in.contains("wp")) { String wp = in.getString("wp"); if (wp.length() <= 40 && (wp.startsWith("b:") || wp.startsWith("u:"))) t.putString("wp", wp); }
        if (in.contains("acc")) t.putInt("acc", in.getInt("acc") & 0xFFFFFF);
        if (in.contains("light")) t.putBoolean("light", in.getBoolean("light"));
        if (in.contains("order")) t.put("order", list(in, "order", 40));
        if (in.contains("hidden")) t.put("hidden", list(in, "hidden", 40));
        if (in.contains("widgets")) t.put("widgets", list(in, "widgets", 8));
        if (in.contains("zoom")) t.putInt("zoom", Math.max(70, Math.min(130, in.getInt("zoom"))));
        if (in.contains("anim")) t.putBoolean("anim", in.getBoolean("anim"));
        if (in.contains("snd")) t.putBoolean("snd", in.getBoolean("snd"));
        if (in.contains("font")) t.putInt("font", Math.max(0, Math.min(1, in.getInt("font"))));
        if (in.contains("skin")) t.putString("skin", in.getString("skin"));
        if (in.contains("inst")) t.put("inst", list(in, "inst", 80));
        return t;
    }

    private static ListTag list(CompoundTag in, String key, int max) {
        ListTag out = new ListTag();
        Set<String> seen = new HashSet<>();
        for (Tag x : in.getList(key, Tag.TAG_STRING)) {
            String s = x.getAsString();
            if (s.length() <= 40 && seen.add(s) && out.size() < max) out.add(StringTag.valueOf(s));
        }
        return out;
    }

    public static List<String> strings(CompoundTag t, String key) {
        List<String> out = new ArrayList<>();
        for (Tag x : t.getList(key, Tag.TAG_STRING)) out.add(x.getAsString());
        return out;
    }

    /** ordre final des applis d'un appareil : ordre choisi puis applis nouvelles, sans les cachees si hideHidden */
    public static List<String> appOrder(String dev, CompoundTag style, Collection<String> all, boolean hideHidden) {
        List<String> order = new ArrayList<>();
        for (String s : strings(style, "order")) if (all.contains(s) && !order.contains(s)) order.add(s);
        for (String s : all) if (!order.contains(s)) order.add(s);
        if (hideHidden) order.removeAll(strings(style, "hidden"));
        return order;
    }
}
