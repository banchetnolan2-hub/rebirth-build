package rebirth.plus.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;

/** v1.3.3 : l'appel video ou le Live en grand ecran. */
public class VisioScreen extends Screen {
    private final Screen back;
    private int mx, my;

    public VisioScreen(Screen back) { super(Component.literal("Visio")); this.back = back; }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void onClose() { Minecraft.getInstance().setScreen(back); }

    private boolean live() { return VisioClient.state().equals("none") && !VisioClient.watching.isEmpty(); }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        mx = mouseX; my = mouseY;
        g.fill(0, 0, width, height, 0xF0050507);
        int bh = 22, pad = 10;
        if (live()) {
            VisioClient.drawLive(g, pad, pad, width - pad * 2, height - pad * 2 - bh - 6);
            if (!VisioClient.liveFresh()) g.drawCenteredString(font, "Connexion au Live…", width / 2, height / 2, 0xFFFFFFFF);
            Draw.round(g, pad + 6, pad + 6, 70, 16, 8, 0xFFFF375F);
            Draw.text(g, font, "● LIVE  " + VisioClient.watching, pad + 12, pad + 10, 0xFFFFFFFF, 0.85f, false);
        } else if (!VisioClient.state().equals("none")) {
            VisioClient.drawMosaic(g, pad, pad, width - pad * 2, height - pad * 2 - bh - 6);
            String sub = "Appel vidéo  " + VisioClient.timer() + "  •  " + VisioClient.visio.getList("members", Tag.TAG_COMPOUND).size() + " personnes"
                    + (VisioClient.visio.getBoolean("voice") ? "" : "  •  sans voix (Simple Voice Chat absent)");
            Draw.text(g, font, sub, pad, height - pad - bh + 6, 0xFFCCCCCC, 0.85f, false);
        } else return;
        int bw = 110;
        button(g, width - pad - bw, height - pad - bh, bw, bh, live() ? "✖ Quitter le Live" : "✖ Raccrocher", 0xFFFF375F);
        button(g, width - pad - bw * 2 - 6, height - pad - bh, bw, bh, "‹ Retour", 0xFF2C2C35);
        super.render(g, mouseX, mouseY, pt);
    }

    @Override
    public void tick() {
        if (VisioClient.state().equals("none") && VisioClient.watching.isEmpty()) onClose();
    }

    private void button(GuiGraphics g, int x, int y, int w, int h, String label, int col) {
        boolean hv = mx >= x && my >= y && mx < x + w && my < y + h;
        Draw.round(g, x, y, w, h, 8, hv ? Draw.mix(col, 0xFFFFFFFF, 0.15f) : col);
        g.drawCenteredString(font, label, x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF);
    }

    @Override
    public boolean mouseClicked(double x, double y, int b) {
        int bh = 22, pad = 10, bw = 110;
        if (y >= height - pad - bh && y < height - pad) {
            if (x >= width - pad - bw && x < width - pad) {
                if (live()) VisioClient.unwatch(); else ClientHooks.action("visio_end", new CompoundTag());
                onClose();
                return true;
            }
            if (x >= width - pad - bw * 2 - 6 && x < width - pad - bw - 6) { onClose(); return true; }
        }
        return super.mouseClicked(x, y, b);
    }
}
