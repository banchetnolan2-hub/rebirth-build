package rebirth.plus.server.ev;

import net.minecraft.server.level.ServerPlayer;

/** Jeu qui se joue aussi seul, en continu, hors partie (record personnel). */
public interface Solo {
    /** l'essai en cours de ce joueur, ou null */
    Object soloRun(ServerPlayer p);
    void soloQuit(ServerPlayer p);
}
