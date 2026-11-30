package rebirth.plus.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import rebirth.plus.net.Net;

import java.util.*;

/**
 * v1.3.3 : appels video (a 2 ou en groupe jusqu'a 5) et Lives.
 * - Visio : chacun voit les autres en direct (leur perso, leur tete qui bouge, s'ils frappent, s'accroupissent…)
 *   et la voix passe par Simple Voice Chat (un groupe prive isole pour l'appel).
 * - Live : un joueur diffuse ce qu'il voit (petites images envoyees 2 fois par seconde) ; les autres regardent sur le telephone.
 */
public final class Visio {
    private Visio() {}

    public static final int MAX = 5;

    static final class Room {
        final Set<UUID> members = new LinkedHashSet<>();
        final Map<UUID, Long> invited = new LinkedHashMap<>();
        UUID host;
        long since;
        boolean voice;
    }

    static final Map<UUID, Room> ROOMS = new HashMap<>();
    /** lives : diffuseur -> spectateurs */
    static final Map<UUID, Set<UUID>> LIVES = new LinkedHashMap<>();
    static final Map<UUID, Long> LAST_FRAME = new HashMap<>();
    static final Map<UUID, Long> LIVE_SINCE = new HashMap<>();

    private static ServerPlayer player(UUID u) { return Logic.server().getPlayerList().getPlayer(u); }

    private static String name(UUID u) { ServerPlayer x = player(u); return x == null ? "?" : x.getGameProfile().getName(); }

    private static void toast(ServerPlayer p, String title, String sub) { Logic.notify(p, "toast", title, sub, 0xFF375F, "▶"); }

    public static void handle(ServerPlayer p, String action, CompoundTag a) {
        UUID me = p.getUUID();
        switch (action) {
            case "visio_start" -> {
                List<String> names = new ArrayList<>();
                for (Tag t : a.getList("to", Tag.TAG_STRING)) names.add(t.getAsString());
                if (a.contains("one")) names.add(a.getString("one"));
                if (names.isEmpty()) return;
                if (Calls.CALLS.containsKey(me)) { toast(p, "Déjà en ligne", "Raccroche ton appel d'abord"); return; }
                Room r = ROOMS.get(me);
                if (r == null) {
                    r = new Room();
                    r.host = me; r.since = System.currentTimeMillis();
                    r.members.add(me);
                    ROOMS.put(me, r);
                }
                for (String n : names) invite(p, r, n);
                sync(r);
            }
            case "visio_invite" -> {
                Room r = ROOMS.get(me);
                if (r == null || !r.members.contains(me)) return;
                invite(p, r, a.getString("to"));
                sync(r);
            }
            case "visio_accept" -> {
                Room r = ROOMS.get(me);
                if (r == null || !r.invited.containsKey(me)) return;
                if (Calls.CALLS.containsKey(me)) Calls.end(me, "Appel remplacé par l'appel vidéo");
                r.invited.remove(me);
                r.members.add(me);
                if (r.members.size() == 2) r.since = System.currentTimeMillis();
                voice(r);
                sync(r);
            }
            case "visio_end" -> leave(me, null);
            // ---------------- lives
            case "live_start" -> {
                if (LIVES.containsKey(me)) return;
                LIVES.put(me, new LinkedHashSet<>());
                LIVE_SINCE.put(me, System.currentTimeMillis());
                Logic.notifyAll("toast", "● " + p.getGameProfile().getName() + " est en direct", "Regarde son Live dans l'appli Visio", 0xFF375F, "▶");
                syncLives();
            }
            case "live_stop" -> stopLive(me);
            case "live_watch" -> {
                ServerPlayer s = Logic.server().getPlayerList().getPlayerByName(a.getString("name"));
                if (s == null || !LIVES.containsKey(s.getUUID())) { toast(p, "Live terminé", "Ce Live n'existe plus"); syncLives(); return; }
                unwatch(me);
                LIVES.get(s.getUUID()).add(me);
                syncLives();
            }
            case "live_unwatch" -> { unwatch(me); syncLives(); }
            case "live_frame" -> {
                Set<UUID> viewers = LIVES.get(me);
                if (viewers == null) return;
                byte[] b = a.getByteArray("b");
                long now = System.currentTimeMillis();
                if (b.length == 0 || b.length > 60_000 || now - LAST_FRAME.getOrDefault(me, 0L) < 250) return;
                LAST_FRAME.put(me, now);
                CompoundTag t = new CompoundTag();
                t.putString("s", p.getGameProfile().getName());
                t.putByteArray("b", b);
                for (UUID v : viewers) { ServerPlayer x = player(v); if (x != null) Net.to(x, new Net.Sync("live_frame", t)); }
            }
            default -> {}
        }
    }

