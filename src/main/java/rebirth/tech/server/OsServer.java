package rebirth.tech.server;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import rebirth.tech.MachineType;
import rebirth.tech.RebirthTech;
import rebirth.tech.Research;
import rebirth.tech.be.MachineBE;
import rebirth.tech.data.TechData;
import rebirth.tech.logic.TechEconomy;
import rebirth.tech.logic.TechShop;
import rebirth.tech.net.TNet;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Cote serveur de la tablette et du PC : donnees des applis et actions (achat, contrats). */
public final class OsServer {
    /** joueurs qui ont la tablette ou le PC ouvert : on leur envoie les donnees toutes les secondes */
    private static final Set<UUID> WATCHERS = new HashSet<>();

    private OsServer() {}

    public static void action(ServerPlayer p, String action, CompoundTag args) {
        String err = null;
        switch (action) {
            case "open" -> WATCHERS.add(p.getUUID());
            case "close" -> { WATCHERS.remove(p.getUUID()); return; }
            case "buy" -> err = TechShop.buy(p, args.getString("id"));
            case "claim" -> err = TechEconomy.claim(p, args.getInt("slot"));
            case "reroll" -> err = TechEconomy.reroll(p, args.getInt("slot"));
            case "score" -> score(p, args.getString("game"), args.getInt("score"));
            case "arcade_score" -> arcade(p, args.getString("game"), args.getInt("score"));
            default -> {}
        }
        if (err != null) p.displayClientMessage(Component.literal("✖ " + err).withStyle(ChatFormatting.RED), true);
        send(p);
    }

    /** v9 : fin d'une partie a la borne d'arcade (le jeu doit etre debloque dans l'arbre) */
    static void arcade(ServerPlayer p, String game, int score) {
        String node = rebirth.tech.games.GameInfo.arcadeNode(game);
        TechData.P d = TechData.get().of(p.getUUID());
        if (node == null || !d.done.contains(node)) return;
        score(p, game, score);
        rebirth.tech.logic.TechEconomy.job(p.getUUID(), "arcade", 1);
    }

    /** fin d'une partie d'un jeu solo du PC : record perso et record du serveur */
    static void score(ServerPlayer p, String game, int score) {
        var info = rebirth.tech.games.GameInfo.get(game);
        TechData data = TechData.get();
        TechData.P d = data.of(p.getUUID());
        if (info == null || info.multi() || score <= 0 || score > 1_000_000 || !(d.bought.contains("game_" + game) || d.done.contains(String.valueOf(rebirth.tech.games.GameInfo.arcadeNode(game))))) return;
        if (score > d.records.getOrDefault(game, 0)) d.records.put(game, score);
        int best = data.bestScore.getOrDefault(game, 0);
        if (score > best) {
            data.bestScore.put(game, score);
            data.bestName.put(game, p.getGameProfile().getName());
            Component msg = Component.literal("\uD83C\uDFC6 " + p.getGameProfile().getName() + " bat le record du serveur \u00e0 " + info.name() + " : " + score + " points !")
                    .withStyle(ChatFormatting.GOLD);
            p.server.getPlayerList().broadcastSystemMessage(msg, false);
        }
        data.setDirty();
    }

