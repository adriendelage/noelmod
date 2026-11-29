# NoelMod 🎄 (Fabric 26.3, 100 % côté serveur)

Les joueurs se connectent avec un client **vanilla**, rien à installer.

## Contenu
- **Calendrier de l'Avent** : `/avent` ouvre la case du jour (1→25 déc.), `/avent calendrier` affiche la grille. Le 24 = tenue de Père Noël, le 25 = gros lot.
- **Père Noël** : il passe les nuits de décembre près d'un joueur et reste 3 min (Jingle Bells, feux d'artifice) ; clic droit = un cadeau par joueur et par visite.
- **Cadeaux** : clic droit pour les ouvrir. Les monstres tués en lâchent parfois.
- **Villages décorés** : quand un joueur approche d'un village (existant ou nouveau) : grand sapin illuminé près de la cloche avec cadeaux et bougies, lumières sous les débords de toit, guirlandes (chaîne + tubes lumineux) tendues entre les maisons au-dessus des rues, lampadaires le long des chemins, lanternes aux portes, neige autour des maisons. Tout est journalisé (`world/noelmod_villages/`) et retirable.
- **Traîneaux du Père Noël** : éparpillés dans le monde (≈ 1 chunk sur 200, terrain plat, y compris les zones déjà explorées), avec un coffre de cadeaux à piller et des paquets tombés autour. Un joueur proche entend des grelots.
- **Ambiance** : flocons, titre de bienvenue + compte à rebours, MOTD, cloches à minuit, zombies lutins, feux d'artifice les 24-25.
- **Bataille de boules de neige** : `/bataille start [min]`, barre de boss, recharge auto, podium récompensé.

## Commandes admin (op 2)
`/noel perenoel`, `/noel renvoyer`, `/noel cadeau [joueurs]`, `/noel jingle`, `/noel reload`,
`/noel villages` (état), `/noel villages decorer` (force autour de toi), `/noel villages retirer` (enlève toute la déco et coupe la décoration auto), `/noel villages activer`,
`/noel traineaux` (état), `/noel traineaux ici` (en pose un près de toi), `/noel traineaux retirer`, `/noel traineaux activer`.

## Pack de ressources (`pack/`)
Textures des 4 cadeaux (rouge Avent, or Père Noël, vert monstres, bleu bataille) et skin du Père Noël.
`pack/generer_textures.py` (Python + Pillow) régénère les textures et `noel-pack.zip`.
Dans `server.properties` : `resource-pack=<URL raw du zip>`, `resource-pack-sha1=<sha1>`, `require-resource-pack=true`,
puis `"packRessources": true` dans `config/noelmod.json` et `/noel reload`.

## Config : `config/noelmod.json`
`actifToutLeTemps` (tests hors décembre), `jourForce`, `villagesDecores`/`villagesSapin`/`villagesLanternes`/`villagesGuirlandes`/`villagesLampadaires`/`villagesNeige`, `traineaux`/`traineauxRarete`, `packRessources`, chances, durées... puis `/noel reload`.

## Recompiler
`build.bat` : JDK 25 + jars de `..\ServMinecraft`, sans Gradle ni Internet ; copie le jar dans `..\ServMinecraft\mods`.
