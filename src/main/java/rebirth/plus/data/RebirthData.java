package rebirth.plus.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

/** Donnees REBIRTH+ du monde : tous les joueurs + iles deja revelees. */
public class RebirthData extends SavedData {
    public final Map<UUID, PlayerData> players = new HashMap<>();
    public final Set<Integer> revealed = new TreeSet<>();
    /** fonds d'ecran envoyes par les joueurs (PNG reduits), visibles par tous */
    public final Map<String, Wallpaper> wallpapers = new LinkedHashMap<>();

    /** Bourse (cours, historique, evenements) et reglages du serveur (telephone admin) */
    public CompoundTag bourse = new CompoundTag(), settings = new CompoundTag(), network = new CompoundTag(), adventure = new CompoundTag(), market = new CompoundTag(), casino = new CompoundTag(), chat = new CompoundTag();

    public record Wallpaper(String id, String owner, String ownerName, String name, byte[] png) {}

    public static RebirthData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(RebirthData::load, RebirthData::new, "rebirthplus");
    }

    public PlayerData of(UUID id, String name) {
        PlayerData d = players.computeIfAbsent(id, k -> new PlayerData());
        if (name != null && !name.isEmpty()) d.name = name;
        setDirty();
        return d;
    }

    public Map.Entry<UUID, PlayerData> byName(String name) {
        for (Map.Entry<UUID, PlayerData> e : players.entrySet())
            if (e.getValue().name.equalsIgnoreCase(name)) return e;
        return null;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag ps = new CompoundTag();
        for (Map.Entry<UUID, PlayerData> e : players.entrySet()) ps.put(e.getKey().toString(), e.getValue().save());
        tag.put("players", ps);
        tag.put("revealed", new IntArrayTag(new ArrayList<>(revealed)));
        net.minecraft.nbt.ListTag wl = new net.minecraft.nbt.ListTag();
        for (Wallpaper w : wallpapers.values()) {
            CompoundTag t = new CompoundTag();
            t.putString("id", w.id()); t.putString("o", w.owner()); t.putString("on", w.ownerName()); t.putString("n", w.name()); t.putByteArray("png", w.png());
            wl.add(t);
        }
        tag.put("wallpapers", wl);
        tag.put("bourse", bourse);
        tag.put("settings", settings);
        tag.put("net", network);
        tag.put("adventure", adventure);
        tag.put("market", market);
        tag.put("casino", casino);
        tag.put("chat", chat);
        return tag;
    }

    public static RebirthData load(CompoundTag tag) {
        RebirthData d = new RebirthData();
        CompoundTag ps = tag.getCompound("players");
        for (String k : ps.getAllKeys()) {
            try { d.players.put(UUID.fromString(k), PlayerData.load(ps.getCompound(k))); } catch (IllegalArgumentException ignored) {}
        }
        for (int i : tag.getIntArray("revealed")) d.revealed.add(i);
        d.bourse = tag.getCompound("bourse");
        d.settings = tag.getCompound("settings");
        d.network = tag.getCompound("net");
        d.adventure = tag.getCompound("adventure");
        d.market = tag.getCompound("market");
        d.casino = tag.getCompound("casino");
        d.chat = tag.getCompound("chat");
        for (net.minecraft.nbt.Tag x : tag.getList("wallpapers", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            d.wallpapers.put(t.getString("id"), new Wallpaper(t.getString("id"), t.getString("o"), t.getString("on"), t.getString("n"), t.getByteArray("png")));
        }
        return d;
    }
}
