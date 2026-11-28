# Rework Explo & Nature — plan de construction

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal :** donner à Explo et Nature (REBIRTH+) deux arbres de progression façon TECH, des contrats d'explorateur, de l'équipement unique, des pouvoirs passifs, des herbes/tisanes et ~40 poissons.

**Architecture :** nouveau package `rebirth.plus.skill` (données des arbres + état joueur + test « actif hors event »), branché sur les systèmes existants (`Wallet`, `Explore`, `Nature`, `Fishing`, `Garden`, `Goals`, `Actions`, `ClientState`, `AppView`/`WildApps`). Tout reste dans REBIRTH+ ; les tests sont des GameTests ajoutés côté TECH (seule CI qui lance les GameTests, TECH dépend déjà de plus).

**Tech Stack :** Forge 1.20.1 (47.4.28), Java 17, mappings officiels, GameTests Forge + `FakePlayerFactory`, CI GitHub (`tech`), assets générés par Python (`tools/pixel.py`).

**Spec :** `docs/superpowers/specs/2026-11-27-rework-explo-nature-design.md` (branche `plus`).

## Global Constraints
- Version REBIRTH+ **1.3.1** ; mrpack **THE_LAST_DANCE_1.3.1.mrpack**. Toujours pousser `plus` avant `tech`.
- Aucune dépendance de compilation REBIRTH+ → TECH, ni → Sophisticated Backpacks (accès par id de registre uniquement).
- **Jamais de minerai gratuit** ; l'équipement Explo reste en dessous du jetpack / exosquelette TECH (bottes : vitesse +15 %, planeur : descente lente, aucun gain d'altitude).
- Sauvegardes compatibles : seulement de nouvelles clés NBT ; clé absente = valeur par défaut ; aucun coin/bestiaire/herbier/record existant perdu.
- Paquet client → serveur ≤ 32 767 octets.
- Textes UI courts (lisibles au téléphone en guiScale 4), en français.
- Tout pouvoir, équipement, bonus de monture et effet de familier passe par `Skills.active(p)` (faux pendant un event où le joueur est inscrit).
- Commits : `git -c user.name="Claude" -c user.email="noreply@anthropic.com" commit`, messages en français, terminés par `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`. `[captures]` dans le message quand on veut les captures.

## Review Focus
1. **Joueur qui s'inscrit à un event avec un grappin, des bottes et une tisane active** → rien ne marche pendant la partie, la tisane est retirée, tout revient à la fin. (test : Task 1 `skillsInactiveDuringEvent`, Task 6 `tisaneClearedOnJoin`)
2. **Ancienne sauvegarde sans clé `skills`** → le joueur charge sans erreur, arbres vides avec racines gratuites achetables, coins intacts. (test : Task 1 `oldSaveLoads`)
3. **Clic rapide / double achat d'un nœud** → coins débités une seule fois, nœud acheté une seule fois. (test : Task 1 `buyTwiceChargesOnce`)
4. **Objet lié vendu ou utilisé par un autre** → refus sur Leboncoin et à l'utilisation par un non-propriétaire ; « Récupérer » ne duplique pas si l'objet est encore dans l'inventaire ou l'Ender chest. (test : Task 5 `boundItemRules`)
5. **Sophisticated Backpacks absent** (ou id introuvable) → le nœud s'affiche « indisponible », pas de crash, pas de coins débités. (test : Task 5 `backpackMissingMod`)

---

### Task 0 : Passage en 1.3.1 et fichier de tests

**Files :**
- Modify : `rebirth-plus/gradle.properties` (`mod_version=1.3.1`)
- Modify : `rebirth-tech/gradle.properties` (`plus_version=1.3.1`)
- Modify : `rebirth-tech/src/main/resources/META-INF/mods.toml` (versionRange rebirthplus → `[1.3.1,)`)
- Modify : `rebirth-tech/build.gradle` / `rebirth-tech/.github/workflows/build.yml` (nom `rebirthplus-1.3.1.jar`, `fg.deobf("blank:rebirthplus:1.3.1")`, `THE_LAST_DANCE_1.3.1.mrpack`)
- Rename : `rebirth-tech/libs/rebirthplus-1.3.0.jar` → `rebirthplus-1.3.1.jar`
- Create : `rebirth-tech/src/main/java/rebirth/tech/test/WildTests.java` (`@GameTestHolder(RebirthTech.MODID)`, helper `static ServerPlayer player(GameTestHelper h, String name)` via `FakePlayerFactory` avec un UUID fixe par nom)

