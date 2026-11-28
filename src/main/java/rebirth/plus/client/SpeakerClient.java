package rebirth.plus.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import rebirth.plus.music.Speaker;

import java.util.*;

/** Enceintes cote client : le son (positionne, synchronise sur le serveur) et l'ecran de l'enceinte. */
public final class SpeakerClient {
    private SpeakerClient() {}

    private record Playing(String track, long start, Radio.Stream sound) {}

    private static final Map<BlockPos, Playing> SOUNDS = new HashMap<>();
    private static final Set<BlockPos> LOADING = new HashSet<>();

    public static void tick(Speaker.SpeakerBE be) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || be.getLevel() == null) return;
        BlockPos pos = be.getBlockPos();
        double d = Math.sqrt(mc.player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5));
        boolean want = be.playing && !be.list.isEmpty() && d < be.range + 8;
        Playing cur = SOUNDS.get(pos);
        String track = be.current();
        if (cur != null && (!want || !cur.track.equals(track) || cur.start != be.start)) {
            mc.getSoundManager().stop(cur.sound);
            SOUNDS.remove(pos);
            cur = null;
        }
        if (want && cur == null && !LOADING.contains(pos)) {
            LOADING.add(pos);
            long start = be.start;
            Radio.fetch(track, data -> {
                LOADING.remove(pos);
                if (be.isRemoved() || !be.playing || be.start != start || !be.current().equals(track)) return;
                double skip = Math.max(0, (be.getLevel().getGameTime() - start) / 20.0);
                Radio.Stream s = new Radio.Stream(track, data, pos, skip, be.range);
                SOUNDS.put(pos, new Playing(track, start, s));
                mc.getSoundManager().play(s);
            });
        }
        // morceau fini : on previent le serveur (il passe au suivant)
        if (cur != null && !mc.getSoundManager().isActive(cur.sound) && be.getLevel().getGameTime() - cur.start > 60) {
            SOUNDS.remove(pos);
            CompoundTag t = new CompoundTag();
            t.putInt("x", pos.getX()); t.putInt("y", pos.getY()); t.putInt("z", pos.getZ()); t.putLong("start", cur.start);
            ClientHooks.action("spk_ended", t);
        }
        // lumieres et notes au rythme
        if (be.playing && be.getLevel().getGameTime() % 10 == 0 && d < 32)
            be.getLevel().addParticle(ParticleTypes.NOTE, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, (be.getLevel().getGameTime() / 10 % 24) / 24.0, 0, 0);
    }

    public static void removed(BlockPos pos) {
        Playing p = SOUNDS.remove(pos);
        if (p != null) Minecraft.getInstance().getSoundManager().stop(p.sound);
    }

    public static void open(BlockPos pos) {
        ClientHooks.action("sync", "what", "radio");
        Minecraft.getInstance().setScreen(new SpeakerScreen(pos));
    }

    static void send(BlockPos pos, String op, CompoundTag extra) {
        CompoundTag t = extra == null ? new CompoundTag() : extra;
        t.putInt("x", pos.getX()); t.putInt("y", pos.getY()); t.putInt("z", pos.getZ()); t.putString("op", op);
        ClientHooks.action("spk_set", t);
    }

    /** ecran de l'enceinte */
    static final class SpeakerScreen extends Screen {
        private final BlockPos pos;
        private int scrollL = 0, scrollR = 0;
        private final List<Object[]> hits = new ArrayList<>();
        private int mx, my;

        SpeakerScreen(BlockPos pos) { super(Component.literal("Enceinte")); this.pos = pos; }

        private Speaker.SpeakerBE be() {
            var l = Minecraft.getInstance().level;
            return l != null && l.getBlockEntity(pos) instanceof Speaker.SpeakerBE b ? b : null;
        }

        @Override public boolean isPauseScreen() { return false; }

        private void btn(GuiGraphics g, int x, int y, int w, int h, String label, int col, Runnable r) {
            boolean hv = mx >= x && my >= y && mx < x + w && my < y + h;
            Draw.round(g, x, y, w, h, 5, hv ? Draw.mix(col, 0xFFFFFFFF, 0.2f) : col);
            g.drawCenteredString(font, Draw.cut(font, label, w - 4), x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF);
            hits.add(new Object[]{x, y, w, h, r});
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
            mx = mouseX; my = mouseY;
            hits.clear();
            renderBackground(g);
            Speaker.SpeakerBE be = be();
            if (be == null) { onClose(); return; }
            int w = Math.min(380, width - 20), h = Math.min(240, height - 20), x = (width - w) / 2, y = (height - h) / 2;
            Draw.round(g, x - 1, y - 1, w + 2, h + 2, 10, 0xFFFF375F);
            Draw.roundGradient(g, x, y, w, h, 9, 0xF01A1020, 0xF00B0710);
            Draw.roundGradient(g, x, y, w, 34, 9, 0xFFFF375F, 0xFF5A1030);
            g.drawString(font, "♫ Enceinte", x + 10, y + 6, 0xFFFFFFFF, true);
            String now = be.playing && !be.list.isEmpty() ? "En lecture : " + Radio.pretty(be.current()) : be.list.isEmpty() ? "Ajoute des musiques à droite" : "En pause";
            Draw.text(g, font, Draw.cut(font, now, Math.round((w - 20) / 0.8f)), x + 10, y + 20, 0xEEFFFFFF, 0.8f, false);
            // commandes
            int by = y + 40;
            btn(g, x + 10, by, 26, 16, "⏮", 0xFF3B2030, () -> SpeakerClient.send(pos, "prev", null));
            btn(g, x + 40, by, 40, 16, be.playing ? "❚❚" : "▶", 0xFFFF375F, () -> SpeakerClient.send(pos, be.playing ? "pause" : "play", null));
            btn(g, x + 84, by, 26, 16, "⏭", 0xFF3B2030, () -> SpeakerClient.send(pos, "next", null));
            String[] modes = {"Dans l'ordre", "Aléatoire", "Répéter"};
            btn(g, x + 116, by, 74, 16, modes[be.mode % 3], 0xFF3B2030, () -> SpeakerClient.send(pos, "mode", null));
            // portee + canal
            int ry = by + 22;
            g.drawString(font, "Portée : " + be.range + " blocs", x + 10, ry + 4, 0xFFE0D8F0, false);
            btn(g, x + 110, ry, 16, 16, "−", 0xFF3B2030, () -> { CompoundTag t = new CompoundTag(); t.putInt("d", -4); SpeakerClient.send(pos, "range", t); });
            btn(g, x + 130, ry, 16, 16, "+", 0xFF3B2030, () -> { CompoundTag t = new CompoundTag(); t.putInt("d", 4); SpeakerClient.send(pos, "range", t); });
            g.drawString(font, "Canal : " + (be.channel == 0 ? "seule" : be.channel), x + 156, ry + 4, 0xFFE0D8F0, false);
            btn(g, x + 226, ry, 16, 16, "◀", 0xFF3B2030, () -> { CompoundTag t = new CompoundTag(); t.putInt("d", -1); SpeakerClient.send(pos, "channel", t); });
            btn(g, x + 246, ry, 16, 16, "▶", 0xFF3B2030, () -> { CompoundTag t = new CompoundTag(); t.putInt("d", 1); SpeakerClient.send(pos, "channel", t); });
            Draw.text(g, font, "Même canal = même musique en même temps", x + 156, ry + 18, 0xFF8E8E98, 0.6f, false);
            // playlist (gauche) / musiques du serveur (droite)
            int ly = ry + 30, lh = y + h - ly - 8, half = (w - 30) / 2;
            g.drawString(font, "PLAYLIST (" + be.list.size() + ")", x + 10, ly, 0xFF8E8E98, false);
            g.drawString(font, "MUSIQUES DU SERVEUR", x + 20 + half, ly, 0xFF8E8E98, false);
            int top = ly + 11, bottom = y + h - 8;
            g.enableScissor(x + 8, top, x + 12 + half, bottom);
            for (int i = 0; i < be.list.size(); i++) {
                int yy = top + i * 16 - scrollL;
                if (yy + 14 < top || yy > bottom) continue;
                boolean cur = i == Math.floorMod(be.idx, Math.max(1, be.list.size()));
                Draw.round(g, x + 10, yy, half, 14, 4, cur ? 0xFF5A1030 : 0xFF221822);
                g.drawString(font, Draw.cut(font, (cur && be.playing ? "♫ " : (i + 1) + ". ") + Radio.pretty(be.list.get(i)), half - 30), x + 14, yy + 3, 0xFFFFFFFF, false);
                int idx = i;
                if (yy >= top && yy + 14 <= bottom) {
                    btn(g, x + 10 + half - 26, yy + 1, 12, 12, "▶", 0xFF15803D, () -> { CompoundTag t = new CompoundTag(); t.putInt("i", idx); SpeakerClient.send(pos, "play", t); });
                    btn(g, x + 10 + half - 13, yy + 1, 12, 12, "✖", 0xFF7F1D1D, () -> { CompoundTag t = new CompoundTag(); t.putInt("i", idx); SpeakerClient.send(pos, "remove", t); });
                }
            }
            g.disableScissor();
            g.enableScissor(x + 18 + half, top, x + w - 8, bottom);
            List<String> tracks = ClientState.tracks;
            if (tracks.isEmpty()) Draw.text(g, font, "Aucune musique sur le serveur", x + 20 + half, top + 2, 0xFF8E8E98, 0.75f, false);
            for (int i = 0; i < tracks.size(); i++) {
                int yy = top + i * 16 - scrollR;
                if (yy + 14 < top || yy > bottom) continue;
                String tr = tracks.get(i);
                Draw.round(g, x + 20 + half, yy, half, 14, 4, 0xFF221822);
                g.drawString(font, Draw.cut(font, Radio.pretty(tr), half - 20), x + 24 + half, yy + 3, 0xFFE0D8F0, false);
                if (yy >= top && yy + 14 <= bottom) btn(g, x + 20 + 2 * half - 13, yy + 1, 12, 12, "+", 0xFFFF375F, () -> { CompoundTag t = new CompoundTag(); t.putString("t", tr); SpeakerClient.send(pos, "add", t); });
            }
            g.disableScissor();
        }

        @Override
        public boolean mouseClicked(double x, double y, int b) {
            for (int i = hits.size() - 1; i >= 0; i--) {
                Object[] h = hits.get(i);
                int hx = (int) h[0], hy = (int) h[1], hw = (int) h[2], hh = (int) h[3];
                if (x >= hx && y >= hy && x < hx + hw && y < hy + hh) {
                    ((Runnable) h[4]).run();
                    Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 1.6f, 0.25f));
                    return true;
                }
            }
            return super.mouseClicked(x, y, b);
        }

        @Override
        public boolean mouseScrolled(double x, double y, double d) {
            if (x < width / 2.0) scrollL = Math.max(0, scrollL - (int) (d * 16));
            else scrollR = Math.max(0, scrollR - (int) (d * 16));
            return true;
        }
    }
}
