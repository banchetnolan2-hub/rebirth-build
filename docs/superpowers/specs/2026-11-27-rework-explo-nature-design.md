# Rework Explo & Nature — conception (27/11/2026)

## 1. Intention
Le serveur REBIRTH sort le week-end du 28-29/11/2026 (~8 joueurs, saison jusqu'au 17/01/2027).
REBIRTH TECH a une vraie progression (arbre de recherche de 28 nœuds, machines, contrats d'usine, guide).
Explo et Nature (dans REBIRTH+) sont presque entièrement **passives** : on fait du Minecraft normal et un compteur
donne des pièces. Nolan veut que ces deux parties **donnent vraiment envie** d'y jouer, au niveau de TECH.

Joueurs visés : **aventuriers, compétiteurs, complétionnistes**.
Ce qui doit accrocher : **une progression à débloquer**, **des activités actives**, **des récompenses qui en jettent**.

## 2. Objectifs / non-objectifs / anti-objectifs
**Objectifs**
- Deux parties **distinctes**, chacune avec **son arbre** façon TECH (Explo / Nature).
- Explo : **contrats d'explorateur** (activité active principale).
- Nature : **pêche élargie (~40 espèces)** et **herbes rares → tisanes** (chaudron d'herboriste).
- Récompenses : **équipement unique** (grappin, bottes de vitesse/planeur, boussole des structures, sac à dos),
  **pouvoirs passifs**, **montures et familiers** (bonus sur animaux vanilla), **cosmétiques et titres**.

**Non-objectifs (pour cette version)**
- Pas de nouvelles créatures modélisées (GeckoLib) : montures/familiers = animaux vanilla améliorés.
- Pas de pouvoirs à touche : tous les pouvoirs sont **passifs** une fois débloqués.
- Pas de tournoi de pêche, pas de poissons « boss » uniques, pas d'appâts nouveaux (non choisis).
- Pas de refonte des tours (Adventure), des balises, ni des cartes au trésor (elles restent telles quelles).

**Anti-objectifs (échec même si ça marche)**
- Casser le serveur le jour de la sortie (crash, mauvaise synchro client/serveur, sauvegarde corrompue).
- Donner du **minerai gratuit** (règle d'équilibre du serveur) ou rendre TECH inutile.
- Perdre les Explo/Nature coins, bestiaire, herbier ou records déjà gagnés par les testeurs.
- Textes qui débordent sur le téléphone en guiScale 4.

## 3. Contraintes
- Forge 1.20.1 / 47.4.28, Java 17, mappings officiels. Tout dans la branche `plus` (package `rebirth.plus`).
- **Aucun nouveau lien de dépendance** REBIRTH+ → TECH. La CI tech recompile plus : pousser `plus` avant `tech`.
- Version : on **passe REBIRTH+ en 1.3.1** — *choix de Claude* : le jar 1.3.0 et le mrpack 1.3.0 sont déjà sortis
  (livraison v7.1), garder le même numéro avec du contenu nouveau rendrait un « mismatched mod list » indétectable.
  Toucher : `mod_version` (plus/gradle.properties), `plus_version` (tech/gradle.properties), `versionRange` de
  `tech/.../mods.toml`, jar de secours `tech/libs/`, nom du mrpack dans `tech/.github/workflows/build.yml`
  (→ THE_LAST_DANCE_1.3.1.mrpack). LISEZ-MOI : supprimer l'ancien jar plus du serveur, réimporter le mrpack.
- Paquets client→serveur ≤ 32 767 octets ; état joueur dans `PlayerData` (NBT), compatible avec les sauvegardes existantes
  (nouvelles clés seulement, valeurs absentes = défaut).
- Textures/modèles faits par Claude via un script `tools/gen_v9.py` (style des gen précédents), livrés aussi à part.
- Délai : avant la sortie (28/11). Le périmètre ci-dessous est la **cible** ; voir §7 pour l'ordre et ce qui peut glisser.

## 4. Approches envisagées
- **A. Deux arbres dans REBIRTH+, écran inspiré de `ResearchScreen` de TECH — CHOISIE par Nolan.**
  Explo/Nature vivent déjà dans plus ; pas de dépendance nouvelle ; une seule recompilation par correctif.
- B. Rendre l'arbre de TECH générique et le réutiliser depuis plus — rejetée : dépendance plus→tech inversée, fragile.
- C. Simple liste de débloquages dans l'appli — rejetée : ressemblerait encore à « moins bien que TECH ».

## 5. Ce qui a été décidé (par Nolan)
| Sujet | Décision |
|---|---|
| Progression | Un arbre par partie, comme TECH |
| Activité Explo | Contrats / primes d'explorateur |
| Activités Nature | Pêche : plus d'espèces (~40) ; jardin : herbes rares → tisanes |
| Équipement Explo | Grappin, bottes de vitesse / planeur, boussole des structures, sac à dos |
| Pouvoirs | Passifs une fois débloqués |
| Récompenses | Équipement, pouvoirs, montures/familiers, cosmétiques/titres |
| Structure | Explo et Nature bien distinctes |
| Délai | Avant la sortie (ce week-end) |

## 6. Conception

### 6.1 Moteur d'arbre commun (`rebirth.plus.skill`)
- `SkillTree` : `record Node(id, name, desc, cost, x, y, requires, unlocks, color, icon)` ; deux instances `EXPLO`, `NATURE`.
- Coût en **Explo coins** / **Nature coins** existants (`Wallet`), sauf le nœud racine (gratuit).
- État joueur : `PlayerData.v7` → nouvelle `CompoundTag skills` : `{explo:[ids], nature:[ids]}`.
- Action client `skill_buy {tree,id}` (vérifie prérequis + solde côté serveur), Sync `skills` vers le client.
- Écran `client/SkillTreeScreen` : copie adaptée de `ResearchScreen` (glisser, molette, clic), couleurs Explo (bleu/ciel)
  et Nature (vert). Ouvert depuis l'onglet **« Arbre »** ajouté en tête des applis Explo et Nature (téléphone + PC).
- `Skills.has(p, "explo", id)` : utilisé partout pour activer bonus et objets.
- **`Skills.active(p)`** (décidé par Nolan) : faux tant que le joueur est inscrit à un event en cours (`EvManager`/`Game`).
  Tout l'équipement Explo/Nature (grappin, bottes, planeur, boussole, canne légendaire), tous les pouvoirs passifs, les bonus
  de monture et les effets de familier passent par ce test ; ils reviennent à la fin de l'event. Les tisanes bues avant
  un event sont retirées à l'inscription (effets ajoutés par une tisane marqués pour être reconnus).
- **Équipement de l'arbre** — *choix de Claude* : lié au propriétaire (tag `owner`, inutilisable par les autres,
  refusé par Leboncoin/Bourse), un bouton « Récupérer » dans l'onglet Arbre en redonne un s'il n'est plus dans
  l'inventaire ni l'Ender chest (1 fois par heure).
- **Équilibre avec TECH** — *choix de Claude* : l'équipement Explo reste nettement en dessous du jetpack et de
  l'exosquelette (bottes : vitesse +15 %, planeur : descente lente sans gain d'altitude). Bottes et planeur ne marchent
  pas si une pièce de `rebirthtech:` est portée aux pieds/torse (test par id d'objet, sans dépendance à TECH).

### 6.2 Arbre Explo (≈16 nœuds) — *contenu proposé par Claude, ajustable*
Racine **Vagabond** (gratuit : débloque les contrats).
- Branche Mobilité : Pas léger (chute −30 %) → Bottes de vitesse (objet) → Planeur (les bottes permettent de planer
  après un saut depuis ≥ 6 blocs, chute lente façon élytre légère, pas de fusée) → Pied marin (nage +30 %).
- Branche Outils : Grappin (objet, 30 blocs, recharge 3 s) → Grappin renforcé (45 blocs) ;
  Sac à dos → Sac agrandi : **donnent un sac Sophisticated Backpacks** (fer, puis or), déjà dans le modpack (décidé par
  Nolan ; objet récupéré par id `sophisticatedbackpacks:iron_backpack` / `gold_backpack` dans le registre, pas de dépendance
  de compilation ; si le mod est absent, le nœud affiche « indisponible ») ; Boussole des structures (objet, pointe vers la structure
  **non découverte** la plus proche, via `ServerLevel.findNearestMapStructure`, rayon 100 chunks, recharge 30 s).
- Branche Survie : Œil de nuit (vision nocturne sous Y 40) → Pied de chèvre (pas de dégâts de chute < 8 blocs)
  → Cuir épais (−10 % dégâts des monstres hors îles d'events).
- Branche Monture : Cavalier (cheval/âne/mule apprivoisé : +20 % vitesse, +2 cœurs) → Grand cavalier (+40 %, saut +).
- Branche Contrats : 4ᵉ case de contrat → Contrats d'élite (récompenses ×1,5) → Titre « Légende des terres » + cosmétique.
- Sommet **Maître explorateur** : +25 % Explo coins + cape/aura exclusive.

### 6.3 Arbre Nature (≈16 nœuds) — *contenu proposé par Claude, ajustable*
Racine **Apprenti naturaliste** (gratuit : débloque le chaudron d'herboriste).
- Branche Pêche : Œil du pêcheur (mini-jeu : zone verte +10 %) → Eaux lointaines (poissons du Nether et des biomes
  des mods pêchables) → Pêcheur rare (+chance rare/épique) → Canne légendaire (objet, craft avec herbes rares).
- Branche Herboriste : Herbes rares (les 6 herbes apparaissent : chance à la récolte de fleurs/hautes herbes selon biome)
  → Tisanes I (3 recettes) → Tisanes II (3 recettes de plus, durées ×2) → Serre (récolte ★★★ garantie si arrosée + engrais).
- Branche Compagnons : Ami des bêtes (chien/chat apprivoisé : +4 cœurs, régénère) → Compagnon de combat
  (chien : +50 % dégâts) → Familier (perroquet/renard/chat qui te suit donne un petit effet : chance, vision, vitesse I).
- Branche Survie : Cueilleur (x2 baies/pommes) → Pouce vert (cultures autour de toi poussent un peu plus vite).
- Sommet **Gardien de la nature** : +25 % Nature coins + titre + cosmétique exclusif.

### 6.4 Contrats d'explorateur (`server/ExploContracts`)
Modèle des contrats d'usine TECH (`TechEconomy.roll`) : 3 cases (4 avec le nœud), 1 changement gratuit par jour,
nouveau contrat dès qu'un est fini. Types (~15) tirés selon le niveau d'arbre :
découvrir un biome précis / une structure précise (parmi celles non découvertes, mods compris), atteindre un Y
(−500, −900, +600), parcourir N km à pied / à cheval / en bateau, visiter une dimension, trouver N balises,
dormir dans un nouveau biome, ouvrir un coffre de structure. Récompenses : Explo coins (gros) + XP REBIRTH.
Les compteurs passifs actuels restent mais leurs gains baissent de ~30 % (les contrats deviennent la vraie source) —
*choix de Claude*. Affichage : onglet « Contrats » dans l'appli Explo. Bonus classement : `contracts_done` au Classement.

### 6.5 Pêche (~40 espèces)
- On passe de 20 à ~40 espèces dans `Wild.FISH` : nouveaux lieux `nether` (lave : à la canne carbone seulement),
  `cave` (eau sous Y 0), `deep_dark`, `mushroom`, `cherry`, `mod` (biomes des mods, via tags de biomes).
- Les poissons de lave / mods demandent le nœud « Eaux lointaines ». Textures générées (deux couleurs, comme existant).
- Bestiaire de pêche (onglet Pêche) : 40 cases, % de complétion visible → complétionnistes.

### 6.6 Herbes rares et tisanes
- 6 herbes (objets + plante posable) : Menthe des glaces (neige), Sauge du désert, Lys de lune (nuit), Racine de braise
  (Nether), Mousse des grottes (lush caves), Fleur des cimes (montagnes).
- Bloc **Chaudron d'herboriste** : eau + herbe(s) + fiole d'eau → tisane. Effets 5 à 20 min :
  vision nocturne, résistance au feu, vitesse, saut, respiration aquatique, chance (pêche). Pas de soin instantané.
- Herbier : les 6 herbes rares y comptent (rapporte en Nature coins comme aujourd'hui).

### 6.7 Récompenses visibles
- Titres et cosmétiques : branchés sur le système existant (`title` / `cosmetic` des boutiques). 2 titres + 2 cosmétiques
  exclusifs aux sommets, non achetables.
- Notification « big » à tout le serveur quand quelqu'un atteint un sommet (compétiteurs).
- Succès `Goals` : « Arbre Explo 50 % / 100 % », « Arbre Nature 50 % / 100 % », « 40 poissons », « 6 tisanes ».

## 7. Ordre de construction et ce qui peut glisser
Ordre : (1) moteur d'arbre + écran + 2 arbres avec bonus passifs → (2) contrats Explo → (3) équipement Explo
→ (4) herbes + chaudron + tisanes → (5) poissons supplémentaires → (6) succès, titres, cosmétiques, notifications.
Chaque étape compile, passe la CI et les captures avant la suivante. Si le temps manque le 28/11, on livre ce qui est
fini et testé ; le reste sort en MAJ pendant la saison (les nœuds non prêts s'affichent « Bientôt »).

## 8. Laissé au constructeur
- Valeurs exactes de coûts des nœuds (cible : arbre complet ≈ 3 à 4 semaines de jeu normal, pas avant le 17/01).
- Positions x/y des nœuds, couleurs, icônes, formulation des textes (courts : guiScale 4).
- Implémentation du grappin (entité projectile simple ou raycast + impulsion) et du planeur.
- Choix de la liste exacte de biomes/structures des contrats (filtrer celles inaccessibles ou hors-monde).
- Tests : GameTests côté tech (`TechTests`) si utile, plus captures des deux arbres et des nouvelles applis dans `ShotHarness`.
