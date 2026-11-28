package rebirth.plus.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import rebirth.plus.data.PlayerData;
import rebirth.plus.net.Net;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Musiques des joueurs : MP3 envoyes depuis leur jeu (500 pieces, 8 Mo, 10 par joueur), stockes dans config/rebirthplus/radio/joueurs. */
public final class MusicServer {
    public static final int PRICE = 500, MAX_BYTES = 8 * 1024 * 1024, PER_PLAYER = 10;
    private static final Map<UUID, byte[][]> PARTS = new HashMap<>();
    private static final Map<UUID, String> NAMES = new HashMap<>();

    private MusicServer() {}

    static Path dir() { return RadioServer.dir().resolve("joueurs"); }

    static String clean(String n) {
        String s = n.replaceAll("[^A-Za-z0-9 ._()\\-àâäéèêëîïôöùûüç]", "_");
        if (s.length() > 60) s = s.substring(0, 56) + ".mp3";
        if (!s.toLowerCase(Locale.ROOT).endsWith(".mp3")) s += ".mp3";
        return s;
    }

    /** proprietaire d'un fichier : prefixe "nom__" */
    static String owner(String file) { int k = file.indexOf("__"); return k < 0 ? "" : file.substring(0, k); }

    static int count(String player) {
        int n = 0;
        for (String t : RadioServer.tracks()) if (t.startsWith("joueurs/") && owner(t.substring(8)).equalsIgnoreCase(player)) n++;
        return n;
    }

    static void upload(ServerPlayer p, PlayerData d, CompoundTag a) {
        int i = a.getInt("i"), n = a.getInt("n");
        byte[] b = a.getByteArray("b");
        if (n <= 0 || n > MAX_BYTES / 20_000 + 2 || i < 0 || i >= n || b.length > 30_000) return;
        if (i == 0) {
            if (count(d.name) >= PER_PLAYER) { Logic.notify(p, "toast", "Limite atteinte", PER_PLAYER + " musiques maximum par joueur", 0xFF5A5A, "✖"); PARTS.remove(p.getUUID()); return; }
            if (d.coins < PRICE) { Logic.notify(p, "toast", "Pas assez de pièces", "Il faut " + PRICE + " pièces", 0xFF5A5A, "✖"); PARTS.remove(p.getUUID()); return; }
            PARTS.put(p.getUUID(), new byte[n][]);
            NAMES.put(p.getUUID(), a.getString("name"));
        }
        byte[][] parts = PARTS.get(p.getUUID());
        if (parts == null || parts.length != n) return;
        parts[i] = b;
        for (byte[] x : parts) if (x == null) return;
        PARTS.remove(p.getUUID());
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] x : parts) out.writeBytes(x);
        byte[] data = out.toByteArray();
        // verification : en-tete MP3 (ID3 ou synchro de trame)
        boolean mp3 = data.length > 4 && ((data[0] == 'I' && data[1] == 'D' && data[2] == '3') || ((data[0] & 0xFF) == 0xFF && (data[1] & 0xE0) == 0xE0));
        if (!mp3 || data.length > MAX_BYTES) { Logic.notify(p, "toast", "Fichier refusé", "Ce n'est pas un MP3 valide (8 Mo max)", 0xFF5A5A, "✖"); return; }
        if (d.coins < PRICE) return;
        try {
            Files.createDirectories(dir());
            String file = d.name + "__" + clean(NAMES.getOrDefault(p.getUUID(), "musique.mp3"));
            Files.write(dir().resolve(file), data);
            d.coins -= PRICE;
            d.addBank("-" + PRICE + "  Musique sur le serveur : " + file);
            Logic.dirty();
            Logic.syncMe(p);
            AdminLog.log(d.name + " ajoute la musique " + file);
            RadioServer.scan();
            for (ServerPlayer o : Logic.server().getPlayerList().getPlayers()) RadioServer.sendList(o);
            Logic.notify(p, "big", "Musique en ligne !", "Tout le monde peut l'écouter (Radio et enceintes)", 0xFF5FA2, "♫");
        } catch (Exception e) {
            Logic.notify(p, "toast", "Erreur", "La musique n'a pas pu être enregistrée", 0xFF5A5A, "✖");
        }
    }

    /** admin : supprimer une musique de joueur (avec ou sans remboursement) */
    static void delete(ServerPlayer admin, PlayerData ad, String track, boolean refund) {
        if (!admin.hasPermissions(2) || !track.startsWith("joueurs/") || track.contains("..")) return;
        try {
            Files.deleteIfExists(dir().resolve(track.substring(8)));
            String own = owner(track.substring(8));
            if (refund) {
                var e = Logic.data().byName(own);
                if (e != null) { e.getValue().coins += PRICE; e.getValue().addBank("+" + PRICE + "  Musique supprimée (remboursée)"); }
            }
            AdminLog.log(ad.name + " supprime la musique " + track + (refund ? " (remboursée)" : ""));
            RadioServer.scan();
            Logic.dirty();
            for (ServerPlayer o : Logic.server().getPlayerList().getPlayers()) RadioServer.sendList(o);
        } catch (Exception ignored) {}
    }
}
