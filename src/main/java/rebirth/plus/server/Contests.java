package rebirth.plus.server;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import rebirth.plus.data.PlayerData;
import rebirth.plus.net.Net;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Evenements du serveur :
 * - Grande chasse au tresor : 1 fois par semaine (jour / heure reglables) ou lancee depuis le tel admin ;
 *   indices de plus en plus precis toutes les 10 min ; prix pour les 3 premiers (Explo coins + pieces + titre de la semaine).
 * - Concours photo / construction : publications Rezo avec #concours, votes des joueurs (1 vote, pas pour soi).
 */
public final class Contests {
    private Contests() {}

    static CompoundTag c() { CompoundTag t = Logic.data().adventure.getCompound("contests"); Logic.data().adventure.put("contests", t); return t; }

    static void say(String title, String sub, int color) {
        for (ServerPlayer o : Logic.server().getPlayerList().getPlayers()) Logic.notify(o, "big", title, sub, color, "✧");
        Logic.server().getPlayerList().broadcastSystemMessage(Component.literal("✧ " + title + " : " + sub).withStyle(ChatFormatting.GOLD), false);
    }

    // ================================================================== chasse au tresor
    static void tick() {
        CompoundTag t = c();
        long now = System.currentTimeMillis();
        // lancement automatique : jour + heure reglables (samedi 20 h par defaut), une fois par semaine
        CompoundTag s = Logic.data().settings;
        int day = s.contains("hunt_day") ? s.getInt("hunt_day") : 6, hour = s.contains("hunt_hour") ? s.getInt("hunt_hour") : 20;
        LocalDateTime dt = LocalDateTime.now();
        long week = now / (7L * 86_400_000L);
        if (day > 0 && dt.getDayOfWeek() == DayOfWeek.of(day) && dt.getHour() == hour && t.getLong("huntWeek") != week && !t.getBoolean("hunt")) {
            t.putLong("huntWeek", week);
            startHunt();
        }
        if (!t.getBoolean("hunt")) return;
        long started = t.getLong("hStart");
        int step = (int) ((now - started) / 600_000L); // une etape toutes les 10 min
        if (step > t.getInt("hStep") && step <= 3) { t.putInt("hStep", step); clue(step); }
        if (now - started > 60 * 60_000L) endHunt();
    }

    public static void startHunt() {
        CompoundTag t = c();
        if (t.getBoolean("hunt")) return;
        ServerLevel l = Logic.server().overworld();
        BlockPos sp = l.getSharedSpawnPos();
        Random r = new Random();
        double a = r.nextDouble() * Math.PI * 2;
        int dist = 300 + r.nextInt(600);
        int x = sp.getX() + (int) Math.round(Math.cos(a) * dist), z = sp.getZ() + (int) Math.round(Math.sin(a) * dist);
        l.getChunk(x >> 4, z >> 4);
        int y = l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        BlockPos chest = new BlockPos(x, y, z);
        l.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
        l.setBlock(chest.above(), Blocks.RED_CARPET.defaultBlockState(), 3);
        t.putBoolean("hunt", true);
        t.putLong("hStart", System.currentTimeMillis());
        t.putInt("hStep", 0);
        t.putInt("hx", x); t.putInt("hy", y); t.putInt("hz", z);
        t.put("hWin", new ListTag());
        Logic.dirty();
        say("GRANDE CHASSE AU TRÉSOR", "Un coffre est caché ! Premier indice : " + hint(0), 0xFFD166);
    }

    private static String hint(int step) {
        CompoundTag t = c();
        ServerLevel l = Logic.server().overworld();
        BlockPos sp = l.getSharedSpawnPos();
        int x = t.getInt("hx"), z = t.getInt("hz");
        double dx = x - sp.getX(), dz = z - sp.getZ();
        String biome = l.getBiome(new BlockPos(x, t.getInt("hy"), z)).unwrapKey().map(k -> Explore.pretty(k.location().toString())).orElse("?");
        return switch (step) {
            case 0 -> "vers " + ExploreBridge.dir(dx, dz) + " du spawn, dans un lieu de type « " + biome + " »";
            case 1 -> "à environ " + Math.round(Math.hypot(dx, dz) / 50) * 50 + " blocs du spawn, " + ExploreBridge.dir(dx, dz);
            case 2 -> "autour de X " + (x / 30 * 30) + " / Z " + (z / 30 * 30) + " (à 30 blocs près)";
            default -> "X " + x + " / Z " + z + " : un tapis rouge marque le coffre !";
        };
    }

    private static void clue(int step) { say("Chasse au trésor : indice " + (step + 1), hint(step), 0xFFD166); }

