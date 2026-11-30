package rebirth.tech.client.os;

import rebirth.tech.MachineType;
import rebirth.tech.Research;

import java.util.*;

/** Contenu de l'appli Guide (tablette et PC). */
public final class GuideData {
    public record Page(String id, String section, String title, int color, String icon, List<String> text, MachineType machine) {}

    public static final String[] SECTIONS = {"Premiers pas", "Machines", "Énergie", "Recherche", "Monnaies", "Argent et XP", "Exploration", "Nature", "Loisirs", "Appareils"};

    public static final List<Page> PAGES = new ArrayList<>();
    /** id d'une page -> page (pour les liens) */
    public static final Map<String, Page> BY_ID = new LinkedHashMap<>();

    private GuideData() {}

    private static void p(String id, String sec, String title, int color, String icon, String... text) {
        Page pg = new Page(id, sec, title, color, icon, List.of(text), null);
        PAGES.add(pg); BY_ID.put(id, pg);
    }

    /** explications par machine : role, puis astuces */
    private static final Map<MachineType, String[]> MACHINE = new EnumMap<>(MachineType.class);

    private static void m(MachineType t, String role, String... tips) {
        String[] a = new String[tips.length + 1];
        a[0] = role;
        System.arraycopy(tips, 0, a, 1, tips.length);
        MACHINE.put(t, a);
    }

