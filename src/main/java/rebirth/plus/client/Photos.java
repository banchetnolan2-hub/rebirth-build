package rebirth.plus.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import rebirth.plus.RebirthPlus;

import java.util.*;

/**
 * Photos : prise de vue (photo ou selfie), envoi au serveur, et cache des images recues
 * (galerie, reseau social, tableaux accroches aux murs).
 */
public final class Photos {
    public static final int W = 192, H = 108;

    public record Tex(ResourceLocation id, int w, int h, NativeImage img) {}

    private static final Map<String, Tex> CACHE = new HashMap<>();
    private static final Set<String> ASKED = new HashSet<>();
    public static CompoundTag gallery = new CompoundTag();
    public static long galleryVersion = 0;

    // prise de vue en cours
    private static int shotStep = -1;
    private static boolean selfie;
    private static CameraType before;
    private static boolean hideBefore;
    private static Runnable after;

    private Photos() {}

    // ------------------------------------------------------------------ cache
    /** videos de 5 s : images decodees + texture dont on change le contenu au fil du temps */
    private static final class Vid { List<NativeImage> frames = new ArrayList<>(); int fps = 10, shown = -1; DynamicTexture tex; Tex t; }
    private static final Map<String, Vid> VIDS = new HashMap<>();
    private static final Set<String> VASKED = new HashSet<>();

    public static boolean isVideo(String id) { return VIDS.containsKey(id); }

