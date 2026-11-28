package rebirth.tech.client.games;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import rebirth.tech.client.Ui;
import rebirth.tech.games.ConsoleManager;
import rebirth.tech.games.GameInfo;

import java.util.ArrayList;
import java.util.List;

/** Ecran de la Console : salon (invitations) puis partie en grand. */
public class ConsoleScreen extends Screen {
    final BlockPos pos;
    private final List<int[]> hitBoxes = new ArrayList<>();
    private final List<Runnable> hitRuns = new ArrayList<>();
    private int mask, sentMask = -1;
    private int mx, my;
    private float ox, oy, k;

    public ConsoleScreen(BlockPos pos) { super(Component.literal("Console")); this.pos = pos; }

    @Override public boolean isPauseScreen() { return false; }

    private CompoundTag st() { return ClientConsole.STATES.getOrDefault(pos, new CompoundTag()); }

    private boolean playingMe() { CompoundTag t = st(); return t.getInt("status") == ConsoleManager.PLAYING && t.getInt("me") >= 0; }

    /** fermer l'ecran en pleine partie = abandon ; dans le salon on reste inscrit (bouton Quitter pour partir) */
    @Override
    public void onClose() {
        if (playingMe()) ClientConsole.send(pos, "leave", null);
        super.onClose();
    }

    private void quit() {
        ClientConsole.send(pos, "leave", null);
        super.onClose();
    }

    // ------------------------------------------------------------------ touches
    public static int bit(int key) {
        return switch (key) {
            case 265, 87 -> 1;           // haut, W (= Z en AZERTY)
            case 264, 83 -> 2;           // bas, S
            case 263, 65 -> 4;           // gauche, A (= Q en AZERTY)
            case 262, 68 -> 8;           // droite, D
            case 32, 257 -> 16;          // espace, entree
            default -> 0;
        };
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 77) { GameSounds.toggle(); return true; } // M = couper le son
        int b = bit(key);
        if (b != 0) { mask |= b; pushInput(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        int b = bit(key);
        if (b != 0) { mask &= ~b; pushInput(); return true; }
        return super.keyReleased(key, scan, mods);
    }

    private void pushInput() {
        if (!playingMe() || mask == sentMask) return;
        sentMask = mask;
        CompoundTag a = new CompoundTag();
        a.putInt("m", mask);
        ClientConsole.send(pos, "input", a);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        for (int i = hitBoxes.size() - 1; i >= 0; i--) {
            int[] h = hitBoxes.get(i);
            if (x >= h[0] && y >= h[1] && x < h[0] + h[2] && y < h[1] + h[3]) { hitRuns.get(i).run(); GameSounds.play("blip", 1.5f); return true; }
        }
        if (playingMe() && k > 0) {
            int a = MultiRender.click(st(), (float) ((x - ox) / k), (float) ((y - oy) / k));
            if (a >= 0) { CompoundTag t = new CompoundTag(); t.putInt("a", a); ClientConsole.send(pos, "act", t); return true; }
        }
        return super.mouseClicked(x, y, button);
    }

    private void hit(int x, int y, int w, int h, Runnable r) { hitBoxes.add(new int[]{x, y, w, h}); hitRuns.add(r); }

    private void button(GuiGraphics g, int x, int y, int w, int h, String label, int col, boolean on, Runnable r) {
        boolean hv = mx >= x && my >= y && mx < x + w && my < y + h;
        Ui.round(g, x, y, w, h, 5, !on ? 0xFF1A1F2C : hv ? Ui.mix(col, 0xFFFFFFFF, 0.15f) : col);
        g.drawCenteredString(font, label, x + w / 2, y + (h - 8) / 2, on ? 0xFFFFFFFF : 0xFF5B6684);
        if (on) hit(x, y, w, h, r);
    }

    // ------------------------------------------------------------------ rendu
    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        mx = mouseX; my = mouseY;
        hitBoxes.clear(); hitRuns.clear();
        renderBackground(g);
        var mcw = net.minecraft.client.Minecraft.getInstance();
        if (mcw.player != null && !rebirth.tech.client.os.PlusApps.wifi(mcw.player.level().dimension().location().toString(), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)) {
            g.drawCenteredString(font, "Pas de Wi-Fi", width / 2, height / 2 - 14, 0xFFFF5A6E);
            g.drawCenteredString(font, "Pose un répéteur Wi-Fi à moins de 20 blocs de la console", width / 2, height / 2 + 2, 0xFFB8C0D8);
            return;
        }
        CompoundTag t = st();
        if (t.isEmpty()) { g.drawCenteredString(font, "Connexion à la console…", width / 2, height / 2, 0xFFFFFFFF); return; }
        GameInfo info = GameInfo.get(t.getString("game"));
        if (info == null) return;
        if (t.getInt("status") == ConsoleManager.LOBBY) lobby(g, t, info);
        else game(g, t, info);
    }

