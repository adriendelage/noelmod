# NoelMod 🎄 (Fabric 26.3, 100 % côté serveur)

Les joueurs se connectent avec un client **vanilla**, rien à installer.

## Contenu
- **Calendrier de l'Avent** : `/avent` ouvre la case du jour (1→25 déc.), `/avent calendrier` affiche la grille. Le 24 = tenue de Père Noël, le 25 = gros lot.
- **Père Noël** : il passe les nuits de décembre près d'un joueur et reste 3 min (Jingle Bells, feux d'artifice) ; clic droit = un cadeau par joueur et par visite.
- **Cadeaux** : clic droit pour les ouvrir. Les monstres tués en lâchent parfois.
- **Villages décorés** : quand un joueur approche d'un village (existant ou nouveau) : grand sapin illuminé près de la cloche avec cadeaux et bougies, lumières sous les débords de toit, guirlandes (chaîne + tubes lumineux) tendues entre les maisons au-dessus des rues, lampadaires le long des chemins, lanternes aux portes, neige autour des maisons. Tout est journalisé (`world/noelmod_villages/`) et retirable.
- **Traîneaux du Père Noël** : éparpillés dans le monde (≈ 1 chunk sur 200, terrain plat, y compris les zones déjà explorées), avec un coffre de cadeaux à piller et des paquets tombés autour. Un joueur proche entend des grelots.
- **Grinch** : certaines nuits, il vole des cadeaux et s'enfuit (il brille) ; l'attraper rend 3 à 5 cadeaux.
- **Réveillon** : le 24 décembre à 23:59:50 (heure réelle), compte à rebours, puis feu d'artifice géant au spawn, Vive le vent et 3 cadeaux pour chaque joueur (aussi à la connexion le 25).
- **Tempête de neige** : rafales de flocons, vent, neige qui s'accumule (`/noel neige retirer`), +3 XP toutes les 30 s pour ceux qui restent dehors.
- **Chasse aux cadeaux** : chaque jour à 18h, un cadeau (laine rouge + bougie) est caché à 150-500 blocs du spawn ; `/chasse` = chaud/froid ; le premier qui le touche gagne.
- **Rennes** : troupeaux de chevaux nommés (Tornade, Comète, Éclair...) et **Rudolph** au nez rouge lumineux.
- **Lutin marchand** : vend biscuits, fusées, chocolat chaud, sapins, chaussettes, tenue de Père Noël et cadeaux contre des émeraudes.
- **Bonshommes de neige vivants** : ils bombardent gentiment les joueurs de boules de neige.
- **Course de traîneaux** : `/course depart` et `/course arrivee` (op) ; en bateau, `/course go`, chrono + classement (`/course`).
- **Concours de sapins** : `/sapin inscrire`, `/noel concours ouvrir`, `/sapin visiter <joueur>`, `/vote <joueur>`, `/noel concours fermer` → podium récompensé.
- **Chocolat chaud** : lait + fèves de cacao + sucre + bol → régénération + résistance.
- **Chaussette de Noël** (case 1 de l'Avent ou chez le lutin) : accroche-la, clic droit le 25 décembre = cadeaux.
- **Chalet d'accueil** : `/noel spawn chalet` (op) construit un chalet de Noël devant toi (cheminée qui fume, sapin, tapis rouge, lanternes) et y fixe le spawn des nouveaux joueurs. Le **guide** (PNJ) explique les règles au clic droit et offre un kit de départ ; message de bienvenue pour les nouveaux ; `/regles` et `/spawn` pour tous. Règles éditables dans `config/noelmod.json` (`regles`, `nomServeur`).
- **Quêtes du jour** 📜 : 3 quêtes par jour, les mêmes pour tous (tuer des zombies, couper des bûches, récolter, lancer des boules de neige...), `/quetes` ; cadeau + 10 ❄ par quête, bonus si les 3 sont finies.
- **Flocons ❄** : monnaie gagnée partout (quêtes, Avent, Père Noël, Grinch, Krampus, chasse, course, bataille, concours), affichée dans le Tab ; `/classement` ; le n°1 porte le titre « 🎅 » devant son pseudo.
- **Krampus** 👹 : boss hebdomadaire (samedi 20h par défaut, annoncé 2 min avant près du spawn) : 300 PV, barre de vie, invoque des lutins maléfiques ; chaque participant reçoit 3 cadeaux + lot rare + flocons, bonus pour le meilleur. `/noel krampus` pour le lancer à la main.
- **Chants de Noël** 🎶 : Vive le vent, Douce nuit, We Wish You a Merry Christmas, Deck the Halls (domaine public) en notes ; le chalet en joue quand on s'approche, `/noel musique [chant]` pour tout le monde.
- **Nouvel An** 🎆 : compte à rebours le 31 à 23:59:50, puis feu d'artifice géant et 32 fusées pour chacun (`/noel nouvelan` pour tester).
- **Palais de glace** 🏰 : `/noel palais` (op) construit devant toi un énorme palais (~50 000 blocs, 65×65, ~50 de haut) : enceinte crénelée, 6 tours à flèches lumineuses, donjon avec salle du trône, lustres et colonnes, grande tour centrale, allée de glace bleue, fontaines gelées, pics de glace. Glace compactée/bleue qui ne fond pas. `/noel palais retirer` pour le faire fondre.
- **Ambiance** : flocons, titre de bienvenue + compte à rebours, MOTD, cloches à minuit, zombies lutins, feux d'artifice les 24-25.
- **Bataille de boules de neige** : `/bataille start [min]`, barre de boss, recharge auto, podium récompensé.

## Commandes admin (op 2)
`/noel perenoel`, `/noel renvoyer`, `/noel cadeau [joueurs]`, `/noel jingle`, `/noel reload`,
`/noel villages` (état), `/noel villages decorer` (force autour de toi), `/noel villages retirer` (enlève toute la déco et coupe la décoration auto), `/noel villages activer`,
`/noel traineaux` (état), `/noel traineaux ici` (en pose un près de toi), `/noel traineaux retirer`, `/noel traineaux activer`,
`/noel grinch`, `/noel tempete [min|stop]`, `/noel neige retirer`, `/noel chasse start|stop`, `/noel reveillon`, `/noel rennes`, `/noel lutin`, `/noel bonhomme`, `/noel concours ouvrir|fermer`, `/noel chaussette`, `/noel chocolat`, `/course depart|arrivee|reset`.

## Surcouche graphique
- **Pack hiver** (imposé par le serveur) : herbe enneigée partout, feuilles saupoudrées de neige, guirlandes lumineuses sur les épicéas, cannes à sucre en sucres d'orge, pivoines en bonshommes de neige, biscuits en bonshommes de pain d'épices, creepers en pain d'épices, sélection de la barre d'objets en sucre d'orge, lune de Noël avec le traîneau, icônes en pixel art dans le chat (❄ 🎁 🎄 🎅).
- **Décorations flottantes** : enseigne lumineuse et étoile au-dessus du chalet, étoile géante au sommet du palais, `/noel etoile` pour en poser une, `/noel deco retirer`.
- **Zone enneigée** : `/noel neigezone [rayon]` passe la zone en taïga enneigée (vraie neige, ciel froid), biomes d'origine sauvegardés ; `/noel neigezone retirer`.
- **Shaders internes** (dans le pack du serveur, sources dans `pack/shaders/`, modifiés à partir des shaders vanilla 26.3) : torches orangées et nuits bleutées, étalonnage filmique d'hiver, perspective atmosphérique, vignettage, vent dans le feuillage, vagues et reflets de l'eau, neige qui scintille, étoiles scintillantes, aurores boréales, nébuleuse et étoiles filantes. Idées inspirées de Fantasy Shaders Unbound (code entièrement réécrit). Sans effet pour les joueurs sous Sodium/Iris (leur propre rendu prend le relais).

## Pack de ressources (`pack/`)
Textures des 4 cadeaux (rouge Avent, or Père Noël, vert monstres, bleu bataille) et skin du Père Noël.
`pack/generer_textures.py` (Python + Pillow) régénère les textures et `noel-pack.zip`.
Dans `server.properties` : `resource-pack=<URL raw du zip>`, `resource-pack-sha1=<sha1>`, `require-resource-pack=true`,
puis `"packRessources": true` dans `config/noelmod.json` et `/noel reload`.

## Config : `config/noelmod.json`
`actifToutLeTemps` (tests hors décembre), `jourForce`, `villagesDecores`/`villagesSapin`/`villagesLanternes`/`villagesGuirlandes`/`villagesLampadaires`/`villagesNeige`, `traineaux`/`traineauxRarete`, `packRessources`, chances, durées... puis `/noel reload`.

## Recompiler
`build.bat` : JDK 25 + jars de `..\ServMinecraft`, sans Gradle ni Internet ; copie le jar dans `..\ServMinecraft\mods`.
