package rebirth.plus.client;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.*;

/** Tout ce que le serveur a envoye au telephone. */
public final class ClientState {
    public static CompoundTag me = new CompoundTag();
    public static CompoundTag skills = new CompoundTag();
    public static CompoundTag ec = new CompoundTag();
    public static CompoundTag lb = new CompoundTag();
    public static CompoundTag events = new CompoundTag();
    public static CompoundTag inbox = new CompoundTag();
    public static CompoundTag bank = new CompoundTag();
    public static CompoundTag factory = new CompoundTag();
    public static final Map<UUID, CompoundTag> players = new HashMap<>();
    public static final List<CompoundTag> positions = new ArrayList<>();
    public static final List<String> tracks = new ArrayList<>();
    public static CompoundTag wps = new CompoundTag();
    public static CompoundTag social = new CompoundTag();
    public static CompoundTag bourse = new CompoundTag(), adm = new CompoundTag(), admlog = new CompoundTag();
    public static CompoundTag explo = new CompoundTag(), nature = new CompoundTag(), shops = new CompoundTag(), beacons = new CompoundTag();
    /** reseau : etat du joueur (phone 0/4/5, net 0/4/5, bars, wifi), infrastructure (antennes, repeteurs), commandes d'antenne */
    public static CompoundTag jobs = new CompoundTag(), adv = new CompoundTag(), contests = new CompoundTag();
    /** appel en cours : state = none / out (ca sonne chez l'autre) / in (on m'appelle) / active */
    public static CompoundTag call = new CompoundTag(), market = new CompoundTag(), casino = new CompoundTag();
    public static CompoundTag net = new CompoundTag(), netinfra = new CompoundTag(), netorders = new CompoundTag();
    public static long version = 0;

    /** reseau du telephone : 0 aucun, 4, 5 (sans donnees du serveur : pas de reseau) */
    /** v6 : plus de reseau a gerer, le telephone capte partout */
    public static int net() { return 5; }

