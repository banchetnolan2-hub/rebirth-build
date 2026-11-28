package rebirth.plus.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.ServerLevelData;
import rebirth.plus.net.Net;

/** v5 : appli Meteo + Calendrier (pluie / orage a venir, jour et nuit, chasse au tresor, concours). */
public final class Agenda {
    private Agenda() {}

    static void send(ServerPlayer p) {
        ServerLevel l = Logic.server().overworld();
        CompoundTag t = new CompoundTag();
        if (l.getLevelData() instanceof ServerLevelData d) {
            t.putBoolean("rain", d.isRaining()); t.putBoolean("thunder", d.isThundering());
            t.putInt("rainTime", d.getRainTime()); t.putInt("thunderTime", d.getThunderTime()); t.putInt("clear", d.getClearWeatherTime());
        }
        t.putLong("dayTime", l.getDayTime()); t.putLong("day", l.getDayTime() / 24000);
        CompoundTag s = Logic.data().settings;
        t.putInt("huntDay", s.contains("hunt_day") ? s.getInt("hunt_day") : 6);
        t.putInt("huntHour", s.contains("hunt_hour") ? s.getInt("hunt_hour") : 20);
        CompoundTag c = Contests.data(p);
        t.put("contests", c);
        ListTag ev = Logic.data().adventure.getList("agenda", 10);
        t.put("events", ev);
        Net.to(p, new Net.Sync("agenda", t));
    }

    /** admin : ajouter / retirer un evenement au calendrier */
    static void handle(ServerPlayer p, String action, CompoundTag a) {
        if (action.equals("agenda_sync")) { send(p); return; }
        if (!p.hasPermissions(2)) return;
        ListTag ev = Logic.data().adventure.getList("agenda", 10);
        if (action.equals("agenda_add")) {
            CompoundTag e = new CompoundTag();
            e.putString("x", a.getString("x").length() > 80 ? a.getString("x").substring(0, 80) : a.getString("x"));
            e.putLong("t", a.getLong("t"));
            ev.add(e);
            ev.sort((x, y) -> Long.compare(((CompoundTag) x).getLong("t"), ((CompoundTag) y).getLong("t")));
        } else if (action.equals("agenda_del")) {
            int i = a.getInt("i");
            if (i >= 0 && i < ev.size()) ev.remove(i);
        }
        // on oublie les evenements passes depuis plus d'un jour
        long now = System.currentTimeMillis();
        ev.removeIf(x -> ((CompoundTag) x).getLong("t") < now - 86_400_000L);
        Logic.data().adventure.put("agenda", ev);
        Logic.dirty();
        for (ServerPlayer o : Logic.server().getPlayerList().getPlayers()) send(o);
    }
}
