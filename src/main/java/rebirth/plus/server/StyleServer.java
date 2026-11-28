package rebirth.plus.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import rebirth.plus.Styles;
import rebirth.plus.data.PlayerData;
import rebirth.plus.data.RebirthData;
import rebirth.plus.net.Net;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.*;

/** Cote serveur de la personnalisation : styles, coques, fonds d'ecran partages. */
public final class StyleServer {
    public static final int MAX_BYTES = 30000, MAX_SIDE = 256, PER_PLAYER = 4, TOTAL = 80;

    private StyleServer() {}

    static void handle(ServerPlayer p, PlayerData d, String action, CompoundTag a) {
        switch (action) {
            case "style" -> {
                String dev = a.getString("dev");
                if (!Arrays.asList(Styles.DEVICES).contains(dev)) return;
                CompoundTag st = Styles.clean(dev, a.getCompound("s"));
                String skin = st.getString("skin");
                Styles.Skin sk = Styles.SKINS.get(skin);
                if (!skin.isEmpty() && (sk == null || !sk.device().equals(dev) || !d.owned.contains(skin))) st.putString("skin", "");
                d.styles.put(dev, st);
                Logic.dirty();
                Logic.syncMe(p);
                paint(p);
            }
            case "buy_skin" -> {
                Styles.Skin sk = Styles.SKINS.get(a.getString("id"));
                if (sk == null || d.owned.contains(sk.id()) || sk.price() <= 0) return;
                if (d.coins < sk.price()) { Logic.notify(p, "toast", "Pas assez de pièces", "Il te faut " + Logic.coins(sk.price()), 0xFF5A5A, "✖"); return; }
                d.coins -= sk.price(); d.owned.add(sk.id()); d.addBank("-" + sk.price() + "  Achat : " + sk.name());
                CompoundTag st = Styles.clean(sk.device(), d.styles.get(sk.device()));
                st.putString("skin", sk.id());
                d.styles.put(sk.device(), st);
                Logic.dirty();
                Logic.notify(p, "toast", "Achat réussi", sk.name() + " — déjà posée !", sk.c1() & 0xFFFFFF, "✦");
                Logic.syncMe(p);
                paint(p);
            }
            case "wp_up" -> upload(p, d, a.getString("name"), a.getByteArray("png"));
            case "wp_list" -> Net.to(p, new Net.Sync("wps", list()));
            case "wp_get" -> {
                RebirthData.Wallpaper w = Logic.data().wallpapers.get(a.getString("id"));
                if (w == null) return;
                CompoundTag t = new CompoundTag();
                t.putString("id", w.id()); t.putByteArray("png", w.png());
                Net.to(p, new Net.Sync("wp", t));
            }
            case "wp_del" -> {
                RebirthData.Wallpaper w = Logic.data().wallpapers.get(a.getString("id"));
                if (w == null || !(w.owner().equals(p.getStringUUID()) || p.hasPermissions(2))) return;
                Logic.data().wallpapers.remove(w.id());
                Logic.dirty();
                Net.all(new Net.Sync("wps", list()));
            }
            default -> {}
        }
    }

    private static void upload(ServerPlayer p, PlayerData d, String name, byte[] png) {
        if (png == null || png.length < 20 || png.length > MAX_BYTES) { Logic.notify(p, "toast", "Fond refusé", "Image trop lourde (30 Ko max une fois réduite)", 0xFF5A5A, "✖"); return; }
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(png));
            if (img == null || img.getWidth() > MAX_SIDE || img.getHeight() > MAX_SIDE || img.getWidth() < 8 || img.getHeight() < 8) throw new IllegalArgumentException();
        } catch (Exception e) {
            Logic.notify(p, "toast", "Fond refusé", "Ce fichier n'est pas un PNG valide", 0xFF5A5A, "✖");
            return;
        }
        name = name == null ? "Fond" : name.replaceAll("[^\\p{L}\\p{N} _\\-']", "").trim();
        if (name.isEmpty()) name = "Fond";
        if (name.length() > 24) name = name.substring(0, 24);
        Map<String, RebirthData.Wallpaper> all = Logic.data().wallpapers;
        // on garde au plus PER_PLAYER fonds par joueur et TOTAL au total : le plus ancien part
        List<String> mine = new ArrayList<>();
        for (RebirthData.Wallpaper w : all.values()) if (w.owner().equals(p.getStringUUID())) mine.add(w.id());
        while (mine.size() >= PER_PLAYER) all.remove(mine.remove(0));
        while (all.size() >= TOTAL) all.remove(all.keySet().iterator().next());
        String id = Long.toString(Math.abs(new Random().nextLong()), 36);
        if (id.length() > 10) id = id.substring(0, 10);
        all.put(id, new RebirthData.Wallpaper(id, p.getStringUUID(), d.name, name, png));
        Logic.dirty();
        Logic.notify(p, "toast", "Fond envoyé", "« " + name + " » est visible par tout le serveur", 0x22D3EE, "▣");
        Net.all(new Net.Sync("wps", list()));
    }

    static CompoundTag list() {
        ListTag l = new ListTag();
        for (RebirthData.Wallpaper w : Logic.data().wallpapers.values()) {
            CompoundTag t = new CompoundTag();
            t.putString("id", w.id()); t.putString("n", w.name()); t.putString("by", w.ownerName()); t.putString("o", w.owner());
            l.add(t);
        }
        CompoundTag t = new CompoundTag();
        t.put("list", l);
        return t;
    }

    /** couleur de la coque achetee pour un appareil (0 = d'origine) */
    public static int skinColor(ServerPlayer p, String dev) {
        Styles.Skin sk = Styles.SKINS.get(Styles.clean(dev, Logic.pd(p).styles.get(dev)).getString("skin"));
        return sk == null ? 0 : sk.c1();
    }

    /** ecrit la couleur des coques sur les telephones / tablettes du joueur (visible en main et dans l'inventaire) */
    public static void paint(ServerPlayer p) {
        int phone = skinColor(p, "phone"), tablet = skinColor(p, "tablet");
        for (var st : p.getInventory().items) tint(st, phone, tablet);
        tint(p.getOffhandItem(), phone, tablet);
    }

    private static void tint(net.minecraft.world.item.ItemStack st, int phone, int tablet) {
        if (st.isEmpty()) return;
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).toString();
        int c = id.equals("rebirthplus:phone") || id.equals("rebirthplus:phone_5g") ? phone : id.equals("rebirthtech:tablet") ? tablet : -1;
        if (c < 0) return;
        if (c == 0) { if (st.hasTag()) st.getTag().remove("skinc"); }
        else st.getOrCreateTag().putInt("skinc", c & 0xFFFFFF);
    }
}