    private static void invite(ServerPlayer from, Room r, String n) {
        ServerPlayer o = Logic.server().getPlayerList().getPlayerByName(n);
        if (o == null || o == from) { toast(from, "Appel vidéo", n + " n'est pas connecté"); return; }
        if (r.members.size() + r.invited.size() >= MAX) { toast(from, "Appel vidéo", MAX + " personnes maximum"); return; }
        if (r.members.contains(o.getUUID()) || r.invited.containsKey(o.getUUID())) return;
        Room other = ROOMS.get(o.getUUID());
        if (other != null) { toast(from, "Occupé", n + " est déjà en appel vidéo"); return; }
        r.invited.put(o.getUUID(), System.currentTimeMillis());
        ROOMS.put(o.getUUID(), r);
        Logic.notify(o, "big", "APPEL VIDÉO", from.getGameProfile().getName() + " t'appelle en vidéo — ouvre le téléphone (appli Visio)", 0xFF375F, "▶");
    }

    /** quitter (ou refuser) ; reason = message pour celui qui part, ou null */
    static void leave(UUID u, String reason) {
        Room r = ROOMS.remove(u);
        if (r == null) return;
        boolean wasMember = r.members.remove(u);
        r.invited.remove(u);
        if (Calls.VOICE != null && Calls.VOICE.ready() && wasMember) Calls.VOICE.leave(u);
        ServerPlayer x = player(u);
        if (x != null) {
            CompoundTag t = new CompoundTag();
            t.putString("state", "none");
            Net.to(x, new Net.Sync("visio", t));
            toast(x, "Appel vidéo", reason != null ? reason : "Tu as quitté l'appel");
        }
        // plus personne a qui parler : on ferme la salle
        if (r.members.size() < 2 && r.invited.isEmpty() || r.members.isEmpty()) {
            for (UUID o : new ArrayList<>(r.members)) close(o, r, "Appel vidéo terminé");
            for (UUID o : new ArrayList<>(r.invited.keySet())) close(o, r, "Appel vidéo annulé");
            return;
        }
        if (r.host.equals(u)) r.host = r.members.iterator().next();
        voice(r);
        sync(r);
    }

    private static void close(UUID o, Room r, String why) {
        ROOMS.remove(o);
        r.members.remove(o);
        r.invited.remove(o);
        if (Calls.VOICE != null && Calls.VOICE.ready()) Calls.VOICE.leave(o);
        ServerPlayer x = player(o);
        if (x == null) return;
        CompoundTag t = new CompoundTag();
        t.putString("state", "none");
        Net.to(x, new Net.Sync("visio", t));
        toast(x, "Appel vidéo", why);
    }

    private static void voice(Room r) {
        r.voice = Calls.VOICE != null && Calls.VOICE.ready();
        if (r.voice && r.members.size() >= 2) Calls.VOICE.joinAll(r.members, "Visio");
    }

    private static void sync(Room r) {
        Set<UUID> all = new LinkedHashSet<>(r.members);
        all.addAll(r.invited.keySet());
        ListTag mem = new ListTag(), inv = new ListTag();
        for (UUID u : r.members) { CompoundTag c = new CompoundTag(); c.putUUID("u", u); c.putString("n", name(u)); mem.add(c); }
        for (UUID u : r.invited.keySet()) inv.add(StringTag.valueOf(name(u)));
        for (UUID u : all) {
            ServerPlayer x = player(u);
            if (x == null) continue;
            CompoundTag t = new CompoundTag();
            boolean member = r.members.contains(u);
            t.putString("state", !member ? "in" : r.members.size() >= 2 ? "active" : "out");
            t.putString("host", name(r.host));
            t.put("members", mem.copy());
            t.put("invited", inv.copy());
            t.putLong("since", r.since);
            t.putBoolean("voice", r.voice);
            Net.to(x, new Net.Sync("visio", t));
        }
    }

