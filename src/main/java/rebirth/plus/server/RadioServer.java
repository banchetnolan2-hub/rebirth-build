package rebirth.plus.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerPlayer;
import rebirth.plus.net.Net;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

/** Radio : les .ogg du dossier config/rebirthplus/radio du serveur sont envoyes aux joueurs a la demande. */
public final class RadioServer {
    private static final int CHUNK = 30_000;
    private static final List<String> TRACKS = new ArrayList<>();
    private static final Map<String, byte[]> CACHE = new HashMap<>();

    private RadioServer() {}

    public static Path dir() {
        return Logic.server().getServerDirectory().toPath().resolve("config").resolve("rebirthplus").resolve("radio");
    }

    public static void scan() {
        TRACKS.clear();
        CACHE.clear();
        try {
            Files.createDirectories(dir());
            try (Stream<Path> s = Files.list(dir())) {
                s.filter(f -> { String n = f.getFileName().toString().toLowerCase(Locale.ROOT); return n.endsWith(".ogg") || n.endsWith(".mp3"); })
                        .map(f -> f.getFileName().toString()).sorted(String.CASE_INSENSITIVE_ORDER).forEach(TRACKS::add);
            }
            Path pl = dir().resolve("joueurs");
            if (Files.isDirectory(pl)) try (Stream<Path> s = Files.list(pl)) {
                s.filter(f -> f.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".mp3"))
                        .map(f -> "joueurs/" + f.getFileName().toString()).sorted(String.CASE_INSENSITIVE_ORDER).forEach(TRACKS::add);
            }
        } catch (IOException ignored) {}
    }

    public static int count() { return TRACKS.size(); }

    public static List<String> tracks() { return TRACKS; }

    public static void sendList(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        ListTag l = new ListTag();
        for (String s : TRACKS) l.add(StringTag.valueOf(s));
        t.put("tracks", l);
        Net.to(p, new Net.Sync("radio", t));
    }

    public static void send(ServerPlayer p, String track) {
        if (!TRACKS.contains(track)) return;
        byte[] bytes = CACHE.get(track);
        if (bytes == null) {
            if (track.contains("..")) return;
            try { bytes = Files.readAllBytes(dir().resolve(track)); } catch (IOException e) { return; }
            if (CACHE.size() > 8) CACHE.clear();
            CACHE.put(track, bytes);
        }
        int total = (bytes.length + CHUNK - 1) / CHUNK;
        for (int i = 0; i < total; i++) {
            int from = i * CHUNK, to = Math.min(bytes.length, from + CHUNK);
            Net.to(p, new Net.Chunk(track, i, total, Arrays.copyOfRange(bytes, from, to)));
        }
    }
}
