package rebirth.plus.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import rebirth.plus.RebirthPlus;
import rebirth.plus.client.apps.AgendaApps;

/** Chrono et fleche vers le prochain point pendant une course. */
@Mod.EventBusSubscriber(modid = RebirthPlus.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class RaceHud {
    private RaceHud() {}

    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post e) {
        if (!AgendaApps.races.contains("run")) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;
        CompoundTag r = AgendaApps.races.getCompound("run");
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth();
        long now = System.currentTimeMillis(), start = r.getLong("start");
        if (now < start) {
            Draw.centered(g, mc.font, String.valueOf((start - now) / 1000 + 1), w / 2, g.guiHeight() / 2 - 30, 0xFFFFFFFF, 4f, true);
            return;
        }
        long ms = now - start;
        String t = String.format("%d:%02d.%d", ms / 60000, (ms / 1000) % 60, (ms / 100) % 10);
        CompoundTag pt = r.getCompound("pt");
        double dx = pt.getInt("x") + 0.5 - mc.player.getX(), dz = pt.getInt("z") + 0.5 - mc.player.getZ();
        int dist = (int) Math.sqrt(dx * dx + dz * dz);
        double ang = Math.toDegrees(Math.atan2(-dx, dz)) - mc.player.getYRot();
        ang = ((ang % 360) + 540) % 360 - 180;
        String arrow = Math.abs(ang) < 22 ? "↑" : Math.abs(ang) > 158 ? "↓" : ang > 0 ? (ang < 67 ? "↗" : ang < 112 ? "→" : "↘") : (ang > -67 ? "↖" : ang > -112 ? "←" : "↙");
        Draw.round(g, w / 2 - 60, 22, 120, 30, 8, 0xAA000000);
        Draw.centered(g, mc.font, "⏱ " + t, w / 2, 26, 0xFFFFFFFF, 1.2f, true);
        Draw.centered(g, mc.font, arrow + "  point " + r.getInt("next") + "/" + (r.getInt("total") - 1) + " • " + dist + " m", w / 2, 40, 0xFF86EFAC, 0.8f, true);
    }
}
