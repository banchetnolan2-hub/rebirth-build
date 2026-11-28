package rebirth.plus.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import rebirth.plus.RebirthPlus;

/** Appels : sonnerie, bandeau en haut de l'ecran quand le telephone est range. */
@Mod.EventBusSubscriber(modid = RebirthPlus.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class CallClient {
    private CallClient() {}

    static int ringTick;

    public static String state() { return ClientState.call.getString("state").isEmpty() ? "none" : ClientState.call.getString("state"); }

    static void onCall(CompoundTag t) {
        ClientState.call = t;
        // on m'appelle et le telephone est ouvert : on passe sur l'appli Telephone
        if (state().equals("in") && Minecraft.getInstance().screen instanceof PhoneScreen ps) ps.openApp("phone");
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        String s = state();
        Minecraft mc = Minecraft.getInstance();
        if ((s.equals("in") || s.equals("out")) && mc.getSoundManager() != null) {
            if (ringTick++ % 40 == 0) {
                if (s.equals("in")) {
                    mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), 1.2f, 0.4f + 0.6f * Settings.nv()));
                    mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), 1.5f, 0.4f + 0.6f * Settings.nv()));
                } else mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), 0.8f, 0.25f));
            }
        } else ringTick = 0;
    }

    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post e) {
        String s = state();
        Minecraft mc = Minecraft.getInstance();
        if (s.equals("none") || mc.screen instanceof PhoneScreen || Camera.active()) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth();
        String other = ClientState.call.getString("other");
        String key = ClientEvents.OPEN.getTranslatedKeyMessage().getString();
        String txt = switch (s) {
            case "in" -> "✆ " + other + " t'appelle — appuie sur " + key + " pour répondre";
            case "out" -> "✆ Appel vers " + other + "…";
            default -> "✆ En ligne avec " + other + "  " + timer() + (ClientState.call.getBoolean("voice") ? "" : "  (sans voix)");
        };
        int tw = Math.round(mc.font.width(txt) * 0.85f) + 16;
        int col = s.equals("in") ? 0xEE1F8F3A : 0xCC1C1C22;
        Draw.round(g, w / 2 - tw / 2, 4, tw, 15, 7, col);
        Draw.centered(g, mc.font, txt, w / 2, 8, 0xFFFFFFFF, 0.85f, false);
    }

    public static String timer() {
        long s = Math.max(0, (System.currentTimeMillis() - ClientState.call.getLong("since")) / 1000);
        return s / 60 + ":" + String.format("%02d", s % 60);
    }
}