    /** Wi-Fi a cette position (PC, console) : un repeteur actif a 20 blocs */
    public static boolean wifiAt(String dim, double x, double y, double z) {
        if (true) return true; // v6 : Wi-Fi partout
        if (!netinfra.contains("repeaters")) return false;
        for (Tag t : netinfra.getList("repeaters", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            if (!c.getString("d").equals(dim)) continue;
            double dx = c.getInt("x") + 0.5 - x, dy = c.getInt("y") + 0.5 - y, dz = c.getInt("z") + 0.5 - z;
            if (dx * dx + dy * dy + dz * dz <= 400) return true;
        }
        return false;
    }

    private ClientState() {}

    public static void onSync(String kind, CompoundTag t) {
        if (t == null) return;
        switch (kind) {
            case "me" -> me = t;
            case "skills" -> skills = t;
            case "ec" -> ec = t;
            case "evs", "evme" -> EvClient.onSync(kind, t);
            case "goals" -> rebirth.plus.client.apps.GoalsApp.data = t;
            case "cine" -> Cinematic.start();
            case "lb" -> lb = t;
            case "events" -> events = t;
            case "inbox" -> inbox = t;
            case "bank" -> bank = t;
            case "factory" -> factory = t;
            case "wps" -> wps = t;
            case "wp" -> Wallpapers.onData(t.getString("id"), t.getByteArray("png"));
            case "photo" -> { Photos.flags(t.getString("id"), t.getBoolean("hd"), t.getBoolean("vhd")); Photos.onData(t.getString("id"), t.getByteArray("png")); if (t.getBoolean("video")) Photos.askVideo(t.getString("id")); }
            case "tripod" -> Camera.tripod(t);
            case "repeater" -> Minecraft.getInstance().setScreen(new RepeaterScreen(t));
            case "call" -> CallClient.onCall(t);
            case "visio" -> VisioClient.onVisio(t);
            case "visio_pose" -> VisioClient.onPose(t);
            case "lives" -> VisioClient.onLives(t);
            case "live_frame" -> VisioClient.onFrame(t);
            case "market" -> market = t;
            case "casino" -> rebirth.plus.client.apps.CasinoApp.onResult(t);
            case "agenda" -> rebirth.plus.client.apps.AgendaApps.agenda = t;
            case "races" -> rebirth.plus.client.apps.AgendaApps.races = t;
            case "video" -> Photos.onVideo(t.getString("id"), t.getByteArray("b"));
            case "photos" -> Photos.onGallery(t);
            case "social" -> social = t;
            case "bourse" -> bourse = t;
            case "adm" -> adm = t;
            case "admlog" -> admlog = t;
            case "net" -> net = t;
            case "jobs" -> jobs = t;
            case "variant" -> PetClient.VARIANTS.put(t.getInt("id"), t.getString("v"));
            case "petinfo" -> { PetClient.info = t; PetClient.infoAt = System.currentTimeMillis(); }
            case "adv" -> adv = t;
            case "contests" -> contests = t;
            case "mapdata" -> MapTex.receive(t);
            case "netinfra" -> netinfra = t;
            case "netorders" -> netorders = t;
            case "admres" -> Toasts.push("toast", t.getBoolean("ok") ? "✔ /" + t.getString("cmd") : "✖ Échec : /" + t.getString("cmd"),
                    t.getString("msg"), t.getBoolean("ok") ? 0x8BE36B : 0xFF5A5A, t.getBoolean("ok") ? "✔" : "✖");
            case "explo" -> explo = t;
            case "nature" -> nature = t;
            case "shops" -> shops = t;
            case "beacons" -> beacons = t;
            case "waypoint" -> {
                var mc = Minecraft.getInstance();
                if (mc.player != null) {
                    Settings.waypoints.removeIf(w -> w.name().equals(t.getString("name")));
                    String wd = t.contains("d") && !t.getString("d").isEmpty() ? t.getString("d") : mc.player.level().dimension().location().toString();
                    int wy = t.contains("y") && t.getInt("y") != 0 ? t.getInt("y") : mc.player.getBlockY();
                    Settings.waypoints.add(new Settings.Waypoint(t.getString("name"), t.getInt("x"), wy, t.getInt("z"), wd, t.getBoolean("shared") ? 0xBF5AF2 : 0x38BDF8));
                    Settings.target = Settings.waypoints.size() - 1;
                    Settings.save();
                }
            }
            case "fishing" -> FishScreen.open(t);
            case "world" -> {
                players.clear();
                CompoundTag all = t.getCompound("players");
                for (String k : all.getAllKeys()) {
                    try { players.put(UUID.fromString(k), all.getCompound(k)); } catch (IllegalArgumentException ignored) {}
                }
                refreshNames();
            }
            case "pos" -> {
                positions.clear();
                ListTag l = t.getList("list", Tag.TAG_COMPOUND);
                for (int i = 0; i < l.size(); i++) positions.add(l.getCompound(i));
            }
            case "radio" -> {
                tracks.clear();
                ListTag l = t.getList("tracks", Tag.TAG_STRING);
                for (int i = 0; i < l.size(); i++) tracks.add(l.getString(i));
            }
            default -> {}
        }
        version++;
    }

    public static String titleOf(UUID id) {
        CompoundTag t = players.get(id);
        return t == null || t.getString("t").isEmpty() ? null : t.getString("t");
    }

    public static List<String> strings(CompoundTag t, String key) {
        List<String> out = new ArrayList<>();
        ListTag l = t.getList(key, Tag.TAG_STRING);
        for (int i = 0; i < l.size(); i++) out.add(l.getString(i));
        return out;
    }

    private static void refreshNames() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        mc.level.players().forEach(p -> p.refreshDisplayName());
    }

    public static void reset() {
        me = new CompoundTag(); lb = new CompoundTag(); events = new CompoundTag(); inbox = new CompoundTag(); bank = new CompoundTag(); factory = new CompoundTag();
        players.clear(); positions.clear(); tracks.clear();
        social = new CompoundTag(); wps = new CompoundTag();
        Photos.reset();
    }
}