    /** ouverture d'un coffre : est-ce celui de la chasse ? */
    public static void openedChest(ServerPlayer p, BlockPos pos) {
        CompoundTag t = c();
        if (!t.getBoolean("hunt") || pos.getX() != t.getInt("hx") || pos.getY() != t.getInt("hy") || pos.getZ() != t.getInt("hz")) return;
        ListTag w = t.getList("hWin", Tag.TAG_STRING);
        for (Tag x : w) if (x.getAsString().equals(p.getStringUUID())) return;
        w.add(StringTag.valueOf(p.getStringUUID()));
        t.put("hWin", w);
        int rank = w.size();
        int[] explo = {300, 150, 80}, coins = {750, 375, 180};
        Explore.gainPublic(p, explo[rank - 1], "Chasse au trésor : " + rank + (rank == 1 ? "er" : "e"));
        Logic.addCoins(p, coins[rank - 1], "Chasse au trésor");
        PlayerData d = Logic.pd(p);
        if (rank == 1) {
            // titre de la semaine : on le retire a l'ancien gagnant
            String old = c().getString("hTitle");
            if (!old.isEmpty()) { var e = Logic.data().players.get(UUID.fromString(old)); if (e != null) { e.titles.remove("chasseur_semaine"); if ("chasseur_semaine".equals(e.title)) e.title = ""; } }
            d.titles.add("chasseur_semaine");
            c().putString("hTitle", p.getStringUUID());
        }
        Logic.dirty();
        Logic.syncMe(p);
        say("Chasse au trésor", d.name + " trouve le coffre (" + rank + (rank == 1 ? "er" : "e") + ") !", 0xFFD166);
        if (rank >= 3) endHunt();
    }

    static void endHunt() {
        CompoundTag t = c();
        if (!t.getBoolean("hunt")) return;
        t.putBoolean("hunt", false);
        ServerLevel l = Logic.server().overworld();
        BlockPos chest = new BlockPos(t.getInt("hx"), t.getInt("hy"), t.getInt("hz"));
        if (l.getBlockState(chest).is(Blocks.CHEST)) l.setBlock(chest, Blocks.AIR.defaultBlockState(), 3);
        if (l.getBlockState(chest.above()).is(Blocks.RED_CARPET)) l.setBlock(chest.above(), Blocks.AIR.defaultBlockState(), 3);
        Logic.dirty();
        say("Chasse au trésor terminée", t.getList("hWin", Tag.TAG_STRING).size() + " gagnant(s). Rendez-vous la semaine prochaine !", 0xFFD166);
    }

    // ================================================================== concours photo / construction
    /** type : photo ou construction ; minutes de duree */
    public static void startContest(String type, int minutes) {
        CompoundTag t = c();
        t.putString("type", type);
        t.putLong("end", System.currentTimeMillis() + minutes * 60_000L);
        t.put("entries", new ListTag());
        t.put("votes", new CompoundTag());
        t.putBoolean("contest", true);
        Logic.dirty();
        say("CONCOURS " + (type.equals("photo") ? "PHOTO" : "DE CONSTRUCTION"), "Publie sur le Rézo avec #concours ! Fin dans " + minutes + " min", 0x1DA1F2);
        broadcast();
    }

    /** une publication Rezo : participation si elle contient #concours pendant un concours */
    static boolean entry(ServerPlayer p, PhotoServer.Post po) {
        CompoundTag t = c();
        if (!t.getBoolean("contest") || po.text == null || !po.text.toLowerCase(Locale.ROOT).contains("#concours")) return false;
        if (t.getString("type").equals("photo") && (po.photo == null || po.photo.isEmpty())) {
            Logic.notify(p, "toast", "Concours photo", "Ta publication doit avoir une photo", 0xFF5A5A, "✖");
            return false;
        }
        ListTag e = t.getList("entries", Tag.TAG_COMPOUND);
        for (Tag x : e) if (((CompoundTag) x).getString("a").equals(p.getStringUUID())) { Logic.notify(p, "toast", "Concours", "Tu participes déjà", 0xFF5A5A, "✖"); return false; }
        CompoundTag o = new CompoundTag();
        o.putString("post", po.id); o.putString("a", p.getStringUUID()); o.putString("n", Logic.pd(p).name);
        o.putInt("x", p.getBlockX()); o.putInt("y", p.getBlockY()); o.putInt("z", p.getBlockZ()); o.putString("d", p.level().dimension().location().toString());
        o.putString("txt", po.text);
        e.add(o);
        t.put("entries", e);
        if (t.getString("type").equals("construction")) po.text = po.text + "  [X " + p.getBlockX() + " / Z " + p.getBlockZ() + "]";
        Logic.dirty();
        Logic.notify(p, "toast", "Participation enregistrée", "Bonne chance !", 0x1DA1F2, "✔");
        broadcast();
        return true;
    }

