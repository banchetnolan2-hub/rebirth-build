package rebirth.plus.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import rebirth.plus.RebirthPlus;
import rebirth.plus.data.PlayerData;
import rebirth.plus.net.Net;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.IsoFields;
import java.util.*;

/**
 * v7 : objectifs des joueurs — accueil (premiere connexion), /manger, quetes tuto, quetes du jour et de la semaine,
 * succes et passe de saison gratuit (jusqu'au 17/01/2027). Tout est gagne automatiquement, avec une notification.
 * Les progressions se calculent a partir des compteurs deja suivis (monstres tues, blocs mines, temps de jeu…).
 */
public final class Goals {
    private Goals() {}

    // ------------------------------------------------------------------ statistiques suivies
    public static long stat(ServerPlayer p, PlayerData d, String k) {
        CompoundTag v = d.v7;
        return switch (k) {
            case "kills" -> d.kills;
            case "mined" -> d.mined;
            case "play" -> d.playMinutes;
            case "msgs" -> d.messagesSent;
            case "events" -> d.eventsDone;
            case "evpts" -> Math.max(0, Logic.score(p.getScoreboardName(), "evpts"));
            case "earned" -> d.earned;
            case "explo" -> d.exploEarned;
            case "nature" -> d.natureEarned;
            case "level" -> d.level;
            case "biomes" -> d.explore.getList("biomes", Tag.TAG_STRING).size();
            case "structs" -> d.explore.getList("structs", Tag.TAG_STRING).size();
            case "quests" -> v.getInt("qdone");
            case "tier" -> v.getInt("tier");
            case "isle" -> d.lastIsle > 0 || p.getTags().contains("ev_here") ? 1 : 0;
            case "titles" -> d.titles.size();
            case "achs" -> v.getList("ach", Tag.TAG_STRING).size();
            // v7 : exploration et nature
            case "km" -> d.explore.getInt("km");
            case "beacons" -> d.explore.getIntArray("found").length;
            case "dims" -> d.explore.getList("dims", Tag.TAG_STRING).size();
            case "dest" -> v.getInt("destN");
            case "species" -> d.naturalist.getList("seen", Tag.TAG_STRING).size();
            case "bred" -> v.getInt("bredN");
            case "tamed" -> v.getInt("tamedN");
            case "fed" -> v.getInt("fedN");
            case "herb" -> d.naturalist.getList("herb", Tag.TAG_STRING).size();
            case "photos" -> d.naturalist.getCompound("album").size();
            // v9 : arbres, peche, tisanes, contrats
            case "skill_explo" -> rebirth.plus.skill.Skills.count(d, "explo");
            case "skill_nature" -> rebirth.plus.skill.Skills.count(d, "nature");
            case "fish" -> d.naturalist.getCompound("fish").size();
            case "tisanes" -> rebirth.plus.wild.Tisanes.kinds(d);
            case "contracts" -> v.getCompound("ec").getInt("done");
            default -> {
                if (k.startsWith("app:")) yield hasApp(v, k.substring(4)) ? 1 : 0;
                yield 0;
            }
        };
    }

    static boolean hasApp(CompoundTag v, String app) {
        for (Tag t : v.getList("apps", Tag.TAG_STRING)) if (t.getAsString().equals(app)) return true;
        return false;
    }

    /** une appli a ete ouverte (appele par l'action « sync » du telephone) */
    public static void openedApp(ServerPlayer p, String app) {
        if (app == null || app.isEmpty() || app.length() > 24) return;
        CompoundTag v = Logic.pd(p).v7;
        if (hasApp(v, app)) return;
        ListTag l = v.getList("apps", Tag.TAG_STRING);
        l.add(StringTag.valueOf(app));
        v.put("apps", l);
        check(p);
    }

    // ------------------------------------------------------------------ quetes
    public record Quest(String id, String text, String stat, long need, int coins, int sxp) {}

