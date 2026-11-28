package rebirth.plus.server.ev;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import rebirth.plus.net.Net;
import rebirth.plus.server.AdminLog;
import rebirth.plus.server.Logic;

import java.util.*;

/**
 * v6 : chef d'orchestre des 13 iles. Coupe les anciens blocs de commande des iles,
 * gere l'arrivee des joueurs, fait tourner les parties et envoie l'etat aux telephones,
 * aux bandeaux et aux ecrans geants.
 */
public final class EvManager {
    private EvManager() {}

    public static final List<Game> GAMES = new ArrayList<>();
    private static int ticks;
    private static boolean oldOff;
    private static final Set<UUID> HUD_ON = new HashSet<>();

    static {
        GAMES.add(new Vagues());
        GAMES.add(new Parcours());
        GAMES.add(new Spleef());
        GAMES.add(new CourseGlace());
        GAMES.add(new TntRun());
        GAMES.add(new Dropper());
        GAMES.add(new Roi());
        GAMES.add(new Laby());
        GAMES.add(new Elytres());
        GAMES.add(new Tir());
        GAMES.add(new Ctf());
        GAMES.add(new Boss());
        GAMES.add(new Finale());
    }

    public static Game get(String key) {
        for (Game g : GAMES) if (g.key.equals(key)) return g;
        return null;
    }

    /** la partie (en cours) d'un joueur */
    public static Game of(ServerPlayer p) {
        for (Game g : GAMES) if (g.running() && g.in.contains(p.getUUID())) return g;
        return null;
    }

    // ------------------------------------------------------------------ tick serveur
    public static void tick() {
        ticks++;
        if (!oldOff && ticks > 200) {
            oldOff = true;
            disableOld();
            try { rebirth.plus.server.Network.purge(); } catch (Exception e) { Ev.log("purge reseau", e); }
        }
        if (ticks % 6000 == 0) try { rebirth.plus.server.Network.purge(); } catch (Exception e) { Ev.log("purge reseau", e); }
        for (Game g : GAMES) g.serverTick();
        if (ticks % 10 == 0) arrivals();
        if (ticks % 10 == 0) huds();
        if (ticks % 20 == 0) broadcast();
    }

    /** coupe les blocs de commande « en boucle » des anciennes iles (reversible : auto:1b) */
    public static void disableOld() {
        ServerLevel l = Ev.level();
        int n = 0;
        for (Game g : GAMES) {
            if (g.oldLoops == null) continue;
            for (int[] p : g.oldLoops) {
                BlockPos pos = new BlockPos(p[0], p[1], p[2]);
                l.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
                if (l.getBlockEntity(pos) instanceof CommandBlockEntity cb) {
                    if (cb.isAutomatic()) { cb.setAutomatic(false); cb.setPowered(false); n++; }
                    cb.setChanged();
                }
            }
        }
        if (n > 0) AdminLog.log("Events v6 : " + n + " anciens blocs de commande des îles mis en pause");
    }

    /** arrivee sur une ile + rattrapage des chutes sous l'ile */
    static void arrivals() {
        for (ServerPlayer p : Ev.players()) {
            if (p.level() != Ev.level()) continue;
            for (Game g : GAMES) {
                if (g.oldLoops == null) continue;
                double dx = p.getX() - g.isl.x(), dz = p.getZ() - g.isl.z();
                if (dx * dx + dz * dz > (double) g.radius * g.radius) continue;
                if (p.getY() > 560 && p.getY() < g.isl.y() - 40 && !p.isSpectator() && !g.fallOk(p)) {
                    Game mine = of(p);
                    if (mine == g) g.fell(p); else Ev.tp(p, g.isl.x() + 0.5, g.isl.y(), g.isl.z() + 0.5, 180);
                }
                if (p.getY() > 560) Ev.arrive(g, p);
            }
        }
    }

    static void huds() {
        for (ServerPlayer p : Ev.players()) {
            Game g = of(p);
            if (g == null) {
                g = soloOf(p);
            }
            if (g != null) {
                HUD_ON.add(p.getUUID());
                Net.to(p, new Net.Sync("evme", g.hudFor(p)));
            } else if (HUD_ON.remove(p.getUUID())) {
                Net.to(p, new Net.Sync("evme", new CompoundTag()));
            }
        }
    }