    static void tickContest() {
        CompoundTag t = c();
        if (!t.getBoolean("contest") || System.currentTimeMillis() < t.getLong("end")) return;
        t.putBoolean("contest", false);
        // resultat : le plus de votes
        CompoundTag votes = t.getCompound("votes");
        Map<String, Integer> count = new HashMap<>();
        for (String k : votes.getAllKeys()) count.merge(votes.getString(k), 1, Integer::sum);
        ListTag e = t.getList("entries", Tag.TAG_COMPOUND);
        CompoundTag best = null; int bv = -1;
        for (Tag x : e) { CompoundTag o = (CompoundTag) x; int v = count.getOrDefault(o.getString("post"), 0); if (v > bv) { bv = v; best = o; } }
        if (best == null) { say("Concours terminé", "Aucune participation…", 0x1DA1F2); broadcast(); return; }
        String type = t.getString("type");
        ServerPlayer w = Logic.server().getPlayerList().getPlayer(UUID.fromString(best.getString("a")));
        if (w != null) {
            Logic.addCoins(w, type.equals("photo") ? 450 : 750, "Concours gagné");
            if (type.equals("photo")) Nature.gain(w, 100, "Concours photo gagné");
        } else {
            PlayerData pd = Logic.data().players.get(UUID.fromString(best.getString("a")));
            if (pd != null) pd.coins += type.equals("photo") ? 450 : 750;
        }
        t.putString("lastWin", best.getString("n") + " (" + bv + " vote" + (bv > 1 ? "s" : "") + ")");
        Logic.dirty();
        say("CONCOURS TERMINÉ", best.getString("n") + " gagne avec " + bv + " vote" + (bv > 1 ? "s" : "") + " !", 0x1DA1F2);
        broadcast();
    }

    static void handle(ServerPlayer p, PlayerData d, String action, CompoundTag a) {
        CompoundTag t = c();
        switch (action) {
            case "contest_sync" -> send(p);
            case "contest_vote" -> {
                if (!t.getBoolean("contest")) return;
                String post = a.getString("post");
                for (Tag x : t.getList("entries", Tag.TAG_COMPOUND)) {
                    CompoundTag o = (CompoundTag) x;
                    if (!o.getString("post").equals(post)) continue;
                    if (o.getString("a").equals(p.getStringUUID())) { Logic.notify(p, "toast", "Vote impossible", "Tu ne peux pas voter pour toi", 0xFF5A5A, "✖"); return; }
                    CompoundTag v = t.getCompound("votes");
                    v.putString(p.getStringUUID(), post);
                    t.put("votes", v);
                    Logic.dirty();
                    Logic.notify(p, "toast", "Vote enregistré", "pour " + o.getString("n"), 0x1DA1F2, "✔");
                    broadcast();
                    return;
                }
            }
            case "contest_tp" -> {
                if (!t.getBoolean("contest") || !t.getString("type").equals("construction")) return;
                for (Tag x : t.getList("entries", Tag.TAG_COMPOUND)) {
                    CompoundTag o = (CompoundTag) x;
                    if (!o.getString("post").equals(a.getString("post"))) continue;
                    var lvl = Logic.server().getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, new net.minecraft.resources.ResourceLocation(o.getString("d"))));
                    if (lvl != null) p.teleportTo(lvl, o.getInt("x") + 0.5, o.getInt("y"), o.getInt("z") + 0.5, p.getYRot(), p.getXRot());
                    return;
                }
            }
            case "adm_contest2" -> { if (p.hasPermissions(2)) { startContest(a.getString("type").equals("photo") ? "photo" : "construction", Math.max(5, Math.min(7 * 24 * 60, a.getInt("min")))); AdminLog.log(d.name + " lance un concours " + a.getString("type")); } }
            case "adm_hunt" -> { if (p.hasPermissions(2)) { startHunt(); AdminLog.log(d.name + " lance la chasse au trésor"); } }
            case "adm_hunt_stop" -> { if (p.hasPermissions(2)) endHunt(); }
            case "adm_hunt_time" -> {
                if (!p.hasPermissions(2)) return;
                Logic.data().settings.putInt("hunt_day", Math.max(0, Math.min(7, a.getInt("day"))));
                Logic.data().settings.putInt("hunt_hour", Math.max(0, Math.min(23, a.getInt("hour"))));
                Logic.dirty();
                send(p);
            }
            default -> {}
        }
    }

    static CompoundTag data(ServerPlayer p) {
        CompoundTag t = c().copy();
        t.remove("hx"); t.remove("hy"); t.remove("hz");
        CompoundTag votes = c().getCompound("votes");
        Map<String, Integer> count = new HashMap<>();
        for (String k : votes.getAllKeys()) count.merge(votes.getString(k), 1, Integer::sum);
        ListTag e = t.getList("entries", Tag.TAG_COMPOUND);
        for (Tag x : e) ((CompoundTag) x).putInt("votes", count.getOrDefault(((CompoundTag) x).getString("post"), 0));
        t.put("entries", e);
        t.putString("myVote", votes.getString(p.getStringUUID()));
        t.remove("votes");
        CompoundTag s = Logic.data().settings;
        t.putInt("huntDay", s.contains("hunt_day") ? s.getInt("hunt_day") : 6);
        t.putInt("huntHour", s.contains("hunt_hour") ? s.getInt("hunt_hour") : 20);
        return t;
    }

    static void send(ServerPlayer p) { Net.to(p, new Net.Sync("contests", data(p))); }

    static void broadcast() { for (ServerPlayer p : Logic.server().getPlayerList().getPlayers()) send(p); }
}
