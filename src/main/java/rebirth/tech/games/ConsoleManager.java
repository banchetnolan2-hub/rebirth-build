package rebirth.tech.games;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import rebirth.tech.be.ConsoleBE;
import rebirth.tech.block.TvBlock;
import rebirth.tech.compat.PlusBridge;
import rebirth.tech.data.TechData;
import rebirth.tech.net.TNet;

import java.util.*;

/**
 * Les parties de Console, gerees par le serveur.
 * Salon (invitations) -> partie (etat envoye aux joueurs et aux spectateurs proches) -> resultat -> retour au salon.
 */
public final class ConsoleManager {
    public static final int LOBBY = 0, PLAYING = 1, OVER = 2;

    static final class Session {
        final ResourceKey<Level> dim;
        final BlockPos pos;
        final String game;
        UUID owner;
        final List<UUID> members = new ArrayList<>();
        final List<String> names = new ArrayList<>();
        final Set<UUID> invited = new HashSet<>();
        /** places tenues par des bots : uuid factice -> niveau */
        final Map<UUID, Integer> bots = new HashMap<>();
        int status = LOBBY, timer, sendTick;
        MultiGame g;
        BlockPos tv;
        String result = "";
        boolean dirty = true;

        Session(ResourceKey<Level> dim, BlockPos pos, String game) { this.dim = dim; this.pos = pos.immutable(); this.game = game; }
    }

    private static final Map<String, Session> SESSIONS = new HashMap<>();

    private ConsoleManager() {}

    private static String key(Level l, BlockPos p) { return l.dimension().location() + "@" + p.asLong(); }

    public static boolean busy(Level l, BlockPos p) {
        Session s = SESSIONS.get(key(l, p));
        return s != null && s.status != LOBBY;
    }

    /** la console a change (cartouche, bloc casse) : on ferme la session */
    public static void close(Level l, BlockPos p) {
        Session s = SESSIONS.remove(key(l, p));
        if (s == null || !(l instanceof ServerLevel sl)) return;
        CompoundTag t = new CompoundTag();
        t.putBoolean("closed", true);
        for (ServerPlayer sp : recipients(sl, s)) TNet.to(sp, new TNet.ConsoleState(s.pos, t));
    }

    // ------------------------------------------------------------------ actions des joueurs
    public static void open(ServerPlayer p, BlockPos pos) {
        ServerLevel l = p.serverLevel();
        if (!(l.getBlockEntity(pos) instanceof ConsoleBE be)) return;
        String game = be.game();
        GameInfo info = GameInfo.get(game);
        if (info == null || !info.multi()) {
            p.displayClientMessage(Component.literal("Insère d'abord une cartouche (Boutique Tech, rayon Console)").withStyle(ChatFormatting.GOLD), true);
            return;
        }
        Session s = SESSIONS.computeIfAbsent(key(l, pos), k -> new Session(l.dimension(), pos, game));
        if (s.owner == null) { s.owner = p.getUUID(); add(s, p); }
        else if (s.status == LOBBY && !s.members.contains(p.getUUID()) && s.invited.contains(p.getUUID()) && s.members.size() < seats(be, info)) add(s, p);
        s.tv = findTv(l, pos);
        s.dirty = true;
        send(l, s);
        TNet.to(p, new TNet.ConsoleOpen(pos));
    }

    /** places de la partie : limitees par le jeu et par les manettes rangees dans la console */
    static int seats(ConsoleBE be, GameInfo info) { return Math.min(info.max(), be.pads); }

    private static void add(Session s, ServerPlayer p) {
        s.members.add(p.getUUID());
        s.names.add(p.getGameProfile().getName());
        s.invited.remove(p.getUUID());
    }

