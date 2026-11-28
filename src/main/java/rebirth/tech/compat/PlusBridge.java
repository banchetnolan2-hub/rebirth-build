package rebirth.tech.compat;

import net.minecraft.server.level.ServerPlayer;
import rebirth.tech.RebirthTech;
import rebirth.tech.Research;

/** Pont vers REBIRTH+ : n'est utilise que si REBIRTH+ est installe. */
public final class PlusBridge {
    private PlusBridge() {}

    public static void unlocked(ServerPlayer p, Research.Node n) {
        if (RebirthTech.plus()) Impl.unlocked(p, n);
    }

    public static void install() {
        if (RebirthTech.plus()) Impl.install();
    }

    /** notification du telephone ; false si REBIRTH+ n'est pas la */
    public static boolean toast(ServerPlayer p, String title, String sub, int color, String icon) {
        if (!RebirthTech.plus()) return false;
        Impl.toast(p, title, sub, color, icon);
        return true;
    }

    /** "title:id" ou "cosmetic:id" */
    public static boolean owns(ServerPlayer p, String what) {
        return RebirthTech.plus() && Impl.owns(p, what);
    }

    public static void grant(ServerPlayer p, String what) {
        if (RebirthTech.plus()) Impl.grant(p, what);
    }

    /** gain de tech coins : compte pour le metier Tech de REBIRTH+ */
    public static void jobEarn(java.util.UUID id, long n) { if (RebirthTech.plus()) Impl.jobEarn(id, n); }

    /** couleur de coque/PC achetee (0 = d'origine) */
    public static int skinColor(ServerPlayer p, String dev) { return RebirthTech.plus() ? Impl.skinColor(p, dev) : 0; }

    /** pieces REBIRTH+ du joueur (-1 sans REBIRTH+) */
    public static long coins(ServerPlayer p) { return RebirthTech.plus() ? Impl.coins(p) : -1; }

    /** retire des pieces ; false si pas assez (ou pas de REBIRTH+) */
    public static boolean spendCoins(ServerPlayer p, long n, String why) { return RebirthTech.plus() && Impl.spend(p, n, why); }

    /** reglage du serveur (telephone admin de REBIRTH+), ou la valeur par defaut */
    public static int setting(String key, int def) {
        return RebirthTech.plus() ? Impl.setting(key, def) : def;
    }

    private static final class Impl {
        static void unlocked(ServerPlayer p, Research.Node n) {
            rebirth.plus.server.Logic.notify(p, "big", "RECHERCHE TERMINÉE", n.name() + " — " + n.desc(), n.color() & 0xFFFFFF, "⚡");
            rebirth.plus.server.Logic.addXp(p, Math.max(20, n.cost() * 3), "recherche");
        }

        static void install() {
            rebirth.plus.server.Logic.FACTORY = rebirth.tech.server.TechEvents::factoryTag;
            rebirth.plus.server.Logic.GAMES = Impl::games;
            // tech coins dans le portefeuille de REBIRTH+ (Bourse, dons de l'admin)
            rebirth.plus.server.Wallet.TECH = new rebirth.plus.server.Wallet.Ext() {
                @Override
                public long get(ServerPlayer p) { return rebirth.tech.data.TechData.get().of(p.getUUID()).coins; }

                @Override
                public void add(ServerPlayer p, long delta, String reason) {
                    if (delta > 0) { rebirth.tech.logic.TechEconomy.addCoins(p.getUUID(), delta, reason == null ? "" : reason, false); return; }
                    var data = rebirth.tech.data.TechData.get();
                    var d = data.of(p.getUUID());
                    d.coins = Math.max(0, d.coins + delta);
                    d.osDirty = true;
                    data.setDirty();
                }
            };
            // reset de l'economie au lancement de REBIRTH TRADE : tech coins de tout le monde a 0
            rebirth.plus.server.EcoReset.TECH_RESET = () -> {
                var data = rebirth.tech.data.TechData.get();
                for (var d : data.players.values()) { d.coins = 0; d.osDirty = true; }
                data.setDirty();
            };
            rebirth.plus.server.AdminServer.EXTRA = id -> {
                var d = rebirth.tech.data.TechData.get().of(id);
                var t = new net.minecraft.nbt.CompoundTag();
                t.putLong("tech", d.coins); t.putInt("research", d.done.size()); t.putInt("machines", d.machines.size());
                return t;
            };
        }

