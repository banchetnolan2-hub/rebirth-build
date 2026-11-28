package rebirth.plus.server;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import rebirth.plus.RebirthPlus;
import rebirth.plus.data.PlayerData;
import rebirth.plus.net.Net;

import java.util.*;

/**
 * Reseau 4G / 5G / Wi-Fi.
 * - Antennes : posees par les admins (ou l'antenne "virtuelle" du spawn). 4G = 100 blocs, 5G = 1000 blocs.
 * - Repeteurs Wi-Fi : poses par les joueurs ; actifs s'ils sont a 500 blocs max d'une antenne ; couvrent 20 blocs.
 * - Commandes d'antenne : les joueurs proposent un endroit et cotisent (cagnotte 3000 pieces) ; l'admin installe puis "Reglé".
 */
public final class Network {
    public static final int R4G = 100, R5G = 1000, RWIFI = 20, RREP = 500, ORDER_PRICE = 3000;

    /** dernier etat envoye a chaque joueur (pour ne renvoyer que les changements) */
    private static final Map<UUID, String> LAST = new HashMap<>();

    private Network() {}

    static CompoundTag n() { return Logic.data().network; }

    // ------------------------------------------------------------------ infrastructure
    public static List<long[]> antennas(String dim) { return antennas(dim, true); }

