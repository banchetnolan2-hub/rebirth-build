package rebirth.tech.client.games;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import rebirth.tech.net.TNet;

import java.util.HashMap;
import java.util.Map;

/** Etats des consoles recus du serveur (pour l'ecran du joueur et pour les TV). */
public final class ClientConsole {
    public static final Map<BlockPos, CompoundTag> STATES = new HashMap<>();
    public static final Map<BlockPos, Long> TIME = new HashMap<>();

    private ClientConsole() {}

    public static void onState(BlockPos pos, CompoundTag t) {
        if (t.getBoolean("closed")) { STATES.remove(pos); TIME.remove(pos); return; }
        CompoundTag old = STATES.get(pos);
        STATES.put(pos, t);
        TIME.put(pos, System.currentTimeMillis());
        sounds(old, t);
    }

    public static void open(BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.screen instanceof ConsoleScreen cs && cs.pos.equals(pos))) mc.setScreen(new ConsoleScreen(pos));
    }

    /** etat a afficher sur la TV dont le coin bas-gauche est "tv" */
    public static CompoundTag forTv(BlockPos tv) {
        long now = System.currentTimeMillis();
        for (var e : STATES.entrySet()) {
            CompoundTag t = e.getValue();
            if (t.contains("tv", Tag.TAG_LONG) && t.getLong("tv") == tv.asLong() && now - TIME.getOrDefault(e.getKey(), 0L) < 4000) return t;
        }
        return null;
    }

    static void send(BlockPos pos, String action, CompoundTag args) {
        TNet.server(new TNet.ConsoleAction(pos, action, args == null ? new CompoundTag() : args));
    }

    /** petits sons quand quelque chose change (seulement pour les joueurs de la partie) */
    private static void sounds(CompoundTag o, CompoundTag n) {
        if (o == null || n.getInt("me") < 0) return;
        CompoundTag a = o.getCompound("state"), b = n.getCompound("state");
        if (o.getInt("status") != 2 && n.getInt("status") == 2) { GameSounds.play(b.getInt("win") == n.getInt("me") ? "win" : "over"); return; }
        if (o.getInt("status") != 1 && n.getInt("status") == 1) { GameSounds.play("point", 1.6f); return; }
        switch (n.getString("game")) {
            case "pong" -> {
                if (Math.signum(a.getFloat("vx")) != Math.signum(b.getFloat("vx"))) GameSounds.play("blip", 1.4f);
                if (!java.util.Arrays.equals(a.getIntArray("score"), b.getIntArray("score"))) GameSounds.play("point");
            }
            case "connect4", "tictactoe", "battleship" -> { if (a.getInt("turn") != b.getInt("turn")) GameSounds.play("blip", 1.2f); }
            case "bomber" -> { if (b.getIntArray("flames").length > a.getIntArray("flames").length) GameSounds.play("boom"); }
            case "tron" -> { if (!java.util.Arrays.equals(a.getByteArray("alive"), b.getByteArray("alive"))) GameSounds.play("boom", 0.8f); }
            default -> {}
        }
    }
}