        static void jobEarn(java.util.UUID id, long n) { rebirth.plus.server.Jobs.earn(id, "tech", n); }

        static int skinColor(ServerPlayer p, String dev) { return rebirth.plus.server.StyleServer.skinColor(p, dev); }

        static long coins(ServerPlayer p) { return rebirth.plus.server.Wallet.get(p, "coins"); }

        static boolean spend(ServerPlayer p, long n, String why) {
            if (rebirth.plus.server.Wallet.get(p, "coins") < n) return false;
            rebirth.plus.server.Wallet.add(p, "coins", -n, why, false);
            rebirth.plus.server.Logic.syncMe(p);
            return true;
        }

        static int setting(String key, int def) {
            var s = rebirth.plus.server.Logic.data().settings;
            return s.contains(key) ? s.getInt(key) : def;
        }

        /** records des jeux solo + meilleur joueur de chaque jeu de console (pour l'onglet Jeux du Classement) */
        static net.minecraft.nbt.ListTag games() {
            var data = rebirth.tech.data.TechData.get();
            var l = new net.minecraft.nbt.ListTag();
            for (var g : rebirth.tech.games.GameInfo.ALL.values()) {
                var e = new net.minecraft.nbt.CompoundTag();
                if (!g.multi()) {
                    int best = data.bestScore.getOrDefault(g.id(), 0);
                    if (best <= 0) continue;
                    e.putString("g", g.name() + "  (PC)");
                    e.putString("n", "Record de " + data.bestName.getOrDefault(g.id(), "?"));
                    e.putString("v", best + " pts");
                } else {
                    String who = null;
                    int wins = 0;
                    for (var p : data.players.values()) {
                        int w = p.records.getOrDefault("win_" + g.id(), 0);
                        if (w > wins) { wins = w; who = p.name; }
                    }
                    if (who == null) continue;
                    e.putString("g", g.name() + "  (Console)");
                    e.putString("n", "Champion : " + who);
                    e.putString("v", wins + " victoire" + (wins > 1 ? "s" : ""));
                }
                l.add(e);
            }
            return l;
        }

        static void toast(ServerPlayer p, String title, String sub, int color, String icon) {
            rebirth.plus.server.Logic.notify(p, "toast", title, sub, color, icon);
        }

        static boolean owns(ServerPlayer p, String what) {
            var d = rebirth.plus.server.Logic.pd(p);
            String id = what.substring(what.indexOf(':') + 1);
            return what.startsWith("title:") ? d.titles.contains(id) : d.owned.contains(id);
        }

        static void grant(ServerPlayer p, String what) {
            var d = rebirth.plus.server.Logic.pd(p);
            String id = what.substring(what.indexOf(':') + 1);
            if (what.startsWith("title:")) {
                d.titles.add(id);
                var t = rebirth.plus.Catalog.TITLES.get(id);
                rebirth.plus.server.Logic.notify(p, "toast", "Nouveau titre", "« " + (t == null ? id : t.name()) + " » — à équiper dans Profil", 0xC69BFF, "♔");
            } else {
                d.owned.add(id);
                var c = rebirth.plus.Catalog.COSMETICS.get(id);
                rebirth.plus.server.Logic.notify(p, "toast", "Nouveau cosmétique", (c == null ? id : c.name()) + " — à équiper dans Garde-robe", 0x22D3EE, "✦");
            }
            rebirth.plus.server.Logic.dirty();
            rebirth.plus.server.Logic.syncMe(p);
        }
    }
}
