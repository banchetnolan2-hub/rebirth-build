package rebirth.trade.server;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.server.ServerLifecycleHooks;
import rebirth.plus.server.Logic;
import rebirth.plus.server.Wallet;
import rebirth.trade.RebirthTrade;
import rebirth.trade.market.*;
import rebirth.trade.net.TNet;

import java.util.*;

/** Toute la logique serveur de la Bourse : echanges, levier, billets, synchro des ecrans, evenements. */
public final class TradeServer {
    /** frais : change pieces <-> RD, achat/vente d'actions, ouverture d'une position a levier */
    public static final double FEE_EXCHANGE = 0.02, FEE_TRADE = 0.005, FEE_LEVER = 0.001;
    public static final int MAX_LEVER = 100;

    /** joueurs qui ont l'OS de trading ouvert, et la valeur / l'echelle de leur graphique */
    private static final Map<UUID, String[]> WATCHERS = new HashMap<>();
    private static int ticks = 0;

    private TradeServer() {}

    private static TradeData data() { return TradeData.get(); }

    // ------------------------------------------------------------------ evenements
    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        if (++ticks % 20 != 0) return;
        TradeData d = data();
        if (!d.v2) migrateV2(d);
        CompoundTag big = Market.second(d);
        if (big != null) announce(big);
        liquidations(d);
        week(d);
        if (ticks % 20 == 0) for (ServerPlayer p : players()) if (WATCHERS.containsKey(p.getUUID())) send(p);
        if (ticks % 200 == 20) feed(d);
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (e.getPlayer() == null) return;
        BlockState s = e.getState();
        if (s.is(BlockTags.LOGS)) Market.activity("logs");
        else if (s.is(BlockTags.CROPS)) Market.activity("crops");
        else Market.activity("mined");
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof Player) Market.activity("placed");
    }

    @SubscribeEvent
    public static void onFish(ItemFishedEvent e) { Market.activity("fished"); }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        if (e.getSource().getEntity() instanceof Player && e.getEntity() instanceof net.minecraft.world.entity.monster.Enemy) Market.activity("kills");
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) { feed(data()); }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { WATCHERS.remove(e.getEntity().getUUID()); }

    private static List<ServerPlayer> players() {
        var s = ServerLifecycleHooks.getCurrentServer();
        return s == null ? List.of() : s.getPlayerList().getPlayers();
    }

    private static void announce(CompoundTag n) {
        double pct = n.getDouble("pct");
        var srv = ServerLifecycleHooks.getCurrentServer();
        if (srv != null) {
            var lvl = srv.overworld();
            for (long l : data().alarms) {
                BlockPos bp = BlockPos.of(l);
                if (lvl.isLoaded(bp)) {
                    lvl.playSound(null, bp, net.minecraft.sounds.SoundEvents.BELL_BLOCK, net.minecraft.sounds.SoundSource.BLOCKS, 2f, pct > 0 ? 1.4f : 0.7f);
                    lvl.sendParticles(pct > 0 ? net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER : net.minecraft.core.particles.ParticleTypes.ANGRY_VILLAGER, bp.getX() + 0.5, bp.getY() + 1.1, bp.getZ() + 0.5, 6, 0.3, 0.2, 0.3, 0);
                }
            }
        }
        // v2 : plus de notification a tout le serveur ; les actualites restent dans l'appli Bourse du PC
    }

    /**
     * v2 (plus simple) : une seule fois. Les actions des valeurs supprimees et les positions a levier
     * sont remboursees a leur mise de depart (ni gain ni perte), sur le compte RD de chacun.
     */
    static void migrateV2(TradeData d) {
        for (Account ac : d.accounts.values()) {
            double back = 0;
            for (var it = ac.hold.entrySet().iterator(); it.hasNext(); ) {
                var e = it.next();
                if (!d.assets.containsKey(e.getKey())) { back += e.getValue()[1]; it.remove(); }
            }
            for (Account.Pos q : ac.pos) back += q.margin;
            ac.pos.clear();
            ac.cash += back;
        }
        d.v2 = true;
        d.setDirty();
    }

    // ------------------------------------------------------------------ ouverture / synchro
    public static void open(ServerPlayer p) { open(p, ""); }

    /** ouvre l'OS de trading ; app = fenetre a mettre devant ("bank", "market"...) */
    public static void open(ServerPlayer p, String app) {
        WATCHERS.computeIfAbsent(p.getUUID(), k -> new String[]{"MINR", "m"});
        Account a = data().acc(p.getUUID());
        a.name = p.getGameProfile().getName();
        CompoundTag t = state(p);
        t.putString("app", app);
        TNet.to(p, new TNet.Sync("open", t));
    }

    public static void send(ServerPlayer p) { TNet.to(p, new TNet.Sync("state", state(p))); }

    static CompoundTag state(ServerPlayer p) {
        TradeData d = data();
        long now = Market.now();
        CompoundTag t = new CompoundTag();
        ListTag as = new ListTag();
        for (Asset a : d.assets.values()) {
            CompoundTag x = new CompoundTag();
            x.putString("id", a.id); x.putString("n", a.name); x.putString("s", a.sector); x.putString("k", a.kind);
            x.putDouble("p", a.price); x.putDouble("ch", a.change24(now)); x.putDouble("vh", a.volHour);
            int from = Math.max(0, a.min.size() - 60);
            int[] sp = new int[a.min.size() - from];
            for (int i = from; i < a.min.size(); i++) sp[i - from] = Float.floatToIntBits((float) a.min.get(i)[4]);
            x.put("sp", new IntArrayTag(sp));
            as.add(x);
        }
        t.put("assets", as);
        // graphique de la valeur choisie
        String[] sel = WATCHERS.getOrDefault(p.getUUID(), new String[]{"MINR", "m"});
        Asset a = d.assets.get(sel[0]);
        if (a != null) {
            List<double[]> src = sel[1].equals("h") ? a.hour : a.min;
            int from = Math.max(0, src.size() - 90);
            ListTag cs = new ListTag();
            for (int i = from; i < src.size(); i++) {
                double[] c = src.get(i);
                ListTag one = new ListTag();
                for (int j = 1; j < 5; j++) one.add(FloatTag.valueOf((float) c[j]));
                cs.add(one);
            }
            CompoundTag ch = new CompoundTag();
            ch.putString("id", a.id); ch.putString("tf", sel[1]); ch.put("c", cs);
            t.put("chart", ch);
        }
        // compte
        Account ac = d.acc(p.getUUID());
        CompoundTag me = new CompoundTag();
        me.putDouble("cash", ac.cash); me.putDouble("week", ac.weekPnl); me.putDouble("total", ac.totalPnl);
        me.putDouble("worth", ac.worth(d.assets)); me.putLong("coins", Wallet.get(p, "coins")); me.putInt("liq", ac.liquidations);
        ListTag h = new ListTag();
        for (Map.Entry<String, double[]> e : ac.hold.entrySet()) {
            CompoundTag x = new CompoundTag();
            x.putString("a", e.getKey()); x.putDouble("q", e.getValue()[0]); x.putDouble("c", e.getValue()[1]);
            h.add(x);
        }
        me.put("hold", h);
        ListTag ps = new ListTag();
        for (Account.Pos q : ac.pos) {
            Asset qa = d.assets.get(q.asset);
            CompoundTag x = new CompoundTag();
            x.putInt("id", q.id); x.putString("a", q.asset); x.putDouble("m", q.margin); x.putDouble("e", q.entry);
            x.putInt("l", q.lev); x.putDouble("liq", q.liquidation()); x.putDouble("eq", qa == null ? 0 : q.equity(qa.price));
            ps.add(x);
        }
        me.put("pos", ps);
        t.put("me", me);
        ListTag n = new ListTag();
        int i = 0;
        for (CompoundTag x : d.news) { if (i++ >= 25) break; n.add(x.copy()); }
        t.put("news", n);
        t.put("lbWeek", Market.top(d, true, 10));
        t.put("lbWorth", Market.top(d, false, 10));
        t.put("lastWeek", d.lastWeek.copy());
        t.putLong("now", now);
        return t;
    }

    // ------------------------------------------------------------------ actions du client
    public static void action(ServerPlayer p, String action, CompoundTag a) {
        TradeData d = data();
        Account ac = d.acc(p.getUUID());
        ac.name = p.getGameProfile().getName();
        switch (action) {
            case "open" -> { open(p, a.getString("app")); return; }
            case "close" -> WATCHERS.remove(p.getUUID());
            case "sel" -> {
                if (d.assets.containsKey(a.getString("a"))) WATCHERS.put(p.getUUID(), new String[]{a.getString("a"), a.getString("tf").equals("h") ? "h" : "m"});
            }
            case "ex_in" -> exchangeIn(p, ac, a.getLong("v"));
            case "ex_out" -> exchangeOut(p, ac, a.getDouble("v"));
            case "buy" -> buy(p, d, ac, a.getString("a"), a.getDouble("v"));
            case "sell" -> sell(p, d, ac, a.getString("a"), a.getDouble("f"));
            // v2 : vendre pour un montant tape (en RD)
            case "sell_rd" -> {
                Asset as = d.assets.get(a.getString("a"));
                double[] h = ac.hold.get(a.getString("a"));
                if (as != null && h != null && h[0] > 0) sell(p, d, ac, as.id, Math.min(1, a.getDouble("v") / (h[0] * as.price * (1 - FEE_TRADE))));
            }
            case "lev_close" -> leverClose(p, d, ac, a.getInt("id"), false);
            case "withdraw" -> withdraw(p, ac, a.getInt("d"), a.getInt("n"));
            case "shop_buy" -> shopBuy(p, ac, a.getString("id"), a.getInt("n"));
            case "screen_cfg" -> { saveScreenConfig(p, BlockPos.of(a.getLong("pos")), a.getCompound("cfg")); return; }
            default -> { return; }
        }
        d.setDirty();
        if (!action.equals("close")) send(p);
    }

    private static void err(ServerPlayer p, String title, String sub) { Logic.notify(p, "toast", title, sub, 0xEF4444, "✖"); }
    private static void ok(ServerPlayer p, String title, String sub) { Logic.notify(p, "toast", title, sub, 0x22C55E, "$"); }

    /** pieces REBIRTH+ -> RD */
    static void exchangeIn(ServerPlayer p, Account ac, long coins) {
        if (coins <= 0 || coins > 10_000_000) return;
        if (Wallet.get(p, "coins") < coins) { err(p, "Pas assez de pièces", "Tu as " + Wallet.get(p, "coins") + " pièces"); return; }
        Wallet.add(p, "coins", -coins, "Bourse : change en RD", false);
        double got = coins * (1 - FEE_EXCHANGE);
        ac.cash += got;
        ok(p, "Change effectué", coins + " pièces → " + fmt(got) + " RD");
    }

    /** RD -> pieces REBIRTH+ */
    static void exchangeOut(ServerPlayer p, Account ac, double rd) {
        if (rd <= 0 || rd > ac.cash + 1e-6) { err(p, "Pas assez de RD", "Tu as " + fmt(ac.cash) + " RD"); return; }
        long coins = (long) Math.floor(rd * (1 - FEE_EXCHANGE));
        if (coins <= 0) return;
        ac.cash -= rd;
        Wallet.add(p, "coins", coins, "Bourse : retrait de " + fmt(rd) + " RD", false);
        ok(p, "Change effectué", fmt(rd) + " RD → " + coins + " pièces");
    }

    /** acheter des actions pour un montant en RD */
    static void buy(ServerPlayer p, TradeData d, Account ac, String id, double amount) {
        Asset a = d.assets.get(id);
        if (a == null || amount <= 0) return;
        if (amount > ac.cash + 1e-6) { err(p, "Pas assez de RD", "Tu as " + fmt(ac.cash) + " RD"); return; }
        double qty = amount * (1 - FEE_TRADE) / a.price;
        ac.cash -= amount;
        double[] h = ac.hold.computeIfAbsent(id, k -> new double[2]);
        h[0] += qty; h[1] += amount;
        impact(a, amount, true);
        ok(p, "Achat de " + id, fmtQ(qty) + " à " + fmt(a.price) + " RD");
    }

    /** vendre une fraction (0..1) de ses actions */
    static void sell(ServerPlayer p, TradeData d, Account ac, String id, double frac) {
        Asset a = d.assets.get(id);
        double[] h = ac.hold.get(id);
        if (a == null || h == null || h[0] <= 0) return;
        frac = Math.max(0.01, Math.min(1, frac));
        double qty = h[0] * frac, cost = h[1] * frac;
        double got = qty * a.price * (1 - FEE_TRADE);
        ac.cash += got;
        h[0] -= qty; h[1] -= cost;
        if (h[0] < 1e-9 || frac >= 1) ac.hold.remove(id);
        double pnl = got - cost;
        ac.weekPnl += pnl; ac.totalPnl += pnl;
        impact(a, got, false);
        ok(p, "Vente de " + id, fmt(got) + " RD (" + (pnl >= 0 ? "+" : "") + fmt(pnl) + ")");
        titles(p, ac);
    }

    /** les achats font monter le cours, les ventes le font baisser (8 % max par operation) */
    static void impact(Asset a, double amount, boolean up) {
        double pct = Math.min(0.08, amount / a.liquidity);
        a.price *= up ? 1 + pct : 1 - pct;
        a.price = Math.max(a.base * 0.02, Math.min(a.base * 50, a.price));
        a.volHour += amount;
        a.candle(Market.now());
    }

    /** ouvrir une position a la hausse avec effet de levier (n'influence pas le cours) */
    static void leverOpen(ServerPlayer p, TradeData d, Account ac, String id, double margin, int lev) {
        Asset a = d.assets.get(id);
        if (a == null || margin <= 0) return;
        lev = Math.max(1, Math.min(MAX_LEVER, lev));
        double fee = margin * lev * FEE_LEVER;
        if (margin + fee > ac.cash + 1e-6) { err(p, "Pas assez de RD", "Il te faut " + fmt(margin + fee) + " RD (frais compris)"); return; }
        if (ac.pos.size() >= 20) { err(p, "Trop de positions", "20 positions ouvertes au maximum"); return; }
        ac.cash -= margin + fee;
        Account.Pos q = new Account.Pos();
        q.id = ac.nextId++; q.asset = id; q.margin = margin; q.lev = lev; q.entry = a.price;
        q.qty = margin * lev / a.price; q.time = Market.now();
        ac.pos.add(q);
        ok(p, "Position x" + lev + " sur " + id, "Liquidée si le cours tombe à " + fmt(q.liquidation()) + " RD");
    }

    static void leverClose(ServerPlayer p, TradeData d, Account ac, int posId, boolean liquidated) {
        Account.Pos q = null;
        for (Account.Pos x : ac.pos) if (x.id == posId) q = x;
        if (q == null) return;
        Asset a = d.assets.get(q.asset);
        double back = liquidated || a == null ? 0 : Math.max(0, q.equity(a.price));
        ac.pos.remove(q);
        ac.cash += back;
        double pnl = back - q.margin;
        ac.weekPnl += pnl; ac.totalPnl += pnl;
        if (p != null) {
            if (liquidated) Logic.notify(p, "big", "LIQUIDÉ !", "Ta position x" + q.lev + " sur " + q.asset + " est perdue (-" + fmt(q.margin) + " RD)", 0xEF4444, "☠");
            else ok(p, "Position fermée", q.asset + " x" + q.lev + " : " + (pnl >= 0 ? "+" : "") + fmt(pnl) + " RD");
            titles(p, ac);
        }
    }

    private static void liquidations(TradeData d) {
        for (Map.Entry<UUID, Account> e : d.accounts.entrySet()) {
            Account ac = e.getValue();
            if (ac.pos.isEmpty()) continue;
            for (Account.Pos q : new ArrayList<>(ac.pos)) {
                Asset a = d.assets.get(q.asset);
                if (a != null && q.equity(a.price) <= q.margin * 0.1) {
                    ac.liquidations++;
                    leverClose(player(e.getKey()), d, ac, q.id, true);
                    d.setDirty();
                }
            }
        }
    }

    private static ServerPlayer player(UUID id) {
        var s = ServerLifecycleHooks.getCurrentServer();
        return s == null ? null : s.getPlayerList().getPlayer(id);
    }

    // ------------------------------------------------------------------ ecrans geants
    /** donnees legeres envoyees a tout le monde toutes les 10 s, pour les ecrans geants */
    static void feed(TradeData d) {
        List<ServerPlayer> ps = players();
        if (ps.isEmpty()) return;
        long now = Market.now();
        CompoundTag t = new CompoundTag();
        ListTag as = new ListTag();
        for (Asset a : d.assets.values()) {
            CompoundTag x = new CompoundTag();
            x.putString("id", a.id); x.putString("n", a.name); x.putString("k", a.kind);
            x.putDouble("p", a.price); x.putDouble("ch", a.change24(now));
            x.put("sp", closes(a.min, 60));
            x.put("sh", closes(a.hour, 48));
            as.add(x);
        }
        t.put("assets", as);
        ListTag n = new ListTag();
        int i = 0;
        for (CompoundTag x : d.news) { if (i++ >= 6) break; n.add(x.copy()); }
        t.put("news", n);
        t.put("lbWeek", Market.top(d, true, 5));
        t.putLong("now", now);
        for (ServerPlayer p : ps) TNet.to(p, new TNet.Sync("feed", t));
    }

    private static IntArrayTag closes(List<double[]> l, int n) {
        int from = Math.max(0, l.size() - n);
        int[] out = new int[l.size() - from];
        for (int i = from; i < l.size(); i++) out[i - from] = Float.floatToIntBits((float) l.get(i)[4]);
        return new IntArrayTag(out);
    }

    private static boolean canEdit(ServerPlayer p, rebirth.trade.block.ScreenBE be) {
        return be.owner == null || be.owner.equals(p.getUUID()) || p.hasPermissions(2);
    }

    public static void openScreenConfig(ServerPlayer p, BlockPos pos) {
        BlockPos m = rebirth.trade.block.ScreenBlock.master(p.level(), pos);
        if (!(p.level().getBlockEntity(m) instanceof rebirth.trade.block.ScreenBE be)) return;
        if (!canEdit(p, be)) { err(p, "Écran verrouillé", "Seul celui qui l'a posé (ou l'admin) peut le régler"); return; }
        int[] sz = rebirth.trade.block.ScreenBlock.size(p.level(), m);
        CompoundTag t = new CompoundTag();
        t.putLong("pos", m.asLong()); t.put("cfg", be.cfg.copy()); t.putInt("w", sz[0]); t.putInt("h", sz[1]);
        ListTag ids = new ListTag();
        for (String id : data().assets.keySet()) ids.add(net.minecraft.nbt.StringTag.valueOf(id));
        t.put("ids", ids);
        TNet.to(p, new TNet.Sync("screencfg", t));
    }

    static void saveScreenConfig(ServerPlayer p, BlockPos m, CompoundTag cfg) {
        if (p.distanceToSqr(m.getX() + 0.5, m.getY() + 0.5, m.getZ() + 0.5) > 64 * 64) return;
        if (!(p.level().getBlockEntity(m) instanceof rebirth.trade.block.ScreenBE be)) return;
        if (!canEdit(p, be)) return;
        if (cfg.getList("pages", Tag.TAG_COMPOUND).isEmpty() || cfg.toString().length() > 8000) return;
        if (be.owner == null) be.owner = p.getUUID();
        be.setCfg(cfg);
        ok(p, "Écran géant", "Réglages enregistrés");
    }

    // ------------------------------------------------------------------ boutique de la Bourse (en RD)
    static void shopBuy(ServerPlayer p, Account ac, String id, int n) {
        Integer price = TradeShop.PRICES.get(id);
        if (price == null || n < 1 || n > 16) return;
        var item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation(RebirthTrade.MODID, id));
        if (item == null || item == net.minecraft.world.item.Items.AIR) return;
        double total = (double) price * n;
        if (total > ac.cash + 1e-6) { err(p, "Pas assez de RD", "Il te faut " + fmt(total) + " RD"); return; }
        ac.cash -= total;
        ItemStack s = new ItemStack(item, n);
        String name = s.getHoverName().getString();
        if (!p.getInventory().add(s)) p.drop(s, false);
        ok(p, "Boutique de la Bourse", n + " × " + name + " (-" + fmt(total) + " RD)");
    }

    /** v2 : une ancienne station disparait et son prix (500 RD) est rendu sur le compte de Bourse */
    public static final int STATION_REFUND = 500;

    public static void refundStation(ServerPlayer p, net.minecraft.world.level.Level level, BlockPos pos) {
        level.removeBlock(pos, false);
        TradeData d = data();
        Account ac = d.acc(p.getUUID());
        ac.name = p.getGameProfile().getName();
        ac.cash += STATION_REFUND;
        d.setDirty();
        Logic.notify(p, "big", "Station de trading remboursée", "+" + STATION_REFUND + " RD — la Bourse est maintenant sur le PC REBIRTH (appli Bourse)", 0x22C55E, "$");
    }

    // ------------------------------------------------------------------ billets
    static void withdraw(ServerPlayer p, Account ac, int denom, int n) {
        var item = RebirthTrade.BILLETS.get(denom);
        if (item == null || n <= 0 || n > 64) return;
        double total = (double) denom * n;
        if (total > ac.cash + 1e-6) { err(p, "Pas assez de RD", "Tu as " + fmt(ac.cash) + " RD"); return; }
        ac.cash -= total;
        ItemStack s = new ItemStack(item.get(), n);
        if (!p.getInventory().add(s)) p.drop(s, false);
        ok(p, "Retrait", n + " billet(s) de " + denom + " RD");
    }

    public static void deposit(ServerPlayer p, long rd) {
        TradeData d = data();
        Account ac = d.acc(p.getUUID());
        ac.name = p.getGameProfile().getName();
        ac.cash += rd;
        d.setDirty();
        ok(p, "Dépôt", "+" + rd + " RD sur ton compte de Bourse");
        if (WATCHERS.containsKey(p.getUUID())) send(p);
    }

    // ------------------------------------------------------------------ titres et semaine
    private static void titles(ServerPlayer p, Account ac) {
        if (ac.totalPnl >= 10_000) giveTitle(p.getUUID(), "trader");
    }

    static void giveTitle(UUID id, String title) {
        var pd = Logic.data().players.get(id);
        if (pd != null && pd.titles.add(title)) Logic.dirty();
    }

    private static void week(TradeData d) {
        long k = Market.weekKey();
        if (d.weekKey == k) return;
        if (d.weekKey >= 0) {
            d.lastWeek = Market.top(d, true, 3);
            if (!d.lastWeek.isEmpty()) {
                CompoundTag first = d.lastWeek.getCompound(0);
                if (first.getDouble("v") > 0) {
                    try { giveTitle(UUID.fromString(first.getString("id")), "loup_bourse"); } catch (IllegalArgumentException ignored) {}
                    Logic.notifyAll("big", "Loup de la Bourse : " + first.getString("n"), "Meilleur trader de la semaine : +" + fmt(first.getDouble("v")) + " RD", 0xFACC15, "♔");
                }
            }
            for (Account ac : d.accounts.values()) ac.weekPnl = 0;
        }
        d.weekKey = k;
        d.setDirty();
    }

    // ------------------------------------------------------------------ commandes admin
    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("rbtrade").requires(s -> s.hasPermission(2))
                .then(Commands.literal("news").then(Commands.argument("valeur", StringArgumentType.word())
                        .then(Commands.argument("pourcent", DoubleArgumentType.doubleArg(-90, 500)).executes(c -> {
                            String id = StringArgumentType.getString(c, "valeur").toUpperCase(Locale.ROOT);
                            CompoundTag n = Market.news(data(), id, DoubleArgumentType.getDouble(c, "pourcent"));
                            if (n == null && !data().assets.containsKey(id)) { c.getSource().sendFailure(Component.literal("Valeur inconnue")); return 0; }
                            if (n != null) announce(n);
                            c.getSource().sendSuccess(() -> Component.literal("[Bourse] actualité publiée").withStyle(ChatFormatting.GOLD), true);
                            return 1;
                        }))))
                .then(Commands.literal("give").then(Commands.argument("joueur", net.minecraft.commands.arguments.EntityArgument.player())
                        .then(Commands.argument("rd", DoubleArgumentType.doubleArg(-1_000_000, 1_000_000)).executes(c -> {
                            ServerPlayer t = net.minecraft.commands.arguments.EntityArgument.getPlayer(c, "joueur");
                            Account ac = data().acc(t.getUUID());
                            ac.cash = Math.max(0, ac.cash + DoubleArgumentType.getDouble(c, "rd"));
                            data().setDirty();
                            c.getSource().sendSuccess(() -> Component.literal("[Bourse] compte de " + t.getGameProfile().getName() + " : " + fmt(ac.cash) + " RD"), true);
                            return 1;
                        }))))
                .then(Commands.literal("open").executes(c -> { open(c.getSource().getPlayerOrException()); return 1; })));
    }

    // ------------------------------------------------------------------ format
    public static String fmt(double v) { return String.format(Locale.FRANCE, "%,.2f", v).replace(' ', ' ').replace(' ', ' '); }
    static String fmtQ(double v) { return String.format(Locale.FRANCE, "%.4f", v); }
    static String fmtPct(double v) { return (v >= 0 ? "+" : "") + String.format(Locale.FRANCE, "%.1f", v) + " %"; }
}
