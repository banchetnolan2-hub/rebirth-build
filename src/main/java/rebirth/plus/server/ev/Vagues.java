package rebirth.plus.server.ev;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.phys.AABB;

import java.util.*;

/** Ile 1 : Arene des Vagues. Survivre a N vagues de monstres. */
final class Vagues extends Game {
    static final AABB ARENA = new AABB(6888, 881, 7144, 6937, 895, 7193);
    static final int[][] SPAWN = {{6930, 7168}, {6894, 7168}, {6912, 7150}, {6925, 7155}};
    int wave, wait;
    final Map<UUID, Integer> kills = new HashMap<>();

    Vagues() { super(1, 102, new int[][]{{6892, 873, 7160}, {6892, 869, 7160}}); }

    @Override public List<Opt> opts() {
        return List.of(Opt.num("waves", "Nombre de vagues", 3, 25, 1, 15),
                Opt.pick("diff", "Difficulté", 1, DIFF),
                Opt.pick("kit", "Kit de départ", 4, KITS));
    }

    @Override public String how() { return "Survivez à " + opt("waves") + " vagues de monstres !"; }

    void gate(boolean closed) {
        Ev.fill(6910, 882, 7192, 6914, 885, 7193, closed ? Blocks.IRON_BARS.defaultBlockState().setValue(IronBarsBlock.EAST, true).setValue(IronBarsBlock.WEST, true) : Blocks.AIR.defaultBlockState());
    }

    List<Mob> mobs() {
        List<Mob> l = new ArrayList<>();
        for (Entity e : level().getEntities((Entity) null, ARENA, e -> e instanceof Mob)) l.add((Mob) e);
        return l;
    }

    void clearMobs() { for (Mob m : mobs()) m.discard(); }

    @Override protected void prepare(List<ServerPlayer> ps) {
        wave = 0; wait = 40; kills.clear();
        clearMobs();
        int i = 0;
        for (ServerPlayer p : ps) { Ev.tp(p, 6912.5 + (i % 5) - 2, 882, 7175.5 + (i / 5), 180); i++; }
        gate(true);
    }

    static void add(Map<EntityType<?>, Integer> m, EntityType<?> t, int n) { if (n > 0) m.merge(t, n, Integer::sum); }

    Map<EntityType<?>, Integer> waveMobs(int w) {
        Map<EntityType<?>, Integer> m = new LinkedHashMap<>();
        add(m, EntityType.ZOMBIE, (w >= 1 ? 4 : 0) + (w >= 5 ? 4 : 0) + (w >= 10 ? 4 : 0));
        add(m, EntityType.SKELETON, (w >= 2 ? 2 : 0) + (w >= 4 ? 2 : 0));
        add(m, EntityType.SPIDER, (w >= 3 ? 1 : 0) + (w >= 5 ? 1 : 0));
        add(m, EntityType.CREEPER, (w >= 3 ? 1 : 0) + (w >= 6 ? 1 : 0));
        add(m, EntityType.WITCH, (w >= 7 ? 1 : 0) + (w >= 11 ? 1 : 0));
        add(m, EntityType.VINDICATOR, (w >= 8 ? 2 : 0) + (w >= 12 ? 2 : 0));
        add(m, EntityType.HUSK, w >= 9 ? 4 : 0);
        add(m, EntityType.STRAY, w >= 10 ? 2 : 0);
        int diff = opt("diff");
        if (diff > 0) { add(m, EntityType.RAVAGER, (w >= 13 ? 1 : 0) + (w >= 15 ? 1 : 0)); add(m, EntityType.EVOKER, w >= 14 ? 1 : 0); }
        double mult = (diff == 0 ? 0.6 : diff == 2 ? 1.3 : 1.0) * (w > 15 ? 1 + (w - 15) * 0.2 : 1.0) * Math.max(1.0, 0.7 + names.size() * 0.15);
        m.replaceAll((k, v) -> Math.max(1, (int) Math.round(v * mult)));
        return m;
    }

    void spawnWave() {
        int i = 0;
        boolean hard = opt("diff") == 2;
        for (var e : waveMobs(wave).entrySet()) for (int n = 0; n < e.getValue(); n++) {
            int[] s = SPAWN[i++ % SPAWN.length];
            Entity ent = e.getKey().create(level());
            if (!(ent instanceof Mob mob)) continue;
            mob.moveTo(s[0] + 0.5 + (n % 3) - 1, 882, s[1] + 0.5, 0, 0);
            mob.finalizeSpawn(level(), level().getCurrentDifficultyAt(BlockPos.containing(s[0], 882, s[1])), MobSpawnType.COMMAND, null, null);
            mob.setPersistenceRequired();
            mob.addTag("ev_mob");
            if (hard && mob.getAttribute(Attributes.MAX_HEALTH) != null) {
                mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(mob.getMaxHealth() * 1.5);
                mob.setHealth(mob.getMaxHealth());
            }
            level().addFreshEntity(mob);
        }
        Ev.title(live(), "VAGUE " + wave, wave == opt("waves") ? "Dernière vague !" : "/ " + opt("waves"), 0xFF5555);
        Ev.sound(live(), "minecraft:event.raid.horn", 1f);
    }

    @Override protected void tick(List<ServerPlayer> ps) {
        for (ServerPlayer p : ps) if (!ARENA.contains(p.position())) eliminate(p, "Sorti de l'arène");
        if (in.isEmpty()) { finish(List.of(), "Les monstres (vague " + wave + ")"); return; }
        if (t % 10 != 0) return;
        if (mobs().isEmpty()) {
            if (wave >= opt("waves")) { finish(live(), null); return; }
            if (wait > 0) { wait -= 10; return; }
            wave++; wait = 60;
            for (UUID u : in) score.put(u, wave);
            spawnWave();
        }
    }

    @Override protected void died(ServerPlayer p) { eliminate(p, "Tombé à la vague " + wave); }

    @Override protected void cleanup() { clearMobs(); gate(false); }

    @Override public List<String[]> board() {
        List<String[]> r = new ArrayList<>();
        r.add(new String[]{"Vague", wave + " / " + opt("waves")});
        for (UUID u : names.keySet()) r.add(new String[]{names.get(u), in.contains(u) ? "en vie" : "éliminé"});
        return r;
    }

    @Override protected String[] hud(ServerPlayer p) {
        int left = mobs().size();
        return new String[]{"⚔ Vague " + wave + " / " + opt("waves"), left > 0 ? "Monstres restants : " + left + "   •   en vie : " + in.size() : "Prochaine vague…"};
    }
}
