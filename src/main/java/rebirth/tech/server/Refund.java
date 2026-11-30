package rebirth.tech.server;

import rebirth.tech.data.TechData;

/**
 * v9 : le Replicateur de matiere est supprime (trop fort). Au demarrage du serveur, chaque joueur qui en avait pose
 * ou qui avait la recherche « Replication » est rembourse (une seule fois : les entrees disparaissent apres).
 */
public final class Refund {
    public static final int PER_MACHINE = 400, PER_RESEARCH = 500, POINTS = 2500;

    private Refund() {}

    public static void run() {
        TechData data = TechData.get();
        boolean any = false;
        for (TechData.P p : data.players.values()) {
            int n = 0;
            for (TechData.M m : p.machines) if (m.type().equals("replicator")) n++;
            boolean res = p.done.remove("replication");
            if (n == 0 && !res) continue;
            p.machines.removeIf(m -> m.type().equals("replicator"));
            long coins = (long) n * PER_MACHINE + (res ? PER_RESEARCH : 0);
            p.coins += coins;
            p.earned += coins;
            if (res) p.points += POINTS;
            p.osDirty = true;
            p.changed = true;
            p.pendingMsg = "✦ Le Réplicateur de matière a été retiré du serveur. Remboursement : +" + coins + " tech coins"
                    + (res ? " et +" + POINTS + " points de recherche" : "") + ".";
            any = true;
        }
        if (any) data.setDirty();
    }
}