    private void game(GuiGraphics g, CompoundTag t, GameInfo info) {
        k = Math.min((width - 24) / 160f, (height - 44) / 100f);
        ox = (width - 160 * k) / 2f; oy = 22 + (height - 44 - 100 * k) / 2f;
        Ui.round(g, (int) ox - 4, (int) oy - 4, (int) (160 * k) + 8, (int) (100 * k) + 8, 6, Ui.alpha(info.color(), 0.5f));
        g.fill((int) ox - 2, (int) oy - 2, (int) (ox + 160 * k) + 2, (int) (oy + 100 * k) + 2, 0xFF000000);
        GuiPainter p = new GuiPainter(g, ox, oy, k);
        int hover = -1;
        float cx = (mx - ox) / k, cy = (my - oy) / k;
        if (t.getString("game").equals("connect4")) hover = MultiRender.col(cx);
        else if (t.getString("game").equals("tictactoe") || t.getString("game").equals("battleship")) hover = MultiRender.click(t, cx, cy);
        g.enableScissor((int) ox, (int) oy, (int) (ox + 160 * k), (int) (oy + 100 * k));
        try {
            MultiRender.render(t, p, System.currentTimeMillis(), hover);
            p.done();
        } finally {
            g.disableScissor();
        }
        g.drawString(font, "◆ " + info.name(), 8, 6, info.color(), false);
        String help = t.getInt("me") < 0 ? "Tu regardes la partie  •  Échap : fermer"
                : "Flèches / ZQSD + Espace  •  M : son " + (GameSounds.muted() ? "coupé" : "activé") + "  •  Échap : abandonner";
        g.drawCenteredString(font, help, width / 2, height - 14, 0xFF8A93AB);
    }

