package rebirth.plus.server.ev;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/** Ile 9 : la Course d'Elytres. 40 anneaux dans l'ordre sans toucher le sol. Solo ou depart commun. */
final class Elytres extends SoloGame {
    static final int[][] RINGS = {{11321,959,11370},{11355,960,11364},{11386,958,11345},{11407,956,11315},{11416,952,11279},{11409,946,11242},{11390,941,11212},{11362,935,11192},{11331,930,11182},{11303,926,11183},{11279,924,11189},{11261,923,11197},{11246,924,11204},{11231,924,11208},{11213,925,11212},{11192,924,11220},{11169,922,11234},{11148,918,11257},{11135,913,11288},{11134,907,11324},{11146,901,11359},{11172,896,11386},{11205,892,11401},{11242,889,11402},{11275,888,11390},{11300,889,11369},{11315,889,11343},{11323,890,11319},{11325,889,11298},{11326,887,11281},{11328,884,11265},{11332,879,11248},{11336,874,11227},{11336,868,11202},{11328,862,11173},{11309,858,11145},{11281,855,11125},{11245,854,11116},{11209,853,11121},{11177,854,11141}};

    Elytres() { super(9, 240, new int[][]{{11252, 872, 11252}, {11252, 868, 11252}}); }

    @Override public List<Opt> opts() {
        return List.of(Opt.num("laps", "Tours du circuit", 1, 5, 1, 1),
                Opt.pick("rockets", "Fusées bonus", 0, "Aucune", "1", "3", "5"),
                Opt.num("min", "Temps limite du tournoi (min)", 1, 20, 1, 5));
    }

    @Override public String how() { return "40 anneaux dans l'ordre, sans toucher le sol ! (plaque d'or)"; }
    @Override String plateObjective() { return "elev"; }
    @Override double[] lobby() { return new double[]{11264.5, 881, 11279.5, 180}; }
    @Override protected boolean fallOk(ServerPlayer p) { return p.getY() >= 845; }
    int laps() { return opt("laps"); }

    @Override void startRun(ServerPlayer p, Run r, boolean tourney) {
        ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
        if (!chest.isEmpty() && !(chest.hasTag() && chest.getTag().getBoolean("rb_ev"))) {
            if (!p.getInventory().add(chest.copy())) { Ev.title(List.of(p), "Enlève ton plastron", "Il faut de la place pour les élytres", 0xFF5555); runs.remove(p.getUUID()); return; }
            p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        }
        ItemStack el = Ev.named(Items.ELYTRA, "Élytres de course", 1);
        Ev.mark(el);
        p.setItemSlot(EquipmentSlot.CHEST, el);
        int n = new int[]{0, 1, 3, 5}[opt("rockets")];
        if (n > 0 && r.lap == 0) Ev.give(p, new ItemStack(Items.FIREWORK_ROCKET, n));
        Ev.tp(p, 11264.5, 966, 11264.5, 20);
        p.setXRot(10);
    }

    @Override int tickRun(ServerPlayer p, Run r, int plate) {
        if (r.cp < RINGS.length) {
            int[] g = RINGS[r.cp];
            if (r.t % 4 == 0) level().sendParticles(p, ParticleTypes.END_ROD, true, g[0] + 0.5, g[1] + 0.5, g[2] + 0.5, 8, 2, 2, 2, 0.01);
            if (p.distanceToSqr(g[0] + 0.5, g[1] + 0.5, g[2] + 0.5) <= 36) {
                r.cp++;
                Ev.sound(List.of(p), "minecraft:entity.experience_orb.pickup", 0.8f + r.cp / 40f);
                if (r.cp >= RINGS.length) {
                    r.lap++;
                    if (r.lap >= laps()) return 1;
                    r.cp = 0;
                    Ev.title(List.of(p), "TOUR " + (r.lap + 1) + " / " + laps(), "", 0x55FFFF);
                    Ev.tp(p, 11264.5, 966, 11264.5, 20);
                }
            }
        }
        if (r.t > 30 && p.onGround()) return -1;
        return 0;
    }

    @Override void endRun(ServerPlayer p, boolean ok) { Ev.clearKit(p); Ev.tp(p, 11264.5, 881, 11279.5, 180); }
    @Override void retry(ServerPlayer p, Run r) { r.cp = 0; Ev.tp(p, 11264.5, 966, 11264.5, 20); }
    @Override String progress(Run r) { return "anneau " + r.cp + "/40" + (laps() > 1 ? "  tour " + Math.min(laps(), r.lap + 1) + "/" + laps() : ""); }
}
