package rebirth.plus.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import rebirth.plus.RebirthPlus;

/** v6 : etat des iles d'events (recu du serveur) + bandeau en haut de l'ecran pendant une partie. */
@Mod.EventBusSubscriber(modid = RebirthPlus.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class EvClient {
    private EvClient() {}

    public static CompoundTag evs = new CompoundTag();
    public static CompoundTag me = new CompoundTag();
    private static long meAt;

    public static void onSync(String kind, CompoundTag t) {
        if (kind.equals("evs")) evs = t;
        else { me = t; meAt = System.currentTimeMillis(); }
    }

    public static ListTag isles() { return evs.getList("isles", Tag.TAG_COMPOUND); }

    public static CompoundTag isle(String key) {
        for (Tag x : isles()) if (((CompoundTag) x).getString("key").equals(key)) return (CompoundTag) x;
        return new CompoundTag();
    }

    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post e) {
        if (me.isEmpty() || System.currentTimeMillis() - meAt > 3000) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || mc.options.hideGui) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth();
        String t = me.getString("t"), a = me.getString("a"), b = me.getString("b"), c = me.getString("c");
        int bw = Math.max(180, Math.max(mc.font.width(a) + 24, (int) (mc.font.width(b) * 0.8f) + 24));
        bw = Math.min(bw, w - 20);
        int x = w / 2 - bw / 2, y = 6, h = 44;
        int accent = me.contains("team") ? (me.getInt("team") == 0 ? 0xFFE0453A : 0xFF3B82F6) : 0xFFC69BFF;
        Draw.round(g, x, y, bw, h, 10, 0xC80E0E14);
        Draw.round(g, x, y, bw, 3, 2, accent);
        Draw.text(g, mc.font, t.toUpperCase(java.util.Locale.ROOT), x + 10, y + 7, Draw.opaque(accent), 0.7f, false);
        if (!c.isEmpty()) {
            float sc = 0.8f;
            Draw.text(g, mc.font, c, x + bw - 10 - Math.round(mc.font.width(c) * sc), y + 7, 0xFFFFFFFF, sc, false);
        }
        Draw.centered(g, mc.font, Draw.cut(mc.font, a, bw - 16), w / 2, y + 18, 0xFFFFFFFF, 1f, true);
        Draw.centered(g, mc.font, Draw.cut(mc.font, b, Math.round((bw - 16) / 0.8f)), w / 2, y + 31, 0xFFB8B8C8, 0.8f, false);
    }
}
