package rebirth.plus.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.fml.ModList;
import rebirth.plus.data.PlayerData;
import rebirth.plus.data.RebirthData;

import java.io.File;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Remise a zero de l'economie, une seule fois, au premier demarrage avec REBIRTH TRADE (choix de Nolan, 28/11/2026) :
 * pieces de tout le monde -> 200, coins de metier (Tech / Explo / Nature) -> 0, titres lies a l'argent retires
 * (et succes « Gagner X pieces » a regagner). Les objets, cosmetiques et achats sont gardes.
 * Une sauvegarde complete est ecrite avant dans world/rebirthplus_avant_reset.dat.
 */
public final class EcoReset {
    public static final String FLAG = "eco_reset_trade";
    public static final long START_COINS = 200;
    /** titres retires : gagnes grace a l'argent */
    public static final Set<String> MONEY_TITLES = Set.of("fortune", "cresus");
    /** rempli par REBIRTH TECH : remet les tech coins de tout le monde a 0 */
    public static Runnable TECH_RESET = null;

    private EcoReset() {}

    public static void onStarted(MinecraftServer server) {
        if (!ModList.get().isLoaded("rebirthtrade")) return;
        RebirthData data = Logic.data();
        if (data.settings.getBoolean(FLAG)) return;
        run(server, data);
    }

    static void run(MinecraftServer server, RebirthData data) {
        try {
            File f = server.getWorldPath(LevelResource.ROOT).resolve("rebirthplus_avant_reset.dat").toFile();
            if (!f.exists()) NbtIo.writeCompressed(data.save(new CompoundTag()), f);
        } catch (Exception ex) {
            AdminLog.log("Reset economie : sauvegarde impossible (" + ex + "), reset annule");
            return;
        }
        int n = 0;
        for (Map.Entry<UUID, PlayerData> e : data.players.entrySet()) {
            PlayerData d = e.getValue();
            d.coins = START_COINS;
            d.earned = 0;
            d.explo = 0;
            d.nature = 0;
            d.titles.removeAll(MONEY_TITLES);
            if (MONEY_TITLES.contains(d.title)) d.title = "novice";
            ListTag ach = d.v7.getList("ach", Tag.TAG_STRING), keep = new ListTag();
            for (Tag t : ach) if (!t.getAsString().startsWith("earned_")) keep.add(StringTag.valueOf(t.getAsString()));
            if (d.v7.contains("ach")) d.v7.put("ach", keep);
            d.addBank("+" + START_COINS + "  Nouvelle économie : tout le monde repart à " + START_COINS + " pièces");
            n++;
        }
        if (TECH_RESET != null) TECH_RESET.run();
        data.settings.putBoolean(FLAG, true);
        data.setDirty();
        AdminLog.log("Reset economie fait pour " + n + " joueurs (sauvegarde : world/rebirthplus_avant_reset.dat)");
    }
}
