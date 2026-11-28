package rebirth.plus.server.ev;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Blocks;

import java.util.*;

/** Ile 11 : Capture du drapeau, rouge contre bleu. */
final class Ctf extends Game {
    static final BlockPos[] FLAG = {new BlockPos(11220, 884, -11264), new BlockPos(11308, 884, -11264)};
    static final double[][] BASE = {{11217.5, -11263.5, -90}, {11311.5, -11263.5, 90}};
    /** porteur du drapeau de l'equipe i (null = drapeau a sa place) */
    final UUID[] carrier = new UUID[2];
    final int[] caps = new int[2];

    Ctf() { super(11, 112, new int[][]{{11252, 872, -11276}, {11252, 868, -11276}}); }

    @Override public List<Opt> opts() {
        return List.of(Opt.num("caps", "Captures pour gagner", 1, 10, 1, 3),
                Opt.num("min", "Durée (min)", 2, 20, 1, 8),
                Opt.pick("kit", "Kit de départ", 0, KITS));
    }

    @Override public boolean teamGame() { return true; }
    @Override public String how() { return "Vole le drapeau adverse et ramène-le à ta base (" + opt("caps") + " captures)"; }
    @Override protected int timeLimit() { return opt("min") * 1200; }

    void flags() {
        for (int i = 0; i < 2; i++) level().setBlock(FLAG[i], (i == 0 ? Blocks.RED_BANNER : Blocks.BLUE_BANNER).defaultBlockState().setValue(BannerBlock.ROTATION, 4), 3);
    }

    static boolean near(ServerPlayer p, BlockPos b) { return Math.abs(p.getX() - b.getX() - 0.5) < 2.6 && Math.abs(p.getZ() - b.getZ() - 0.5) < 2.6 && p.getY() >= 881 && p.getY() < 886; }
    static boolean inField(ServerPlayer p) { return p.getX() >= 11212 && p.getX() < 11317 && p.getZ() >= -11293 && p.getZ() < -11234 && p.getY() >= 878 && p.getY() < 901; }

    @Override protected void prepare(List<ServerPlayer> ps) {
        carrier[0] = carrier[1] = null; caps[0] = caps[1] = 0;
        Ev.cmd("team add ctf_r"); Ev.cmd("team add ctf_b");
        Ev.cmd("team modify ctf_r color red"); Ev.cmd("team modify ctf_b color blue");
        Ev.cmd("team modify ctf_r friendlyFire false"); Ev.cmd("team modify ctf_b friendlyFire false");
        flags();
        for (ServerPlayer p : ps) {
            int tm = team(p);
            Ev.cmd("team join " + (tm == 0 ? "ctf_r " : "ctf_b ") + p.getScoreboardName());
            Ev.tp(p, BASE[tm][0], 881, BASE[tm][1], (float) BASE[tm][2]);
            ItemStack st = Ev.named(Items.STICK, "Bâton de capture", 1);
            st.enchant(Enchantments.KNOCKBACK, 1);
            Ev.give(p, st);
            score.put(p.getUUID(), 0);
        }
    }

    @Override protected void tick(List<ServerPlayer> ps) {
        for (int f = 0; f < 2; f++) {
            if (carrier[f] == null) continue;
            ServerPlayer c = level().getServer().getPlayerList().getPlayer(carrier[f]);
            if (c == null || !in.contains(carrier[f]) || !inField(c)) dropFlag(f);
        }
        for (ServerPlayer p : ps) {
            int tm = team(p), enemy = 1 - tm;
            if (carrier[enemy] == null && near(p, FLAG[enemy])) {
                carrier[enemy] = p.getUUID();
                level().setBlock(FLAG[enemy], Blocks.AIR.defaultBlockState(), 3);
                Ev.title(live(), p.getGameProfile().getName() + " a le drapeau " + (enemy == 0 ? "ROUGE" : "BLEU") + " !", "", enemy == 0 ? 0xFF5555 : 0x5599FF);
                Ev.sound(live(), "minecraft:block.note_block.bell", 1.2f);
            }
            if (p.getUUID().equals(carrier[enemy])) {
                if (t % 20 == 0) p.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, false, false));
                if (carrier[tm] == null && near(p, FLAG[tm])) {
                    caps[tm]++;
                    score.merge(p.getUUID(), 1, Integer::sum);
                    Ev.addPoints(p, 1);
                    carrier[enemy] = null;
                    flags();
                    Ev.title(live(), "CAPTURE " + (tm == 0 ? "ROUGE" : "BLEUE") + " !", "Rouge " + caps[0] + " - " + caps[1] + " Bleu", tm == 0 ? 0xFF5555 : 0x5599FF);
                    Ev.sound(live(), "minecraft:ui.toast.challenge_complete", 1f);
                    if (caps[tm] >= opt("caps")) { finishTeam(tm); return; }
                }
            }
        }
        if (t % 60 == 0) for (ServerPlayer p : ps) p.addEffect(new MobEffectInstance(MobEffects.HEAL, 1, 0, false, false));
        boolean r = false, b = false;
        for (ServerPlayer p : ps) { if (team(p) == 0) r = true; else b = true; }
        if (!r || !b) finishTeam(r ? 0 : 1);
    }

    void dropFlag(int f) {
        carrier[f] = null;
        flags();
        Ev.title(live(), "Le drapeau " + (f == 0 ? "ROUGE" : "BLEU") + " est revenu à sa base", "", 0xAAAAAA);
    }

    @Override protected void died(ServerPlayer p) {
        for (int f = 0; f < 2; f++) if (p.getUUID().equals(carrier[f])) dropFlag(f);
    }

    @Override protected void fell(ServerPlayer p) {
        died(p);
        int tm = team(p);
        Ev.tp(p, BASE[tm][0], 881, BASE[tm][1], (float) BASE[tm][2]);
    }

    @Override protected void timeUp() {
        if (caps[0] == caps[1]) finish(List.of(), "Égalité " + caps[0] + " - " + caps[1]); else finishTeam(caps[0] > caps[1] ? 0 : 1);
    }

    @Override protected void cleanup() {
        carrier[0] = carrier[1] = null;
        flags();
        for (ServerPlayer p : live()) Ev.tp(p, 11264.5, 882, -11222.5, 180);
        Ev.cmd("team empty ctf_r"); Ev.cmd("team empty ctf_b");
    }

    @Override public List<String[]> board() {
        List<String[]> r = new ArrayList<>();
        r.add(new String[]{"Équipe ROUGE", caps[0] + " / " + opt("caps")});
        r.add(new String[]{"Équipe BLEUE", caps[1] + " / " + opt("caps")});
        for (String[] row : super.board()) r.add(new String[]{row[0], row[1] + " capture(s)"});
        return r;
    }

    @Override protected String[] hud(ServerPlayer p) {
        int tm = team(p);
        String st = p.getUUID().equals(carrier[1 - tm]) ? "Tu as le drapeau ! Ramène-le à ta base !" : carrier[tm] != null ? "⚠ Ton drapeau a été volé !" : "Vole le drapeau adverse !";
        return new String[]{"⚑ ROUGE " + caps[0] + " - " + caps[1] + " BLEU   (" + opt("caps") + " pour gagner)", (tm == 0 ? "Tu es ROUGE • " : "Tu es BLEU • ") + st};
    }
}