    public static void tick(MinecraftServer server) {
        WATCHERS.removeIf(id -> server.getPlayerList().getPlayer(id) == null);
        for (UUID id : WATCHERS) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) send(p);
        }
    }

    public static void send(ServerPlayer p) {
        TNet.to(p, new TNet.OsSync(tag(p)));
        TechData.get().of(p.getUUID()).osDirty = false;
    }

    public static CompoundTag tag(ServerPlayer p) {
        TechData data = TechData.get();
        TechData.P d = data.of(p.getUUID());
        if (TechEconomy.ensure(d, p.getRandom())) data.setDirty();
        CompoundTag t = new CompoundTag();
        t.putLong("coins", d.coins);
        t.putLong("earned", d.earned);
        t.putLong("produced", d.produced);
        t.putInt("tier", d.tier);
        t.putLong("nextTier", d.tier < TechEconomy.TIERS.length ? TechEconomy.TIERS[d.tier] : -1);
        t.putLong("prevTier", d.tier > 0 ? TechEconomy.TIERS[d.tier - 1] : 0);
        t.putInt("tierReward", d.tier < TechEconomy.TIER_REWARD.length ? TechEconomy.TIER_REWARD[d.tier] : 0);
        t.putDouble("points", d.points);
        t.putInt("unlocked", d.done.size());
        t.putInt("total", Research.NODES.size());
        Research.Node next = null;
        for (Research.Node n : Research.NODES.values())
            if (Research.available(n, d.done) && (next == null || n.cost() < next.cost())) next = n;
        if (next != null) { t.putString("next", next.name()); t.putInt("nextCost", next.cost()); }
        t.putBoolean("plus", RebirthTech.plus());

        // machines
        long stored = 0, capacity = 0;
        int active = 0;
        ListTag ml = new ListTag();
        MinecraftServer server = p.getServer();
        for (TechData.M m : d.machines) {
            MachineType type = MachineType.byId(m.type());
            if (type == null) continue;
            ServerLevel lvl = server.getLevel(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(m.dim())));
            BlockPos pos = m.blockPos();
            CompoundTag x = new CompoundTag();
            x.putString("id", type.id);
            x.putString("p", pos.getX() + " " + pos.getY() + " " + pos.getZ());
            x.putString("d", m.dim().replace("minecraft:", ""));
            if (lvl != null && lvl.isLoaded(pos) && lvl.getBlockEntity(pos) instanceof MachineBE be) {
                stored += be.energy.stored();
                capacity += Math.max(0, be.energy.capacity());
                x.putInt("s", be.status);
                x.putInt("e", be.energy.capacity() <= 0 ? -1 : (int) (100L * be.energy.stored() / be.energy.capacity()));
                x.putInt("r", be.rate);
                x.putInt("pr", be.maxProgress > 0 ? 100 * be.progress / be.maxProgress : 0);
                if (be.status == MachineBE.WORKING) active++;
            } else { x.putInt("s", -1); x.putInt("e", -1); }
            if (ml.size() < 120) ml.add(x);
        }
        t.put("machines", ml);
        t.putInt("machineCount", d.machines.size());
        t.putInt("active", active);
        t.putLong("stored", stored);
        t.putLong("capacity", capacity);

        // contrats
        ListTag cl = new ListTag();
        for (TechData.Contract c : d.contracts) {
            CompoundTag x = new CompoundTag();
            TechEconomy.Kind k = TechEconomy.KINDS.get(c.kind);
            x.putString("k", c.kind);
            x.putString("l", k == null ? c.kind : k.label());
            x.putString("i", k == null ? "" : k.icon());
            x.putInt("t", c.target); x.putInt("p", c.progress); x.putInt("r", c.reward);
            cl.add(x);
        }
        t.put("contracts", cl);
        t.putInt("reroll", TechEconomy.REROLL_PRICE);

        // boutique
        ListTag sl = new ListTag();
        for (TechShop.Offer o : TechShop.OFFERS.values()) {
            CompoundTag x = new CompoundTag();
            x.putString("id", o.id()); x.putString("c", o.cat()); x.putString("n", o.name()); x.putString("ds", o.desc());
            x.putInt("pr", o.price()); x.putString("ic", o.icon()); x.putInt("st", TechShop.state(p, o)); x.putBoolean("pc", TechShop.inCoins(o));
            sl.add(x);
        }
        t.put("shop", sl);

        // jeux du PC : possedes, record perso, record du serveur
        ListTag gl = new ListTag();
        for (var g : rebirth.tech.games.GameInfo.ALL.values()) {
            if (g.multi()) continue;
            CompoundTag x = new CompoundTag();
            x.putString("id", g.id());
            x.putBoolean("own", d.bought.contains("game_" + g.id()));
            x.putInt("me", d.records.getOrDefault(g.id(), 0));
            x.putInt("best", data.bestScore.getOrDefault(g.id(), 0));
            x.putString("bestN", data.bestName.getOrDefault(g.id(), ""));
            gl.add(x);
        }
        t.put("games", gl);
        return t;
    }

    public static String fmt(double v) { return String.format(Locale.FRANCE, "%.1f", v); }
}
