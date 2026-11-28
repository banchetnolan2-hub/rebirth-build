# CAHIER DES CHARGES — Textures et modèles 3D (REBIRTH TECH 2.1)

Toutes les textures sont en **32×32** (style « 32× », plus fin que le Minecraft de base).
Les modèles s'ouvrent dans **Blockbench** (Fichier > Ouvrir > choisir le .json, type « Java Block/Item »).
Pour retoucher : garde **exactement le même nom de fichier et la même taille**, puis renvoie-moi le fichier.

Légende : 🔆 = zone lumineuse (brille dans le noir) · 🎞 = partie animée

---

## 1. Tablette REBIRTH (objet)
| Fichier | Taille | Rôle |
|---|---|---|
| `textures/item/tablet.png` | 32×32 | Icône de la tablette dans l'inventaire et dans la main. |
| `models/item/tablet.json` | — | Modèle « objet plat » (item/generated) + position dans la main. |

- Forme : tablette paysage, coque gris-bleu foncé, petite caméra en haut.
- Écran : dégradé bleu nuit → violet, halo cyan (haut gauche) et rose (bas droite), horloge, 4 applis colorées (cyan, violet, vert, ambre).
- 🔆 Aucune (les objets ne peuvent pas briller en jeu, l'écran est juste très clair).

## 2. PC REBIRTH (bloc)
| Fichier | Taille | Rôle |
|---|---|---|
| `models/block/computer.json` | — | Modèle 3D : écran sur pied + clavier + souris. Tourne selon la direction de pose. |
| `textures/block/computer_case.png` | 32×32 | Métal sombre brossé : dos, côtés, pied, clavier (côtés), souris. |
| `textures/block/computer_bezel.png` | 32×32 | Face avant du cadre de l'écran (logo + voyant vert en bas). |
| `textures/block/computer_screen.png` | 32×32 | 🔆 La dalle allumée : bureau REBIRTH OS (icônes, fenêtre Usine, barre des tâches). |
| `textures/block/computer_keyboard.png` | 32×32 | Dessus du clavier (touches rétro-éclairées). |

Pièces du modèle (en pixels de bloc, 16 = 1 bloc) :
- **Écran** : de (1, 3, 8) à (15, 13.5, 10.5) — face nord = `computer_bezel`.
- **Dalle** 🔆 : de (2, 4.25, 7.98) à (14, 13, 8) — utilise le haut de `computer_screen` (uv 0,2 → 16,14). Lumière 15.
- **Dos bombé** : de (3, 4.5, 10.5) à (13, 12, 12).
- **Pied** : socle (5,0,8)→(11,1,11) + cou (7,1,9)→(9,3.5,10).
- **Clavier** : (2,0,2)→(12,0.75,6), dessus = `computer_keyboard`.
- **Souris** : (13,0,3)→(14.5,0.8,5) + petite LED 🔆.
- 🎞 Pas d'animation pour l'instant (possible plus tard avec GeckoLib : écran qui défile).

## 3. Néons décoratifs (4 blocs)
| Fichier | Taille | Rôle |
|---|---|---|
| `textures/block/neon_cyan.png` | 32×32 | 🔆 Bloc néon cyan (toutes les faces). |
| `textures/block/neon_pink.png` | 32×32 | 🔆 Bloc néon rose. |
| `textures/block/neon_lime.png` | 32×32 | 🔆 Bloc néon vert. |
| `textures/block/neon_amber.png` | 32×32 | 🔆 Bloc néon ambre. |
| `models/block/neon_*.json` | — | Cube plein entièrement lumineux. |

- Motif : cadre de tubes + 2 tubes horizontaux, cœur presque blanc, halo coloré autour.
- Si tu veux un autre motif (vertical, diagonale…), garde un fond sombre et des tubes clairs.

## 4. Icônes des applis (interface de la tablette et du PC)
| Fichier | Taille | Rôle |
|---|---|---|
| `textures/gui/os/app_usine.png` | 32×32 | Appli **Usine** (usine blanche sur fond cyan). |
| `textures/gui/os/app_recherche.png` | 32×32 | Appli **Recherche** (atome sur fond violet). |
| `textures/gui/os/app_contrats.png` | 32×32 | Appli **Contrats** (presse-papiers + coche sur fond vert). |
| `textures/gui/os/app_boutique.png` | 32×32 | Appli **Boutique Tech** (sac + étoile sur fond ambre). |
| `textures/gui/os/coin.png` | 32×32 | Pièce **Tech coin** (cyan avec étoile blanche). |

- Coins arrondis (rayon ≈ 7 px), contour noir 1 px, petit reflet blanc en haut.
- Le dessin blanc doit rester lisible même affiché tout petit (12×12 dans la barre des tâches).

---

## Comment me renvoyer une retouche
1. Ouvre le fichier dans Blockbench (ou n'importe quel logiciel de pixel art pour les PNG).
2. Garde le **même nom**, la **même taille** (32×32), le **fond transparent** quand il y en a un.
3. Envoie-moi le fichier : je le rebranche, je relance les captures et je te montre le résultat en jeu.