    // ------------------------------------------------------------------ boucle
    /** toutes les 2 ticks : la pose de chaque membre, envoyee aux autres membres */
    static void tick(int ticks) {
        if (ticks % 2 == 0 && !ROOMS.isEmpty()) {
            for (Room r : new HashSet<>(ROOMS.values())) {
                if (r.members.size() < 2) continue;
                ListTag l = new ListTag();
                for (UUID u : r.members) {
                    ServerPlayer x = player(u);
                    if (x == null) continue;
                    CompoundTag c = new CompoundTag();
                    c.putUUID("u", u);
                    c.putFloat("yh", x.getYHeadRot());
                    c.putFloat("yb", x.yBodyRot);
                    c.putFloat("xp", x.getXRot());
                    c.putBoolean("c", x.isCrouching());
                    c.putFloat("sw", x.getAttackAnim(1f));
                    c.putBoolean("sl", x.getPose() == Pose.SLEEPING);
                    c.putFloat("hp", x.getHealth() / Math.max(1, x.getMaxHealth()));
                    c.putFloat("w", (float) x.getDeltaMovement().horizontalDistance());
                    l.add(c);
                }
                CompoundTag t = new CompoundTag();
                t.put("p", l);
                for (UUID u : r.members) { ServerPlayer x = player(u); if (x != null) Net.to(x, new Net.Sync("visio_pose", t)); }
            }
        }
        if (ticks % 20 == 0) second();
    }

    private static void second() {
        long now = System.currentTimeMillis();
        for (Room r : new HashSet<>(ROOMS.values())) {
            for (UUID u : new ArrayList<>(r.members)) if (player(u) == null) leave(u, null);
            for (Map.Entry<UUID, Long> e : new ArrayList<>(r.invited.entrySet()))
                if (player(e.getKey()) == null || now - e.getValue() > 30_000) {
                    UUID who = e.getKey();
                    ServerPlayer host = player(r.host);
                    leave(who, "Appel vidéo manqué");
                    if (host != null) toast(host, "Pas de réponse", name(who) + " n'a pas répondu");
                }
        }
        boolean ch = false;
        for (UUID s : new ArrayList<>(LIVES.keySet())) if (player(s) == null) { LIVES.remove(s); LIVE_SINCE.remove(s); ch = true; }
        for (Set<UUID> v : LIVES.values()) if (v.removeIf(u -> player(u) == null)) ch = true;
        if (ch) syncLives();
    }

    private static void unwatch(UUID me) { for (Set<UUID> v : LIVES.values()) v.remove(me); }

    static void stopLive(UUID me) {
        Set<UUID> v = LIVES.remove(me);
        LIVE_SINCE.remove(me);
        if (v == null) return;
        for (UUID u : v) { ServerPlayer x = player(u); if (x != null) toast(x, "Live terminé", name(me) + " a arrêté son Live"); }
        syncLives();
    }

    /** liste des lives (nom, nombre de spectateurs, depuis quand) a tout le monde */
    public static void syncLives() {
        ListTag l = new ListTag();
        for (Map.Entry<UUID, Set<UUID>> e : LIVES.entrySet()) {
            CompoundTag c = new CompoundTag();
            c.putString("n", name(e.getKey()));
            c.putInt("v", e.getValue().size());
            c.putLong("t", LIVE_SINCE.getOrDefault(e.getKey(), 0L));
            ListTag vs = new ListTag();
            for (UUID u : e.getValue()) vs.add(StringTag.valueOf(name(u)));
            c.put("vs", vs);
            l.add(c);
        }
        CompoundTag t = new CompoundTag();
        t.put("l", l);
        Net.all(new Net.Sync("lives", t));
    }

    static void logout(ServerPlayer p) {
        leave(p.getUUID(), null);
        stopLive(p.getUUID());
        unwatch(p.getUUID());
    }

    public static boolean inVisio(UUID u) { return ROOMS.containsKey(u); }
}