    static {
        m(MachineType.COMBUSTION, "Brûle du combustible (charbon, bois, bûches…) et produit 40 RF/t tant qu'il brûle.",
                "Un bloc de charbon dure 10 fois plus longtemps qu'un charbon.", "Mets un extracteur relié à un coffre de charbon pour ne jamais tomber en panne.");
        m(MachineType.SOLAR, "Produit 15 RF/t le jour, gratuitement, s'il voit le ciel.",
                "Rien au-dessus du panneau, même pas une vitre teintée.", "Sous la pluie, la production tombe à 30 %. La nuit, il s'arrête : ajoute une batterie.");
        m(MachineType.SOLAR_ADV, "Version avancée : 90 RF/t le jour.", "Même règle que le panneau simple : ciel dégagé obligatoire.");
        m(MachineType.GEOTHERMAL, "Produit 30 RF/t par source de lave collée à ses faces (jusqu'à 6).",
                "Pose-le au milieu d'un petit bassin de lave : 4 sources = 120 RF/t.", "La lave doit être une source, pas de la lave qui coule.");
        m(MachineType.MAGMA, "Brûle des blocs de magma, des seaux de lave ou de la crème de magma : 120 RF/t.",
                "Un seau de lave dure 6 000 ticks (5 minutes).", "Le seau vide ressort dans l'emplacement.");
        m(MachineType.FUSION, "Cœur d'un multibloc 5×5×5. Avec une cellule de fusion, il produit 2 500 RF/t.",
                "Bouton « Schéma » dans son interface : il montre où poser chaque bloc.", "Il faut des carcasses, des vitres et le cœur de fusion au centre.", "Une cellule dure 6 000 ticks.");
        m(MachineType.ANTIMATTER, "Le réacteur ultime : multibloc 7×7×7, 20 000 RF/t avec une cellule d'antimatière.",
                "Construis-le à l'écart, il est énorme.", "Utilise le bouton « Schéma » de l'interface.");
        m(MachineType.BATTERY, "Stocke 1 000 000 RF et les rend quand il en faut.",
                "Mets-la entre les générateurs et les machines.", "Plusieurs batteries reliées par câbles = une grosse réserve.");
        m(MachineType.CRUSHER, "Broie un minerai en 2 minerais bruts. Marche aussi sur la pierre, le gravier…",
                "Première étape de la chaîne : Broyeur → Laveur → Fonderie = x4 lingots.");
        m(MachineType.WASHER, "Lave les minerais bruts et donne 2 concentrés. Il a besoin d'eau.",
                "Pose une source d'eau à côté, ou remplis son réservoir avec un seau.", "Les concentrés passent dans la fonderie.");
        m(MachineType.FOUNDRY, "Four électrique très rapide : cuit tout ce qu'un four cuit, et les concentrés.",
                "Relie-la au laveur avec un tuyau : la chaîne tourne toute seule.");
        m(MachineType.ASSEMBLER, "Cœur d'un multibloc 3×3×3 qui fabrique les composants de fin de jeu.",
                "Mets les ingrédients dans les 6 emplacements : la recette se trouve toute seule.", "Bouton « Schéma » pour la structure.");
        m(MachineType.RESEARCH, "Produit des points de recherche tant qu'elle a de l'énergie.",
                "Les points servent dans l'arbre de recherche (touche K).", "Les modules de vitesse l'accélèrent aussi.");
        m(MachineType.QUARRY, "Creuse une zone de 9×9 sous elle, couche par couche, et range les blocs dans son inventaire.",
                "Mets un tuyau vers un coffre, sinon elle s'arrête quand elle est pleine.", "Elle ne creuse pas la bedrock ni les blocs protégés.");
        m(MachineType.FARM, "Récolte et replante les cultures mûres autour d'elle (9×9).",
                "Donne-lui des graines dans son emplacement d'entrée.", "Les récoltes sortent par ses emplacements de sortie.");
        m(MachineType.TESLA, "Envoie de l'énergie sans fil à tes machines dans un rayon de 32 blocs.",
                "Pratique pour une base en hauteur : plus besoin de câbles partout.", "Elle ne recharge pas les autres tours ni les générateurs.");
        m(MachineType.TELEPORTER, "Deux téléporteurs reliés avec une carte de liaison : marche dessus pour voyager.",
                "Clic droit avec la carte sur le 1er, puis sur le 2e.", "Chaque voyage coûte de l'énergie.");
        m(MachineType.CHARGER, "Recharge les outils électriques (foreuse, tronçonneuse…).", "Mets l'outil dans un emplacement : la barre se remplit.");
        m(MachineType.TERMINAL, "Affiche le contenu de tous les coffres reliés par tuyaux, avec une recherche.",
                "Clique sur un objet pour le prendre, même s'il est dans un coffre éloigné.");
        m(MachineType.RECYCLER, "Défait un objet fabriqué et rend une partie des ingrédients.", "Pratique pour les vieilles armures et les outils en double.");
        m(MachineType.WIND, "Une éolienne : 10 RF/t au niveau de la mer, jusqu'à 60 RF/t tout en haut. La pluie fait x1,5, l'orage x2.",
                "Monte-la le plus haut possible, avec le ciel dégagé au-dessus.", "Pas de carburant : parfait pour commencer une base perchée.");
        m(MachineType.HYDRO, "Produit 25 RF/t pour chaque face qui touche de l'eau qui coule (pas une source).",
                "Fais couler une cascade sur ses côtés : jusqu'à 150 RF/t.", "Un petit canal autour suffit.");
        m(MachineType.GIANT_BATTERY, "Le contrôleur d'un cube 3×3×3 : 26 boîtiers de batterie géante autour d'une batterie normale au centre. Stocke 50 M RF.",
                "Bouton « Schéma » dans l'interface pour voir où poser chaque bloc.", "Pas construite = elle ne garde que 1 M RF.");
        m(MachineType.FLOAT_SOLAR, "Se pose sur l'eau : 60 RF/t le jour, et encore 15 RF/t la nuit grâce à la chaleur de l'eau.",
                "Pose-le sur une source d'eau, ciel dégagé.", "Sous la pluie, il produit moitié moins.");
        m(MachineType.PRESS, "Transforme les lingots en plaques (fer, cuivre, or) : il en faut pour les nouvelles machines.", "Relie-la à ta fonderie avec un tuyau.");
        m(MachineType.SAWMILL, "Une bûche donne 6 planches + 2 bâtons (au lieu de 4 planches à la main).", "Marche avec toutes les bûches, même celles des mods.");
        m(MachineType.CENTRIFUGE, "Sépare les mélanges : gravier → silex + sable, terre → argile + sable, boue, magma, sable des âmes, melon, canne à sucre.",
                "Elle ne donne jamais de minerai : équilibre du serveur.");
        m(MachineType.PRINTER, "Imprime de la déco : mets 2 boules d'argile en haut et un objet de déco en modèle en bas (il n'est pas consommé).",
                "Modèles acceptés : pots, lanternes, chaînes, bougies, bannières, cadres, néons REBIRTH, déco nature…");
        m(MachineType.COMPACTOR, "Tasse les objets en blocs : 9 lingots → 1 bloc, 9 pépites → 1 lingot, 4 sables → grès, glace → glace compactée → glace bleue…",
                "Mets-le derrière ta fonderie pour ranger tes lingots en blocs.", "Toutes les recettes sont dans JEI.");
        m(MachineType.ARC_FURNACE, "Un four électrique 5 fois plus rapide : sable → verre, pierre → pierre lisse, argile → briques, bûches → charbon de bois…",
                "Il ne cuit pas les minerais : c'est le travail de la fonderie.", "Consomme 80 RF/t pendant qu'il chauffe.");
        m(MachineType.MIXER, "Mélange avec de l'eau : poudre de béton → béton (toutes les couleurs), pierre → pierre moussue, terre → boue, os → 4 poudres d'os, colorants x2.",
                "Parfait pour les constructeurs : du béton par stacks sans aller au bord de l'eau.");
        // ---------------- v9
        m(MachineType.ROLLING_MILL, "Le laminoir transforme les lingots en tiges : 1 lingot → 2 tiges (fer, puis cuivre et or avec les recherches).",
                "Les tiges servent à la tréfilerie, à la chaîne de montage et à la déco en acier.");
        m(MachineType.WIRE_DRAWER, "La tréfilerie étire les tiges en fils : 1 tige de cuivre → 3 fils. Aussi : barreaux, chaînes, laine → ficelle.",
                "Le fil d'or sert à fabriquer les processeurs.");
        m(MachineType.CIRCUIT_FACTORY, "Deux entrées : plaque de cuivre + fils → plaques de circuit, puis processeurs, puces, circuits avancés et d'élite.",
                "Chaque nouvelle recette se débloque dans la toile de recherche. Tout est dans JEI.");
        m(MachineType.REFINERY, "Charbon, pétrole ou biomasse → goudron. Avec la recherche Asphalte : gravier → blocs d'asphalte pour les routes.",
                "Le goudron part ensuite dans l'usine chimique.");
        m(MachineType.CHEM_PLANT, "Deux entrées + de l'eau (source collée) : goudron + sable → plastique, goudron + slime → caoutchouc, et plus.",
                "Elle fait aussi les blocs de plastique colorés et le marquage routier.");
        m(MachineType.ASSEMBLY_LINE, "Pose 3 tapis roulants alignés derrière la machine : tu vois les pièces avancer et se faire assembler.",
                "Trois entrées : bras robotiques, cadres, moteurs, câbles, panneaux, batteries, modules, drones, téléporteurs en série.");
        m(MachineType.GREENHOUSE, "Mets une graine (en haut) : elle pousse sous la verrière et se récolte toute seule. La graine reste.",
                "Engrais (en bas) = récolte x2. Une lumière forte juste au-dessus = 2x plus vite (recherche Lampes).");
        m(MachineType.LAUNCHER, "Choisis un mode (confettis, fusée, salve, grand final) puis LANCER, ou envoie un signal redstone.",
                "Confettis = papier ; fusées = poudre à canon ; un colorant dans la 2e case choisit la couleur.", "Jamais plus de 24 fusées en l'air autour : pas de risque pour le serveur.");
        m(MachineType.SOUND, "Colle un lien (YouTube, MP3…) puis ▶ : tous les joueurs à moins de 32 blocs entendent la musique.",
                "Playlists : 10 liens + aléatoire. Synchro : le clip passe sur les écrans WaterFrames à côté.", "Il faut WaterMedia (déjà dans le modpack).");
        m(MachineType.VENDING, "Un distributeur de snacks et de boissons : clique sur un produit pour l'acheter avec tes pièces REBIRTH+.",
                "Les boissons et les plats cuisinés se débloquent dans la toile.");
        m(MachineType.SORTER, "Prend les objets du coffre derrière lui : ceux qui sont dans ses filtres vont devant, les autres dessous.",
                "Mets un exemplaire de chaque objet à trier dans ses 9 cases de filtre.");
        m(MachineType.VACUUM, "Aspire les objets posés au sol dans un rayon de 6 blocs et les range dans ses cases.",
                "Colle un coffre ou un tuyau à côté : il le remplit tout seul.", "Parfait sous une ferme à monstres ou à côté d'une foreuse.");
        m(MachineType.ELEVATOR, "Pose plusieurs ascenseurs les uns au-dessus des autres (24 blocs max) : saute pour monter, accroupis-toi pour descendre.",
                "Chaque trajet coûte 100 RF : relie-les à un câble.", "Il faut 2 blocs d'air au-dessus de l'ascenseur d'arrivée.");
        m(MachineType.DRONE, "Deux pads reliés avec une carte de liaison : toutes les 5 s, le drone emporte jusqu'à 16 objets du 1er pad vers le 2e.",
                "Au pad d'arrivée, colle un coffre : le drone le remplit directement.", "Chaque livraison coûte 500 RF.");
        m(MachineType.MOB_FARM, "Avec un piège à âmes rempli, elle produit les objets du monstre capturé.",
                "Capture d'abord le monstre avec le piège à âmes (clic droit).", "Elle ne fait pas apparaître de vrais monstres.");
    }

