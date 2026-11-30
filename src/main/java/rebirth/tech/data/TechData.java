package rebirth.tech.data;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.*;

/** Recherche de chaque joueur + liste de ses machines. */
public class TechData extends SavedData {
    public static class P {
        public String name = "";
        public double points = 0;
        public final Set<String> done = new LinkedHashSet<>(List.of("electricity"));
        public final List<M> machines = new ArrayList<>();
        public boolean changed = true;
        // ---------------- v2.1 : tech coins
        public long coins = 0, earned = 0, produced = 0;
        public int tier = 0;
        public long energyAcc = 0;
        public final List<Contract> contracts = new ArrayList<>();
        public final Set<String> bought = new LinkedHashSet<>();
        /** records des mini-jeux (score max par jeu) et victoires a la console ("win_<jeu>") */
        public final Map<String, Integer> records = new HashMap<>();
        public boolean osDirty = true;
        /** message a afficher a la prochaine connexion (remboursement, etc.) */
        public String pendingMsg = "";
    }

    /** un contrat d'usine : faire "target" fois l'action "kind" pour "reward" tech coins */
    public static class Contract {
        public String kind; public int target, progress, reward;
        public Contract(String kind, int target, int reward) { this.kind = kind; this.target = target; this.reward = reward; }
        public boolean done() { return progress >= target; }
        CompoundTag save() { CompoundTag t = new CompoundTag(); t.putString("k", kind); t.putInt("t", target); t.putInt("p", progress); t.putInt("r", reward); return t; }
        static Contract load(CompoundTag t) { Contract c = new Contract(t.getString("k"), t.getInt("t"), t.getInt("r")); c.progress = t.getInt("p"); return c; }
    }

    public record M(String type, String dim, long pos) {
        public BlockPos blockPos() { return BlockPos.of(pos); }
    }

    public final Map<UUID, P> players = new HashMap<>();
    /** meilleur score du serveur par jeu solo : jeu -> {nom, score} */
    public final Map<String, String> bestName = new HashMap<>();
    public final Map<String, Integer> bestScore = new HashMap<>();

    public static TechData get() {
        MinecraftServer s = ServerLifecycleHooks.getCurrentServer();
        return s.overworld().getDataStorage().computeIfAbsent(TechData::load, TechData::new, "rebirthtech");
    }

    public P of(UUID id) { return players.computeIfAbsent(id, k -> new P()); }

    public void addPoints(UUID id, double v) {
        if (id == null || v <= 0) return;
        P p = of(id);
        int before = (int) p.points;
        p.points += v;
        if ((int) p.points != before) p.changed = true;
        setDirty();
    }

    public void addMachine(UUID owner, String type, String dim, BlockPos pos) {
        P p = of(owner);
        p.machines.removeIf(m -> m.pos == pos.asLong() && m.dim.equals(dim));
        p.machines.add(new M(type, dim, pos.asLong()));
        setDirty();
    }

    public void removeMachine(String dim, BlockPos pos) {
        for (P p : players.values()) p.machines.removeIf(m -> m.pos == pos.asLong() && m.dim.equals(dim));
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag l = new ListTag();
        players.forEach((id, p) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", id); t.putString("name", p.name); t.putDouble("points", p.points);
            ListTag d = new ListTag();
            for (String s : p.done) d.add(StringTag.valueOf(s));
            t.put("done", d);
            ListTag ms = new ListTag();
            for (M m : p.machines) { CompoundTag x = new CompoundTag(); x.putString("t", m.type); x.putString("d", m.dim); x.putLong("p", m.pos); ms.add(x); }
            t.put("machines", ms);
            t.putLong("coins", p.coins); t.putLong("earned", p.earned); t.putLong("produced", p.produced); t.putInt("tier", p.tier); t.putLong("eacc", p.energyAcc);
            ListTag cs = new ListTag();
            for (Contract c : p.contracts) cs.add(c.save());
            t.put("contracts", cs);
            ListTag bo = new ListTag();
            for (String b : p.bought) bo.add(StringTag.valueOf(b));
            t.put("bought", bo);
            CompoundTag rec = new CompoundTag();
            p.records.forEach(rec::putInt);
            t.put("records", rec);
            if (!p.pendingMsg.isEmpty()) t.putString("pmsg", p.pendingMsg);
            l.add(t);
        });
        tag.put("players", l);
        CompoundTag best = new CompoundTag();
        bestScore.forEach((g, v) -> { CompoundTag b = new CompoundTag(); b.putInt("s", v); b.putString("n", bestName.getOrDefault(g, "")); best.put(g, b); });
        tag.put("best", best);
        return tag;
    }

    public static TechData load(CompoundTag tag) {
        TechData d = new TechData();
        ListTag l = tag.getList("players", Tag.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) {
            CompoundTag t = l.getCompound(i);
            P p = new P();
            p.name = t.getString("name");
            p.points = t.getDouble("points");
            ListTag dn = t.getList("done", Tag.TAG_STRING);
            for (int k = 0; k < dn.size(); k++) p.done.add(dn.getString(k));
            ListTag ms = t.getList("machines", Tag.TAG_COMPOUND);
            for (int k = 0; k < ms.size(); k++) { CompoundTag x = ms.getCompound(k); p.machines.add(new M(x.getString("t"), x.getString("d"), x.getLong("p"))); }
            p.coins = t.getLong("coins"); p.earned = t.getLong("earned"); p.produced = t.getLong("produced"); p.tier = t.getInt("tier"); p.energyAcc = t.getLong("eacc");
            ListTag cs = t.getList("contracts", Tag.TAG_COMPOUND);
            for (int k = 0; k < cs.size(); k++) p.contracts.add(Contract.load(cs.getCompound(k)));
            ListTag bo = t.getList("bought", Tag.TAG_STRING);
            for (int k = 0; k < bo.size(); k++) p.bought.add(bo.getString(k));
            CompoundTag rec = t.getCompound("records");
            for (String k : rec.getAllKeys()) p.records.put(k, rec.getInt(k));
            p.pendingMsg = t.getString("pmsg");
            d.players.put(t.getUUID("id"), p);
        }
        CompoundTag best = tag.getCompound("best");
        for (String g : best.getAllKeys()) { d.bestScore.put(g, best.getCompound(g).getInt("s")); d.bestName.put(g, best.getCompound(g).getString("n")); }
        return d;
    }
}
