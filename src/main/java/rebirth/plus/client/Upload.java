package rebirth.plus.client;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Envoi d'une musique MP3 du joueur vers le serveur (500 pieces, 8 Mo max) : dossier .minecraft/rebirth_musiques. */
public final class Upload {
    public static final int CHUNK = 24_000, MAX = 8 * 1024 * 1024;
    private static byte[] data;
    private static String name;
    private static int index, total;

    private Upload() {}

    public static Path dir() { return Minecraft.getInstance().gameDirectory.toPath().resolve("rebirth_musiques"); }

    public static List<Path> files() {
        List<Path> out = new ArrayList<>();
        try {
            Files.createDirectories(dir());
            try (var s = Files.list(dir())) { s.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".mp3")).sorted().forEach(out::add); }
        } catch (Exception ignored) {}
        return out;
    }

    public static boolean busy() { return data != null; }

    public static float progress() { return total == 0 ? 0 : index / (float) total; }

    public static String start(Path f) {
        if (busy()) return "Un envoi est déjà en cours";
        try {
            long size = Files.size(f);
            if (size > MAX) return "Trop gros : 8 Mo maximum";
            data = Files.readAllBytes(f);
        } catch (Exception e) { return "Fichier illisible"; }
        name = f.getFileName().toString();
        index = 0;
        total = (data.length + CHUNK - 1) / CHUNK;
        return null;
    }

    /** une partie par tick */
    static void tick() {
        if (data == null || Minecraft.getInstance().getConnection() == null) { data = null; return; }
        int from = index * CHUNK, to = Math.min(data.length, from + CHUNK);
        CompoundTag t = new CompoundTag();
        t.putString("name", name); t.putInt("i", index); t.putInt("n", total);
        t.putByteArray("b", java.util.Arrays.copyOfRange(data, from, to));
        ClientHooks.action("music_up", t);
        if (++index >= total) {
            data = null;
            Toasts.push("toast", "Musique envoyée", "Le serveur la vérifie…", 0xFF5FA2, "♫");
        }
    }
}
