package rebirth.plus.server.ev;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** Ile 6 : le Dropper. Sauter dans le puits sans toucher les obstacles jusqu'en bas. */
final class Dropper extends SoloGame {
    Dropper() { super(6, 84, new int[][]{{-9228, 872, 12}, {-9228, 868, 12}}); }
    @Override public String how() { return "Saute dans le puits et atteins le fond sans rien toucher !"; }
    @Override String plateObjective() { return null; }
    @Override double[] lobby() { return new double[]{-9215.5, 881, 10.5, 180}; }

    static boolean inTop(ServerPlayer p) { return p.getX() >= -9220 && p.getX() < -9211 && p.getZ() >= -4 && p.getZ() < 5 && p.getY() >= 875 && p.getY() < 879; }
    static boolean inShaft(ServerPlayer p) { return p.getX() >= -9220 && p.getX() < -9211 && p.getZ() >= -4 && p.getZ() < 5 && p.getY() >= 658 && p.getY() < 876; }

    @Override boolean autoStart(ServerPlayer p) { return inTop(p); }
    @Override protected boolean fallOk(ServerPlayer p) { return p.getY() >= 655; }

    @Override void startRun(ServerPlayer p, Run r, boolean tourney) { if (tourney) Ev.tp(p, -9215.5, 876, 0.5, 180); }

    @Override int tickRun(ServerPlayer p, Run r, int plate) {
        if (!inShaft(p) && !inTop(p)) return r.t > 10 ? -1 : 0;
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 4, false, false));
        if (p.getY() < 661) return 1;
        if (p.onGround() && p.getY() < 875) return -1;
        return 0;
    }

    @Override void endRun(ServerPlayer p, boolean ok) { Ev.tp(p, -9215.5, 881, 10.5, 180); }
    @Override void retry(ServerPlayer p, Run r) { Ev.tp(p, -9215.5, 876, 0.5, 180); }
    @Override String progress(Run r) { return "chute…"; }
}