- [ ] **Step 1 :** faire les remplacements de version (grep `1.3.0` dans les deux dépôts : aucun reste hors docs/journal).
- [ ] **Step 2 :** créer `WildTests` avec un test `smoke` qui vérifie `rebirth.plus.RebirthPlus.MODID` chargé.
- [ ] **Step 3 :** pousser `plus` puis `tech` ; cloner `tech-build-output`. Attendu : `SOURCE.txt` = commit poussé, `build_log.txt` sans `error:`, `gametest_summary.txt` : tous les tests requis passent (28), mrpack `THE_LAST_DANCE_1.3.1.mrpack` présent.
- [ ] **Step 4 :** commit « v1.3.1 : passage de version + fichier de tests Wild ».

### Task 1 : Moteur d'arbre (données, achat, état, test hors event)

**Files :**
- Create : `rebirth-plus/src/main/java/rebirth/plus/skill/SkillTree.java`
- Create : `rebirth-plus/src/main/java/rebirth/plus/skill/Skills.java`
- Modify : `server/Actions.java` (case `skill_buy`, `skill_sync`), `client/ClientState.java` (case `skills`)
- Test : `WildTests.java`

**Interfaces :**
- Produces :
  - `record SkillTree.Node(String id, String name, String desc, int cost, int x, int y, List<String> requires, int color, String icon, boolean soon)` — `color` ARGB ; `icon` = id d'objet pour l'affichage ; `soon` = nœud affiché « Bientôt », non achetable (pour ce qui glisserait après la sortie).
  - `SkillTree.EXPLO`, `SkillTree.NATURE` : `Map<String, Node>` (LinkedHashMap) ; `SkillTree.of(String tree)`.
  - `Skills.has(ServerPlayer p, String tree, String id) : boolean` — vrai si acheté (racine incluse une fois achetée).
  - `Skills.active(ServerPlayer p) : boolean` — `EvManager.of(p) == null`.
  - `Skills.on(ServerPlayer p, String tree, String id) : boolean` = `has && active`. **C'est ce que tout le reste appelle.**
  - `Skills.buy(ServerPlayer p, String tree, String id) : String` — `null` si OK, sinon message d'erreur (« Prérequis manquant », « Pas assez de coins », « Déjà débloqué », « Indisponible »).
  - `Skills.sync(ServerPlayer p)` → `Net.to(p, new Net.Sync("skills", tag))` avec `{explo:[..], nature:[..]}`.
  - Stockage : `PlayerData.v7.getCompound("skills")` → listes `explo` / `nature` (ListTag de StringTag).
  - Hook : `Skills.unavailable(tree, id) : boolean` (pour le sac sans Sophisticated, utilisé en Task 5).
- Contenu des arbres : nœuds de la spec §6.2 / §6.3, ids ci-dessous (les coûts sont au choix du constructeur, cible arbre complet ≈ 6 000 coins par arbre) :
  - EXPLO : `vagabond`(0), `pas_leger`, `bottes`, `planeur`, `pied_marin`, `grappin`, `grappin2`, `sac`, `sac2`, `boussole`, `oeil_nuit`, `pied_chevre`, `cuir_epais`, `cavalier`, `grand_cavalier`, `contrat4`, `contrats_elite`, `legende`, `maitre`.
  - NATURE : `apprenti`(0), `oeil_pecheur`, `eaux_lointaines`, `pecheur_rare`, `canne_legendaire`, `herbes`, `tisanes1`, `tisanes2`, `serre`, `ami_betes`, `compagnon`, `familier`, `cueilleur`, `pouce_vert`, `gardien`.

