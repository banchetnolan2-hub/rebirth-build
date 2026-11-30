package rebirth.plus.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;
import rebirth.plus.data.PlayerData;
import rebirth.plus.net.Net;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * v4.1 : appels telephoniques. La voix passe par Simple Voice Chat (groupe prive a deux, entendu de partout).
 * Sans Simple Voice Chat, l'appel « marche » mais on previent qu'on ne s'entend pas.
 */
public final class Calls {
    private Calls() {}

    /** pont vers Simple Voice Chat, rempli par compat/VoicePlugin quand le mod est installe */
    public interface Voice {
        boolean ready();
        void join(UUID a, UUID b, String name);
        void leave(UUID p);

        /** v1.3.3 : appel video de groupe : tout le monde dans un meme groupe prive */
        default void joinAll(java.util.Collection<UUID> us, String name) {
            java.util.List<UUID> l = new java.util.ArrayList<>(us);
            if (l.size() >= 2) join(l.get(0), l.get(1), name);
        }
    }
    public static volatile Voice VOICE;

    static final class Call { UUID from, to; boolean active; long since; net.minecraft.core.BlockPos bell; }
    static final Map<UUID, Call> CALLS = new HashMap<>();

    public static boolean voiceMod() { return ModList.get().isLoaded("voicechat"); }

    static void handle(ServerPlayer p, PlayerData d, String action, CompoundTag a) {
        UUID me = p.getUUID();
        switch (action) {
            case "call_start" -> {
                if (CALLS.containsKey(me)) return;
                ServerPlayer o = Logic.server().getPlayerList().getPlayerByName(a.getString("to"));
                if (o == null || o == p) { Logic.notify(p, "toast", "Appel impossible", "Ce joueur n'est pas connecté", 0xFF5A5A, "✆"); return; }
                if (CALLS.containsKey(o.getUUID())) { Logic.notify(p, "toast", "Occupé", o.getGameProfile().getName() + " est déjà en ligne", 0xFF9F0A, "✆"); return; }
                if (Network.status(o).bars() == 0) { Logic.notify(p, "toast", "Injoignable", o.getGameProfile().getName() + " n'a pas de réseau", 0xFF9F0A, "✆"); return; }
                Call c = new Call();
                c.from = me; c.to = o.getUUID(); c.since = System.currentTimeMillis();
                CALLS.put(me, c); CALLS.put(o.getUUID(), c);
                sync(c);
            }
            case "call_accept" -> {
                Call c = CALLS.get(me);
                if (c == null || c.active || !c.to.equals(me)) return;
                c.active = true; c.since = System.currentTimeMillis();
                if (VOICE != null && VOICE.ready()) VOICE.join(c.from, c.to, "Appel");
                else for (UUID u : new UUID[]{c.from, c.to}) {
                    ServerPlayer x = player(u);
                    if (x != null) Logic.notify(x, "toast", "Pas de voix", "Installe Simple Voice Chat pour vous entendre", 0xFF9F0A, "✆");
                }
                sync(c);
            }
            case "call_end" -> end(me, null);
            default -> {}
        }
    }

    /** sonnette : le visiteur sonne, le telephone du proprietaire sonne (le visiteur n'a pas besoin de telephone) */
    public static void intercom(ServerPlayer visitor, UUID owner, String ownerName, net.minecraft.core.BlockPos bell) {
        ServerPlayer o = Logic.server().getPlayerList().getPlayer(owner);
        if (o == null) { visitor.displayClientMessage(net.minecraft.network.chat.Component.literal("Personne à la maison (" + ownerName + " n'est pas connecté)"), true); return; }
        if (o == visitor) { visitor.displayClientMessage(net.minecraft.network.chat.Component.literal("C'est ta sonnette !"), true); return; }
        if (CALLS.containsKey(owner) || CALLS.containsKey(visitor.getUUID())) { visitor.displayClientMessage(net.minecraft.network.chat.Component.literal(ownerName + " est déjà en ligne"), true); return; }
        Call c = new Call();
        c.from = visitor.getUUID(); c.to = owner; c.since = System.currentTimeMillis(); c.bell = bell;
        CALLS.put(c.from, c); CALLS.put(c.to, c);
        Logic.notify(o, "big", "DRING !", visitor.getGameProfile().getName() + " sonne à ta porte (" + bell.getX() + " " + bell.getZ() + ")", 0x30D158, "✆");
        visitor.displayClientMessage(net.minecraft.network.chat.Component.literal("Ça sonne chez " + ownerName + "… reste près de la sonnette"), true);
        sync(c);
    }

    /** raccrocher (ou refuser, ou annuler) ; reason = message pour les deux, ou null */
    static void end(UUID who, String reason) {
        Call c = CALLS.get(who);
        if (c == null) return;
        CALLS.remove(c.from); CALLS.remove(c.to);
        if (VOICE != null && VOICE.ready() && c.active) { VOICE.leave(c.from); VOICE.leave(c.to); }
        for (UUID u : new UUID[]{c.from, c.to}) {
            ServerPlayer x = player(u);
            if (x == null) continue;
            CompoundTag t = new CompoundTag();
            t.putString("state", "none");
            Net.to(x, new Net.Sync("call", t));
            String txt = reason != null ? reason : c.active ? "Appel terminé (" + dur(System.currentTimeMillis() - c.since) + ")" : u.equals(c.to) && !who.equals(c.to) ? "Appel manqué de " + name(c.from) : "Pas de réponse";
            Logic.notify(x, "toast", "Téléphone", txt, 0x30D158, "✆");
        }
    }

    /** chaque seconde : sonnerie trop longue, reseau perdu */
    static void second() {
        if (CALLS.isEmpty()) return;
        long now = System.currentTimeMillis();
        for (Call c : new java.util.HashSet<>(CALLS.values())) {
            ServerPlayer a = player(c.from), b = player(c.to);
            if (a == null || b == null) { end(c.from, "Appel coupé"); continue; }
            if (!c.active && now - c.since > 30_000) { end(c.from, null); continue; }
            if (c.bell != null) {
                // interphone : le visiteur doit rester pres de la sonnette (le proprietaire peut etre n'importe ou avec du reseau)
                if (a.blockPosition().distSqr(c.bell) > 12 * 12) end(c.from, "Interphone coupé : le visiteur est parti");
                else if (Network.status(b).bars() == 0) end(c.from, "Interphone coupé : plus de réseau");
                continue;
            }
            if (Network.status(a).bars() == 0 || Network.status(b).bars() == 0) end(c.from, "Appel coupé : plus de réseau");
        }
    }

    static void logout(ServerPlayer p) { end(p.getUUID(), "Appel coupé"); }

    private static void sync(Call c) {
        for (UUID u : new UUID[]{c.from, c.to}) {
            ServerPlayer x = player(u);
            if (x == null) continue;
            CompoundTag t = new CompoundTag();
            t.putString("state", c.active ? "active" : u.equals(c.from) ? "out" : "in");
            t.putString("other", name(u.equals(c.from) ? c.to : c.from) + (c.bell != null && u.equals(c.to) ? " (sonnette)" : ""));
            t.putLong("since", c.since);
            t.putBoolean("voice", VOICE != null && VOICE.ready());
            Net.to(x, new Net.Sync("call", t));
        }
    }

    private static ServerPlayer player(UUID u) { return Logic.server().getPlayerList().getPlayer(u); }
    private static String name(UUID u) { ServerPlayer x = player(u); return x == null ? "?" : x.getGameProfile().getName(); }
    private static String dur(long ms) { long s = ms / 1000; return s / 60 + " min " + String.format("%02d", s % 60) + " s"; }
}
