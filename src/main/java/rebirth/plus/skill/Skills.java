package rebirth.plus.skill;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import rebirth.plus.data.PlayerData;
import rebirth.plus.net.Net;
import rebirth.plus.server.Logic;
import rebirth.plus.server.Wallet;
import rebirth.plus.server.ev.EvManager;

import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;

/** Etat des arbres Explo / Nature d'un joueur : PlayerData.v7.skills = {explo:[ids], nature:[ids]}. */
public final class Skills {
    private Skills() {}

    /** noeuds rendus indisponibles (ex : sac a dos sans Sophisticated Backpacks) : "arbre:id" -> test */
    public static final Map<String, BooleanSupplier> UNAVAILABLE = new HashMap<>();
    static { rebirth.plus.wild.ExploGear.init(); }

    /** appele apres chaque achat (donner un objet, notifier...) */
    public static final List<BiConsumer<ServerPlayer, SkillTree.Node>> ON_BUY = new ArrayList<>();

    public static CompoundTag tag(PlayerData d) {
        CompoundTag t = d.v7.getCompound("skills");
        d.v7.put("skills", t);
        return t;
    }

    public static boolean has(PlayerData d, String tree, String id) {
        if (!d.v7.contains("skills")) return false;
        for (Tag x : d.v7.getCompound("skills").getList(tree, Tag.TAG_STRING)) if (x.getAsString().equals(id)) return true;
        return false;
    }

    public static boolean has(ServerPlayer p, String tree, String id) { return has(Logic.pd(p), tree, id); }

    /** faux tant que le joueur est dans un event en cours (jeu a plusieurs ou jeu solo d'ile) */
    public static boolean active(ServerPlayer p) { return EvManager.of(p) == null && EvManager.soloOf(p) == null; }

    /** debloque ET utilisable maintenant : c'est le test a utiliser pour tout pouvoir / objet */
    public static boolean on(ServerPlayer p, String tree, String id) { return has(p, tree, id) && active(p); }

    public static boolean unavailable(String tree, String id) {
        Map<String, SkillTree.Node> m = SkillTree.of(tree);
        SkillTree.Node n = m == null ? null : m.get(id);
        if (n == null || n.soon()) return true;
        BooleanSupplier s = UNAVAILABLE.get(tree + ":" + id);
        return s != null && s.getAsBoolean();
    }

    public static int count(PlayerData d, String tree) {
        return d.v7.contains("skills") ? d.v7.getCompound("skills").getList(tree, Tag.TAG_STRING).size() : 0;
    }

    /** null si debloque, sinon la raison du refus */
    public static String buy(ServerPlayer p, String tree, String id) {
        Map<String, SkillTree.Node> m = SkillTree.of(tree);
        SkillTree.Node n = m == null ? null : m.get(id);
        if (n == null) return "Indisponible";
        PlayerData d = Logic.pd(p);
        if (has(d, tree, id)) return "Déjà débloqué";
        if (unavailable(tree, id)) return "Indisponible";
        // un prerequis indisponible sur ce serveur (ex : sac sans Sophisticated Backpacks) ne bloque pas la suite
        for (String r : n.requires()) if (!has(d, tree, r) && !unavailable(tree, r)) return "Prérequis manquant";
        if (Wallet.get(p, tree) < n.cost()) return "Pas assez de coins";
        if (n.cost() > 0) Wallet.add(p, tree, -n.cost(), "Arbre : " + n.name(), false);
        ListTag l = tag(d).getList(tree, Tag.TAG_STRING);
        l.add(StringTag.valueOf(id));
        tag(d).put(tree, l);
        Logic.dirty();
        Logic.notify(p, "toast", "Débloqué", n.name(), n.color() & 0xFFFFFF, "✦");
        rebirth.plus.wild.ExploGear.bought(p, n);
        summit(p, d, n);
        for (BiConsumer<ServerPlayer, SkillTree.Node> c : ON_BUY) {
            try { c.accept(p, n); } catch (Exception ignored) {}
        }
        sync(p);
        return null;
    }

    /** derniere annonce de sommet (pour les tests) */
    public static String LAST_SUMMIT = null;

    /** titres / cosmetiques exclusifs des sommets, annonce a tout le serveur */
    static void summit(ServerPlayer p, PlayerData d, SkillTree.Node n) {
        String title = null, cosmetic = null;
        switch (n.id()) {
            case "legende" -> { title = "legende_terres"; cosmetic = "trail_legende"; }
            case "maitre" -> { title = "maitre_explorateur"; cosmetic = "aura_maitre"; }
            case "gardien" -> { title = "gardien_nature"; cosmetic = "aura_gardien"; }
            default -> { return; }
        }
        d.titles.add(title);
        d.owned.add(cosmetic);
        Logic.dirty();
        String who = p.getGameProfile().getName();
        LAST_SUMMIT = who + " : " + n.name();
        Logic.notifyAll("big", n.id().equals("legende") ? "LÉGENDE DES TERRES" : n.name().toUpperCase(java.util.Locale.ROOT), who + " a atteint le sommet de l'arbre " + (n.id().equals("gardien") ? "Nature" : "Explo") + " !", n.id().equals("gardien") ? 0x4ADE80 : 0x60A5FA, "✦");
        Logic.syncMe(p);
    }

    public static void sync(ServerPlayer p) {
        PlayerData d = Logic.pd(p);
        CompoundTag t = new CompoundTag();
        for (String tree : new String[]{"explo", "nature"}) {
            t.put(tree, d.v7.getCompound("skills").getList(tree, Tag.TAG_STRING).copy());
            ListTag off = new ListTag();
            for (SkillTree.Node n : SkillTree.of(tree).values()) if (unavailable(tree, n.id())) off.add(StringTag.valueOf(n.id()));
            t.put(tree + "_off", off);
        }
        t.putBoolean("active", active(p));
        Net.to(p, new Net.Sync("skills", t));
    }
}
