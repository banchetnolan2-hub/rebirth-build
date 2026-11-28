package rebirth.plus.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;
import rebirth.plus.Catalog;
import rebirth.plus.RebirthPlus;

public final class ClientEvents {
    public static final KeyMapping OPEN = new KeyMapping("key.rebirthplus.phone", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_P, "key.categories.rebirthplus");
    private static int tick = 0;

    private ClientEvents() {}

    // ------------------------------------------------------------------ bus du mod
    @Mod.EventBusSubscriber(modid = RebirthPlus.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBus {
        @SubscribeEvent
        public static void setup(FMLClientSetupEvent e) { Settings.load(); }

        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) { e.register(OPEN); }

        @SubscribeEvent
        public static void overlays(RegisterGuiOverlaysEvent e) {
            e.registerAboveAll("rebirthplus_hud", (gui, g, partial, w, h) -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.options.hideGui) return;
                gps(g, w);
                PetClient.hud(g, w);
                if (!(mc.screen instanceof PhoneScreen)) Toasts.render(g, w, h);
            });
        }
    }

    // ------------------------------------------------------------------ bus forge
    @Mod.EventBusSubscriber(modid = RebirthPlus.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static final class ForgeBus {
        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            Radio.tick();
            rebirth.plus.client.admin.AdminCommandQueue.tick();
            MapTex.tick();
            if (mc.player == null || mc.level == null) return;
            while (OPEN.consumeClick()) {
                if (hasPhone(mc.player)) ClientHooks.openPhone();
                else Toasts.push("toast", "Pas de téléphone", "Il te faut le téléphone REBIRTH dans ton inventaire", 0xFF5A5A, "✖");
            }
            if (mc.isPaused()) return;
            tick++;
            if (rebirth.plus.Catalog.COSMETICS_ON && Settings.cosmetics) for (Player p : mc.level.players()) cosmetics(mc, (AbstractClientPlayer) p);
        }

        @SubscribeEvent
        public static void render(TickEvent.RenderTickEvent e) {
            if (e.phase == TickEvent.Phase.END) Photos.frame();
        }

        @SubscribeEvent
        public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
            Radio.stop();
            ClientState.reset();
        }
    }

    private static boolean hasPhone(Player p) {
        for (ItemStack s : p.getInventory().items) if (s.is(RebirthPlus.PHONE.get())) return true;
        return p.getOffhandItem().is(RebirthPlus.PHONE.get());
    }

    // ------------------------------------------------------------------ cosmetiques en particules
    private static void cosmetics(Minecraft mc, AbstractClientPlayer p) {
        if (p.isSpectator() || p.isInvisible()) return;
        CompoundTag t = ClientState.players.get(p.getUUID());
        if (t == null) return;
        boolean self = p == mc.player && mc.options.getCameraType().isFirstPerson();
        Catalog.Cosmetic aura = Catalog.COSMETICS.get(t.getString("a"));
        Catalog.Cosmetic trail = Catalog.COSMETICS.get(t.getString("r"));
        Catalog.Cosmetic wings = Catalog.COSMETICS.get(t.getString("w"));
        var lvl = mc.level;
        var rnd = p.getRandom();
        if (aura != null && tick % 3 == 0) {
            for (int i = 0; i < 2; i++) {
                double a = (tick * 0.18) + i * Math.PI + rnd.nextDouble() * 0.4;
                double r = 0.75;
                double y = p.getY() + 0.1 + ((tick * 0.05 + i * 0.5) % 1.0) * 1.9;
                if (self && y > p.getEyeY() - 0.4) continue;
                lvl.addParticle(aura.particle(), p.getX() + Math.cos(a) * r, y, p.getZ() + Math.sin(a) * r, 0, 0.005, 0);
            }
        }
        if (trail != null && tick % 2 == 0) {
            Vec3 v = p.getDeltaMovement();
            if (v.x * v.x + v.z * v.z > 0.0015 || p.isFallFlying()) {
                lvl.addParticle(trail.particle(), p.getX() + (rnd.nextDouble() - 0.5) * 0.4, p.getY() + 0.1, p.getZ() + (rnd.nextDouble() - 0.5) * 0.4, 0, 0.01, 0);
            }
        }
        if (wings != null && !self && tick % 4 == 0) wings(lvl, p, wings.particle());
    }

    private static void wings(net.minecraft.client.multiplayer.ClientLevel lvl, Player p, ParticleOptions part) {
        float yaw = Mth.lerp(1f, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw);   // devant
        double rx = -fz, rz = fx;                         // a droite
        double flap = Math.sin(tick * 0.25) * 0.25;
        double baseY = p.getY() + (p.isCrouching() ? 1.0 : 1.3);
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i <= 8; i++) {
                double t = i / 8.0;
                double out = 0.15 + t * 0.95;
                double up = Math.sin(t * Math.PI) * 0.55 + t * 0.25;
                double back = -0.3 - t * (0.25 + flap);
                double x = p.getX() + rx * out * side + fx * back;
                double z = p.getZ() + rz * out * side + fz * back;
                lvl.addParticle(part, x, baseY + up, z, 0, 0, 0);
                if (i % 2 == 0) lvl.addParticle(part, x, baseY + up - 0.35 * (1 - t), z, 0, 0, 0);
            }
        }
    }

    // ------------------------------------------------------------------ GPS en haut de l'ecran
    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    private static void gps(GuiGraphics g, int sw) {
        Minecraft mc = Minecraft.getInstance();
        if (!Settings.hud || mc.player == null || Settings.target < 0 || Settings.target >= Settings.waypoints.size()) return;
        Settings.Waypoint w = Settings.waypoints.get(Settings.target);
        if (!w.dim().equals(mc.player.level().dimension().location().toString())) return;
        double dx = w.x() + 0.5 - mc.player.getX(), dz = w.z() + 0.5 - mc.player.getZ();
        int dist = (int) Math.sqrt(dx * dx + dz * dz);
        double ang = Math.toDegrees(Math.atan2(-dx, dz)) - mc.player.getYRot();
        int idx = Math.floorMod((int) Math.round(ang / 45.0), 8);
        String txt = ARROWS[idx] + "  " + w.name() + "  •  " + (dist < 1000 ? dist + " m" : String.format("%.1f km", dist / 1000.0));
        if (dist < 4) txt = "✔  " + w.name() + "  •  arrivé !";
        int tw = mc.font.width(txt) + 16, x = sw / 2 - tw / 2, y = 22;
        Draw.round(g, x, y, tw, 14, 7, 0xB0100C18);
        Draw.round(g, x, y + 12, tw, 2, 1, Draw.opaque(w.color()));
        g.drawCenteredString(mc.font, txt, sw / 2, y + 3, 0xFFFFFFFF);
    }
}
