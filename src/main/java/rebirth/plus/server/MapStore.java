package rebirth.plus.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import rebirth.plus.net.Net;

import java.io.File;
import java.util.*;

/**
 * Carte de chaque joueur : seulement les chunks qu'il a vus (couleurs de carte 16x16 envoyees par son jeu).
 * Un fichier par joueur et par dimension dans <monde>/rebirthplus_maps/.
 */
public final class MapStore {
    /** cle "uuid|dim" -> chunks (cle = ChunkPos.toLong en texte -> 256 octets) */
    private static final Map<String, CompoundTag> CACHE = new HashMap<>();
    private static final Set<String> DIRTY = new HashSet<>();
    private static final int MAX_CHUNKS = 60_000;

    private MapStore() {}

    private static File dir() {
        File f = Logic.server().getWorldPath(LevelResource.ROOT).resolve("rebirthplus_maps").toFile();
        f.mkdirs();
        return f;
    }

    private static String key(UUID id, String dim) { return id + "|" + dim; }

    private static File file(String key) { return new File(dir(), key.replace('|', '_').replace(':', '-').replace('/', '-') + ".dat"); }

    private static CompoundTag get(UUID id, String dim) {
        return CACHE.computeIfAbsent(key(id, dim), k -> {
            try {
                File f = file(k);
                if (f.exists()) return NbtIo.readCompressed(f);
            } catch (Exception e) { rebirth.plus.RebirthPlus.LOG.warn("Carte illisible : " + k, e); }
            return new CompoundTag();
        });
    }

    /** reception de chunks vus par le joueur */
    static void upload(ServerPlayer p, CompoundTag a) {
        String dim = a.getString("d");
        if (dim.isEmpty() || dim.length() > 80) return;
        CompoundTag m = get(p.getUUID(), dim);
        ListTag l = a.getList("c", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(64, l.size()); i++) {
            CompoundTag c = l.getCompound(i);
            byte[] px = c.getByteArray("p");
            if (px.length != 256) continue;
            String k = Long.toString(c.getLong("k"));
            if (!m.contains(k) && m.size() >= MAX_CHUNKS) continue;
            m.putByteArray(k, px);
        }
        DIRTY.add(key(p.getUUID(), dim));
    }

    /** envoie toute la carte d'une dimension au joueur, par paquets de 96 chunks */
    static void send(ServerPlayer p, String dim) {
        CompoundTag m = get(p.getUUID(), dim);
        List<String> keys = new ArrayList<>(m.getAllKeys());
        int total = (keys.size() + 95) / 96;
        if (keys.isEmpty()) {
            CompoundTag t = new CompoundTag();
            t.putString("d", dim); t.putInt("part", 0); t.putInt("parts", 1); t.put("c", new ListTag());
            Net.to(p, new Net.Sync("mapdata", t));
            return;
        }
        for (int part = 0; part < total; part++) {
            CompoundTag t = new CompoundTag();
            t.putString("d", dim); t.putInt("part", part); t.putInt("parts", total);
            ListTag l = new ListTag();
            for (int i = part * 96; i < Math.min(keys.size(), (part + 1) * 96); i++) {
                CompoundTag c = new CompoundTag();
                c.putLong("k", Long.parseLong(keys.get(i)));
                c.putByteArray("p", m.getByteArray(keys.get(i)));
                l.add(c);
            }
            t.put("c", l);
            Net.to(p, new Net.Sync("mapdata", t));
        }
    }

    /** sauvegarde des cartes modifiees (appele a la sauvegarde du monde) */
    public static void save() {
        for (String k : DIRTY) {
            CompoundTag m = CACHE.get(k);
            if (m == null) continue;
            try { NbtIo.writeCompressed(m, file(k)); } catch (Exception e) { rebirth.plus.RebirthPlus.LOG.warn("Carte non sauvegardée : " + k, e); }
        }
        DIRTY.clear();
    }

    /** le joueur se deconnecte : on sauve et on libere la memoire */
    static void logout(UUID id) {
        save();
        CACHE.keySet().removeIf(k -> k.startsWith(id + "|"));
    }

    static void stopped() { save(); CACHE.clear(); }
}
