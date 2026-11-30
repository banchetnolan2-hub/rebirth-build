package rebirth.trade.market;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.*;

/** Tout l'etat de la Bourse, sauvegarde dans le monde (data/rebirthtrade.dat). */
public class TradeData extends SavedData {
    public final Map<String, Asset> assets = new LinkedHashMap<>();
    public final Map<UUID, Account> accounts = new HashMap<>();
    /** actualites, la plus recente en premier : {t, txt, a, pct} */
    public final LinkedList<CompoundTag> news = new LinkedList<>();
    /** compteurs d'activite du serveur (minage, peche...) et leur moyenne lissee */
    public final Map<String, Double> activityEma = new HashMap<>();
    public long weekKey = -1, nextNews = 0;
    /** palmares de la semaine precedente : {n, v} */
    public ListTag lastWeek = new ListTag();
    /** alarmes de cours posees (overworld) */
    public final List<Long> alarms = new ArrayList<>();
    /** v2 : remboursement unique des valeurs supprimees et des positions a levier */
    public boolean v2;

    public TradeData() {
        Catalog.fill(assets);
    }

    public static TradeData get() {
        MinecraftServer s = ServerLifecycleHooks.getCurrentServer();
        return s.overworld().getDataStorage().computeIfAbsent(TradeData::load, TradeData::new, "rebirthtrade");
    }

    public Account acc(UUID id) { return accounts.computeIfAbsent(id, k -> new Account()); }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag as = new CompoundTag();
        for (Asset a : assets.values()) as.put(a.id, a.save());
        tag.put("assets", as);
        CompoundTag ac = new CompoundTag();
        for (Map.Entry<UUID, Account> e : accounts.entrySet()) ac.put(e.getKey().toString(), e.getValue().save());
        tag.put("accounts", ac);
        ListTag n = new ListTag();
        n.addAll(news);
        tag.put("news", n);
        CompoundTag ema = new CompoundTag();
        activityEma.forEach(ema::putDouble);
        tag.put("ema", ema);
        tag.putLong("week", weekKey); tag.putLong("nextNews", nextNews);
        tag.put("lastWeek", lastWeek);
        tag.putLongArray("alarms", alarms.stream().mapToLong(Long::longValue).toArray());
        tag.putBoolean("v2", v2);
        return tag;
    }

    public static TradeData load(CompoundTag tag) {
        TradeData d = new TradeData();
        CompoundTag as = tag.getCompound("assets");
        for (Asset a : d.assets.values()) if (as.contains(a.id)) a.load(as.getCompound(a.id));
        CompoundTag ac = tag.getCompound("accounts");
        for (String k : ac.getAllKeys()) {
            try { d.accounts.put(UUID.fromString(k), Account.load(ac.getCompound(k))); } catch (IllegalArgumentException ignored) {}
        }
        for (Tag t : tag.getList("news", Tag.TAG_COMPOUND)) d.news.add((CompoundTag) t);
        CompoundTag ema = tag.getCompound("ema");
        for (String k : ema.getAllKeys()) d.activityEma.put(k, ema.getDouble(k));
        d.weekKey = tag.getLong("week"); d.nextNews = tag.getLong("nextNews");
        d.lastWeek = tag.getList("lastWeek", Tag.TAG_COMPOUND);
        for (long l : tag.getLongArray("alarms")) d.alarms.add(l);
        d.v2 = tag.getBoolean("v2");
        return d;
    }
}