    static {
        // ---------------- premiers pas
        p("bienvenue", "Premiers pas", "Bienvenue sur REBIRTH", 0xFF22D3EE, "rebirthtech:tablet",
                "REBIRTH, c'est le serveur de la bande. Tu y trouves des niveaux, des titres, des cosmétiques, des events, une usine à construire et plein de mini-jeux.",
                "Ton téléphone (touche P par défaut) sert à tout le côté social : messages, carte, banque, radio, classement.",
                "La tablette et le PC servent au côté « pro » : l'usine, la recherche, les contrats, les boutiques, la Bourse et ce Guide.",
                "Règle d'or : aucune boutique ne vend de minerai, d'armure ou d'objet qui rend plus fort. On gagne en jouant.");
        p("telephone", "Premiers pas", "Ton téléphone", 0xFF8B5CF6, "rebirthplus:phone",
                "Ouvre-le avec la touche du téléphone. Glisse une icône sur une autre pour les ranger.",
                "Appli Personnaliser : fond d'écran (même tes propres images), couleur, mode clair, police, widgets, icônes cachées, coque.",
                "Tes réglages sont gardés sur le serveur : tu les retrouves sur n'importe quel PC.");
        p("appareils", "Premiers pas", "Tablette et PC", 0xFF06B6D4, "rebirthtech:computer",
                "La tablette (objet) se tient en main : elle a les applis pro.",
                "Le PC (bloc) a tout : les applis pro, toutes les applis du téléphone en grand, les jeux. Ses fenêtres se déplacent (barre de titre), s'agrandissent (□), se réduisent (—) et se redimensionnent (coin en bas à droite).",
                "Le bouton ◆ de la barre des tâches ouvre le menu avec toutes les applis.");
        p("premiere_usine", "Premiers pas", "Ta première usine, pas à pas", 0xFFF59E0B, "rebirthtech:crusher",
                "1. Fabrique un cadre de machine et un générateur à combustion.",
                "2. Relie le générateur à un broyeur avec des câbles. Mets du charbon dans le générateur.",
                "3. Mets des minerais dans le broyeur : tu obtiens 2 minerais bruts par minerai.",
                "4. Débloque le Laveur puis la Fonderie dans l'arbre de recherche : la chaîne complète donne 4 lingots par minerai.",
                "5. Ajoute une station de recherche pour gagner des points, et une batterie pour stocker.");

        // ---------------- energie
        p("energie", "Énergie", "L'énergie (RF)", 0xFFFFB020, "rebirthtech:battery",
                "Les générateurs produisent des RF chaque tick (20 fois par seconde). Les machines en consomment pour travailler.",
                "Le stock d'une machine est la barre jaune de son interface. Si elle est vide, la machine s'arrête.",
                "Chaque palier d'énergie produite au total te rapporte des tech coins (appli Contrats).");
        p("cables", "Énergie", "Câbles et tuyaux", 0xFFFB923C, "rebirthtech:cable",
                "Câble en cuivre (orange) : 1 000 RF/t. Câble renforcé (bleu) : 8 000 RF/t. Supraconducteur (violet) : sans limite ou presque.",
                "Les câbles aériens se tendent entre deux connecteurs avec une bobine de câble (16 blocs max). Attention : toucher un câble haute tension pique !",
                "Les tuyaux transportent les objets ; un extracteur les aspire d'un coffre ou d'une machine.");
        p("aerien", "Énergie", "Câbles aériens", 0xFFA855F7, "rebirthtech:cable_coil",
                "Pose un connecteur sur une machine, une batterie ou un câble. Avec la bobine de câble, clique sur un connecteur puis sur un autre (16 blocs max, 6 fils par connecteur).",
                "Le fil pend un peu entre les deux. L'énergie passe dans les deux sens (20 000 RF/t).",
                "Danger : toucher un fil sous tension pique (petit dégât + étincelles). Passe en dessous ou au-dessus !");
        p("modules", "Énergie", "Modules d'amélioration", 0xFFF472B6, "rebirthtech:speed_module",
                "Les modules se posent dans les emplacements du bas de l'interface : vitesse, rendement, production.",
                "On les achète dans la Boutique Tech avec des tech coins, ou on les fabrique.");

        // ---------------- recherche
        p("recherche", "Recherche", "L'arbre de recherche", 0xFFA78BFA, "rebirthtech:research_station",
                "Touche K, ou l'appli Recherche. Chaque nœud coûte des points et débloque des machines ou des bonus pour toutes tes machines.",
                "Les points viennent des stations de recherche.",
                "Chaque recherche terminée rapporte des tech coins (coût ÷ 5, au moins 5).");

        // ---------------- monnaies
        p("monnaies", "Monnaies", "Les 4 monnaies", 0xFFFFD34D, "minecraft:gold_nugget",
                "◎ Pièces REBIRTH+ : la monnaie générale (niveaux, events, défis). Elles achètent cosmétiques, titres, coques.",
                "✦ Tech coins : gagnées avec l'usine (recherches, paliers d'énergie, contrats). Boutique Tech.",
                "✧ Explo coins : gagnées en explorant (biomes, structures, distance à pied ou à cheval, balises). Boutique Explo.",
                "❀ Nature coins : gagnées avec les animaux, l'herbier et la pêche. Boutique Nature.");
        p("bourse", "Monnaies", "La Bourse", 0xFF34D399, "minecraft:emerald",
                "Chaque monnaie spéciale a un cours en pièces REBIRTH+. Au départ : 1 coin = 10 pièces.",
                "Le cours change toutes les heures, un peu au hasard et selon ce que font les joueurs. Chaque échange coûte 5 % de frais.",
                "Une ou deux fois par semaine : krach ou envolée ! Tu es prévenu sur le téléphone.",
                "Graphiques sur 24 h et 7 jours dans l'appli Bourse (téléphone, tablette, PC).");
        p("boutiques", "Monnaies", "Les boutiques", 0xFFD97706, "rebirthtech:computer",
                "Boutique Tech, Explo et Nature : uniquement des objets spéciaux, de la déco, du loisir et des cosmétiques.",
                "Jamais de minerai, d'armure ou d'objet qui rend plus fort : tout le monde reste à égalité.");

        // ---------------- argent et xp
        p("gagner", "Argent et XP", "Gagner des pièces et de l'XP", 0xFF30B47A, "minecraft:experience_bottle",
                "Tu gagnes de l'XP REBIRTH en jouant : miner, combattre, explorer, finir des recherches, participer aux events.",
                "Chaque niveau te donne des pièces. Les défis et les events en donnent beaucoup plus.",
                "Les contrats d'usine donnent des tech coins sans rien vendre.",
                "La Banque du téléphone sert à envoyer des pièces à un pote.");
        p("contrats", "Argent et XP", "Les contrats d'usine", 0xFF84F06A, "rebirthtech:circuit",
                "3 contrats à la fois : broyer, produire de l'énergie, faire des recherches…",
                "Quand la barre est pleine, clique sur Récupérer. Tu peux changer un contrat contre quelques tech coins.");

        // ---------------- exploration
        p("explo", "Exploration", "Explorer le monde", 0xFF60A5FA, "minecraft:compass",
                "Chaque nouveau biome (même ceux des mods), structure ou dimension découvert rapporte des Explo coins.",
                "La distance parcourue à pied ou à cheval compte aussi (pas en volant, pas en bateau).");
        p("balises", "Exploration", "Les 100 balises cachées", 0xFF38BDF8, "minecraft:lodestone",
                "100 balises sont cachées dans le monde, et chacun a les siennes : trouve-les pour gagner des Explo coins.",
                "Indices : le radar de la carte, un bip qui accélère quand tu t'approches, et des indices à acheter.");

        // ---------------- nature
        p("nature", "Nature", "Animaux et bestiaire", 0xFF4ADE80, "minecraft:wheat",
                "Apprivoise et fais naître des animaux : chaque nouvelle espèce entre dans ton Bestiaire et rapporte des Nature coins.",
                "Rencontrer une espèce compte aussi. Les monstres ne comptent pas.");
        p("herbier", "Nature", "L'herbier", 0xFF86EFAC, "minecraft:poppy",
                "Clic droit sur une fleur ou une plante avec le Carnet de naturaliste : elle entre dans ton herbier.");
        p("peche", "Nature", "La pêche", 0xFF0EA5E9, "minecraft:fishing_rod",
                "La pêche REBIRTH remplace celle de Minecraft : une vingtaine d'espèces, avec une taille et une rareté.",
                "Quand ça mord, garde la barre de tension dans la zone verte jusqu'à remonter le poisson.",
                "Meilleures cannes (bois, fer, carbone) et appâts = plus de chances d'attraper les rares.",
                "Première prise d'une espèce = Nature coins. Tes records sont gardés, et l'aquarium expose tes prises.");

        // ---------------- loisirs
        p("jeux_pc", "Loisirs", "Jeux du PC", 0xFFFF2E88, "rebirthtech:computer",
                "Appli Store de jeux du PC : 8 jeux solo achetés une fois en tech coins.",
                "Tes records vont dans l'onglet Jeux du Classement ; le record du serveur est annoncé dans le chat.");
        p("console", "Loisirs", "Console et TV", 0xFFEC4899, "rebirthtech:game_console",
                "Pose une console et une ou plusieurs TV collées (elles forment un grand écran). Mets une cartouche dans la console.",
                "Le 1er joueur invite les autres depuis l'écran de la console. Les spectateurs regardent la TV.",
                "Si tu quittes ou te déconnectes pendant la partie, tu perds.");
        p("photo", "Loisirs", "Photos, réseau social et Paint", 0xFFF97316, "rebirthplus:phone",
                "Appli Photo du téléphone : photo de ce que tu vois, ou selfie. Les photos sont gardées sur le serveur.",
                "Le réseau social : posts avec texte et photo, likes, commentaires, abonnements. Bouton signaler en cas de souci.",
                "Paint (PC) : dessine sur une photo ou une page blanche, puis imprime-la en tableau à accrocher.");

        // ---------------- appareils
        p("perso", "Appareils", "Personnaliser ses appareils", 0xFF5E5CE6, "rebirthplus:phone",
                "Chaque appareil (téléphone, tablette, PC) a son propre style : fond, couleur d'accent, mode clair, police, taille, widgets, icônes.",
                "Tes images : mets des PNG dans le dossier config/rebirthplus/fonds, puis « Envoyer » dans Personnaliser. Elles sont réduites et visibles par tout le monde.",
                "Les coques (téléphone, tablette) et couleurs de PC s'achètent en pièces REBIRTH+.");

        // ---------------- une page par machine
        for (MachineType t : MachineType.values()) {
            String[] a = MACHINE.get(t);
            if (a == null || a[0].isEmpty()) continue;
            List<String> txt = new ArrayList<>(Arrays.asList(a));
            Page pg = new Page("m_" + t.id, "Machines", t.name, t.color, "rebirthtech:" + t.id, txt, t);
            PAGES.add(pg); BY_ID.put(pg.id(), pg);
        }
    }

    /** noeud de recherche qui debloque un bloc, ou null */
    public static Research.Node unlockedBy(String blockId) {
        String n = Research.BLOCK_NODE.get(blockId);
        return n == null ? null : Research.NODES.get(n);
    }

    /** recherche sans accents ni majuscules */
    public static String norm(String s) {
        return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    public static List<Page> search(String q) {
        String n = norm(q.trim());
        List<Page> out = new ArrayList<>();
        if (n.isEmpty()) return out;
        for (Page p : PAGES) {
            if (norm(p.title()).contains(n)) { out.add(p); continue; }
            for (String l : p.text()) if (norm(l).contains(n)) { out.add(p); break; }
        }
        return out;
    }
}
