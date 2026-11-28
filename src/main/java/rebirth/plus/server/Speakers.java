package rebirth.plus.server;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import rebirth.plus.music.Speaker;

import java.util.*;

/** Enceintes cote serveur : commandes de l'ecran et synchronisation des enceintes d'un meme canal. */
public final class Speakers {
    private Speakers() {}

    /** enceintes connues (pour les canaux) : dimension -> positions */
    private static final Map<String, Set<BlockPos>> KNOWN = new HashMap<>();

    private static BlockPos pos(CompoundTag a) { return new BlockPos(a.getInt("x"), a.getInt("y"), a.getInt("z")); }

    static void action(ServerPlayer p, CompoundTag a, String action) {
        ServerLevel l = p.serverLevel();
        BlockPos pos = pos(a);
        if (!(l.getBlockEntity(pos) instanceof Speaker.SpeakerBE be)) return;
        KNOWN.computeIfAbsent(l.dimension().location().toString(), k -> new HashSet<>()).add(pos.immutable());
        long now = l.getGameTime();
        if (action.equals("spk_ended")) {
            if (!be.playing || be.start != a.getLong("start")) return;
            next(be, l, 1);
            be.start = now;
            be.changed();
            sync(l, be);
            return;
        }
        if (p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 64) return;
        switch (a.getString("op")) {
            case "add" -> { String t = a.getString("t"); if (RadioServer.tracks().contains(t) && be.list.size() < 50) be.list.add(t); }
            case "remove" -> { int i = a.getInt("i"); if (i >= 0 && i < be.list.size()) { be.list.remove(i); if (be.idx >= be.list.size()) be.idx = 0; } }
            case "clear" -> { be.list.clear(); be.playing = false; be.idx = 0; }
            case "play" -> { if (!be.list.isEmpty()) { if (a.contains("i")) be.idx = Math.max(0, Math.min(be.list.size() - 1, a.getInt("i"))); be.playing = true; be.start = now; } }
            case "pause" -> be.playing = false;
            case "next" -> { next(be, l, 1); be.start = now; }
            case "prev" -> { next(be, l, -1); be.start = now; }
            case "mode" -> be.mode = (be.mode + 1) % 3;
            case "range" -> be.range = Math.max(8, Math.min(48, be.range + a.getInt("d")));
            case "channel" -> be.channel = Math.floorMod(be.channel + a.getInt("d"), 10);
            default -> {}
        }
        be.changed();
        sync(l, be);
    }

    /** morceau suivant selon le mode (0 dans l'ordre, 1 aleatoire, 2 repeter le morceau) */
    private static void next(Speaker.SpeakerBE be, ServerLevel l, int dir) {
        if (be.list.isEmpty()) { be.playing = false; return; }
        if (be.mode == 1 && be.list.size() > 1) {
            int n;
            do n = l.random.nextInt(be.list.size()); while (n == be.idx);
            be.idx = n;
        } else if (be.mode != 2) be.idx = Math.floorMod(be.idx + dir, be.list.size());
    }

    /** recopie l'etat sur les autres enceintes du meme canal (meme dimension, chargees) */
    private static void sync(ServerLevel l, Speaker.SpeakerBE src) {
        if (src.channel == 0) return;
        Set<BlockPos> set = KNOWN.getOrDefault(l.dimension().location().toString(), Set.of());
        for (BlockPos q : new ArrayList<>(set)) {
            if (q.equals(src.getBlockPos())) continue;
            if (!l.isLoaded(q) || !(l.getBlockEntity(q) instanceof Speaker.SpeakerBE o)) { set.remove(q); continue; }
            if (o.channel != src.channel) continue;
            int range = o.range;
            o.apply(src.state());
            o.range = range;
            o.changed();
        }
    }

    /** une enceinte est chargee : on la retient pour les canaux */
    public static void loaded(ServerLevel l, BlockPos p) { KNOWN.computeIfAbsent(l.dimension().location().toString(), k -> new HashSet<>()).add(p.immutable()); }
}
