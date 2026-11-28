package rebirth.tech.test;

import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import rebirth.plus.data.PlayerData;
import rebirth.plus.server.Actions;
import rebirth.plus.server.Logic;
import rebirth.plus.server.Wallet;
import rebirth.plus.server.ExploContracts;
import rebirth.plus.server.ev.EvManager;
import rebirth.plus.server.ev.Game;
import rebirth.plus.skill.SkillTree;
import rebirth.plus.skill.Skills;
import rebirth.plus.skill.Bound;
import rebirth.plus.wild.ExploGear;
import rebirth.plus.wild.Tisanes;
import rebirth.tech.RebirthTech;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Tests du rework Explo / Nature (REBIRTH+ v9). */
@GameTestHolder(RebirthTech.MODID)
@PrefixGameTestTemplate(false)
public class WildTests {
    /** faux joueur avec un UUID fixe par nom ; donnees REBIRTH+ remises a zero */
    static ServerPlayer player(GameTestHelper h, String name) {
        UUID id = UUID.nameUUIDFromBytes(("wildtest:" + name).getBytes(StandardCharsets.UTF_8));
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(id, name));
        p.setPos(h.getLevel().getSharedSpawnPos().getX(), 80, h.getLevel().getSharedSpawnPos().getZ());
        rebirth.plus.server.Logic.data().players.remove(id);
        return p;
    }

    static void check(GameTestHelper h, boolean ok, String msg) {
        if (!ok) h.fail(msg);
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void wildSmoke(GameTestHelper h) {
        check(h, ModList.get().isLoaded("rebirthplus"), "REBIRTH+ absent");
        h.succeed();
    }

    // ================================================================== Task 1 : moteur d'arbres
    static PlayerData pd(ServerPlayer p) { return Logic.pd(p); }

    /** inscrit le joueur a une partie en cours (ou l'en retire) */
    static void inEvent(ServerPlayer p, boolean on) {
        Game g = EvManager.GAMES.get(0);
        if (on) { g.in.add(p.getUUID()); g.state = Game.State.RUNNING; }
        else { g.in.remove(p.getUUID()); g.state = Game.State.IDLE; }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void buyRootFree(GameTestHelper h) {
        ServerPlayer p = player(h, "T1a");
        long before = Wallet.get(p, "explo");
        check(h, Skills.buy(p, "explo", "vagabond") == null, "racine refusee");
        check(h, Skills.has(p, "explo", "vagabond"), "racine non debloquee");
        check(h, Wallet.get(p, "explo") == before, "racine payante");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void buyNeedsPrereq(GameTestHelper h) {
        ServerPlayer p = player(h, "T1b");
        pd(p).explo = 100000;
        Skills.buy(p, "explo", "vagabond");
        check(h, "Prérequis manquant".equals(Skills.buy(p, "explo", "planeur")), "planeur sans bottes accepte");
        check(h, !Skills.has(p, "explo", "planeur"), "planeur debloque");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void buyNeedsCoins(GameTestHelper h) {
        ServerPlayer p = player(h, "T1c");
        pd(p).explo = 0;
        Skills.buy(p, "explo", "vagabond");
        check(h, "Pas assez de coins".equals(Skills.buy(p, "explo", "pas_leger")), "achat sans coins");
        check(h, pd(p).explo == 0 && !Skills.has(p, "explo", "pas_leger"), "etat modifie");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void buyTwiceChargesOnce(GameTestHelper h) {
        ServerPlayer p = player(h, "T1d");
        pd(p).nature = 10000;
        Skills.buy(p, "nature", "apprenti");
        int cost = SkillTree.of("nature").get("oeil_pecheur").cost();
        CompoundTag a = new CompoundTag();
        a.putString("tree", "nature"); a.putString("id", "oeil_pecheur");
        Actions.handle(p, "skill_buy", a);
        Actions.handle(p, "skill_buy", a.copy());
        check(h, pd(p).nature == 10000 - cost, "debit " + (10000 - pd(p).nature) + " au lieu de " + cost);
        int n = 0;
        for (Tag t : pd(p).v7.getCompound("skills").getList("nature", Tag.TAG_STRING)) if (t.getAsString().equals("oeil_pecheur")) n++;
        check(h, n == 1, "noeud present " + n + " fois");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void oldSaveLoads(GameTestHelper h) {
        ServerPlayer p = player(h, "T1e");
        PlayerData d0 = pd(p);
        d0.explo = 50;
        d0.v7.remove("skills");
        PlayerData d = PlayerData.load(d0.save());
        check(h, d.explo == 50, "coins perdus");
        check(h, !Skills.has(d, "explo", "vagabond") && !Skills.has(d, "nature", "apprenti"), "noeuds fantomes");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void skillsInactiveDuringEvent(GameTestHelper h) {
        ServerPlayer p = player(h, "T1f");
        pd(p).explo = 100000;
        Skills.buy(p, "explo", "vagabond");
        Skills.buy(p, "explo", "pas_leger");
        check(h, Skills.on(p, "explo", "pas_leger"), "pouvoir inactif hors event");
        inEvent(p, true);
        boolean during = Skills.on(p, "explo", "pas_leger");
        inEvent(p, false);
        check(h, !during, "pouvoir actif pendant l'event");
        check(h, Skills.on(p, "explo", "pas_leger"), "pouvoir pas revenu apres l'event");
        h.succeed();
    }

    // ================================================================== Task 3 : pouvoirs passifs
    static ServerPlayer withSkills(GameTestHelper h, String name, String tree, String... ids) {
        ServerPlayer p = player(h, name);
        if (tree.equals("explo")) pd(p).explo = 1_000_000; else pd(p).nature = 1_000_000;
        for (String id : ids) Skills.buy(p, tree, id);
        return p;
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void fallReduced(GameTestHelper h) {
        ServerPlayer p = withSkills(h, "T3a", "explo", "vagabond", "pas_leger");
        float f = rebirth.plus.skill.Powers.fall(p, 20f);
        check(h, Math.abs(f - 14f) < 0.01f, "chute 20 -> " + f + " au lieu de 14");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void goatFoot(GameTestHelper h) {
        ServerPlayer p = withSkills(h, "T3b", "explo", "vagabond", "pas_leger", "oeil_nuit", "pied_chevre");
        check(h, rebirth.plus.skill.Powers.fall(p, 7f) == 0f, "chute de 7 blocs encore blessante");
        check(h, rebirth.plus.skill.Powers.fall(p, 10f) > 0f, "chute de 10 blocs sans degats");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void noPowerInEvent(GameTestHelper h) {
        ServerPlayer p = withSkills(h, "T3c", "explo", "vagabond", "pas_leger", "oeil_nuit", "pied_chevre");
        inEvent(p, true);
        float a = rebirth.plus.skill.Powers.fall(p, 20f), b = rebirth.plus.skill.Powers.fall(p, 7f);
        inEvent(p, false);
        check(h, a == 20f && b == 7f, "pouvoirs actifs pendant l'event : " + a + " / " + b);
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void horseBonusRemoved(GameTestHelper h) {
        ServerPlayer p = withSkills(h, "T3d", "explo", "vagabond", "cavalier");
        net.minecraft.world.entity.animal.horse.Horse horse = h.spawn(net.minecraft.world.entity.EntityType.HORSE, new net.minecraft.core.BlockPos(1, 2, 1));
        horse.tameWithName(p);
        p.startRiding(horse, true);
        var speed = horse.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        rebirth.plus.skill.Powers.second(p);
        boolean on = speed.getModifier(rebirth.plus.skill.Powers.MOUNT_SPEED) != null;
        inEvent(p, true);
        rebirth.plus.skill.Powers.second(p);
        boolean during = speed.getModifier(rebirth.plus.skill.Powers.MOUNT_SPEED) != null;
        inEvent(p, false);
        p.stopRiding();
        check(h, on, "bonus de monture absent");
        check(h, !during, "bonus de monture garde pendant l'event");
        h.succeed();
    }

    // ================================================================== Task 4 : contrats d'explorateur
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void contractsFill(GameTestHelper h) {
        ServerPlayer p = withSkills(h, "T4a", "explo", "vagabond");
        ExploContracts.fill(p);
        var l = ExploContracts.list(p);
        check(h, l.size() == 3, l.size() + " contrats au lieu de 3");
        check(h, l.stream().map(ExploContracts.C::kind).distinct().count() == 3, "types en double");
        Skills.buy(p, "explo", "contrat4");
        ExploContracts.fill(p);
        check(h, ExploContracts.list(p).size() == 4, "pas de 4e contrat");
        ServerPlayer q = player(h, "T4a2");
        ExploContracts.fill(q);
        check(h, ExploContracts.list(q).isEmpty(), "contrats sans Vagabond");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void contractComplete(GameTestHelper h) {
        ServerPlayer p = withSkills(h, "T4b", "explo", "vagabond");
        ExploContracts.fill(p);
        ExploContracts.put(p, 0, new ExploContracts.C("walk_km", "", 1000, 0, 50));
        long coins = pd(p).explo;
        int xp = pd(p).xp, lvl = pd(p).level;
        ExploContracts.progress(p, "walk_km", "", 1000);
        check(h, pd(p).explo == coins + 50, "recompense " + (pd(p).explo - coins) + " au lieu de 50");
        check(h, pd(p).xp != xp || pd(p).level != lvl, "pas d'XP");
        var c = ExploContracts.list(p).get(0);
        check(h, c.have() == 0, "contrat pas remplace");
        check(h, ExploContracts.done(p) == 1, "compteur de contrats");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void rerollOncePerDay(GameTestHelper h) {
        ServerPlayer p = withSkills(h, "T4c", "explo", "vagabond");
        ExploContracts.fill(p);
        check(h, ExploContracts.reroll(p, 0) == null, "1er changement refuse");
        check(h, ExploContracts.reroll(p, 1) != null, "2e changement accepte le meme jour");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void eliteMult(GameTestHelper h) {
        ServerPlayer p = withSkills(h, "T4d", "explo", "vagabond", "contrat4");
        check(h, ExploContracts.reward(p, 100) == 100, "bonus sans elite");
        Skills.buy(p, "explo", "contrats_elite");
        check(h, ExploContracts.reward(p, 100) == 150, "elite != x1,5");
        h.succeed();
    }

    // ================================================================== Task 5 : equipement Explo, objets lies
    static net.minecraft.world.item.ItemStack findBound(ServerPlayer p, String node) {
        for (var st : p.getInventory().items) if (Bound.isBound(st) && node.equals(st.getTag().getString("rb_node"))) return st;
        return net.minecraft.world.item.ItemStack.EMPTY;
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void boundItemRules(GameTestHelper h) {
        ServerPlayer a = withSkills(h, "T5a", "explo", "vagabond", "grappin");
        ServerPlayer b = player(h, "T5b");
        var st = findBound(a, "grappin");
        check(h, !st.isEmpty() && st.is(rebirth.plus.RebirthPlus.GRAPPLE.get()), "grappin pas donne a l'achat");
        check(h, Bound.canUse(a, st) && !Bound.canUse(b, st), "grappin utilisable par un autre joueur");
        int slot = a.getInventory().items.indexOf(st);
        int before = rebirth.plus.server.Market.listings().size();
        CompoundTag sell = new CompoundTag(); sell.putInt("inv", slot); sell.putLong("price", 10);
        Actions.handle(a, "mk_sell", sell);
        check(h, rebirth.plus.server.Market.listings().size() == before, "objet lie mis en vente");
        check(h, Bound.recover(a, "grappin") != null, "recuperer alors qu'il est dans l'inventaire");
        a.getInventory().removeItem(st);
        check(h, Bound.recover(a, "grappin") == null, "recuperer refuse apres perte");
        check(h, !findBound(a, "grappin").isEmpty(), "pas redonne");
        a.getInventory().removeItem(findBound(a, "grappin"));
        check(h, Bound.recover(a, "grappin") != null, "2e recuperation dans l'heure acceptee");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void backpackMissingMod(GameTestHelper h) {
        if (ModList.get().isLoaded("sophisticatedbackpacks")) { h.succeed(); return; }
        ServerPlayer p = withSkills(h, "T5c", "explo", "vagabond", "boussole");
        long coins = pd(p).explo;
        check(h, Skills.unavailable("explo", "sac"), "sac disponible sans le mod");
        check(h, "Indisponible".equals(Skills.buy(p, "explo", "sac")), "achat du sac sans le mod");
        check(h, pd(p).explo == coins, "coins debites");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void bootsOffWithTechGear(GameTestHelper h) {
        ServerPlayer p = withSkills(h, "T5d", "explo", "vagabond", "pas_leger", "bottes");
        var boots = findBound(p, "bottes");
        check(h, !boots.isEmpty(), "bottes pas donnees");
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, boots.copy());
        var speed = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        rebirth.plus.skill.Powers.second(p);
        boolean on = speed.getModifier(ExploGear.BOOTS_SPEED) != null;
        var techItem = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValues().stream()
                .filter(i -> net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(i).getNamespace().equals("rebirthtech")).findFirst().orElseThrow();
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(techItem));
        rebirth.plus.skill.Powers.second(p);
        boolean withTech = speed.getModifier(ExploGear.BOOTS_SPEED) != null;
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.item.ItemStack.EMPTY);
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, net.minecraft.world.item.ItemStack.EMPTY);
        rebirth.plus.skill.Powers.second(p);
        check(h, on, "bottes sans bonus de vitesse");
        check(h, !withTech, "bottes cumulees avec l'equipement TECH");
        check(h, speed.getModifier(ExploGear.BOOTS_SPEED) == null, "bonus garde sans les bottes");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void grappleCooldown(GameTestHelper h) {
        ServerPlayer p = withSkills(h, "T5e", "explo", "vagabond", "grappin");
        var target = p.position().add(0, 0, 10);
        check(h, ExploGear.pull(p, target), "1er grappin refuse");
        check(h, !ExploGear.pull(p, target), "grappin sans recharge");
        ServerPlayer q = withSkills(h, "T5f", "explo", "vagabond", "grappin");
        check(h, !ExploGear.pull(q, q.position().add(0, 0, 40)), "grappin au-dela de 30 blocs");
        h.succeed();
    }

    // ================================================================== Task 6 : herbes rares, tisanes
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void cauldronBrews(GameTestHelper h) {
        ServerPlayer p = withSkills(h, "T6a", "nature", "apprenti", "herbes", "tisanes1");
        var t = Tisanes.brew(p, "sauge_desert");
        check(h, !t.isEmpty(), "pas de tisane de sauge");
        Tisanes.drink(p, t);
        var e = p.getEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE);
        check(h, e != null && e.getDuration() >= 5 * 60 * 20 - 40, "resistance au feu absente ou trop courte");
        ServerPlayer q = player(h, "T6a2");
        check(h, Tisanes.brew(q, "sauge_desert").isEmpty(), "tisane sans l'arbre");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void tisaneLocked(GameTestHelper h) {
        ServerPlayer p = withSkills(h, "T6b", "nature", "apprenti", "herbes", "tisanes1");
        check(h, Tisanes.brew(p, "lys_lune").isEmpty(), "recette niveau II sans Tisanes II");
        Skills.buy(p, "nature", "tisanes2");
        var t = Tisanes.brew(p, "lys_lune");
        check(h, !t.isEmpty(), "recette niveau II refusee avec Tisanes II");
        Tisanes.drink(p, t);
        var e = p.getEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION);
        check(h, e != null && e.getDuration() >= 10 * 60 * 20 - 40, "duree x2 absente");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void tisaneClearedOnJoin(GameTestHelper h) {
        ServerPlayer p = withSkills(h, "T6c", "nature", "apprenti", "herbes", "tisanes1");
        Tisanes.drink(p, Tisanes.brew(p, "sauge_desert"));
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 600));
        inEvent(p, true);
        rebirth.plus.skill.Powers.second(p);
        boolean fire = p.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE), regen = p.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION);
        inEvent(p, false);
        check(h, !fire, "tisane gardee pendant l'event");
        check(h, regen, "effet normal retire");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void herbsInHerbier(GameTestHelper h) {
        ServerPlayer p = player(h, "T6d");
        check(h, Tisanes.HERBS.size() == 6, Tisanes.HERBS.size() + " herbes au lieu de 6");
        var rel = new net.minecraft.core.BlockPos(1, 2, 1);
        h.setBlock(rel.below(), net.minecraft.world.level.block.Blocks.GRASS_BLOCK);
        var b = rebirth.plus.RebirthPlus.HERB_BLOCKS.get("menthe_glaces").get();
        h.setBlock(rel, b);
        rebirth.plus.server.Nature.herb(p, h.absolutePos(rel), h.getBlockState(rel));
        boolean found = false;
        for (Tag t : pd(p).naturalist.getList("herb", Tag.TAG_STRING)) if (t.getAsString().endsWith("herb_menthe_glaces")) found = true;
        check(h, found, "herbe rare pas dans l'herbier");
        h.succeed();
    }

    // ================================================================== Task 7 : 40 poissons
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void fishCount(GameTestHelper h) {
        check(h, rebirth.plus.Wild.FISH.size() >= 40, rebirth.plus.Wild.FISH.size() + " poissons au lieu de 40");
        for (String id : rebirth.plus.Wild.FISH.keySet())
            check(h, rebirth.plus.server.Fishing.item(id) != net.minecraft.world.item.Items.AIR, "objet manquant : " + id);
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void farWatersLocked(GameTestHelper h) {
        ServerPlayer p = withSkills(h, "T7a", "nature", "apprenti", "oeil_pecheur");
        check(h, rebirth.plus.server.Fishing.pick(p, java.util.Set.of("end"), false, false, 0, 0) == null, "poisson de l'End sans Eaux lointaines");
        Skills.buy(p, "nature", "eaux_lointaines");
        var f = rebirth.plus.server.Fishing.pick(p, java.util.Set.of("end"), false, false, 0, 0);
        check(h, f != null && f.where().equals("end"), "pas de poisson de l'End avec Eaux lointaines");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void greenZoneBonus(GameTestHelper h) {
        ServerPlayer p = withSkills(h, "T7b", "nature", "apprenti");
        check(h, rebirth.plus.server.Fishing.zoneBonus(p) == 1f, "bonus sans le noeud");
        Skills.buy(p, "nature", "oeil_pecheur");
        check(h, Math.abs(rebirth.plus.server.Fishing.zoneBonus(p) - 1.1f) < 0.001f, "zone verte pas +10 %");
        h.succeed();
    }

    // ================================================================== Task 8 : recompenses visibles
    static void buyAll(ServerPlayer p, String tree) {
        if (tree.equals("explo")) pd(p).explo = 10_000_000; else pd(p).nature = 10_000_000;
        for (int pass = 0; pass < 6; pass++) for (String id : SkillTree.of(tree).keySet()) Skills.buy(p, tree, id);
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void summitBroadcast(GameTestHelper h) {
        ServerPlayer p = player(h, "T8a");
        Skills.LAST_SUMMIT = null;
        buyAll(p, "nature");
        check(h, Skills.has(p, "nature", "gardien"), "sommet Nature pas atteignable");
        check(h, Skills.LAST_SUMMIT != null && Skills.LAST_SUMMIT.contains("T8a"), "pas d'annonce a tout le serveur");
        check(h, pd(p).titles.contains("gardien_nature"), "titre du sommet pas donne");
        check(h, pd(p).owned.contains("aura_gardien"), "cosmetique du sommet pas donne");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void summitWithoutBackpackMod(GameTestHelper h) {
        if (ModList.get().isLoaded("sophisticatedbackpacks")) { h.succeed(); return; }
        ServerPlayer p = player(h, "T8b");
        buyAll(p, "explo");
        check(h, Skills.has(p, "explo", "maitre"), "sommet Explo bloque par le sac indisponible");
        check(h, pd(p).titles.contains("legende_terres") && pd(p).titles.contains("maitre_explorateur"), "titres Explo pas donnes");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void goalsExist(GameTestHelper h) {
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (var a : rebirth.plus.server.Goals.ACH) ids.add(a.id());
        for (String id : new String[]{"skill_explo_10", "skill_explo_19", "skill_nature_8", "skill_nature_15", "fish_40", "tisanes_6", "contracts_200"})
            check(h, ids.contains(id), "succes manquant : " + id);
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void summitTitleNotSold(GameTestHelper h) {
        java.util.Set<String> excl = java.util.Set.of("legende_terres", "maitre_explorateur", "gardien_nature", "aura_maitre", "aura_gardien", "trail_legende");
        for (var o : rebirth.plus.Wild.OFFERS.values()) check(h, !excl.contains(o.ref()), "recompense de sommet en vente : " + o.ref());
        for (String t : new String[]{"legende_terres", "maitre_explorateur", "gardien_nature"}) check(h, rebirth.plus.Catalog.TITLES.containsKey(t), "titre absent : " + t);
        for (String c : new String[]{"aura_maitre", "aura_gardien", "trail_legende"}) check(h, rebirth.plus.Catalog.COSMETICS.containsKey(c), "cosmetique absent : " + c);
        h.succeed();
    }

    // ================================================================== relecture finale : corrections
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void cauldronObtainable(GameTestHelper h) {
        ServerPlayer p = withSkills(h, "F1", "nature", "apprenti");
        boolean given = false;
        for (var st : p.getInventory().items) if (st.is(rebirth.plus.RebirthPlus.HERBALIST_CAULDRON.get().asItem())) given = true;
        check(h, given, "chaudron pas donne avec Apprenti naturaliste");
        var srv = h.getLevel().getServer();
        check(h, srv.getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation("rebirthplus", "herbalist_cauldron")).isPresent(), "pas de recette du chaudron");
        for (String b : new String[]{"herbalist_cauldron", "herb_menthe_glaces", "herb_racine_braise"})
            check(h, srv.getLootData().getLootTable(new net.minecraft.resources.ResourceLocation("rebirthplus", "blocks/" + b)) != net.minecraft.world.level.storage.loot.LootTable.EMPTY, "pas de butin pour " + b);
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void chestCountedOnce(GameTestHelper h) {
        ServerPlayer p = withSkills(h, "F2", "explo", "vagabond");
        ExploContracts.fill(p);
        ExploContracts.put(p, 0, new ExploContracts.C("chest", "", 3, 0, 45));
        var pos = new net.minecraft.core.BlockPos(10, 64, 10);
        ExploContracts.chestOpened(p, pos);
        ExploContracts.chestOpened(p, pos);
        check(h, ExploContracts.list(p).get(0).have() == 1, "meme coffre compte " + ExploContracts.list(p).get(0).have() + " fois");
        ExploContracts.chestOpened(p, pos.east(5));
        check(h, ExploContracts.list(p).get(0).have() == 2, "2e coffre pas compte");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void noFreeRecover(GameTestHelper h) {
        ServerPlayer p = withSkills(h, "F3", "nature", "apprenti");
        check(h, Bound.recover(p, "apprenti") != null, "chaudron recuperable a volonte");
        check(h, Bound.recover(p, "sac") != null && Bound.recover(p, "sac2") != null, "sacs recuperables");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void tisaneRecordExpires(GameTestHelper h) {
        ServerPlayer p = withSkills(h, "F4", "nature", "apprenti", "herbes", "tisanes1");
        Tisanes.drink(p, Tisanes.brew(p, "menthe_glaces"));
        // la tisane est finie depuis longtemps ; une potion de vitesse normale ne doit pas etre retiree
        pd(p).v7.getCompound("tisfx").putLong("minecraft:speed", 1);
        p.removeEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED);
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 600));
        Tisanes.clear(p);
        check(h, p.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED), "potion normale retiree a cause d'une vieille tisane");
        // une tisane toujours en cours est retiree, meme sans memoire (redemarrage)
        Tisanes.drink(p, Tisanes.brew(p, "sauge_desert"));
        Tisanes.clear(p);
        check(h, !p.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE), "tisane en cours pas retiree");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void gliderKeepsGliding(GameTestHelper h) {
        ServerPlayer p = withSkills(h, "F5", "explo", "vagabond", "pas_leger", "bottes", "planeur");
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, findBound(p, "bottes").copy());
        p.setPos(p.getX(), 200, p.getZ());
        p.setOnGround(false);
        p.setShiftKeyDown(true);
        p.setDeltaMovement(0, -0.5, 0);
        p.fallDistance = 7;
        ExploGear.tick(p);
        boolean first = p.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING);
        p.removeEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING);
        p.fallDistance = 0.2f;
        ExploGear.tick(p);
        boolean second = p.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING);
        check(h, first, "planeur ne demarre pas");
        check(h, second, "planeur s'arrete quand la chute est remise a zero");
        check(h, p.fallDistance < 1, "chute pas remise a zero en planant");
        p.setShiftKeyDown(false);
        h.succeed();
    }
}
