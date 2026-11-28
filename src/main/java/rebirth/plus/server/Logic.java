package rebirth.plus.server;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraftforge.server.ServerLifecycleHooks;
import rebirth.plus.Catalog;
import rebirth.plus.data.PlayerData;
import rebirth.plus.data.RebirthData;
import rebirth.plus.net.Net;

import java.util.*;

/** Coeur du serveur : XP, niveaux, pieces, titres, notifications, synchronisation. */
public final class Logic {
    private Logic() {}

    /** Branchement optionnel de REBIRTH TECH (appli Usine). */
    public static java.util.function.Function<ServerPlayer, CompoundTag> FACTORY = null;
    /** Branchement optionnel de REBIRTH TECH : records des mini-jeux (entrees n = "Jeu \u2014 joueur", v = score). */
    public static java.util.function.Supplier<ListTag> GAMES = null;

    public static MinecraftServer server() { return ServerLifecycleHooks.getCurrentServer(); }
    public static RebirthData data() { return RebirthData.get(server()); }
    public static PlayerData pd(ServerPlayer p) { return data().of(p.getUUID(), p.getGameProfile().getName()); }
    public static void dirty() { data().setDirty(); }

    public static String coins(long n) { return String.format(Locale.FRANCE, "%,d", n).replace(' ', ' ').replace(' ', ' ') + " pièces"; }

    // ------------------------------------------------------------------ notifications
    public static void notify(ServerPlayer p, String style, String title, String sub, int color, String icon) {
        Net.to(p, new Net.Notify(style, title, sub, color, icon));
    }

    public static void notifyAll(String style, String title, String sub, int color, String icon) {
        Net.all(new Net.Notify(style, title, sub, color, icon));
    }

