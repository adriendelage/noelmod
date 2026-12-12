package fr.mr1dridri.noel;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public final class Commandes {
    private Commandes() {}

    private static final com.mojang.brigadier.suggestion.SuggestionProvider<CommandSourceStack> SAPINS =
            (c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(Concours.nomsInscrits(), b);

    private static final java.util.function.Predicate<CommandSourceStack> OP = Commands.hasPermission(Commands.LEVEL_GAMEMASTERS);

    public static void enregistrer(CommandDispatcher<CommandSourceStack> d) {
        enregistrerTout(d);
    }

    private static void enregistrerTout(CommandDispatcher<CommandSourceStack> d) {
        d.register(literal("avent")
                .executes(c -> { Avent.ouvrirCase(c.getSource().getPlayerOrException()); return 1; })
                .then(literal("calendrier").executes(c -> { Avent.afficherCalendrier(c.getSource().getPlayerOrException()); return 1; })));

        d.register(literal("bataille")
                .executes(c -> { Bataille.afficherScores(c.getSource().getPlayerOrException()); return 1; })
                .then(literal("score").executes(c -> { Bataille.afficherScores(c.getSource().getPlayerOrException()); return 1; }))
                .then(literal("start").requires(OP)
                        .executes(c -> demarrerBataille(c, NoelMod.config.batailleDureeMinutesParDefaut))
                        .then(argument("minutes", IntegerArgumentType.integer(1, 60))
                                .executes(c -> demarrerBataille(c, IntegerArgumentType.getInteger(c, "minutes")))))
                .then(literal("stop").requires(OP).executes(c -> {
                    if (!Bataille.active()) { c.getSource().sendFailure(Fx.txt("Aucune bataille en cours.")); return 0; }
                    Bataille.arreter(c.getSource().getServer(), true);
                    return 1;
                })));

        d.register(literal("regles").executes(c -> { Accueil.afficherRegles(c.getSource().getPlayerOrException()); return 1; }));
        d.register(literal("home").executes(c -> { Home.demander(c.getSource().getPlayerOrException()); return 1; }));
        d.register(literal("spawn").executes(c -> { Accueil.spawn(c.getSource().getPlayerOrException()); return 1; }));

        d.register(literal("carte").executes(c -> { Carte.afficher(c.getSource().getPlayerOrException()); return 1; })
                .then(literal("masquer").executes(c -> { Carte.masquer(c.getSource().getPlayerOrException()); return 1; })));
        d.register(literal("minimap").executes(c -> { Carte.afficher(c.getSource().getPlayerOrException()); return 1; }));

        d.register(literal("monture")
                .executes(c -> { Montures.menu(c.getSource().getPlayerOrException()); return 1; })
                .then(literal("renvoyer").executes(c -> { Montures.renvoyer(c.getSource().getPlayerOrException(), true); return 1; }))
                .then(argument("type", StringArgumentType.word())
                        .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(Montures.ids(), b))
                        .executes(c -> {
                            var t = Montures.Type.depuis(StringArgumentType.getString(c, "type"));
                            if (t == null) { c.getSource().sendFailure(Fx.txt("Monture inconnue : renne, chameau ou traineau.")); return 0; }
                            Montures.appeler(c.getSource().getPlayerOrException(), t);
                            return 1;
                        })));

        d.register(literal("quetes").executes(c -> { Quetes.afficher(c.getSource().getPlayerOrException()); return 1; }));
        d.register(literal("classement").executes(c -> { Flocons.afficherClassement(c.getSource().getPlayerOrException()); return 1; }));

        d.register(literal("chasse").executes(c -> { Chasse.indice(c.getSource().getPlayerOrException()); return 1; }));

        d.register(literal("course")
                .executes(c -> { Course.classement(c.getSource().getPlayerOrException()); return 1; })
                .then(literal("go").executes(c -> { Course.go(c.getSource().getPlayerOrException()); return 1; }))
                .then(literal("depart").requires(OP).executes(c -> { Course.definir(c.getSource().getPlayerOrException(), false); return 1; }))
                .then(literal("arrivee").requires(OP).executes(c -> { Course.definir(c.getSource().getPlayerOrException(), true); return 1; }))
                .then(literal("reset").requires(OP).executes(c -> {
                    NoelMod.data.courseRecords.clear();
                    NoelMod.data.save();
                    c.getSource().sendSuccess(() -> Fx.txt(Fx.PREFIXE + "§eClassement de la course remis à zéro."), true);
                    return 1;
                })));

        d.register(literal("sapin")
                .executes(c -> { Concours.liste(c.getSource().getPlayerOrException()); return 1; })
                .then(literal("inscrire").executes(c -> { Concours.inscrire(c.getSource().getPlayerOrException()); return 1; }))
                .then(literal("visiter").then(argument("joueur", StringArgumentType.word()).suggests(SAPINS)
                        .executes(c -> { Concours.visiter(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "joueur")); return 1; }))));

        d.register(literal("vote").then(argument("joueur", StringArgumentType.word()).suggests(SAPINS)
                .executes(c -> { Concours.voter(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "joueur")); return 1; })));

        d.register(literal("noel")
                .executes(c -> { aide(c.getSource()); return 1; })
                .then(literal("perenoel").requires(OP).executes(c -> {
                    var src = c.getSource();
                    var pos = src.getPosition();
                    if (!PereNoel.arriver(src.getServer(), src.getLevel(), pos.x, pos.y, pos.z, src.getTextName())) { c.getSource().sendFailure(Fx.txt("Impossible de faire venir le Père Noël ici.")); return 0; }
                    return 1;
                }))
                .then(literal("renvoyer").requires(OP).executes(c -> { PereNoel.partir(c.getSource().getServer(), true); return 1; }))
                .then(literal("cadeau").requires(OP)
                        .executes(c -> { Cadeaux.donner(c.getSource().getPlayerOrException(), Cadeaux.creer(Cadeaux.Type.PERE_NOEL, 0)); return 1; })
                        .then(argument("joueur", EntityArgument.players()).executes(c -> {
                            int n = 0;
                            for (ServerPlayer p : EntityArgument.getPlayers(c, "joueur")) {
                                Cadeaux.donner(p, Cadeaux.creer(Cadeaux.Type.PERE_NOEL, 0));
                                Fx.msg(p, "§aTu as reçu un cadeau ! §7(clic droit pour l'ouvrir)");
                                n++;
                            }
                            final int total = n;
                            c.getSource().sendSuccess(() -> Fx.txt(Fx.PREFIXE + "§a" + total + " cadeau(x) distribué(s)."), true);
                            return n;
                        })))
                .then(literal("villages").requires(OP)
                        .executes(c -> { infoVillages(c.getSource()); return 1; })
                        .then(literal("decorer").executes(c -> {
                            var src = c.getSource();
                            if (Villages.desactive()) Villages.reactiver();
                            int n = Villages.chercherAutour(src.getServer().overworld(), net.minecraft.core.BlockPos.containing(src.getPosition()), 8);
                            src.sendSuccess(() -> Fx.txt(Fx.PREFIXE + (n > 0 ? "§a" + n + " village(s) en cours de décoration." : "§7Aucun nouveau village (entièrement chargé) à proximité.")), true);
                            return n;
                        }))
                        .then(literal("retirer").executes(c -> {
                            int n = Villages.toutRetirer();
                            c.getSource().sendSuccess(() -> Fx.txt(Fx.PREFIXE + "§e" + n + " blocs de décoration vont être retirés. Décoration automatique désactivée (§f/noel villages activer§e pour la relancer)."), true);
                            return 1;
                        }))
                        .then(literal("activer").executes(c -> {
                            Villages.reactiver();
                            c.getSource().sendSuccess(() -> Fx.txt(Fx.PREFIXE + "§aDécoration automatique des villages réactivée."), true);
                            return 1;
                        })))
                .then(literal("traineaux").requires(OP)
                        .executes(c -> {
                            c.getSource().sendSuccess(() -> Fx.txt(Fx.PREFIXE + "§fTraîneaux posés : §e" + Traineaux.nombre()
                                    + "§f — apparition auto " + (Traineaux.desactive() ? "§cdésactivée" : "§aactive")
                                    + "\n§7/noel traineaux ici | retirer | activer"), false);
                            return 1;
                        })
                        .then(literal("ici").executes(c -> {
                            var src = c.getSource();
                            var dir = src.getEntity() != null ? src.getEntity().getDirection() : net.minecraft.core.Direction.NORTH;
                            boolean ok = Traineaux.forcer(src.getLevel(), net.minecraft.core.BlockPos.containing(src.getPosition()), dir);
                            if (!ok) { src.sendFailure(Fx.txt("Pas de terrain assez plat (8×8) à moins de 40 blocs.")); return 0; }
                            src.sendSuccess(() -> Fx.txt(Fx.PREFIXE + "§aTraîneau posé à côté de toi !"), true);
                            return 1;
                        }))
                        .then(literal("retirer").executes(c -> {
                            int n = Traineaux.toutRetirer(c.getSource().getServer().overworld());
                            c.getSource().sendSuccess(() -> Fx.txt(Fx.PREFIXE + "§e" + n + " blocs de traîneaux retirés. Apparition désactivée (§f/noel traineaux activer§e)."), true);
                            return 1;
                        }))
                        .then(literal("activer").executes(c -> {
                            Traineaux.reactiver();
                            c.getSource().sendSuccess(() -> Fx.txt(Fx.PREFIXE + "§aApparition des traîneaux réactivée."), true);
                            return 1;
                        })))
                .then(literal("spawn").requires(OP).then(literal("chalet").executes(c -> {
                    var src = c.getSource();
                    var dir = src.getEntity() != null ? src.getEntity().getDirection() : net.minecraft.core.Direction.NORTH;
                    var sp = Accueil.construire(src.getLevel(), net.minecraft.core.BlockPos.containing(src.getPosition()), dir);
                    c.getSource().sendSuccess(() -> Fx.txt(Fx.PREFIXE + "§aChalet construit ! Les nouveaux joueurs apparaîtront en §e"
                            + sp.getX() + " " + sp.getY() + " " + sp.getZ() + "§a, face au guide."), true);
                    return 1;
                })))
                .then(literal("palais").requires(OP)
                        .executes(c -> {
                            var src = c.getSource();
                            var dir = src.getEntity() != null ? src.getEntity().getDirection() : net.minecraft.core.Direction.NORTH;
                            String err = Palais.construire(src.getServer().overworld(), net.minecraft.core.BlockPos.containing(src.getPosition()), dir);
                            if (err != null) { src.sendFailure(Fx.txt(err)); return 0; }
                            return 1;
                        })
                        .then(literal("retirer").executes(c -> {
                            String err = Palais.retirer(c.getSource().getServer().overworld());
                            if (err != null) { c.getSource().sendFailure(Fx.txt(err)); return 0; }
                            c.getSource().sendSuccess(() -> Fx.txt(Fx.PREFIXE + "§eLe palais de glace fond..."), true);
                            return 1;
                        })))
                .then(literal("pont").requires(OP)
                        .executes(c -> {
                            var src = c.getSource();
                            var dir = src.getEntity() != null ? src.getEntity().getDirection() : net.minecraft.core.Direction.NORTH;
                            String err = Ponts.construire(src.getServer().overworld(), net.minecraft.core.BlockPos.containing(src.getPosition()), dir);
                            if (err != null) { src.sendFailure(Fx.txt(err)); return 0; }
                            src.sendSuccess(() -> Fx.txt(Fx.PREFIXE + "§e⛩ Pont japonais construit devant toi."), true);
                            return 1;
                        })
                        .then(literal("retirer").executes(c -> {
                            String err = Ponts.retirer(c.getSource().getServer().overworld(), net.minecraft.core.BlockPos.containing(c.getSource().getPosition()));
                            if (err != null) { c.getSource().sendFailure(Fx.txt(err)); return 0; }
                            c.getSource().sendSuccess(() -> Fx.txt(Fx.PREFIXE + "§ePont retiré, le terrain d'origine est restauré."), true);
                            return 1;
                        }))
                        .then(literal("liste").executes(c -> {
                            var l = Ponts.liste(c.getSource().getServer());
                            c.getSource().sendSuccess(() -> Fx.txt(Fx.PREFIXE + (l.isEmpty() ? "§7Aucun pont." : "§ePonts : §f" + String.join("§7, §f", l))), false);
                            return 1;
                        })))
                .then(literal("maison").requires(OP)
                        .executes(c -> {
                            var src = c.getSource();
                            var dir = src.getEntity() != null ? src.getEntity().getDirection() : net.minecraft.core.Direction.NORTH;
                            String err = Maisons.construire(src.getServer().overworld(), net.minecraft.core.BlockPos.containing(src.getPosition()), dir);
                            if (err != null) { src.sendFailure(Fx.txt(err)); return 0; }
                            return 1;
                        })
                        .then(literal("retirer").executes(c -> {
                            String err = Maisons.retirer(c.getSource().getServer().overworld(), net.minecraft.core.BlockPos.containing(c.getSource().getPosition()));
                            if (err != null) { c.getSource().sendFailure(Fx.txt(err)); return 0; }
                            c.getSource().sendSuccess(() -> Fx.txt(Fx.PREFIXE + "§eMaison retirée (le contenu des coffres a été déposé devant la porte)."), true);
                            return 1;
                        }))
                        .then(literal("liste").executes(c -> {
                            var l = Maisons.liste(c.getSource().getServer());
                            c.getSource().sendSuccess(() -> Fx.txt(Fx.PREFIXE + (l.isEmpty() ? "§7Aucune maison." : "§eMaisons : §f" + String.join("§7, §f", l))), false);
                            return 1;
                        })))
                .then(literal("neigezone").requires(OP)
                        .executes(c -> zoneNeige(c, 64))
                        .then(argument("rayon", IntegerArgumentType.integer(16, 256)).executes(c -> zoneNeige(c, IntegerArgumentType.getInteger(c, "rayon"))))
                        .then(literal("retirer").executes(c -> {
                            String err = Deco.retirerZoneNeige(c.getSource().getServer());
                            if (err != null) { c.getSource().sendFailure(Fx.txt(err)); return 0; }
                            c.getSource().sendSuccess(() -> Fx.txt(Fx.PREFIXE + "§eLes biomes d'origine reviennent..."), true);
                            return 1;
                        })))
                .then(literal("etoile").requires(OP).executes(c -> {
                    var pos = c.getSource().getPosition();
                    Deco.etoile(c.getSource().getServer(), pos.x, pos.y + 4, pos.z, 2f, "noelmod_deco_libre");
                    return 1;
                }))
                .then(literal("deco").requires(OP).then(literal("retirer").executes(c -> {
                    Deco.retirer(c.getSource().getServer(), "noelmod_deco_libre");
                    c.getSource().sendSuccess(() -> Fx.txt(Fx.PREFIXE + "§eDécorations libres retirées."), true);
                    return 1;
                })))
                .then(literal("krampus").requires(OP).executes(c -> {
                    var src = c.getSource();
                    var pos = Outils.solAutour(src.getLevel(), net.minecraft.core.BlockPos.containing(src.getPosition()), 10, 16, src.getLevel().getRandom());
                    if (pos == null || !Krampus.apparaitre(src.getServer(), src.getLevel(), pos)) {
                        src.sendFailure(Fx.txt("Le Krampus est déjà là ou n'a pas pu apparaître."));
                        return 0;
                    }
                    return 1;
                }))
                .then(literal("musique").requires(OP)
                        .executes(c -> { Musique.jouerPourTous(c.getSource().getServer(), Musique.auHasard(c.getSource().getLevel().getRandom())); return 1; })
                        .then(argument("chant", StringArgumentType.word())
                                .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(Musique.CHANTS.stream().map(Musique.Chant::id), b))
                                .executes(c -> {
                                    var ch = Musique.chant(StringArgumentType.getString(c, "chant"));
                                    if (ch == null) { c.getSource().sendFailure(Fx.txt("Chant inconnu.")); return 0; }
                                    Fx.broadcast(c.getSource().getServer(), "§d🎶 " + ch.titre());
                                    Musique.jouerPourTous(c.getSource().getServer(), ch);
                                    return 1;
                                })))
                .then(literal("nouvelan").requires(OP).executes(c -> { Reveillon.nouvelAn(c.getSource().getServer()); return 1; }))
                .then(literal("grinch").requires(OP).executes(c -> {
                    var src = c.getSource();
                    if (!Grinch.apparaitre(src.getServer(), src.getLevel(), net.minecraft.core.BlockPos.containing(src.getPosition()), src.getTextName())) {
                        c.getSource().sendFailure(Fx.txt("Le Grinch est déjà là (ou n'a pas pu apparaître)."));
                        return 0;
                    }
                    return 1;
                }))
                .then(literal("tempete").requires(OP)
                        .executes(c -> { Tempete.demarrer(c.getSource().getServer(), NoelMod.config.tempeteDureeMinutes); return 1; })
                        .then(argument("minutes", IntegerArgumentType.integer(1, 60))
                                .executes(c -> { Tempete.demarrer(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "minutes")); return 1; }))
                        .then(literal("stop").executes(c -> { Tempete.arreter(c.getSource().getServer()); return 1; })))
                .then(literal("neige").requires(OP).then(literal("retirer").executes(c -> {
                    int n = Tempete.retirerNeige(c.getSource().getServer().overworld());
                    c.getSource().sendSuccess(() -> Fx.txt(Fx.PREFIXE + "§e" + n + " couches de neige de tempête retirées."), true);
                    return 1;
                })))
                .then(literal("chasse").requires(OP)
                        .then(literal("start").executes(c -> {
                            if (!Chasse.demarrer(c.getSource().getServer())) { c.getSource().sendFailure(Fx.txt("Aucun emplacement trouvé, réessaie.")); return 0; }
                            return 1;
                        }))
                        .then(literal("stop").executes(c -> {
                            Chasse.arreter(c.getSource().getServer());
                            c.getSource().sendSuccess(() -> Fx.txt(Fx.PREFIXE + "§eChasse arrêtée, cadeau retiré."), true);
                            return 1;
                        })))
                .then(literal("reveillon").requires(OP).executes(c -> { Reveillon.declencher(c.getSource().getServer()); return 1; }))
                .then(literal("rennes").requires(OP).executes(c -> {
                    var src = c.getSource();
                    int n = Rennes.troupeau(src.getLevel(), net.minecraft.core.BlockPos.containing(src.getPosition()), true);
                    if (n == 0) { src.sendFailure(Fx.txt("Pas de place pour un troupeau ici.")); return 0; }
                    src.sendSuccess(() -> Fx.txt(Fx.PREFIXE + "§6🦌 " + n + " rennes sont arrivés !"), true);
                    return n;
                }))
                .then(literal("lutin").requires(OP).executes(c -> {
                    var src = c.getSource();
                    if (!Lutins.arriver(src.getLevel(), net.minecraft.core.BlockPos.containing(src.getPosition()), src.getTextName())) { c.getSource().sendFailure(Fx.txt("Pas de place pour le lutin ici.")); return 0; }
                    return 1;
                }))
                .then(literal("bonhomme").requires(OP).executes(c -> {
                    var src = c.getSource();
                    if (!Bonshommes.apparaitre(src.getLevel(), net.minecraft.core.BlockPos.containing(src.getPosition()), 3, 8)) {
                        src.sendFailure(Fx.txt("Impossible ici (trop chaud ou pas de sol)."));
                        return 0;
                    }
                    return 1;
                }))
                .then(literal("concours").requires(OP)
                        .then(literal("ouvrir").executes(c -> { Concours.ouvrir(c.getSource().getServer()); return 1; }))
                        .then(literal("fermer").executes(c -> { Concours.fermer(c.getSource().getServer()); return 1; })))
                .then(literal("chaussette").requires(OP).executes(c -> { Cadeaux.donner(c.getSource().getPlayerOrException(), Objets.chaussette()); return 1; }))
                .then(literal("chocolat").requires(OP).executes(c -> {
                    Cadeaux.donner(c.getSource().getPlayerOrException(), Objets.chocolatChaud(c.getSource().registryAccess(), 4));
                    return 1;
                }))
                .then(literal("jingle").requires(OP).executes(c -> { Fx.jingleBells(c.getSource().getServer()); return 1; }))
                .then(literal("reload").requires(OP).executes(c -> {
                    NoelMod.rechargerConfig();
                    Ambiance.auDemarrage(c.getSource().getServer());
                    c.getSource().sendSuccess(() -> Fx.txt(Fx.PREFIXE + "§aConfiguration rechargée."), true);
                    return 1;
                })));
    }

    private static int zoneNeige(CommandContext<CommandSourceStack> c, int rayon) {
        var src = c.getSource();
        String err = Deco.zoneNeige(src.getServer().overworld(), net.minecraft.core.BlockPos.containing(src.getPosition()), rayon);
        if (err != null) { src.sendFailure(Fx.txt(err)); return 0; }
        src.sendSuccess(() -> Fx.txt(Fx.PREFIXE + "§bLa zone (rayon " + rayon + ") se couvre de neige ! §7Biomes d'origine enregistrés."), true);
        return 1;
    }

    private static int demarrerBataille(CommandContext<CommandSourceStack> c, int minutes) {
        if (!Bataille.demarrer(c.getSource().getServer(), minutes)) {
            c.getSource().sendFailure(Fx.txt("Une bataille est déjà en cours (/bataille stop)."));
            return 0;
        }
        return 1;
    }

    private static void infoVillages(CommandSourceStack src) {
        String etat = Villages.desactive() ? "§cdésactivée" : (NoelMod.config.villagesDecores ? "§aactive" : "§7désactivée dans la config");
        src.sendSuccess(() -> Fx.txt(Fx.PREFIXE + "§fVillages décorés : §e" + Villages.nombreDecores() + "§f — décoration auto " + etat
                + (Villages.retraitEnCours() ? " §7(retrait en cours...)" : "")
                + "\n§7/noel villages decorer | retirer | activer"), false);
    }

    private static void aide(CommandSourceStack src) {
        StringBuilder sb = new StringBuilder();
        sb.append("§c§l🎄 NoelMod §r§7— ").append(Ambiance.compteARebours()).append('\n');
        sb.append("§e/avent §7— ouvre la case du jour du calendrier de l'Avent\n");
        sb.append("§e/avent calendrier §7— ton calendrier (cases ouvertes / ratées)\n");
        sb.append("§e/bataille §7— scores de la bataille de boules de neige en cours\n");
        sb.append("§7🎅 Le §cPère Noël §7passe certaines nuits : fais-lui un clic droit !\n");
        sb.append("§e/quetes §7— tes 3 quêtes du jour, §e/classement §7— les flocons ❄\n");
        sb.append("§e/regles §7— les règles du serveur, §e/spawn §7— retour au chalet, §e/home §7— retour à ton lit\n");
        sb.append("§e/monture §7— renne, chameau des Rois mages, traîneau volant\n");
        sb.append("§e/carte §7— minimap Xaero (installation) + lieux et coordonnées\n");
        sb.append("§e/chasse §7— indice chaud/froid pour la chasse aux cadeaux du jour\n");
        sb.append("§e/course §7— course de traîneaux (bateau) : §e/course go\n");
        sb.append("§e/sapin §7— concours du plus beau sapin, §e/vote <joueur>\n");
        sb.append("§7🎅 Le §cPère Noël §7passe certaines nuits... et le §2Grinch §7aussi !\n");
        sb.append("§7🧦 Accroche ta chaussette, ☕ crafte du chocolat chaud (lait + cacao + sucre + bol).\n");
        sb.append("§7🎁 Les cadeaux s'ouvrent d'un clic droit. Certains monstres en volent...");
        if (OP.test(src)) {
            sb.append("\n§6Admin : §e/bataille start [min]§7, §e/bataille stop§7, §e/noel perenoel§7, §e/noel renvoyer§7, ")
              .append("§e/noel cadeau [joueurs]§7, §e/noel jingle§7, §e/noel villages§7, §e/noel traineaux§7, §e/noel grinch§7, §e/noel tempete [min|stop]§7, ")
              .append("§e/noel neige retirer§7, §e/noel chasse start|stop§7, §e/noel reveillon§7, §e/noel rennes§7, §e/noel lutin§7, ")
              .append("§e/noel bonhomme§7, §e/noel concours ouvrir|fermer§7, §e/noel chaussette§7, §e/noel chocolat§7, ")
              .append("§e/course depart|arrivee|reset§7, §e/noel spawn chalet§7, §e/noel krampus§7, §e/noel palais [retirer]§7, §e/noel maison [retirer|liste]§7, §e/noel pont [retirer|liste]§7, §e/noel neigezone [rayon|retirer]§7, §e/noel etoile§7, §e/noel deco retirer§7, §e/noel musique [chant]§7, §e/noel nouvelan§7, §e/noel reload");
        }
        src.sendSuccess(() -> Fx.txt(sb.toString()), false);
    }
}