    /** withSpawn = false : seulement les vraies antennes posees (le repeteur Wi-Fi en a besoin) */
    public static List<long[]> antennas(String dim, boolean withSpawn) {
        List<long[]> l = new ArrayList<>();
        for (Tag x : n().getList("antennas", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            if (c.getString("d").equals(dim)) l.add(new long[]{c.getInt("x"), c.getInt("y"), c.getInt("z")});
        }
        if (withSpawn && dim.equals("minecraft:overworld") && !Logic.data().settings.getBoolean("no_spawn_antenna")) {
            BlockPos s = Logic.server().overworld().getSharedSpawnPos();
            l.add(new long[]{s.getX(), s.getY(), s.getZ()});
        }
        return l;
    }

    /** v6 : le reseau n'existe plus ; on enleve du monde les antennes et repeteurs poses (sans remboursement) */
    public static void purge() {
        int n = 0;
        for (String key : new String[]{"antennas", "repeaters"}) {
            for (Tag x : n().getList(key, Tag.TAG_COMPOUND).copy()) {
                CompoundTag c = (CompoundTag) x;
                for (var lvl : Logic.server().getAllLevels()) {
                    if (!lvl.dimension().location().toString().equals(c.getString("d"))) continue;
                    BlockPos pos = new BlockPos(c.getInt("x"), c.getInt("y"), c.getInt("z"));
                    lvl.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
                    var st = lvl.getBlockState(pos);
                    if (st.is(RebirthPlus.ANTENNA.get()) || st.is(RebirthPlus.WIFI_REPEATER.get())) { lvl.removeBlock(pos, false); n++; }
                }
            }
            n().put(key, new ListTag());
        }
        Logic.data().settings.putBoolean("no_spawn_antenna", true);
        Logic.dirty();
        if (n > 0) AdminLog.log("v6 : " + n + " antenne(s) / répéteur(s) retirés du monde (le réseau n'existe plus)");
    }

    private static void edit(String key, BlockPos pos, String dim, boolean add) {
        ListTag l = n().getList(key, Tag.TAG_COMPOUND);
        l.removeIf(x -> { CompoundTag c = (CompoundTag) x; return c.getInt("x") == pos.getX() && c.getInt("y") == pos.getY() && c.getInt("z") == pos.getZ() && c.getString("d").equals(dim); });
        if (add) {
            CompoundTag c = new CompoundTag();
            c.putInt("x", pos.getX()); c.putInt("y", pos.getY()); c.putInt("z", pos.getZ()); c.putString("d", dim);
            l.add(c);
        }
        n().put(key, l);
        Logic.dirty();
        broadcastInfra();
    }

    public static void setAntenna(Level l, BlockPos pos, boolean add) { if (!l.isClientSide) edit("antennas", pos, l.dimension().location().toString(), add); }

    public static void setRepeater(Level l, BlockPos pos, boolean add) { if (!l.isClientSide) edit("repeaters", pos, l.dimension().location().toString(), add); }

    static CompoundTag repeaterTag(String dim, BlockPos pos) {
        for (Tag x : n().getList("repeaters", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            if (c.getString("d").equals(dim) && c.getInt("x") == pos.getX() && c.getInt("y") == pos.getY() && c.getInt("z") == pos.getZ()) return c;
        }
        return null;
    }

    /** clic droit sur un repeteur : son etat pour l'ecran */
    public static void openRepeater(ServerPlayer p, BlockPos pos) {
        String dim = p.level().dimension().location().toString();
        CompoundTag c = repeaterTag(dim, pos);
        if (c == null) { setRepeater(p.level(), pos, true); c = repeaterTag(dim, pos); }
        if (c == null) return;
        CompoundTag t = new CompoundTag();
        t.putInt("x", pos.getX()); t.putInt("y", pos.getY()); t.putInt("z", pos.getZ());
        t.putString("name", c.getString("n").isEmpty() ? "Wi-Fi de " + (c.getString("on").isEmpty() ? "la base" : c.getString("on")) : c.getString("n"));
        t.putBoolean("off", c.getBoolean("off"));
        double best = Double.MAX_VALUE;
        long[] ant = null;
        for (long[] a : antennas(dim, false)) { double d = hdist(a, pos.getX() + 0.5, pos.getZ() + 0.5); if (d < best) { best = d; ant = a; } }
        t.putBoolean("linked", best <= RREP);
        if (ant != null) { t.putInt("ad", (int) best); t.putInt("ax", (int) ant[0]); t.putInt("az", (int) ant[2]); }
        ListTag dev = new ListTag();
        for (ServerPlayer o : p.server.getPlayerList().getPlayers())
            if (o.level() == p.level() && o.blockPosition().distSqr(pos) <= RWIFI * RWIFI) dev.add(net.minecraft.nbt.StringTag.valueOf(o.getGameProfile().getName()));
        t.put("dev", dev);
        Net.to(p, new Net.Sync("repeater", t));
    }

    public static void repeaterOwner(Level l, BlockPos pos, String owner) {
        CompoundTag c = repeaterTag(l.dimension().location().toString(), pos);
        if (c != null) { c.putString("on", owner); Logic.dirty(); }
    }

    static void repeaterSet(ServerPlayer p, CompoundTag a) {
        BlockPos pos = new BlockPos(a.getInt("x"), a.getInt("y"), a.getInt("z"));
        if (p.blockPosition().distSqr(pos) > 10 * 10) return;
        CompoundTag c = repeaterTag(p.level().dimension().location().toString(), pos);
        if (c == null) return;
        String name = a.getString("name").replaceAll("[\\p{Cntrl}]", "").trim();
        if (name.length() > 24) name = name.substring(0, 24);
        if (!name.isEmpty()) c.putString("n", name);
        if (a.contains("off")) c.putBoolean("off", a.getBoolean("off"));
        Logic.dirty();
        broadcastInfra();
        openRepeater(p, pos);
    }

    static double hdist(long[] a, double x, double z) { double dx = a[0] + 0.5 - x, dz = a[2] + 0.5 - z; return Math.sqrt(dx * dx + dz * dz); }

    /** distance horizontale a l'antenne la plus proche (ou infini) */
    public static double nearestAntenna(String dim, double x, double z) {
        double best = Double.MAX_VALUE;
        for (long[] a : antennas(dim)) best = Math.min(best, hdist(a, x, z));
        return best;
    }

    /** repeteurs actifs (a 500 blocs max d'une antenne) */
    public static List<long[]> repeaters(String dim) {
        List<long[]> l = new ArrayList<>();
        for (Tag x : n().getList("repeaters", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            if (!c.getString("d").equals(dim)) continue;
            long[] r = {c.getInt("x"), c.getInt("y"), c.getInt("z")};
            double best = Double.MAX_VALUE;
            for (long[] a : antennas(dim, false)) best = Math.min(best, hdist(a, r[0] + 0.5, r[2] + 0.5));
            if (best <= RREP && !c.getBoolean("off")) l.add(r);
        }
        return l;
    }

    public static boolean wifi(String dim, double x, double y, double z) {
        for (long[] r : repeaters(dim)) {
            double dx = r[0] + 0.5 - x, dy = r[1] + 0.5 - y, dz = r[2] + 0.5 - z;
            if (dx * dx + dy * dy + dz * dz <= RWIFI * RWIFI) return true;
        }
        return false;
    }

    /** 5 = telephone 5G (ou admin), 4 = 4G, 0 = pas de telephone */
    public static int phoneKind(ServerPlayer p) {
        int best = 0;
        for (ItemStack s : p.getInventory().items) best = Math.max(best, kind(s));
        best = Math.max(best, kind(p.getOffhandItem()));
        return best;
    }

    private static int kind(ItemStack s) {
        if (s.isEmpty()) return 0;
        if (s.is(RebirthPlus.PHONE_5G.get()) || s.is(RebirthPlus.ADMIN_PHONE.get())) return 5;
        if (s.is(RebirthPlus.PHONE.get())) return 4;
        return 0;
    }

    public record Status(int phone, int net, int bars, boolean wifi) {}

    public static Status status(ServerPlayer p) {
        int k = phoneKind(p);
        String dim = p.level().dimension().location().toString();
        double d = nearestAntenna(dim, p.getX(), p.getZ());
        int range = k == 5 ? R5G : R4G;
        // v6 : le reseau est partout (antennes et repeteurs retires)
        int net = k > 0 ? 5 : 0;
        int bars = net == 0 ? 0 : 4;
        // v5.1 : plus d'exception pour les op ni pour le telephone admin : tout le monde a besoin du reseau
        return new Status(k, net, bars, true);
    }

    private static boolean phoneHasAdmin(ServerPlayer p) {
        for (ItemStack s : p.getInventory().items) if (s.is(RebirthPlus.ADMIN_PHONE.get())) return true;
        return false;
    }

    /** appele chaque seconde pour chaque joueur */
    static void perSecond(ServerPlayer p) {
        Status s = status(p);
        String key = s.phone + "/" + s.net + "/" + s.bars + "/" + s.wifi;
        if (key.equals(LAST.get(p.getUUID()))) return;
        LAST.put(p.getUUID(), key);
        CompoundTag t = new CompoundTag();
        t.putInt("phone", s.phone); t.putInt("net", s.net); t.putInt("bars", s.bars); t.putBoolean("wifi", s.wifi);
        Net.to(p, new Net.Sync("net", t));
    }

    static void login(ServerPlayer p) {
        LAST.remove(p.getUUID());
        Net.to(p, new Net.Sync("netinfra", infra()));
        orders(p);
    }

    public static CompoundTag infra() {
        CompoundTag t = new CompoundTag();
        ListTag a = new ListTag(), r = new ListTag();
        for (var lvl : Logic.server().getAllLevels()) {
            String dim = lvl.dimension().location().toString();
            for (long[] x : antennas(dim)) a.add(pos(x, dim));
            for (long[] x : repeaters(dim)) r.add(pos(x, dim));
        }
        t.put("antennas", a); t.put("repeaters", r);
        return t;
    }

    private static CompoundTag pos(long[] x, String dim) {
        CompoundTag c = new CompoundTag();
        c.putInt("x", (int) x[0]); c.putInt("y", (int) x[1]); c.putInt("z", (int) x[2]); c.putString("d", dim);
        return c;
    }

    static void broadcastInfra() {
        CompoundTag t = infra();
        for (ServerPlayer p : Logic.server().getPlayerList().getPlayers()) Net.to(p, new Net.Sync("netinfra", t));
    }

    // ------------------------------------------------------------------ autorisations
    /** actions qui demandent la 5G (ou le Wi-Fi d'un PC / d'une tablette) */
    private static final Set<String> NEED5 = Set.of("bourse_buy", "bourse_sell", "buy", "pay", "buy_skin", "wp_up",
            "soc_post", "soc_like", "soc_comment", "soc_follow", "explo_hint", "store_buy", "net_contrib",
            "cs_slot", "cs_roul", "cs_bj", "cs_crash", "cs_mines", "cs_plinko", "cs_race", "cs_poker", "photo_up", "blob_up", "music_up");
    /** actions qui demandent au moins la 4G */
    private static final Set<String> NEED4 = Set.of("msg", "race_start", "race_sync", "agenda_sync", "cosm_buy", "call_start", "call_accept", "mk_sell", "mk_buy", "mk_bid", "mk_offer", "mk_accept", "net_order", "shop_buy", "deco_buy", "garage_buy");

    /** vrai si l'action peut passer ; sinon previent le joueur */
    public static boolean allowed(ServerPlayer p, String action) {
        if (true) return true; // v6 : plus de reseau
        int need = NEED5.contains(action) ? 5 : NEED4.contains(action) ? 4 : 0;
        if (need == 0) return true;
        Status s = status(p);
        if (s.net >= need) return true;
        // PC / tablette / console : Wi-Fi autour du joueur (un peu plus large que la portee du repeteur)
        String dim = p.level().dimension().location().toString();
        for (long[] r : repeaters(dim)) {
            double dx = r[0] + 0.5 - p.getX(), dy = r[1] + 0.5 - p.getY(), dz = r[2] + 0.5 - p.getZ();
            if (dx * dx + dy * dy + dz * dz <= (RWIFI + 8) * (RWIFI + 8)) return true;
        }
        Logic.notify(p, "toast", s.net == 0 ? "Pas de réseau" : "5G nécessaire",
                s.net == 0 ? "Rapproche-toi d'une antenne (ou d'un Wi-Fi)" : "Cette action demande un téléphone 5G ou du Wi-Fi", 0xFF5A5A, "✖");
        return false;
    }

    // ------------------------------------------------------------------ commandes d'antenne (cagnotte)
    static ListTag orderList() { return n().getList("orders", Tag.TAG_COMPOUND); }

    static void handle(ServerPlayer p, PlayerData d, String action, CompoundTag a) {
        switch (action) {
            case "net_sync" -> { Net.to(p, new Net.Sync("netinfra", infra())); orders(p); }
            case "net_order" -> {
                long open = 0;
                for (Tag x : orderList()) { CompoundTag c = (CompoundTag) x; if (c.getString("by").equals(p.getStringUUID()) && !c.getString("st").equals("done") && !c.getString("st").equals("refused")) open++; }
                if (open >= 2) { Logic.notify(p, "toast", "Déjà 2 commandes", "Attends qu'elles soient installées", 0xFF5A5A, "✖"); return; }
                String msg = a.getString("msg");
                if (msg.length() > 140) msg = msg.substring(0, 140);
                CompoundTag c = new CompoundTag();
                c.putString("id", Long.toString(System.currentTimeMillis(), 36) + p.getId());
                c.putString("by", p.getStringUUID()); c.putString("byName", d.name);
                c.putInt("x", a.getInt("x")); c.putInt("z", a.getInt("z")); c.putString("d", p.level().dimension().location().toString());
                c.putString("msg", msg); c.putLong("paid", 0); c.putString("st", "open"); c.putLong("t", System.currentTimeMillis());
                c.put("contrib", new CompoundTag());
                ListTag l = orderList();
                l.add(c);
                n().put("orders", l);
                Logic.dirty();
                Logic.notify(p, "toast", "Commande d'antenne créée", "Cotise avec tes amis : " + ORDER_PRICE + " pièces", 0x8BE36B, "✔");
                broadcastOrders();
            }
            case "net_contrib" -> {
                CompoundTag c = find(a.getString("id"));
                if (c == null || !c.getString("st").equals("open")) return;
                long want = Math.min(a.getLong("amount"), ORDER_PRICE - c.getLong("paid"));
                if (want <= 0) return;
                if (d.coins < want) { Logic.notify(p, "toast", "Pas assez de pièces", "Il te faut " + Logic.coins(want), 0xFF5A5A, "✖"); return; }
                d.coins -= want;
                c.putLong("paid", c.getLong("paid") + want);
                CompoundTag co = c.getCompound("contrib");
                co.putLong(p.getStringUUID(), co.getLong(p.getStringUUID()) + want);
                c.put("contrib", co);
                if (c.getLong("paid") >= ORDER_PRICE) {
                    c.putString("st", "funded");
                    for (ServerPlayer op : Logic.server().getPlayerList().getPlayers())
                        if (op.hasPermissions(2)) Logic.notify(op, "big", "Antenne financée", c.getString("byName") + " : X " + c.getInt("x") + " / Z " + c.getInt("z"), 0xFFD166, "📡");
                }
                Logic.dirty();
                Logic.syncMe(p);
                broadcastOrders();
            }
            case "net_done", "net_refuse" -> {
                if (!p.hasPermissions(2)) return;
                CompoundTag c = find(a.getString("id"));
                if (c == null) return;
                boolean refuse = action.equals("net_refuse");
                c.putString("st", refuse ? "refused" : "done");
                if (refuse) refund(c);
                AdminLog.log(d.name + (refuse ? " refuse" : " règle") + " la commande d'antenne de " + c.getString("byName") + " (X " + c.getInt("x") + " Z " + c.getInt("z") + ")");
                ServerPlayer by = Logic.server().getPlayerList().getPlayer(UUID.fromString(c.getString("by")));
                if (by != null) Logic.notify(by, "big", refuse ? "Antenne refusée" : "Antenne installée !", refuse ? "Tout le monde est remboursé" : "Le réseau arrive chez toi", refuse ? 0xFF5A5A : 0x8BE36B, "📡");
                Logic.dirty();
                broadcastOrders();
            }
            case "net_tp" -> {
                if (!p.hasPermissions(2)) return;
                CompoundTag c = find(a.getString("id"));
                if (c == null) return;
                var lvl = Logic.server().getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, new net.minecraft.resources.ResourceLocation(c.getString("d"))));
                if (lvl == null) return;
                lvl.getChunk(c.getInt("x") >> 4, c.getInt("z") >> 4);
                int y = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, c.getInt("x"), c.getInt("z"));
                p.teleportTo(lvl, c.getInt("x") + 0.5, y + 1, c.getInt("z") + 0.5, p.getYRot(), p.getXRot());
            }
            default -> {}
        }
    }