    /** jeux solo en continu (labyrinthe, parcours, dropper, elytres) */
    public static Game soloOf(ServerPlayer p) {
        for (Game g : GAMES) if (g instanceof Solo s && s.soloRun(p) != null) return g;
        return null;
    }

    static void broadcast() {
        CompoundTag all = state(false), adm = null;
        for (ServerPlayer p : Ev.players()) {
            if (p.hasPermissions(2)) { if (adm == null) adm = state(true); Net.to(p, new Net.Sync("evs", adm)); }
            else Net.to(p, new Net.Sync("evs", all));
        }
    }

    static CompoundTag state(boolean admin) {
        CompoundTag t = new CompoundTag();
        ListTag l = new ListTag();
        for (Game g : GAMES) l.add(g.sync(admin));
        t.put("isles", l);
        return t;
    }

    // ------------------------------------------------------------------ actions du telephone admin
    public static void handle(ServerPlayer p, String action, CompoundTag a) {
        if (!p.hasPermissions(2)) return;
        String who = p.getGameProfile().getName();
        if (action.equals("ev_off")) { disableOld(); msg(p, "Anciens blocs des îles en pause"); return; }
        Game g = get(a.getString("isle"));
        if (g == null) return;
        switch (action) {
            case "ev_go" -> {
                String err = g.launch();
                if (err != null) msg(p, err); else AdminLog.log(who + " lance " + g.isl.name());
            }
            case "ev_pause" -> g.pause();
            case "ev_stop" -> { g.stop(); AdminLog.log(who + " arrête " + g.isl.name()); }
            case "ev_set" -> g.setOpt(a.getString("k"), a.getInt("v"));
            case "ev_reg" -> {
                String n = a.getString("name");
                int mode = a.getInt("mode");
                if (mode == 1) { g.reg.add(n); g.regOff.remove(n); }
                else if (mode == 2) { g.reg.remove(n); g.regOff.add(n); }
                else { g.reg.remove(n); g.regOff.remove(n); }
                if (g.running() && mode == 2) {
                    ServerPlayer o = Logic.server().getPlayerList().getPlayerByName(n);
                    if (o != null) g.eliminate(o, "Retiré par l'admin");
                }
            }
            case "ev_regreset" -> { g.reg.clear(); g.regOff.clear(); }
            case "ev_team" -> g.teams.put(a.getString("name"), a.getInt("t") == 0 ? 0 : 1);
            case "ev_autoteam" -> g.autoTeams(g.candidates());
            case "ev_tpall" -> {
                for (ServerPlayer o : g.candidates().isEmpty() ? Ev.players() : g.candidates()) Ev.tp(o, g.isl.x() + 0.5, g.isl.y(), g.isl.z() + 0.5, 180);
                AdminLog.log(who + " téléporte les joueurs sur " + g.isl.name());
            }
            case "ev_tpallall" -> { for (ServerPlayer o : Ev.players()) Ev.tp(o, g.isl.x() + 0.5, g.isl.y(), g.isl.z() + 0.5, 180); AdminLog.log(who + " téléporte tout le monde sur " + g.isl.name()); }
            case "ev_tpme" -> Ev.tp(p, g.isl.x() + 0.5, g.isl.y(), g.isl.z() + 0.5, 180);
            case "ev_screen" -> {
                g.screenMode = Math.max(0, Math.min(3, a.getInt("mode")));
                if (a.contains("text")) {
                    String s = a.getString("text").replaceAll("[\\p{Cntrl}]", "").trim();
                    g.announce = s.length() > 60 ? s.substring(0, 60) : s;
                }
            }
            case "ev_tourney" -> g.tourney = a.getBoolean("on");
            case "ev_repair" -> { g.stop(); try { g.cleanup(); } catch (Exception e) { Ev.log("repair", e); } msg(p, "Arène remise en état"); }
            default -> { return; }
        }
        broadcast();
    }

    static void msg(ServerPlayer p, String s) { Logic.notify(p, "toast", "Events", s, 0xC69BFF, "⚑"); }

    public static void logout(ServerPlayer p) {
        HUD_ON.remove(p.getUUID());
        for (Game g : GAMES) {
            if (g.in.remove(p.getUUID())) { g.out.add(p.getUUID()); Ev.clearKit(p); }
            if (g instanceof Solo s) s.soloQuit(p);
        }
    }

    public static void died(ServerPlayer p) {
        Game g = of(p);
        if (g != null) g.died(p);
    }
}
