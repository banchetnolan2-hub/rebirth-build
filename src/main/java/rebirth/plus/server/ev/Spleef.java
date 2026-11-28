package rebirth.plus.server.ev;

import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;

import java.util.*;

/** Ile 3 : Spleef. On casse la neige sous les autres ; dernier debout gagne la manche. */
final class Spleef extends Game {
    static final int CX = 7168, CZ = -6912, Y = 889;
    int round, pauseBetween;
    final Map<UUID, Integer> wins = new HashMap<>();

    Spleef() { super(3, 92, new int[][]{{7150, 873, -6928}, {7150, 869, -6928}}); }

    @Override public List<Opt> opts() {
        return List.of(Opt.pick("rounds", "Manches", 0, "1", "3", "5"),
                Opt.pick("size", "Taille de l'arène", 1, "Petite", "Grande"));
    }

    @Override public String how() { return "Casse la neige sous les autres. Dernier debout gagne !"; }

    int rounds() { return new int[]{1, 3, 5}[opt("rounds")]; }
    int half() { return opt("size") == 0 ? 10 : 15; }

    void floor() {
        Ev.fill(CX - 15, Y, CZ - 15, CX + 15, Y, CZ + 15, Blocks.AIR.defaultBlockState());
        int h = half();
        Ev.fill(CX - h, Y, CZ - h, CX + h, Y, CZ + h, Blocks.SNOW_BLOCK.defaultBlockState());
    }

    void place(List<ServerPlayer> ps) {
        int h = half() - 3;
        List<double[]> spots = new ArrayList<>();
        for (int x = -h; x <= h; x += 6) for (int z = -h; z <= h; z += 6) spots.add(new double[]{CX + x + 0.5, CZ + z + 0.5});
        Collections.shuffle(spots);
        int i = 0;
        for (ServerPlayer p : ps) {
            double[] s = spots.get(i++ % spots.size());
            Ev.tp(p, s[0], Y + 1, s[1], (float) Math.toDegrees(Math.atan2(-(CX + 0.5 - s[0]), CZ + 0.5 - s[1])));
            Ev.clearKit(p);
            ItemStack sh = Ev.named(Items.DIAMOND_SHOVEL, "Pelle de Spleef", 1);
            sh.enchant(Enchantments.BLOCK_EFFICIENCY, 5);
            ListTag cd = new ListTag(); cd.add(StringTag.valueOf("minecraft:snow_block"));
            sh.getOrCreateTag().put("CanDestroy", cd);
            Ev.give(p, sh);
        }
    }

    @Override protected void prepare(List<ServerPlayer> ps) {
        round = 1; wins.clear(); pauseBetween = 0;
        floor();
        place(ps);
    }

    @Override protected void tick(List<ServerPlayer> ps) {
        if (pauseBetween > 0) {
            if (--pauseBetween == 0) {
                floor();
                List<ServerPlayer> back = new ArrayList<>();
                for (UUID u : names.keySet()) {
                    ServerPlayer p = level().getServer().getPlayerList().getPlayer(u);
                    if (p != null) { back.add(p); in.add(u); out.remove(u); }
                }
                place(back);
                state = State.COUNTDOWN; cd = 70;
            }
            return;
        }
        for (ServerPlayer p : ps) if (p.getY() < Y - 1 && p.getY() > 870) { eliminate(p, "Tombé !"); Ev.tp(p, CX, Y + 1, -6886, 180); }
        int alive = in.size();
        if (alive == 0 || (names.size() >= 2 && alive <= 1)) endRound();
    }

    void endRound() {
        ServerPlayer w = live().isEmpty() ? null : live().get(0);
        if (w != null) {
            wins.merge(w.getUUID(), 1, Integer::sum);
            score.put(w.getUUID(), wins.get(w.getUUID()));
            Ev.title(around(), "Manche " + round + " : " + w.getGameProfile().getName(), rounds() > 1 ? "Manches gagnées : " + wins.get(w.getUUID()) : "", 0xFFD700);
            Ev.clearKit(w);
            Ev.tp(w, CX, Y + 1, -6886, 180);
        }
        int need = rounds() / 2 + 1;
        if (round >= rounds() || (w != null && rounds() > 1 && wins.get(w.getUUID()) >= need)) { finishByScore(); return; }
        round++;
        in.clear();
        pauseBetween = 100;
    }

    @Override protected void fell(ServerPlayer p) { eliminate(p, "Tombé !"); Ev.tp(p, CX, Y + 1, -6886, 180); }

    @Override protected void cleanup() { floor(); pauseBetween = 0; }

    @Override public List<String[]> board() {
        List<String[]> r = new ArrayList<>();
        List<UUID> l = new ArrayList<>(names.keySet());
        l.sort((a, b) -> {
            int c = Integer.compare(wins.getOrDefault(b, 0), wins.getOrDefault(a, 0));
            return c != 0 ? c : Boolean.compare(in.contains(b), in.contains(a));
        });
        for (UUID u : l) r.add(new String[]{names.get(u), (rounds() > 1 ? wins.getOrDefault(u, 0) + " manche(s)" : "") + (in.contains(u) ? "  ✔" : "")});
        return r;
    }

    @Override protected String[] hud(ServerPlayer p) {
        if (pauseBetween > 0) return new String[]{"Manche suivante…", "Manche " + round + " / " + rounds()};
        return new String[]{"❄ Encore en vie : " + in.size() + " / " + names.size(), rounds() > 1 ? "Manche " + round + " / " + rounds() + "  •  tes manches : " + wins.getOrDefault(p.getUUID(), 0) : "Casse la neige sous les autres !"};
    }
}
