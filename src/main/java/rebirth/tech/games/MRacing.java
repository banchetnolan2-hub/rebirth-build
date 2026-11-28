package rebirth.tech.games;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** Mini Racing : circuit vu de dessus, 3 tours. */
public class MRacing extends MultiGame {
    /** points du circuit (boucle fermee) sur la toile 160 x 100 */
    public static final float[][] TRACK = {{22, 52}, {26, 26}, {48, 13}, {80, 18}, {108, 12}, {138, 20}, {148, 44}, {136, 66}, {112, 72}, {96, 86}, {66, 86}, {44, 76}, {26, 74}};
    public static final float HALF = 9.5f;
    public static final int LAPS = 3;
    final float[] x, y, a, v;
    final int[] next, lap;
    int countdown = 60;

    public MRacing(int n, RandomSource r) {
        super(n, r);
        x = new float[n]; y = new float[n]; a = new float[n]; v = new float[n]; next = new int[n]; lap = new int[n];
        float[] p0 = TRACK[0], p1 = TRACK[1];
        float ang = (float) Math.atan2(p1[1] - p0[1], p1[0] - p0[0]);
        float px = -Mth.sin(ang), py = Mth.cos(ang);
        for (int i = 0; i < n; i++) {
            float off = (i - (n - 1) / 2f) * 4.5f;
            x[i] = p0[0] + px * off; y[i] = p0[1] + py * off; a[i] = ang; next[i] = 1;
        }
    }

    @Override public boolean realtime() { return true; }

    public static float distToTrack(float px, float py) {
        float best = Float.MAX_VALUE;
        for (int i = 0; i < TRACK.length; i++) {
            float[] p = TRACK[i], q = TRACK[(i + 1) % TRACK.length];
            float dx = q[0] - p[0], dy = q[1] - p[1];
            float t = Math.max(0, Math.min(1, ((px - p[0]) * dx + (py - p[1]) * dy) / (dx * dx + dy * dy)));
            float ex = p[0] + dx * t - px, ey = p[1] + dy * t - py;
            best = Math.min(best, ex * ex + ey * ey);
        }
        return (float) Math.sqrt(best);
    }

    @Override
    public void tick() {
        if (over()) return;
        if (countdown > 0) { countdown--; return; }
        for (int i = 0; i < n; i++) {
            if (!alive[i]) continue;
            int m = input[i];
            if ((m & UP) != 0) v[i] += 0.07f;
            else if ((m & DOWN) != 0) v[i] -= 0.1f;
            else v[i] *= 0.985f;
            boolean road = distToTrack(x[i], y[i]) < HALF;
            float max = road ? 2.1f : 0.8f;
            if (v[i] > max) v[i] -= (v[i] - max) * 0.25f;
            v[i] = Math.max(-0.6f, v[i]);
            float turn = ((m & LEFT) != 0 ? -1 : 0) + ((m & RIGHT) != 0 ? 1 : 0);
            a[i] += turn * 0.075f * Math.min(1f, Math.abs(v[i]) / 1.1f) * Math.signum(v[i] == 0 ? 1 : v[i]);
            x[i] += Mth.cos(a[i]) * v[i];
            y[i] += Mth.sin(a[i]) * v[i];
            if (x[i] < 2 || x[i] > GameInfo.W - 2) { x[i] = Mth.clamp(x[i], 2, GameInfo.W - 2); v[i] *= -0.3f; }
            if (y[i] < 2 || y[i] > GameInfo.H - 2) { y[i] = Mth.clamp(y[i], 2, GameInfo.H - 2); v[i] *= -0.3f; }
            float[] cp = TRACK[next[i]];
            if (Math.hypot(cp[0] - x[i], cp[1] - y[i]) < 16) {
                if (next[i] == 0) { lap[i]++; if (lap[i] >= LAPS) { winner = i; return; } }
                next[i] = (next[i] + 1) % TRACK.length;
            }
        }
        // petites collisions entre voitures
        for (int i = 0; i < n; i++) for (int j = i + 1; j < n; j++) {
            float dx = x[j] - x[i], dy = y[j] - y[i], d = (float) Math.sqrt(dx * dx + dy * dy);
            if (d > 0.01f && d < 4.5f) {
                float push = (4.5f - d) / 2 / d;
                x[i] -= dx * push; y[i] -= dy * push; x[j] += dx * push; y[j] += dy * push;
                v[i] *= 0.92f; v[j] *= 0.92f;
            }
        }
        dirty = true;
    }

    @Override
    public void write(CompoundTag t, int viewer) {
        int[] px = new int[n], py = new int[n], pa = new int[n];
        for (int i = 0; i < n; i++) { px[i] = Math.round(x[i] * 100); py[i] = Math.round(y[i] * 100); pa[i] = Math.round(a[i] * 1000); }
        t.putIntArray("x", px); t.putIntArray("y", py); t.putIntArray("a", pa); t.putIntArray("lap", lap); t.putInt("cd", countdown);
    }
}