    private void lobby(GuiGraphics g, CompoundTag t, GameInfo info) {
        int w = Math.min(340, width - 20), h = Math.min(230, height - 20), x = (width - w) / 2, y = (height - h) / 2;
        Ui.round(g, x - 1, y - 1, w + 2, h + 2, 9, Ui.alpha(info.color(), 0.6f));
        Ui.gradient(g, x, y, w, h, 8, 0xF0121725, 0xF0090C14);
        Ui.gradient(g, x, y, w, 30, 8, Ui.mix(info.color(), 0xFF000000, 0.35f), Ui.mix(info.color(), 0xFF000000, 0.75f));
        Ui.text(g, font, "SALON DE JEU", x + 10, y + 6, 0xCCFFFFFF, 0.7f);
        Ui.text(g, font, info.name(), x + 10, y + 14, 0xFFFFFFFF, 1.3f);
        String np = info.min() == info.max() ? info.min() + " joueurs" : info.min() + " à " + info.max() + " joueurs";
        g.drawString(font, np, x + w - 10 - font.width(np), y + 11, 0xFFFFFFFF, false);

        ListTag names = t.getList("names", Tag.TAG_STRING);
        boolean owner = Minecraft.getInstance().player != null && t.getString("owner").equals(Minecraft.getInstance().player.getUUID().toString());
        int seats = Math.min(info.max(), t.contains("pads") ? t.getInt("pads") : 2);
        int col = x + 10, cy = y + 38;
        g.drawString(font, "Joueurs (" + names.size() + "/" + seats + ")  🎮 " + (t.contains("pads") ? t.getInt("pads") : 2), col, cy, 0xFF8A93AB, false);
        cy += 12;
        for (int i = 0; i < seats; i++) {
            int c = GameInfo.PLAYER_COLORS[i % 4];
            Ui.round(g, col, cy, w / 2 - 16, 16, 5, i < names.size() ? 0xFF171D2E : 0xFF0E121C);
            Ui.round(g, col + 4, cy + 4, 8, 8, 4, i < names.size() ? c : 0xFF262C3D);
            g.drawString(font, i < names.size() ? names.getString(i) + (i == 0 ? "  ♔" : "") : "Place libre", col + 17, cy + 4, i < names.size() ? 0xFFE8ECF6 : 0xFF4B5470, false);
            cy += 19;
        }
        // invitations
        int ix = x + w / 2 + 2, iy = y + 38;
        g.drawString(font, owner ? "Inviter un joueur proche" : "En attente de l'hôte…", ix, iy, 0xFF8A93AB, false);
        iy += 12;
        ListTag near = t.getList("near", Tag.TAG_STRING), inv = t.getList("invited", Tag.TAG_STRING);
        List<String> invited = new ArrayList<>();
        for (int i = 0; i < inv.size(); i++) invited.add(inv.getString(i));
        if (near.isEmpty()) Ui.text(g, font, "Personne à moins de 32 blocs.", ix, iy + 2, 0xFF4B5470, 0.8f);
        for (int i = 0; i < near.size() && i < 7; i++) {
            String n = near.getString(i);
            Ui.round(g, ix, iy, w / 2 - 12, 16, 5, 0xFF141A28);
            g.drawString(font, Ui.cut(font, n, w / 2 - 80), ix + 5, iy + 4, 0xFFE8ECF6, false);
            boolean full = names.size() >= seats;
            if (owner) {
                boolean done = invited.contains(n);
                button(g, ix + w / 2 - 66, iy + 2, 50, 12, done ? "Invité ✔" : "Inviter", 0xFF0E7490, !done && !full, () -> {
                    CompoundTag a = new CompoundTag(); a.putString("name", n); ClientConsole.send(pos, "invite", a);
                });
            }
            iy += 19;
        }
        // bas
        int by = y + h - 26;
        boolean can = owner && names.size() >= info.min();
        button(g, x + 10, by, 140, 18, owner ? (can ? "▶ Lancer la partie" : "Il faut " + info.min() + " joueurs") : "L'hôte lance la partie", 0xFF16A34A, can,
                () -> ClientConsole.send(pos, "start", null));
        button(g, x + w - 110, by, 100, 18, "Quitter", 0xFF7F1D1D, true, this::quit);
        // bots : remplissent les places vides
        if (owner) {
            int bx = x + 10, byy = by - 44;
            Ui.text(g, font, "Ajouter un bot :", bx, byy - 9, 0xFF8A93AB, 0.75f);
            String[] lv = {"Facile", "Moyen", "Difficile"};
            int[] cl = {0xFF15803D, 0xFFB45309, 0xFFB91C1C};
            boolean room = names.size() < seats;
            for (int k = 0; k < 3; k++) {
                int lvl = k;
                button(g, bx + k * 58, byy, 54, 14, lv[k], cl[k], room, () -> { CompoundTag a = new CompoundTag(); a.putInt("lvl", lvl); ClientConsole.send(pos, "bot_add", a); });
            }
            button(g, bx + 3 * 58, byy, 60, 14, "Retirer bot", 0xFF374151, t.getInt("bots") > 0, () -> ClientConsole.send(pos, "bot_remove", new CompoundTag()));
        }
        Ui.text(g, font, info.desc(), x + 10, by - 12, 0xFF8A93AB, 0.75f);
    }
}