    // ------------------------------------------------------------------ HD (photo 1280x720, video 720p)
    private static final Set<String> HAS_HD = new HashSet<>(), HAS_VHD = new HashSet<>(), HD_ASKED = new HashSet<>();
    private static final LinkedHashMap<String, Tex> HD = new LinkedHashMap<>();
    private static final Map<String, byte[][]> PARTS = new HashMap<>();
    private static final Map<String, HdVideo> VHD = new HashMap<>();
    private static final java.util.concurrent.ExecutorService DECODE = java.util.concurrent.Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "REBIRTH photos"); t.setDaemon(true); return t; });

    /** video HD : images JPEG decodees une a une (en arriere-plan) seulement quand on la regarde */
    private static final class HdVideo {
        List<byte[]> frames = new ArrayList<>(); int fps = 20, shown = -1, pending = -1;
        NativeImage live, back; DynamicTexture tex; Tex t; volatile boolean ready;
    }

    static void onChunk(String key, int i, int n, byte[] b) {
        byte[][] parts = PARTS.computeIfAbsent(key, k -> new byte[n][]);
        if (parts.length != n || i < 0 || i >= n) { PARTS.remove(key); return; }
        parts[i] = b;
        for (byte[] x : parts) if (x == null) return;
        PARTS.remove(key);
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        for (byte[] x : parts) bo.writeBytes(x);
        byte[] all = bo.toByteArray();
        String id = key.substring(3);
        if (key.startsWith("hd:")) DECODE.submit(() -> {
            NativeImage img = jpegToImage(all);
            if (img != null) Minecraft.getInstance().execute(() -> {
                ResourceLocation rl = RebirthPlus.rl("photohd/" + id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", ""));
                Minecraft.getInstance().getTextureManager().register(rl, new DynamicTexture(img));
                HD.put(id, new Tex(rl, img.getWidth(), img.getHeight(), img));
                // on garde au plus 10 photos HD en memoire
                while (HD.size() > 10) {
                    String old = HD.keySet().iterator().next();
                    Tex t = HD.remove(old);
                    Minecraft.getInstance().getTextureManager().release(t.id());
                    HD_ASKED.remove(old);
                }
            });
        });
        else onVideoHd(id, all);
    }

    static NativeImage jpegToImage(byte[] data) {
        try {
            java.awt.image.BufferedImage bi = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(data));
            if (bi == null) return null;
            int w = bi.getWidth(), h = bi.getHeight();
            int[] px = bi.getRGB(0, 0, w, h, null, 0, w);
            NativeImage ni = new NativeImage(w, h, false);
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                int c = px[y * w + x];
                ni.setPixelRGBA(x, y, 0xFF000000 | ((c & 0xFF) << 16) | (c & 0xFF00) | ((c >> 16) & 0xFF));
            }
            return ni;
        } catch (Exception e) { return null; }
    }

    private static void onVideoHd(String id, byte[] b) {
        try (var in = new java.io.DataInputStream(new java.io.ByteArrayInputStream(b))) {
            if (in.readInt() != 0x52425631) return;
            HdVideo v = new HdVideo();
            v.fps = Math.max(1, Math.min(30, in.readInt()));
            int n = in.readInt();
            for (int i = 0; i < n; i++) { byte[] f = new byte[in.readInt()]; in.readFully(f); v.frames.add(f); }
            if (v.frames.isEmpty()) return;
            DECODE.submit(() -> {
                NativeImage first = jpegToImage(v.frames.get(0));
                if (first == null) return;
                Minecraft.getInstance().execute(() -> {
                    v.live = first;
                    v.back = new NativeImage(first.getWidth(), first.getHeight(), false);
                    v.tex = new DynamicTexture(first);
                    ResourceLocation rl = RebirthPlus.rl("videohd/" + id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", ""));
                    Minecraft.getInstance().getTextureManager().register(rl, v.tex);
                    v.t = new Tex(rl, first.getWidth(), first.getHeight(), first);
                    v.shown = 0;
                    for (HdVideo o : VHD.values()) if (o.t != null) Minecraft.getInstance().getTextureManager().release(o.t.id());
                    VHD.clear(); // une seule video HD en memoire a la fois
                    VHD.put(id, v);
                });
            });
        } catch (Exception ignored) {}
    }

    /** image la plus belle disponible : HD si elle est la (sinon on la demande), sinon la miniature / la petite video */
    public static Tex best(String id) {
        if (id == null || id.isEmpty()) return null;
        HdVideo v = VHD.get(id);
        if (v != null && v.t != null) {
            int f = (int) ((System.currentTimeMillis() * v.fps / 1000) % v.frames.size());
            if (v.ready) { v.live.copyFrom(v.back); v.tex.upload(); v.shown = v.pending; v.ready = false; v.pending = -1; }
            if (f != v.shown && v.pending < 0) {
                v.pending = f;
                byte[] jpg = v.frames.get(f);
                DECODE.submit(() -> {
                    NativeImage img = jpegToImage(jpg);
                    if (img == null) { v.pending = -1; return; }
                    if (img.getWidth() == v.back.getWidth() && img.getHeight() == v.back.getHeight()) v.back.copyFrom(img);
                    img.close();
                    v.ready = true;
                });
            }
            return v.t;
        }
        if (HAS_VHD.contains(id) && HD_ASKED.add("v" + id)) ClientHooks.action("video_hd", "id", id);
        if (VIDS.containsKey(id)) return get(id);
        Tex t = HD.get(id);
        if (t != null) return t;
        if (HAS_HD.contains(id) && HD_ASKED.add(id)) ClientHooks.action("photo_hd", "id", id);
        return get(id);
    }

    /** pour les tableaux : photo HD fixe (jamais une video) */
    public static Tex bestStill(String id) {
        Tex t = HD.get(id);
        if (t != null) return t;
        if (HAS_HD.contains(id) && HD_ASKED.add(id)) ClientHooks.action("photo_hd", "id", id);
        return still(id);
    }

    static void flags(String id, boolean hd, boolean vhd) { if (hd) HAS_HD.add(id); if (vhd) HAS_VHD.add(id); }

    static void askVideo(String id) { if (VASKED.add(id)) ClientHooks.action("video_get", "id", id); }

    static void onVideo(String id, byte[] b) {
        try (var in = new java.io.DataInputStream(new java.io.ByteArrayInputStream(b))) {
            if (in.readInt() != 0x52425631) return;
            Vid v = new Vid();
            v.fps = Math.max(1, Math.min(20, in.readInt()));
            int n = in.readInt();
            for (int i = 0; i < n; i++) {
                byte[] f = new byte[in.readInt()];
                in.readFully(f);
                java.awt.image.BufferedImage bi = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(f));
                if (bi == null) continue;
                NativeImage ni = new NativeImage(bi.getWidth(), bi.getHeight(), false);
                for (int y = 0; y < bi.getHeight(); y++) for (int x = 0; x < bi.getWidth(); x++) {
                    int c = bi.getRGB(x, y);
                    ni.setPixelRGBA(x, y, 0xFF000000 | ((c & 0xFF) << 16) | (c & 0xFF00) | ((c >> 16) & 0xFF));
                }
                v.frames.add(ni);
            }
            if (v.frames.isEmpty()) return;
            NativeImage first = v.frames.get(0);
            NativeImage live = new NativeImage(first.getWidth(), first.getHeight(), false);
            live.copyFrom(first);
            v.tex = new DynamicTexture(live);
            ResourceLocation rl = RebirthPlus.rl("video/" + id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", ""));
            Minecraft.getInstance().getTextureManager().register(rl, v.tex);
            v.t = new Tex(rl, first.getWidth(), first.getHeight(), live);
            VIDS.put(id, v);
        } catch (Exception ignored) {}
    }

    /** image fixe (miniature) : utilisee par les tableaux accroches aux murs */
    public static Tex still(String id) {
        if (id == null || id.isEmpty()) return null;
        Tex t = CACHE.get(id);
        if (t == null && ASKED.add(id)) ClientHooks.action("photo_get", "id", id);
        return t;
    }

    public static Tex get(String id) {
        if (id == null || id.isEmpty()) return null;
        Vid v = VIDS.get(id);
        if (v != null) {
            int f = (int) ((System.currentTimeMillis() * v.fps / 1000) % v.frames.size());
            if (f != v.shown && v.tex.getPixels() != null) {
                v.tex.getPixels().copyFrom(v.frames.get(f));
                v.tex.upload();
                v.shown = f;
            }
            return v.t;
        }
        Tex t = CACHE.get(id);
        if (t == null && ASKED.add(id)) ClientHooks.action("photo_get", "id", id);
        return t;
    }

    static void onData(String id, byte[] png) {
        try {
            NativeImage img = NativeImage.read(png);
            ResourceLocation rl = RebirthPlus.rl("photo/" + id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", ""));
            NativeImage copy = new NativeImage(img.getWidth(), img.getHeight(), false);
            copy.copyFrom(img);
            Minecraft.getInstance().getTextureManager().register(rl, new DynamicTexture(img));
            CACHE.put(id, new Tex(rl, copy.getWidth(), copy.getHeight(), copy));
        } catch (Exception ignored) {}
    }

    static void onGallery(CompoundTag t) { gallery = t; galleryVersion++; }

    public static List<String> galleryIds() {
        List<String> l = new ArrayList<>();
        var list = gallery.getList("list", 10);
        for (int i = 0; i < list.size(); i++) l.add(list.getCompound(i).getString("id"));
        return l;
    }

    public static void reset() {
        CACHE.clear(); ASKED.clear(); gallery = new CompoundTag();
        for (Vid v : VIDS.values()) for (NativeImage f : v.frames) f.close();
        VIDS.clear(); VASKED.clear();
        HD.clear(); HD_ASKED.clear(); HAS_HD.clear(); HAS_VHD.clear(); PARTS.clear(); VHD.clear();
    }

    // ------------------------------------------------------------------ envoi
    /** reduit (facon "remplir" en 16/9) et envoie ; renvoie une erreur ou null */
    public static String send(NativeImage src, boolean paint, String print) {
        try {
            byte[] png = null;
            int w = W, h = H;
            for (int tries = 0; tries < 5; tries++) {
                NativeImage dst = new NativeImage(w, h, false);
                float k = Math.max(w / (float) src.getWidth(), h / (float) src.getHeight());
                int cw = Math.round(w / k), ch = Math.round(h / k);
                int ox = (src.getWidth() - cw) / 2, oy = (src.getHeight() - ch) / 2;
                src.resizeSubRectTo(Math.max(0, ox), Math.max(0, oy), Math.min(cw, src.getWidth()), Math.min(ch, src.getHeight()), dst);
                png = dst.asByteArray();
                dst.close();
                if (png.length <= 30000) break;
                w = Math.round(w * 0.82f); h = Math.round(h * 0.82f);
            }
            if (png == null || png.length > 30000) return "Image trop détaillée";
            CompoundTag t = new CompoundTag();
            t.putByteArray("png", png);
            t.putBoolean("paint", paint);
            t.putString("print", print == null ? "" : print);
            ClientHooks.action("photo_up", t);
            return null;
        } catch (Exception e) {
            return "Envoi impossible";
        }
    }

    // ------------------------------------------------------------------ prise de vue
    public static boolean busy() { return shotStep >= 0; }

    /** ferme l'ecran, cache l'interface, (camera en face pour un selfie), capture, puis rouvre via `then` */
    public static void take(boolean self, Runnable then) {
        Minecraft mc = Minecraft.getInstance();
        if (busy() || mc.player == null) return;
        selfie = self; after = then;
        before = mc.options.getCameraType();
        hideBefore = mc.options.hideGui;
        mc.setScreen(null);
        mc.options.hideGui = true;
        if (self) mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        shotStep = 0;
    }

    /** appele a la fin de chaque image : on laisse 3 images pour que la vue soit propre */
    static void frame() {
        if (shotStep < 0) return;
        if (shotStep++ < 3) return;
        Minecraft mc = Minecraft.getInstance();
        shotStep = -1;
        if (!selfie) wildlife(mc);
        String err;
        try (NativeImage img = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            err = send(img, false, null);
        } catch (Exception e) { err = "Capture impossible"; }
        mc.options.hideGui = hideBefore;
        mc.options.setCameraType(before);
        if (mc.getSoundManager() != null)
            mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_TOAST_IN, 2f, 0.6f));
        if (err != null) Toasts.push("toast", "Photo ratée", err, 0xFF5A5A, "✖");
        if (after != null) after.run();
    }

    /** photo animaliere : animaux bien visibles dans le cadre -> envoyes au serveur pour la note */
    static void wildlife(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        var cam = mc.gameRenderer.getMainCamera();
        var look = net.minecraft.world.phys.Vec3.directionFromRotation(cam.getXRot(), cam.getYRot());
        var eye = cam.getPosition();
        net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
        for (var e : mc.level.entitiesForRendering()) {
            if (!(e instanceof net.minecraft.world.entity.animal.Animal || e instanceof net.minecraft.world.entity.animal.WaterAnimal || e instanceof net.minecraft.world.entity.ambient.AmbientCreature)) continue;
            var to = e.position().add(0, e.getBbHeight() / 2, 0).subtract(eye);
            double dist = to.length();
            if (dist > 48 || dist < 1) continue;
            double cos = to.normalize().dot(look);
            if (cos < 0.85) continue; // dans le champ de l'appareil photo
            var hit = mc.level.clip(new net.minecraft.world.level.ClipContext(eye, e.position().add(0, e.getBbHeight() / 2, 0), net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, mc.player));
            if (hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) continue; // cache derriere un bloc
            net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
            t.putInt("id", e.getId());
            t.putFloat("d", (float) dist);
            t.putFloat("c", (float) cos);
            t.putBoolean("baby", e instanceof net.minecraft.world.entity.AgeableMob am && am.isBaby());
            t.putBoolean("move", e.getDeltaMovement().horizontalDistanceSqr() > 0.002 || !e.onGround());
            l.add(t);
            if (l.size() >= 6) break;
        }
        if (l.isEmpty()) return;
        net.minecraft.nbt.CompoundTag a = new net.minecraft.nbt.CompoundTag();
        a.put("a", l);
        ClientHooks.action("photo_wild", a);
    }
}