- [ ] **Step 1 : tests qui échouent** dans `WildTests` :
  - `buyRootFree` : nouveau joueur, `Skills.buy(p,"explo","vagabond")` → `null`, `Skills.has` vrai, `Wallet.get(p,"explo")` inchangé.
  - `buyNeedsPrereq` : `Skills.buy(p,"explo","planeur")` sans `bottes` → `"Prérequis manquant"`.
  - `buyNeedsCoins` : 0 coin, `buy(...,"pas_leger")` après racine → `"Pas assez de coins"`, rien débité.
  - `buyTwiceChargesOnce` : coins = 10 000, deux `Actions.handle(p,"skill_buy",…)` de suite → coins débités exactement de `cost`, liste contient l'id une seule fois.
  - `oldSaveLoads` : `PlayerData.load(tag)` d'un tag sans `skills` (mais avec `explore` et 50 coins explo) → `has` faux partout, coins = 50.
  - `skillsInactiveDuringEvent` : joueur avec `pas_leger`, ajouté à une `Game` en cours (via la méthode qui fait `in.add` dans `Game.java:140`) → `Skills.on(...)` faux ; retiré → vrai.
- [ ] **Step 2 :** pousser, CI : ces 6 tests échouent (compilation ou assertion).
- [ ] **Step 3 :** implémenter `SkillTree`, `Skills`, les deux cases d'`Actions`, la case `skills` de `ClientState` (champ `public static CompoundTag skills`). Achat : tout se fait dans le thread serveur (pas de double débit) ; vérifier `has` avant de débiter.
- [ ] **Step 4 :** CI : les 6 tests passent, les 28 anciens aussi.
- [ ] **Step 5 :** commit « Explo/Nature : moteur d'arbres de compétences ».

### Task 2 : Écran d'arbre et onglet « Arbre »

**Files :**
- Create : `rebirth-plus/src/main/java/rebirth/plus/client/SkillTreeScreen.java` (adapté de `rebirth-tech/.../client/ResearchScreen.java` : glisser, molette, clic ; nœud acheté / achetable / verrouillé / « Bientôt » / « Indisponible »)
- Modify : `client/apps/WildApps.java` — onglet `tree` « Arbre » ajouté en **premier** aux onglets Explo (ligne ~89) et Nature (ligne ~247) ; il affiche progression (x/N, %) + bouton « Ouvrir l'arbre » qui ouvre `new SkillTreeScreen(tree, currentScreen)`.
- Modify : `rebirth-tech/.../client/ShotHarness.java` — `planV9` appelé avant `planV7` dans `planV3` : captures `v9_arbre_explo`, `v9_arbre_nature`, `v9_tab_arbre_phone`.

**Interfaces :** Consumes `SkillTree.of`, `ClientState.skills`, action `skill_buy {tree,id}`.

- [ ] **Step 1 :** implémenter l'écran et l'onglet.
- [ ] **Step 2 :** commit avec `[captures]` ; pousser plus puis tech.
- [ ] **Step 3 :** regarder les 3 captures : nœuds lisibles, liens visibles, aucun texte coupé sur le téléphone. Corriger si besoin.
- [ ] **Step 4 :** commit « Explo/Nature : écran des arbres ».

### Task 3 : Pouvoirs passifs, montures et familiers

**Files :**
- Create : `rebirth-plus/src/main/java/rebirth/plus/skill/Powers.java`
- Modify : `server/Events.java` (`onFall` l.300 ; ajouter `LivingHurtEvent`, `LivingDamageEvent` si besoin), seconde/tick joueur existant, `server/Explore.java` & `server/Nature.java` (`gain` : ×1,25 avec `maitre` / `gardien`), `server/Nature.java` (`Cueilleur` : drop ×2 baies/pommes)

**Interfaces :**
- Produces : `Powers.fall(ServerPlayer p, float dist) : float` (distance effective), `Powers.hurtMult(ServerPlayer p, DamageSource s) : float`, `Powers.second(ServerPlayer p)` (vision nocturne sous Y 40 avec `oeil_nuit`, nage, attributs montures, effets familiers, pouce vert), `Powers.petHurtMult(TamableAnimal a, Entity target) : float`.
- Valeurs (spec) : `pas_leger` chute −30 % ; `pied_chevre` 0 dégât si chute < 8 blocs ; `cuir_epais` −10 % dégâts des monstres, **hors îles** (Y > 800) ; `pied_marin` nage +30 % ; `cavalier` monture apprivoisée +20 % vitesse +2 cœurs ; `grand_cavalier` +40 % et saut + ; `ami_betes` chien/chat +4 cœurs + régénération I ; `compagnon` chien +50 % dégâts ; `familier` : perroquet/renard/chat apprivoisé à ≤ 16 blocs → Chance I / Vision nocturne / Vitesse I (renouvelé chaque seconde, durée 3 s, sans particules).
- Tous les bonus d'attribut utilisent un `AttributeModifier` à UUID fixe par pouvoir, **retiré** quand `Skills.on` devient faux (event).

