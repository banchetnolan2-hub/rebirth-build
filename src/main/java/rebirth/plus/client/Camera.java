package rebirth.plus.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import rebirth.plus.RebirthPlus;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * v4.1 : appareil photo plein ecran (appli Photo).
 * Souris = cadrer, molette = zoom, clic gauche = photo (ou debut de video), clic droit = photo / video,
 * F = filtre, V = selfie, T = retardateur 3 s, H = masquer l'interface, Echap = quitter.
 * La capture est faite AVANT le dessin de l'interface : le viseur n'apparait jamais sur la photo.
 * Sert aussi au trepied : photo prise depuis la position du trepied.
 */
@Mod.EventBusSubscriber(modid = RebirthPlus.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class Camera {
    private Camera() {}

    public static final String[] FILTERS = {"Normal", "Noir et blanc", "Sépia", "Néon", "Vintage", "Froid"};
    static final int VW = 160, VH = 90, HW = 1280, HH = 720, FPS = 20, VIDEO_MS = 5000;

    static boolean active, video, selfie, hideUi, timer;
    static int filter;
    static double zoom = 1;
    static long countdownEnd = -1, flashUntil, recStart = -1, nextFrame;
    static boolean pendingShot;
    static final List<byte[]> frames = new ArrayList<>(), framesHd = new ArrayList<>();
    static volatile byte[] thumb;
    /** encodage JPEG en arriere-plan (sinon le jeu saccade pendant qu'on filme) */
    static final java.util.concurrent.ExecutorService ENC = java.util.concurrent.Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "REBIRTH camera"); t.setDaemon(true); return t; });
    static CameraType before;
    static Runnable back;

    // trepied
    static long tripodEnd = -1;
    static double[] tripod;
    static int tripodStep = -1;
    static net.minecraft.world.entity.Entity tripodCam;

    public static boolean active() { return active; }

    /** ouvre l'appareil photo ; `then` est rappele a la sortie (retour au telephone) */
    public static void open(Runnable then) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || active) return;
        back = then;
        before = mc.options.getCameraType();
        mc.setScreen(null);
        active = true;
        video = false; zoom = 1; countdownEnd = -1; recStart = -1; pendingShot = false;
        mc.options.setCameraType(selfie ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON);
    }

    static void close() {
        Minecraft mc = Minecraft.getInstance();
        if (recStart >= 0) finishVideo();
        active = false; zoom = 1; countdownEnd = -1; pendingShot = false;
        if (before != null) mc.options.setCameraType(before);
        if (back != null) { Runnable r = back; back = null; r.run(); }
    }

    // ------------------------------------------------------------------ entrees
    @SubscribeEvent
    public static void click(InputEvent.InteractionKeyMappingTriggered e) {
        if (!active || Minecraft.getInstance().screen != null) return;
        e.setCanceled(true);
        e.setSwingHand(false);
        if (e.isAttack()) shutter();
        else if (e.isUseItem() && recStart < 0 && countdownEnd < 0) { video = !video; ui(1.4f); }
    }

    public static void shutter() {
        long now = System.currentTimeMillis();
        if (recStart >= 0) { finishVideo(); return; }
        if (countdownEnd >= 0 || pendingShot) return;
        if (timer) countdownEnd = now + 3000;
        else start();
    }

    static int frameCount;

    private static void start() {
        countdownEnd = -1;
        if (video) { recStart = System.currentTimeMillis(); nextFrame = recStart; synchronized (frames) { frames.clear(); framesHd.clear(); } frameCount = 0; thumb = null; ui(0.8f); }
        else pendingShot = true;
    }

    @SubscribeEvent
    public static void scroll(InputEvent.MouseScrollingEvent e) {
        if (!active || Minecraft.getInstance().screen != null) return;
        e.setCanceled(true);
        zoom = Math.max(1, Math.min(8, zoom * (e.getScrollDelta() > 0 ? 1.25 : 0.8)));
    }

    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov e) {
        if (active && zoom > 1) e.setFOV(e.getFOV() / zoom);
    }

    @SubscribeEvent
    public static void key(InputEvent.Key e) {
        Minecraft mc = Minecraft.getInstance();
        if (!active || mc.screen != null || e.getAction() != GLFW.GLFW_PRESS) return;
        switch (e.getKey()) {
            case GLFW.GLFW_KEY_F -> { filter = (filter + 1) % FILTERS.length; ui(1.2f); }
            case GLFW.GLFW_KEY_V -> { selfie = !selfie; mc.options.setCameraType(selfie ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON); ui(1.2f); }
            case GLFW.GLFW_KEY_T -> { timer = !timer; ui(1.2f); }
            case GLFW.GLFW_KEY_H -> { hideUi = !hideUi; ui(1.2f); }
            default -> {}
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        if (active) {
            if (mc.player == null) { active = false; return; }
            // F, Q, E ne doivent rien faire pendant la prise de vue
            while (mc.options.keySwapOffhand.consumeClick()) {}
            while (mc.options.keyDrop.consumeClick()) {}
            while (mc.options.keyInventory.consumeClick()) {}
            if (selfie && mc.options.getCameraType() != CameraType.THIRD_PERSON_FRONT) mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }
        long now = System.currentTimeMillis();
        if (countdownEnd >= 0 && now >= countdownEnd) { if (active) start(); else countdownEnd = -1; }
        if (tripodEnd >= 0 && now >= tripodEnd) { tripodEnd = -1; startTripod(); }
    }

    @SubscribeEvent
    public static void screen(ScreenEvent.Opening e) {
        if (active && e.getNewScreen() instanceof PauseScreen) { e.setCanceled(true); close(); }
    }

    @SubscribeEvent
    public static void hand(RenderHandEvent e) { if (active || tripodStep >= 0) e.setCanceled(true); }

    @SubscribeEvent
    public static void overlays(RenderGuiOverlayEvent.Pre e) { if (active || tripodStep >= 0) e.setCanceled(true); }

    // ------------------------------------------------------------------ capture (avant le dessin de l'interface)
    @SubscribeEvent
    public static void beforeGui(RenderGuiEvent.Pre e) { capture(); }

    /** F1 (interface cachee) : pas d'evenement d'interface, on capture a la fin de l'image */
    @SubscribeEvent
    public static void renderEnd(TickEvent.RenderTickEvent e) {
        if (e.phase == TickEvent.Phase.END && Minecraft.getInstance().options.hideGui) capture();
    }

    static void capture() {
        Minecraft mc = Minecraft.getInstance();
        if (tripodStep >= 0) { tripodFrame(mc); return; }
        if (!active) return;
        long now = System.currentTimeMillis();
        if (pendingShot) {
            pendingShot = false;
            photo(mc, !selfie);
        }
        if (recStart >= 0 && now >= nextFrame) {
            nextFrame += 1000 / FPS;
            if (nextFrame < now) nextFrame = now + 1000 / FPS;
            try (NativeImage img = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                NativeImage hd = fit(img, HW, HH);
                boolean first = frameCount == 0;
                int f = filter;
                frameCount++;
                ENC.submit(() -> {
                    try {
                        applyFilter(hd, f);
                        if (first) thumb = thumbPngRaw(hd);
                        try (NativeImage lo = fit(hd, VW, VH)) { synchronized (frames) { frames.add(jpegRaw(lo, 0.75f)); } }
                        byte[] j = jpegRaw(hd, 0.6f);
                        synchronized (frames) { framesHd.add(j); }
                    } catch (Exception ignored) {
                    } finally { hd.close(); }
                });
            } catch (Exception ignored) {}
            if (now - recStart >= VIDEO_MS || frameCount >= VIDEO_MS / 1000 * FPS) finishVideo();
        }
    }

    static void photo(Minecraft mc, boolean wild) {
        if (wild) Photos.wildlife(mc);
        String err = null;
        try (NativeImage img = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            NativeImage hd = fit(img, HW, HH);
            int f = filter;
            java.io.File dir = new java.io.File(mc.gameDirectory, "screenshots/rebirth");
            ENC.submit(() -> {
                try {
                    applyFilter(hd, f);
                    // copie sur le PC du joueur
                    dir.mkdirs();
                    hd.writeToFile(new java.io.File(dir, new java.text.SimpleDateFormat("yyyy-MM-dd_HH.mm.ss").format(new java.util.Date()) + ".png"));
                    byte[] th = thumbPngRaw(hd), jpg = jpegRaw(hd, 0.9f);
                    Minecraft.getInstance().execute(() -> Blobs.send("photo", jpg, th));
                } catch (Exception ex) {
                    Minecraft.getInstance().execute(() -> Toasts.push("toast", "Photo ratée", "Envoi impossible", 0xFF5A5A, "✖"));
                } finally { hd.close(); }
            });
        } catch (Exception ex) { err = "Capture impossible"; }
        flashUntil = System.currentTimeMillis() + 220;
        if (mc.getSoundManager() != null) mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_TOAST_IN, 2f, 0.6f));
        if (err != null) Toasts.push("toast", "Photo ratée", err, 0xFF5A5A, "✖");
    }

    static void finishVideo() {
        recStart = -1;
        ui(0.6f);
        // on attend la fin de l'encodage des images, puis on assemble et on envoie
        ENC.submit(() -> {
            List<byte[]> lo, hi;
            synchronized (frames) { lo = new ArrayList<>(frames); hi = new ArrayList<>(framesHd); frames.clear(); framesHd.clear(); }
            byte[] th = thumb;
            if (lo.isEmpty() || th == null) return;
            try {
                byte[] a1 = rbv(lo), a2 = rbv(hi);
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                DataOutputStream out = new DataOutputStream(bo);
                out.writeInt(a1.length); out.write(a1); out.writeInt(a2.length); out.write(a2);
                out.flush();
                byte[] all = bo.toByteArray();
                Minecraft.getInstance().execute(() -> {
                    Blobs.send("video2", all, th);
                    Toasts.push("toast", "Vidéo en cours d'envoi", (all.length / 1024) + " Ko — elle arrive dans ta galerie", 0xF97316, "▶");
                });
            } catch (Exception ex) {
                Minecraft.getInstance().execute(() -> Toasts.push("toast", "Vidéo ratée", "Envoi impossible", 0xFF5A5A, "✖"));
            }
        });
    }

    static byte[] rbv(List<byte[]> fr) throws java.io.IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bo);
        out.writeInt(0x52425631); out.writeInt(FPS); out.writeInt(fr.size());
        for (byte[] f : fr) { out.writeInt(f.length); out.write(f); }
        out.flush();
        return bo.toByteArray();
    }

    // ------------------------------------------------------------------ trepied
    /** le serveur annonce : photo du trepied dans 3 s (affiche seulement au proprietaire du telephone) */
    public static void tripod(CompoundTag t) {
        tripod = new double[]{t.getDouble("x"), t.getDouble("y"), t.getDouble("z"), t.getFloat("yaw"), t.getFloat("pitch")};
        tripodEnd = System.currentTimeMillis() + 3000;
    }

    private static void startTripod() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || tripod == null || active) return;
        var cam = new net.minecraft.world.entity.decoration.ArmorStand(mc.level, tripod[0], tripod[1], tripod[2]);
        cam.setInvisible(true);
        double ey = tripod[1] - cam.getEyeHeight();
        cam.setPos(tripod[0], ey, tripod[2]);
        cam.setYRot((float) tripod[3]); cam.setXRot((float) tripod[4]);
        cam.yRotO = cam.getYRot(); cam.xRotO = cam.getXRot(); cam.setYHeadRot(cam.getYRot()); cam.yHeadRotO = cam.getYRot();
        cam.xo = tripod[0]; cam.yo = ey; cam.zo = tripod[2]; cam.xOld = tripod[0]; cam.yOld = ey; cam.zOld = tripod[2];
        tripodCam = cam;
        mc.setCameraEntity(cam);
        tripodStep = 0;
    }

    private static void tripodFrame(Minecraft mc) {
        if (tripodStep++ < 4) return; // quelques images pour que la vue soit a jour
        tripodStep = -1;
        photo(mc, true);
        mc.setCameraEntity(mc.player);
        tripodCam = null;
    }

    // ------------------------------------------------------------------ interface (viseur)
    @SubscribeEvent
    public static void afterGui(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        long now = System.currentTimeMillis();
        // compte a rebours du trepied (petit, en haut a droite, seulement pour le proprietaire)
        if (tripodEnd >= 0) {
            int s = (int) Math.ceil((tripodEnd - now) / 1000.0);
            Draw.round(g, w - 74, 8, 66, 18, 6, 0xAA000000);
            Draw.text(g, mc.font, "Trépied : " + Math.max(1, s), w - 68, 13, 0xFFFFFFFF, 0.8f, false);
        }
        if (!active) return;
        if (flashUntil > now) {
            int a = (int) (255 * (flashUntil - now) / 220.0);
            g.fill(0, 0, w, h, (a << 24) | 0xFFFFFF);
        }
        if (countdownEnd >= 0) {
            int s = (int) Math.ceil((countdownEnd - now) / 1000.0);
            Draw.centered(g, mc.font, String.valueOf(Math.max(1, s)), w / 2, h / 2 - 12, 0xFFFFFFFF, 4f, true);
        }
        if (recStart >= 0) {
            float sec = (now - recStart) / 1000f;
            if ((now / 500) % 2 == 0) Draw.round(g, w / 2 - 34, 10, 8, 8, 4, 0xFFFF3B30);
            Draw.text(g, mc.font, String.format("REC  %.1f / 5 s", sec), w / 2 - 22, 10, 0xFFFFFFFF, 0.9f, true);
            g.fill(w / 2 - 50, 22, w / 2 - 50 + (int) (100 * Math.min(1, sec / 5)), 24, 0xFFFF3B30);
        }
        if (Blobs.busy()) Draw.text(g, mc.font, "Envoi au serveur… " + Math.round(Blobs.progress() * 100) + " %", 8, 8, 0xCCFFFFFF, 0.75f, true);
        if (hideUi) {
            Draw.text(g, mc.font, "H : afficher l'interface", 6, h - 12, 0x88FFFFFF, 0.7f, false);
            return;
        }
        // coins du cadre
        int m = 18, L = 22, col = 0xDDFFFFFF;
        int[][] cs = {{m, m, 1, 1}, {w - m, m, -1, 1}, {m, h - m, 1, -1}, {w - m, h - m, -1, -1}};
        for (int[] c : cs) {
            g.fill(Math.min(c[0], c[0] + c[2] * L), c[1], Math.max(c[0], c[0] + c[2] * L), c[1] + c[3] * 2 + (c[3] < 0 ? 0 : 0), col);
            g.fill(c[0], Math.min(c[1], c[1] + c[3] * L), c[0] + c[2] * 2, Math.max(c[1], c[1] + c[3] * L), col);
        }
        // reticule
        g.fill(w / 2 - 6, h / 2, w / 2 + 6, h / 2 + 1, 0x88FFFFFF);
        g.fill(w / 2, h / 2 - 6, w / 2 + 1, h / 2 + 6, 0x88FFFFFF);
        // barre du haut
        String top = (video ? "▶ VIDÉO 5 s" : "◉ PHOTO") + "   •   Filtre : " + FILTERS[filter] + "   •   Zoom ×" + String.format("%.1f", zoom)
                + (selfie ? "   •   Selfie" : "") + (timer ? "   •   Retardateur 3 s" : "");
        int tw = Math.round(mc.font.width(top) * 0.8f) + 14;
        Draw.round(g, w / 2 - tw / 2, h - 52, tw, 14, 6, 0x99000000);
        Draw.centered(g, mc.font, top, w / 2, h - 49, 0xFFFFFFFF, 0.8f, false);
        String help1 = "Clic gauche : " + (video ? (recStart >= 0 ? "arrêter" : "filmer") : "photo") + "   •   Clic droit : photo / vidéo   •   Molette : zoom";
        String help2 = "F filtre   V selfie   T retardateur   H masquer   Échap quitter";
        Draw.centered(g, mc.font, help1, w / 2, h - 34, 0xCCFFFFFF, 0.7f, true);
        Draw.centered(g, mc.font, help2, w / 2, h - 25, 0xCCFFFFFF, 0.7f, true);
        if (filter != 0) Draw.centered(g, mc.font, "Le filtre est appliqué sur la photo", w / 2, h - 66, 0x99FFFFFF, 0.6f, true);
    }

    private static void ui(float pitch) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSoundManager() != null) mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), pitch, 0.3f));
    }

    // ------------------------------------------------------------------ images
    /** recadre en 16/9 au centre et reduit */
    static NativeImage fit(NativeImage src, int w, int h) {
        NativeImage dst = new NativeImage(w, h, false);
        float k = Math.max(w / (float) src.getWidth(), h / (float) src.getHeight());
        int cw = Math.round(w / k), ch = Math.round(h / k);
        int ox = (src.getWidth() - cw) / 2, oy = (src.getHeight() - ch) / 2;
        src.resizeSubRectTo(Math.max(0, ox), Math.max(0, oy), Math.min(cw, src.getWidth()), Math.min(ch, src.getHeight()), dst);
        return dst;
    }

    /** miniature PNG (192x108, < 30 Ko) d'une image deja filtree */
    static byte[] thumbPngRaw(NativeImage src) throws java.io.IOException {
        int w = Photos.W, h = Photos.H;
        for (int tries = 0; tries < 5; tries++) {
            try (NativeImage t = fit(src, w, h)) {
                byte[] png = t.asByteArray();
                if (png.length <= 30000) return png;
            }
            w = Math.round(w * 0.82f); h = Math.round(h * 0.82f);
        }
        throw new java.io.IOException("miniature");
    }

    /** JPEG d'une image deja filtree, a la qualite donnee */
    static byte[] jpegRaw(NativeImage t, float quality) throws java.io.IOException {
        int W = t.getWidth(), H = t.getHeight();
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(W, H, java.awt.image.BufferedImage.TYPE_INT_RGB);
        int[] px = new int[W * H];
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            int c = t.getPixelRGBA(x, y);
            px[y * W + x] = ((c & 0xFF) << 16) | (c & 0xFF00) | ((c >> 16) & 0xFF);
        }
        bi.setRGB(0, 0, W, H, px, 0, W);
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        javax.imageio.ImageWriter w = javax.imageio.ImageIO.getImageWritersByFormatName("jpg").next();
        javax.imageio.ImageWriteParam prm = w.getDefaultWriteParam();
        prm.setCompressionMode(javax.imageio.ImageWriteParam.MODE_EXPLICIT);
        prm.setCompressionQuality(quality);
        try (var ios = javax.imageio.ImageIO.createImageOutputStream(bo)) {
            w.setOutput(ios);
            w.write(null, new javax.imageio.IIOImage(bi, null, null), prm);
        } finally { w.dispose(); }
        return bo.toByteArray();
    }

    static byte[] thumbPng(NativeImage src) throws java.io.IOException {
        try (NativeImage t = fit(src, Photos.W, Photos.H)) {
            applyFilter(t, filter);
            return t.asByteArray();
        }
    }

    static byte[] jpeg(NativeImage src) throws java.io.IOException {
        try (NativeImage t = fit(src, VW, VH)) {
            applyFilter(t, filter);
            java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(VW, VH, java.awt.image.BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < VH; y++) for (int x = 0; x < VW; x++) {
                int c = t.getPixelRGBA(x, y); // ABGR
                bi.setRGB(x, y, ((c & 0xFF) << 16) | (c & 0xFF00) | ((c >> 16) & 0xFF));
            }
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            javax.imageio.ImageIO.write(bi, "jpg", bo);
            return bo.toByteArray();
        }
    }

    /** filtres simples, pixel par pixel */
    static void applyFilter(NativeImage img, int f) {
        if (f == 0) return;
        int W = img.getWidth(), H = img.getHeight();
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            int c = img.getPixelRGBA(x, y);
            int r = c & 0xFF, g = (c >> 8) & 0xFF, b = (c >> 16) & 0xFF;
            int l = (r * 30 + g * 59 + b * 11) / 100;
            switch (f) {
                case 1 -> { r = g = b = l; }
                case 2 -> { r = Math.min(255, (int) (l * 1.07 + 30)); g = Math.min(255, (int) (l * 0.93 + 12)); b = (int) (l * 0.72); }
                case 3 -> { // neon : contraste fort, teintes violet/cyan
                    double k = (l - 128) * 1.6 + 128;
                    r = clamp((int) (k * 0.85 + r * 0.35 + 25)); g = clamp((int) (g * 0.75 - 10)); b = clamp((int) (k * 0.6 + b * 0.6 + 40));
                }
                case 4 -> { // vintage : delave, chaud, vignette
                    double dx = (x - W / 2.0) / (W / 2.0), dy = (y - H / 2.0) / (H / 2.0);
                    double v = 1 - 0.45 * Math.min(1, dx * dx + dy * dy);
                    r = clamp((int) ((r * 0.8 + 45) * v)); g = clamp((int) ((g * 0.75 + 35) * v)); b = clamp((int) ((b * 0.6 + 25) * v));
                }
                case 5 -> { r = clamp((int) (r * 0.82)); g = clamp((int) (g * 0.97 + 6)); b = clamp((int) (b * 1.15 + 18)); }
                default -> {}
            }
            img.setPixelRGBA(x, y, 0xFF000000 | (b << 16) | (g << 8) | r);
        }
    }

    private static int clamp(int v) { return v < 0 ? 0 : Math.min(255, v); }
}