    private static void refund(CompoundTag c) {
        CompoundTag co = c.getCompound("contrib");
        for (String k : co.getAllKeys()) {
            try {
                PlayerData pd = Logic.data().players.get(UUID.fromString(k));
                if (pd != null) pd.coins += co.getLong(k);
                ServerPlayer sp = Logic.server().getPlayerList().getPlayer(UUID.fromString(k));
                if (sp != null) Logic.syncMe(sp);
            } catch (IllegalArgumentException ignored) {}
        }
    }

    private static CompoundTag find(String id) {
        for (Tag x : orderList()) if (((CompoundTag) x).getString("id").equals(id)) return (CompoundTag) x;
        return null;
    }

    static void orders(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        ListTag out = new ListTag();
        long week = System.currentTimeMillis() - 7L * 24 * 3600 * 1000;
        for (Tag x : orderList()) {
            CompoundTag c = ((CompoundTag) x).copy();
            boolean closed = c.getString("st").equals("done") || c.getString("st").equals("refused");
            if (closed && c.getLong("t") < week) continue;
            c.putLong("mine", c.getCompound("contrib").getLong(p.getStringUUID()));
            c.remove("contrib");
            out.add(c);
        }
        t.put("orders", out);
        t.putInt("price", ORDER_PRICE);
        Net.to(p, new Net.Sync("netorders", t));
    }

    static void broadcastOrders() { for (ServerPlayer p : Logic.server().getPlayerList().getPlayers()) orders(p); }
}
