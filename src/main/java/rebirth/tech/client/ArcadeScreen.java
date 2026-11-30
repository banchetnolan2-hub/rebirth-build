package rebirth.tech.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import rebirth.tech.client.games.ConsoleScreen;
import rebirth.tech.client.games.GameSounds;
import rebirth.tech.client.games.GuiPainter;
import rebirth.tech.client.games.SoloGame;
import rebirth.tech.games.GameInfo;
import rebirth.tech.net.TNet;

import java.util.ArrayList;
import java.util.List;

/** v9 : la borne d'arcade. Les packs de jeux se debloquent dans l'arbre de recherche ; les records comptent pour le serveur. */
public class ArcadeScreen extends Screen {

    private SoloGame playing;
    private int mask;
    private boolean sent;
    private float gx, gy, gk;
    private final long opened = System.currentTimeMillis();

    public ArcadeScreen() { super(Component.literal("Borne d'arcade")); }

    public static void open() {
        TNet.server(new TNet.Req(""));
        Minecraft.getInstance().setScreen(new ArcadeScreen());
    }

    @Override
    public boolean isPauseScreen() { return false; }

    private static boolean unlocked(String node) { return ClientResearch.done.contains(node); }

    private List<String[]> games() {
        List<String[]> l = new ArrayList<>();
        for (String[] p : GameInfo.ARCADE) if (GameInfo.get(p[0]) != null) l.add(p);
        return l;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        long now = System.currentTimeMillis();
        g.fill(0, 0, width, height, 0xF0060510);
        // fond facon borne : bandes neon
        for (int i = 0; i < 6; i++) g.fill(0, height - 8 - i * 3, width, height - 7 - i * 3, Ui.alpha(i % 2 == 0 ? 0xFFFF2E88 : 0xFF22D3EE, 0.25f - i * 0.03f));
        Ui.gradient(g, 0, 0, width, 26, 0, 0xF02A0A3A, 0xF00E0D18);
        g.fill(0, 26, width, 27, 0xFFFF2E88);
        g.drawString(font, "▣ BORNE D'ARCADE", 10, 6, 0xFFFFFFFF, true);
        Ui.text(g, font, "Les packs de jeux se débloquent dans l'arbre de recherche (touche K)", 10, 16, 0xFF8E8BA0, 0.7f);

        int listW = 130, lx = 10, ly = 36;
        var gl = games();
        for (int i = 0; i < gl.size(); i++) {
            String[] p = gl.get(i);
            GameInfo info = GameInfo.get(p[0]);
            boolean unl = unlocked(p[1]), hv = mx >= lx && my >= ly + i * 22 && mx < lx + listW && my < ly + i * 22 + 20;
            boolean cur = playing != null && playing.id.equals(p[0]);
            Ui.round(g, lx, ly + i * 22, listW, 20, 6, cur ? Ui.mix(info.color(), 0xFF000000, 0.4f) : hv && unl ? 0xFF2A2838 : 0xFF17161F);
            Ui.round(g, lx, ly + i * 22, 3, 20, 1, unl ? info.color() : 0xFF3A3846);
            g.drawString(font, info.name(), lx + 8, ly + i * 22 + 3, unl ? 0xFFFFFFFF : 0xFF55525F, false);
            String sub = unl ? "Record : " + ClientArcade.record(p[0]) : "Recherche : " + nodeName(p[1]);
            Ui.text(g, font, sub, lx + 8, ly + i * 22 + 13, unl ? 0xFF8E8BA0 : 0xFF6B6880, 0.62f);
        }

        int ax = lx + listW + 12, aw = width - ax - 10, ah = height - ly - 30;
        gk = Math.min(aw / 160f, ah / 100f);
        gx = ax + (aw - 160 * gk) / 2f;
        gy = ly;
        g.fill((int) gx - 2, (int) gy - 2, (int) (gx + 160 * gk) + 2, (int) (gy + 100 * gk) + 2, 0xFFFF2E88);
        g.fill((int) gx - 1, (int) gy - 1, (int) (gx + 160 * gk) + 1, (int) (gy + 100 * gk) + 1, 0xFF000000);
        var p = new GuiPainter(g, gx, gy, gk);
        g.enableScissor((int) gx, (int) gy, (int) (gx + 160 * gk), (int) (gy + 100 * gk));
        try {
            if (playing == null) {
                float blink = (now / 500) % 2 == 0 ? 1f : 0.4f;
                p.rect(0, 0, 160, 100, 0xFF07061A);
                for (int i = 0; i < 10; i++) p.rect(0, 60 + i * 4, 160, 1, Ui.alpha(0xFF22D3EE, 0.15f));
                p.center("INSERT COIN", 80, 36, Ui.alpha(0xFFFACC15, blink), 2.4f);
                p.center("Choisis un jeu à gauche", 80, 56, 0xFFB8B5C8, 1.2f);
            } else {
                playing.render(p, pt);
                if (playing.over) {
                    p.rect(0, 30, 160, 40, 0xDD000000);
                    p.center(playing.won ? "GAGNÉ !" : "GAME OVER", 80, 34, playing.won ? 0xFF84F06A : 0xFFFF2E88, 2.2f);
                    p.center("Score : " + playing.score + "   •   Clic : rejouer", 80, 50, 0xFFFFFFFF, 1.2f);
                }
            }
            p.done();
        } finally {
            g.disableScissor();
        }
        String help = playing == null ? "Échap : quitter" : playing.help() + "  •  M : son " + (GameSounds.muted() ? "coupé" : "on") + "  •  Échap : menu";
        Ui.text(g, font, help, (int) gx, (int) (gy + 100 * gk) + 6, 0xFF8E8BA0, 0.7f);
        if (now - opened < 400) g.fill(0, 0, width, height, Ui.alpha(0xFF000000, 1 - (now - opened) / 400f));
        super.render(g, mx, my, pt);
    }

