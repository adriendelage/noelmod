package fr.mr1dridri.noel;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public final class Commandes {
    private Commandes() {}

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
                .then(literal("jingle").requires(OP).executes(c -> { Fx.jingleBells(c.getSource().getServer()); return 1; }))
                .then(literal("reload").requires(OP).executes(c -> {
                    NoelMod.rechargerConfig();
                    Ambiance.auDemarrage(c.getSource().getServer());
                    c.getSource().sendSuccess(() -> Fx.txt(Fx.PREFIXE + "§aConfiguration rechargée."), true);
                    return 1;
                })));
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
        sb.append("§7🎁 Les cadeaux s'ouvrent d'un clic droit. Certains monstres en volent...");
        if (OP.test(src)) {
            sb.append("\n§6Admin : §e/bataille start [min]§7, §e/bataille stop§7, §e/noel perenoel§7, §e/noel renvoyer§7, ")
              .append("§e/noel cadeau [joueurs]§7, §e/noel jingle§7, §e/noel villages§7, §e/noel traineaux§7, §e/noel reload");
        }
        src.sendSuccess(() -> Fx.txt(sb.toString()), false);
    }
}
