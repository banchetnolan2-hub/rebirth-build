package rebirth.plus.client;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Pose;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;
import rebirth.plus.RebirthPlus;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.*;

/** v1.3.3 : appels video (avatars en direct) et Lives (petites images de ce que voit le diffuseur). */
@Mod.EventBusSubscriber(modid = RebirthPlus.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class VisioClient {
    private VisioClient() {}

    public static CompoundTag visio = new CompoundTag(), lives = new CompoundTag();
    private static final Map<UUID, CompoundTag> POSES = new HashMap<>();
    private static final Map<UUID, RemotePlayer> FAKES = new HashMap<>();
    /** live regarde : nom du diffuseur ("" = aucun) */
    public static String watching = "";
    public static boolean streaming;
    private static long lastCapture;
    private static boolean encoding;
    private static DynamicTexture liveTex;
    private static final ResourceLocation LIVE_RL = new ResourceLocation(RebirthPlus.MODID, "dynamic/live");
    private static int liveW, liveH;
    private static long liveAt;

    public static String state() { String s = visio.getString("state"); return s.isEmpty() ? "none" : s; }

    // ------------------------------------------------------------------ reception
    public static void onVisio(CompoundTag t) {
        visio = t;
        if (state().equals("none")) { POSES.clear(); FAKES.clear(); }
        if (state().equals("in") && Minecraft.getInstance().screen instanceof PhoneScreen ps) ps.openApp("visio");
    }

    public static void onPose(CompoundTag t) {
        for (Tag x : t.getList("p", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            POSES.put(c.getUUID("u"), c);
        }
    }

    public static void onLives(CompoundTag t) {
        lives = t;
        if (!watching.isEmpty()) {
            boolean still = false;
            for (Tag x : t.getList("l", Tag.TAG_COMPOUND)) if (((CompoundTag) x).getString("n").equals(watching)) still = true;
            if (!still) watching = "";
        }
        String me = Minecraft.getInstance().player == null ? "" : Minecraft.getInstance().player.getGameProfile().getName();
        boolean mine = false;
        for (Tag x : t.getList("l", Tag.TAG_COMPOUND)) if (((CompoundTag) x).getString("n").equals(me)) mine = true;
        streaming = mine;
    }

    public static void onFrame(CompoundTag t) {
        if (!t.getString("s").equals(watching)) return;
        byte[] b = t.getByteArray("b");
        net.minecraft.Util.backgroundExecutor().execute(() -> {
            try {
                BufferedImage img = ImageIO.read(new ByteArrayInputStream(b));
                if (img == null) return;
                int w = img.getWidth(), h = img.getHeight();
                NativeImage ni = new NativeImage(w, h, false);
                for (int y = 0; y < h; y++)
                    for (int x = 0; x < w; x++) {
                        int rgb = img.getRGB(x, y);
                        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, bl = rgb & 255;
                        ni.setPixelRGBA(x, y, 0xFF000000 | (bl << 16) | (g << 8) | r);
                    }
                Minecraft.getInstance().execute(() -> {
                    if (liveTex == null || liveW != w || liveH != h) {
                        if (liveTex != null) liveTex.close();
                        liveTex = new DynamicTexture(ni);
                        Minecraft.getInstance().getTextureManager().register(LIVE_RL, liveTex);
                        liveW = w; liveH = h;
                    } else {
                        liveTex.setPixels(ni);
                        liveTex.upload();
                    }
                    liveAt = System.currentTimeMillis();
                });
            } catch (Exception ignored) {}
        });
    }

    // ------------------------------------------------------------------ actions
    public static void watch(String name) {
        watching = name;
        CompoundTag t = new CompoundTag();
        t.putString("name", name);
        ClientHooks.action("live_watch", t);
    }

    public static void unwatch() {
        watching = "";
        ClientHooks.action("live_unwatch", new CompoundTag());
    }

    // ------------------------------------------------------------------ dessin
    /** le Live regarde, dans un rectangle (garde le format 16:9) */
    public static void drawLive(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF000000);
        if (liveTex == null || watching.isEmpty()) return;
        float k = Math.min(w / (float) liveW, h / (float) liveH);
        int dw = Math.round(liveW * k), dh = Math.round(liveH * k);
        int dx = x + (w - dw) / 2, dy = y + (h - dh) / 2;
        g.blit(LIVE_RL, dx, dy, dw, dh, 0, 0, liveW, liveH, liveW, liveH);
    }

    public static boolean liveFresh() { return liveTex != null && System.currentTimeMillis() - liveAt < 4000; }

    private static RemotePlayer fake(UUID u) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        RemotePlayer f = FAKES.get(u);
        if (f != null && f.level() == mc.level) return f;
        GameProfile gp = null;
        if (mc.getConnection() != null) {
            var pi = mc.getConnection().getPlayerInfo(u);
            if (pi != null) gp = pi.getProfile();
        }
        if (gp == null) return null;
        f = new RemotePlayer(mc.level, gp);
        FAKES.put(u, f);
        return f;
    }

    /**
     * l'image video d'un membre : son perso cadre en buste, qui bouge en direct (tete, coups, accroupi).
     * self = vrai pour sa propre vignette (on lit sa pose localement).
     */
    public static void drawAvatar(GuiGraphics g, UUID u, String name, int x, int y, int w, int h, boolean self, int accent) {
        Minecraft mc = Minecraft.getInstance();
        // fond : degrade facon visio
        g.fillGradient(x, y, x + w, y + h, 0xFF1E293B, 0xFF0F172A);
        RemotePlayer f = fake(u);
        float yh, yb, xp, sw;
        boolean crouch, sleep;
        float hp = 1;
        if (self && mc.player != null) {
            yh = mc.player.getYHeadRot(); yb = mc.player.yBodyRot; xp = mc.player.getXRot(); sw = mc.player.getAttackAnim(1f);
            crouch = mc.player.isCrouching(); sleep = mc.player.getPose() == Pose.SLEEPING;
        } else {
            CompoundTag p = POSES.get(u);
            yh = p == null ? 0 : p.getFloat("yh"); yb = p == null ? 0 : p.getFloat("yb"); xp = p == null ? 0 : p.getFloat("xp");
            sw = p == null ? 0 : p.getFloat("sw"); crouch = p != null && p.getBoolean("c"); sleep = p != null && p.getBoolean("sl");
            if (p != null) hp = p.getFloat("hp");
        }
        if (f != null) {
            float rel = net.minecraft.util.Mth.wrapDegrees(yh - yb);
            f.yBodyRot = 180; f.yBodyRotO = 180;
            f.setYRot(180); f.yRotO = 180;
            f.yHeadRot = 180 + Math.max(-60, Math.min(60, rel)); f.yHeadRotO = f.yHeadRot;
            f.setXRot(xp); f.xRotO = xp;
            f.attackAnim = sw; f.oAttackAnim = sw;
            f.swinging = sw > 0;
            f.setShiftKeyDown(crouch);
            f.setPose(crouch ? Pose.CROUCHING : Pose.STANDING);
            // cadrage en buste : la tete en haut de la vignette
            int scale = Math.round(h * 0.62f);
            g.enableScissor(x, y, x + w, y + h);
            try {
                Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI);
                Quaternionf cam = new Quaternionf().rotateX((float) Math.toRadians(-4));
                pose.mul(cam);
                InventoryScreen.renderEntityInInventory(g, x + w / 2, y + Math.round(h * 1.38f), scale, pose, cam, f);
            } catch (Exception ignored) {}
            g.disableScissor();
        } else g.drawCenteredString(mc.font, name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(), x + w / 2, y + h / 2 - 4, 0xFFFFFFFF);
        // bandeau du nom
        g.fill(x, y + h - 12, x + w, y + h, 0x99000000);
        Draw.text(g, mc.font, Draw.cut(mc.font, (self ? "Toi" : name) + (sleep ? " (dort)" : ""), Math.round((w - 6) / 0.75f)), x + 3, y + h - 9, 0xFFFFFFFF, 0.75f, false);
        if (hp < 0.35f) g.fill(x + w - 6, y + 3, x + w - 3, y + 6, 0xFFFF3B30);
        g.fill(x, y, x + w, y + 1, accent); g.fill(x, y + h - 1, x + w, y + h, accent);
        g.fill(x, y, x + 1, y + h, accent); g.fill(x + w - 1, y, x + w, y + h, accent);
    }

    /** mosaique de l'appel : toi + les autres */
    public static void drawMosaic(GuiGraphics g, int x, int y, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        List<CompoundTag> mem = new ArrayList<>();
        for (Tag t : visio.getList("members", Tag.TAG_COMPOUND)) mem.add((CompoundTag) t);
        if (mem.isEmpty()) return;
        int n = mem.size();
        int cols = n <= 1 ? 1 : n <= 4 ? 2 : 3, rows = (n + cols - 1) / cols, gap = 3;
        int tw = (w - gap * (cols - 1)) / cols, th = (h - gap * (rows - 1)) / rows;
        UUID me = mc.player == null ? null : mc.player.getUUID();
        for (int i = 0; i < n; i++) {
            CompoundTag c = mem.get(i);
            UUID u = c.getUUID("u");
            int tx = x + (i % cols) * (tw + gap), ty = y + (i / cols) * (th + gap);
            drawAvatar(g, u, c.getString("n"), tx, ty, tw, th, u.equals(me), u.equals(me) ? 0xFF30D158 : 0x44FFFFFF);
        }
    }

    public static String timer() {
        long s = Math.max(0, (System.currentTimeMillis() - visio.getLong("since")) / 1000);
        return s / 60 + ":" + String.format("%02d", s % 60);
    }

    // ------------------------------------------------------------------ diffusion (Live) : 2 images par seconde
    @SubscribeEvent
    public static void render(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !streaming || encoding) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        long now = System.currentTimeMillis();
        if (now - lastCapture < 500) return;
        lastCapture = now;
        NativeImage full;
        try { full = Screenshot.takeScreenshot(mc.getMainRenderTarget()); } catch (Exception ex) { return; }
        encoding = true;
        net.minecraft.Util.backgroundExecutor().execute(() -> {
            try {
                int W = 256, H = 144;
                int fw = full.getWidth(), fh = full.getHeight();
                BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
                for (int y = 0; y < H; y++)
                    for (int x = 0; x < W; x++) {
                        // petite moyenne 2x2 pour une image plus douce
                        int r = 0, g2 = 0, b = 0;
                        for (int k = 0; k < 4; k++) {
                            int sx = Math.min(fw - 1, (int) ((x + (k & 1) * 0.5f) * fw / W)), sy = Math.min(fh - 1, (int) ((y + (k >> 1) * 0.5f) * fh / H));
                            int c = full.getPixelRGBA(sx, sy);
                            r += c & 255; g2 += (c >> 8) & 255; b += (c >> 16) & 255;
                        }
                        img.setRGB(x, y, ((r / 4) << 16) | ((g2 / 4) << 8) | (b / 4));
                    }
                full.close();
                byte[] out = jpeg(img, 0.6f);
                if (out.length > 28_000) out = jpeg(img, 0.35f);
                if (out.length <= 28_000) {
                    byte[] fin = out;
                    mc.execute(() -> {
                        CompoundTag t = new CompoundTag();
                        t.putByteArray("b", fin);
                        ClientHooks.action("live_frame", t);
                    });
                }
            } catch (Exception ignored) {
            } finally {
                encoding = false;
            }
        });
    }

    private static byte[] jpeg(BufferedImage img, float q) throws java.io.IOException {
        ImageWriter w = ImageIO.getImageWritersByFormatName("jpeg").next();
        ImageWriteParam p = w.getDefaultWriteParam();
        p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        p.setCompressionQuality(q);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (MemoryCacheImageOutputStream os = new MemoryCacheImageOutputStream(bos)) {
            w.setOutput(os);
            w.write(null, new IIOImage(img, null, null), p);
        } finally {
            w.dispose();
        }
        return bos.toByteArray();
    }

    // ------------------------------------------------------------------ bandeaux (telephone range)
    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        GuiGraphics g = e.getGuiGraphics();
        if (streaming) {
            boolean blink = (System.currentTimeMillis() / 600) % 2 == 0;
            Draw.round(g, 4, 4, 62, 13, 6, 0xDDB91C1C);
            Draw.text(g, mc.font, (blink ? "● " : "○ ") + "EN DIRECT", 9, 7, 0xFFFFFFFF, 0.8f, false);
        }
        String s = state();
        if (s.equals("none") || mc.screen instanceof PhoneScreen || mc.screen instanceof VisioScreen || Camera.active()) return;
        int w = g.guiWidth();
        String key = ClientEvents.OPEN.getTranslatedKeyMessage().getString();
        String txt = switch (s) {
            case "in" -> "▶ " + visio.getString("host") + " t'appelle en vidéo — " + key + " puis appli Visio";
            case "out" -> "▶ Appel vidéo… ça sonne";
            default -> "▶ Appel vidéo  " + timer() + "  —  " + visio.getList("members", Tag.TAG_COMPOUND).size() + " personnes" + (visio.getBoolean("voice") ? "" : "  (sans voix)");
        };
        int tw = Math.round(mc.font.width(txt) * 0.85f) + 16;
        Draw.round(g, w / 2 - tw / 2, 21, tw, 15, 7, s.equals("in") ? 0xEEB91C1C : 0xCC1C1C22);
        Draw.centered(g, mc.font, txt, w / 2, 25, 0xFFFFFFFF, 0.85f, false);
        // petite vignette de l'appel en cours, en haut a droite
        if (s.equals("active")) drawMosaic(g, w - 124, 40, 120, 68);
    }
}