    // ------------------------------------------------------------------ XP / niveaux
    public static void addXp(ServerPlayer p, int amount, String reason) {
        if (amount <= 0) return;
        PlayerData d = pd(p);
        if (d.level >= Catalog.MAX_LEVEL) return;
        d.xp += amount;
        boolean up = false;
        while (d.level < Catalog.MAX_LEVEL && d.xp >= Catalog.xpForNext(d.level)) {
            d.xp -= Catalog.xpForNext(d.level);
            d.level++;
            up = true;
            int reward = Catalog.levelReward(d.level);
            d.coins += reward; d.earned += reward;
            Effects.at(p, 40);
            notify(p, "big", "NIVEAU " + d.level + " !", "+" + coins(reward) + "  •  continue comme ça", 0xFFD34D, "★");
            p.level().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, net.minecraft.sounds.SoundSource.PLAYERS, 1f, 1.2f);
            if (d.level % 10 == 0) {
                server().getPlayerList().broadcastSystemMessage(Component.literal("★ ").withStyle(ChatFormatting.GOLD)
                        .append(Component.literal(d.name).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD))
                        .append(Component.literal(" atteint le niveau " + d.level + " !").withStyle(ChatFormatting.GOLD)), false);
            }
        }
        if (d.level >= Catalog.MAX_LEVEL) d.xp = 0;
        dirty();
        checkUnlocks(p, d);
        syncMe(p);
    }

    public static void addCoins(ServerPlayer p, long amount, String reason) {
        PlayerData d = pd(p);
        d.coins = Math.max(0, d.coins + amount);
        if (amount > 0) d.earned += amount;
        if (reason != null && amount != 0) d.addBank((amount > 0 ? "+" : "") + amount + "  " + reason);
        dirty();
        checkUnlocks(p, d);
        syncMe(p);
    }

    // ------------------------------------------------------------------ deblocages (titres + cosmetiques)
    public static void checkUnlocks(ServerPlayer p, PlayerData d) {
        for (Catalog.Title t : Catalog.TITLES.values()) {
            if (d.titles.contains(t.id())) continue;
            boolean ok = switch (t.cond()) {
                case LEVEL -> d.level >= t.value();
                case EARNED -> d.earned >= t.value();
                case MESSAGES -> d.messagesSent >= t.value();
                case TAG -> t.tag().endsWith("_") ? d.knownTags.stream().anyMatch(x -> x.startsWith(t.tag())) : d.knownTags.contains(t.tag());
                case ADMIN, SHOP -> false;
            };
            if (ok) {
                d.titles.add(t.id());
                if (p != null) notify(p, "toast", "Nouveau titre débloqué", "« " + t.name() + " » — à équiper dans Profil", 0xC69BFF, "♔");
            }
        }
        if (Catalog.COSMETICS_ON) for (Catalog.Cosmetic c : Catalog.COSMETICS.values()) {
            if (c.level() > 0 && d.level >= c.level() && !d.owned.contains(c.id())) {
                d.owned.add(c.id());
                if (p != null) notify(p, "toast", "Cosmétique débloqué", c.name() + " — à équiper dans Garde-robe", c.color(), "✦");
            }
        }
        dirty();
    }

    // ------------------------------------------------------------------ titre affiche
    public static MutableComponent titlePrefix(String titleId) {
        Catalog.Title t = Catalog.TITLES.get(titleId);
        if (t == null) return Component.empty();
        return Component.literal("[" + t.name() + "] ").withStyle(t.color());
    }

    public static void refreshName(ServerPlayer p) {
        p.refreshDisplayName();
        p.refreshTabListName();
        server().getPlayerList().broadcastAll(new ClientboundPlayerInfoUpdatePacket(ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME, p));
        broadcastWorld();
    }

    // ------------------------------------------------------------------ tableau des scores du serveur (events)
    public static int score(String holder, String objective) {
        Scoreboard sb = server().getScoreboard();
        Objective o = sb.getObjective(objective);
        if (o == null || !sb.hasPlayerScore(holder, o)) return Integer.MIN_VALUE;
        return sb.getOrCreatePlayerScore(holder, o).getScore();
    }

    // ------------------------------------------------------------------ synchronisation
    private static ListTag strings(Collection<String> c) {
        ListTag l = new ListTag();
        for (String s : c) l.add(StringTag.valueOf(s));
        return l;
    }

    public static CompoundTag me(ServerPlayer p) {
        PlayerData d = pd(p);
        CompoundTag t = new CompoundTag();
        t.putString("name", d.name); t.putInt("level", d.level); t.putInt("xp", d.xp); t.putInt("need", Catalog.xpForNext(d.level));
        t.putLong("coins", d.coins); t.putLong("earned", d.earned); t.putString("title", d.title);
        t.put("titles", strings(d.titles)); t.put("owned", strings(d.owned));
        t.put("wear", d.wear);
        t.put("cosm", d.cosm);
        t.put("notes", d.notes);
        t.putString("aura", d.aura); t.putString("trail", d.trail); t.putString("wings", d.wings); t.putString("hat", d.hat); t.putString("pet", d.pet); t.putString("effect", d.effect);
        t.putInt("kills", d.kills); t.putInt("mined", d.mined); t.putInt("play", d.playMinutes); t.putInt("events", d.eventsDone);
        t.putInt("sent", d.messagesSent); t.putInt("unread", d.unread()); t.putBoolean("share", d.share);
        int ev = score(p.getScoreboardName(), "evpts");
        t.putInt("evpts", ev == Integer.MIN_VALUE ? 0 : ev);
        CompoundTag st = new CompoundTag();
        for (String dev : rebirth.plus.Styles.DEVICES) st.put(dev, rebirth.plus.Styles.clean(dev, d.styles.get(dev)));
        t.put("styles", st);
        t.putBoolean("op", p.hasPermissions(2));
        t.putLong("explo", d.explo); t.putLong("nature", d.nature);
        t.putLong("tech", Wallet.TECH == null ? -1 : Wallet.TECH.get(p));
        return t;
    }

    public static void syncMe(ServerPlayer p) { Net.to(p, new Net.Sync("me", me(p))); }

    public static CompoundTag world() {
        CompoundTag all = new CompoundTag();
        for (ServerPlayer p : server().getPlayerList().getPlayers()) {
            PlayerData d = pd(p);
            CompoundTag t = new CompoundTag();
            t.putString("n", d.name); t.putString("t", d.title); t.putString("a", d.aura); t.putString("r", d.trail); t.putString("w", d.wings);
            t.putString("h", d.hat); t.putString("p", d.pet); t.putString("e", d.effect);
            t.put("wear", d.wear);
            all.put(p.getUUID().toString(), t);
        }
        CompoundTag w = new CompoundTag();
        w.put("players", all);
        return w;
    }

    public static void broadcastWorld() { Net.all(new Net.Sync("world", world())); }

    public static List<String> knownNames(String except) {
        List<String> out = new ArrayList<>();
        for (PlayerData d : data().players.values()) if (!d.name.isEmpty() && !d.name.equalsIgnoreCase(except)) out.add(d.name);
        out.sort(String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    public static CompoundTag inbox(ServerPlayer p) {
        PlayerData d = pd(p);
        CompoundTag t = new CompoundTag();
        ListTag ms = new ListTag();
        int from = Math.max(0, d.messages.size() - 120);
        for (int i = from; i < d.messages.size(); i++) {
            PlayerData.Msg m = d.messages.get(i);
            CompoundTag x = new CompoundTag();
            x.putString("f", m.from()); x.putString("t", m.to()); x.putString("x", m.text()); x.putLong("d", m.time()); x.putBoolean("r", m.read());
            ms.add(x);
        }
        t.put("msgs", ms);
        t.put("names", strings(knownNames(d.name)));
        // v7 : discussion de groupe, reactions, accuses de lecture, joueurs en ligne
        CompoundTag chat = data().chat;
        t.put("group", chat.getList("group", net.minecraft.nbt.Tag.TAG_COMPOUND).copy());
        t.put("react", chat.getCompound("react").copy());
        ListTag seen = new ListTag();
        for (int i = from; i < d.messages.size(); i++) {
            PlayerData.Msg m = d.messages.get(i);
            if (!m.from().equalsIgnoreCase(d.name)) continue;
            var o = data().byName(m.to());
            if (o == null) continue;
            for (PlayerData.Msg om : o.getValue().messages) if (om.time() == m.time() && om.from().equalsIgnoreCase(d.name)) { if (om.read()) seen.add(net.minecraft.nbt.LongTag.valueOf(m.time())); break; }
        }
        t.put("seen", seen);
        ListTag on = new ListTag();
        for (ServerPlayer sp : server().getPlayerList().getPlayers()) on.add(net.minecraft.nbt.StringTag.valueOf(pd(sp).name));
        t.put("online", on);
        t.putInt("gread", d.v7.getInt("gread"));
        return t;
    }

    public static CompoundTag bank(ServerPlayer p) {
        PlayerData d = pd(p);
        CompoundTag t = new CompoundTag();
        t.putLong("coins", d.coins);
        t.put("log", strings(d.bank));
        long[] bh = d.v7.getLongArray("bh");
        long[] bh2 = java.util.Arrays.copyOf(bh, bh.length + 1);
        bh2[bh.length] = d.coins;
        t.putLongArray("hist", bh2);
        t.put("names", strings(knownNames(d.name)));
        return t;
    }

    public static CompoundTag leaderboard() {
        CompoundTag t = new CompoundTag();
        List<PlayerData> all = new ArrayList<>(data().players.values());
        all.removeIf(d -> d.name.isEmpty());
        t.put("level", top(all, Comparator.comparingInt((PlayerData d) -> d.level).thenComparingInt(d -> d.xp).reversed(), d -> "Niv. " + d.level));
        t.put("coins", top(all, Comparator.comparingLong((PlayerData d) -> d.coins).reversed(), d -> coins(d.coins)));
        t.put("events", top(all, Comparator.comparingInt((PlayerData d) -> Math.max(0, score(d.name, "evpts"))).reversed(), d -> Math.max(0, score(d.name, "evpts")) + " pts"));
        t.put("explo", top(all, Comparator.comparingInt((PlayerData d) -> d.v7.getCompound("ec").getInt("done")).reversed(), d -> d.v7.getCompound("ec").getInt("done") + " contrats"));
        t.put("time", top(all, Comparator.comparingInt((PlayerData d) -> d.playMinutes).reversed(), d -> (d.playMinutes / 60) + " h " + (d.playMinutes % 60) + " min"));
        if (GAMES != null) t.put("games", GAMES.get());
        return t;
    }

    private static ListTag top(List<PlayerData> all, Comparator<PlayerData> cmp, java.util.function.Function<PlayerData, String> val) {
        List<PlayerData> s = new ArrayList<>(all);
        s.sort(cmp);
        ListTag l = new ListTag();
        for (int i = 0; i < Math.min(10, s.size()); i++) {
            CompoundTag x = new CompoundTag();
            x.putString("n", s.get(i).name); x.putString("v", val.apply(s.get(i))); x.putString("t", s.get(i).title);
            l.add(x);
        }
        return l;
    }

    public static CompoundTag events(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        t.put("revealed", new IntArrayTag(new ArrayList<>(data().revealed)));
        CompoundTag rec = new CompoundTag();
        rec.putInt("vagues", score("#record", "evw"));
        rec.putInt("parcours", score("#best", "pkt"));
        rec.putInt("dropper", score("#best", "drt"));
        rec.putInt("laby", score("#best", "lbt"));
        rec.putInt("elytres", score("#best", "elt"));
        rec.putInt("tir", score("#best", "tir"));
        rec.putInt("boss", score("#kills", "boss"));
        t.put("records", rec);
        t.putInt("defi", score("#cur", "df"));
        int ev = score(p.getScoreboardName(), "evpts");
        t.putInt("evpts", ev == Integer.MIN_VALUE ? 0 : ev);
        return t;
    }
}
