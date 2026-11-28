package rebirth.plus.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.loading.FMLPaths;
import rebirth.plus.RebirthPlus;
import rebirth.plus.Styles;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Fonds d'ecran : 10 fonds integres dessines par le code (b:N) et les fonds PNG envoyes par les joueurs (u:id),
 * telecharges depuis le serveur a la demande puis gardes en memoire.
 */
public final class Wallpapers {
    private record Tex(ResourceLocation id, int w, int h) {}

    private static final Map<String, Tex> CACHE = new HashMap<>();
    private static final Set<String> ASKED = new HashSet<>();

    private Wallpapers() {}

    public static Path folder() {
        Path p = FMLPaths.CONFIGDIR.get().resolve("rebirthplus").resolve("fonds");
        try { Files.createDirectories(p); } catch (IOException ignored) {}
        return p;
    }

    /** fichiers PNG du dossier config/rebirthplus/fonds du joueur */
    public static List<Path> localFiles() {
        List<Path> out = new ArrayList<>();
        try (var s = Files.list(folder())) {
            s.filter(f -> f.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")).sorted().limit(24).forEach(out::add);
        } catch (IOException ignored) {}
        return out;
    }

    /** reduit l'image (cote le plus long <= 192 px, puis moins si le PNG depasse 30 Ko) et l'envoie au serveur */
    public static String upload(Path file) {
        try (InputStream in = Files.newInputStream(file)) {
            NativeImage src = NativeImage.read(in);
            String name = file.getFileName().toString();
            String err = uploadImage(src, name.substring(0, name.length() - 4));
            src.close();
            return err;
        } catch (Exception e) {
            return "Lecture impossible (PNG seulement)";
        }
    }

    /** envoie une image deja chargee (ex. une photo de la galerie) comme fond d'ecran */
    public static String uploadImage(NativeImage src, String name) {
        try {
            int side = 192;
            byte[] png = null;
            for (int tries = 0; tries < 6; tries++) {
                float k = Math.min(1f, side / (float) Math.max(src.getWidth(), src.getHeight()));
                int w = Math.max(8, Math.round(src.getWidth() * k)), h = Math.max(8, Math.round(src.getHeight() * k));
                NativeImage dst = new NativeImage(w, h, false);
                src.resizeSubRectTo(0, 0, src.getWidth(), src.getHeight(), dst);
                png = dst.asByteArray();
                dst.close();
                if (png.length <= 30000) break;
                side = Math.round(side * 0.78f);
            }
            if (png == null || png.length > 30000) return "Image trop détaillée, même réduite";
            CompoundTag t = new CompoundTag();
            t.putString("name", name);
            t.putByteArray("png", png);
            ClientHooks.action("wp_up", t);
            return null;
        } catch (Exception e) {
            return "Envoi impossible";
        }
    }

    static void onData(String id, byte[] png) {
        try {
            NativeImage img = NativeImage.read(png);
            ResourceLocation rl = RebirthPlus.rl("wp/" + id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", ""));
            Minecraft.getInstance().getTextureManager().register(rl, new DynamicTexture(img));
            CACHE.put(id, new Tex(rl, img.getWidth(), img.getHeight()));
        } catch (Exception ignored) {}
    }

    public static String name(String wp) {
        if (wp.startsWith("b:")) {
            try { return Styles.BUILTIN[Integer.parseInt(wp.substring(2)) % Styles.BUILTIN.length]; } catch (NumberFormatException e) { return "?"; }
        }
        for (CompoundTag t : gallery()) if (("u:" + t.getString("id")).equals(wp)) return t.getString("n") + " (" + t.getString("by") + ")";
        return "Fond";
    }

    public static List<CompoundTag> gallery() {
        List<CompoundTag> out = new ArrayList<>();
        var l = ClientState.wps.getList("list", 10);
        for (int i = 0; i < l.size(); i++) out.add(l.getCompound(i));
        return out;
    }

    /** dessine le fond wp dans le rectangle (decoupe facon "remplir" pour les images) */
    public static void draw(GuiGraphics g, String wp, int x, int y, int w, int h, long now, boolean anim) {
        if (wp != null && wp.startsWith("u:")) {
            String id = wp.substring(2);
            Tex t = CACHE.get(id);
            if (t == null) {
                if (ASKED.add(id)) ClientHooks.action("wp_get", "id", id);
                builtin(g, 9, x, y, w, h, now, anim);
                return;
            }
            float k = Math.max(w / (float) t.w, h / (float) t.h);
            float uw = w / k, vh = h / k;
            float u = (t.w - uw) / 2f, v = (t.h - vh) / 2f;
            g.blit(t.id, x, y, w, h, u, v, Math.round(uw), Math.round(vh), t.w, t.h);
            return;
        }
        int n = 0;
        try { n = Integer.parseInt(wp == null ? "0" : wp.substring(2)); } catch (Exception ignored) {}
        builtin(g, n, x, y, w, h, now, anim);
    }

    private static void builtin(GuiGraphics g, int n, int x, int y, int w, int h, long now, boolean anim) {
        long t = anim ? now : 0;
        switch (Math.floorMod(n, Styles.BUILTIN.length)) {
            case 0 -> { // Neon
                g.fillGradient(x, y, x + w, y + h, 0xFF1A0B33, 0xFF05040A);
                glow(g, x + w / 4, y + h / 3, Math.max(w, h) / 2, 0x40A855F7);
                glow(g, x + w * 3 / 4, y + h * 3 / 4, Math.max(w, h) / 2, 0x3022D3EE);
            }
            case 1 -> { // Aurore
                g.fillGradient(x, y, x + w, y + h, 0xFF041B2D, 0xFF020812);
                for (int i = 0; i < 5; i++) {
                    int yy = y + h / 6 + i * h / 14 + (int) (Math.sin(t / 900.0 + i) * h / 30);
                    g.fillGradient(x, yy, x + w, yy + h / 8, 0x0010B981, (0x28 - i * 4) << 24 | 0x34D399);
                }
                glow(g, x + w / 2, y + h / 4, w / 2, 0x2006B6D4);
            }
            case 2 -> { // coucher de soleil
                g.fillGradient(x, y, x + w, y + h * 2 / 3, 0xFF3B0764, 0xFFF97316);
                g.fillGradient(x, y + h * 2 / 3, x + w, y + h, 0xFF7C2D12, 0xFF1C0A05);
                glow(g, x + w / 2, y + h * 2 / 3, Math.min(w, h) / 3, 0x60FDE68A);
            }
            case 3 -> { // ocean
                g.fillGradient(x, y, x + w, y + h, 0xFF0C4A6E, 0xFF020617);
                for (int i = 0; i < 6; i++) {
                    int yy = y + h / 2 + i * h / 12;
                    int off = (int) ((t / 60 + i * 37) % 40);
                    for (int xx = x - 40 + off; xx < x + w; xx += 40) g.fill(Math.max(x, xx), yy, Math.min(x + w, xx + 18), yy + 1, 0x2238BDF8);
                }
                glow(g, x + w / 3, y + h / 4, w / 2, 0x2238BDF8);
            }
            case 4 -> { // foret
                g.fillGradient(x, y, x + w, y + h, 0xFF14532D, 0xFF03140A);
                for (int i = 0; i < 9; i++) {
                    int tx = x + (i * w) / 8 - 6, th = h / 3 + (i * 17) % (h / 4 + 1);
                    for (int k = 0; k < th; k += 2) {
                        int half = k / 3 + 1;
                        g.fill(tx + 6 - half, y + h - th + k, tx + 6 + half, y + h - th + k + 2, 0x55052E16);
                    }
                }
            }
            case 5 -> { // nuit etoilee
                g.fillGradient(x, y, x + w, y + h, 0xFF0B1026, 0xFF000000);
                Random r = new Random(7);
                for (int i = 0; i < w * h / 180; i++) {
                    int sx = x + r.nextInt(Math.max(1, w)), sy = y + r.nextInt(Math.max(1, h));
                    int a = 80 + (int) (100 * Math.abs(Math.sin(t / 700.0 + i)));
                    g.fill(sx, sy, sx + 1, sy + 1, (a << 24) | 0xFFFFFF);
                }
            }
            case 6 -> { // grille retro
                g.fillGradient(x, y, x + w, y + h, 0xFF0B1022, 0xFF05060B);
                int step = 16;
                for (int xx = x + (int) ((t / 120) % step); xx < x + w; xx += step) g.fill(xx, y, xx + 1, y + h, 0x1022D3EE);
                for (int yy = y; yy < y + h; yy += step) g.fill(x, yy, x + w, yy + 1, 0x10A78BFA);
                glow(g, x + w / 4, y + h / 3, Math.max(w, h) / 3, 0x2222D3EE);
                glow(g, x + w * 3 / 4, y + h * 2 / 3, Math.max(w, h) / 3, 0x22FF2E88);
            }
            case 7 -> { // lave
                g.fillGradient(x, y, x + w, y + h, 0xFF1C0603, 0xFF450A0A);
                for (int i = 0; i < 6; i++) {
                    int cx = x + (int) ((Math.sin(t / 1500.0 + i * 1.7) * 0.4 + 0.5) * w);
                    int cy = y + (int) ((Math.cos(t / 1900.0 + i * 2.3) * 0.4 + 0.5) * h);
                    glow(g, cx, cy, Math.min(w, h) / 3, 0x40F97316);
                }
            }
            case 8 -> { // bonbon
                g.fillGradient(x, y, x + w, y + h, 0xFFFBCFE8, 0xFFBFDBFE);
                glow(g, x + w / 3, y + h / 3, w / 2, 0x40FFFFFF);
            }
            case 10 -> { // arene doree
                g.fillGradient(x, y, x + w, y + h, 0xFF2A1A05, 0xFF0A0603);
                glow(g, x + w / 2, y + h / 3, Math.max(w, h) / 2, 0x50FBBF24);
                for (int i = 0; i < 12; i++) { int sx = x + (int) ((i * 97 + t / 40) % Math.max(1, w)); g.fill(sx, y + (i * 53) % Math.max(1, h), sx + 1, y + (i * 53) % Math.max(1, h) + 3, 0x60FDE68A); }
            }
            case 11 -> { // galaxie REBIRTH
                g.fillGradient(x, y, x + w, y + h, 0xFF14062E, 0xFF020108);
                glow(g, x + w / 2 + (int) (Math.sin(t / 2000.0) * w / 6), y + h / 2, Math.max(w, h) / 2, 0x40A855F7);
                glow(g, x + w / 3, y + h / 4, Math.max(w, h) / 3, 0x30EC4899);
                Random r = new Random(11);
                for (int i = 0; i < w * h / 150; i++) { int sx = x + r.nextInt(Math.max(1, w)), sy = y + r.nextInt(Math.max(1, h)); int a = 90 + (int) (120 * Math.abs(Math.sin(t / 600.0 + i))); g.fill(sx, sy, sx + 1, sy + 1, (Math.min(255, a) << 24) | 0xFFFFFF); }
            }
            case 12 -> { // combat
                g.fillGradient(x, y, x + w, y + h, 0xFF2B0505, 0xFF050000);
                for (int i = 0; i < 7; i++) { int xx = x + i * w / 6; g.fill(xx, y, xx + 2, y + h, 0x18FF3B30); }
                glow(g, x + w / 2, y + h * 2 / 3, Math.max(w, h) / 2, 0x40DC2626);
            }
            case 13 -> { // tour du monde
                g.fillGradient(x, y, x + w, y + h, 0xFF0C4A6E, 0xFF14532D);
                glow(g, x + w / 2, y + h / 2, Math.min(w, h) / 2, 0x3034D399);
                glow(g, x + w / 4, y + h / 4, Math.min(w, h) / 3, 0x3038BDF8);
            }
            case 14 -> { // druide
                g.fillGradient(x, y, x + w, y + h, 0xFF052E16, 0xFF020A05);
                for (int i = 0; i < 10; i++) {
                    int cx = x + (int) ((Math.sin(t / 1700.0 + i * 1.3) * 0.45 + 0.5) * w);
                    int cy = y + (int) ((Math.cos(t / 2100.0 + i * 2.1) * 0.45 + 0.5) * h);
                    glow(g, cx, cy, Math.min(w, h) / 10 + 3, 0x50BEF264);
                }
            }
            default -> g.fillGradient(x, y, x + w, y + h, 0xFF16161C, 0xFF0A0A0E); // minimal
        }
    }

    private static void glow(GuiGraphics g, int x, int y, int r, int col) {
        int a = col >>> 24;
        for (int i = 6; i >= 1; i--) {
            int rr = r * i / 6;
            Draw.round(g, x - rr, y - rr / 2, rr * 2, Math.max(1, rr), Math.max(0, rr / 2), ((a / 6) << 24) | (col & 0xFFFFFF));
        }
    }
}