    public static final List<Quest> TUTO = List.of(
            new Quest("t_phone", "Ouvre l'appli Objectifs de ton téléphone", "app:goals", 1, 25, 50),
            new Quest("t_shop", "Ouvre la Boutique", "app:shop", 1, 25, 50),
            new Quest("t_map", "Regarde la Carte", "app:map", 1, 25, 50),
            new Quest("t_msg", "Envoie un message à un ami (appli Messages)", "msgs", 1, 50, 60),
            new Quest("t_coins", "Gagne 50 pièces", "earned", 50, 50, 60),
            new Quest("t_isle", "Va sur une île d'event (appli Events → GPS)", "isle", 1, 75, 80),
            new Quest("t_level", "Atteins le niveau 3", "level", 3, 75, 80),
            new Quest("t_event", "Participe à un event", "evpts", 1, 100, 100));

    public static final List<Quest> DAILY = List.of(
            new Quest("d_kills", "Tue 20 monstres", "kills", 20, 60, 100),
            new Quest("d_mined", "Mine 250 blocs", "mined", 250, 60, 100),
            new Quest("d_play", "Joue 45 minutes", "play", 45, 50, 100),
            new Quest("d_msgs", "Envoie 5 messages", "msgs", 5, 40, 80),
            new Quest("d_earn", "Gagne 200 pièces", "earned", 200, 50, 100),
            new Quest("d_biome", "Découvre un nouveau biome", "biomes", 1, 70, 120),
            new Quest("d_event", "Gagne 2 points d'event", "evpts", 2, 80, 120),
            new Quest("d_nature", "Gagne 20 Nature coins", "nature", 20, 60, 100),
            new Quest("d_explo", "Gagne 20 Explo coins", "explo", 20, 60, 100));

    public static final List<Quest> WEEKLY = List.of(
            new Quest("w_kills", "Tue 200 monstres", "kills", 200, 300, 400),
            new Quest("w_mined", "Mine 3 000 blocs", "mined", 3000, 300, 400),
            new Quest("w_play", "Joue 5 heures", "play", 300, 300, 400),
            new Quest("w_events", "Gagne 10 points d'event", "evpts", 10, 400, 500),
            new Quest("w_earn", "Gagne 2 000 pièces", "earned", 2000, 250, 400),
            new Quest("w_biomes", "Découvre 4 nouveaux biomes", "biomes", 4, 350, 450),
            new Quest("w_level", "Gagne 2 niveaux", "level", 2, 300, 400),
            new Quest("w_structs", "Découvre 3 structures", "structs", 3, 350, 450));

    /** v7 : une quete Exploration / Nature en plus chaque jour et chaque semaine */
    public static final List<Quest> WILD_D = List.of(
            new Quest("d_km", "Parcours 2 km à pied ou à cheval", "km", 2, 60, 100),
            new Quest("d_beacon", "Trouve une balise cachée", "beacons", 1, 70, 120),
            new Quest("d_dest", "Atteins la destination du jour (appli Explo)", "dest", 1, 80, 120),
            new Quest("d_species", "Rencontre une nouvelle espèce", "species", 1, 60, 100),
            new Quest("d_breed", "Fais naître 4 animaux", "bred", 4, 60, 100),
            new Quest("d_feed", "Nourris 10 animaux", "fed", 10, 50, 90),
            new Quest("d_herb", "Ajoute une plante à ton herbier", "herb", 1, 60, 100),
            new Quest("d_photo", "Photographie un nouvel animal", "photos", 1, 60, 100));

    public static final List<Quest> WILD_W = List.of(
            new Quest("w_km", "Parcours 15 km à pied ou à cheval", "km", 15, 350, 450),
            new Quest("w_beacons", "Trouve 4 balises cachées", "beacons", 4, 400, 500),
            new Quest("w_dest", "Atteins 4 destinations du jour", "dest", 4, 400, 500),
            new Quest("w_species", "Rencontre 4 nouvelles espèces", "species", 4, 300, 400),
            new Quest("w_tame", "Apprivoise 2 animaux", "tamed", 2, 300, 400),
            new Quest("w_breed", "Fais naître 25 animaux", "bred", 25, 300, 400),
            new Quest("w_herb", "Ajoute 6 plantes à ton herbier", "herb", 6, 300, 400));

