package rebirth.plus.server.ev;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.*;

/** Ile 7 : Roi de la colline. Rester le plus longtemps au sommet (seul ou en equipe). */
final class Roi extends Game {
    static final double[][] SPOTS = {{17.5, 9216.5}, {15.5, 9224.5}, {9.5, 9231.5}, {0.5, 9233.5}, {-7.5, 9231.5}, {-14.5, 9224.5},
            {-16.5, 9216.5}, {-14.5, 9208.5}, {-8.5, 9201.5}, {0.5, 9199.5}, {9.5, 9201.5}, {15.5, 9208.5}};

    Roi() { super(7, 96, new int[][]{{-12, 872, 9204}, {-12, 868, 9204}}); }

    @Override public List<Opt> opts() {
        return List.of(Opt.num("min", "Durée (min)", 1, 10, 1, 2),
                Opt.pick("teams", "Équipes", 0, "Non", "Oui"),
                Opt.pick("kit", "Kit de départ", 0, KITS));
    }

    @Override public boolean teamGame() { return opt("teams") == 1; }
    @Override public String how() { return "Reste au sommet le plus longtemps possible !"; }
    @Override protected int timeLimit() { return opt("min") * 1200; }

    static boolean onTop(ServerPlayer p) { return p.getX() >= -1 && p.getX() < 2 && p.getZ() >= 9215 && p.getZ() < 9218 && p.getY() >= 895 && p.getY() < 898; }

    @Override protected void prepare(List<ServerPlayer> ps) {
        List<double[]> s = new ArrayList<>(Arrays.asList(SPOTS));
        Collections.shuffle(s);
        int i = 0;
        for (ServerPlayer p : ps) {
            double[] d = s.get(i++ % s.size());
            Ev.tp(p, d[0], 884, d[1], (float) Math.toDegrees(Math.atan2(-(0.5 - d[0]), 9216.5 - d[1])));
            ItemStack st = Ev.named(Items.STICK, "Bâton du Roi", 1);
            st.enchant(Enchantments.KNOCKBACK, 2);
            Ev.give(p, st);
            score.put(p.getUUID(), 0);
        }
    }

    @Override protected void tick(List<ServerPlayer> ps) {
        List<ServerPlayer> top = new ArrayList<>();
        for (ServerPlayer p : ps) if (onTop(p)) top.add(p);
        // en equipe : on ne marque que si une seule equipe tient le sommet
        boolean ok = !teamGame() || top.stream().map(this::team).distinct().count() == 1;
        if (ok) for (ServerPlayer p : top) {
            score.merge(p.getUUID(), 1, Integer::sum);
            if (t % 4 == 0) level().sendParticles(ParticleTypes.WAX_OFF, p.getX(), p.getY() + 2.2, p.getZ(), 2, 0.3, 0.1, 0.3, 0);
        }
        if (t % 60 == 0) for (ServerPlayer p : ps) p.addEffect(new MobEffectInstance(MobEffects.HEAL, 1, 0, false, false));
    }

    int teamTime(int tm) {
        int s = 0;
        for (UUID u : names.keySet()) if (teams.getOrDefault(names.get(u), 0) == tm) s += score.getOrDefault(u, 0);
        return s;
    }

    @Override protected void timeUp() {
        if (teamGame()) { int r = teamTime(0), b = teamTime(1); if (r == b) finish(List.of(), "Égalité !"); else finishTeam(r > b ? 0 : 1); }
        else finishByScore();
    }

    @Override protected void fell(ServerPlayer p) { Ev.tp(p, 0.5, 884, 9233.5, 180); }
    @Override protected void died(ServerPlayer p) {}

    @Override protected void cleanup() {
        for (ServerPlayer p : live()) Ev.tp(p, 0.5, 882, 9246.5, 180);
    }

    @Override public List<String[]> board() {
        List<String[]> r = new ArrayList<>();
        if (teamGame()) { r.add(new String[]{"Équipe ROUGE", Ev.time(teamTime(0))}); r.add(new String[]{"Équipe BLEUE", Ev.time(teamTime(1))}); }
        for (String[] row : super.board()) r.add(new String[]{row[0], Ev.time(Integer.parseInt(row[1]))});
        return r;
    }

    @Override protected String[] hud(ServerPlayer p) {
        String mine = "Ton temps au sommet : " + Ev.time(score.getOrDefault(p.getUUID(), 0));
        if (teamGame()) return new String[]{"👑 " + (team(p) == 0 ? "ROUGE " : "BLEU ") + Ev.time(teamTime(team(p))) + "  vs  " + Ev.time(teamTime(1 - team(p))), mine};
        return new String[]{onTop(p) ? "👑 Tu tiens la colline !" : "👑 Monte au sommet !", mine};
    }
}
