package rebirth.plus.server.ev;

import net.minecraft.server.level.ServerPlayer;
import rebirth.plus.server.Logic;

import java.util.List;

/** Ile 13 : la Grande Finale. La ceremonie reste celle des blocs de commande ; l'appli la lance et l'arrete. */
final class Finale extends Game {
    Finale() { super(13, 110, null); }
    @Override public List<Opt> opts() { return List.of(); }
    @Override public String how() { return "Lancer = la cérémonie de fin commence"; }
    @Override public String launch() {
        if (running()) return "Déjà en cours";
        in.clear(); names.clear(); winner = ""; t = 0;
        Ev.cmd("scoreboard players set #go fin 1");
        state = State.RUNNING;
        return null;
    }
    @Override protected void prepare(List<ServerPlayer> ps) {}
    @Override protected void tick(List<ServerPlayer> ps) {
        if (t > 200 && Logic.score("#actif", "fin") == 0) { state = State.IDLE; }
    }
    @Override public void pause() {}
    @Override protected void cleanup() { Ev.cmd("scoreboard players set #actif fin 0"); }
    @Override protected String[] hud(ServerPlayer p) { return new String[]{"", ""}; }
    @Override public java.util.List<String[]> board() { return List.of(); }
}