    public static void action(ServerPlayer p, BlockPos pos, String action, CompoundTag args) {
        ServerLevel l = p.serverLevel();
        Session s = SESSIONS.get(key(l, pos));
        if (s == null) return;
        int idx = s.members.indexOf(p.getUUID());
        GameInfo info = GameInfo.get(s.game);
        switch (action) {
            case "invite" -> {
                if (!p.getUUID().equals(s.owner) || s.status != LOBBY) return;
                ServerPlayer t = p.server.getPlayerList().getPlayerByName(args.getString("name"));
                if (t == null || s.members.contains(t.getUUID())) return;
                s.invited.add(t.getUUID());
                Component join = Component.literal("[Rejoindre]").withStyle(st -> st.withColor(ChatFormatting.GREEN).withBold(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/rbtech console join " + pos.getX() + " " + pos.getY() + " " + pos.getZ()))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Clique pour rejoindre la partie"))));
                t.sendSystemMessage(Component.literal("🎮 " + p.getGameProfile().getName() + " t'invite à jouer à " + info.name() + " ! ").withStyle(ChatFormatting.AQUA).append(join));
                PlusBridge.toast(t, "Invitation", p.getGameProfile().getName() + " t'invite à " + info.name(), 0x22D3EE, "▶");
                p.displayClientMessage(Component.literal("Invitation envoyée à " + t.getGameProfile().getName()).withStyle(ChatFormatting.GREEN), true);
                s.dirty = true;
            }
            case "start" -> {
                if (!p.getUUID().equals(s.owner) || s.status == PLAYING || s.members.size() < info.min()) return;
                s.g = MultiGame.create(s.game, s.members.size(), l.random);
                if (s.g == null) return;
                s.status = PLAYING;
                s.result = "";
                s.dirty = true;
                for (UUID u : s.members) {
                    ServerPlayer m = p.server.getPlayerList().getPlayer(u);
                    if (m != null) TNet.to(m, new TNet.ConsoleOpen(pos));
                }
            }
            case "bot_add" -> {
                if (!p.getUUID().equals(s.owner) || s.status != LOBBY || !(l.getBlockEntity(pos) instanceof ConsoleBE be) || s.members.size() >= seats(be, info)) return;
                int lvl = Math.max(0, Math.min(2, args.getInt("lvl")));
                UUID u = UUID.nameUUIDFromBytes(("bot" + s.bots.size() + pos.asLong()).getBytes());
                String name = Bots.NAMES[s.bots.size() % Bots.NAMES.length] + " (bot " + Bots.LEVELS[lvl] + ")";
                s.members.add(u); s.names.add(name); s.bots.put(u, lvl);
                s.dirty = true;
            }
            case "bot_remove" -> {
                if (!p.getUUID().equals(s.owner) || s.status != LOBBY) return;
                for (int k = s.members.size() - 1; k >= 0; k--) if (s.bots.containsKey(s.members.get(k))) { s.bots.remove(s.members.get(k)); s.members.remove(k); s.names.remove(k); break; }
                s.dirty = true;
            }
            case "input" -> { if (s.status == PLAYING && idx >= 0) s.g.input[idx] = args.getInt("m"); }
            case "act" -> { if (s.status == PLAYING && idx >= 0) s.g.action(idx, args.getInt("a")); }
            case "leave" -> leave(p.server, s, p.getUUID());
            default -> {}
        }
        send(l, s);
    }

    /** commande /rbtech console join x y z (lien cliquable de l'invitation) */
    public static void join(ServerPlayer p, BlockPos pos) {
        Session s = SESSIONS.get(key(p.serverLevel(), pos));
        if (s == null || s.status != LOBBY || !s.invited.contains(p.getUUID())) {
            p.displayClientMessage(Component.literal("✖ Cette invitation n'est plus valable").withStyle(ChatFormatting.RED), true);
            return;
        }
        open(p, pos);
    }

    private static void leave(MinecraftServer server, Session s, UUID u) {
        int idx = s.members.indexOf(u);
        if (idx < 0) return;
        if (s.status == PLAYING) {
            s.g.leave(idx);
            s.dirty = true;
            return;
        }
        s.members.remove(idx);
        s.names.remove(idx);
        if (u.equals(s.owner)) {
            s.owner = null;
            for (UUID m : s.members) if (!s.bots.containsKey(m)) { s.owner = m; break; }
        }
        if (s.owner == null) SESSIONS.values().remove(s);
        s.dirty = true;
    }

    public static void logout(ServerPlayer p) {
        for (Session s : new ArrayList<>(SESSIONS.values())) leave(p.server, s, p.getUUID());
    }

    // ------------------------------------------------------------------ boucle serveur
    public static void tick(MinecraftServer server) {
        for (Session s : new ArrayList<>(SESSIONS.values())) {
            ServerLevel l = server.getLevel(s.dim);
            if (l == null || !l.isLoaded(s.pos) || !(l.getBlockEntity(s.pos) instanceof ConsoleBE be) || !be.game().equals(s.game)) {
                if (l != null) close(l, s.pos); else SESSIONS.values().remove(s);
                continue;
            }
            // un joueur trop loin ou parti dans une autre dimension abandonne
            for (UUID u : new ArrayList<>(s.members)) {
                if (s.bots.containsKey(u)) continue;
                ServerPlayer m = server.getPlayerList().getPlayer(u);
                if (m == null || m.level() != l || m.distanceToSqr(s.pos.getX() + 0.5, s.pos.getY(), s.pos.getZ() + 0.5) > 48 * 48) leave(server, s, u);
            }
            if (!SESSIONS.containsValue(s)) continue;
            if (s.status == PLAYING) {
                for (int k = 0; k < s.members.size() && k < s.g.alive.length; k++) {
                    Integer lvl = s.bots.get(s.members.get(k));
                    if (lvl != null) Bots.think(s.g, k, lvl, l.random);
                }
                s.g.tick();
                if (s.g.over()) finish(server, l, s);
            } else if (s.status == OVER && --s.timer <= 0) {
                s.status = LOBBY; s.g = null; s.dirty = true;
            }
            s.sendTick++;
            if (s.sendTick % 20 == 0) s.tv = findTv(l, s.pos);
            boolean rt = s.status == PLAYING && s.g.realtime();
            if (s.dirty || (s.g != null && s.g.dirty) || (rt && s.sendTick % 2 == 0) || s.sendTick % 20 == 0) send(l, s);
        }
    }

    private static void finish(MinecraftServer server, ServerLevel l, Session s) {
        s.status = OVER;
        s.timer = 120;
        GameInfo info = GameInfo.get(s.game);
        int w = s.g.winner;
        if (w >= 0 && w < s.names.size()) {
            s.result = s.names.get(w) + " gagne !";
            if (!s.bots.containsKey(s.members.get(w))) {
                TechData data = TechData.get();
                TechData.P pd = data.of(s.members.get(w));
                pd.records.merge("win_" + s.game, 1, Integer::sum);
                data.setDirty();
            }
            Component msg = Component.literal("🏆 " + s.names.get(w) + " gagne à " + info.name() + " (contre " + String.join(", ", others(s, w)) + ")").withStyle(ChatFormatting.GOLD);
            for (ServerPlayer sp : recipients(l, s)) sp.sendSystemMessage(msg);
        } else s.result = "Égalité !";
        s.dirty = true;
    }

    private static List<String> others(Session s, int w) {
        List<String> o = new ArrayList<>(s.names);
        o.remove(w);
        return o;
    }

    private static List<ServerPlayer> recipients(ServerLevel l, Session s) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : l.players())
            if (s.members.contains(p.getUUID()) || p.distanceToSqr(s.pos.getX() + 0.5, s.pos.getY(), s.pos.getZ() + 0.5) < 40 * 40) out.add(p);
        return out;
    }

    private static void send(ServerLevel l, Session s) {
        CompoundTag base = new CompoundTag();
        base.putString("game", s.game);
        base.putInt("status", s.status);
        ListTag names = new ListTag();
        for (String n : s.names) names.add(StringTag.valueOf(n));
        base.put("names", names);
        base.putString("owner", s.owner == null ? "" : s.owner.toString());
        base.putString("result", s.result);
        if (l.getBlockEntity(s.pos) instanceof ConsoleBE cbe) base.putInt("pads", cbe.pads);
        base.putInt("bots", s.bots.size());
        if (s.tv != null) base.putLong("tv", s.tv.asLong());
        if (s.status == LOBBY) {
            ListTag near = new ListTag(), inv = new ListTag();
            for (ServerPlayer p : l.players()) {
                if (s.members.contains(p.getUUID())) continue;
                if (p.distanceToSqr(s.pos.getX() + 0.5, s.pos.getY(), s.pos.getZ() + 0.5) < 32 * 32) near.add(StringTag.valueOf(p.getGameProfile().getName()));
                if (s.invited.contains(p.getUUID())) inv.add(StringTag.valueOf(p.getGameProfile().getName()));
            }
            base.put("near", near);
            base.put("invited", inv);
        }
        for (ServerPlayer p : recipients(l, s)) {
            CompoundTag t = base.copy();
            int idx = s.members.indexOf(p.getUUID());
            t.putInt("me", idx);
            if (s.g != null) {
                CompoundTag st = new CompoundTag();
                s.g.write(st, idx);
                byte[] a = new byte[s.members.size()];
                for (int i = 0; i < a.length && i < s.g.alive.length; i++) a[i] = (byte) (s.g.alive[i] ? 1 : 0);
                st.putByteArray("al", a);
                st.putInt("win", s.g.winner);
                t.put("state", st);
            }
            TNet.to(p, new TNet.ConsoleState(s.pos, t));
        }
        s.dirty = false;
        if (s.g != null) s.g.dirty = false;
    }

    /** la TV la plus proche (coin bas-gauche), a 4 blocs max de la console */
    static BlockPos findTv(ServerLevel l, BlockPos pos) {
        BlockPos best = null;
        double bd = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-4, -2, -4), pos.offset(4, 5, 4))) {
            if (!(l.getBlockState(p).getBlock() instanceof TvBlock)) continue;
            double d = p.distSqr(pos);
            if (d < bd) { bd = d; best = p.immutable(); }
        }
        return best == null ? null : TvBlock.master(l, best);
    }
}