- [ ] **Step 1 : tests qui échouent** : `fallReduced` (chute 20 → 14 avec `pas_leger`), `goatFoot` (chute 7 → 0), `noPowerInEvent` (mêmes cas pendant un event → valeur brute), `horseBonusRemoved` (cheval apprivoisé monté : modificateur présent, puis absent après inscription à un event).
- [ ] **Step 2 :** CI rouge sur ces 4 tests.
- [ ] **Step 3 :** implémenter `Powers` et les branchements.
- [ ] **Step 4 :** CI verte (tous les tests).
- [ ] **Step 5 :** commit « Explo/Nature : pouvoirs passifs, montures et familiers ».

### Task 4 : Contrats d'explorateur

**Files :**
- Create : `rebirth-plus/src/main/java/rebirth/plus/server/ExploContracts.java`
- Modify : `server/Explore.java` (`second` : appeler `ExploContracts.progress` pour biome, structure, dimension, Y, distance, balises) ; gains passifs `Wild.BIOME, STRUCTURE, DIMENSION, PER_KM, BEACON` ×0,7 (arrondi, min 1) ; `server/Actions.java` (`ec_sync`, `ec_reroll`) ; `client/apps/WildApps.java` (onglet « Contrats », 2ᵉ position) ; `server/Logic` / Classement : statistique `contracts_done`.

