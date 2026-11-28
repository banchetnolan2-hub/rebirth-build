package rebirth.tech.games;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;

public class MPong extends MultiGame {
    public static final float PH = 20, PX0 = 6, PX1 = 151, PW = 3, BS = 3;
    final float[] py = {40, 40};
    float bx, by, vx, vy;
    final int[] score = {0, 0};
    int serve;

    public MPong(RandomSource r) { super(2, r); reset(r.nextBoolean() ? 1 : -1); }

    private void reset(int dir) {
        bx = 78.5f; by = 48.5f; vx = 1.7f * dir; vy = (r.nextFloat() - 0.5f) * 1.8f; serve = 30;
    }

    @Override public boolean realtime() { return true; }

    @Override
    public void tick() {
        if (over()) return;
        for (int i = 0; i < 2; i++) {
            if ((input[i] & UP) != 0) py[i] -= 2.6f;
            if ((input[i] & DOWN) != 0) py[i] += 2.6f;
            py[i] = Math.max(0, Math.min(GameInfo.H - PH, py[i]));
        }
        if (serve > 0) { serve--; return; }
        bx += vx; by += vy;
        if (by < 0) { by = 0; vy = -vy; }
        if (by > GameInfo.H - BS) { by = GameInfo.H - BS; vy = -vy; }
        if (vx < 0 && bx <= PX0 + PW && bx >= PX0 - 3 && by + BS >= py[0] && by <= py[0] + PH) hit(0);
        if (vx > 0 && bx + BS >= PX1 && bx + BS <= PX1 + PW + 3 && by + BS >= py[1] && by <= py[1] + PH) hit(1);
        if (bx < -6) { score[1]++; reset(-1); }
        if (bx > GameInfo.W + 6) { score[0]++; reset(1); }
        for (int i = 0; i < 2; i++) if (score[i] >= 7) winner = i;
    }

    private void hit(int p) {
        vx = -vx * 1.07f;
        vx = Math.max(-4.6f, Math.min(4.6f, vx));
        vy += ((by + BS / 2) - (py[p] + PH / 2)) * 0.09f;
        bx = p == 0 ? PX0 + PW : PX1 - BS;
    }

    @Override
    public void write(CompoundTag t, int viewer) {
        t.putFloat("p0", py[0]); t.putFloat("p1", py[1]);
        t.putFloat("bx", bx); t.putFloat("by", by); t.putFloat("vx", vx);
        t.putIntArray("score", score);
        t.putInt("serve", serve);
    }
}