    private static String nodeName(String id) {
        var n = rebirth.tech.Research.NODES.get(id);
        return n == null ? id : n.name();
    }

    private void start(String id) {
        playing = SoloGame.create(id);
        mask = 0;
        sent = false;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BIT.value(), 1.5f, 0.6f));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        var gl = games();
        for (int i = 0; i < gl.size(); i++) {
            if (mx >= 10 && my >= 36 + i * 22 && mx < 140 && my < 36 + i * 22 + 20) {
                if (unlocked(gl.get(i)[1])) start(gl.get(i)[0]);
                else Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6f, 0.5f));
                return true;
            }
        }
        if (playing != null && mx >= gx && my >= gy && mx < gx + 160 * gk && my < gy + 100 * gk) {
            if (playing.over) { start(playing.id); return true; }
            playing.click((float) ((mx - gx) / gk), (float) ((my - gy) / gk), b);
            return true;
        }
        return super.mouseClicked(mx, my, b);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (playing != null) {
            if (key == 256) { playing = null; return true; }
            if (key == 77) { GameSounds.toggle(); return true; }
            int bt = ConsoleScreen.bit(key);
            if (bt != 0) { mask |= bt; playing.press(bt); return true; }
        }
        if (Minecraft.getInstance().options.keyInventory.matches(key, scan)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        int bt = ConsoleScreen.bit(key);
        if (bt != 0) mask &= ~bt;
        return super.keyReleased(key, scan, mods);
    }

    @Override
    public void tick() {
        if (playing == null) return;
        playing.held = mask;
        playing.step();
        if (playing.over && !sent) {
            sent = true;
            if (playing.score > 0) {
                CompoundTag t = new CompoundTag();
                t.putString("game", playing.id);
                t.putInt("score", playing.score);
                TNet.server(new TNet.OsAction("arcade_score", t));
                ClientArcade.local(playing.id, playing.score);
            }
        }
    }
}