**Interfaces :**
- Produces : `record ExploContracts.C(String kind, String target, int need, int have, int reward)` ; stockage `v7.getCompound("ec")` (`list`, `rerollDay`, `done`) ; `ExploContracts.fill(ServerPlayer p)` (3 cases, 4 si `contrat4`) ; `ExploContracts.progress(ServerPlayer p, String kind, String target, int amount)` ; `ExploContracts.reroll(ServerPlayer p, int slot) : String` (1 gratuit par jour, date Paris) ; `ExploContracts.KINDS` (≥ 12 types parmi : `biome`, `structure`, `y_low`(-500/-900), `y_high`(+600), `walk_km`, `horse_km`, `boat_km`, `dimension`, `beacons`, `sleep_biome`, `chest`).
- Cibles biome/structure tirées parmi celles **non découvertes** par le joueur, existant dans le monde (registre + biomes qui peuvent générer dans l'overworld/nether/end), mods compris. Récompense ×1,5 avec `contrats_elite`. Pas de contrats sans racine `vagabond`.

- [ ] **Step 1 : tests qui échouent** : `contractsFill` (après `vagabond` : 3 contrats, types distincts ; avec `contrat4` : 4), `contractComplete` (contrat `walk_km` 1 → `progress(p,"walk_km","",1)` → coins +reward, XP ajoutée, contrat remplacé, `done`+1), `rerollOncePerDay` (1ᵉʳ → null, 2ᵉ même jour → message d'erreur), `eliteMult` (reward ×1,5).
- [ ] **Step 2 :** CI rouge.
- [ ] **Step 3 :** implémenter.
- [ ] **Step 4 :** CI verte.
- [ ] **Step 5 :** commit `[captures]` (capture `v9_contrats`) « Explo : contrats d'explorateur » ; vérifier la capture.

### Task 5 : Équipement Explo (grappin, bottes/planeur, boussole, sacs) et objets liés

**Files :**
- Create : `rebirth-plus/src/main/java/rebirth/plus/wild/ExploGear.java` (classes d'objets `Grapple`, `SpeedBoots` (ArmorItem pieds, matériau cuir renforcé), `StructureCompass`)
- Create : `rebirth-plus/src/main/java/rebirth/plus/skill/Bound.java`
- Modify : `RebirthPlus.java` (enregistrer `grapple`, `speed_boots`, `structure_compass`, `legendary_rod` via `wild(...)`), `server/Market.java` / Leboncoin et Bourse (refus des objets liés), `client/SkillTreeScreen` + onglet Arbre (bouton « Récupérer »), lang `fr_fr.json`/`en_us.json`.

**Interfaces :**
- Produces : `Bound.give(ServerPlayer p, ItemStack s)` (tag `rb_owner` = UUID), `Bound.isBound(ItemStack) : boolean`, `Bound.canUse(Player p, ItemStack s) : boolean`, `Bound.recover(ServerPlayer p, String nodeId) : String` (refuse si l'objet est dans l'inventaire ou l'Ender chest ; 1 fois par heure par nœud, clé `v7.skills.rec.<id>`).
- L'achat des nœuds `bottes`, `grappin`, `boussole`, `sac`, `sac2`, `canne_legendaire` appelle `Bound.give` avec l'objet correspondant (`sac` → `sophisticatedbackpacks:iron_backpack`, `sac2` → `sophisticatedbackpacks:gold_backpack`, via `BuiltInRegistries.ITEM.getOptional`; les sacs ne sont **pas** liés : c'est l'objet d'un autre mod) ; `grappin2` augmente la portée de l'objet existant.
- Grappin : clic droit, raycast 30 blocs (45 avec `grappin2`) sur un bloc solide → impulsion vers le point (vitesse plafonnée, annule la chute pendant 1,5 s), recharge 3 s. Bottes : +15 % vitesse quand portées ; planeur (`planeur`) : en l'air après un saut/chute de ≥ 6 blocs, Maj maintenu → chute lente (vitesse verticale max −0,12), pas de montée. Bottes/planeur inactifs si un objet d'id `rebirthtech:*` est porté au torse ou aux pieds. Boussole : clic droit → `ServerLevel.findNearestMapStructure` sur la structure non découverte la plus proche (rayon 100 chunks), repère GPS + message direction/distance, recharge 30 s.
- Tout passe par `Skills.on` + `Bound.canUse`.

- [ ] **Step 1 : tests qui échouent** : `boundItemRules` (objet donné à A : `canUse(B)` faux ; mise en vente Leboncoin refusée ; `recover` refusé tant qu'il est dans l'inventaire, accepté après l'avoir retiré, refusé une 2ᵉ fois dans l'heure), `backpackMissingMod` (si `getOptional` vide → `Skills.unavailable` vrai et `buy` renvoie `"Indisponible"`, coins intacts), `bootsOffWithTechGear` (bottes + `rebirthtech:exoskeleton` au torse → pas de modificateur de vitesse), `grappleCooldown` (2 utilisations en < 3 s → la 2ᵉ ne bouge pas le joueur).
- [ ] **Step 2 :** CI rouge.
- [ ] **Step 3 :** implémenter.
- [ ] **Step 4 :** CI verte.
- [ ] **Step 5 :** commit « Explo : grappin, bottes/planeur, boussole, sacs, objets liés ».

### Task 6 : Herbes rares, chaudron d'herboriste, tisanes

**Files :**
- Create : `rebirth-plus/src/main/java/rebirth/plus/wild/Herbs.java` (6 herbes : objet + plante posable, comme les plantes rares de `WildBlocks.java:172`), `rebirth-plus/src/main/java/rebirth/plus/wild/HerbalistCauldron.java` (bloc + BlockEntity, 3 cases : eau, herbe, fiole)
- Modify : `RebirthPlus.java` (registres), `server/Nature.java` (herbier : les 6 herbes comptent), `server/Garden.java` (`serre` : ★★★ garanti si arrosé + engrais), drop des herbes (récolte d'herbes hautes/fleurs, chance 4 % selon biome, seulement avec `herbes`), `server/ev/Game.java` (à l'inscription, l.140 : `Tisanes.clear(p)`).

**Interfaces :**
- Produces : `Herbs.ALL` (ids `menthe_glaces` neige, `sauge_desert` désert, `lys_lune` nuit tout biome, `racine_braise` Nether, `mousse_grottes` lush caves, `fleur_cimes` montagnes) ; `Tisanes.RECIPES` (herbe → effet, durée) : vision nocturne, résistance au feu, vitesse, saut, respiration aquatique, chance — 3 avec `tisanes1`, 6 avec `tisanes2` ; durées 5 min (I) / 10 min (II, durées ×2) ; jamais de soin instantané ; `Tisanes.clear(ServerPlayer p)` retire les effets marqués tisane (registre côté serveur `UUID → Set<MobEffect>` + vérif de durée).
- Chaudron : uniquement avec `apprenti` ; clic droit avec herbe → si eau + fiole → donne la tisane (objet potion avec nom « Tisane de … » et NBT `rb_tisane`).

- [ ] **Step 1 : tests qui échouent** : `cauldronBrews` (joueur avec `apprenti`+`tisanes1`, chaudron posé dans le test : herbe `sauge_desert` → tisane résistance au feu), `tisaneLocked` (recette de niveau II sans `tisanes2` → rien), `tisaneClearedOnJoin` (effet de tisane actif, inscription à une `Game` → effet retiré ; un effet non-tisane reste), `herbsInHerbier`.
- [ ] **Step 2 :** CI rouge.
- [ ] **Step 3 :** implémenter (textures en Task 8).
- [ ] **Step 4 :** CI verte.
- [ ] **Step 5 :** commit « Nature : herbes rares, chaudron d'herboriste, tisanes ».

### Task 7 : Pêche à ~40 espèces

**Files :**
- Modify : `rebirth-plus/src/main/java/rebirth/plus/Wild.java` (20 nouveaux `f(...)`, nouveaux `where` : `nether` (lave, canne carbone), `cave` (eau sous Y 0), `deep_dark`, `mushroom`, `cherry`, `mod` (biome dont le namespace ≠ minecraft)), `server/Fishing.java` (sélection par lieu ; `nether`/`mod` seulement avec `eaux_lointaines` ; `oeil_pecheur` → zone verte +10 % envoyée au client dans le paquet d'ouverture ; `pecheur_rare` → +chance rare/épique), `client/FishScreen.java` (largeur de zone reçue), `client/apps/WildApps.java` onglet Pêche (40 cases + %).

**Interfaces :** Consumes `Skills.on`. Produces `Fishing.pick(ServerPlayer p, String where, boolean night, boolean deep, int tier) : Wild.Fish`.

- [ ] **Step 1 : tests qui échouent** : `fishCount` (`Wild.FISH.size() >= 40`, ids uniques), `farWatersLocked` (`pick` en `nether` sans `eaux_lointaines` → null ; avec → poisson `where=="nether"`), `greenZoneBonus` (paquet d'ouverture : largeur +10 % avec `oeil_pecheur`).
- [ ] **Step 2 :** CI rouge.
- [ ] **Step 3 :** implémenter.
- [ ] **Step 4 :** CI verte.
- [ ] **Step 5 :** commit « Nature : 40 poissons et nouveaux lieux de pêche ».

### Task 8 : Récompenses visibles, assets et livraison

**Files :**
- Modify : `server/Goals.java` (succès `tier(...)` : arbre Explo 50/100 %, arbre Nature 50/100 %, 40 poissons, 6 tisanes, contrats 10/50/200), `Wild.java` (titres `legende_terres`, `gardien_nature` + 2 cosmétiques sommet, **non achetables** en boutique), `skill/Skills.java` (achat de `maitre`/`gardien`/`legende` : `Logic.notify` « big » à tous les joueurs)
- Create : `rebirth-plus/tools/gen_v9.py` (textures : grappin, bottes, boussole des structures, canne légendaire, 6 herbes + plantes, chaudron d'herboriste, 6 tisanes, 20 poissons ; modèles JSON ; lang)
- Create : `livrables/REBIRTH_V9/` : jars, mrpack, PNG + JSON Blockbench à part, `LISEZ-MOI.txt` (supprimer `rebirthplus-1.3.0.jar` du serveur, envoyer `1.3.1`, chaque joueur réimporte `THE_LAST_DANCE_1.3.1.mrpack`)

- [ ] **Step 1 : tests qui échouent** : `summitBroadcast` (achat de `maitre` → notification envoyée à un 2ᵉ faux joueur), `goalsExist` (les ids de succès ajoutés existent dans `Goals`), `summitTitleNotSold` (aucune offre de boutique ne vend `legende_terres` / `gardien_nature`).
- [ ] **Step 2 :** CI rouge.
- [ ] **Step 3 :** implémenter + lancer `gen_v9.py`.
- [ ] **Step 4 :** commit `[captures]` ; CI verte ; regarder **toutes** les captures v9 (arbres, contrats, pêche, chaudron, objets en main), `client_log.txt` sans texture manquante.
- [ ] **Step 5 :** zip de livraison + LISEZ-MOI ; mettre à jour `CLAUDE.md` (§4, version 1.3.1) ; commit « v9 : rework Explo & Nature ».