    static Quest find(List<Quest> l, String id) { for (Quest q : l) if (q.id().equals(id)) return q; return null; }

    static Quest findQ(String key, String id) {
        Quest q = find(key.equals("dq") ? DAILY : WEEKLY, id);
        return q != null ? q : find(key.equals("dq") ? WILD_D : WILD_W, id);
    }

    static long today() { return LocalDate.now(ZoneId.of("Europe/Paris")).toEpochDay(); }
    static long thisWeek() { LocalDate n = LocalDate.now(ZoneId.of("Europe/Paris")); return n.get(IsoFields.WEEK_BASED_YEAR) * 100L + n.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR); }

    /** tire 3 quetes au hasard (memes pour tout le monde le meme jour) */
    static ListTag roll(ServerPlayer p, PlayerData d, List<Quest> pool, long seed) {
        List<Quest> l = new ArrayList<>(pool);
        Collections.shuffle(l, new Random(seed * 31 + pool.size()));
        List<Quest> wild = new ArrayList<>(pool == DAILY ? WILD_D : WILD_W);
        Collections.shuffle(wild, new Random(seed * 17 + 5));
        l = new ArrayList<>(l.subList(0, 3));
        l.add(wild.get(0));
        ListTag out = new ListTag();
        for (int i = 0; i < l.size(); i++) {
            CompoundTag q = new CompoundTag();
            q.putString("id", l.get(i).id());
            q.putLong("base", stat(p, d, l.get(i).stat()));
            q.putBoolean("done", false);
            out.add(q);
        }
        return out;
    }

    // ------------------------------------------------------------------ succes (~100)
    public record Ach(String id, String name, String desc, String stat, long need, int coins, String reward) {}
    public static final List<Ach> ACH = new ArrayList<>();

    static void tier(String base, String stat, String what, String[] names, long[] needs, int[] coins, String[] rewards) {
        for (int i = 0; i < needs.length; i++)
            ACH.add(new Ach(base + "_" + needs[i], names[i], (needs[i] == 1 ? String.format(what, "1").replaceFirst("s\\b", "").replace("1 quête ", "1 quête ") : String.format(what, fmt(needs[i]))), stat, needs[i], coins[i], rewards == null ? null : rewards[i]));
    }

    static String fmt(long n) { return String.format(Locale.FRANCE, "%,d", n).replace(' ', ' ').replace(' ', ' '); }

    static {
        tier("kills", "kills", "Tuer %s monstres", new String[]{"Premier sang", "Chasseur", "Traqueur", "Exterminateur", "Fléau des monstres", "Massacre", "Légende du combat"},
                new long[]{10, 50, 100, 250, 500, 1000, 2500}, new int[]{30, 60, 100, 150, 250, 400, 800}, new String[]{null, null, null, null, "title:fleau", null, "wp:b:12"});
        tier("mined", "mined", "Miner %s blocs", new String[]{"Coup de pioche", "Mineur", "Foreur", "Tunnelier", "Taupe humaine", "Dévoreur de montagnes"},
                new long[]{100, 1000, 5000, 10000, 25000, 50000}, new int[]{30, 80, 150, 250, 400, 800}, new String[]{null, null, null, "deco", null, "title:taupe"});
        tier("play", "play", "Jouer %s minutes", new String[]{"Bienvenue", "Habitué", "Accro", "Pilier du serveur", "Inséparable", "Jamais déconnecté"},
                new long[]{60, 300, 600, 1200, 3000, 6000}, new int[]{30, 80, 150, 250, 400, 800}, new String[]{null, null, "deco", null, "skin:skin_phone_saison", "title:pilier"});
        tier("level", "level", "Atteindre le niveau %s", new String[]{"Ça monte", "Confirmé", "Expert", "Maître", "Grand maître", "Élite", "Titan", "Divin"},
                new long[]{5, 10, 20, 30, 40, 50, 75, 100}, new int[]{50, 100, 200, 300, 400, 500, 800, 1500}, new String[]{null, null, "deco", null, "wp:b:11", null, null, "skin:skin_phone_diamant"});
        tier("earned", "earned", "Gagner %s pièces au total", new String[]{"Tirelire", "Économe", "Aisé", "Riche", "Millionnaire du serveur", "Crésus"},
                new long[]{1000, 5000, 10000, 25000, 50000, 100000}, new int[]{50, 100, 200, 300, 500, 1000}, new String[]{null, null, null, "skin:skin_pc_saison", null, "title:cresus"});
        tier("msgs", "msgs", "Envoyer %s messages", new String[]{"Premier mot", "Sociable", "Bavard", "Pipelette", "Porte-parole"},
                new long[]{1, 10, 50, 100, 500}, new int[]{20, 40, 80, 120, 300}, new String[]{null, null, null, "deco", null});
        tier("evpts", "evpts", "Gagner %s points d'event", new String[]{"Participant", "Compétiteur", "Champion d'île", "Gladiateur", "Maître des îles"},
                new long[]{1, 10, 50, 100, 250}, new int[]{30, 100, 250, 400, 800}, new String[]{null, null, "wp:b:10", "title:gladiateur", "skin:skin_tablet_saison"});
        tier("biomes", "biomes", "Découvrir %s biomes", new String[]{"Curieux", "Voyageur", "Cartographe", "Arpenteur", "Tour du monde"},
                new long[]{3, 10, 20, 35, 50}, new int[]{40, 100, 200, 350, 600}, new String[]{null, null, "deco", null, "wp:b:13"});
        tier("structs", "structs", "Découvrir %s structures", new String[]{"Fouineur", "Archéologue", "Chasseur de ruines", "Indiana"},
                new long[]{1, 10, 25, 50}, new int[]{40, 120, 250, 500}, new String[]{null, null, null, "title:indiana"});
        tier("explo", "explo", "Gagner %s Explo coins", new String[]{"Baroudeur en herbe", "Routard", "Aventurier aguerri", "Explorateur légendaire"},
                new long[]{100, 500, 1000, 5000}, new int[]{40, 120, 250, 600}, null);
        tier("nature", "nature", "Gagner %s Nature coins", new String[]{"Main verte", "Botaniste", "Naturaliste", "Gardien de la nature"},
                new long[]{100, 500, 1000, 5000}, new int[]{40, 120, 250, 600}, new String[]{null, null, "deco", "wp:b:14"});
        // v9 : arbres de competences, peche, tisanes, contrats
        tier("skill_explo", "skill_explo", "Débloquer %s compétences Explo", new String[]{"Apprenti aventurier", "Maître des sentiers"},
                new long[]{10, 19}, new int[]{200, 800}, new String[]{null, "deco"});
        tier("skill_nature", "skill_nature", "Débloquer %s compétences Nature", new String[]{"Apprenti druide", "Âme de la forêt"},
                new long[]{8, 15}, new int[]{200, 800}, new String[]{null, "deco"});
        tier("fish", "fish", "Pêcher %s espèces de poissons", new String[]{"Pêcheur du dimanche", "Pêcheur confirmé", "Maître pêcheur"},
                new long[]{10, 25, 40}, new int[]{60, 250, 800}, null);
        tier("tisanes", "tisanes", "Boire %s tisanes différentes", new String[]{"Goûteur", "Herboriste accompli"},
                new long[]{3, 6}, new int[]{80, 300}, null);
        tier("contracts", "contracts", "Réussir %s contrats d'explorateur", new String[]{"Coursier", "Baroudeur", "Explorateur d'élite"},
                new long[]{10, 50, 200}, new int[]{100, 400, 1200}, null);
        // v7 : exploration et nature
        tier("km", "km", "Parcourir %s km à pied ou à cheval", new String[]{"Promeneur", "Randonneur", "Marcheur infatigable", "Globe-trotteur"},
                new long[]{5, 25, 100, 250}, new int[]{40, 120, 300, 600}, new String[]{null, null, "deco", null});
        tier("beacons", "beacons", "Trouver %s balises cachées", new String[]{"Détecteur", "Chercheur de signaux", "Traqueur de balises", "Radar humain"},
                new long[]{1, 10, 50, 100}, new int[]{30, 150, 400, 1000}, null);
        tier("dest", "dest", "Atteindre %s destinations du jour", new String[]{"Premier voyage", "Voyageur régulier", "Grand voyageur"},
                new long[]{1, 10, 30}, new int[]{40, 200, 500}, new String[]{null, "deco", null});
        tier("dims", "dims", "Visiter %s dimensions", new String[]{"Ailleurs", "Passe-mondes", "Voyageur des dimensions"},
                new long[]{2, 3, 5}, new int[]{60, 150, 400}, null);
        tier("species", "species", "Rencontrer %s espèces d'animaux", new String[]{"Observateur", "Zoologue", "Encyclopédie vivante"},
                new long[]{5, 15, 30}, new int[]{40, 150, 400}, null);
        tier("bred", "bred", "Faire naître %s animaux", new String[]{"Éleveur débutant", "Fermier", "Grand éleveur"},
                new long[]{10, 100, 500}, new int[]{40, 150, 400}, new String[]{null, "deco", null});
        tier("tamed", "tamed", "Apprivoiser %s animaux", new String[]{"Ami des bêtes", "Dresseur", "Chuchoteur"},
                new long[]{1, 5, 20}, new int[]{40, 150, 400}, null);
        tier("herb", "herb", "Avoir %s plantes dans l'herbier", new String[]{"Cueilleur", "Herboriste", "Botaniste en chef"},
                new long[]{5, 20, 50}, new int[]{40, 150, 400}, null);
        tier("quests", "quests", "Terminer %s quêtes", new String[]{"Aidant", "Débrouillard", "Infatigable", "Chasseur de quêtes", "Héros du quotidien"},
                new long[]{1, 10, 25, 50, 100}, new int[]{20, 100, 200, 400, 800}, new String[]{null, null, "deco", null, "title:heros_quotidien"});
        tier("tier", "tier", "Atteindre le palier %s du passe", new String[]{"Saison lancée", "Saison bien partie", "À mi-chemin", "Presque au bout", "Saison terminée"},
                new long[]{5, 10, 25, 40, 50}, new int[]{50, 100, 250, 400, 1000}, null);
        tier("titles", "titles", "Posséder %s titres", new String[]{"Collectionneur", "Grand collectionneur"},
                new long[]{5, 10}, new int[]{100, 300}, null);
        ACH.add(new Ach("isle_1", "Touriste des îles", "Aller sur une île d'event", "isle", 1, 50, null));
        ACH.add(new Ach("tuto_done", "Diplômé", "Finir les quêtes du tutoriel", "tuto", 1, 150, "deco"));
    }

    // ------------------------------------------------------------------ passe de saison
    public static final int TIERS = 50, SXP_PER_TIER = 400;
    /** fin de la saison : 17/01/2027 */
    public static final long SEASON_END = LocalDate.of(2027, 1, 17).toEpochDay();

    public static String tierReward(int t) {
        if (t % 10 == 0) return switch (t) {
            case 10 -> "skin:skin_phone_saison";
            case 20 -> "wp:b:10";
            case 30 -> "title:saison1";
            case 40 -> "skin:skin_pc_saison";
            default -> "skin:skin_phone_diamant";
        };
        if (t % 5 == 0) return t == 25 ? "wp:b:11" : t == 45 ? "title:legende_saison" : "deco";
        return "coins:" + (100 + t * 6);
    }

    static String rewardName(String r) {
        if (r == null) return "";
        if (r.startsWith("coins:")) return r.substring(6) + " pièces";
        if (r.startsWith("skin:")) { var s = rebirth.plus.Styles.SKINS.get(r.substring(5)); return s == null ? "Coque" : s.name(); }
        if (r.startsWith("wp:")) {
            try { return "Fond « " + rebirth.plus.Styles.BUILTIN[Integer.parseInt(r.substring(5))] + " »"; } catch (Exception e) { return "Fond d'écran"; }
        }
        if (r.startsWith("title:")) { var t = rebirth.plus.Catalog.TITLES.get(r.substring(6)); return "Titre « " + (t == null ? "?" : t.name()) + " »"; }
        if (r.equals("deco")) return "Objet de déco rare";
        return r;
    }

    // ------------------------------------------------------------------ recompenses
    static final String[] DECO = {"supplementaries:globe", "supplementaries:hourglass", "supplementaries:statue", "supplementaries:bellows",
            "supplementaries:clock_block", "supplementaries:candle_holder_gold", "minecraft:decorated_pot", "minecraft:jukebox", "minecraft:end_rod", "minecraft:sea_lantern"};

    static void give(ServerPlayer p, PlayerData d, String r) {
        if (r == null) return;
        if (r.startsWith("coins:")) Logic.addCoins(p, Long.parseLong(r.substring(6)), "Passe de saison");
        else if (r.startsWith("skin:") || r.startsWith("wp:")) d.owned.add(r.startsWith("wp:") ? r : r.substring(5));
        else if (r.startsWith("title:")) d.titles.add(r.substring(6));
        else if (r.equals("deco")) {
            String id = DECO[p.getRandom().nextInt(DECO.length)];
            var it = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation(id));
            ItemStack s = new ItemStack(it == null || it == Items.AIR ? Items.SEA_LANTERN : it);
            if (!p.getInventory().add(s)) p.drop(s, false);
        }
    }

    // ------------------------------------------------------------------ verification (toutes les 5 s et apres les actions)
    public static void check(ServerPlayer p) {
        PlayerData d = Logic.pd(p);
        CompoundTag v = d.v7;
        boolean changed = false;
        // tutoriel
        int step = v.getInt("tuto");
        if (step < TUTO.size()) {
            Quest q = TUTO.get(step);
            long need = q.stat().startsWith("app:") || q.stat().equals("isle") || q.stat().equals("level") ? q.need() : v.getLong("tutoB") + q.need();
            if (stat(p, d, q.stat()) >= need) {
                done(p, d, q, "Tutoriel " + (step + 1) + "/" + TUTO.size());
                v.putInt("tuto", step + 1);
                if (step + 1 < TUTO.size()) v.putLong("tutoB", stat(p, d, TUTO.get(step + 1).stat()));
                else unlock(p, d, "tuto_done");
                changed = true;
            }
        }
        // quetes du jour et de la semaine
        long day = today(), week = thisWeek();
        if (v.getLong("day") != day) { v.putLong("day", day); v.put("dq", roll(p, d, DAILY, day)); changed = true; }
        if (v.getLong("week") != week) { v.putLong("week", week); v.put("wq", roll(p, d, WEEKLY, week)); changed = true; }
        for (String key : new String[]{"dq", "wq"}) {
            ListTag l = v.getList(key, Tag.TAG_COMPOUND);
            for (Tag t : l) {
                CompoundTag q = (CompoundTag) t;
                if (q.getBoolean("done")) continue;
                Quest def = findQ(key, q.getString("id"));
                if (def == null) continue;
                if (stat(p, d, def.stat()) - q.getLong("base") >= def.need()) {
                    q.putBoolean("done", true);
                    done(p, d, def, key.equals("dq") ? "Quête du jour" : "Quête de la semaine");
                    changed = true;
                }
            }
        }
        // succes
        for (Ach a : ACH) {
            if (a.stat().equals("tuto")) continue;
            if (!has(v, a.id()) && stat(p, d, a.stat()) >= a.need()) { unlock(p, d, a.id()); changed = true; }
        }
        // passe de saison
        int tier = v.getInt("tier");
        while (tier < TIERS && v.getLong("sxp") >= (long) (tier + 1) * SXP_PER_TIER) {
            tier++;
            v.putInt("tier", tier);
            String r = tierReward(tier);
            give(p, d, r);
            Logic.notify(p, "toast", "Passe de saison : palier " + tier, rewardName(r), 0xFFC69BFF, "★");
            changed = true;
        }
        if (changed) { Logic.dirty(); Logic.syncMe(p); sync(p); }
    }

    static boolean has(CompoundTag v, String id) { for (Tag t : v.getList("ach", Tag.TAG_STRING)) if (t.getAsString().equals(id)) return true; return false; }

    static void unlock(ServerPlayer p, PlayerData d, String id) {
        CompoundTag v = d.v7;
        if (has(v, id)) return;
        Ach a = null;
        for (Ach x : ACH) if (x.id().equals(id)) a = x;
        if (a == null) return;
        ListTag l = v.getList("ach", Tag.TAG_STRING);
        l.add(StringTag.valueOf(id));
        v.put("ach", l);
        if (a.coins() > 0) Logic.addCoins(p, a.coins(), "Succès : " + a.name());
        give(p, d, a.reward());
        addSxp(d, 60);
        Logic.notify(p, "big", "Succès débloqué : " + a.name(), a.desc() + (a.reward() != null ? "  •  " + rewardName(a.reward()) : ""), 0xFFFFD34D, "🏆");
    }

    static void done(ServerPlayer p, PlayerData d, Quest q, String label) {
        d.v7.putInt("qdone", d.v7.getInt("qdone") + 1);
        Logic.addCoins(p, q.coins(), label + " : " + q.text());
        addSxp(d, q.sxp());
        Logic.notify(p, "toast", label + " terminée !", q.text() + "  •  +" + q.coins() + " pièces, +" + q.sxp() + " XP de saison", 0xFF5BE37D, "✔");
    }

    public static void addSxp(PlayerData d, long n) {
        if (LocalDate.now(ZoneId.of("Europe/Paris")).toEpochDay() > SEASON_END) return;
        d.v7.putLong("sxp", d.v7.getLong("sxp") + n);
    }

    /** chaque minute de jeu : +1 XP de saison (appele par Events) */
    public static void minute(ServerPlayer p) {
        PlayerData d = Logic.pd(p);
        addSxp(d, 1);
        // v7 : courbe du solde pour la Banque (un point toutes les 10 min, 24 h)
        int m = d.v7.getInt("bhm") + 1;
        d.v7.putInt("bhm", m);
        if (m % 10 == 1) {
            long[] old = d.v7.getLongArray("bh");
            int n = Math.min(old.length, 143);
            long[] nw = new long[n + 1];
            System.arraycopy(old, old.length - n, nw, 0, n);
            nw[n] = d.coins;
            d.v7.putLongArray("bh", nw);
        }
    }

    // ------------------------------------------------------------------ envoi au telephone
    public static void sync(ServerPlayer p) {
        PlayerData d = Logic.pd(p);
        CompoundTag v = d.v7, t = new CompoundTag();
        int step = v.getInt("tuto");
        if (step < TUTO.size()) {
            Quest q = TUTO.get(step);
            long base = q.stat().startsWith("app:") || q.stat().equals("isle") || q.stat().equals("level") ? 0 : v.getLong("tutoB");
            t.put("tuto", qtag(q, stat(p, d, q.stat()) - base, false));
            t.putInt("tutoStep", step); t.putInt("tutoN", TUTO.size());
        }
        for (String key : new String[]{"dq", "wq"}) {
            ListTag out = new ListTag();
            for (Tag x : v.getList(key, Tag.TAG_COMPOUND)) {
                CompoundTag q = (CompoundTag) x;
                Quest def = findQ(key, q.getString("id"));
                if (def != null) out.add(qtag(def, stat(p, d, def.stat()) - q.getLong("base"), q.getBoolean("done")));
            }
            t.put(key, out);
        }
        ListTag al = new ListTag();
        for (Ach a : ACH) {
            CompoundTag c = new CompoundTag();
            c.putString("n", a.name()); c.putString("d", a.desc());
            boolean got = has(v, a.id());
            c.putBoolean("ok", got);
            c.putLong("p", a.stat().equals("tuto") ? (got ? 1 : 0) : Math.min(a.need(), stat(p, d, a.stat())));
            c.putLong("need", a.need());
            c.putString("r", (a.coins() > 0 ? a.coins() + " pièces" : "") + (a.reward() != null ? " + " + rewardName(a.reward()) : ""));
            al.add(c);
        }
        t.put("ach", al);
        t.putLong("sxp", v.getLong("sxp"));
        t.putInt("tier", v.getInt("tier"));
        t.putInt("tiers", TIERS); t.putInt("per", SXP_PER_TIER);
        long left = SEASON_END - LocalDate.now(ZoneId.of("Europe/Paris")).toEpochDay();
        t.putLong("daysLeft", Math.max(0, left));
        ListTag rw = new ListTag();
        for (int i = 1; i <= TIERS; i++) rw.add(StringTag.valueOf(rewardName(tierReward(i))));
        t.put("rewards", rw);
        Net.to(p, new Net.Sync("goals", t));
    }

    static CompoundTag qtag(Quest q, long prog, boolean done) {
        CompoundTag c = new CompoundTag();
        c.putString("t", q.text()); c.putLong("p", Math.max(0, Math.min(q.need(), prog))); c.putLong("need", q.need());
        c.putInt("coins", q.coins()); c.putInt("sxp", q.sxp()); c.putBoolean("done", done || prog >= q.need());
        return c;
    }

    // ------------------------------------------------------------------ accueil + /manger
    public static void firstLogin(ServerPlayer p) {
        PlayerData d = Logic.pd(p);
        CompoundTag v = d.v7;
        if (v.getBoolean("welcomed")) return;
        v.putBoolean("welcomed", true);
        ItemStack[] kit = {new ItemStack(Items.BREAD, 16), new ItemStack(Items.STONE_SWORD), new ItemStack(Items.STONE_PICKAXE),
                new ItemStack(Items.STONE_AXE), new ItemStack(Items.STONE_SHOVEL), new ItemStack(Items.WHITE_BED), new ItemStack(Items.TORCH, 16)};
        for (ItemStack s : kit) if (!p.getInventory().add(s)) p.drop(s, false);
        Logic.addCoins(p, 200, "Cadeau de bienvenue");
        v.putInt("tuto", 0);
        v.putLong("tutoB", 0);
        Logic.dirty();
        Net.to(p, new Net.Sync("cine", new CompoundTag()));
        Logic.notify(p, "big", "Bienvenue sur REBIRTH !", "Kit de départ + 200 pièces. Suis les quêtes du tutoriel (appli Objectifs).", 0xFFB98CFF, "★");
    }

    public static final long BREAD_COOLDOWN = 3_600_000L;

    public static int manger(ServerPlayer p) {
        if (Logic.data().settings.getBoolean("manger_off")) {
            p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§c/manger est désactivé par l'admin pour le moment."));
            return 0;
        }
        PlayerData d = Logic.pd(p);
        long now = System.currentTimeMillis(), last = d.v7.getLong("bread");
        if (now - last < BREAD_COOLDOWN) {
            long min = (BREAD_COOLDOWN - (now - last)) / 60000 + 1;
            p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§eTon prochain pain arrive dans " + min + " min."));
            return 0;
        }
        d.v7.putLong("bread", now);
        Logic.dirty();
        ItemStack s = new ItemStack(Items.BREAD, 64);
        if (!p.getInventory().add(s)) p.drop(s, false);
        p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§aBon appétit ! +64 pains (de nouveau dans 1 h)."));
        return 1;
    }
}
